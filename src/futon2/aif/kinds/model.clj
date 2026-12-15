(ns futon2.aif.kinds.model
  "Pure product model and inference for the aligned per-kind observation model."
  (:require [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def model-schema :wm/kinds-model-v1)

(defn- refusal [reason & [detail]]
  (merge {:status :refused :reason reason} detail))
(defn- positive-vector? [v]
  (and (vector? v) (seq v) (every? #(and (number? %) (pos? %)) v)))
(defn normalize [v]
  (let [z (reduce + 0 v)] (mapv #(/ % z) v)))
(defn temper [row zeta]
  (normalize (mapv #(Math/pow (double %) (double zeta)) row)))

(defn build-model
  "Normalize count tables and temper each likelihood row at per-kind zeta."
  [{:keys [kind-order outcomes a c d e]} precision]
  (let [n-k (count kind-order)
        zeta (:zeta precision)
        muted (:muted precision)]
    (cond
      (or (not= n-k (count outcomes)) (not= n-k (count a))
          (not= n-k (count c)) (not= n-k (count zeta))
          (not= n-k (count muted)))
      (refusal :model/kind-dimension)
      (not-every? positive-vector? (concat c (mapcat identity a)))
      (refusal :model/counts-positive)
      (not (positive-vector? d)) (refusal :model/d-positive)
      (not (and (vector? e) (seq e) (every? #(and (number? %) (not (neg? %))) e)))
      (refusal :model/e-nonnegative)
      (some true? (map #(and % (not= 0 %2)) muted zeta))
      (refusal :model/muted-zeta)
      :else
      (let [ak (mapv (fn [m]
                       (mapv (fn [row]
                               (if (positive-vector? row)
                                 (normalize row)
                                 ::bad-row))
                             (get a m)))
                     (range n-k))]
        (if (some #{::bad-row} (mapcat identity ak))
          (refusal :model/a-row-positive)
          {:status :ready
           :model {:schema/id model-schema :kind-order kind-order :outcomes outcomes
                   :ak ak
                   :az (mapv (fn [m]
                               (mapv #(temper % (get zeta m)) (get ak m)))
                             (range n-k))
                   :ck (mapv normalize c)
                   :d (normalize d) :e e
                   :precision precision}})))))

(defn- log-likelihood-terms [model observation state]
  (mapv
   (fn [m]
     (let [{:keys [received? vector]} (get observation m)
           row (get-in model [:az m state])]
       (if received?
         (reduce + 0.0 (map #(* (double %1) (Math/log (double %2))) vector row))
         0.0)))
   (range (count (:kind-order model)))))

(defn infer
  "Update a state prior from point, spread, or masked kind vectors."
  [model prior observation]
  (let [n-s (count (:d model))]
    (cond
      (not= model-schema (:schema/id model)) (refusal :infer/model)
      (or (not= n-s (count prior)) (not (positive-vector? prior)))
      (refusal :infer/prior)
      (not= (count (:kind-order model)) (count observation))
      (refusal :infer/kind-dimension)
      (not-every? true?
                  (map-indexed
                   (fn [m {:keys [received? vector]}]
                     (and (= (count vector) (count (get-in model [:outcomes m])))
                          (if received?
                            (every? #(and (number? %) (not (neg? %))) vector)
                            (every? zero? vector))))
                   observation))
      (refusal :infer/vectors)
      :else
      (let [terms (mapv #(log-likelihood-terms model observation %) (range n-s))
            weights (mapv (fn [s]
                            (* (double (get prior s))
                               (Math/exp (reduce + 0.0 (get terms s)))))
                          (range n-s))
            evidence (reduce + 0.0 weights)]
        (if-not (pos? evidence)
          (refusal :infer/zero-evidence)
          {:status :ready :posterior (mapv #(/ % evidence) weights)
           :evidence evidence :free-energy (- (Math/log evidence))
           :log-likelihood-by-state-and-kind terms})))))

(defn- entropy [p]
  (- (reduce + 0.0 (map #(if (pos? %) (* (double %) (Math/log (double %))) 0.0) p))))
(defn- kl [q p]
  (reduce + 0.0 (map #(if (pos? %1) (* (double %1) (Math/log (/ (double %1) (double %2)))) 0.0) q p)))

(defn expected-free-energy
  "Risk plus ambiguity for a predicted state distribution, decomposed per kind."
  [model predicted-states]
  (let [n-s (count (:d model))]
    (if (or (not= n-s (count predicted-states))
            (not (positive-vector? predicted-states)))
      (refusal :g/state-distribution)
      (let [q-s (normalize predicted-states)
            kinds
            (mapv
             (fn [m]
               (let [n-o (count (get-in model [:outcomes m]))
                     q-o (mapv (fn [o]
                                 (reduce + 0.0
                                         (map-indexed
                                          (fn [s qs] (* (double qs)
                                                        (get-in model [:az m s o]))) q-s)))
                               (range n-o))
                     risk (kl q-o (get-in model [:ck m]))
                     ambiguity (reduce + 0.0
                                       (map-indexed
                                        (fn [s qs]
                                          (* (double qs) (entropy (get-in model [:az m s])))) q-s))]
                 {:kind (get-in model [:kind-order m]) :risk risk
                  :ambiguity ambiguity :g (+ risk ambiguity)}))
             (range (count (:kind-order model))))]
        {:status :ready :by-kind kinds :g (reduce + 0.0 (map :g kinds))}))))

(defn rank-policies
  "Shadow-only ranking. POLICIES carry :id and :predicted-states."
  [model policies]
  (let [rows (mapv (fn [p]
                     (let [g (expected-free-energy model (:predicted-states p))]
                       (if (= :ready (:status g))
                         {:id (:id p) :g (:g g) :terms (:by-kind g)}
                         {:id (:id p) :refusal (:reason g)}))) policies)]
    {:status (if (every? :g rows) :ready :refused)
     :rows rows
     :ranking (mapv :id (sort-by :g (filter :g rows)))}))
