(ns futon2.aif.generic.action-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.action :as action]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.free-energy :as free-energy]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.posterior :as posterior]
            [futon2.aif.generic.precision :as precision]
            [futon2.aif.generic.trial :as trial]))

(def policies [[0 0] [0 1] [1 0] [1 1]])

(defn- exact-interval [value]
  {:lo value :hi value :error-bound 0 :convergence :exact})

(deftest lookup-capable-rows-must-be-clojure-maps
  (let [row (java.util.HashMap. {:lo 1 :hi 1})]
    (is (thrown-with-msg? AssertionError #"Assert failed: \(every\? map\? posterior\)"
                          (#'action/sum-endpoint [row] [[0]] 0 0 :lo)))
    (is (thrown-with-msg? AssertionError #"Assert failed: \(or .*\(every\? map\? \(:posterior posterior-result\)\)"
                          (action/action-mass {:posterior [row]} [[0]] 0 1)))
    (is (thrown-with-msg? AssertionError #"Assert failed: \(every\? map\? masses\)"
                          (#'action/dominates-all? [row] 0)))
    (is (thrown-with-msg? AssertionError #"Assert failed: \(every\? map\? masses\)"
                          (#'action/dominated? [row] 0)))
    (is (thrown-with-msg? AssertionError #"Assert failed: \(every\? .*\(map\? mass\)"
                          (#'action/degenerate-equal? [row] [0])))))

(deftest degenerate-equal-checks-indices-before-rows
  (let [masses [(exact-interval 1)]]
    (doseq [index [0.0 -1 (count masses)]]
      (is (thrown-with-msg? AssertionError #"Assert failed: \(every\? \(fn \[a\] \(and \(int\? a\)"
                            (#'action/degenerate-equal? masses [index]))
          (str "index " index)))))

(deftest sum-endpoint-checks-unmatched-rows
  (is (thrown-with-msg? AssertionError #"Assert failed: \(every\? .*exact-rational\?"
                        (#'action/sum-endpoint [{:lo 1} {:lo nil}] [[0] [1]] 0 0 :lo))))

(deftest sum-endpoint-checks-the-requested-end
  (is (thrown-with-msg? AssertionError #"Assert failed: \(every\?" (#'action/sum-endpoint [{}] [[0]] 0 0 :lo)))
  (is (thrown-with-msg? AssertionError #"Assert failed: \(every\?" (#'action/sum-endpoint [{:lo nil}] [[0]] 0 0 :lo)))
  (is (thrown-with-msg? AssertionError #"Assert failed: \(every\?" (#'action/sum-endpoint [{}] [[0]] 0 0 :hi)))
  (is (thrown-with-msg? AssertionError #"Assert failed: \(every\?" (#'action/sum-endpoint [{:hi nil}] [[0]] 0 0 :hi)))
  (is (thrown-with-msg? AssertionError #"Assert failed: \(every\?" (#'action/sum-endpoint [{:lo 0}] ['(0)] 0 0 :lo)))
  (is (= 1/2 (#'action/sum-endpoint [{:lo 1/2}] [[0]] 0 0 :lo))))

(deftest action-mass-checks-the-posterior-before-summing
  (let [mass #(action/action-mass {:posterior [%]} [[0]] 0 1)]
    (is (thrown-with-msg? AssertionError #"Assert failed: \(or" (mass {:hi 1})))
    (is (thrown-with-msg? AssertionError #"Assert failed: \(or" (mass {:lo 0})))
    (is (thrown-with-msg? AssertionError #"Assert failed: \(or" (mass {:lo nil :hi 1})))
    (is (thrown-with-msg? AssertionError #"Assert failed: \(or" (mass {:lo 0 :hi nil})))
    (is (thrown-with-msg? AssertionError #"Assert failed: \(or" (mass {:lo 1 :hi 0})))
    (is (thrown-with-msg? AssertionError #"Assert failed: \(or" (mass {:lo 0.0 :hi 1})))
    (is (thrown-with-msg? AssertionError #"Assert failed: \(or" (mass {:top true}))))
  (let [refusal {:status :refused :reason :fuel}]
    (is (= refusal (action/action-mass refusal [[0]] 0 1)))))

(deftest comparison-helpers-check-mass-rows
  (doseq [row [{:hi 1}
               {:lo 0}
               {:lo nil :hi 1}
               {:lo 0 :hi nil}
               {:lo 1 :hi 0}
               {:lo 0 :hi 1.0}
               {}]]
    (let [masses [(exact-interval 1) row]]
      (is (thrown-with-msg? AssertionError #"Assert failed: \(every\?" (#'action/dominates-all? masses 0)))
      (is (thrown-with-msg? AssertionError #"Assert failed: \(every\?" (#'action/dominated? masses 0)))
      (is (thrown-with-msg? AssertionError #"Assert failed: \(every\?" (#'action/degenerate-equal? masses [1])))))
  (is (thrown-with-msg? AssertionError #"Assert failed: \(every\?" (#'action/degenerate-equal? [{}] [0])))
  (is (#'action/degenerate-equal? [(exact-interval 1) {}] [0])))

(deftest exact-action-masses-select-the-dominant-action
  (let [posterior {:posterior (mapv exact-interval [1/2 1/4 1/8 1/8])}
        at-zero (action/action-mass posterior policies 0 2)
        at-one (action/action-mass posterior policies 1 2)]
    (is (= [[3/4 3/4] [1/4 1/4]]
           (mapv (fn [mass] [(:lo mass) (:hi mass)]) at-zero)))
    (is (= [[5/8 5/8] [3/8 3/8]]
           (mapv (fn [mass] [(:lo mass) (:hi mass)]) at-one)))
    (is (= {:status :selected :action 0 :witness :interval-dominance}
           (action/select-action at-zero)))
    (is (= 0 (:action (action/select-action at-one))))))

(deftest overlapping-masses-remain-indeterminate
  (let [masses [{:lo 2/5 :hi 3/5} {:lo 2/5 :hi 3/5}]]
    (is (= {:status :indeterminate :reason :action-masses-overlap
            :candidates [0 1]}
           (action/select-action masses)))))

(deftest dominated-action-is-not-a-candidate
  (let [masses [{:lo 2/5 :hi 3/5} {:lo 7/20 :hi 11/20} {:lo 0 :hi 1/10}]
        result (action/select-action masses)]
    (is (= :indeterminate (:status result)))
    (is (= [0 1] (:candidates result)))))

(deftest degenerate-equal-leaders-are-all-selected
  (is (= {:status :selected-tied :actions [0 1]
          :witness :exact-equal-masses}
         (action/select-action [{:lo 1/2 :hi 1/2} {:lo 1/2 :hi 1/2}]))))

(deftest all-zero-posterior-selects-every-action
  (let [posterior {:posterior [(exact-interval 0) (exact-interval 0)]
                   :all-weights-zero true}
        masses (action/action-mass posterior [[0] [1]] 0 2)]
    (is (= [[0 0] [0 0]]
           (mapv (fn [mass] [(:lo mass) (:hi mass)]) masses)))
    (is (= {:status :selected-tied :actions [0 1] :all-weights-zero true
            :witness :ennreal-zero-div}
           (action/select-action masses)))))

(def arithmetic-model
  {:states [:s0 :s1] :observations [:o0 :o1] :actions [:u0 :u1]
   :A [[9/10 1/10] [1/5 4/5]]
   :B [[[4/5 1/5] [1/10 9/10]] [[1/5 4/5] [9/10 1/10]]]
   :D [3/4 1/4] :C [[9/10 1/10] [9/10 1/10] [9/10 1/10]]
   :E {:weights [1 1 1 1]} :beta-prior 1 :delta-beta 1/16
   :novelty [[0 0] [0 0]]
   :horizon 2 :preference-extension :repeat-last})

(defn- real-inputs []
  (let [observations [(model/received :said 0) (model/received :said 1)]
        ps (model/enumerate-policies (:actions arithmetic-model) 2)]
    {:policies ps
     :fs (mapv (fn [policy]
                 (free-energy/free-energy 20 arithmetic-model policy observations 1)) ps)
     :gs (mapv (fn [policy]
                 (efe/expected-free-energy 20 arithmetic-model policy observations 1)) ps)}))

(defn- real-masses [fuel]
  (let [{:keys [policies fs gs]} (real-inputs)
        settled (precision/settle-precision fuel arithmetic-model fs gs 1 {} 1/16)
        enclosure (posterior/policy-posterior-over-bracket
                   fuel arithmetic-model (:beta-bracket settled) fs gs)]
    (action/action-mass enclosure policies 1 2)))

(defn- width [interval]
  (- (:hi interval) (:lo interval)))

(defn- overlaps? [left right]
  (and (<= (:lo left) (:hi right)) (<= (:lo right) (:hi left))))

(deftest real-model-masses-shrink-with-fuel
  (let [coarse (real-masses 8)
        fine (real-masses 20)
        outcome (action/select-action fine)]
    (is (every? true? (mapv (fn [fine-mass coarse-mass]
                              (< (width fine-mass) (width coarse-mass)))
                            fine coarse)))
    (is (contains? #{:selected :selected-tied :indeterminate} (:status outcome)))))

(deftest bracket-action-masses-overlap-sampled-point-masses
  (let [{:keys [policies fs gs]} (real-inputs)
        settled (precision/settle-precision 20 arithmetic-model fs gs 1 {} 1/16)
        bracket (:beta-bracket settled)
        a (first bracket)
        b (second bracket)
        betas [a (/ (+ a b) 2) b]
        enclosure (posterior/policy-posterior-over-bracket
                   20 arithmetic-model bracket fs gs)
        bracket-masses (action/action-mass enclosure policies 1 2)]
    (doseq [beta betas]
      (let [point (posterior/policy-posterior 20 arithmetic-model beta fs gs)
            point-masses (action/action-mass point policies 1 2)]
        (is (every? true? (mapv overlaps? bracket-masses point-masses)))))))

(deftest trial-step-carries-action-and-stops-at-learning
  (let [ps (model/enumerate-policies (:actions arithmetic-model) 2)
        raw (assoc arithmetic-model
                   :E {:policies ps :weights [1 1 1 1]})
        begun (trial/begin raw)
        first-step (trial/step 20 begun (model/received :said 0))
        second-step (trial/step 20 (:state first-step) (model/received :said 1))]
    (is (= :ok (:status second-step)))
    (is (nil? (:reason second-step)))
    (is (map? (get-in second-step [:state :action])))
    (is (map? (get-in second-step [:state :posterior-enclosure])))))

(deftest tie-certificate-compares-multisets-of-supported-policies
  (let [overlap {:status :indeterminate :reason :action-masses-overlap
                 :candidates [0 1]}
        ;; The two actions have the same supported policies in opposite order.
        ;; Index 3 has zero support and contributes nothing.
        signatures {0 [0 1 2] 1 [0 1 2] 2 [1 0 1]
                    4 [1 0 1] 5 [0 1 2] 6 [0 1 2]}
        ps [[0 0] [0 1] [0 2] [0 3] [1 0] [1 1] [1 2] [1 3]]
        certify #(action/certify-tie overlap ps 0 %)]
    (is (= {:status :selected-tied :actions [0 1]
            :witness :certified-equal-signatures}
           (certify signatures)))
    (is (= overlap (certify (dissoc signatures 6))) "Multiplicity matters")
    (is (= overlap (certify (assoc signatures 4 [0 0 1]))) "F class matters")
    (is (= overlap (certify (assoc signatures 4 [1 1 1]))) "G class matters")
    (is (= overlap (certify (assoc signatures 4 [1 0 2]))) "Habit matters")))
