(ns futon2.aif.wm.reading-model-contracts-test
  "The Q5 one-selector route consumes the certified precision and preference
  contracts: reading-policy-preference certifies every scored record's one C
  and reading-policy-precision decides beta continuity over the identity of
  what was scored, both before the one selector call. A refusal from either
  abstains typed with the selector never called."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.cascade-shape-g :as shape-g]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.learning-trial-ledger :as ledger]
            [futon2.aif.reading-policy-precision :as precision]
            [futon2.aif.wm.family-selection :as family-selection]
            [futon2.aif.wm.reading-family-decision-test :as rfd]
            [futon2.test-support.class-history :as class-history])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(use-fixtures :once hermetic/with-hermetic-stores
              ;; CONSTRUCTED fixtures (see test/fixtures/reading-model-contracts/):
              ;; one retained terminal run record per reading policy this
              ;; namespace scores (the three M-current cascades of the
              ;; [["p/a" "p/c"] "p/b"] reading), each ended :focused so class
              ;; F's observation is possible and the tick computes instead of
              ;; abstaining on :class-free-energy-unavailable (a8a4caec6 /
              ;; bfcb2484b).
              (partial class-history/with-class-history
                       ["test/fixtures/reading-model-contracts/tick-run-record-2026-12-10-class-history-fixture-ab.edn"
                        "test/fixtures/reading-model-contracts/tick-run-record-2026-12-10-class-history-fixture-cb.edn"
                        "test/fixtures/reading-model-contracts/tick-run-record-2026-12-10-class-history-fixture-acb.edn"]))
(use-fixtures :each
  (fn [run]
    (with-redefs [ledger/default-root
                  (.getPath (.toFile (Files/createTempDirectory
                                      "reading-contracts-ledger-"
                                      (make-array FileAttribute 0))))]
      (run))))

(def makeup-path
  "The zero-arg state/load-makeup reads a scratch path under the hermetic test
  root (b13461d2e), which refuses :makeup-unavailable when the R20 precision
  carry asks for the outer makeup; supply the committed fixture makeup
  explicitly (a copy of data/wm-learning/outer-makeup.edn, as
  outer-menu-test does)."
  (.getPath (io/resource "futon2/fixtures/outer-menu-makeup.edn")))

(defn- run-decision
  "One production decision for M-current, optionally after PREDECESSOR (a
  previous decision), counting selector calls."
  ([fx] (run-decision fx nil))
  ([fx predecessor]
   (#'rfd/decide fx [(get-in fx [:rows :current])] {"M-current" 1}
                 (merge {:outer/makeup-path makeup-path}
                        (when predecessor
                          {:token-belief-predecessor-trace {:decision predecessor}})))))

(defn- cert [result] (get-in result [:decision :selection-certificate]))

(defn- refused-with [result]
  (let [r (get-in result [:decision :refusals 0])]
    [(:kind r) (:certification-kind r) (get-in r [:carry :reason])]))

(deftest certified-contracts-are-consumed
  (let [fx (#'rfd/fixture [["p/a" "p/c"] "p/b"])
        result (run-decision fx)
        c (cert result)
        carry (:reading-precision-carry c)]
    (is (= 1 (:futon2.aif.wm.reading-family-decision-test/selector-calls result)))
    (testing "precision: a sealed module receipt, consumed as the selector's beta"
      (is (= :wm/r20-reading-precision-v1 (:schema carry)))
      (is (precision/intact? carry))
      (is (= :computed (:status carry)))
      (is (= :r20-beta-from-valence (:authority carry)))
      ;; 6a36b6006: certification passes :beta-posterior to family selection.
      (is (= (:beta-posterior carry) (get-in result [:decision :beta :value])))
      (is (= (:identity carry) (:reading-precision-identity c))))
    (testing "preference: one certified receipt per scored record, live C diagnostic only"
      (is (= (count (:candidates c)) (count (:preference-receipts c))))
      (is (every? #(= :certified (:status %)) (:preference-receipts c)))
      (is (every? #(= {:role :diagnostic-only :selected false} (:live-c %))
                  (:preference-receipts c)))
      (is (= (set (map (comp :id :id) (:candidates c)))
             (set (map :policy-id (:preference-receipts c))))))))

(deftest identity-drift-is-recorded-as-r20-evidence
  ;; 6a36b6006 retains identity drift as evidence instead of refusing selection.
  (let [fx (#'rfd/fixture [["p/a" "p/c"] "p/b"])
        first-run (:decision (run-decision fx))
        first-carry (:reading-precision-carry (:selection-certificate first-run))]
    (testing "the same scored family records continuity"
      (let [r (run-decision fx first-run)]
        (is (= false (get-in (cert r) [:reading-precision-carry :identity-changed])))
        (is (= (:identity first-carry)
               (get-in (cert r) [:reading-precision-carry :previous-identity])))
        (is (= 1 (:futon2.aif.wm.reading-family-decision-test/selector-calls r)))))
    (testing "theta-only learning leaves the identity whole"
      (let [r (with-redefs [ledger/pattern-theta
                            (fn [_] {:status :recorded-trials :theta 13/16 :trials-count 7
                                     :successes 6 :identities [] :targets ["M-current"]})]
                (run-decision fx first-run))]
        (is (not= (map :g (get-in first-run [:selection-certificate :candidates]))
                  (map :g (:candidates (cert r))))
            "the theta change reached the scored G")
        (is (= false (get-in (cert r) [:reading-precision-carry :identity-changed])))
        (is (= (:identity first-carry)
               (get-in (cert r) [:reading-precision-carry :previous-identity])))))
    (testing "a scorer version change is recorded and still selects"
      (let [r (with-redefs [shape-g/scorer-version :wm/cascade-shape-g-score-policy-v2]
                (run-decision fx first-run))
            carry (:reading-precision-carry (cert r))]
        (is (= 1 (:futon2.aif.wm.reading-family-decision-test/selector-calls r)))
        (is (= true (:identity-changed carry)))
        (is (= (:identity first-carry) (:previous-identity carry)))
        (is (not= (:previous-identity carry) (:identity carry)))))
    (testing "a kernel version change is recorded and still selects"
      (let [r (with-redefs [family-selection/kernel-version :co-application-frontier-theta-v2]
                (run-decision fx first-run))
            carry (:reading-precision-carry (cert r))]
        (is (= 1 (:futon2.aif.wm.reading-family-decision-test/selector-calls r)))
        (is (= true (:identity-changed carry)))
        (is (= (:identity first-carry) (:previous-identity carry)))
        (is (not= (:previous-identity carry) (:identity carry)))))))

;; Retired 2026-12-12 (kimi-7, E-kimi-task-650): the deftest
;; refused-precision-authority-never-selects pinned the reading-family
;; carry-beta continuity check — a tampered receipt refused
;; :previous-receipt-tampered and an old q0/class receipt refused
;; :old-class-q0-model-identity. Those refusals lived in
;; reading-policy-precision/carry-beta, which has had no src caller since
;; 4f0a9f9c0 (the precision carry is now consumed as R20 evidence, not
;; gated), so its four assertions stayed red by construction. The live
;; integrity check is the R20 valence carry read by
;; affective-level/carried-valence-prior: a tampered, foreign or old-schema
;; predecessor is now a typed refusal at the want-step precision, pinned by
;; tampered-valence-carry-is-caught-by-the-sealed-terminal,
;; carried-valence-prior-refuses-a-foreign-terminal,
;; carried-valence-prior-refuses-an-old-schema-carry,
;; want-selection-precision-refuses-a-tampered-predecessor and
;; tamper-failure-carries-forward-through-the-next-honest-terminal in
;; futon2.aif.affective-level-test, and
;; unreadable-carried-q-is-a-typed-failure in
;; futon2.aif.r20-reading-beta-test.

(deftest refused-preference-authority-never-selects
  (let [fx (#'rfd/fixture [["p/a" "p/c"] "p/b"])
        score shape-g/score-policy]
    (testing "an absent preference authority"
      (let [r (with-redefs [shape-g/score-policy
                            (fn [p] (update (score p) :scorer-result
                                            #(vary-meta % dissoc :cascade-scoring)))]
                (run-decision fx))]
        (is (= 0 (:futon2.aif.wm.reading-family-decision-test/selector-calls r)))
        (is (= [:model-contract-refused :preference-not-certified]
               (take 2 (refused-with r))))
        (is (= :preference-authority-absent
               (get-in r [:decision :refusals 0 :refusals 0 :kind])))))
    (testing "two C schedules"
      (let [r (with-redefs [shape-g/score-policy
                            (fn [p] (let [s (score p)]
                                      (update s :preference-at-each-step
                                              #(update % 1 (fn [d] (update-vals d (constantly (/ 1.0 (count d)))))))))]
                (run-decision fx))]
        (is (= 0 (:futon2.aif.wm.reading-family-decision-test/selector-calls r)))
        (is (= :competing-preferences
               (get-in r [:decision :refusals 0 :refusals 0 :kind])))))
    (testing "a G that is not the scorer's terms plus the stated fit"
      (let [r (with-redefs [shape-g/score-policy (fn [p] (update (score p) :g + 0.5))]
                (run-decision fx))]
        (is (= 0 (:futon2.aif.wm.reading-family-decision-test/selector-calls r)))
        (is (= :g-composition-mismatch
               (get-in r [:decision :refusals 0 :refusals 0 :kind])))))))

;; Retired 2026-11-03 (claude-2 review of F9c-a2): the deftest
;; identity-change-stays-refused-until-an-explicit-declaration pinned the
;; codex-68 ruling (b) that a changed reading-precision identity refuses until
;; a sealed operator beta declaration for the new identity is consumed.
;; 6a36b6006 retains identity drift as R20 evidence and selects; nothing in
;; src reads :reading-precision-declaration any more (the declare-beta path in
;; reading_policy_precision.clj is unreached). The new behaviour is pinned by
;; identity-drift-is-recorded-as-r20-evidence above.
