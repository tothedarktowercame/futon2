(ns futon2.aif.wm.lifecycle-retype
  "LifecycleRetype and SituatedRetyping at 761fc87acf. Read the finding
   and the supplied alternatives. Only a chosen typing withdraws a statement."
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-split-move :as split-move]
            [futon2.aif.wm.plan-move :as move]))

(defn- trail-entry? [entry]
  (and (vector? entry) (keyword? (first entry))))

(defn- read-error [saved]
  (if (and (vector? (:trail saved)) (every? trail-entry? (:trail saved)))
    (click/save-error saved)
    :invalid-trail))

(defn- row-id [row]
  (get-in row [:hole :id]))

(defn- typing [row]
  (get-in row [:hole :typing]))

(defn- concerns? [id entry]
  (case (first entry)
    :typing (= id (get-in entry [1 :before :id]))
    :fill (= id (get-in entry [2 :hole-id]))
    false))

(defn- latest [trail id]
  (let [i (count trail)]
    ^{:decreases i}
    (loop [i i]
      (when (pos? i)
        (let [j (-' i 1)
              entry (get trail j)]
          (if (concerns? id entry) [entry j] (recur j)))))))

(defn- statement-fault?
  "SituatedRetyping.fault. Read the final judgment and its saved audit."
  [entry id text-hash statement]
  (and (= :fill (first entry))
       (= statement (get entry 1))
       (= id (get-in entry [2 :hole-id]))
       (= :recorded-mismatch (get-in entry [2 :value]))
       (= text-hash (get-in entry [6 :text-hash]))
       (= :statement (get-in entry [6 :review :diagnosis :fault]))))

(defn finding
  "LifecycleRetype.finding. Return the zero-based trail position or nil."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row)]}
  (let [error (read-error saved)]
    (if error
      {:refusal error}
      (let [[entry position] (latest (:trail saved) (row-id row))
            state (typing row)]
        (when (and (= :typed (:kind state))
                   (statement-fault? entry (row-id row) (:text-hash view) (:statement state)))
          position)))))

(defn- only-row? [rows row]
  (let [id (row-id row)
        n (count rows) i 0]
    ^{:decreases (-' n i)}
    (loop [i i found false]
      (if (= i n)
        found
        (let [other (get rows i)]
          (if (= id (row-id other))
            (if (or found (not= row other)) false (recur (inc' i) true))
            (recur (inc' i) found)))))))

(defn- open-position [view saved row]
  (let [position (finding view saved row)]
    (cond
      (:refusal position) position
      (and (some? position)
           (= :in-scope (:scope row))
           (not= :operator (get-in row [:hole :resolver :kind]))
           (= (:text-hash view) (get-in row [:hole :place :reading :content-sha256]))
           (only-row? (get-in saved [:mission :rows]) row)
           (not (click/settled? saved row))) position
      :else nil)))

(defn open-fault?
  "LifecycleRetype.openFor. A current finding on an available typed row."
  [view saved row]
  {:pre [(map? view) (map? saved) (map? row) (vector? (get-in saved [:mission :rows]))]}
  (let [position (open-position view saved row)]
    (if (:refusal position) position (some? position))))

(defn- changed-row [row id reset?]
  (if (= id (row-id row))
    (if reset?
      (if (= :typed (:kind (typing row)))
        (assoc row :belief (:adequacy step/provisional))
        row)
      (assoc row :hole (assoc (:hole row) :typing {:kind :untyped})))
    row))

(defn- changed-rows [saved id reset?]
  (let [mission (:mission saved)
        rows (:rows mission)
        n (count rows) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result []]
      (if (= i n)
        (assoc saved :mission (assoc mission :rows result))
        (recur (inc' i) (conj result (changed-row (get rows i) id reset?)))))))

(defn withdraw
  "LifecycleRetype.withdraw. Clear the statement, retaining the belief and history."
  [saved id]
  {:pre [(map? saved) (string? id) (vector? (get-in saved [:mission :rows]))]}
  (changed-rows saved id false))

(defn- candidate-on [view saved row withdrawn pattern statement]
  (let [id (row-id row)
        held (and (not= statement (:statement (typing row)))
                  (click/held-fit? view saved id pattern statement))]
    (cond
      (:refusal held) held
      (not held) false
      :else
      (let [clear (changed-row row id false)
            eligible (click/eligible-row view withdrawn pattern statement)]
        (cond
          (:refusal eligible) eligible
          (not= clear eligible) false
          :else (let [note (click/full-note view withdrawn clear (:pattern pattern))]
                  (if (:refusal note) note (some? note))))))))

(defn candidate?
  "LifecycleRetype.candidate. Require the current finding, held fit, and
   the ordinary eligibility and coverage tests on the withdrawn row."
  [view saved row pattern statement]
  {:pre [(map? view) (map? saved) (map? row) (vector? (get-in saved [:mission :rows]))
         (map? pattern) (string? statement)]}
  (let [position (open-position view saved row)]
    (cond
      (:refusal position) position
      (nil? position) false
      :else (candidate-on view saved row (withdraw saved (row-id row)) pattern statement))))

(defn- pattern-candidates [view saved row withdrawn pattern]
  (let [trail (:trail saved)
        n (count trail) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result []]
      (if (= i n)
        result
        (let [entry (get trail i)
              statement (get-in entry [1 :statement])
              fits (and (= :fitted (first entry)) (= :fits (get entry 2))
                        (candidate-on view saved row withdrawn pattern statement))]
          (if (:refusal fits)
            fits
            (recur (inc' i) (if fits (conj result [pattern statement]) result))))))))

(defn- row-candidates [view saved row patterns]
  (let [withdrawn (withdraw saved (row-id row))
        n (count patterns) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result []]
      (if (= i n)
        result
        (let [matches (pattern-candidates view saved row withdrawn (get patterns i))]
          (if (:refusal matches) matches (recur (inc' i) (into result matches))))))))

(defn candidates
  "LifecycleRetype.candidates. Pattern order, then fit order in the trail."
  [view saved row patterns]
  {:pre [(map? view) (map? saved) (map? row) (vector? (get-in saved [:mission :rows]))
         (vector? patterns)]}
  (let [position (open-position view saved row)]
    (cond
      (:refusal position) position
      (nil? position) []
      :else (row-candidates view saved row patterns))))

(defn- barred-in? [trail id hash statement]
  (let [n (count trail) i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (and (< i n)
           (if (statement-fault? (get trail i) id hash statement)
             true
             (recur (inc' i)))))))

(defn barred?
  "SituatedRetyping.barred. The same row and bytes may not reuse a statement
   found at fault, even under a different pattern key."
  [view saved id statement]
  {:pre [(map? view) (map? saved) (string? id) (string? statement)]}
  (let [error (read-error saved)]
    (if error {:refusal error} (barred-in? (:trail saved) id (:text-hash view) statement))))

(defn usable?
  "SituatedRetyping.usable. A candidate whose statement is still allowed."
  [view saved row pattern statement]
  {:pre [(map? view) (map? saved) (map? row) (vector? (get-in saved [:mission :rows]))
         (map? pattern) (string? statement)]}
  (let [candidate (candidate? view saved row pattern statement)]
    (cond
      (:refusal candidate) candidate
      candidate (not (barred-in? (:trail saved) (row-id row) (:text-hash view) statement))
      :else false)))

(defn- replacement-records [view saved row position pairs]
  (let [id (row-id row)
        old (:statement (typing row))
        trail (:trail saved)
        hash (:text-hash view)
        n (count pairs) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result []]
      (if (= i n)
        result
        (let [[pattern statement] (get pairs i)]
          (recur (inc' i)
                 (if (barred-in? trail id hash statement)
                   result
                   (conj result {:row id :old old :position position
                                 :fit (:pattern pattern) :statement statement}))))))))

(defn withdrawals
  "SituatedRetyping.withdrawals. Usable replacements in row, pattern and trail order."
  [view saved patterns]
  {:pre [(map? view) (map? saved) (vector? (get-in saved [:mission :rows])) (vector? patterns)]}
  (let [rows (get-in saved [:mission :rows])
        n (count rows) i 0
        error (read-error saved)]
    (if error
      {:refusal error}
      ^{:decreases (-' n i)}
      (loop [i i result []]
        (if (= i n)
          result
          (let [row (get rows i)
                position (open-position view saved row)]
            (cond
              (:refusal position) position
              (nil? position) (recur (inc' i) result)
              :else (let [pairs (row-candidates view saved row patterns)]
                      (if (:refusal pairs)
                        pairs
                        (recur (inc' i) (into result (replacement-records view saved row position pairs))))))))))))

(defn- withdrawal-action [record]
  [:type-hole (:row record) (:fit record)])

(defn withdrawal
  "SituatedRetyping.withdrawal. First replacement named by the chosen typing."
  [view saved patterns action]
  {:pre [(map? view) (map? saved) (vector? (get-in saved [:mission :rows])) (vector? patterns)]}
  (when (and (vector? action) (= :type-hole (first action)))
    (let [records (withdrawals view saved patterns)
          n (count records) i 0]
      (if (:refusal records)
        records
        ^{:decreases (-' n i)}
        (loop [i i]
          (when (< i n)
            (let [record (get records i)]
              (if (= action (withdrawal-action record)) record (recur (inc' i))))))))))

(defn by-convention
  "SituatedRetyping.byConvention. A chosen replacement tied with its split question."
  [record tied-actions]
  {:pre [(or (nil? record) (map? record)) (vector? tied-actions)]}
  (when (and record (click/includes-key? tied-actions [:ask-split (:row record)] 0))
    :by-convention))

(defn write
  "SituatedRetyping.write. Return a plan-move step result. A malformed
   answer or unreadable save retains the original statement."
  [view saved record action verdict]
  {:pre [(map? view) (map? saved) (vector? (get-in saved [:mission :rows]))
         (or (nil? record) (map? record))]}
  (let [valid (split-move/verdict? verdict)
        error (when valid (read-error saved))]
    (cond
      (not valid) (move/step view saved action verdict)
      error {:error error :saved saved}
      (:refusal record) {:error (:refusal record) :saved saved}
      (nil? record) (move/step view saved action verdict)
      :else
      (let [id (:row record)
            cleared (withdraw saved id)]
        (if (and (vector? verdict) (= :typing (first verdict))
                 (not= (:statement record) (get verdict 2)))
          {:saved (assoc cleared :trail
                         (conj (:trail saved) [:rejected action :no-fit-in-hand (click/describe verdict)]))
           :view view}
          (let [result (move/step view cleared (withdrawal-action record) verdict)]
            (if (:error result)
              (assoc result :saved saved)
              (assoc result :saved (changed-rows (:saved result) id true)))))))))
