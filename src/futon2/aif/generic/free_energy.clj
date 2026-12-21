(ns futon2.aif.generic.free-energy
  "Certified per-policy variational free energy over exact finite vectors.

  Vector position i represents Fin n value i; integers and ratios represent
  Q embedded in Lean's R. This mirrors
  PolicyVariationalFreeEnergy.variationalFreeEnergy and Trial.stepFreeEnergy /
  freeEnergy. The Received.nothing branch is a declared reduction pending a
  Lean spec line: likelihood is identically one and posterior equals prior,
  hence that step contributes exactly zero. That result, and any sum that
  includes it, carries :provenance :declared-reduction and
  :lean-correspondence :none, so it cannot be read as a certified
  Trial.stepFreeEnergy value until the Lean line exists."
  (:require [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.transcendental :as transcendental]))

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn- exact-result [fuel value]
  {:pre [(int? fuel) (>= fuel 0) (number? value) (exact-rational? value)]
   :post [(map? %)]}
  {:top false :lo value :hi value :error-bound 0
   :method :atanh-series-range-reduced :fuel fuel :convergence :exact})

(defn- bounded-result [fuel interval]
  {:pre [(int? fuel) (>= fuel 0) (map? interval)]
   :post [(map? %)]}
  (let [error-bound (/ (- (:hi interval) (:lo interval)) 2)]
    {:top false :lo (:lo interval) :hi (:hi interval)
     :error-bound error-bound :method :atanh-series-range-reduced :fuel fuel
     :convergence (if (zero? error-bound) :exact :bounded)}))

(defn- top-result [fuel]
  {:pre [(int? fuel) (>= fuel 0)]
   :post [(map? %)]}
  {:top true :method :atanh-series-range-reduced :fuel fuel})

(defn- declared-reduction-result [fuel]
  {:pre [(int? fuel) (>= fuel 0)]
   :post [(map? %)]}
  (assoc (exact-result fuel 0)
         :provenance :declared-reduction
         :reduction :received-nothing-likelihood-one
         :lean-correspondence :none))

(defn- declared-reduction? [result]
  {:pre [(map? result)] :post [(boolean? %)]}
  (= :declared-reduction (:provenance result)))

(defn- carry-provenance [left right result]
  {:pre [(map? left) (map? right) (map? result)]
   :post [(map? %)]}
  (cond
    (= true (:top result)) result
    (declared-reduction? left)
    (merge result (select-keys left [:provenance :reduction :lean-correspondence]))
    (declared-reduction? right)
    (merge result (select-keys right [:provenance :reduction :lean-correspondence]))
    :else result))

(defn- add-results [fuel left right]
  {:pre [(int? fuel) (>= fuel 0) (map? left) (map? right)]
   :post [(map? %)]}
  (cond
    (= :refused (:status left)) left
    (= :refused (:status right)) right
    (or (= true (:top left)) (= true (:top right))) (top-result fuel)
    :else (carry-provenance
           left right
           (bounded-result fuel (transcendental/add-interval left right)))))

(defn- zero-joint-on-support? [lik prior q]
  {:pre [(vector? lik) (vector? prior) (vector? q)
         (= (count lik) (count prior) (count q))]
   :post [(boolean? %)]}
  (reduce (fn [found index]
            (or found
                (and (pos? (get q index))
                     (zero? (* (get lik index) (get prior index))))))
          false (vec (range (count q)))))

(defn- free-energy-term [fuel q joint]
  {:pre [(int? fuel) (>= fuel 0) (number? q) (number? joint)
         (exact-rational? q) (exact-rational? joint)
         (>= q 0) (>= joint 0)]
   :post [(map? %)]}
  (cond
    (zero? q) {:lo 0 :hi 0}
    :else
    (transcendental/scale-interval
     q (transcendental/add-interval
        (transcendental/ln-interval fuel q)
        (transcendental/negate-interval
         (transcendental/ln-interval fuel joint))))))

(defn ^{:spec/lean "DarkTower.WarMachine.PolicyVariationalFreeEnergy.variationalFreeEnergy"}
  variational-free-energy
  "Bound sum_s:q_s>0 q_s*(ln q_s-ln(lik_s*prior_s)). Fin n values are
  vector indices and exact ratios are Q embedded in R. Return EReal top
  exactly when positive q mass meets a zero joint value."
  [fuel lik prior q]
  {:pre [(int? fuel) (>= fuel 0) (vector? lik) (vector? prior) (vector? q)
         (= (count lik) (count prior) (count q))
         (every? number? lik) (every? number? prior) (every? number? q)
         (every? exact-rational? lik) (every? exact-rational? prior)
         (every? exact-rational? q)]
   :post [(map? %)]}
  (if (zero-joint-on-support? lik prior q)
    (top-result fuel)
    (let [indices (vec (range (count q)))
          interval (reduce
                    (fn [total index]
                      (transcendental/add-interval
                       total (free-energy-term fuel (get q index)
                                                (* (get lik index)
                                                   (get prior index)))))
                    {:lo 0 :hi 0} indices)]
      (bounded-result fuel interval))))

(defn- likelihood [model observation-index]
  {:pre [(map? model) (int? observation-index) (>= observation-index 0)]
   :post [(vector? %)]}
  (mapv (fn [row] (get row observation-index)) (:A model)))

(defn- policy-action [policy t]
  {:pre [(vector? policy) (int? t) (>= t 0) (pos? (count policy))]
   :post [(int? %)]}
  (get policy (min t (dec (count policy)))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.stepFreeEnergy"} step-free-energy
  "Compute one F summand at Fin-indexed step t. For Received.nothing this
  applies the declared reduction documented in the namespace: lik=1 and
  q=prior, so the exact result is zero, tagged :provenance
  :declared-reduction."
  [fuel model policy observations t]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (vector? observations) (int? t) (>= t 0) (< t (count observations))]
   :post [(map? %)]}
  (let [received (get observations t)]
    (cond
      ;; Lean gives top wherever the belief under the policy is none, so
      ;; that check precedes the declared nothing-reduction.
      (= :nothing (:kind received))
      (if (nil? (belief/belief-under model policy observations t))
        (top-result fuel)
        (declared-reduction-result fuel))
      (= :could-not-say (:kind received))
      {:status :refused :reason :could-not-say-unmodeled
       :piece :received-observation
       :lean "DarkTower.AIF.Received.couldNotSay/softLikelihood_couldNotSay"}
      :else
      (let [current (belief/belief-under model policy observations t)]
        (cond
          (nil? current) (top-result fuel)
          (map? current) current
          (zero? t)
          (variational-free-energy fuel
                                   (likelihood model (:value received))
                                   (:D model) current)
          :else
          (let [previous (belief/belief-under model policy observations (dec t))]
            (cond
              (nil? previous) (top-result fuel)
              (map? previous) previous
              :else
              (variational-free-energy
               fuel (likelihood model (:value received))
               (belief/predicted-state
                (get (:B model) (policy-action policy (dec t))) previous)
               current))))))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.freeEnergy"} free-energy
  "Sum stepFreeEnergy over Fin-indexed observations 0..t; EReal top absorbs."
  [fuel model policy observations t]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (vector? observations) (int? t) (>= t 0) (< t (count observations))]
   :post [(map? %)]}
  (let [steps (vec (range (inc t)))]
    (reduce (fn [total step]
              (add-results fuel total
                           (step-free-energy fuel model policy observations step)))
            (exact-result fuel 0) steps)))
