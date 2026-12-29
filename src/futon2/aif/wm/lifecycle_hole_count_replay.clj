(ns futon2.aif.wm.lifecycle-hole-count-replay
  "Replay the mission's step lines once, using current written beliefs."
  (:require [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-counts :as counts]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

(defn- column-unit [hole-id]
  (if (nil? hole-id) #{} #{hole-id}))

(defn- seed-columns [rows entries]
  (let [{:keys [cost-mass start-strength start-floor]} provisional/settings
        column #(counts/start-column start-strength start-floor %)
        ;; A receipt survives the fill that removed its owner from K2.
        recorded (into #{} (keep :hole-id) entries)]
    (into {(column-unit nil) (column (counts/seed-return cost-mass))}
          (for [{:keys [id belief] :as row} rows
                :when (and (some? belief) (< 0 belief 1)
                           (or (recorded id) (candidates/workable? rows row)))]
            [(column-unit id) (column (counts/seed-attempt belief cost-mass))]))))

(defn- line-error [rows catalogue {:keys [hole-id fields]}]
  (let [{:keys [owners handed unit]} fields
        row (rows hole-id)
        owner (if owners #(get owners %) identity)]
    (cond
      (or (and hole-id (nil? row))
          (some #(not (contains? rows (owner %))) (mapcat identity (keys handed))))
      :unknown-hole
      (and hole-id (nil? (:belief row))) :no-hole-belief
      (and hole-id (not (< 0 (:belief row) 1))) :degenerate-hole-belief
      (and owners (not (map? (:owners catalogue)))) :missing-catalogue
      (and unit (not= hole-id (owners unit))) :unit-wrong-hole
      (some (fn [[id hole]] (not= hole (get-in catalogue [:owners id]))) owners)
      :owner-mismatch)))

(defn- cell-index [table {:keys [kind fields]}]
  (let [{:keys [tokens handed above value]} fields]
    (if (= :return kind)
      ;; K10 alone accepts the wire's single measured total.
      (let [pin {:reading (:reading table) :owner (or (:owners fields) identity)}
            record (dispatch/dispatch table pin handed #{} above)]
        (:index (observation/read-return table pin (assoc record :handed handed) {:tokens tokens})))
      (observation/cell-index [value (observation/cost-class tokens)]))))

(defn- add-line [table rows catalogue result {:keys [kind hole-id line] :as entry}]
  (let [unit (column-unit hole-id)
        error (line-error rows catalogue entry)
        index (when-not error (cell-index table entry))]
    (if (or error (nil? index))
      (reduced {:status :refused :reason (or error :invalid-cell) :line line :hole-id hole-id})
      (-> result
          (update-in [:columns unit] counts/add-count index)
          (update-in [:lines kind] inc)
          (update-in [:per-unit unit] inc)))))

(defn replayed-columns
  "ANS-23, claude-67. Seed once from the current P1 Belief lines and
  add one point count per step (DirichletLearning.step). K13 returns a
  posterior in memory. Only the written belief seeds this replay.

  Use parsed K23 fields because the supplied text is current, whereas
  line->inputs requires the historical dispatch bytes. For indexed lines
  the supplied catalogue must identify every recorded square owner."
  [table text catalogue]
  (let [parsed (p1/read-hole-table {:path (get-in table [:reading :path]) :text text})
        entries (lines/read-lines table text)
        problem (provisional/cost-mass-error (:cost-mass provisional/settings))]
    (cond
      (= :refused (:status table)) table
      (= :refused (:status parsed)) parsed
      (not= parsed (select-keys table [:status :reading :holes]))
      {:status :refused :reason :pin-mismatch}
      (= :refused (:status entries)) entries
      problem {:status :refused :reason problem}
      :else
      (let [steps (remove #(= :fit (:kind %)) entries)
            rows (into {} (map (juxt :id identity)) (:holes table))
            columns (seed-columns (:holes table) steps)]
        (reduce (partial add-line table rows catalogue)
                {:status :ok :columns columns
                 :lines {:observation 0 :no-verdict 0 :return 0}
                 :per-unit (zipmap (keys columns) (repeat 0))}
                steps)))))
