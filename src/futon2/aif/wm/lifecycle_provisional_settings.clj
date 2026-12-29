(ns futon2.aif.wm.lifecycle-provisional-settings
  "Provisional inputs for lifecycle choices and plan preferences.")

(def settings
  "PROVISIONAL — Joe, 2026-12-29:
  “I think we could set any of these settings, whatever, and then we run it in the harness with the debugger on and if it comes back to me all the time and says, oh, there's not enough detail, well, we'll have to fix it ... rather than trying to preempt this thing by figuring out what the best values are let's see if we can get it to run at all.”
  The passing witness at low cost has count four. Every other cell has count one.
  claude-67, 2026-12-29, set the provisional inclusive token ceilings for
  low, medium and high. A total above the high ceiling is over budget.
  claude-67, 2026-12-29, also set the provisional uniform cost mass of 1/4
  per bucket, starting strength 10 and per-cell floor 1/8.
  The provisional fitted square has no spoilers and inEffect 1
  (claude-67). Fit lines supply neither field.
  The plan preference weights are provisional (claude-67, 2026-12-29,
  B2). The higher weight applies when the visible start holds every want."
  (let [observations (vec (for [verdict [:passing-witness :recorded-mismatch nil]
                                cost [:low :medium :high :over-budget]]
                            [verdict cost]))]
    {:observations observations
     :cost-thresholds {:low 50000 :medium 200000 :high 1000000}
     :cost-mass {:low 1/4 :medium 1/4 :high 1/4 :over-budget 1/4}
     :start-strength 10
     :start-floor 1/8
     :spoiled-by #{}
     :in-effect 1
     :plan-preference {:high 2 :low 1}
     :preference (mapv #(if (= % [:passing-witness :low]) 4 1) observations)
     :beta 1
     :fuel 20
     :delta-beta 1/4096}))

(defn cost-mass-error
  "A return needs positive evidence in every cost class. Check the seed
  before flooring, since the floor would conceal a zero mass."
  [mass]
  (cond
    (not (and (map? mass)
              (= #{:low :medium :high :over-budget} (set (keys mass)))
              (every? #(or (integer? %) (ratio? %)) (vals mass)))) :invalid-cost-mass
    (some zero? (vals mass)) :impossible-cost-cell
    (or (some neg? (vals mass)) (not= 1 (reduce +' (vals mass)))) :invalid-cost-mass))

(defn preference
  "Normalize the provisional counts in observation order."
  []
  (let [counts (:preference settings)
        total (reduce + counts)]
    (mapv #(/ % total) counts)))
