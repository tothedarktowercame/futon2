(ns futon2.aif.wm.start-table
  "LifecycleStartLearning at fa75aae1de. Learn a shared starting belief
   from the first judged attempts on fresh mission rows. Freshness follows
   the uncommitted LifecycleStartChoice-c.lean. This table changes
   nothing a click does. Supply :strength, :initial and :floor together.
   The floor is supplied by the caller, including the ruled one fifth."
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.plan-typing-choice :as plan]))

(defn- refusal [reason]
  {:status :refused :reason reason})

(defn- refused? [value]
  (= :refused (:status value)))

(defn- plain-map? [value]
  (and (map? value) (not (record? value)) (not (sorted? value))))

(defn- exact? [value]
  (or (integer? value) (ratio? value)))

(defn- positive-count? [value]
  (and (exact? value) (pos? value)))

(defn- probability? [value]
  (and (exact? value) (<= 0 value) (<= value 1)))

(defn- settings? [settings]
  (and (plain-map? settings) (= 3 (count settings))
       (positive-count? (:strength settings))
       (exact? (:initial settings)) (< 0 (:initial settings)) (< (:initial settings) 1)
       (probability? (:floor settings)) (< (:floor settings) 1)))

(defn- counts? [counts]
  (and (plain-map? counts) (= 2 (count counts))
       (positive-count? (:yes counts)) (positive-count? (:no counts))))

(defn seed
  "LifecycleStartLearning.seed. Split the supplied strength at the initial chance."
  [settings]
  {:pre []}
  (if (settings? settings)
    (let [strength (:strength settings) b (:initial settings)]
      {:yes (*' strength b) :no (*' strength (-' 1 b))})
    (refusal :invalid-settings)))

(defn total
  "LifecycleStartLearning.Counts.total. Sum the two positive counts."
  [counts]
  {:pre []}
  (if (counts? counts)
    (+' (:yes counts) (:no counts))
    (refusal :invalid-counts)))

(defn raw
  "LifecycleStartLearning.Counts.raw. Read the normalized holds count."
  [counts]
  {:pre []}
  (let [mass (total counts)]
    (if (refused? mass) mass (/ (:yes counts) mass))))

(defn start
  "LifecycleStartLearning.Counts.start. The floor applies to the reading."
  [settings counts]
  {:pre []}
  (if (settings? settings)
    (let [ratio (raw counts)]
      (if (refused? ratio) ratio (max (:floor settings) ratio)))
    (refusal :invalid-settings)))

(defn count-vector
  "LifecycleStartLearning.Counts.vector in holds, fails order."
  [counts]
  {:pre []}
  (if (counts? counts)
    [(:yes counts) (:no counts)]
    (refusal :invalid-counts)))

(defn- verdict? [value]
  (contains? #{:recorded-mismatch :passing-witness} value))

(defn estimate
  "LifecycleStartLearning.estimate. The existing click's binary Bayes update."
  [belief verdict]
  {:pre []}
  (cond
    (not (probability? belief)) (refusal :invalid-belief)
    (not (verdict? verdict)) (refusal :invalid-verdict)
    :else (click/update belief verdict)))

(defn reading
  "LifecycleStartLearning.reading in holds, fails order."
  [belief verdict]
  {:pre []}
  (let [q (estimate belief verdict)]
    (if (refused? q) q [q (-' 1 q)])))

(defn add
  "LifecycleStartLearning.add. Add one soft observation at the guarded prior."
  [settings counts verdict]
  {:pre []}
  (let [belief (start settings counts)
        mass (if (refused? belief) belief (reading belief verdict))]
    (if (refused? mass)
      mass
      {:yes (+' (:yes counts) (get mass 0))
       :no (+' (:no counts) (get mass 1))})))

(defn row-key?
  "LifecycleStartLearning.Key is [mission-id row-id]."
  [key]
  {:pre []}
  (and (vector? key) (= 2 (count key))
       (string? (get key 0)) (string? (get key 1))))

(defn- cost-receipt? [mark]
  (or (nil? mark) (and (plain-map? mark) (nil? (cost/receipt-error mark)))))

(defn receipt?
  "LifecycleStartLearning.Receipt holds the row key, optional cost receipt and final verdict."
  [receipt]
  {:pre []}
  (and (plain-map? receipt) (= 3 (count receipt)) (contains? receipt :mark)
       (row-key? (:key receipt)) (cost-receipt? (:mark receipt))
       (verdict? (:verdict receipt))))

(defn- unique-keys? [seen]
  (let [n (count seen) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (or (= i n)
          (and (not (click/includes-key? seen (get seen i) (inc' i)))
               (recur (inc' i)))))))

(defn- receipt-id? [id]
  (string? id))

(defn table?
  "LifecycleStartLearning.Table. Store seen row keys in a vector and receipt ids in a scalar set."
  [table]
  {:pre []}
  (and (plain-map? table) (= 4 (count table)) (counts? (:counts table))
       (vector? (:seen table)) (every? row-key? (:seen table)) (unique-keys? (:seen table))
       (set? (:used table)) (not (sorted? (:used table))) (every? receipt-id? (:used table))
       (integer? (:omitted table)) (<= 0 (:omitted table))))

(defn initial
  "LifecycleStartLearning.initial. Seed the pool and start with empty receipt history."
  [settings]
  {:pre []}
  (let [counts (seed settings)]
    (if (refused? counts)
      counts
      {:counts counts :seen [] :used #{} :omitted 0})))

(defn- omit [table]
  (assoc table :omitted (inc' (:omitted table))))

(defn- advance [settings table receipt]
  (let [key (:key receipt)]
    (if (click/includes-key? (:seen table) key 0)
      table
      (let [seen (assoc table :seen (conj (:seen table) key))
            mark (:mark receipt)]
        (if (or (nil? mark) (contains? (:used table) (:id mark)))
          (omit seen)
          (let [used (assoc seen :used (conj (:used table) (:id mark)))]
            (if (and (= :attempt-fill (:kind mark)) (some? (cost/receipt-level mark)))
              (assoc used :counts (add settings (:counts table) (:verdict receipt)))
              (omit used))))))))

(defn update-table
  "LifecycleStartLearning.update. Consume the first judgment on this row
   and the first occurrence of its receipt id. Learn from whole attempts."
  [settings table receipt]
  {:pre []}
  (cond
    (not (settings? settings)) (refusal :invalid-settings)
    (not (table? table)) (refusal :invalid-table)
    (not (receipt? receipt)) (refusal :invalid-start-receipt)
    :else (advance settings table receipt)))

(defn carry
  "LifecycleStartLearning.carry. Apply receipts in their supplied order."
  [settings table receipts]
  {:pre []}
  (cond
    (not (settings? settings)) (refusal :invalid-settings)
    (not (table? table)) (refusal :invalid-table)
    (not (or (vector? receipts) (list? receipts))) (refusal :invalid-start-receipts)
    :else (let [items (vec receipts) n (count items) i 0]
            ^{:decreases (-' n i)}
            (loop [i i current table]
              (if (= i n)
                current
                (let [receipt (get items i)]
                  (if (receipt? receipt)
                    (recur (inc' i) (advance settings current receipt))
                    (refusal :invalid-start-receipt))))))))

(defn- row? [row]
  (and (plain-map? row) (plain-map? (:hole row))
       (string? (get-in row [:hole :id]))
       (or (nil? (:belief row)) (exact? (:belief row)))))

(defn- row-save? [saved]
  (and (plain-map? saved) (plain-map? (:mission saved))
       (vector? (get-in saved [:mission :rows]))
       (every? row? (get-in saved [:mission :rows]))))

(defn recorded
  "LifecycleStartLearning.recorded. Read the stored belief, if any, of the first matching row."
  [saved id]
  {:pre []}
  (cond
    (not (string? id)) (refusal :invalid-row-id)
    (not (row-save? saved)) (refusal :invalid-saved-rows)
    :else (:belief (click/find-row saved id))))

(defn- trail-entry? [entry]
  (and (vector? entry) (keyword? (first entry))))

(defn- observation-row? [observation]
  (and (plain-map? observation) (string? (:hole-id observation))))

(defn- result-entry? [entry]
  (and (trail-entry? entry)
       (let [data (get entry 1)]
         (case (first entry)
           :fill (let [observation (get entry 2)]
                   (and (observation-row? observation) (verdict? (:value observation))))
           :not-done (and (plain-map? data) (string? (:row data)))
           :part-refuted (and (plain-map? data) (contains? data :parent)
                              (or (nil? (:parent data)) (string? (:parent data)))
                              (observation-row? (:reading data)))
           true))))

(defn- part-id? [part]
  (and (plain-map? part) (string? (:id part))))

(defn- split-entry? [entry]
  (and (plain-map? entry) (boolean? (:accepted entry)) (boolean? (:ended entry))
       (let [proposal (:proposal entry)]
         (and (plain-map? proposal) (row? (:parent proposal))
              (vector? (:parts proposal)) (every? part-id? (:parts proposal))))))

(defn- names-result?
  "LifecycleStartChoice.namesResult in the uncommitted LifecycleStartChoice-c.lean."
  [entry id]
  (case (first entry)
    :fill (= id (get-in entry [2 :hole-id]))
    :not-done (= id (get-in entry [1 :row]))
    :part-refuted (and (some? (get-in entry [1 :parent]))
                       (= id (get-in entry [1 :reading :hole-id])))
    false))

(defn- split-names-row? [entry id]
  (and (:accepted entry)
       (let [proposal (:proposal entry)
             parts (:parts proposal)
             n (count parts) i 0]
         (or (= id (get-in proposal [:parent :hole :id]))
             ^{:decreases (-' n i)}
             (loop [i i]
               (and (< i n)
                    (or (= id (:id (get parts i))) (recur (inc' i)))))))))

(defn- has-own-result?
  "LifecycleStartChoice.hasOwnResult in the uncommitted LifecycleStartChoice-c.lean."
  [saved id]
  (let [trail (:trail saved)
        splits (get saved :splits [])
        n (count trail)
        k (count splits) i 0]
    (or ^{:decreases (-' n i)}
        (loop [i i]
          (and (< i n)
               (or (names-result? (get trail i) id) (recur (inc' i)))))
        ^{:decreases (-' k i)}
        (loop [i i]
          (and (< i k)
               (or (split-names-row? (get splits i) id) (recur (inc' i))))))))

(defn fresh?
  "LifecycleStartChoice.fresh in the uncommitted LifecycleStartChoice-c.lean.
   No own result and either an absent belief or the birth belief of one half."
  [saved id]
  {:pre []}
  (let [belief (recorded saved id)
        splits (get saved :splits [])]
    (cond
      (refused? belief) belief
      (not (and (vector? (:trail saved)) (every? result-entry? (:trail saved))))
      (refusal :invalid-saved-trail)
      (not (and (vector? splits) (every? split-entry? splits)))
      (refusal :invalid-saved-splits)
      :else (and (not (has-own-result? saved id)) (or (nil? belief) (= 1/2 belief))))))

(defn prior
  "LifecycleStartChoice.prior in the uncommitted LifecycleStartChoice-c.lean.
   Fresh rows read the pool. Other rows use the ordinary attempt prior."
  [settings counts saved id]
  {:pre []}
  (let [fresh (fresh? saved id)]
    (cond
      (refused? fresh) fresh
      (not (settings? settings)) (refusal :invalid-settings)
      (not (counts? counts)) (refusal :invalid-counts)
      fresh (start settings counts)
      :else (click/prior saved [:attempt-fill id]))))

(defn- attempt? [action]
  (and (vector? action) (= :attempt-fill (first action))))

(defn- action? [action]
  (or (= :stop action) (= :done action)
      (and (vector? action) (string? (get action 1))
           (case (first action)
             (:fit-row :write-pattern :attempt-fill :ask-split) (= 2 (count action))
             :type-hole (let [key (get action 2)]
                          (and (= 3 (count action)) (vector? key) (= 2 (count key))
                               (string? (get key 0)) (string? (get key 1))))
             :split-by (and (= 3 (count action)) (string? (get action 2)))
             false))))

(defn- move? [move]
  (and (plain-map? move) (action? (:action move))
       (plain-map? (:before move)) (vector? (get-in move [:before :trail]))
       (plain-map? (:after move)) (vector? (get-in move [:after :trail]))
       (cost-receipt? (:receipt move))))

(defn- first-added-entry [move]
  (get (get-in move [:after :trail]) (count (get-in move [:before :trail]))))

(defn move-verdict
  "LifecycleStartLearning.Move.verdict. A deliberate copy of whole-click/outcome
   so the table does not depend on the whole click it will help supply. Both
   read the first added fill and ignore later entries. This reader also
   returns named refusals for malformed input."
  [move]
  {:pre []}
  (cond
    (not (move? move)) (refusal :invalid-move)
    (not (attempt? (:action move))) nil
    :else (let [index (count (get-in move [:before :trail]))
                after (get-in move [:after :trail])
                entry (first-added-entry move)]
            (cond
              (>= index (count after)) nil
              (not (trail-entry? entry)) (refusal :invalid-move-entry)
              (= :fill (first entry)) (let [detail (get entry 2)
                                          verdict (when (plain-map? detail) (:value detail))]
                                      (if (verdict? verdict) verdict (refusal :invalid-verdict)))
              :else nil))))

(defn read-move
  "LifecycleStartChoice.readFirst in the uncommitted LifecycleStartChoice-c.lean.
   Learn only from the first added entry when it is a fill of this fresh row."
  [move]
  {:pre []}
  (cond
    (not (move? move)) (refusal :invalid-move)
    (not (attempt? (:action move))) nil
    :else (let [before (:before move)
                id (get-in move [:action 1])
                fresh (fresh? before id)]
            (cond
              (refused? fresh) fresh
              (not (and fresh (click/find-row before id))) nil
              :else (let [verdict (move-verdict move)
                          entry (first-added-entry move)
                          observation (get entry 2)
                          mission-entry (get-in before [:mission :entry])
                          mission (when (plain-map? mission-entry) (:id mission-entry))]
                      (cond
                        (refused? verdict) verdict
                        (nil? verdict) nil
                        (not (observation-row? observation)) (refusal :invalid-move-entry)
                        (not= id (:hole-id observation)) nil
                        (not (string? mission)) (refusal :invalid-row-key)
                        :else {:key [mission id] :mark (:receipt move) :verdict verdict}))))))

(defn replay
  "LifecycleStartChoice.replayFirst in the uncommitted LifecycleStartChoice-c.lean.
   Read and carry first judgments in move order."
  [settings table moves]
  {:pre []}
  (cond
    (not (settings? settings)) (refusal :invalid-settings)
    (not (table? table)) (refusal :invalid-table)
    (not (or (vector? moves) (list? moves))) (refusal :invalid-moves)
    :else (let [items (vec moves) n (count items) i 0]
            ^{:decreases (-' n i)}
            (loop [i i current table]
              (if (= i n)
                current
                (let [receipt (read-move (get items i))]
                  (cond
                    (refused? receipt) receipt
                    (nil? receipt) (recur (inc' i) current)
                    :else (recur (inc' i) (advance settings current receipt)))))))))

(defn request-chance
  "LifecycleStartLearning.requestChance. Use the row's current typing
   prediction and the pool's starting fill belief."
  [settings counts saved id]
  {:pre []}
  (let [belief (start settings counts)]
    (cond
      (refused? belief) belief
      (not (string? id)) (refusal :invalid-row-id)
      (not (and (row-save? saved) (vector? (:trail saved))
                (every? trail-entry? (:trail saved)))) (refusal :invalid-saved-typing)
      :else (let [typing (click/typing-belief saved id)]
              (if (exact? typing)
                (plan/chance 1 (plan/bound typing) belief)
                (refusal :invalid-typing-belief))))))

(defn added
  "LifecycleStartLearning.added. Forecast at the provisional typing adequacy."
  [settings counts]
  {:pre []}
  (let [belief (start settings counts)]
    (if (refused? belief)
      belief
      (plan/chance 1 (:adequacy step/provisional) belief))))
