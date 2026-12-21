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
                (vec (repeat 4 (exact 0))) 2)]
    (is (= [1 1] (:beta-bracket result)))
    (is (= [{:lo 0 :hi 0} {:lo 0 :hi 0}] (:error-at result)))))

(deftest all-policies-ruled-out-is-indeterminate
  (let [result (precision/settle-precision
                20 base-model (vec (repeat 4 top-value))
                (vec (repeat 4 (exact 0))) 1)]
    (is (= :indeterminate (:status result)))
    (is (= :exists-settled-hypothesis-fails (:reason result)))
    (is (nil? (:beta-bracket result)))))

(deftest equal-g-settles-at-beta-prior
  (let [fs (vec (repeat 4 (exact 0)))
        gs (vec (repeat 4 (exact 2)))
        result (precision/settle-precision 20 base-model fs gs 1)
        at-prior (precision/precision-error 20 base-model 1 fs gs)]
    (is (<= (first (:beta-bracket result)) 1 (second (:beta-bracket result))))
    ;; error at the upper endpoint (= betaPrior here) is exactly 0: the
    ;; theorem's <= 0, not a certified sign, so the label says so.
    (is (= :bracketed-by-lean-upper-bound (:convergence result)))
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
        coarse (precision/settle-precision 8 arithmetic-model fs gs 1)
        fine (precision/settle-precision 20 arithmetic-model fs gs 1)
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

(deftest bisection-uses-the-exact-midpoint
  ;; codex-23 re-review R1 item 2: each bisection step halves the Lean
  ;; bracket exactly, so the final width times 2^steps is the initial width.
  (let [{:keys [fs gs]} (real-scores)
        [lower upper] (#'precision/lean-bracket arithmetic-model gs)
        result (precision/settle-precision 20 arithmetic-model fs gs 1)
        [a b] (:beta-bracket result)
        steps (:steps result)]
    (is (pos? steps))
    (is (= (- upper lower) (* (- b a) (reduce * 1 (repeat steps 2)))))))
