(ns futon2.aif.wm.plan-preference
  "B2 on claude-67's provisional reading of 2026-12-29."
  (:require [clojure.set :as set]
            [futon2.aif.wm.lifecycle-hole-fit-lines :as fit]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(defn wanted-set
  "Union of the Statement facts for in-scope rows, as in
  LifecyclePlanBoundary.missing and report (lines 27–32). Supply the P1
  table and the same UTF-8 bytes. Refuse unstated wants before taking
  the union so an absent Statement cannot count as an empty want."
  [table bytes]
  (if (= :refused (:status table))
    table
    (let [rows (filter #(= :in-scope (:scope %)) (:holes table))
          missing (mapv :id (remove #(get-in % [:typing :statement]) rows))]
      (if (seq missing)
        {:status :refused :reason :want-unstated :rows missing}
        (into #{} (map #(fit/statement-span bytes %)) rows)))))

(defn plan-preference
  "Raw mass for a K39 outcome under CascadeBuildPlanPreference.lean:8–15.
  Only the visible start matters. A fill appears at the next plan turn's
  start (LifecyclePlanBoundary.nextStart, lines 72–82, Example.changed,
  lines 143–146). A final finish alone is invisible (WantedFact.
  final_finish_invisible, lines 87–95). Phase exits are excluded."
  [wanted outcome]
  (let [{:keys [high low]} (:plan-preference provisional/settings)]
    (cond
      (= :refused (:status wanted)) wanted
      (not (and (number? low) (number? high) (< 0 low high)))
      {:status :refused :reason :invalid-plan-weights}
      (set/subset? wanted (first (:snapshot outcome))) high
      :else low)))

(defn canonical-plan
  "Return the normalized outcome-to-mass map, using the full finite
  snapshot and verdict product supplied by the caller. Include outcomes
  of zero likelihood, as in normalizePlan and canonicalPlan (lines 19–52)."
  [wanted outcomes]
  (let [masses (into {} (map (fn [o] [o (plan-preference wanted o)])) outcomes)
        refusal (some #(when (= :refused (:status %)) %) (vals masses))]
    (if refusal
      refusal
      (let [total (reduce + 0 (vals masses))]
        (if (zero? total)
          {:status :refused :reason :zero-total}
          (update-vals masses #(/ % total)))))))
