(ns futon2.aif.kinds.precision
  "Per-kind likelihood precision, settled at the stopped trial and carried to
  the next trial."
  (:require [futon2.aif.kinds.model :as model]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/trial-precision-v1)

(defn- refusal [reason & [detail]]
  (merge {:status :refused :reason reason} detail))

(defn rate-of
  "Lean KindTables.rateOf: prior rate plus prediction-error/log-A terms for
  received kinds only, evaluated at the proposed settled zeta."
  [ak steps rate0 kind zeta]
  (+ rate0
     (reduce
      + 0.0
      (for [step steps
            :let [row (get-in step [:kinds kind])]
            :when (:received? row)
            s (range (count (:smoothed step)))]
        (let [tempered (model/temper (get-in ak [kind s]) zeta)]
          (* (double (get-in step [:smoothed s]))
             (reduce + 0.0
                     (map (fn [t v a]
                            (* (- (double t) (double v))
                               (Math/log (double a))))
                          tempered (:vector row) (get-in ak [kind s])))))))))

(defn- settle-kind [ak steps rate0 kind floor]
  (loop [z (/ 1.0 (max (double floor) (double rate0))) i 0]
    (let [rate (rate-of ak steps rate0 kind z)
          z' (/ 1.0 (max (double floor) rate))]
      (cond
        (< (Math/abs (- z' z)) 1.0e-12) {:zeta z' :rate rate :iterations (inc i)}
        (>= i 999) nil
        :else (recur z' (inc i))))))

(defn settle
  "Solve zeta * max(floor, rate(zeta)) = 1 for every unmuted kind."
  [model steps {:keys [floor omega rate0 rate1 muted] :as settings}]
  (let [n-k (count (:kind-order model))]
    (cond
      (not= :wm/kinds-model-v1 (:schema/id model)) (refusal :precision/model)
      (not (and (number? floor) (pos? floor))) (refusal :precision/floor)
      (not (and (number? omega) (< 0 omega) (<= omega 1)))
      (refusal :precision/omega)
      (not (every? #(= n-k (count %)) [rate0 rate1 muted]))
      (refusal :precision/kind-dimension)
      (not-every? pos? (concat rate0 rate1)) (refusal :precision/rate-positive)
      :else
      (let [solutions (mapv (fn [m]
                              (if (get muted m)
                                {:zeta 0 :rate (get rate0 m) :iterations 0}
                                (settle-kind (:ak model) steps (get rate0 m) m floor)))
                            (range n-k))]
        (if (some nil? solutions)
          (refusal :precision/no-convergence)
          (let [zeta (mapv :zeta solutions)
                rate (mapv :rate solutions)
                next (mapv (fn [m]
                             (if (get muted m)
                               (get rate0 m)
                               (max (double floor)
                                    (+ (* (double omega) (get rate m))
                                       (* (- 1.0 (double omega)) (get rate1 m))))))
                           (range n-k))]
            {:status :ready
             :precision {:schema/id schema :zeta zeta :rate rate :floor floor
                         :rate1 rate1 :omega omega :next next :muted muted
                         :iterations (mapv :iterations solutions)
                         :settings settings}}))))))

(defn validate
  "Clause-level validation of a supplied precision receipt."
  [model steps precision epsilon]
  (let [{:keys [zeta rate floor rate1 omega next muted]} precision
        n-k (count (:kind-order model))
        clauses
        {:floor-pos (and (number? floor) (pos? floor))
         :omega-rate (and (number? omega) (< 0 omega) (<= omega 1))
         :rate1-pos (and (= n-k (count rate1)) (every? pos? rate1))
         :muted (every? true? (map #(if %1 (= 0 %2) true) muted zeta))
         :rate-eq (every? true?
                          (map-indexed
                           (fn [m r]
                             (or (get muted m)
                                 (<= (Math/abs (- (double r)
                                                  (rate-of (:ak model) steps
                                                           (get-in precision [:settings :rate0 m])
                                                           m (get zeta m))))
                                     epsilon))) rate))
         :settled (every? true?
                           (map-indexed
                            (fn [m z]
                              (or (get muted m)
                                  (<= (Math/abs (- (* (double z)
                                                       (max (double floor)
                                                            (double (get rate m)))) 1.0))
                                      epsilon))) zeta))
         :next (every? true?
                       (map-indexed
                        (fn [m n]
                          (<= (Math/abs
                               (- (double n)
                                  (if (get muted m)
                                    (double (get-in precision [:settings :rate0 m]))
                                    (max (double floor)
                                         (+ (* (double omega) (double (get rate m)))
                                            (* (- 1.0 (double omega))
                                               (double (get rate1 m)))))))) epsilon)) next))}]
    {:valid? (every? true? (vals clauses)) :clauses clauses}))
