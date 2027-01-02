(ns futon2.aif.generic.free-energy
  "Certified per-policy variational free energy over exact finite vectors.

  Vector position i represents Fin n value i; integers and ratios represent
  Q embedded in Lean's R. This mirrors
  PolicyVariationalFreeEnergy.variationalFreeEnergy and the Received-aware
  Trial.stepFreeEnergyReceived / freeEnergyReceived definitions in
  ReceivedTurn.lean:103,116. Received.nothing has likelihood one; the exact
  zero shortcut is justified by stepFreeEnergyReceived_nothing_zero and
  stepFreeEnergyReceived_nothing_succ (ReceivedTurn.lean:134,142)."
  (:require [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.belief-reuse :as reuse]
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
  (let [lo (:lo interval)
        hi (:hi interval)]
    (if (number? lo)
      (if (number? hi)
        (let [error-bound (/ (- hi lo) 2)]
          {:top false :lo lo :hi hi
           :error-bound error-bound :method :atanh-series-range-reduced :fuel fuel
           :convergence (if (zero? error-bound) :exact :bounded)})
        (throw (ex-info "Interval endpoints must be numeric"
                        {:reason :invalid-interval :value interval})))
      (throw (ex-info "Interval endpoints must be numeric"
                      {:reason :invalid-interval :value interval})))))

(defn- top-result [fuel]
  {:pre [(int? fuel) (>= fuel 0)]
   :post [(map? %)]}
  {:top true :method :atanh-series-range-reduced :fuel fuel})

(defn- nothing-zero-result [fuel lean]
  {:pre [(int? fuel) (>= fuel 0) (string? lean)]
   :post [(map? %)]}
  (assoc (exact-result fuel 0) :lean lean))

(defn- add-results [fuel left right]
  {:pre [(int? fuel) (>= fuel 0) (map? left) (map? right)]
   :post [(map? %)]}
  (cond
    (= :refused (:status left)) left
    (= :refused (:status right)) right
    (or (= true (:top left)) (= true (:top right))) (top-result fuel)
    :else (bounded-result fuel (transcendental/add-interval left right))))

(defn- zero-joint-on-support? [lik prior q]
  {:pre [(vector? lik) (vector? prior) (vector? q)
         (= (count lik) (count prior) (count q))
         (every? exact-rational? lik) (every? exact-rational? prior) (every? exact-rational? q)]
   :post [(boolean? %)]}
  (reduce (fn [found index]
            (or found
                (and (pos? (get q index))
                     (zero? (* (get lik index) (get prior index))))))
          false (vec (range (count q)))))

(defn- free-energy-term [logs fuel q joint]
  {:pre [(int? fuel) (>= fuel 0) (number? q) (number? joint)
         (exact-rational? q) (exact-rational? joint)
         (>= q 0) (>= joint 0)]}
  (if (zero? q)
    [{:lo 0 :hi 0} logs]
    (let [[log-q q-logs] (transcendental/ln-interval-once logs fuel q)
          [log-joint next-logs] (transcendental/ln-interval-once q-logs fuel joint)]
      [(transcendental/scale-interval
        q (transcendental/add-interval log-q (transcendental/negate-interval log-joint)))
       next-logs])))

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
         (every? exact-rational? q)
         (every? #(>= % 0) q) (every? #(>= % 0) prior) (every? #(>= % 0) lik)]
   :post [(map? %)]}
  (if (zero-joint-on-support? lik prior q)
    (top-result fuel)
    (let [indices (vec (range (count q)))
          [interval _] (reduce
                        (fn [[total logs] index]
                          (let [[term next-logs]
                                (free-energy-term logs fuel (get q index)
                                                  (* (get lik index) (get prior index)))]
                            [(transcendental/add-interval total term) next-logs]))
                        [{:lo 0 :hi 0} {}] indices)]
      (bounded-result fuel interval))))

(defn- likelihood [model received]
  {:pre [(map? model) (map? received)
         (or (= :soft (:kind received)) (vector? (:A model)))]
   :post [(vector? %)]}
  (if (= :soft (:kind received))
    (:likelihood received)
    (mapv (fn [row] (get row (:value received))) (:A model))))

(defn- policy-action [policy t]
  {:pre [(vector? policy) (every? int? policy)
         (int? t) (>= t 0) (pos? (count policy))]
   :post [(int? %)]}
  (get policy (min t (dec (count policy)))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.stepFreeEnergyReceived"} step-free-energy
  "Compute one Received-aware F summand at Fin-indexed step t. For
  Received.nothing, likelihood is one and q=prior, so the cited Lean theorem
  gives exact zero. :soft uses the same likelihood as the belief update
  (SoftPerception.lean:320–338). Vector indices represent Fin values and ratios represent
  Q embedded in R."
  [fuel model policy observations t]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (vector? observations) (int? t) (>= t 0) (< t (count observations))]
   :post [(map? %)]}
  (let [received (get observations t)]
    (cond
      (= :nothing (:kind received))
      (cond
        (and (pos? t)
             (nil? (belief/belief-under model policy observations (dec t))))
        (assoc (top-result fuel)
               :lean "DarkTower.AIF.Trial.stepFreeEnergyReceived_of_none_before")
        (nil? (belief/belief-under model policy observations t))
        (assoc (top-result fuel)
               :lean "DarkTower.AIF.Trial.stepFreeEnergyReceived_of_none")
        (zero? t)
        (nothing-zero-result
         fuel "DarkTower.AIF.Trial.stepFreeEnergyReceived_nothing_zero")
        :else
        (nothing-zero-result
         fuel "DarkTower.AIF.Trial.stepFreeEnergyReceived_nothing_succ"))
      (= :could-not-say (:kind received))
      {:status :refused :reason :could-not-say-unmodeled
       :piece :received-observation
       :lean "DarkTower.AIF.Received.couldNotSay/softLikelihood_couldNotSay"}
      :else
      (let [current (belief/belief-under model policy observations t)]
        (cond
          (nil? current)
          (assoc (top-result fuel)
                 :lean "DarkTower.AIF.Trial.stepFreeEnergyReceived_of_none")
          (map? current) current
          (zero? t)
          (variational-free-energy fuel
                                   (likelihood model received)
                                   (:D model) current)
          :else
          (let [previous (belief/belief-under model policy observations (dec t))]
            (cond
              (nil? previous)
              (assoc (top-result fuel)
                     :lean "DarkTower.AIF.Trial.stepFreeEnergyReceived_of_none_before")
              (map? previous) previous
              :else
              (variational-free-energy
               fuel (likelihood model received)
               (reuse/predicted-state
                (get (:B model) (policy-action policy (dec t))) previous)
               current))))))))

(defn ^{:spec/lean "DarkTower.AIF.Trial.freeEnergyReceived"} free-energy
  "Sum stepFreeEnergyReceived over Fin-indexed observations 0..t; EReal top
  absorbs. A cumulative exact zero ending in nothing cites the corresponding
  freeEnergyReceived theorem."
  [fuel model policy observations t]
  {:pre [(int? fuel) (>= fuel 0) (map? model) (vector? policy)
         (vector? observations) (int? t) (>= t 0) (< t (count observations))]
   :post [(map? %)]}
  (let [steps (vec (range (inc t)))
        result (reduce (fn [total step]
                         (add-results fuel total
                                      (step-free-energy fuel model policy observations step)))
                       (exact-result fuel 0) steps)
        last-received (get observations t)]
    (if (and (= :nothing (:kind last-received))
             (= false (:top result)) (= 0 (:lo result)) (= 0 (:hi result)))
      (assoc result :lean
             (if (zero? t)
               "DarkTower.AIF.Trial.stepFreeEnergyReceived_nothing_zero"
               "DarkTower.AIF.Trial.freeEnergyReceived_nothing_succ"))
      result)))
