(ns futon2.aif.want-cascade-patterns-test
  "Shot 4 (box S3, 2026-12-08): every reader that records or shows a cascade's
  patterns reads them through learning-trial/patterns-of. Each reader is run
  on a real want entry (want-execution-test's M-test fixture, whose action
  carries the co-apply map), on the same patterns as a legacy vector (old
  records), and on a malformed map with no :units (a typed held value, never
  an empty list)."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.cascade-feedback :as feedback]
            [futon2.aif.cascade-revision]
            [futon2.aif.flight-runner :as flight-runner]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.learning-trial :as learning-trial]
            [futon2.aif.learning-trial-ledger]
            [futon2.aif.cascade-sources]
            [futon2.aif.run-narrative]
            [futon2.aif.surprise :as surprise]
            [futon2.aif.want-execution-test :as wet])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn- want-action []
  (get-in (#'wet/run-pipeline (#'wet/fixture) true) [:entry :action]))

(defn- shapes
  "The want action, the same action with its patterns as a vector, and with
  a co-apply map that has no :units."
  []
  (let [a (want-action)
        co (get-in a [:precedence :co-apply])]
    {:want a
     :legacy (assoc a :precedence (mapv (:patterns co) (:units co)))
     :bad (update-in a [:precedence :co-apply] dissoc :units)}))

(def ids [["M-test#48132f908621" "test/one"] ["M-test#48132f908621" "test/two"]])
(def tokens #{["M-test" :regularity-stands "M-test#48132f908621" "test/one"]
              ["M-test" :regularity-stands "M-test#48132f908621" "test/two"]})

(defn- held? [v]
  (and (= :held (:status v)) (= :malformed-co-apply-step (:reason v))))

(deftest patterns-of-reads-both-shapes-and-types-the-rest
  (let [{:keys [want legacy bad]} (shapes)]
    (is (= ids (:ids (learning-trial/pattern-ids-of (:precedence want)))))
    (is (= ids (:ids (learning-trial/pattern-ids-of (:precedence legacy)))))
    (is (held? (learning-trial/patterns-of (:precedence bad))))
    (is (= {:status :absent :reason :no-precedence} (learning-trial/patterns-of nil)))
    (is (= {:status :present :patterns []} (learning-trial/patterns-of []))
        "a declared empty vector stays a declared empty precedence")))

(deftest cascade-feedback-names-the-selected-patterns
  (let [{:keys [want legacy bad]} (shapes)
        patterns #(:patterns (feedback/receipt {:run-id "r" :selected-action %
                                                :outcome :grounded-change}))]
    (is (= ids (:selected (patterns want))))
    (is (= ids (:selected (patterns legacy))))
    (let [p (patterns bad)]
      (is (not (contains? p :selected)) "no empty :selected stands in for an unread precedence")
      (is (held? (:precedence-finding p))))))

(deftest chosen-summary-records-the-pattern-ids
  (let [{:keys [want legacy bad]} (shapes)
        chosen #(runner/chosen-summary {:action %})]
    (is (= ids (:precedence (chosen want))))
    (is (= ids (:precedence (chosen legacy))))
    (is (= ids (:precedence (chosen (assoc (:want (shapes)) :precedence ids))))
        "a record's own id vector reads back as itself")
    (let [c (chosen bad)]
      (is (not (contains? c :precedence)))
      (is (held? (:precedence-finding c))))))

(deftest flight-click-summary-shares-the-chosen-precedence
  (let [{:keys [want legacy bad]} (shapes)
        chosen #(:chosen (flight-runner/click-summary
                          "M-test" "run-1"
                          {:checkpoints {:selection {:judgment {:controller-decision {:action %}}}}}))]
    (is (= ids (:precedence (chosen want))))
    (is (= ids (:precedence (chosen legacy))))
    (is (= (runner/chosen-precedence want) (select-keys (chosen want) [:precedence])))
    (is (held? (:precedence-finding (chosen bad))))))

(defn- surprise-root []
  (let [root (.toFile (Files/createTempDirectory "s3-surprise" (make-array FileAttribute 0)))
        f (io/file root "c" "a" "retained" "surprises.edn")]
    (io/make-parents f)
    (spit f (pr-str (vec (for [t (sort-by pr-str tokens)]
                           {:schema :wm/surprise-v1 :surprise/id (str "s-" (last t)) :token t}))))
    root))

(deftest surprise-lookup-reads-the-cascades-tokens
  (let [{:keys [want legacy bad]} (shapes)
        root (surprise-root)
        found #(set (map :token (:records (surprise/records-for-action root %))))]
    (is (= tokens (found want)))
    (is (= tokens (found legacy)))
    (let [r (surprise/records-for-action root bad)]
      (is (= :unavailable (:status r)))
      (is (= :selected-precedence-unreadable (:kind r)))
      (is (held? (:precedence-finding r))))))

(deftest cascade-revision-names-the-original-patterns
  (let [{:keys [want legacy bad]} (shapes)
        pattern-ids @#'futon2.aif.cascade-revision/pattern-ids]
    (is (= ids (pattern-ids want)))
    (is (= ids (pattern-ids legacy)))
    (is (held? (pattern-ids bad)))))

(deftest run-narrative-reads-the-cascades-patterns-and-produces
  (let [{:keys [want legacy bad]} (shapes)
        produces @#'futon2.aif.run-narrative/declared-produces
        construction #(@#'futon2.aif.run-narrative/construction
                       {:checkpoints {:construction {:judgment {:cascade {:selected-action %}}}}})]
    (testing "the produces blocks"
      (is (= {:produces tokens} (produces want)))
      (is (= {:produces tokens} (produces legacy)))
      (is (held? (:precedence-finding (produces bad)))))
    (testing "the construction view"
      (is (= ids (mapv :id (:precedence (construction want)))))
      (is (= ids (mapv :id (:precedence (construction legacy)))))
      (let [c (construction bad)]
        (is (nil? (:precedence c)))
        (is (held? (:precedence-finding c)))))))

;; ---------------------------------------------------------------------------
;; Shot 4 (S3) 2b: the readers left after 2a say what they do with a want
;; cascade, and decide nothing new.
;; ---------------------------------------------------------------------------

(deftest enacted-step-pattern-names-the-want-cascades-absence
  (let [{:keys [want bad]} (shapes)
        esp @#'runner/enacted-step-pattern]
    (is (= {:pattern nil
            :enacted-step {:status :absent
                           :source :want-cascade
                           :reason :want-cascade-asks-every-compiled-step
                           :units ids}}
           (esp want)))
    (is (= (esp want) (esp {:selected-action want}))
        "a construction entry wrapping the action reads the same")
    (is (held? (get-in (esp bad) [:enacted-step :units]))
        "a malformed map names its held value, not an empty unit list")
    (testing "bad case: without its kind the action falls back to the chain head as before"
      (is (= {:id nil :source :chain-head-fallback :reason :no-recorded-enacted-steps}
             (:enacted-step (esp (dissoc want :kind))))))
    (testing "run-revision-round compares the enacted steps of the revised and
              dispatched actions: on the same want action they still match"
      (is (= (:enacted-step (esp want)) (:enacted-step (esp want)))))))

(deftest the-lane-criterion-block-names-the-want-cascades-absence
  (let [{:keys [want]} (shapes)
        block @#'runner/acceptance-criterion-block]
    (testing "no acceptance declared for the target: a named absence, not
              :no-renderable-criteria"
      (is (= {:status :absent :reason :want-cascade-asks-every-compiled-step}
             (block {:action want}))))
    (testing "an acceptance declared: the block says no produced tokens were
              read, and why, rather than rendering an empty step"
      (with-redefs [futon2.aif.cascade-sources/acceptance-of
                    (fn [_] {:token :hole/h1
                             :locator {:class :C4 :path "holes/missions/M-test.md"
                                       :decl "- [x] h1"}})]
        (let [text (block {:action want})]
          (is (string? text))
          (is (re-find #"Criterion step: \{:status :absent, :source :want-cascade" text))
          (is (re-find #"Declared produced tokens: none read" text))
          (is (not (re-find #"declared produced tokens, measured" text)))
          (is (re-find #"The target's own acceptance declaration" text)))))))

(deftest producer-of-reads-the-want-cascades-units
  (let [{:keys [want legacy bad]} (shapes)
        producer-of futon2.aif.learning-trial-ledger/producer-of
        hole ["M-test" :hole/h4ed88754b02d]
        regularity ["M-test" :regularity-stands "M-test#48132f908621" "test/two"]]
    (testing "the want's :hole effect: no unit declares it, as before"
      (is (= {:status :no-declared-producer :effect hole}
             (producer-of (:precedence want) hole))))
    (testing "a :regularity-stands effect: the unit that declares it"
      (is (= (second ids) (producer-of (:precedence want) regularity))))
    (testing "the same patterns as a vector: the same answers"
      (is (= (second ids) (producer-of (:precedence legacy) regularity)))
      (is (= {:status :no-declared-producer :effect hole}
             (producer-of (:precedence legacy) hole))))
    (testing "a precedence that cannot be read is named, not :no-declared-producer"
      (let [r (producer-of (:precedence bad) regularity)]
        (is (= :precedence-not-read (:status r)))
        (is (held? (:precedence r))))
      (is (= {:status :precedence-not-read :effect regularity
              :precedence {:status :absent :reason :no-precedence}}
             (producer-of nil regularity))))
    (testing "theta-key on a want row reads the same"
      (is (= (second ids)
             (futon2.aif.learning-trial-ledger/theta-key
              {:trial {:selected-cascade {:precedence (:precedence want)}
                       :effect regularity}}))))))
