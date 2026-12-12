(ns futon2.aif.wm.q4-preference-route-test
  "Requirements Q4 on the production reading-family route: the decision's
  Q4 carrier, built from the certified preference receipts of the policies
  the one G selection compared (its posterior, after any Q6 exclusion), is
  persisted with the decision and accepted by the exporter only when the
  persisted decision recomputes it. Each compared policy keeps its own
  horizon; horizons are comparable only under the one recognized per-step
  G normalization, bound to the G terms the selector compared.

  Restated (4b34a46ec, 4f0a9f9c0): the runner click no longer carries the
  judge, so runner/run-opportunity! abstains :no-outer-selection without a
  want selection and, with one, reaches the want path, whose decision has
  no Q4 carrier. The carrier is built in one place,
  cascade-decision/reading-family-decision (cascade_decision.clj ~:1406),
  reached in production only through war-machine/judge ->
  cascade-decision/select-and-record-cascade! (war_machine.clj :6207), the
  scheduled tick's generate-war-machine. The deftests drive that decision
  through route/decide (the production cascade-decision over the shared
  route fixture), persist it as a record by an EDN round trip, and give
  Q6 a sealed predecessor stream built with previous-run/start!/close!, as
  q6-repeat-after-refusal-test does."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.policy-prefix-admission :as prefix-admission]
            [futon2.aif.previous-run :as previous-run]
            [futon2.aif.q4-preference :as q4]
            [futon2.test-support.class-history :as class-history]
            [futon2.test-support.reading-route :as route]
            [futon2.test-support.runner-fixture :as fixture]
            [wm-report-card :as card]
            [wm-run-facts :as facts]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces
              ;; CONSTRUCTED fixtures: one retained terminal run record per
              ;; M-current reading policy this namespace scores (the
              ;; co-cited reading's three: ab from
              ;; test/fixtures/q4-preference-route/, cb and acb reused from
              ;; test/fixtures/reading-model-contracts/, as
              ;; q6-repeat-after-refusal-test reuses them), each ended
              ;; :focused so class F's observation is possible and the
              ;; decision computes instead of abstaining on
              ;; :class-free-energy-unavailable (a8a4caec6 / bfcb2484b).
              (partial class-history/with-class-history
                       ["test/fixtures/q4-preference-route/tick-run-record-2026-12-12-class-history-fixture-ab.edn"
                        "test/fixtures/reading-model-contracts/tick-run-record-2026-12-10-class-history-fixture-cb.edn"
                        "test/fixtures/reading-model-contracts/tick-run-record-2026-12-10-class-history-fixture-acb.edn"]))
(use-fixtures :each
  (fn [run]
    (binding [runner/*wm-status-reporting?* false]
      (route/with-empty-learning-ledger run))))

(defn- persisted
  "DECISION as the record that retains it, read back from EDN."
  [decision]
  (edn/read-string {:default tagged-literal} (pr-str {:decision decision})))

(defn- decide!
  "The production reading-family decision for FX (route/decide, which runs
  cascade-decision with the selector counted), persisted as a record. Under
  previous-run/*predecessor* PREDECESSOR when given."
  ([fx] (decide! fx nil))
  ([fx predecessor]
   (let [r (if predecessor
             (binding [previous-run/*predecessor* predecessor] (route/decide fx))
             (route/decide fx))]
     {:record (persisted (:decision r)) :calls (:selector-calls r)})))

(def ^:private co-cited
  "The reading this namespace decides over. Since 4089b46f3 (retractions
  excluded from canonical policy families) the reads [\"p/a\" \"p/b\"] and
  [\"p/a\" \"p/c\"] each give one canonical policy (their second policy was
  a retraction); this co-cited reading gives three, two of horizon 2 and
  one of horizon 3, so several policies, and mixed horizons, are compared
  in one G selection."
  [["p/a" "p/c"] "p/b"])

(defn- q4-of [record] (get-in record [:decision :selection-certificate :q4]))

(defn- holds?
  "Requirements.Q4 (mirrored) as the exporter accepts RECORD; :nr when it
  does not."
  [record]
  (let [v (q4/verify-record record)]
    (if (= :verified (:status v)) (q4/lean-q4 (:carrier v)) :nr)))

(defn- reseal
  "RECORD with its receipts rewritten by F and the Q4 carrier recomputed,
  as a consistent forger would."
  [record f]
  (let [r (update-in record [:decision :selection-certificate :preference-receipts] (comp vec f))
        d (update (:decision r) :selection-certificate dissoc :q4)]
    (assoc-in r [:decision :selection-certificate :q4] (q4/carrier d))))

(defn- r0
  "Receipts with the first rewritten by F."
  [receipts f]
  (assoc (vec receipts) 0 (f (first receipts))))

(defn- raw-cumulative
  "RECEIPT re-declared as raw cumulative G, its raw sums set to its terms,
  so the declaration still reproduces the G that was compared."
  [receipt]
  (-> receipt
      (update :normalization dissoc :components :fit-ambiguity)
      (assoc-in [:normalization :declaration] {:law :raw-cumulative :version 1})
      (assoc-in [:normalization :raw] (get-in receipt [:normalization :terms]))))

(defn- per-policy [c k] (mapv k (:policies c)))

(defn- verdict [export]
  (:status (first (filter #(= :Q4 (:requirement %)) (card/verdict-rows export)))))

(deftest compared-policies-carry-every-term-at-every-step
  (let [{:keys [record calls]} (decide! (route/fixture co-cited))
        c (q4-of record)]
    (is (= 1 calls))
    (is (= :certified (:status c)))
    (is (= {:status :verified :carrier c} (q4/verify-record record)) "bound to the record")
    ;; counts restated for the co-cited reading's three policies (4089b46f3)
    (testing "compared = the posterior, by structural key; one record each"
      (is (= 3 (count (:compared c))))
      (is (= (set (:compared c))
             (set (map #(get-in % [:id :policy-key])
                       (get-in record [:decision :selection-certificate :candidates])))))
      (is (= (:compared c) (per-policy c :policy-key))))
    (testing "horizon, steps, grading and normalization from each policy's receipt"
      (is (= [2 2 3] (sort (per-policy c :horizon))))
      (is (= (mapv #(vec (range %)) (per-policy c :horizon))
             (per-policy c :preference-steps) (per-policy c :graded-steps)))
      (is (= [:progressive :progressive :progressive] (per-policy c :semantics)))
      (is (= (repeat 3 {:law :per-step-capacity-and-pattern :version 1})
             (per-policy c :normalization))))
    (testing "the scorer's declaration travels in every receipt"
      (doseq [r (get-in record [:decision :selection-certificate :preference-receipts])]
        (is (= :per-step-capacity-and-pattern (get-in r [:normalization :declaration :law])))
        (is (= (:horizon r) (get-in r [:normalization :declaration :horizon-steps])))))
    (testing "every term evaluated for every compared policy"
      (is (= {:risk true :ambiguity true :information-gain true} (:g-terms c)))
      (is (= {:risk 3 :ambiguity 3 :information-gain 3} (:counts c))))
    (is (true? (holds? record)))
    (testing "the exporter and report card read the carrier"
      (let [export (facts/facts-for-record record "r" {})
            f (:facts export)]
        (is (= (per-policy c :horizon) (map #(% "horizon") (f "policyPreferences"))))
        ;; one preference record per compared policy. "comparedPolicies" is
        ;; the exporter's sorted id set (sorted-ids; a Finset in
        ;; Requirements.lean), "policyPreferences" keeps the carrier's
        ;; order, so the records' ids are compared sorted (duplicates kept)
        (is (= (f "comparedPolicies") (sort (map #(% "policy") (f "policyPreferences")))))
        (is (= #{"perStepCapacityAndPattern"} (set (map #(% "normalization") (f "policyPreferences")))))
        (is (contains? (f "horizonLength") "not-recomputable") "no run-wide horizon")
        (is (= :pass (verdict export)))))))

(deftest a-q6-forbidden-policy-stays-compared
  ;; Run one's decision closes refused (its sealed terminal, as the runner
  ;; sealed it); run two, on the same inputs, reads it as its predecessor
  ;; from the stream and Q6 forbids run one's key.
  (let [fx (route/fixture co-cited)
        dir (route/temp-dir "q4-stream-")
        one (:record (decide! fx))
        one-terminal (previous-run/terminal
                      {:run-id "one" :started-at "2026-10-15T10:00:00Z"
                       :decision (:decision one)
                       :downstream {:kind :reading-policy-execution-semantics-owed}})
        _ (previous-run/start! dir "one" "2026-10-15T10:00:00Z")
        _ (previous-run/close! dir one-terminal "tick-run-record-one.edn")
        {:keys [record]} (decide! fx (previous-run/predecessor dir "two" "2026-10-15T11:00:00Z"))
        c (q4-of record)
        forbidden (get-in record [:decision :selection-certificate :q6 :forbidden-keys])]
    (is (= 1 (count forbidden)))
    ;; counts restated for the co-cited reading's three policies (4089b46f3)
    (is (= 3 (count (get-in record [:decision :selection-certificate :preference-receipts])))
        "every policy was scored and certified")
    (is (= 3 (count (:compared c)) (count (:policies c))) "the refused policy stays compared")
    (is (every? (set (:compared c)) forbidden))
    (is (= {:risk 3 :ambiguity 3 :information-gain 3} (:counts c)))
    (is (true? (holds? record)))))

(deftest mixed-horizons-hold-under-the-per-step-normalization
  ;; the co-cited reading compares horizon-2 and horizon-3 policies in one
  ;; G selection (before 4089b46f3 the p/a + p/c read did, through its
  ;; retraction policy)
  (let [{:keys [record calls]} (decide! (route/fixture co-cited))
        c (q4-of record)]
    (is (= 1 calls))
    (is (= :certified (:status c)))
    (is (= #{2 3} (set (per-policy c :horizon))))
    (is (every? (fn [p] (= (vec (range (:horizon p))) (:preference-steps p) (:graded-steps p)))
                (:policies c)))
    (is (true? (holds? record)))
    (let [export (facts/facts-for-record record "r" {})]
      (is (= #{2 3} (set (map #(% "horizon") ((:facts export) "policyPreferences")))))
      (is (= :pass (verdict export))))
    (testing "the same horizons as raw cumulative sums are not comparable"
      (let [raw (reseal record #(mapv raw-cumulative %))]
        (is (= :certified (:status (q4-of raw))))
        (is (= #{{:law :raw-cumulative :version 1}} (set (per-policy (q4-of raw) :normalization))))
        (is (false? (holds? raw)))
        (is (= :fail (verdict (facts/facts-for-record raw "r" {}))))))
    (testing "two laws in one comparison"
      (let [mixed (reseal record #(r0 % raw-cumulative))]
        (is (= :certified (:status (q4-of mixed))))
        (is (false? (holds? mixed)))))))

(defn- zero-information-gain
  "RECORD with the first receipt's information gain 0, consistently: raw
  sum, normalized term, recorded term, and the G both the receipt and the
  compared certificate row carry."
  [record]
  (let [receipt (get-in record [:decision :selection-certificate :preference-receipts 0])
        delta (get-in receipt [:normalization :terms :information-gain])
        pid (:policy-id receipt)
        row? #(= pid (nth (prefix-admission/candidate-key (:id %)) 2 nil))
        r (update-in record [:decision :selection-certificate :candidates]
                     (fn [rows] (mapv #(if (row? %) (update % :g + delta) %) rows)))]
    (reseal r #(r0 % (fn [x] (-> x
                                 (assoc-in [:normalization :raw :information-gain] 0.0)
                                 (assoc-in [:normalization :terms :information-gain] 0.0)
                                 (assoc-in [:normalization :components :progress :raw
                                            :information-gain] 0.0)
                                 (assoc-in [:normalization :components :progress :terms
                                            :information-gain] 0.0)
                                 (assoc-in [:g-terms :information-gain] 0.0)
                                 (update :g + delta)))))))

(deftest forged-and-lost-evidence-is-refused
  (let [{:keys [record]} (decide! (route/fixture co-cited))]
    (doseq [[label f reason]
            [[:missing-term #(r0 % (fn [r] (update r :g-terms dissoc :information-gain))) nil]
             [:nonfinite-term #(r0 % (fn [r] (assoc-in r [:g-terms :risk] ##NaN))) nil]
             [:competing-c #(r0 % (fn [r] (assoc-in r [:preference 2 [0 false]] 0.5)))
              :preference-not-recomputable]
             [:lost-authority #(r0 % (fn [r] (dissoc r :authority))) :preference-authority-lost]
             [:horizon-not-authority's #(r0 % (fn [r] (assoc-in r [:authority :model-horizon] 3)))
              :horizon-not-the-authority's]
             [:live-c-selected #(r0 % (fn [r] (assoc r :live-c {:role :selection :selected true})))
              :live-c-not-diagnostic]
             [:receipt-for-another-g #(r0 % (fn [r] (update r :g + 1.0)))
              :receipt-not-bound-to-compared-g]
             [:compared-without-receipt (comp vec rest) :compared-policy-without-receipt]
             [:two-receipts-one-policy #(conj (vec %) (first %)) :competing-receipts]
             [:normalization-absent #(r0 % (fn [r] (dissoc r :normalization))) :normalization-absent]
             [:normalization-scorer-absent
              #(r0 % (fn [r] (assoc r :normalization {:status :absent}))) :normalization-absent]
             [:normalization-unknown-law
              #(r0 % (fn [r] (assoc-in r [:normalization :declaration :law] :per-step-capacity)))
              :normalization-unrecognized]
             [:normalization-unknown-version
              #(r0 % (fn [r] (assoc-in r [:normalization :declaration :version] 2)))
              :normalization-unrecognized]
             [:normalization-inputs-not-the-receipt's
              #(r0 % (fn [r] (assoc-in r [:normalization :declaration :horizon-steps] 3)))
              :normalization-inputs-not-the-receipt's]
             [:normalization-raw-sums-edited
              #(r0 % (fn [r] (update-in r [:normalization :raw :risk] * 2.0)))
              :normalization-not-bound-to-g-terms]
             [:normalized-terms-not-the-compared-g
              #(r0 % (fn [r] (update-in r [:normalization :terms :risk] + 1.0)))
              :normalization-not-bound-to-g-terms]
             [:recorded-term-not-the-normalized-one
              #(r0 % (fn [r] (update-in r [:g-terms :risk] + 1.0)))
              :normalization-not-bound-to-g-terms]]]
      (testing (name label)
        (let [forged (reseal record f)]
          (if reason
            (is (= [:not-recomputable reason] ((juxt :status :reason) (q4-of forged))))
            (is (= :certified (:status (q4-of forged)))))
          (is (not (true? (holds? forged))) "never a pass"))))
    (testing "a zero term is evaluated, not absent"
      (let [forged (zero-information-gain record)]
        (is (= :certified (:status (q4-of forged))))
        (is (= 0.0 (get-in forged [:decision :selection-certificate :preference-receipts 0
                                   :g-terms :information-gain])))
        (is (true? (holds? forged)))))
    (testing "omitted, extra and foreign policy records"
      (let [c (q4-of record)
            [a b] (:policies c)
            foreign (assoc b :policy-key (assoc (:policy-key b) 2 "p/foreign"))]
        (doseq [[label policies] [[:omitted [a]] [:extra [a b b]] [:foreign [a foreign]]]]
          (testing (name label)
            (let [forged (q4/seal (assoc (dissoc c :sha256) :policies policies))]
              (is (false? (q4/lean-q4 forged)) "Q4 fails on the records")
              (is (= :q4-carrier-not-bound-to-record
                     (:reason (q4/verify-record
                               (assoc-in record [:decision :selection-certificate :q4] forged))))))))))
    (testing "an unbound or edited carrier"
      (is (= :q4-carrier-tampered
             (:reason (q4/verify-record (assoc-in record [:decision :selection-certificate :q4 :policies 0 :horizon] 3)))))
      (is (= :q4-carrier-not-bound-to-record
             (:reason (q4/verify-record
                       (update-in record [:decision :selection-certificate :preference-receipts 0 :g-terms :risk] + 1.0)))))
      (is (= :q4-carrier-absent
             (:reason (q4/verify-record (update-in record [:decision :selection-certificate] dissoc :q4))))))))
