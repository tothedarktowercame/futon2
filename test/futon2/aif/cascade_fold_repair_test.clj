(ns futon2.aif.cascade-fold-repair-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.fold :as fold]
            [futon2.aif.fold-cascade :as cascade]
            [futon2.aif.fold-classical :as classical]
            [futon2.aif.full-loop-runner :as runner]))

(defn- recorded-entry [name]
  (:selected-entry
   (edn/read-string
    (slurp (str "test/fixtures/cascade-fold-repair/" name ".edn")))))

(defn- demonstrate [name expected-count]
  (let [entry (recorded-entry name)
        action (:action entry)
        construction (runner/construct-for-decision entry)
        raw (classical/classical-fold (:shown construction) construction)
        output (cascade/realize construction)]
    (is (= (:target action) (:mission construction)))
    (is (= (:precedence action) (:precedence construction)))
    (is (= (:interpretation-receipts action) (:interpretation-receipts construction)))
    (is (= expected-count (count (:policy-holes raw))))
    (is (false? (:ok (fold/validate-fold-output-v1 raw))))
    (is (= #{:policy-hole-free-missing :policy-hole-why-missing
             :policy-hole-obligation-id-missing}
           (set (map :finding (:findings (fold/validate-fold-output-v1 raw))))))
    (is (= (mapv :unfolded-pattern (:policy-holes raw))
           (mapv :unfolded-pattern (:policy-holes output))))
    (is (empty? (get-in output [:wiring :boxes])))
    (is (nil? (:coverage-score-delta output)))
    (is (false? (fold/closes? output)))))

(deftest recorded-compliance-through-production-fold
  (demonstrate "compliance" 1))

(deftest recorded-expressions-through-production-fold
  (demonstrate "expressions-of-interest" 3))

(deftest missing-grounded-context-still-fails-the-production-validator
  (let [entry (recorded-entry "expressions-of-interest")]
    (doseq [[label bad-entry]
            [[:missing-target (update entry :action dissoc :target)]
             [:missing-interpretation (assoc-in entry [:action :interpretation-receipts] {})]
             [:wrong-target-outputs
              (update-in entry [:action :precedence]
                         #(mapv (fn [p] (assoc p :produces #{["M-other" :wrong-output]})) %))]]]
      (testing (name label)
        (let [construction (runner/construct-for-decision bad-entry)
              output (cascade/realize construction)
              validation (fold/validate-fold-output-v1 output)]
          (is (false? (:ok validation)))
          (is (some #(= :policy-hole-obligation-id-missing (:finding %))
                    (:findings validation)))
          (is (= 3 (count (:policy-holes output))))
          (is (empty? (get-in output [:wiring :boxes])))
          (is (every? #(some #{:ungrounded-interpretation} (:construction-blockers %))
                      (:policy-holes output))))))))

(deftest duplicate-precedence-id-remains-ungrounded
  (let [entry (recorded-entry "expressions-of-interest")
        duplicate (first (get-in entry [:action :precedence]))
        entry (update-in entry [:action :precedence] conj duplicate)
        output (cascade/realize (runner/construct-for-decision entry))
        holes (:policy-holes output)
        ambiguous (filter #(= (str (:id duplicate)) (:unfolded-pattern %)) holes)]
    (is (= 4 (count holes)))
    (is (= 2 (count ambiguous)))
    (is (every? #(some #{:ungrounded-interpretation} (:construction-blockers %))
                ambiguous))
    (is (false? (:ok (fold/validate-fold-output-v1 output))))))
