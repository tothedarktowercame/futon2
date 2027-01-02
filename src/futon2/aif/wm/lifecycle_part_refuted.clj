(ns futon2.aif.wm.lifecycle-part-refuted
  "LifecycleSplit.Refuted. End a standing division after an independent
   mismatch, keeping the attempt and the history of the division."
  (:require [clojure.set :as set]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-split :as split]))

(defn- row-id [row]
  {:pre []}
  (get-in row [:hole :id]))

(defn- parent-id [proposal]
  {:pre [(map? proposal)]}
  (row-id (:parent proposal)))

(defn- parts-ids [proposal]
  {:pre [(map? proposal)]}
  (mapv click/part-id (:parts proposal)))

(defn- standing? [saved entry]
  {:pre [(map? saved) (map? entry)]}
  (and (click/active? entry) (click/absent? saved (:proposal entry))))

(defn- open-part? [saved entry id]
  {:pre [(map? saved) (map? entry)]}
  (let [row (click/find-row saved id)
        parts (get-in entry [:proposal :parts])
        i 0]
    (and (= :typed (get-in row [:hole :typing :kind]))
         (not (click/settled? saved row))
         ^{:decreases (-' (count parts) i)}
         (loop [i i]
           (if (= i (count parts))
             false
             (let [part (get parts i)]
               (if (and (= id (:id part))
                        (= (:statement part) (get-in row [:hole :typing :statement])))
                 true
                 (recur (inc' i)))))))))

(defn standing-split
  "The first standing split in which this row is an open part."
  [saved id]
  {:pre [(map? saved)]}
  (let [entries (:splits saved) i 0]
    ^{:decreases (-' (count entries) i)}
    (loop [i i]
      (when (< i (count entries))
        (let [entry (get entries i)]
          (if (and (standing? saved entry) (open-part? saved entry id))
            i
            (recur (inc' i))))))))

(defn- trail-used? [trail id revision]
  {:pre [(vector? trail)]}
  (let [i 0]
    ^{:decreases (-' (count trail) i)}
    (loop [i i]
      (if (= i (count trail))
        false
        (let [entry (get trail i)
              reading (case (first entry)
                        :part-refuted (get-in entry [1 :reading])
                        :fill (get entry 2)
                        nil)]
          (if (and (= id (:hole-id reading)) (= revision (:artifact-revision reading)))
            true
            (recur (inc' i))))))))

(defn- part-used? [parts id revision]
  {:pre [(vector? parts)]}
  (let [i 0]
    ^{:decreases (-' (count parts) i)}
    (loop [i i]
      (if (= i (count parts))
        false
        (let [part (get parts i)]
          (if (and (= id (:id part))
                   (or (= revision (get-in part [:vote :evidence :artifact-revision]))
                       (= revision (get-in part [:feasibility :artifact-revision]))))
            true
            (recur (inc' i))))))))

(defn- used-reading? [saved reading]
  {:pre [(map? saved) (map? reading)]}
  (let [id (:hole-id reading) revision (:artifact-revision reading)
        entries (:splits saved) i 0]
    (or (trail-used? (:trail saved) id revision)
        (click/repeated-revision? saved id reading)
        ^{:decreases (-' (count entries) i)}
        (loop [i i]
          (cond
            (= i (count entries)) false
            (part-used? (get-in entries [i :proposal :parts]) id revision) true
            :else (recur (inc' i)))))))

(defn- refusal
  "LifecycleSplit.Refuted.refusal, in the order of the Lean."
  [saved entry reading]
  {:pre [(map? saved) (map? reading)]}
  (cond
    (or (nil? entry) (not (standing? saved entry))) :no-standing-split
    (not (open-part? saved entry (:hole-id reading))) :not-open
    (or (not (step/independent? reading)) (= "" (:judge reading))
        (not= (:instrument step/provisional) (:instrument reading))) :not-independent
    (not= :recorded-mismatch (:value reading)) :not-mismatch
    (or (= "" (:artifact-revision reading)) (used-reading? saved reading)) :used-revision
    :else nil))

(defn- passing-fill? [entry id]
  {:pre [(vector? entry)]}
  (and (= :fill (first entry)) (= id (get-in entry [2 :hole-id]))
       (= :passing-witness (get-in entry [2 :value]))))

(defn- last-pass [saved row]
  {:pre [(map? saved) (map? row)]}
  (let [trail (:trail saved) n (count trail) id (row-id row)
        typing (get-in row [:hole :typing])]
    ^{:decreases n}
    (loop [n n]
      (when (pos? n)
        (let [i (dec n) entry (get trail i)]
          (if (and (passing-fill? entry id)
                   (= {:kind :filled :statement (get entry 1)} typing))
            [(get entry 3) (get entry 5)]
            (recur i)))))))

(defn- built-basis [parts id]
  {:pre [(vector? parts)]}
  (let [i 0]
    ^{:decreases (-' (count parts) i)}
    (loop [i i]
      (when (< i (count parts))
        (let [part (get parts i)]
          (if (and (= id (:id part)) (some? (:built part)))
            (split/posterior part)
            (recur (inc' i))))))))

(defn- built-prior [saved id]
  {:pre [(map? saved)]}
  (let [entries (:splits saved) n (count entries)]
    ^{:decreases n}
    (loop [n n]
      (when (pos? n)
        (let [i (dec n) entry (get entries i)
              prior (when (click/active? entry) (built-basis (get-in entry [:proposal :parts]) id))]
          (if (some? prior) prior (recur i)))))))

(defn- basis [saved row]
  {:pre [(map? saved) (map? row)]}
  (or (last-pass saved row)
      [(or (built-prior saved (row-id row)) (:belief row)) (vec (:needs row))]))

(defn- entry-part-ids [entry]
  {:pre [(map? entry)]}
  (parts-ids (:proposal entry)))

(defn- reachable-parts [entries reached]
  {:pre [(vector? entries) (set? reached)]}
  (let [i 0]
    ^{:decreases (-' (count entries) i)}
    (loop [i i grown reached]
      (if (= i (count entries))
        grown
        (let [proposal (:proposal (get entries i))]
          (recur (inc' i) (if (contains? reached (parent-id proposal))
                            (into grown (parts-ids proposal))
                            grown)))))))

(defn- lower [saved proposal]
  {:pre [(map? saved) (map? proposal)]}
  (let [entries (:splits saved) i 0
        standing ^{:decreases (-' (count entries) i)}
        (loop [i i result []]
          (if (= i (count entries)) result
              (let [entry (get entries i)]
                (recur (inc' i) (if (standing? saved entry) (conj result entry) result)))))
        reached (set (parts-ids proposal))
        limit (into reached (mapcat entry-part-ids standing))
        known ^{:decreases (-' (count limit) (count reached))}
        (loop [reached reached]
          (let [grown (reachable-parts standing reached)]
            (if (= grown reached) reached (recur grown))))]
    ^{:decreases (-' (count standing) i)}
    (loop [i i result []]
      (if (= i (count standing)) result
          (let [entry (get standing i)]
            (recur (inc' i) (if (contains? known (parent-id (:proposal entry)))
                              (conj result entry) result)))))))

(defn- discharged-needs [items id result]
  {:pre [(vector? items) (vector? result)]}
  (let [i 0]
    ^{:decreases (-' (count items) i)}
    (loop [i i needs result]
      (if (= i (count items)) needs
          (let [item (get items i)]
            (recur (inc' i) (if (= id (row-id (first item))) (conj needs (get item 1)) needs)))))))

(defn- previous-needs [saved row]
  {:pre [(map? saved) (map? row)]}
  (let [trail (:trail saved) id (row-id row) n (count trail)]
    ^{:decreases n}
    (loop [n n needs []]
      (if (zero? n)
        needs
        (let [i (dec n) entry (get trail i)]
          (cond
            (passing-fill? entry id) needs
            (= :part-refuted (first entry)) (recur i (discharged-needs (get-in entry [1 :discharged]) id needs))
            :else (recur i needs)))))))

(defn- before-split? [ctx row]
  {:pre [(map? ctx) (map? row)]}
  (contains? (set (second (last-pass (:saved ctx) row))) (:parent ctx)))

(defn- redirect [ctx row]
  {:pre [(map? ctx) (map? row)]}
  (click/redirect-names (:parent ctx) (:division ctx) row))

(defn- current-row [ctx row]
  {:pre [(map? ctx) (map? row)]}
  (if (before-split? ctx row) (redirect ctx row) row))

(defn- relied [ctx row]
  {:pre [(map? ctx) (map? row)]}
  (let [saved (:saved ctx)]
    (vec (distinct (into (into (second (basis saved row)) (:needs (current-row ctx row)))
                         (previous-needs saved row))))))

(defn- seed-gone [ctx]
  {:pre [(map? ctx)]}
  (let [saved (:saved ctx) rows (get-in saved [:mission :rows]) i 0
        names ^{:decreases (-' (count rows) i)}
        (loop [i i names (set (:division ctx))]
          (if (= i (count rows)) (vec names)
              (let [row (get rows i)]
                (recur (inc' i) (if (fit/filled? row) (into names (previous-needs saved row)) names)))))]
    ^{:decreases (-' (count names) i)}
    (loop [i i gone #{}]
      (if (= i (count names)) gone
          (let [id (get names i)]
            (recur (inc' i) (if (fit/filled? (click/find-row saved id)) gone (conj gone id))))))))

(defn- untyped-row [row]
  {:pre [(map? row)]}
  (assoc row :hole (assoc (:hole row) :typing {:kind :untyped})))

(defn- need-name-row [ctx id]
  {:pre [(map? ctx)]}
  (let [row (untyped-row (:parent-row ctx))]
    (assoc (assoc row :needs []) :hole (assoc (:hole row) :id id))))

(defn- credit-rows [ctx excluded]
  {:pre [(map? ctx) (set? excluded)]}
  (let [saved (:saved ctx) rows (get-in saved [:mission :rows]) i 0
        names (vec (distinct (conj (:division ctx) (:parent ctx))))
        current ^{:decreases (-' (count rows) i)}
        (loop [i i result []]
          (if (= i (count rows)) result
              (let [row (current-row ctx (get rows i))]
                (recur (inc' i)
                       (conj result (if (contains? excluded (row-id row))
                                      (untyped-row row)
                                      row))))))]
    ;; Absent division names and the parent may be met by their whole goal.
    ;; These rows represent that lookup in the existing credit rule. They
    ;; carry no fill and cannot add facts themselves.
    ^{:decreases (-' (count names) i)}
    (loop [i i result current]
      (if (= i (count names)) result
          (let [id (get names i)]
            (recur (inc' i)
                   (if (click/find-row saved id) result
                       (conj result (need-name-row ctx id)))))))))

(defn- goal [ctx id]
  {:pre [(map? ctx)]}
  (get (get-in ctx [:saved :mission :want-of]) id #{}))

(defn- causes [ctx gone row]
  {:pre [(map? ctx) (set? gone) (map? row)]}
  (let [mission (get-in ctx [:saved :mission])
        rows (credit-rows ctx (conj gone (row-id row)))
        held (fit/facts (assoc mission :rows rows))
        needs (relied ctx row) i 0]
    ^{:decreases (-' (count needs) i)}
    (loop [i i result []]
      (if (= i (count needs)) result
          (let [id (get needs i)
                missing (when (contains? gone id) (set/difference (goal ctx id) held))]
            (recur (inc' i) (if (seq missing) (conj result [id missing]) result)))))))

(defn- withdrawable [ctx rows gone]
  {:pre [(map? ctx) (vector? rows) (set? gone)]}
  (let [i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i result gone]
      (if (= i (count rows)) result
          (let [row (get rows i) id (row-id row)]
            (recur (inc' i)
                   (if (and (fit/filled? row) (not (contains? gone id)) (seq (causes ctx gone row)))
                     (conj result id)
                     result)))))))

(defn- gone [ctx]
  {:pre [(map? ctx)]}
  (let [rows (get-in ctx [:saved :mission :rows])
        lost (seed-gone ctx)
        universe (into lost (mapv row-id rows))]
    ^{:decreases (-' (count universe) (count lost))}
    (loop [lost lost]
      (let [grown (withdrawable ctx rows lost)]
        (if (= grown lost) lost (recur grown))))))

(defn- parent-back [ctx proposal lower-entries]
  {:pre [(map? ctx) (map? proposal) (vector? lower-entries)]}
  (let [saved (:saved ctx) n (count lower-entries)
        view ^{:decreases n}
        (loop [n n view saved]
          (if (zero? n) view
              (let [i (dec n)]
                (recur i (split/roll (get lower-entries i) view)))))
        parent (:parent proposal)
        untyped (untyped-row parent)]
    (click/return-needs saved (assoc untyped :belief (click/belief view proposal)))))

(defn- discharge [ctx row removed]
  {:pre [(map? ctx) (map? row) (set? removed)]}
  (let [needs (:needs row) i 0]
    ^{:decreases (-' (count needs) i)}
    (loop [i i kept [] dropped []]
      (if (= i (count needs))
        [(if (nil? needs) row (assoc row :needs kept)) dropped]
        (let [id (get needs i)]
          (if (contains? removed id)
            (recur (inc' i) kept (conj dropped [row id (goal ctx id)]))
            (recur (inc' i) (conj kept id) dropped)))))))

(defn- revise [ctx removed lost row]
  {:pre [(map? ctx) (set? removed) (set? lost) (map? row)]}
  (cond
    (contains? lost (row-id row))
    (let [redirected (redirect ctx row)
          hole (assoc (:hole redirected) :typing
                      {:kind :typed :statement (get-in row [:hole :typing :statement] "")})]
      [(assoc (assoc redirected :hole hole) :belief (first (basis (:saved ctx) row))) []])
    (or (not (fit/filled? row)) (before-split? ctx row)) [(redirect ctx row) []]
    :else (discharge ctx row removed)))

(defn- returned [ctx parent lost removed]
  {:pre [(map? ctx) (map? parent) (set? lost) (set? removed)]}
  (let [rows (get-in ctx [:saved :mission :rows]) i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i kept [parent] withdrawn [] reopened [] discharged [] redirected []]
      (if (= i (count rows))
        {:rows kept :withdrawn withdrawn :reopened reopened :discharged discharged :redirected redirected}
        (let [row (get rows i) id (row-id row) drop? (contains? removed id)
              withdraw? (and (fit/filled? row) (contains? lost id))
              revised (when-not drop? (revise ctx removed lost row))
              changed (first revised)
              withdrawn (if withdraw? (conj withdrawn [row (causes ctx lost row)]) withdrawn)]
          (recur (inc' i) (if drop? kept (conj kept changed)) withdrawn
                 (if (and withdraw? (not drop?)) (conj reopened id) reopened)
                 (into discharged (second revised))
                 (if (and (not drop?) (not= (:needs row) (:needs changed)))
                   (conj redirected [id (:needs row) (:needs changed)]) redirected)))))))

(defn- includes-entry? [entries entry]
  {:pre [(vector? entries) (map? entry)]}
  (let [i 0]
    ^{:decreases (-' (count entries) i)}
    (loop [i i]
      (cond
        (= i (count entries)) false
        (= entry (get entries i)) true
        :else (recur (inc' i))))))

(defn- classify-parts [division lost]
  {:pre [(vector? division) (set? lost)]}
  (let [i 0]
    ^{:decreases (-' (count division) i)}
    (loop [i i stayed [] removed []]
      (if (= i (count division))
        [stayed removed]
        (let [id (get division i)]
          (if (contains? lost id)
            (recur (inc' i) stayed (conj removed id))
            (recur (inc' i) (conj stayed id) removed)))))))

(defn- mark-ended [entries ended]
  {:pre [(vector? entries) (vector? ended)]}
  (let [i 0]
    ^{:decreases (-' (count entries) i)}
    (loop [i i marked [] positions []]
      (if (= i (count entries))
        [marked positions]
        (let [entry (get entries i)]
          (if (includes-entry? ended entry)
            (recur (inc' i) (conj marked (assoc entry :ended true)) (conj positions i))
            (recur (inc' i) (conj marked entry) positions)))))))

(defn- credited-ids [mission]
  {:pre [(map? mission)]}
  (let [rows (:rows mission) credited (:credited (fit/credit mission)) i 0]
    ^{:decreases (-' (count rows) i)}
    (loop [i i ids []]
      (if (= i (count rows)) ids
          (let [row (get rows i)]
            (recur (inc' i) (if (contains? credited row) (conj ids (row-id row)) ids)))))))

(defn- note [index reading reason]
  {:pre [(map? reading)]}
  {:index index :reading reading :reason reason :parent nil
   :stayed [] :removed [] :withdrawn [] :ended [] :discharged []
   :redirected [] :reopened [] :credited []})

(defn retire
  "LifecycleSplit.Refuted.retire. Return the new table and the note to
   append. A refused reading leaves the table and split history intact."
  [saved row index reading]
  {:pre [(map? saved) (map? reading)]}
  (let [entries (:splits saved)
        entry (when (and (integer? index) (<= 0 index) (< index (count entries)))
                (get entries index))
        reason (if (= row (:hole-id reading)) (refusal saved entry reading) :not-open)]
    (if reason
      {:saved saved :note (note index reading reason)}
      (let [proposal (:proposal entry) lower-entries (lower saved proposal)
            division (into (parts-ids proposal) (mapcat entry-part-ids lower-entries))
            parent (parent-id proposal)
            ctx {:saved saved :parent parent :parent-row (:parent proposal) :division division}
            lost (gone ctx)
            [stayed removed] (classify-parts division lost)
            result (returned ctx (parent-back ctx proposal lower-entries) lost (set removed))
            mission (assoc (:mission saved) :rows (:rows result))
            marked (mark-ended (:splits saved) (into [entry] lower-entries))]
        {:saved (assoc (assoc saved :mission mission) :splits (first marked))
         :note {:index index :reading reading :reason nil :parent parent
                :stayed stayed :removed removed
                :withdrawn (:withdrawn result) :ended (second marked)
                :discharged (:discharged result) :redirected (:redirected result)
                :reopened (:reopened result) :credited (credited-ids mission)}}))))

(defn- failed-attempt? [entry id]
  {:pre []}
  (case (first entry)
    :fill (and (= id (get-in entry [2 :hole-id]))
               (= :recorded-mismatch (get-in entry [2 :value])))
    :not-done (= id (get-in entry [1 :row]))
    false))

(defn with-reading
  "LifecycleClick.apply's checked-part wrapper. The extra reading follows
   an accepted failed attempt and adds its own note without a fill prior."
  [view saved action verdict beliefs]
  {:pre [(map? view) (map? saved) (vector? verdict)]}
  (let [reply (get verdict 1) id (get action 1)
        tag (when (vector? reply) (first reply))]
    (if (and (vector? action) (= :attempt-fill (first action))
             (contains? #{:fill :not-done} tag))
      (let [after (click/apply view saved action reply beliefs)
            trail (:trail after)]
        (if (and (< (count (:trail saved)) (count trail))
                 (failed-attempt? (peek trail) id))
          (let [{state :saved note :note} (retire after id (get verdict 2) (get verdict 3))]
            (assoc state :trail (conj trail [:part-refuted note])))
          after))
      (assoc saved :trail (conj (:trail saved) [:rejected action :wrong-action verdict])))))
