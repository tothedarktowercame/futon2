(ns futon2.aif.wm.hole-fit
  "Finite-set checks for DarkTower.AIF.HoleFit and JointFit.
  Facts, citations and judgments are supplied by the caller."
  (:require [clojure.set :as set]))

(defn- every-contained?
  "True when s contains each element of xs, in xs's seq order."
  [xs s]
  (let [pending (seq xs)]
    ^{:decreases (count pending)}
    (loop [pending pending]
      (cond
        (nil? pending) true
        (contains? s (first pending)) (recur (next pending))
        :else false))))

(defn- subset-of?
  "clojure.set/subset? written as a count check and a membership scan."
  [xs s]
  (and (<= (count xs) (count s)) (every-contained? xs s)))

(defn hole-fit
  "Check HoleFit in declaration order, expanding JointFit into its four
  clauses. Each judgment gets the hole and the corners it judges."
  [{:keys [holds]} want square {:keys [tension ground result]} hole]
  (let [{i :if w :however g :because r :then} square
        failed (cond-> []
                 (not (subset-of? i holds)) (conj :if-held)
                 (not (subset-of? w holds)) (conj :however-held)
                 (not (subset-of? g holds)) (conj :because-held)
                 (not= r want) (conj :then-is-want)
                 (subset-of? want holds) (conj :want-not-held)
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
  (and (subset-of? (set/union i w g) holds)
       (empty? (set/intersection spoiled holds))
       (not (subset-of? r holds))))

(defn after
  "Context.after on the successful branch. Keep each old citation and
  call new-id only for a newly held fact."
  [{:keys [holds cite]} square new-id]
  (let [produced (:then square)
        pending (seq (set/difference produced holds))
        cited ^{:decreases (count pending)}
        (loop [pending pending ids cite]
          (if (nil? pending)
            ids
            (recur (next pending) (assoc ids (first pending) (new-id (first pending))))))]
    {:holds (set/union holds produced)
     :cite cited}))
