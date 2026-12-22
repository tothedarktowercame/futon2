(ns futon2.aif.generic.precision-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.free-energy :as free-energy]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.precision :as precision]
            [futon2.aif.generic.transcendental :as transcendental]))

(defn- exact [value]
  {:top false :lo value :hi value :error-bound 0 :convergence :exact})

(def top-value {:top true})

(def base-model
  {:actions [:u0 :u1] :horizon 2 :beta-prior 1
   :E {:weights [1 1 1 1]}})

(deftest final-step-settles-exactly-at-prior
  (let [result (precision/settle-precision
                20 base-model (vec (repeat 4 (exact 0)))
                (vec (repeat 4 (exact 0))) 2 {})]
    (is (= [1 1] (:beta-bracket result)))
    (is (= [{:lo 0 :hi 0} {:lo 0 :hi 0}] (:error-at result)))))

(deftest all-policies-ruled-out-is-indeterminate
  (let [result (precision/settle-precision
                20 base-model (vec (repeat 4 top-value))
                (vec (repeat 4 (exact 0))) 1 {})]
    (is (= :indeterminate (:status result)))
    (is (= :exists-settled-hypothesis-fails (:reason result)))
    (is (nil? (:beta-bracket result)))))

(deftest equal-g-settles-at-beta-prior
  (let [fs (vec (repeat 4 (exact 0)))
        gs (vec (repeat 4 (exact 2)))
        result (precision/settle-precision 20 base-model fs gs 1 {})
        at-prior (precision/precision-error 20 base-model 1 fs gs)]
    (is (<= (first (:beta-bracket result)) 1 (second (:beta-bracket result))))
    (is (= :equal-prior (:convergence result)))
    (is (<= (:lo at-prior) 0 (:hi at-prior)))))

(deftest lean-bracket-counts-f-ruled-out-policies-in-the-prior-support
  ;; v_i = weightOf E_i 0 G_i ignores F, so policy 1 (F = top, E = 100) is
  ;; in the prior support: K = (1+100+1)/1 = 102, lower = 1/(2*103) = 1/206.
  ;; Counting only F-finite policies would give K = 2, lower = 1/6, which is
  ;; not the point at which exists_root proves error >= betaPrior/2.
  ;; Policy 3 has G = top: out of the support, but its g reads as 0 in the
  ;; upper endpoint, so upper = 1 + (5 - 0) = 6.
  (let [m (assoc base-model :E {:weights [1 100 1 0]})
        gs [(exact 2) (exact 5) (exact 3) top-value]]
    (is (= [1/206 6] (precision/lean-bracket m gs)))))

(deftest signed-product-uses-all-four-corners
  (is (= {:lo -15 :hi 21}
         (transcendental/signed-product {:lo -2 :hi 3} {:lo -5 :hi 7}))))

(def arithmetic-model
  {:states [:s0 :s1] :observations [:o0 :o1] :actions [:u0 :u1]
   :A [[9/10 1/10] [1/5 4/5]]
   :B [[[4/5 1/5] [1/10 9/10]] [[1/5 4/5] [9/10 1/10]]]
   :D [3/4 1/4] :C [[9/10 1/10] [9/10 1/10] [9/10 1/10]]
   :E {:weights [1 1 1 1]} :beta-prior 1 :novelty [[0 0] [0 0]]
   :horizon 2 :preference-extension :repeat-last})

(defn- real-scores []
  (let [observations [(model/received :said 0) (model/received :said 1)]
        policies (model/enumerate-policies (:actions arithmetic-model)
                                           (:horizon arithmetic-model))]
    {:fs (mapv (fn [policy]
                 (free-energy/free-energy 20 arithmetic-model policy observations 1))
               policies)
     :gs (mapv (fn [policy]
                 (efe/expected-free-energy 20 arithmetic-model policy observations 1))
               policies)}))

(deftest step-zero-proves-equal-free-energy-from-exact-beliefs
  (let [observations [(model/received :said 0)]
        policies (model/enumerate-policies (:actions arithmetic-model)
                                           (:horizon arithmetic-model))
        fs (mapv (fn [policy]
                   (free-energy/free-energy 8 arithmetic-model policy observations 0))
                 policies)
        gs (mapv (fn [policy]
                   (efe/expected-free-energy 8 arithmetic-model policy observations 0))
                 policies)
        without-evidence (precision/settle-precision
                          8 arithmetic-model fs gs 0 {})
        result (precision/settle-precision
                8 arithmetic-model fs gs 0
                {:policies policies :observations observations})]
    (is (= :prior-sign-uncertified (:reason without-evidence)))
    (is (= [1 1] (:beta-bracket result)))
    (is (= :free-energy-independent-of-expected-free-energy
           (:zero-reason result)))
    (is (= [0] (:equal-free-energy-steps result)))))

(def switching-model
  {:states [0 1] :observations [0 1] :actions [0 1]
   :A [[9/10 1/10] [1/10 9/10]]
   :B [[[1 0] [0 1]] [[0 1] [1 0]]]
   :D [1 0] :C [[3/4 1/4] [3/4 1/4] [3/4 1/4]]
   :E {:policies [[0 0] [0 1] [1 0] [1 1]] :weights [1 1 1 1]}
   :beta-prior 1 :novelty [[0 0] [0 0]] :horizon 2
   :preference-extension :repeat-last})

(defn- scores-at [mdl observations t]
  (let [policies (model/enumerate-policies (:actions mdl) (:horizon mdl))]
    {:policies policies
     :fs (mapv (fn [policy]
                 (free-energy/free-energy 8 mdl policy observations t)) policies)
     :gs (mapv (fn [policy]
                 (efe/expected-free-energy 8 mdl policy observations t)) policies)}))

(deftest switching-step-one-has-rank-one-f-by-g-habit-matrix
  (let [observations [(model/received :said 0) (model/received :said 1)]
        {:keys [policies fs gs]} (scores-at switching-model observations 1)
        result (precision/settle-precision
                8 switching-model fs gs 1
                {:policies policies :observations observations})]
    (is (= [1 1] (:beta-bracket result)))
    (is (= :free-energy-independent-of-expected-free-energy
           (:zero-reason result)))
    (is (= [[0 1] [2 3]] (:f-classes result)))
    (is (= [[0 3] [1 2]] (:g-classes result)))
    (is (= [[1 1] [1 1]] (:habit-matrix result)))))

(deftest rank-two-habit-matrix-stays-on-interval-path
  (let [observations [(model/received :said 0) (model/received :said 1)]
        mdl (assoc switching-model :E {:policies [[0 0] [0 1] [1 0] [1 1]]
                                       :weights [2 1 1 1]})
        {:keys [policies fs gs]} (scores-at mdl observations 1)
        result (precision/settle-precision
                8 mdl fs gs 1 {:policies policies :observations observations})]
    (is (nil? (:zero-reason result)))
    (is (= :first-root-bracket (:convergence result)))))

(deftest distinct-f-with-shared-g-inputs-does-not-bypass-rank-test
  (let [observations [(model/received :said 0) (model/received :said 1)]
        mdl (assoc switching-model :E {:policies [[0 0] [0 1] [1 0] [1 1]]
                                       :weights [1 2 3 4]})
        {:keys [policies fs gs]} (scores-at mdl observations 1)
        result (precision/settle-precision
                8 mdl fs gs 1 {:policies policies :observations observations})]
    (is (nil? (:zero-reason result)))
    (is (not= [1 1] (:beta-bracket result)))))

(deftest differing-exact-beliefs-do-not-take-equal-free-energy-branch
  (let [observations [(model/received :said 0) (model/received :said 1)]
        policies (model/enumerate-policies (:actions arithmetic-model)
                                           (:horizon arithmetic-model))
        {:keys [fs gs]} (real-scores)
        result (precision/settle-precision
                20 arithmetic-model fs gs 1
                {:policies policies :observations observations})]
    (is (nil? (:zero-reason result)))
    (is (= :first-root-bracket (:convergence result)))))

(defn- midpoint-double [interval]
  (/ (+ (double (:lo interval)) (double (:hi interval))) 2.0))

(defn- softmax-double [weights beta costs]
  (let [raw (mapv (fn [weight cost]
                    (* (double weight) (Math/exp (- (/ cost beta)))))
                  weights costs)
        total (reduce + 0.0 raw)]
    (mapv (fn [weight] (/ weight total)) raw)))

(defn- reference-error [beta fs gs]
  (let [weights (get-in arithmetic-model [:E :weights])
        g-values (mapv midpoint-double gs)
        f-values (mapv midpoint-double fs)
        posterior-costs (mapv + g-values (mapv (fn [f] (* beta f)) f-values))
        post (softmax-double weights beta posterior-costs)
        prior (softmax-double weights beta g-values)]
    (+ 1.0 (- beta)
       (reduce + 0.0 (map (fn [p p0 g] (* (- p p0) g)) post prior g-values)))))

(defn- reference-root [fs gs]
  (loop [low 1.0e-6 high 5.0 steps 100]
    (if (zero? steps)
      (/ (+ low high) 2.0)
      (let [middle (/ (+ low high) 2.0)]
        (if (pos? (reference-error middle fs gs))
          (recur middle high (dec steps))
          (recur low middle (dec steps)))))))

(deftest real-model-has-sound-shrinking-bracket
  (let [{:keys [fs gs]} (real-scores)
        coarse (precision/settle-precision 8 arithmetic-model fs gs 1 {})
        fine (precision/settle-precision 20 arithmetic-model fs gs 1 {})
        [a b] (:beta-bracket fine)
        [error-a error-b] (:error-at fine)
        reference (reference-root fs gs)
        all-g (mapv (fn [g] (if (= true (:top g)) (exact 0) g)) gs)
        upper (+ 1 (- (reduce max (mapv (fn [g] (:hi g)) all-g))
                      (reduce min (mapv (fn [g] (:lo g)) all-g))))
        lower-error (precision/precision-error 20 arithmetic-model 1/10 fs gs)
        upper-error (precision/precision-error 20 arithmetic-model upper fs gs)]
    (is (pos? (:lo error-a)))
    (is (neg? (:hi error-b)))
    (is (< (- b a) (- (second (:beta-bracket coarse))
                       (first (:beta-bracket coarse)))))
    (is (<= (double a) reference (double b)))
    (is (pos? (:lo lower-error)))
    (is (<= (:hi upper-error) 0))))

(deftest first-root-walk-retains-zero-excluded-cells
  (let [{:keys [fs gs]} (real-scores)
        result (precision/settle-precision 20 arithmetic-model fs gs 1 {})
        cells (:zero-excluded-cells result)]
    (is (= :first-root-bracket (:convergence result)))
    (is (seq cells))
    (is (every? (fn [entry]
                  (let [enclosure (:enclosure entry)]
                    (or (pos? (:lo enclosure)) (neg? (:hi enclosure)))))
                cells))))

(def first-root-counterexample
  {:actions [:u0 :u1] :horizon 2 :beta-prior 1/5
   :E {:weights [1 1]}})

(deftest settle-precision-selects-first-of-three-roots
  (let [fs [(exact 3) (exact 0)]
        gs [(exact 0) (exact 2)]
        result (precision/settle-precision 20 first-root-counterexample fs gs 1 {})
        [a b] (:beta-bracket result)]
    (is (<= (double a) 0.20190 (double b)))
    (is (not (<= (double a) 0.38151 (double b))))
    (is (not (<= (double a) 1.46677 (double b))))
    (is (= :first-root-bracket (:convergence result)))))

(defn- square-enclosure [cell]
  (let [a (first cell)
        b (second cell)
        left (* (- a 1) (- a 1))
        right (* (- b 1) (- b 1))]
    {:lo (if (<= a 1 b) 0 (min left right))
     :hi (max left right)}))

(defn- square-point [beta]
  (let [value (* (- beta 1) (- beta 1))]
    {:lo value :hi value}))

(deftest touching-zero-is-not-skipped-by-endpoint-signs
  (let [result (precision/first-root-bracket
                20 1/2 :up 3/2 square-enclosure square-point)]
    (is (= :indeterminate (:status result)))
    (is (= :first-root-zero-not-excluded (:reason result)))
    (is (<= (first (:cell result)) 1 (second (:cell result))))))

(defn- downward-enclosure [cell]
  {:lo (- 1 (second cell)) :hi (- 1 (first cell))})

(defn- downward-point [beta]
  (let [value (- 1 beta)] {:lo value :hi value}))

(deftest first-root-helper-searches-downward
  (let [result (precision/first-root-bracket
                16 3/2 :down 1/2 downward-enclosure downward-point)
        [a b] (:beta-bracket result)]
    (is (< b 3/2))
    (is (<= a 1 b))))

(deftest endpoint-sign-only-plant-would-skip-a-touching-root
  (let [bad-endpoint-helper
        (fn [prior bound point]
          (if (and (pos? (:lo (point prior)))
                   (pos? (:lo (point bound))))
            {:beta-bracket [prior bound]}
            {:status :indeterminate}))
        planted (bad-endpoint-helper 1/2 3/2 square-point)
        actual (precision/first-root-bracket
                20 1/2 :up 3/2 square-enclosure square-point)]
    (is (= [1/2 3/2] (:beta-bracket planted)))
    (is (= :first-root-zero-not-excluded (:reason actual)))))

(deftest f-top-policy-with-finite-g-breaks-rank-one-over-prior-support
  ;; claude-72 s57: pi0 counts F=top policies with finite G; the rank test
  ;; must range over the same set, with F=top as its own F class. Here all
  ;; finite F are equal at t=0, and policy 3 (F=top, finite G) adds a row
  ;; that breaks rank one; 382192f1c took the exact route and returned
  ;; betaPrior.
  (let [observations [(model/received :said 0)]
        policies (model/enumerate-policies (:actions arithmetic-model)
                                           (:horizon arithmetic-model))
        fs (mapv (fn [policy]
                   (free-energy/free-energy 8 arithmetic-model policy observations 0))
                 policies)
        gs (mapv (fn [policy]
                   (efe/expected-free-energy 8 arithmetic-model policy observations 0))
                 policies)
        planted (assoc fs 3 top-value)
        result (precision/settle-precision
                8 arithmetic-model planted gs 0
                {:policies policies :observations observations})]
    (is (not (:top (get gs 3))))
    (is (not= (:lo (get gs 0)) (:lo (get gs 3))))
    (is (nil? (:zero-reason result)))
    (is (not= [1 1] (:beta-bracket result)))))

(deftest f-top-class-with-proportional-g-row-keeps-exact-route
  ;; Switching t=1: F classes {0,1},{2,3}; G classes {0,3},{1,2}. Setting F of
  ;; 2 and 3 to top makes {2,3} the top class with row [1 1], proportional to
  ;; the finite row, so W over the prior support is still rank one and
  ;; e(betaPrior)=0: pi over {0,1} and pi0 over all four both put equal
  ;; weight on the two G classes.
  (let [observations [(model/received :said 0) (model/received :said 1)]
        {:keys [policies fs gs]} (scores-at switching-model observations 1)
        planted (assoc fs 2 top-value 3 top-value)
        result (precision/settle-precision
                8 switching-model planted gs 1
                {:policies policies :observations observations})]
    (is (= [1 1] (:beta-bracket result)))
    (is (= :free-energy-independent-of-expected-free-energy
           (:zero-reason result)))
    (is (= [[0 1] [2 3]] (:f-classes result)))
    (is (= [[1 1] [1 1]] (:habit-matrix result)))))

(deftest f-top-class-with-non-proportional-g-row-leaves-exact-route
  ;; Switching t=1 with only policy 3 at F=top: F classes {0,1},{2},{3};
  ;; G classes {0,3},{1,2}; W rows [1 1],[0 1],[1 0] have rank two.
  (let [observations [(model/received :said 0) (model/received :said 1)]
        {:keys [policies fs gs]} (scores-at switching-model observations 1)
        planted (assoc fs 3 top-value)
        result (precision/settle-precision
                8 switching-model planted gs 1
                {:policies policies :observations observations})]
    (is (nil? (:zero-reason result)))
    (is (not= [1 1] (:beta-bracket result)))))
