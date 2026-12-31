(ns futon2.aif.wm.selection-feasibility
  "SelectionFeasibilityCore and SelectionFeasibilityTrail at mathlib4 82cecabe99.
   A useful part counts as useful work. The first result for each key counts.
   A failed part confined to the split ledger gives no reading."
  (:require [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-first-step :as step]))

(def prior
  "SelectionFeasibility.prior."
  {:nothing 1/3 :part 1/3 :all 1/3})

(defn likelihood
  "SelectionFeasibility.likelihood uses the hole trial's provisional instrument."
  [state value]
  (step/instrument-likelihood (:instrument step/provisional)
                              (if (= state :nothing) :fails :holds) value))

(def channel
  "SelectionFeasibility.channel."
  (into {} (for [state (keys prior)]
             [state (into {} (for [value [:passing-witness :recorded-mismatch]]
                               [value (likelihood state value)]))])))

(defn belief
  "SelectionFeasibility.belief. Normalize the three exact joint weights."
  [values]
  (let [weights (into {} (for [[state p] prior]
                           [state (reduce * p (map (channel state) values))]))
        total (reduce + (vals weights))]
    (update-vals weights #(/ % total))))

(defn chance
  "SelectionFeasibility.chance."
  [b]
  (+ (:part b) (:all b)))

(def nowhere 3/10)

(def preference
  "SelectionFeasibility.preference. Ending order is CTauClassPreference.EndingClass."
  (let [weights [11 7 1 nowhere 3]]
    (mapv #(/ % (reduce + weights)) weights)))

(defn- saved-report?
  "EntryOn.notDone at mathlib4 dd80d94311 adds the two beliefs and the hash
   of the row's reading to the worker's verdict."
  [entry report]
  (and (= 2 (count entry)) (map? report) (string? (:text-hash report))
       (rational? (:prior report)) (rational? (:posterior report))
       (lifecycle/verdict? [:not-done (dissoc report :prior :posterior :text-hash)])))

(defn observation
  "SelectionFeasibility.observation. Reject unreadable entries outside the
   Lean carrier before scoring. A rejected answer is never a reading."
  [entry]
  (if-not (and (vector? entry) (keyword? (first entry)))
    {:refusal :malformed-trail-entry}
    (let [[tag data result] entry]
      (case tag
        :fill (if (and (map? result) (lifecycle/observation? result))
                {:kind :fill :key [:fill (:hole-id result) (:artifact-revision result)]
                 :value (:value result)}
                {:refusal :malformed-fill})
        :not-done (if (saved-report? entry data)
                    {:kind :not-done :key [:report (:row data) (:worker data) (:receipt data)]
                     :value :recorded-mismatch}
                    {:refusal :malformed-not-done})
        :returned (cond
                    (false? result) {:kind :return-without-attempt :value :recorded-mismatch}
                    (true? result) nil
                    :else {:refusal :missing-held-result})
        nil))))

(defn scan
  "SelectionFeasibility.scan. First occurrence wins even if a later
   result disagrees. A return with no held-result bit is outside Lean."
  [seen entries]
  (loop [seen seen, remaining (seq entries), readings []]
    (if-not remaining
      {:readings readings}
      (let [{:keys [key refusal] :as reading} (observation (first remaining))]
        (cond
          refusal {:refusal [refusal (- (count entries) (count remaining))]}
          (or (nil? reading) (contains? seen key)) (recur seen (next remaining) readings)
          :else (recur (if key (conj seen key) seen) (next remaining) (conj readings reading)))))))

(defn readings
  "SelectionFeasibility.readings, with source details beside the values."
  [saved]
  (scan #{} (:trail saved)))

(defn from-save
  "SelectionFeasibility.fromSave. An absent save has an empty trail."
  [saved]
  (let [result (readings saved)]
    (if (:refusal result)
      result
      (assoc result :chance (chance (belief (map :value (:readings result))))))))
