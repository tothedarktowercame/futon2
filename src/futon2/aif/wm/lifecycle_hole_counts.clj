(ns futon2.aif.wm.lifecycle-hole-counts
  "Standalone one-step count trial for return, A and B. Counts are supplied
  in Lean order. An observation here is one fully attributed outcome and
  state, independent of the stopped-run learning protocol."
  (:require [futon2.aif.generic.model :as model]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(def units [:return :A :B])

(defn- positive-count? [n]
  (and (or (integer? n) (ratio? n)) (pos? n)))

(defn- count-row? [n xs]
  (and (vector? xs) (= n (count xs)) (every? positive-count? xs)))

(defn- normalize [xs]
  (let [total (reduce + xs)]
    (mapv #(/ % total) xs)))

(defn count-model
  "Build the generic horizon-one model from a[outcome][state],
  b[unit][state][next-state], d[state] and e[unit]. The constant preference
  comes from K4. No learning rates are needed for this single trial."
  [{:keys [a b d e]}]
  (let [{:keys [observations beta delta-beta]} provisional/settings
        n (count units)]
    (if-not (and (vector? a) (= (count observations) (count a))
                 (every? #(count-row? n %) a)
                 (vector? b) (= n (count b))
                 (every? #(and (vector? %) (= n (count %))
                               (every? (partial count-row? n) %)) b)
                 (count-row? n d))
      {:status :refused :reason :invalid-counts}
      (let [totals (apply mapv + a)
            pref (provisional/preference)]
        (model/make-model
         {:states units :actions units :observations observations
          :A (mapv (fn [s] (mapv #(/ (get % s) (get totals s)) a)) (range n))
          :B (mapv #(mapv normalize %) b)
          :D (normalize d)
          :E {:policies (model/enumerate-policies units 1) :weights e}
          :C [pref pref] :preference-extension :repeat-last
          :horizon 1 :beta-prior beta :delta-beta delta-beta
          :novelty (mapv (fn [row]
                           (mapv (fn [cell total] (/ (- (/ 1 cell) (/ 1 total)) 2))
                                 row totals))
                         a)})))))

(defn expected-novelty
  "The exact conditional mean of the novelty weights at state index s."
  [{:keys [A novelty]} s]
  (reduce + (map (fn [p row] (* p (get row s))) (get A s) novelty)))

(defn observe
  "Add a single point observation at outcome index o and state index s."
  [counts o s]
  (if (and (integer? o) (integer? s)
           (positive-count? (get-in counts [:a o s])))
    (update-in counts [:a o s] inc)
    {:status :refused :reason :invalid-observation}))
