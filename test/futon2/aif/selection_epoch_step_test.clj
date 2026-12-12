(ns futon2.aif.selection-epoch-step-test
  "R14 piece 5b: selection-canonical-g/epoch-step runs one click epoch of one
  policy from the GIVEN belief, and score runs every epoch through it."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.selection-canonical-g :as sg]))

(def chain-entry
  {:id :chain :patterns ["only-what-can-start-now"]
   :pick "T-1" :picks ["T-1" "T-2"]
   :relation-class :associated :relation-classes [:associated :focus]})
(def one-entry (-> chain-entry (dissoc :picks :relation-classes) (assoc :id :one)))
(def entries [chain-entry one-entry])
(def facts {"T-1" {:status :ready} "T-2" {:status :ready}})
(def r1-of (constantly {:status :unlinked}))

(defn- ctx [] (sg/scoring-context entries facts sg/interpretations r1-of))
(defn- scored [] (sg/score entries facts sg/interpretations r1-of 3))

(deftest epoch-step-reproduces-every-scored-epoch
  (let [c (ctx) out (scored)
        d (:belief c)]
    (doseq [[id row] (assoc (:by-id out) ::sg/stopping (:stopping out))]
      (let [qs (:ending-predictions row) bs (:epoch-beliefs row)
            n (if (= id :chain) 2 1)]
        (testing (str id ": epoch 1 from D")
          (is (= d (first bs)))
          (let [s (sg/epoch-step c d {:policy id :epoch 1})]
            (is (= (first qs) (:q s)))
            (is (= (second bs) (:belief-after s)))))
        ;; H1 held epoch (7bf98c71f): a padded epoch after a pick is the
        ;; empty action held under the last real epoch's model and target,
        ;; as score passes it ({:policy :stop :held {:model M :target T}}),
        ;; so it emits the last pick's q: :one [related related related],
        ;; :chain [related focused focused]. Only the stopping row's padded
        ;; epochs are the bare stop action ({:ending/not-yet-evaluated 1}).
        (let [last-real (when (not= id ::sg/stopping)
                          (sg/epoch-step c (nth bs (dec n)) {:policy id :epoch n}))
              held (when last-real
                     {:model (:model last-real) :target (:target last-real)})]
          (doseq [k (range 2 4)]
            (testing (str id ": epoch " k " from the row's epoch-" (dec k) " belief")
              (let [action (cond (<= k n) {:policy id :epoch k}
                                 held {:policy :stop :epoch k :held held}
                                 :else {:policy :stop :epoch k})
                    s (sg/epoch-step c (nth bs (dec k)) action)]
                (is (= (nth qs (dec k)) (:q s)))
                (is (= (nth bs k) (:belief-after s)))))))))))

(deftest epoch-step-starts-from-the-given-belief
  (let [c (ctx) out (scored)
        d (:belief c)
        b1 (second (get-in out [:by-id :chain :epoch-beliefs]))
        from-b1 (sg/epoch-step c b1 {:policy :chain :epoch 2})
        from-d (sg/epoch-step c d {:policy :chain :epoch 2})]
    (is (not= d b1) "epoch 1 moved the belief")
    (testing "pick 2 from epoch 1's belief, where [T-1 :can-begin] holds, emits pick 2's class"
      (is (= {:focused 1} (:q from-b1))))
    (testing "the same action from D: pick 2 never begins"
      (is (= {:stop-the-line 1} (:q from-d))))
    (testing "the empty action carries the given belief forward, not D"
      (is (not= (:belief-after (sg/epoch-step c b1 {:policy :stop :epoch 2}))
                (:belief-after (sg/epoch-step c d {:policy :stop :epoch 2})))))))

(deftest epoch-step-absences-and-refusals
  (let [c (ctx)
        refusal (fn [f] (try (f) nil (catch clojure.lang.ExceptionInfo e (:kind (ex-data e)))))]
    (is (= {:status :no-ending-prediction :epoch 2 :pick "T-2" :reason :previous-epoch-absent}
           (:q (sg/epoch-step c nil {:policy :chain :epoch 2}))))
    (is (= {:status :no-ending-prediction :epoch 3 :pick :no-pick :reason :previous-epoch-absent}
           (:q (sg/epoch-step c nil {:policy :stop :epoch 3}))))
    (is (= :no-epoch-candidate
           (:reason (:q (sg/epoch-step c (:belief c) {:policy :chain :epoch 3}))))
        "a chain has no third pick: epoch-step is not padding; score pads with :stop")
    (is (= :unknown-policy (refusal #(sg/epoch-step c (:belief c) {:policy :nope :epoch 1}))))
    (is (= :epoch-invalid (refusal #(sg/epoch-step c (:belief c) {:policy :chain :epoch 0}))))))

(deftest a-chains-later-pick-reads-the-chains-own-pattern-counts
  ;; ca062096f (2026-11-13): a pattern's unit on a chain's k-th pick starts
  ;; from the posterior its firings on the chain's EARLIER picks leave,
  ;; Beta(1 + n, 1). :chain fires only-what-can-start-now on T-1 at epoch 1
  ;; (T-1 is ready), so its T-2 unit starts at Beta(2, 1). Novelty is
  ;; cascade-coapply-g/beta-novelty, 1 / (2 (a + b)) (PatternThetaNovelty):
  ;;   Beta(1,1) -> 1/4   Beta(2,1) -> 1/6.
  ;; With theta 1 the want term and ambiguity do not read the counts, so
  ;; epoch 2's G rises by exactly the novelty it loses: 1/4 - 1/6 = 1/12.
  (let [c (ctx)
        d (:belief c)
        e1 (sg/epoch-step c d {:policy :chain :epoch 1})
        e2 (sg/epoch-step c (:belief-after e1) {:policy :chain :epoch 2})
        one (sg/epoch-step c d {:policy :one :epoch 1})
        ;; the same epoch-2 step with the chain's counts all Beta(1,1): what
        ;; 741ab5058 scored
        flat (update-in c [:opts :pattern-counts :chain] update-vals (constantly [1 1]))
        e2-flat (sg/epoch-step flat (:belief-after e1) {:policy :chain :epoch 2})]
    (testing "the counts are the chain's own :pattern-counts entry"
      (is (= {["only-what-can-start-now" "T-1"] [1 1] ["only-what-can-start-now" "T-2"] [2 1]}
             (get-in c [:opts :pattern-counts :chain]))))
    (testing "epoch 1 of the chain and the single pick keep Beta(1,1)"
      (is (= 1/4 (get-in e1 [:terms :novelty])))
      (is (= 1/4 (get-in one [:terms :novelty]))))
    (testing "the repeated pattern on pick 2 is less novel, so its G is higher"
      (is (= 1/6 (get-in e2 [:terms :novelty])))
      (is (= 1/4 (get-in e2-flat [:terms :novelty])))
      (is (< (Math/abs (- (- (:G e2) (:G e2-flat)) (/ 1.0 12))) 1e-12)))))
