(ns futon2.aif.run-ending-classification-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.run-ending-classification :as kernel]))

(def target "M-aif-policy-conditioned-eig")
(def occurrence
  {:schema :wm/action-transition-occurrence-v2 :run/id "run" :cohort/id "cohort"
   :attempt/id "attempt-001" :transition/id "transition-00000000-0000-0000-0000-000000000001"
   :action/id "action-00000000-0000-0000-0000-000000000002"
   :action/value {:id {:target target :cascade :C1} :target target}
   :action/value-sha256 (identity/digest {:id {:target target :cascade :C1} :target target})
   :action-at "2026-09-21T18:00:00Z"})
(def increment
  {:criterion {:id :increment :version 1 :kind :increment :target target
               :want [target :implemented]}
   :status :matched :valence :must
   :attestation {:status :present :want [target :implemented]
                 :warrant-id "test-registry-fixture" :verification :supplied-not-checked}})
(def route {:schema :wm/route-attestation-v1 :mode :record-only :status :declared
            :verification :supplied-checkpoint-evidence-only :increments [increment]})
(defn focus [class]
  {:schema :wm/focus-receipt-v1 :mode :record-only
   :candidates [{:target target :class class}]})
(def base-close
  {:outcome :grounded-change :grounded? true :artifact-only? false
   :occurrence occurrence :route-attestation route
   :route-attestation-ref {:status :present :path "/fixture" :sha256 (identity/digest route)}})
(defn result [close & {:keys [route focus outer-selection declaration expected-digests]
                       :or {route (:route-attestation close)}}]
  (kernel/classify (cond-> {:close close :occurrence occurrence
                            :route-attestation route :focus-receipt focus}
                     outer-selection (assoc :outer-selection outer-selection)
                     declaration (assoc :declaration declaration)
                     expected-digests (assoc :expected-digests expected-digests))))

(deftest four-positive-classes-and-bad-cases
  (doseq [[facet expected] [[:focus :focus-increment]
                            [:associated :associated-increment]
                            [:useful-elsewhere :elsewhere-useful]]]
    (is (= expected (:class (result base-close :focus (focus facet)))))
    (is (= :unknown (:class (result (assoc base-close :route-attestation nil)
                                          :route nil :focus (focus facet))))))
  (let [failure (assoc base-close :outcome :build-failed :grounded? false
                       :route-attestation nil :failure-kind :compiler-refusal)]
    (is (= :stop-the-line (:class (result failure :route nil))))
    (is (= :compiler-refusal (:failure-kind (result failure :route nil))))
    (is (= :unknown (:class (result (dissoc failure :failure-kind) :route nil))))))

(deftest typed-failure-keeps-attempted-target-facet-separate-from-ending
  (let [failure (assoc base-close :outcome :guardrail-refusal :grounded? false
                       :route-attestation nil :failure-kind :guardrail-refusal)
        receipt (result failure :route nil
                        :outer-selection
                        {:selection {:selected {:target target}}
                         :selected-relation :focus})]
    (is (= :stop-the-line (:class receipt)))
    (is (= :guardrail-refusal (:failure-kind receipt)))
    (is (= {:target target :class :focus :ending-class :focused}
           (:facet receipt)))
    (is (nil? (:attestation receipt)))))

(deftest grounded-success-uses-the-selected-target-relation
  (let [grounded (assoc base-close :route-attestation nil)
        classify-relation
        (fn [relation]
          (result grounded :route nil
                  :outer-selection
                  {:selection {:selected {:target target}}
                   :selected-relation relation}))]
    (is (= :unrelated (:class (classify-relation :useful-elsewhere))))
    (is (= :focused (:class (classify-relation :focus))))
    (let [absent (classify-relation nil)]
      (is (= :unknown (:class absent)))
      (is (= [:outer-selection-relation] (:missing absent))))
    (let [other-target
          (result grounded :route nil
                  :outer-selection
                  {:selection {:selected {:target "M-other"}}
                   :selected-relation :focus})]
      (is (= :unknown (:class other-target)))
      (is (= [:outer-selection-relation] (:missing other-target))))))

(deftest refusals-are-not-unknown
  (let [digest (identity/digest (kernel/projection base-close (kernel/declaration)))]
    (doseq [[expected receipt]
            [[:digest-drift (result base-close :focus (focus :focus)
                                    :expected-digests {:close-projection (apply str (repeat 64 "0"))})]
             [:unsupported-version (result base-close :focus (assoc (focus :focus) :schema :wm/focus-v2))]
             [:duplicate-attestations (result (assoc base-close :route-attestation
                                                     (assoc route :increments [increment increment]))
                                              :route (assoc route :increments [increment increment])
                                              :focus (focus :focus))]
             [:ambiguous-facet-rows (result base-close :focus
                                            (assoc (focus :focus) :candidates
                                                   [{:target target :class :focus}
                                                    {:target target :class :associated}]))]
             [:increment-failure-contradiction
              (result (assoc base-close :outcome :build-failed :grounded? false
                             :failure-kind :typed) :focus (focus :focus))]]]
      (is (= :refused (:status receipt)))
      (is (= expected (:kind receipt))))
    (is (= digest (kernel/projection-digest base-close (kernel/declaration))))))

(deftest malformed-missing-and-self-reference
  (is (= :malformed-close (:kind (kernel/classify {:close []}))))
  (let [r (result (dissoc base-close :grounded?) :focus (focus :focus))]
    (is (= :recorded (:status r)))
    (is (= :unknown (:class r)))
    (is (= [[:close-key :grounded?]] (:missing r))))
  (let [self {:schema :wm/run-ending-classification-receipt-v1}
        r (result (assoc-in base-close [:route-attestation :self] self)
                  :route (assoc route :self self) :focus (focus :focus))]
    (is (= :refused (:status r)))
    (is (= :self-reference (:kind r)))))

(deftest projected-numeric-sorted-map-does-not-crash-schema-scan
  ;; A retained runner judgment may contain a numeric-keyed sorted map. Keyword
  ;; lookup on that map invokes its comparator and used to throw at close.
  (let [close (assoc base-close :failure-kind (into (sorted-map) [[1 :one]]))
        r (result close :focus (focus :focus))]
    (is (= :recorded (:status r)))
    (is (not= :close-exception (:kind r)))))

(deftest exact-replay-and-verification-level
  (let [input {:close base-close :occurrence occurrence :route-attestation route
               :focus-receipt (focus :focus)}
        a (kernel/classify input)
        b (kernel/classify (edn/read-string (pr-str input)))]
    (is (= (pr-str a) (pr-str b)))
    (is (= :supplied-checkpoint-evidence-only
           (get-in a [:sources :route-attestation :verification])))
    (is (= :supplied-not-checked (get-in a [:attestation :attestation :verification])))))

(deftest final-close-projection-verifier
  (let [event {:checkpoint/type :closed :cohort/id :cohort :attempt/id "attempt-001"
               :payload {:judgment (assoc base-close :duration-ms 12)}}
        receipt (kernel/classify {:close event :occurrence occurrence
                                  :route-attestation route :focus-receipt (focus :focus)})]
    (is (kernel/verify-close event receipt))
    (is (not (kernel/verify-close (assoc-in event [:payload :judgment :grounded?] false) receipt)))
    (is (kernel/verify-close (assoc-in event [:payload :judgment :duration-ms] 999) receipt))))

;; No byte-identity test here: the kernel runs at close, after the selection
;; checkpoint is written, and reads nothing selection consumes. A test that
;; assoc/dissoc'd a synthetic map could not fail, so it was removed (claude-3).

(deftest same-class-rows-for-one-target-are-one-relation
  (let [r (result base-close :focus (assoc (focus :focus) :candidates
                                           [{:target target :class :focus}
                                            {:target target :class :focus}]))]
    (is (= :recorded (:status r)))
    (is (= :focus-increment (:class r)))))

(def discovery-known-failures
  {"wm-full-loop-machinery-55/wm-contract-machinery-55-v1/attempt-003/007-closed.edn" :evidence-not-single-edn
   "wm-full-loop/wm-outer-loop-43-v1/attempt-053/007-closed.edn" :operator-terminated
   ;; First renewal-4 click (run 2026-09-21-1790033693), closed by the failure
   ;; path before fix-23, so its judgment carries no receipt.
   "wm-full-loop-machinery-69/wm-contract-machinery-69-v1/attempt-002/007-closed.edn" :explanation-invalid})

(deftest discovery-cohort-replay
  ;; The data root grows with every click, so pin the discovery's claims
  ;; rather than its total: every close written before this kernel existed
  ;; (no :run-ending-classification in its judgment) is :unknown or a typed
  ;; failure, never an increment; and the two named records are the typed
  ;; failures. 124 was the count at 6d59236f.
  (let [root (io/file "/home/joe/code/futon2/data")
        prefix (str (.getPath root) "/")
        files (filter #(and (.isFile %) (= "007-closed.edn" (.getName %))) (file-seq root))
        legacy (for [file files
                     :let [close (edn/read-string (slurp file))]
                     :when (not (contains? (get-in close [:payload :judgment])
                                           :run-ending-classification))]
                 [(subs (.getPath file) (count prefix)) (kernel/classify {:close close})])
        known (into {} (for [[path r] legacy :when (= :stop-the-line (:class r))]
                         [path (:failure-kind r)]))]
    (is (<= 124 (count legacy)))
    (is (every? #{:unknown :stop-the-line} (map (comp :class second) legacy)))
    (is (= discovery-known-failures known))))

(deftest recorded-occurrence-cohort-form-is-the-same-identity
  ;; Runner occurrences store :cohort/id as (str keyword), with the colon.
  (let [event {:checkpoint/type :closed :cohort/id :cohort :attempt/id "attempt-001"
               :payload {:judgment base-close}}]
    (doseq [cohort ["cohort" ":cohort"]]
      (is (= :recorded (:status (kernel/classify
                                 {:close event :occurrence (assoc occurrence :cohort/id cohort)
                                  :route-attestation route :focus-receipt (focus :focus)})))))
    (is (= :identity-mismatch
           (:kind (kernel/classify {:close event :occurrence (assoc occurrence :cohort/id "other")
                                    :route-attestation route :focus-receipt (focus :focus)}))))))

(deftest real-runner-records-classify
  ;; Frozen bytes the runner actually wrote (first renewal-4 click, run
  ;; 2026-09-21-1790033693): the close and the occurrence from its retained
  ;; receipts. Fixtures in the kernel's own encoding hid the :cohort/id
  ;; mismatch; this pins the runner's encoding instead (claude-5).
  (let [dir "test/fixtures/run-ending-r4-1/"
        close (edn/read-string {:default tagged-literal} (slurp (str dir "007-closed.edn")))
        occ (edn/read-string (slurp (str dir "occurrence.edn")))
        r (kernel/classify {:close close :occurrence occ})]
    (is (= :recorded (:status r)) (pr-str (select-keys r [:kind :detail])))
    (is (= :stop-the-line (:class r)))
    (is (= :explanation-invalid (:failure-kind r)))))

(def attempt-002-root
  "/home/joe/code/futon2/data/wm-full-loop-machinery-156/wm-contract-machinery-156-v1/attempt-002")
(def attempt-002-run-record
  "/home/joe/code/futon2/data/wm-runs/tick-run-record-2026-10-29-b1a049d7-d4f8-4f63-be69-6872d86e8827.edn")

(deftest retained-qualified-already-satisfied-emits-terminal-relation
  (let [close (edn/read-string {:default tagged-literal}
                               (slurp (str attempt-002-root "/007-closed.edn")))
        route (edn/read-string
               (slurp (str attempt-002-root "/retained/route-attestation.edn")))
        run-record (edn/read-string {:default tagged-literal}
                                    (slurp attempt-002-run-record))
        grounded-commit (get-in run-record [:failure :detail :grounded-commit])
        qualified-close (assoc-in close [:payload :judgment :grounded-commit]
                                  grounded-commit)
        classified (kernel/classify
                    {:close qualified-close
                     :route-attestation route
                     :outer-selection (:outer/selection run-record)})
        unqualified (kernel/classify
                     {:close close
                      :route-attestation route
                      :outer-selection (:outer/selection run-record)})]
    (is (= {:repo "futon0"
            :sha "cfb1408629826c6d825e2ddc06aad84ee5ac6108"}
           grounded-commit))
    (is (= :related (:class classified)) (pr-str classified))
    (is (= grounded-commit (get-in classified [:close-projection :grounded-commit])))
    (is (= :stop-the-line (:class unqualified)))
    (is (= :already-satisfied (:failure-kind unqualified)))))

;; ---------------------------------------------------------------------------
;; Shot 5, S1 part 3e: a caller's named absence of a focus receipt

(def ^:private not-applicable
  {:status :not-applicable :reason :want-selection-keeps-no-focus-receipt})

(defn- classify-with [extra]
  (kernel/classify (merge {:close base-close :occurrence occurrence :route-attestation route}
                          extra)))

(deftest a-named-absence-is-the-focus-source-and-changes-nothing-else
  (let [plain (classify-with {})
        named (classify-with {:focus-receipt-absence not-applicable})]
    (println "named absence ->" (pr-str (get-in named [:sources :focus-receipt])))
    (is (= {:status :absent :reason :focus-receipt-unavailable}
           (get-in plain [:sources :focus-receipt])))
    (is (= not-applicable (get-in named [:sources :focus-receipt])))
    (is (= (assoc-in plain [:sources :focus-receipt] not-applicable) named)
        "class, missing, facet and :input-sha256 are those of no focus receipt")))

(deftest bad-case-a-decision-without-a-focus-receipt-is-still-unavailable
  (let [r (classify-with {:focus-receipt nil})]
    (println "bad case 1 ->" (pr-str (get-in r [:sources :focus-receipt])))
    (is (= {:status :absent :reason :focus-receipt-unavailable}
           (get-in r [:sources :focus-receipt])))))

(deftest bad-case-a-focus-receipt-and-an-absence-are-refused
  (let [r (classify-with {:focus-receipt (focus :focus) :focus-receipt-absence not-applicable})]
    (println "bad case 2 ->" (pr-str (select-keys r [:status :kind])))
    (is (= [:refused :focus-receipt-and-absence-both-supplied] ((juxt :status :kind) r)))))

(deftest bad-case-an-absence-that-is-not-the-named-map-is-refused
  ;; refused, not ignored: a caller that passes something else is wrong about
  ;; what it has, and ignoring it would write the generic absence as if the
  ;; caller had said nothing
  (doseq [bad [:want-selection-keeps-no-focus-receipt
               {:status :absent :reason :x}
               {:status :not-applicable :reason "x"}]]
    (let [r (classify-with {:focus-receipt-absence bad})]
      (println "bad case 3" (pr-str bad) "->" (pr-str (select-keys r [:status :kind :detail])))
      (is (= [:refused :malformed-focus-receipt-absence] ((juxt :status :kind) r)))
      (is (not (contains? r :sources))))))
