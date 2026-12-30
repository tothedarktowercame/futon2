(ns futon2.aif.wm.mission-candidates
  "Mission-grain intake and SelectionMissionNeeds over supplied readings.
  The stated predicate concerns available benefits, independently of the
  needs a mission names. No ranking or scoring takes place here."
  (:require [futon2.aif.wm.lifecycle-hole-context :as context]
            [futon2.aif.wm.mission-menu :as menu]))

(defn in-scope-reading
  "provisional, claude-67 2026-12-29, defproject C2a :mission-grain-reading.
  Use project-field admission pending an explicit scope decision by the
  mission owner."
  [entry]
  (= :admitted (:tag entry)))

(defn needs-reading
  "provisional, claude-67 2026-12-29, defproject C2a :mission-grain-reading.
  Read the mission owner's benefit IDs from :mission/needs when supplied
  with the file entry. An absent field gives an empty list. A future
  mission-file reader must supply this field. Hole Needs name holes."
  [entry]
  (vec (:mission/needs entry)))

(defn delivered-reading
  "provisional, claude-67 2026-12-29, defproject C2a :mission-grain-reading.
  Use P1 filled typing as evidence for the plan owner's eventual finish
  report. LifecyclePlanBoundary.missing ranges over in-scope wants only.
  A nonempty table with every in-scope hole filled has no missing wants.
  Without a table there is no delivery evidence."
  [table]
  (and (= :ok (:status table))
       (boolean (seq (:holes table)))
       (every? context/filled? (filter #(= :in-scope (:scope %)) (:holes table)))))

(defn benefit-names
  "Distinct graph targets in SelectionMissionField.ids order."
  [reading]
  (vec (menu/sort-ids (distinct (map :benefit (:edges reading))))))

(defn link-reading
  "Use the graph edges from the field read. A set of benefits exposes a
  gap in the Lean hand-down rule, not a defect in the mission."
  [reading]
  (let [names (benefit-names reading)]
    (case (count names)
      0 {:status :unread :reason :no-benefit-row}
      1 {:link (first names)}
      {:status :unread :reason :no-hand-down-for-set :benefits names
       :why "no hand-down for a set of benefits is stated in the Lean"})))

(defn pin-reading
  "provisional, claude-67 2026-12-29, defproject C2a :mission-grain-reading.
  Keep the file SHA and the edge SHA-256 paths from the graph.
  The store owner would need to bind the relation to the mission bytes
  to replace these independent readings with a source-bound link pin."
  [entry reading]
  {:mission-sha256 (get-in entry [:source :sha256])
   :edges (vec (:edges reading))})

(defn available?
  "Available holds for a stated benefit or any delivered supplier."
  [stated rows benefit]
  (or (boolean (stated benefit))
      (boolean (some #(and (:delivered %) (= benefit (:link %))) rows))))

(defn waiting-on
  "The benefits witnessing WaitingOn for row."
  [stated rows row]
  (into #{} (remove #(available? stated rows %)) (:needs row)))

(defn selectable
  "Return the set of MissionRows satisfying Selectable."
  [stated rows]
  (into #{} (filter #(and (:in-scope %)
                          (not (:delivered %))
                          (empty? (waiting-on stated rows %)))) rows))

(defn digests?
  "Whether every link of the edge's path carries a SHA-256 digest."
  [edge]
  (every? #(and (string? %) (re-matches #"[0-9a-f]{64}" %))
          (cond-> [(:builds edge) (:of edge)]
            (contains? edge :enlarges) (conj (:enlarges edge)))))

(defn- pinned-path? [benefit edge]
  (and (= benefit (:benefit edge)) (digests? edge)))

(defn- read-row [entry reading table]
  (let [link (link-reading reading)
        pins (pin-reading entry reading)
        base {:id (:id entry) :pins pins}]
    (cond
      (= :unread (:status link)) (merge base link)
      (not-any? #(pinned-path? (:link link) %) (:edges pins))
      (assoc base :status :unread :reason :missing-edge-pins :benefits [(:link link)])
      :else (assoc base :link (:link link)
                   :needs (needs-reading entry)
                   :delivered (delivered-reading table)
                   :in-scope (in-scope-reading entry)))))

(defn mission-rows
  "Project admitted field entries using graph links and P1 maps keyed by mission id.
  Each link carries :edges, the benefit paths from the same graph
  read, with :benefit, :builds, optional :enlarges and :of SHA-256 pins.
  A single link without a matching path is unread.
  Return rows, unread records, selectable ids and counts. Count missions
  naming a need before link refusals. The three-argument form supplies no
  independently stated benefits. The optional fourth argument is a predicate
  or set of stated benefits."
  ([entries links tables] (mission-rows entries links tables #{}))
  ([entries links tables stated]
   (let [admitted (filterv in-scope-reading entries)
         readings (mapv (fn [{:keys [id] :as entry}]
                          (read-row entry (get links id) (get tables id)))
                        admitted)
         rows (filterv :link readings)
         unread (filterv #(= :unread (:status %)) readings)
         candidates (into #{} (map :id) (selectable stated rows))]
     {:rows rows
      :unread unread
      :selectable candidates
      :counts {:admitted (count admitted)
               :rows (count rows)
               :unread-by-reason (frequencies (map :reason unread))
               :stated-needs (count (filter #(seq (needs-reading %)) admitted))
               :delivered (count (filter :delivered rows))
               :selectable (count candidates)}})))
