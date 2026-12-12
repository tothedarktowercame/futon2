(ns futon2.aif.outcome-modality-scoring-test
  "Q9 build 3 (AUTH-q9-task-choice-factorized-c-2026-12-12): the one scorer
  place (observation-model :exact-enumeration :score) sums over the two
  outcome modalities. The schedule entry is {:completion c1 :relevance c2}
  (outcome-modalities/modality-entry of cascade-shape-g/
  ruled-terminal-distribution, i.e. the normalised seeds from
  outcome-modality-seeds); the chance is the exact product of the
  per-modality chances, the want term the sum of the per-modality -ln
  chances, and the risk the sum of the per-modality risks.

  Every value below is driven through the public observation-model query on
  a real cascade-shape-g/class-emission-model; the expected values are
  recomputed from the code's own seed function, not copied from it."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.cascade-shape-g :as shape]
            [futon2.aif.factorized-preference-sut :as sut]
            [futon2.aif.observation-model :as om]
            [futon2.aif.outcome-modalities :as modalities]
            [futon2.aif.outcome-modality-seeds :as seeds]
            [futon2.aif.want-free-energy :as wfe]))

(def target "T")
(def accepted [target :accepted])

(defn- close? [a b eps] (< (Math/abs (- (double a) (double b))) eps))

(defn- model
  "Horizon-1 class-emission model on the ruled terminal: reaching ACCEPTED
  emits TARGET-CLASS, not reaching it emits :stop-the-line, or the
  NO-ACCEPTANCE-ENDING when one is given (the stopping policy's null)."
  ([target-class] (model target-class nil))
  ([target-class no-acceptance-ending]
   (cond-> (shape/class-emission-model target #{accepted} #{accepted} 1 target-class
                                       {:status :synthetic :source "Q9 build 3 scorer test"})
     no-acceptance-ending (assoc :no-acceptance-ending no-acceptance-ending))))

(defn- score [m belief]
  (let [r (om/query m {:op :score :belief belief :tau 1 :target target})]
    (is (= :computed (:status r)) (pr-str (dissoc r :model)))
    r))

(def entry
  "The schedule entry recomputed from the seed function (receipt 4001)."
  (let [{:keys [completion-normalized relevance-normalized]}
        (seeds/seeds seeds/authorised-calibration)]
    {:completion completion-normalized :relevance relevance-normalized}))

(deftest the-schedule-entry-is-the-normalised-seeds
  (is (= entry (get-in (model :focused) [:class-preference 1])))
  (is (= {:completion {:completed 44/61 :stopped 6/61 :not-yet-evaluated 11/61}
          :relevance {:focused 3/11 :related 3/22 :unrelated 1/11 :not-observed 1/2}}
         entry)
      "PRINTED from seeds/seeds at the 11-01 calibration (kernel 12/25 6/25 4/25 3/25, null 22/100)"))

(deftest deterministic-completed-unrelated-emission
  ;; C1(completed) * C2(unrelated) = 44/61 * 1/11 = 4/61; want = risk = G =
  ;; -ln(44/61) - ln(1/11) = ln(61/4) = 2.72458 (was ln 23 under the flat
  ;; 11/23 7/23 1/23 1/23 3/23; the design report's ln(77/8) used the
  ;; superseded seeds).
  (let [r (score (model :unrelated) {#{accepted} 1})]
    (is (= {:unrelated 1} (:prediction r)))
    (is (= 4/61 (:chance r)) "exact rational product of the two modality chances")
    (is (close? (Math/log (/ 61.0 4.0)) (:want-term r) 1e-12))
    (is (close? (Math/log (/ 61.0 4.0)) (:risk r) 1e-12))
    (is (close? (Math/log (/ 61.0 4.0)) (:g r) 1e-12))
    (is (= 0.0 (:ambiguity r)))))

(deftest stopping-emissions-pay-their-relevance-cost
  (testing "the stopping policy's null emission: C1(not-yet-evaluated) * C2(not-observed)"
    ;; 11/61 * 1/2 = 11/122; G = ln(122/11) = 2.40613 (was ln(23/3)). The
    ;; relevance factor -ln(1/2) = ln 2 is paid: every modality emits every
    ;; epoch.
    (let [r (score (model :focused :ending/not-yet-evaluated) {#{} 1})]
      (is (= {:ending/not-yet-evaluated 1} (:prediction r)))
      (is (= 11/122 (:chance r)))
      (is (close? (Math/log (/ 122.0 11.0)) (:want-term r) 1e-12))
      (is (close? (Math/log (/ 122.0 11.0)) (:g r) 1e-12))))
  (testing "a pick that never reaches acceptance: C1(stopped) * C2(not-observed)"
    ;; 6/61 * 1/2 = 3/61; G = ln(61/3) = 3.01226 (was ln 23).
    (let [r (score (model :focused) {#{} 1})]
      (is (= {:stop-the-line 1} (:prediction r)))
      (is (= 3/61 (:chance r)))
      (is (close? (Math/log (/ 61.0 3.0)) (:g r) 1e-12)))))

(deftest product-sum-property
  (testing "wantTerm_prod on the seeds entry (shape of want_free_energy_test.clj:118):
           for a prediction that factorises, the sum of the per-modality want
           terms is the want term of the product against C1 x C2"
    (let [w1 (:completion entry)
          w2 (dissoc (:relevance entry) :not-observed)
          q1 {:completed 1 :stopped 0 :not-yet-evaluated 0}
          q2 {:focused 1/2 :related 1/4 :unrelated 1/4}
          w-prod (wfe/want-effect-prod w1 w2)
          q-prod (into {} (for [[a pa] q1 [b pb] q2] [[a b] (* pa pb)]))]
      (is (== 1 (reduce + 0 (vals q-prod))))
      (is (close? (+ (wfe/want-term q1 w1) (wfe/want-term q2 w2))
                  (wfe/want-term q-prod w-prod)
                  1e-12))))
  (testing "the scorer's terms are the per-modality sums on its own prediction's marginals"
    (let [r (score (model :focused) {#{accepted} 1/2 #{} 1/2})
          q (:prediction r)
          {q1 :completion q2 :relevance} (modalities/marginals q)
          w1 (select-keys (:completion entry) (keys q1))
          w2 (select-keys (:relevance entry) (keys q2))
          kl (fn [dist pref] (reduce + 0.0 (for [[o p] dist :when (pos? p)]
                                              (* (double p) (Math/log (/ (double p) (double (get pref o))))))))]
      (is (= {:focused 1/2 :stop-the-line 1/2} q))
      (is (= (* (wfe/chance q1 w1) (wfe/chance q2 w2)) (:chance r))
          "chance = prod_m chance(q_m, C_m), exact")
      (is (= 425/2684 (:chance r))
          "(1/2*44/61 + 1/2*6/61) * (1/2*3/11 + 1/2*1/2) = 25/61 * 17/44")
      (is (close? (+ (wfe/want-term q1 w1) (wfe/want-term q2 w2)) (:want-term r) 1e-12))
      (is (close? (+ (kl q1 w1) (kl q2 w2)) (:risk r) 1e-12)
          "risk = sum of per-modality D_KL (Lean OutcomeModalities.risk_prod's sum)")
      (testing "this prediction is correlated across the modalities (Lean correlated_risk_ne_sum):
               the per-modality product is not the joint chance under C1 x C2"
        (let [joint (reduce + 0 (for [[o p] q]
                                  (let [{:keys [completion relevance]} (modalities/project o)]
                                    (* p (get-in entry [:completion completion])
                                       (get-in entry [:relevance relevance])))))]
          (is (= 15/122 joint))
          (is (not= joint (:chance r))))))))

(deftest five-outcome-cost-order-equals-the-kernels
  (let [kernel (:probabilities (sut/kernel seeds/authorised-calibration))
        null-rule (get-in (seeds/seeds seeds/authorised-calibration)
                          [:completion :not-yet-evaluated])
        kernel-mass (assoc kernel :ending/not-yet-evaluated null-rule)
        cost {:focused (:g (score (model :focused) {#{accepted} 1}))
              :related (:g (score (model :related) {#{accepted} 1}))
              :unrelated (:g (score (model :unrelated) {#{accepted} 1}))
              :stop-the-line (:g (score (model :focused) {#{} 1}))
              :ending/not-yet-evaluated
              (:g (score (model :focused :ending/not-yet-evaluated) {#{} 1}))}
        by-cost (sort-by cost (keys cost))]
    (is (= [:focused :related :ending/not-yet-evaluated :unrelated :stop-the-line] by-cost)
        "cheap -> expensive: focused, related, null, unrelated, stopped")
    (is (= by-cost (sort-by (comp - kernel-mass) (keys kernel-mass)))
        "the scorer's order is the 11-01 kernel's (12/25 > 6/25 > 22/100 > 4/25 > 3/25)")
    (testing "cost differences are the kernel's: one constant (ln 2 + ln Z) for every ending"
      (let [offsets (map (fn [o] (- (cost o) (- (Math/log (double (kernel-mass o))))))
                         (keys cost))]
        (is (every? #(close? (first offsets) % 1e-12) offsets))))))
