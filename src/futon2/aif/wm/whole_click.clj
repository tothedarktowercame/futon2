(ns futon2.aif.wm.whole-click
  "WholeClick.ClickInputOn. The input supplies Raw, a mission reading and
   a starting fact and optional judged list per id, and saved missions. Replies enter only
   after each decision. An unnamed mission starts by fitting its initial hole.
   Until there is a separate rule for
   recording a benefit name, it stays unnamed even after an accepted typing."
  (:require [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.pattern-catalogue :as catalogue])
  (:import [java.io IOException]
           [java.nio.file Files Path]))

(defn mark
  "WholeClickDelivered.mark and feed_keeps. A saved mission contributes
   delivery only when all its in-scope rows are settled."
  [store row]
  (let [saved (get store (:id row))]
    (assoc row :delivered (or (:delivered row)
                              (and (some? saved) (lifecycle/delivered saved))))))

(defn pending
  "WholeClickDelivered.pending. Only an adequate typing judgment counts."
  [saved]
  (boolean (some #(= :adequate (get-in % [:observation :verdict]))
                 (lifecycle/judgments (:trail saved)))))

(defn feed
  "WholeClickDelivered.feed, feed_idem, feed_none and feed_only_delivered.
   Keep roster order and reader refusals. Add undated evidence by mission id."
  [store raw]
  (if (:roster raw)
    (let [typed (into #{} (keep (fn [[id saved]] (when (pending saved) id))) store)
          marked (update raw :roster #(mapv (partial mark store) %))]
      (cond
        (empty? typed) marked
        (fn? (:pending raw)) (assoc marked :pending #(or ((:pending raw) %) (contains? typed %)))
        :else (update marked :pending (fnil into #{}) typed)))
    raw))

(defn ready
  "WholeClickDelivered.ready. Feed the saved store into Raw alone."
  [input]
  (update input :raw (partial feed (:saved input))))

(defn lookup
  "WholeClick.lookup on WholeClickDelivered.ready. Number candidates in
   the disposed intake, after saved deliveries have been accounted for."
  [input target]
  (when-let [account (:account (run/dispose (:raw (ready input))))]
    (menu/at-target (menu/intake account) target)))

(defn- outside [reason]
  {:kind :outside-lean :lean-record? false :reason reason})

(defn start-issue
  "WholeClick.startIssue. A saved mission takes precedence over the list.
   Only a fresh start compares the list against this click's reading."
  [{:keys [conditions saved text]} id]
  (let [judged (when conditions (conditions id))]
    (cond
      (nil? judged) :no-list
      (get saved id) :already-saved
      :else (lifecycle/list-issue judged (:content-sha256 (text id))))))

(defn row-to-start
  "WholeClick.decide's row checks in Failure order, then LifecycleStart.fromRow
   and LifecycleClick.resumeOn. A missing target is handled before reading text."
  ([row text store fact] (row-to-start row text store fact nil))
  ([{:keys [id pin kind]} text store fact judged]
   (cond
     (= [:set []] kind) {:kind :error :why [:empty-set id]}
     (nil? pin) {:kind :error :why [:missing-pin id]}
     (:refusal text) (outside (:refusal text))
     (or (not= pin (:source text)) (not= (:sha256 pin) (:content-sha256 text)))
     {:kind :error :why [:stale-reading id]}
     :else
     (let [input (start/start-input id text kind)
           {:keys [saved refusal]} (lifecycle/resume input fact (get store id) judged)]
       (cond
         refusal (outside refusal)
         (not= id (get-in saved [:mission :entry :id])) {:kind :error :why [:wrong-saved-id id]}
         :else {:kind :work :start input :before saved})))))

(defn decision-for-target
  "WholeClick.Decision.work and chosen_is_layer1. Only a found row can
   request a reading. Only its own starting fact is read, and only when it
   has no saved state. Keep the local trial beside its chosen action."
  [{:keys [text view saved fact conditions] :as input} result target]
  (if-let [row (lookup input target)]
    (let [id (:id row)
          reading (text id)
          fresh? (nil? (get saved id))
          judged (when (and fresh? conditions) (conditions id))
          starting-fact (when (and fresh? (ifn? fact)
                                   (or (nil? judged)
                                       (lifecycle/list-issue judged (:content-sha256 reading))))
                          (fact id))
          handoff (row-to-start row reading saved starting-fact judged)]
      (if (= :work (:kind handoff))
        (let [current (view (:id row))]
          (cond
            (:refusal current) (assoc (outside (:refusal current)) :run result)
            (not= (:text-hash current) (get-in handoff [:start :text :content-sha256]))
            {:kind :error :run result :why [:stale-reading (:id row)]}
            :else
            (let [decision (lifecycle/choose current (:before handoff))]
              (if-let [cause (:build-error decision)]
                (assoc (outside [:lifecycle-build-error cause]) :run result)
                (assoc handoff :run result :target target :row row :view current
                       :action (:selected decision) :decision decision)))))
        (assoc handoff :run result)))
    {:kind :error :run result :why [:missing-target target]}))

(defn decide
  "WholeClick.decide on WholeClickDelivered.ready. Selection and lookup
   use the same saved deliveries. Reader and build failures stay outside Lean."
  [input]
  (let [result (run/run (:raw (ready input)))
        target (run/selected result)]
    (cond
      (not (:lean-record? result))
      (assoc (outside [:layer-1 (:stage result) (:refusal result)]) :run result)
      target (decision-for-target input result target)
      :else {:kind :no-mission :run result})))

(defn kind
  "WholeClick.Decision.kind and ClickRecord.kind. The work case retains
   the mission and action independently of the verdict."
  [{:keys [kind why id row action]}]
  (case kind
    :no-mission :no-mission
    :error [:error why]
    :work [:work (or id (:id row)) action]
    :outside-lean :outside-lean))

(def planned-length
  "WholeClick.plannedLength. The caller can supply a different run length."
  {:value 4 :reason "Fit, type, attempt, one more move. Provisional."})

(defn step
  "WholeClick.step and LifecycleClick.next. Use the already scored action.
   The caller can save the move before asking for the next answer."
  [saved view decision verdict]
  (let [action (:selected decision)]
    (cond
      (:build-error decision) (outside [:lifecycle-build-error (:build-error decision)])
      (not (lifecycle/verdict? verdict)) (outside :invalid-verdict)
      :else
      {:move {:action action :verdict verdict :before saved
              :after (lifecycle/apply view saved action verdict)}
       :decision decision
       :view (lifecycle/next view saved action verdict)})))

(defn drive
  "WholeClick.drive. A standalone trace has :list-issue :no-list.
   Supply a first decision only when decide already made
   it. At the boundary, delivery takes precedence over reaching the length.
   A stop has a certificate but consumes neither a reply nor a move."
  ([reply n saved view]
   (drive reply n saved view nil))
  ([reply n saved view first-decision]
   (when-not (and (nat-int? n) (fn? reply))
     (throw (ex-info "Expected a natural length and a reply function" {:length n})))
   (loop [trace {:moves [] :decisions [] :last saved :view view :list-issue :no-list}
          initial first-decision]
     (let [{:keys [last view moves]} trace]
       (cond
         (lifecycle/delivered last) (assoc trace :ending :delivered)
         (= n (count moves)) (assoc trace :ending [:length-reached n])
         :else
         (let [decision (or initial (lifecycle/choose view last))
               action (:selected decision)]
           (cond
             (:build-error decision)
             (assoc trace :ending (outside [:lifecycle-build-error (:build-error decision)]))

             (= :stop action)
             (assoc trace :ending :stopped :stop-decision decision)

             :else
             (let [result (step last view decision (reply last view action))]
               (if (:move result)
                 (recur (-> trace
                            (update :moves conj (:move result))
                            (update :decisions conj decision)
                            (assoc :last (get-in result [:move :after]) :view (:view result)))
                        nil)
                 (assoc trace :ending result))))))))))

(defn complete
  "WholeClick.complete. A work record retains the first action and the trace.
   A failure during work keeps the prefix and is explicitly outside Lean."
  ([decision reply] (complete decision reply (:value planned-length)))
  ([{:keys [kind run row before action view decision] :as selected} reply n]
   (if (= :work kind)
     (let [trace (drive reply n before view decision)
           record {:kind :work :run run :id (:id row) :action action :length n :trace trace}]
       (if (= :outside-lean (get-in trace [:ending :kind]))
         (merge record (:ending trace))
         record))
     selected)))

(defn save-moves
  "WholeClick.saveMoves. Only completed moves write the selected entry."
  [store id moves]
  (reduce (fn [st move] (assoc st id (:after move))) store moves))

(defn store-at
  "WholeClick.storeAt and checkpoint. A short run saturates at its last move."
  [store record k]
  (save-moves store (:id record) (take k (get-in record [:trace :moves]))))

(defn click
  "WholeClick.click. Select once and carry the selected mission to its ending."
  ([input reply] (click input reply (:value planned-length)))
  ([input reply n]
   (let [;; Decide and report the issue from the same reading and list.
         input (cond-> input
                 (:conditions input) (update :conditions memoize)
                 (:conditions input) (update :text memoize))
         record (complete (decide input) reply n)
         record (if (:trace record)
                  (assoc-in record [:trace :list-issue] (start-issue input (:id record)))
                  record)]
     {:record record :store (store-at (:saved input) record n)})))

(defn store'
  "WholeClick.store', projected from the same run."
  ([input reply] (store' input reply (:value planned-length)))
  ([input reply n] (:store (click input reply n))))

(defn- recorded-replies [verdicts]
  (let [remaining (volatile! (seq verdicts))]
    (fn [_ _ _]
      (let [answer (first @remaining)]
        (vswap! remaining next)
        answer))))

(defn replay
  "WholeClick.replay. Replay the verdicts on one mission without selecting
   another. For a whole record, also recompute the original selection and
   the final boundary test. Neither form calls a seat."
  ([id verdicts store saved view]
   (let [trace (drive (recorded-replies verdicts) (count verdicts) saved view)]
     [(save-moves store id (:moves trace)) (:last trace) (:view trace)]))
  ([input n verdicts]
   (click input (recorded-replies verdicts) n)))

(defn- certificate-valid? [decision]
  (and (map? (:trial decision))
       (= :valid (get-in decision [:certificate :run]))
       (= :valid (:run (engine/check-record (:trial decision))))))

(defn- trace-failures [expected trace]
  (let [fields (into (set (keys expected)) (keys trace))
        differences (set (remove #(= (find expected %) (find trace %)) fields))
        decisions (cond-> (:decisions trace) (:stop-decision trace) (conj (:stop-decision trace)))]
    (cond-> differences
      (not= (count (:moves trace)) (count (:decisions trace))) (conj :moves)
      (not (every? certificate-valid? decisions)) (conj :certificate)
      (= :outside-lean (get-in expected [:ending :kind])) (conj :outside-lean))))

(defn check-trace
  "Check a standalone drive against its original state, view and length."
  ([n saved view trace] (check-trace n saved view trace :no-list))
  ([n saved view trace expected-issue]
   (let [expected (assoc (drive (recorded-replies (map :verdict (:moves trace))) n saved view)
                         :list-issue expected-issue)
         failures (trace-failures expected trace)]
     {:valid? (empty? failures) :failures failures})))

(defn check
  "Replay the stored verdicts against the original input and expected length.
   Compare the whole trace, store and layer 1 record and verify each trial.
   This cannot establish that the verdicts came from the seats named."
  ([input result] (check input (:value planned-length) result))
  ([input n {:keys [record store] :as result}]
   (let [trace (:trace record)
         expected (replay input n (map :verdict (:moves trace)))
         actual (:record expected)
         fields (into (set (keys actual)) (keys record))
         failures (set (remove #(= (find actual %) (find record %)) fields))
         differences (trace-failures (:trace actual) trace)
         selection (run/check (:raw (ready input)) (:run record))
         failures (cond-> (into failures differences)
                    (not= store (:store expected)) (conj :store)
                    (not= (set (keys result)) #{:record :store}) (conj :result)
                    (not (:valid? selection)) (conj :run)
                    (= :outside-lean (:kind actual)) (conj :outside-lean))]
     {:valid? (empty? failures) :failures failures})))

(defn read-text
  "WholeClick.ClickInput.text. The source pin comes from publication.
   Hash the bytes read now. A failed read supplies no MissionReading."
  [id pin receipt]
  (try
    (let [bytes (Files/readAllBytes (Path/of (:path pin) (make-array String 0)))]
      {:source pin :content-sha256 (host/sha256 bytes) :receipt receipt})
    (catch IOException _
      {:refusal [:mission-reading-unavailable id]})))

(defn- read-view
  "WholeClick.ClickInput.view. Use the actual bytes and the run's library.
   The caller checks the digest against the selected reading."
  [id pin library]
  (try
    (let [bytes (Files/readAllBytes (Path/of (:path pin) (make-array String 0)))]
      {:text (String. bytes java.nio.charset.StandardCharsets/UTF_8)
       :text-hash (host/sha256 bytes) :library @library})
    (catch IOException _
      {:refusal [:mission-reading-unavailable id]})))

(defn click-input
  "Build WholeClick.ClickInput from a mission-inputs/read-inputs! result.
   Keep the reading lazy and use the publication reference as receipt.
   A failed field read reaches the layer 1 reader ending. Titles pass
   beside Raw for the seats, outside the Lean record."
  [data saved]
  (let [raw (or (:inputs data) data)
        {:keys [sources ref]} (:pub raw)
        pins (into {} (reverse sources))
        library (delay (mapv (juxt :id :hash) (:patterns (catalogue/read-library))))]
    {:raw raw :saved saved :titles (:titles data) :fact identity
     :text (fn [id] (when-let [pin (pins id)] (read-text id pin ref)))
     :view (fn [id] (when-let [pin (pins id)] (read-view id pin library)))}))

(defn read-input!
  "Read the field once. The caller supplies the in-memory store."
  [paths saved]
  (click-input (inputs/read-inputs! paths) saved))
