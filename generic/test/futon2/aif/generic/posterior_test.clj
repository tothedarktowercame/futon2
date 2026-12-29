(ns futon2.aif.generic.posterior-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.free-energy :as free-energy]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.posterior :as posterior]
            [futon2.aif.generic.precision :as precision]
            [futon2.aif.generic.transcendental :as transcendental]))

(defn- exact [value]
  {:top false :lo value :hi value :error-bound 0 :convergence :exact})

(def top-value {:top true})

(defn- bare-model [weights]
  {:E {:weights weights}})

(deftest exact-habit-posterior
  (let [result (posterior/policy-posterior
                20 (bare-model [1 3]) 1 [(exact 0) (exact 0)] [(exact 0) (exact 0)])]
    (is (= [[1/4 1/4] [3/4 3/4]]
           (mapv (fn [interval] [(:lo interval) (:hi interval)])
                 (:posterior result))))))

(deftest top-values-rule-out-a-policy
  (doseq [[fs gs] [[[top-value (exact 0)] [(exact 0) (exact 0)]]
                   [[(exact 0) (exact 0)] [top-value (exact 0)]]]]
    (let [result (posterior/policy-posterior 20 (bare-model [1 3]) 1 fs gs)]
      (is (= [0 0] ((juxt :lo :hi) (first (:posterior result)))))
      (is (= [1 1] ((juxt :lo :hi) (second (:posterior result))))))))

(deftest all-top-weights-follow-ennreal-zero-div-zero
  (let [result (posterior/policy-posterior
                20 (bare-model [1 3]) 1 [top-value top-value]
                [(exact 0) (exact 0)])]
    (is (= true (:all-weights-zero result)))
    (is (every? (fn [interval] (= [0 0] ((juxt :lo :hi) interval)))
                (:posterior result)))))

(defn- contains-reference? [interval reference]
  (let [margin (* 4.0 (Math/ulp reference))]
    (<= (- (double (:lo interval)) margin)
        reference
        (+ (double (:hi interval)) margin))))

(defn- softmax-double [weights beta fs gs]
  (let [raw (mapv (fn [e f g]
                    (* (double e) (Math/exp (- (+ (double f) (/ (double g) (double beta)))))))
                  weights fs gs)
        total (reduce + 0.0 raw)]
    (mapv (fn [weight] (/ weight total)) raw)))

(deftest finite-posterior-box-contains-softmax-oracle
  (let [weights [1 2 3]
        beta 2/3
        f-values [1/3 1/2 4/5]
        g-values [2/5 3/4 1/7]
        fs (mapv exact f-values)
        gs (mapv exact g-values)
        wide (posterior/policy-posterior 8 (bare-model weights) beta fs gs)
        narrow (posterior/policy-posterior 20 (bare-model weights) beta fs gs)
        oracle (softmax-double weights beta f-values g-values)]
    (doseq [[interval reference] (map vector (:posterior narrow) oracle)]
      (is (contains-reference? interval reference))
      (is (< (- (:hi interval) (:lo interval)) 1/1000000000)))
    (doseq [[wide-interval narrow-interval]
            (map vector (:posterior wide) (:posterior narrow))]
      (is (< (- (:hi narrow-interval) (:lo narrow-interval))
             (- (:hi wide-interval) (:lo wide-interval)))))
    (is (<= (reduce + 0 (map :lo (:posterior narrow))) 1
            (reduce + 0 (map :hi (:posterior narrow)))))))

(deftest common-free-energy-cancels
  (let [m (bare-model [1 3])
        gs [(exact 1/3) (exact 2/3)]
        zero (posterior/policy-posterior 20 m 1 [(exact 0) (exact 0)] gs)
        common (posterior/policy-posterior 20 m 1 [(exact 2) (exact 2)] gs)]
    (doseq [[reference shifted] (map vector (:posterior zero) (:posterior common))]
      (is (<= (:lo shifted) (:lo reference) (:hi shifted)))
      (is (<= (:lo shifted) (:hi reference) (:hi shifted))))))

(deftest prior-does-not-use-free-energy
  (let [m (bare-model [1 3])
        gs [(exact 1/3) (exact 2/3)]
        posterior-with-top (posterior/policy-posterior
                            20 m 1 [top-value (exact 0)] gs)
        prior (posterior/policy-prior 20 m 1 gs)]
    (is (= [0 0] ((juxt :lo :hi) (first (:posterior posterior-with-top)))))
    (is (pos? (:lo (first (:posterior prior)))))))

(def arithmetic-model
  {:states [:s0 :s1] :observations [:o0 :o1] :actions [:u0 :u1]
   :A [[9/10 1/10] [1/5 4/5]]
   :B [[[4/5 1/5] [1/10 9/10]] [[1/5 4/5] [9/10 1/10]]]
   :D [3/4 1/4] :C [[9/10 1/10] [9/10 1/10] [9/10 1/10]]
   :E {:weights [1 1 1 1]} :beta-prior 1 :novelty [[0 0] [0 0]]
   :horizon 2 :preference-extension :repeat-last})

(defn- scores [m observations]
  (let [policies (model/enumerate-policies (:actions m) (:horizon m))]
    {:policies policies
     :fs (mapv (fn [policy] (free-energy/free-energy 20 m policy observations 1)) policies)
     :gs (mapv (fn [policy] (efe/expected-free-energy 20 m policy observations 1)) policies)}))

(defn- denominator-digits [value]
  (count (str (if (ratio? value) (denominator value) 1))))

(defn- endpoints-within-digit-cap? [cap intervals]
  (every? (fn [interval]
            (and (<= (denominator-digits (:lo interval)) cap)
                 (<= (denominator-digits (:hi interval)) cap)))
          intervals))

(deftest real-f-and-g-produce-separated-policy-posteriors
  (let [observations [(model/received :said 0) (model/received :said 1)]
        {:keys [policies fs gs]} (scores arithmetic-model observations)
        result (posterior/policy-posterior 20 arithmetic-model 1 fs gs)
        p00 (.indexOf policies [0 0])
        p10 (.indexOf policies [1 0])]
    (is (not= :overlap
              (transcendental/interval-compare
               (get (:posterior result) p00) (get (:posterior result) p10))))
    ;; 80 significant bits need at most 25 decimal denominator digits. Model
    ;; factors (tenths, sevenths, and four-policy sums) add under seven more.
    (doseq [intervals [fs gs (:weights result) (:posterior result)]]
      (is (endpoints-within-digit-cap? 32 intervals))))
  (let [m (assoc arithmetic-model
                 :A [[1 0] [0 1]]
                 :B [[[1 0] [1 0]] [[0 1] [0 1]]]
                 :D [1 0])
        observations [(model/received :said 0) (model/received :said 1)]
        {:keys [fs gs]} (scores m observations)
        result (posterior/policy-posterior 20 m 1 fs gs)]
    (testing "policies whose first action preserves state 0 are ruled out"
      (is (= [0 0] ((juxt :lo :hi) (get (:posterior result) 0))))
      (is (= [0 0] ((juxt :lo :hi) (get (:posterior result) 1)))))))

(deftest degenerate-beta-bracket-equals-point-posterior
  (let [m (bare-model [1 3])
        fs [(exact 1/3) (exact 2/5)]
        gs [(exact -1/4) (exact 3/7)]
        point (posterior/policy-posterior 20 m 2/3 fs gs)
        bracket (posterior/policy-posterior-over-bracket 20 m [2/3 2/3] fs gs)]
    (is (= (:posterior point) (:posterior bracket)))))

(deftest signed-gamma-g-product-uses-four-corners
  (let [result (posterior/policy-posterior-over-bracket
                20 (bare-model [1]) [1/2 2] [(exact 0)]
                [{:top false :lo -1 :hi 2}])]
    ;; gamma=[1/2,2], gamma*G=[-2,4], hence -(gamma*G)=[-4,2].
    (is (= {:lo -4 :hi 2} (select-keys (first (:exponents result)) [:lo :hi])))))

(defn- interval-contained? [outer inner]
  (and (<= (:lo outer) (:lo inner)) (>= (:hi outer) (:hi inner))))

(defn- interval-width [interval]
  (- (:hi interval) (:lo interval)))

(deftest beta-bracket-posterior-contains-every-sampled-point
  (let [observations [(model/received :said 0) (model/received :said 1)]
        {:keys [fs gs]} (scores arithmetic-model observations)
        ;; Vary the requested width, not the enclosure precision.
        coarse-precision (precision/settle-precision 20 arithmetic-model fs gs 1 {} 1/16)
        fine-precision (precision/settle-precision 20 arithmetic-model fs gs 1 {} 1/1000)
        coarse-bracket (:beta-bracket coarse-precision)
        fine-bracket (:beta-bracket fine-precision)
        a (first fine-bracket)
        b (second fine-bracket)
        betas [a (/ (+ (* 3 a) b) 4) (/ (+ a b) 2)
               (/ (+ a (* 3 b)) 4) b]
        enclosure (posterior/policy-posterior-over-bracket
                   20 arithmetic-model fine-bracket fs gs)
        coarse-enclosure (posterior/policy-posterior-over-bracket
                          20 arithmetic-model coarse-bracket fs gs)
        midpoint (posterior/policy-posterior 20 arithmetic-model (/ (+ a b) 2) fs gs)]
    (doseq [beta betas]
      (let [point (posterior/policy-posterior 20 arithmetic-model beta fs gs)]
        (doseq [[outer inner] (map vector (:posterior enclosure) (:posterior point))]
          (is (interval-contained? outer inner)))))
    (doseq [[outer point] (map vector (:posterior enclosure) (:posterior midpoint))]
      (is (>= (interval-width outer) (interval-width point))))
    (is (< (reduce + 0 (map interval-width (:posterior enclosure)))
           (reduce + 0 (map interval-width (:posterior coarse-enclosure)))))))

(deftest bracket-with-negative-g-overlaps-every-point-and-excludes-outside-beta
  ;; Reviewer case (claude-71): G<0 for policy 0 and straddling 0 for
  ;; policy 1, over a wide bracket. Point and bracket enclosures round
  ;; differently, so the sound check is that they intersect (both contain
  ;; the true value; at beta=1/4 the point box sits ~4e-30 above the
  ;; bracket's hi while the 80-digit true value is inside both). A beta
  ;; outside the bracket must fall outside it for policy 0, so the
  ;; enclosure is not vacuous.
  (let [m (bare-model [1 2 3])
        fs [(exact 1/10) (exact 0) (exact 3/5)]
        gs [(exact -3) (exact 0) (exact 9/4)]
        enclosure (posterior/policy-posterior-over-bracket 20 m [1/4 4] fs gs)
        overlaps? (fn [x y] (and (<= (:lo x) (:hi y)) (<= (:lo y) (:hi x))))]
    (doseq [beta [1/4 1/3 1/2 1 3/2 2 3 4]]
      (let [point (posterior/policy-posterior 20 m beta fs gs)]
        (doseq [[outer inner] (map vector (:posterior enclosure) (:posterior point))]
          (is (overlaps? outer inner) (str "beta " beta)))))
    (let [outside (posterior/policy-posterior 20 m 1/10 fs gs)]
      (is (> (:lo (first (:posterior outside)))
             (:hi (first (:posterior enclosure))))))))

(deftest normalization-pairs-own-endpoint-with-opposite-rival-endpoints
  ;; codex-23 re-review R1 item 1: lo_i = w_i.lo/(w_i.lo + sum_j hi_j),
  ;; hi_i = w_i.hi/(w_i.hi + sum_j lo_j). Asymmetric boxes make every
  ;; endpoint swap visible: swapping the rivals' endpoints would give
  ;; [1/4 2/9] for policy 0.
  (let [weights [{:lo 1 :hi 2} {:lo 3 :hi 7}]
        normalize #'posterior/normalize-one
        zero (normalize weights 0)
        one (normalize weights 1)]
    (is (= [1/8 2/5] [(:lo zero) (:hi zero)]))
    (is (= [3/5 7/8] [(:lo one) (:hi one)]))))

(deftest shift-requires-exact-weights-and-exponent-boxes
  (is (thrown-with-msg? AssertionError #"exact-rational\? e-weights"
                        (#'posterior/first-finite-shift [nil] [{}])))
  (doseq [exponent [1 nil]]
    (is (thrown-with-msg? AssertionError #"every\? map\? exponents"
                          (#'posterior/first-finite-shift [1] [exponent]))))
  (doseq [box [{:lo "bad"} {} {:lo 0 :hi 1.0} {:lo 0.0 :hi 1}]]
    (is (thrown-with-msg? AssertionError #"exact-rational\? \(:lo"
                          (#'posterior/first-finite-shift [1] [box]))))
  (is (nil? (#'posterior/first-finite-shift [1] [{:top true}])))
  (is (= 1/2 (#'posterior/first-finite-shift [1] [{:lo 1/2 :hi 1}]))))
