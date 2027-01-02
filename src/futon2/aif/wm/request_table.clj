(ns futon2.aif.wm.request-table
  "LifecycleRequestChoice.lean at mathlib4 ddf64c9314. Learn the coverage
   of a pattern request from one answer per move. Receipt reading follows
   LifecycleRequestTable."
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.plan-typing-choice :as plan]))

(defn settings
  "LifecycleRequestChoice.startCounts. All starting mass is on full.
   Strength and rates come from LifecycleRequestTable.settings."
  []
  {:pre []}
  {:full 1 :strength 10 :rates {:eta 1 :omega 1}})

(defn seed
  "LifecycleRequestChoice.startCounts. Put the whole strength on full."
  []
  {:pre []}
  {:full (:strength (settings)) :part 0 :none-fits 0})

(defn- refusal [reason]
  {:pre []}
  {:status :refused :reason reason})

(defn- plain-map? [value]
  {:pre []}
  (and (map? value) (not (record? value)) (not (sorted? value))))

(defn- plain-set? [value]
  {:pre []}
  (and (set? value) (not (sorted? value))))

(defn- exact? [value]
  {:pre []}
  (or (integer? value) (ratio? value)))

(defn- concentration? [value]
  {:pre []}
  (and (exact? value) (pos? value)))

(defn- counts?
  "LifecycleRequestChoice.Counts. Exact nonnegative cells with positive total."
  [counts]
  {:pre []}
  (and (plain-map? counts) (= 3 (count counts))
       (let [full (get counts :full)
             part (get counts :part)
             none-fits (get counts :none-fits)]
         (and (exact? full) (<= 0 full)
              (exact? part) (<= 0 part)
              (exact? none-fits) (<= 0 none-fits)
              (or (pos? full) (pos? part) (pos? none-fits))))))

(defn- outcome? [outcome]
  {:pre []}
  (contains? #{:full :part :none-fits} outcome))

(defn- rates? [rates]
  {:pre []}
  (and (plain-map? rates) (= 2 (count rates))
       (exact? (:eta rates)) (<= 0 (:eta rates))
       (concentration? (:omega rates)) (<= (:omega rates) 1)))

(defn total
  "LifecycleRequestChoice.total. Sum the three concentrations."
  [counts]
  {:pre []}
  (if (counts? counts)
    (let [fitted (+' (:full counts) (:part counts))]
      (+' fitted (:none-fits counts)))
    (refusal :invalid-request-counts)))

(defn law
  "LifecycleRequestChoice.law. Give the probability of one answer."
  [counts outcome]
  {:pre []}
  (cond
    (not (counts? counts)) (refusal :invalid-request-counts)
    (not (outcome? outcome)) (refusal :invalid-request-outcome)
    :else (/ (get counts outcome) (total counts))))

(defn- add-cell [rates counts observed cell]
  {:pre []}
  (+' (*' (:omega rates) (get counts cell)) (if (= observed cell) (:eta rates) 0)))

(defn add
  "LifecycleRequestChoice.add. Retain omega of every cell and add eta to the observed cell."
  [rates counts outcome]
  {:pre []}
  (cond
    (not (rates? rates)) (refusal :invalid-request-rates)
    (not (counts? counts)) (refusal :invalid-request-counts)
    (not (outcome? outcome)) (refusal :invalid-request-outcome)
    :else {:full (add-cell rates counts outcome :full)
           :part (add-cell rates counts outcome :part)
           :none-fits (add-cell rates counts outcome :none-fits)}))

(defn- covered-none? [owed missed]
  {:pre [(set? owed) (set? missed)]}
  (let [facts (vec owed) i 0]
    ^{:decreases (-' (count facts) i)}
    (loop [i i]
      (or (= i (count facts))
          (and (contains? missed (get facts i)) (recur (inc' i)))))))

(defn reading
  "LifecycleRequestTable.reading. Interpret the saved comparison for this row."
  [row owed entry]
  {:pre []}
  (cond
    (not (string? row)) (refusal :invalid-request-row)
    (not (plain-set? owed)) (refusal :invalid-request-owed)
    (not (vector? entry)) (refusal :invalid-request-entry)
    :else
    (let [data (get entry 1)]
      (cond
        (not (contains? #{:none-fits :fitted} (get entry 0))) nil
        (not (and (plain-map? data) (string? (:row data)))) (refusal :invalid-request-entry)
        (not= row (:row data)) nil
        (= :none-fits (get entry 0)) :none-fits
        :else
        (case (get entry 2)
          :does-not :none-fits
          :fits (let [missed (get entry 3)]
                  (cond
                    (nil? missed) nil
                    (not (plain-set? missed)) (refusal :invalid-request-comparison)
                    (not (and (plain-map? (:judgment data)) (click/positive? data))) nil
                    (empty? missed) :full
                    (covered-none? owed missed) :none-fits
                    :else :part))
          nil)))))

(defn- answer? [answer]
  {:pre []}
  (or (nil? answer) (outcome? answer)))

(defn batch
  "LifecycleRequestTable.batch. A batch supplies at most one answer."
  [answers]
  {:pre []}
  (if (and (vector? answers) (every? answer? answers))
    (let [present (set answers)]
      (cond
        (contains? present :full) :full
        (contains? present :part) :part
        (contains? present :none-fits) :none-fits
        :else nil))
    (refusal :invalid-request-batch)))

(defn- saved-row? [row]
  {:pre []}
  (and (plain-map? row) (string? (get-in row [:hole :id]))
       (or (nil? (:needs row)) (and (vector? (:needs row)) (every? string? (:needs row))))))

(defn- saved-boundary? [saved]
  {:pre []}
  (and (plain-map? saved)
       (let [mission (:mission saved)]
         (and (plain-map? mission)
              (let [rows (:rows mission) goals (:want-of mission)]
                (and (vector? rows) (every? saved-row? rows) (plain-map? goals)
                     (every? plain-set? (vec (vals goals))) (plain-set? (:stated mission))
                     (vector? (:trail saved))))))))

(defn- new-answers [row owed trail i]
  {:pre [(vector? trail) (integer? i) (<= 0 i) (<= i (count trail))]}
  ^{:decreases (-' (count trail) i)}
  (loop [i i answers []]
    (if (= i (count trail))
      (batch answers)
      (let [answer (reading row owed (get trail i))]
        (if (:reason answer)
          answer
          (recur (inc' i) (conj answers answer)))))))

(defn reply
  "LifecycleRequestTable.reply. Read only the suffix added by a fit-row move."
  [before after action]
  {:pre []}
  (cond
    (and (not (vector? action)) (not= :stop action)) (refusal :invalid-request-action)
    (not= :fit-row (get action 0)) nil
    (not (and (= 2 (count action)) (string? (get action 1)))) (refusal :invalid-request-action)
    (not (and (saved-boundary? before) (plain-map? after) (vector? (:trail after))))
    (refusal :invalid-request-boundary)
    :else
    (let [row (get action 1)
          owed (click/owed before {:hole {:id row}})
          trail (:trail after)]
      (new-answers row owed trail (min (count (:trail before)) (count trail))))))

(defn- natural? [value]
  {:pre []}
  (and (integer? value) (<= 0 value)))

(defn- identity? [id]
  {:pre []}
  (and (vector? id) (= 2 (count id)) (string? (get id 0)) (natural? (get id 1))))

(defn receipt
  "LifecycleRequestTable.Receipt. A stable click and move identify one answer."
  [id answer]
  {:pre []}
  (cond
    (not (identity? id)) (refusal :invalid-request-id)
    (not (answer? answer)) (refusal :invalid-request-answer)
    :else {:id id :answer answer}))

(defn- receipt-error [receipt-value]
  {:pre []}
  (cond
    (not (and (plain-map? receipt-value) (= 2 (count receipt-value))
              (contains? receipt-value :answer))) (refusal :invalid-request-receipt)
    (not (identity? (:id receipt-value))) (refusal :invalid-request-id)
    (not (answer? (:answer receipt-value))) (refusal :invalid-request-answer)
    :else nil))

(defn- positions? [positions]
  {:pre []}
  (and (plain-set? positions) (every? natural? (vec positions))))

(defn- seen? [seen]
  {:pre []}
  (and (plain-map? seen) (every? string? (vec (keys seen)))
       (every? positions? (vec (vals seen)))))

(defn- table-error [table-value]
  {:pre []}
  (cond
    (not (and (plain-map? table-value) (= 2 (count table-value)))) (refusal :invalid-request-table)
    (not (counts? (:counts table-value))) (refusal :invalid-request-counts)
    (not (seen? (:seen table-value))) (refusal :invalid-request-seen)
    :else nil))

(defn table
  "LifecycleRequestChoice.Table. Store seen move numbers by scalar click id."
  [counts seen]
  {:pre []}
  (let [result {:counts counts :seen seen}]
    (or (table-error result) result)))

(defn initial
  "LifecycleRequestChoice.initial. Start with the seed and an empty ledger."
  []
  {:pre []}
  (table (seed) {}))

(defn- update-valid [rates table-value receipt-value]
  {:pre []}
  (let [id (:id receipt-value) click-id (get id 0) position (get id 1)
        seen (:seen table-value) positions (get seen click-id #{})
        counts (:counts table-value) answer (:answer receipt-value)]
    (if (contains? positions position)
      table-value
      {:counts (if (nil? answer) counts (add rates counts answer))
       :seen (assoc seen click-id (conj positions position))})))

(defn update-table
  "LifecycleRequestChoice.update. Keep the first use of an id, including silence."
  [rates table-value receipt-value]
  {:pre []}
  (or (when-not (rates? rates) (refusal :invalid-request-rates))
      (table-error table-value)
      (receipt-error receipt-value)
      (update-valid rates table-value receipt-value)))

(defn from-move
  "LifecycleRequestTable.fromMove. The caller supplies the replay-stable id."
  [id before after action]
  {:pre []}
  (if (identity? id)
    (let [answer (reply before after action)]
      (if (:reason answer) answer (receipt id answer)))
    (refusal :invalid-request-id)))

(defn carry
  "LifecycleRequestChoice.carry. Apply receipts in supplied move order."
  [rates table-value receipts]
  {:pre []}
  (let [error (or (when-not (rates? rates) (refusal :invalid-request-rates))
                  (table-error table-value))]
    (cond
      error error
      (not (vector? receipts)) (refusal :invalid-request-receipts)
      :else
      (let [i 0]
        ^{:decreases (-' (count receipts) i)}
        (loop [i i current table-value]
          (if (= i (count receipts))
            current
            (let [item (get receipts i)
                  fault (receipt-error item)]
              (if fault fault (recur (inc' i) (update-valid rates current item))))))))))

(defn- probability? [value]
  {:pre []}
  (and (exact? value) (<= 0 value) (<= value 1)))

(defn request-chance
  "LifecycleRequestTable.requestChance. Full coverage precedes the typing and fill readings."
  [saved row cover]
  {:pre []}
  (cond
    (not (saved-boundary? saved)) (refusal :invalid-request-boundary)
    (not (every? vector? (:trail saved))) (refusal :invalid-request-trail)
    (not (string? row)) (refusal :invalid-request-row)
    (not (probability? cover)) (refusal :invalid-request-chance)
    :else
    (let [belief (click/typing-belief saved row)]
      (if (exact? belief)
        (*' cover (plan/request-chance saved row))
        (refusal :invalid-request-typing-belief)))))

(defn chance-of
  "LifecycleRequestTable.chanceOf. A named fit keeps the existing chance."
  [saved entry counts]
  {:pre []}
  (cond
    (not (counts? counts)) (refusal :invalid-request-counts)
    (not (and (plain-map? entry) (or (nil? (:kind entry))
                                     (= :fit (:kind entry)) (= :request (:kind entry)))))
    (refusal :invalid-request-plan-entry)
    :else (request-chance saved (plan/owner entry)
                          (if (= :request (:kind entry)) (law counts :full) 1))))

(defn- selected-entries [saved entries counts indices i result]
  {:pre [(vector? entries) (vector? indices) (integer? i) (<= 0 i) (<= i (count indices))]}
  ^{:decreases (-' (count indices) i)}
  (loop [i i result result]
    (if (= i (count indices))
      result
      (let [index (get indices i)
            entry (when (< index (count entries)) (get entries index))
            chance (chance-of saved entry counts)]
        (cond
          (:reason chance) chance
          (not (plain-set? (plan/yields entries index))) (refusal :invalid-request-yield)
          :else (recur (inc' i) (assoc result index (assoc entry :request-table-chance chance))))))))

(defn- planned-chance [_saved entry]
  {:pre []}
  (:request-table-chance entry))

(defn prediction
  "LifecycleRequestTable.prediction, pointwise. Reuse the planner's hand-over
   law and read its mass at finish. The supplied catalogue is in planner index order."
  [view saved entries counts partial start finish]
  {:pre []}
  (cond
    (not (counts? counts)) (refusal :invalid-request-counts)
    (not (saved-boundary? saved)) (refusal :invalid-request-boundary)
    (not (and (plain-map? view) (vector? entries) (plain-map? partial)
              (keyword? (:phase partial)) (plain-set? start) (plain-set? finish)
              (string? (:text view)) (string? (:text-hash view)) (vector? (:library view))
              (or (nil? (:splits saved)) (vector? (:splits saved)))
              (every? vector? (:trail saved))
              (plain-set? (:squares partial)) (every? natural? (vec (:squares partial)))))
    (refusal :invalid-request-prediction)
    :else
    (let [selected (selected-entries saved entries counts (vec (sort (:squares partial))) 0 entries)
          ids (if (:reason selected) selected (plan/attempts view saved))]
      (cond
        (:reason selected) selected
        (:refusal ids) ids
        :else
        (let [mass (plan/hand-over saved selected ids planned-chance partial start)]
          (if (:refusal mass) mass (get mass finish 0)))))))
