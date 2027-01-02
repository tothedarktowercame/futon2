(ns futon2.aif.wm.plan-preference
  "CascadeBuildPlanPreference with the provisional fact base of 2026-12-31."
  (:require [clojure.set :as set]
            [futon2.aif.wm.lifecycle-hole-fit-lines :as fit]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(defn- in-scope?
  "A P1 row whose scope is in scope (LifecyclePlanBoundary.missing)."
  [row]
  (= :in-scope (get row :scope)))

(defn- unstated?
  "A P1 row with no Statement in its typing."
  [row]
  (not (get (get row :typing) :statement)))

(defn- row-id [row]
  (get row :id))

(defn- statement-spans
  "The Statement spans of ROWS in row order, as a set. Calls
  fit/statement-span once per row, in order."
  [bytes rows]
  {:pre [(vector? rows)]}
  (let [index 0 spans #{}]
    ^{:decreases (-' (count rows) index)}
    (loop [index index spans spans]
      (if (< index (count rows))
        (recur (inc index) (conj spans (fit/statement-span bytes (get rows index))))
        spans))))

(defn wanted-set
  "Union of the Statement facts for in-scope rows, as in
  LifecyclePlanBoundary.missing and report (lines 27–32). Supply the P1
  table and the same UTF-8 bytes. Refuse unstated wants before taking
  the union so an absent Statement cannot count as an empty want."
  [table bytes]
  (if (= :refused (:status table))
    table
    (let [rows (filterv in-scope? (get table :holes))
          missing (mapv row-id (filterv unstated? rows))]
      (if (pos? (count missing))
        {:status :refused :reason :want-unstated :rows missing}
        (statement-spans bytes rows)))))

(defn fact-base
  "CascadeBuildPlanPreference.factBase. Positive, strictly increasing
  weights require an exact rational base above one."
  []
  (let [base (get (get provisional/settings :plan-preference) :base)]
    (if (and (rational? base) (> base 1))
      (rationalize base)
      {:status :refused :reason :invalid-plan-weights})))

(defn- power
  "BASE multiplied N times onto one, left to right, with *' (so no Long
  overflow). N is a count."
  [base n]
  {:pre [(nat-int? n)]}
  (let [k n acc 1]
    ^{:decreases k}
    (loop [k k acc acc]
      (if (pos? k)
        (recur (dec k) (*' acc base))
        acc))))

(defn fact-weight
  "CascadeBuildPlanPreference.factWeight. Multiply once for each wanted
  fact visible at the start. The empty product is one."
  [wanted visible]
  (let [base (fact-base)]
    (if (map? base)
      base
      (power base (count (set/intersection wanted visible))))))

(defn plan-preference
  "Raw mass for a K39 outcome under CascadeBuildPlanPreference.PlanPreference.
  Only the visible start matters. A fill appears at the next plan turn's
  start (LifecyclePlanBoundary.nextStart). A final finish alone is invisible
  (WantedFact.final_finish_invisible). Phase exits are excluded."
  [wanted outcome]
  (if (= :refused (:status wanted))
    wanted
    (fact-weight wanted (first (:snapshot outcome)))))

(defn canonical-plan
  "Return the normalized outcome-to-mass map, using the full finite
  snapshot and verdict product supplied by the caller. Include outcomes
  of zero likelihood, as in normalizePlan and canonicalPlan."
  [wanted outcomes]
  (let [masses (into {} (map (fn [o] [o (plan-preference wanted o)])) outcomes)
        refusal (some #(when (= :refused (:status %)) %) (vals masses))]
    (if refusal
      refusal
      (let [total (reduce +' 0 (vals masses))]
        (if (zero? total)
          {:status :refused :reason :zero-total}
          (update-vals masses #(/ % total)))))))
