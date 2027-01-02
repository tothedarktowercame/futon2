(ns futon2.aif.wm.mission-run-record
  "SelectionRunRecord.Raw and run. The raw input contains publication,
   roster, stated, records, slice, unread-count, store, promised, focus,
   relation by mission id, preference, temperature, draw, budget, pending mission ids
   and :feasible by mission id (default certain).
   The channel is the unit 17 pending witness. The optional class-limit bounds the build.
   The four Lean records carry plain data, with diagnostics beside them."
  (:require [futon2.aif.wm.benefit-observations :as observations]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-classes :as lump]
            [futon2.aif.wm.mission-expanded-record :as expanded]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-record :as record]
            [futon2.aif.wm.mission-survivors :as survivors]
            [futon2.aif.wm.selection-feasibility :as feasibility]))

(defn- source-pin [row]
  [(get row :id) (get row :pin)])

(defn evidence
  "SelectionRunRecord.evidence. Preserve submitted roster order and nil pins."
  [{:keys [pub roster]}]
  [pub (mapv source-pin roster)])

(defn dispose
  "SelectionRunRecord.dispose or WholeClickUnnamed.dispose."
  ([raw]
   {:pre [(map? raw)]}
   (dispose raw :ordinary))
  ([{:keys [pub roster stated]} mission-list]
   {:pre [(contains? #{:ordinary :wide} mission-list)]}
   (menu/dispose pub roster stated mission-list)))

(defn- dedup
  "Lean List.dedup retains the final occurrence of each element."
  [xs]
  (vec (reverse (distinct (reverse xs)))))

(defn- matching-records
  "Keep the original benefit names for the record of what was read."
  [raw {:keys [id kind]}]
  (let [names (set (menu/benefit-names kind))]
    (filterv #(and (= id (:mission %)) (some names (:about %))) (:records raw))))

(defn- project [id records]
  (mapv #(assoc % :about [id]) records))

(defn own
  "SelectionRunRecord.own. Project each matching event once, even when
   it mentions several members of the mission's set."
  [raw row]
  (project (:id row) (matching-records raw row)))

(defn- report-info
  "SelectionRunRecord.reports and oneReport. Any own record takes
   precedence over undated typing, even a move out of started."
  [raw {:keys [id kind] :as row}]
  (let [records (matching-records raw row)]
    (cond
      (seq records)
      {:reports (get (observations/decode (project id records) id) :observations [])
       :supplied-by {:kind :records :records records}}
      (and ((get raw :pending #{}) id) (seq (menu/benefit-names kind)))
      {:reports [true] :supplied-by {:kind :typing}}
      :else {:reports [] :supplied-by {:kind :none}})))

(defn reports [raw row]
  (:reports (report-info raw row)))

(defn obs
  "SelectionRunRecord.obs and readsDecoded. A finished run has checked
   each candidate's projected table for conflicts."
  [raw id]
  (if-let [row (first (filter #(= id (:id %)) (:roster raw)))]
    (reports raw row) []))

(defn- contribution [id reports]
  [id (mapv (constantly id) reports)])

(defn contributors
  "SelectionRunRecord.contributors. One entry per candidate in field order."
  [raw account]
  (mapv (fn [{:keys [id]}] (contribution id (obs raw id)))
        (menu/candidates (menu/intake account))))

(defn conflicts
  "SelectionRunRecord.conflicts. Enumerate every bad stamp in Lean
   mission and time order, with distinct states in constructor order."
  [raw benefit]
  (let [events (observations/table (:records raw) benefit)
        stamps (group-by first (observations/bad events))]
    (vec (for [mission (menu/sort-ids (keys stamps))
               time (sort (map second (stamps mission)))]
           [benefit mission time
            (filterv #(contains? events [mission time %])
                     [:started :backlog :not-in-run :completed])]))))

(defn- conflict-label
  "SelectionRunRecord.conflictLabel (mathlib4 38a2806689). In mission order,
   the first benefit whose own records disagree at this time. If the
   disagreement is only across benefits, the first one mentioned then."
  [raw {:keys [id kind]} time]
  (let [names (menu/benefit-names kind)
        disagrees? #(contains? (observations/bad (observations/table (:records raw) %)) [id time])
        mentioned? (fn [b] (some #(and (= id (:mission %)) (= time (:at %)) (some #{b} (:about %)))
                                 (:records raw)))]
    (or (first (filter disagrees? names)) (first (filter mentioned? names)) id)))

(defn relevant
  "SelectionRunRecord.relevant, relevantLabel and relevantConflict. Each
   conflict on the mission's own set carries its conflict-label."
  [raw {:keys [id] :as row}]
  (mapv (fn [[_ mission time states]] [(conflict-label raw row time) mission time states])
        (conflicts {:records (own raw row)} id)))

(defn ignored
  "SelectionRunRecord.ignored. Keep conflicts outside the candidate's
   own named benefits, in the order of the original benefit tables."
  [raw account]
  (let [named (set (for [{:keys [id kind]} (menu/candidates (menu/intake account))
                         b (menu/benefit-names kind)] [b id]))
        mentioned (dedup (mapcat :about (:records raw)))]
    (into [] (remove (fn [[b id]] (contains? named [b id])))
          (mapcat #(conflicts raw %) mentioned))))

(defn failure
  "SelectionRunRecord.failure. Check each candidate before scoring."
  [raw account]
  (first (mapcat #(relevant raw %) (menu/candidates (menu/intake account)))))

(defn context
  "SelectionRunRecord.context. The evidence and account remain available
   even when decoding or the stop fails."
  [raw account]
  {:evidence (evidence raw) :slice (:slice raw) :account account
   :counts (menu/counts account) :ignored (ignored raw account)})

(defn code
  "SelectionRunRecord.code, pol and full. Compile the five step tags for
   this ledger. The rank, undetermined and placed-work steps resolve their
   keys and gates against its facts at application time."
  [account]
  (menu/build (menu/intake account) Long/MAX_VALUE))

(defn stop
  "SelectionRunRecord.stop. Check the empty-chain score before the budget."
  [raw]
  (record/stop-score (:preference raw)))

(defn stopped
  "SelectionRunRecord.stopped. Charge both constructions without scoring."
  [raw account why]
  (let [menu (code account)
        original (expanded/original menu)
        work (survivors/work menu)]
    {:stage :stop :context (context raw account)
     :support (record/supports menu) :profiles (record/groups menu)
     :original original :added (- work original) :budget (:budget raw) :why why}))

(defn numbered
  "SelectionRunRecord.numbered, missingTarget and ending. Only the current
   intake determines the target's mission. The priority relation already
   refers to the focus, so the scorer's focus argument is unused."
  [raw account]
  (let [ledger (menu/intake account)]
    (fn [_ target]
      (if-let [row (menu/at-target ledger target)]
        ((:relation raw) (:id row))
        [:other 0]))))

(defn numbered-chance
  "SelectionRunRecord.numberedChance and chanceById. The position is in
   the disposed candidate field, not the roster or a mission identifier."
  [raw account]
  (let [ledger (menu/intake account)]
    (fn [target]
      (if-let [row (menu/at-target ledger target)]
        (choice/rate (:feasible raw) (:id row))
        1))))

(defn decoded-inputs
  "SelectionRunRecord.input and readsDecoded. Replace all reading inputs
   with the state slice, fixed channel and derived contributors.
   Supply the account of the same run for the numbered scorer."
  [raw account sources]
  (assoc raw :relation (numbered raw account)
         :feasible (numbered-chance raw account)
         :observations (partial obs raw) :kernel observations/pending-reading
         :class-limit (get raw :class-limit (get-in inputs/provisional [:class-limit :value]))
         :sources (into {} sources)))

(defn- reading-with-q [reading]
  (if (:refusal reading)
    reading
    (assoc reading :q (choice/read-q reading))))

(defn- beliefs
  "Use the same menu reader as the score, including its uniform prior for
   an unnamed mission. The start differs only in the absence of reports.
   :same means the end is exactly the start."
  [decoded candidates info]
  (let [field {:mission-ids (mapv :id candidates) :kinds (mapv :kind candidates)}
        {:keys [link reading]} (choice/menu-inputs field decoded)
        initial (:reading (choice/menu-inputs field (assoc decoded :observations (constantly []))))]
    (mapv (fn [target {:keys [id kind]} evidence]
            (let [key (link target)
                  start (reading-with-q (initial key))
                  end (reading-with-q (reading key))]
              (assoc evidence :id id :link kind :start start :end (if (= start end) :same end))))
          (iterate inc 1) candidates info)))

(defn- set-aside?
  "SelectionFeasibility.keep, evidence discarded at an operator answer."
  [reading]
  {:pre [(map? reading)]}
  (some? (:set-aside-by reading)))

(defn- retained?
  "SelectionFeasibility.keep, evidence still used by the chance."
  [reading]
  {:pre [(map? reading)]}
  (not (set-aside? reading)))

(defn- feasibility-evidence
  "Beside the Lean record. A standalone Raw may supply a chance without
   a trail. WholeClickDelivered.feedOn supplies the readings for every id.
   Preserve candidate order and the order of each evidence vector."
  [raw candidates index rows]
  {:pre [(map? raw) (vector? candidates) (integer? index)
         (<= 0 index (count candidates)) (vector? rows)]
   :decreases (- (count candidates) index)}
  (if (= index (count candidates))
    rows
    (let [id (:id (candidates index))
          evidence (get (:feasibility-readings raw) id)
          aside (filterv set-aside? evidence)
          row {:id id :chance (choice/rate (:feasible raw) id)
               :readings (when evidence (filterv retained? evidence))}]
      (recur raw candidates (inc' index)
             (conj rows (if (empty? aside) row (assoc row :set-aside aside)))))))

(defn- finish-on
  "SelectionRunRecord.finish and finishValid. A finished case contains
   the complete unit 19 explanation, including its decision refusals."
  [raw account mission-list]
  {:pre [(map? raw) (vector? account) (contains? #{:ordinary :wide} mission-list)]}
  (let [candidates (menu/candidates (menu/intake account))
        info (mapv (partial report-info raw) candidates)
        reports-by-id (zipmap (map :id candidates) (map :reports info))
        sources (mapv (fn [{:keys [id]}] (contribution id (reports-by-id id))) candidates)
        decoded (assoc (assoc (decoded-inputs raw account sources)
                              :observations reports-by-id)
                       :mission-list mission-list)
        result (expanded/live-run decoded)]
    (if (:explanation? result)
      {:stage :finished :slice (:slice raw) :ignored (ignored raw account)
       :contributors sources :unread-count (:unread-count raw) :record (:record result)
       :outside-lean-record {:beliefs (beliefs decoded candidates info)
                             :feasibility (feasibility-evidence raw candidates 0 [])}}
      (assoc result :context (context raw account) :contributors sources
             :unread-count (:unread-count raw)))))

(defn finish
  "SelectionRunRecord.finish for the ordinary account."
  [raw account]
  {:pre [(map? raw) (vector? account)]}
  (finish-on raw account :ordinary))

(defn- supplied-relations
  "SelectionRunRecord.Raw diagnostics. Realize the supplied relation in
   publication order at the same mission ids the old diagnostics used."
  [raw]
  {:pre [(map? raw)]}
  (let [ids (vec (get-in raw [:pub :candidates]))
        i 0]
    ^{:decreases (-' (count ids) i)}
    (loop [i i relations {}]
      (if (= i (count ids))
        relations
        (let [id (get ids i)]
          (recur (inc' i) (assoc relations id ((:relation raw) id))))))))

(defn- supplied
  "SelectionRunRecord.Raw diagnostics and WholeClick.ClickInputOn.fed.
   Record the preference actually supplied to the trial."
  [raw]
  {:pre [(map? raw)]}
  (let [settings (select-keys raw [:focus :preference :temperature :draw :budget
                                   :unread-count :class-limit])
        values (vec (assoc (assoc settings :slice-cutoff (second (:slice raw)))
                           :relation (supplied-relations raw)))
        provisional (assoc inputs/provisional :slice-source
                           (assoc (:slice-source inputs/provisional) :value (first (:slice raw))))
        preference (:preference raw)
        table (if (:feasibility-readings raw)
                (assoc (assoc provisional :feasibility
                              {:reason "SelectionFeasibility.prior and preference. A small doubt can beat certainty."
                               :prior feasibility/prior :nowhere-weight feasibility/nowhere
                               :weight-range (str "At q=3/5 and one firing, the nowhere weights for focused, related and unrecorded are as follows. "
                                                  "Certainty beats 80% below 0.676879 / 0.516100 / 0.310419. "
                                                  "Stop beats 10% at or below 1.414902 / 1.458185 / 1.542924.")
                               :starting-chance "At weight 0.3, q=3/5 and one firing, a ready pick needs more than about 0.414436 focused or 0.537111 unrecorded."
                               :instrument :lifecycle-first-step/provisional
                               :preference feasibility/preference})
                       :preference {:reason (if (= preference feasibility/preference)
                                               "WholeClickDelivered.feedOn replaces preference and chance together."
                                               "The run uses Raw.preference. WholeClick.fed reads LifecyclePreferenceTable.selectionC from the machine book.")})
                provisional)
        i 0]
    ^{:decreases (-' (count values) i)}
    (loop [i i result table]
      (if (= i (count values))
        result
        (let [[k v] (get values i)]
          (recur (inc' i) (assoc result k (assoc (get result k) :value v))))))))

(defn- run-on [raw mission-list]
  (if (:refusal raw)
    (-> raw (assoc :stage :reader) (assoc :lean-record? false) (assoc :mission-list mission-list))
    (let [{:keys [account refusal]} (dispose raw mission-list)
          conflict (when-not refusal (failure raw account))
          stop-refusal (when-not (or refusal conflict) (:refusal (stop raw)))
          result (cond
                   refusal {:stage :publication :evidence (evidence raw) :why refusal}
                   conflict {:stage :decoder :context (context raw account) :why conflict}
                   stop-refusal (stopped raw account stop-refusal)
                   :else (finish-on raw account mission-list))]
      (-> result
          (assoc :mission-list mission-list)
          (assoc :lean-record? (contains? #{:publication :decoder :stop :finished} (:stage result)))
          (assoc :outside-lean-record (-> (:outside-lean-record result)
                                         (assoc :provisional (supplied raw))
                                         (assoc :slice-sha256 (:slice-sha256 raw))))))))

(defn run
  "SelectionRunRecord.run and WholeClickUnnamed.run. Dispose, then check
   the decoder and stop before the budgeted run. Record the intended list
   even when the reader, publication or build refuses."
  ([raw]
   {:pre [(map? raw)]}
   (run-on raw :ordinary))
  ([raw mission-list]
   {:pre [(map? raw) (contains? #{:ordinary :wide} mission-list)]}
   (run-on raw mission-list)))

(defn stage
  "SelectionRunRecord.stage and exactlyOne. No number for a build ending."
  [result]
  (case (:stage result)
    :publication 0 :decoder 1 :stop 2 :finished 3 nil))

(defn selected
  "SelectionRunRecord.selected and sound. Only a finished choice selects."
  [result]
  (when (= :finished (:stage result))
    (record/chosen (get-in result [:record :outcome]))))

(defn- check-on-list
  "SelectionRunRecord.Valid. Rebuild the explanation on the intended list."
  [raw stored mission-list]
  (let [expected (if (= :ordinary mission-list) (run raw) (run raw mission-list))
        name (:stage expected)]
    (cond
      (not= mission-list (:mission-list stored))
      {:valid? false :stage name :reason :mission-list-mismatch :failures #{:mission-list}
       :expected-list mission-list :actual-list (:mission-list stored) :full :not-recorded}

      (or (lump/build-ending? expected) (lump/build-ending? stored))
      (assoc (lump/build-check expected stored) :stage name :full :not-recorded)

      (not (:lean-record? expected))
      {:valid? false :stage name :failures #{:reader} :full :not-recorded}

      :else
      (let [outer (dissoc expected :record)
            actual (if (map? stored) (dissoc stored :record) {})
            fields (into (set (keys outer)) (keys actual))
            failures (set (remove #(= (find outer %) (find actual %)) fields))
            inner (when (= :finished name)
                    (expanded/check (assoc (decoded-inputs raw (get-in expected [:record :account])
                                                           (:contributors expected))
                                           :mission-list mission-list)
                                    (:record stored)))
            preference-path [:outside-lean-record :provisional :preference :value]
            settings-failures (if (= (get-in outer preference-path) (get-in actual preference-path))
                                failures
                                (conj failures :preference))
            failures (cond-> settings-failures
                       (and inner (seq (disj (:failures inner) :full))) (conj :record)
                       (contains? (:failures inner) :full) (conj :full)
                       (and (nil? inner) (map? stored) (contains? stored :record)) (conj :record))]
        (cond-> {:valid? (empty? failures) :stage name :failures failures
                 :full (get inner :full :not-recorded)}
          (:full-failures inner) (assoc :full-failures (:full-failures inner))
          (and inner (not (:valid? inner))) (assoc :record-failures (:failures inner)))))))

(defn check
  "SelectionRunRecord.Valid and WholeClickUnnamed's widened check.
   The caller supplies the intended list, independently of the record."
  ([raw stored]
   {:pre [(map? raw)]}
   (check-on-list raw stored :ordinary))
  ([raw stored mission-list]
   {:pre [(map? raw) (contains? #{:ordinary :wide} mission-list)]}
   (check-on-list raw stored mission-list)))
