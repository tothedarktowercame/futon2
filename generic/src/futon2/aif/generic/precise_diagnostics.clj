(ns futon2.aif.generic.precise-diagnostics
  "Report-only diagnostics over finished rational trial records."
  (:require [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.precision-certificate :as certificate]))

(defn- exact-rational? [value]
  (or (integer? value) (ratio? value)))

(defn- walk-shift [step]
  {:pre [(boolean? (:up step)) (vector? (:zero-excluded-cells step))
         (map? (:far-witness step))
         (vector? (:E step)) (vector? (:F step)) (vector? (:G step))
         (= (count (:E step)) (count (:F step)) (count (:G step)))
         (every? exact-rational? (:G step))]
   :post [(map? %)]}
  (let [[a b] (:bracket (certificate/check-walk step (certificate/walk-from-step step)))
        ;; :G already contains the shared record-point representatives that
        ;; the exact table and the precision cell read; do not recompute them.
        live-g (keep (fn [[e f g]] (when (and (pos? (:value e)) (some? (:value f))) g))
                     (map vector (:E step) (:F step) (:G step)))
        n (count live-g)
        dG (if (<= n 1) 0 (-' (reduce max live-g) (reduce min live-g)))
        width (-' b a)
        r (/ (*' dG width) (*' a a))]
    {:value (*' 2 r) :r r :width width :beta-lo a :dG dG :live-count n
     :derivation "plan s74"}))

(defn- shift-row [step]
  {:pre [(or (nil? step) (map? step))]}
  (when (and (some? step)
             (not (contains? step :exact-table))
             (not (#{:equal-prior :final-step} (get-in step [:precision :convergence]))))
    (walk-shift step)))

(defn ^{:derivation "plan s74"} pi-shift-bound
  "Report the exact hand-derived policy shift bound 2*dG*(b-a)/a² per walk.
  dG is the recorded G spread over policies with positive E and finite F.
  Use the certified walk endpoints, not the cached bracket. Exact, final,
  and absent steps have no diagnostic. This is not a validity criterion."
  [record]
  {:pre [(map? record) (vector? (:step record))]
   :post [(vector? %) (= (count %) (count (:step record)))
          (every? (fn [row] (or (nil? row) (exact-rational? (:value row)))) %)]}
  (logcert/with-exp-taylor-cache (fn [] (mapv shift-row (:step record)))))
