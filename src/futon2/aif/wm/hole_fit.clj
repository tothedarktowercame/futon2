(ns futon2.aif.wm.hole-fit
  "Finite-set checks for DarkTower.AIF.HoleFit and JointFit.
  Facts, citations and judgments are supplied by the caller."
  (:require [clojure.set :as set]))

(defn hole-fit
  "Check HoleFit in declaration order, expanding JointFit into its four
  clauses. Each judgment gets the hole and the corners it judges."
  [{:keys [holds]} want square {:keys [tension ground result]} hole]
  (let [{i :if w :however g :because r :then} square
        failed (cond-> []
                 (not (set/subset? i holds)) (conj :if-held)
                 (not (set/subset? w holds)) (conj :however-held)
                 (not (set/subset? g holds)) (conj :because-held)
                 (not= r want) (conj :then-is-want)
                 (set/subset? want holds) (conj :want-not-held)
                 (empty? w) (conj :however-nonempty)
                 (not (tension hole i w)) (conj :tension)
                 (not (ground hole i w g)) (conj :ground)
                 (not (result hole i w g r)) (conj :result))]
    (if (empty? failed)
      {:status :fit}
      {:status :not-fit :failed failed})))

(defn guard?
  "Check the applied square's guard. A fit enables it when no spoiler holds."
  [{i :if w :however g :because r :then spoiled :spoiled-by} holds]
  (and (set/subset? (set/union i w g) holds)
       (empty? (set/intersection spoiled holds))
       (not (set/subset? r holds))))

(defn after
  "Context.after on the successful branch. Keep each old citation and
  call new-id only for a newly held fact."
  [{:keys [holds cite]} square new-id]
  (let [produced (:then square)]
    {:holds (set/union holds produced)
     :cite (reduce (fn [ids fact] (assoc ids fact (new-id fact)))
                   cite (set/difference produced holds))}))
