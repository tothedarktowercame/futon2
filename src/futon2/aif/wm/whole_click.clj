(ns futon2.aif.wm.whole-click
  "WholeClick.ClickInputOn at 70c5987089, with item 56 at b000c54228. The input supplies Raw, a mission reading and
   a starting fact and optional judged list per id, and saved missions. Replies enter only
   after each decision. An unnamed mission starts by fitting its initial hole.
   Until there is a separate rule for
   recording a benefit name, it stays unnamed even after an accepted typing."
  (:require [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.pattern-catalogue :as catalogue]
            [futon2.aif.wm.selection-feasibility :as feasibility])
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
  "WholeClickDelivered.feedOn. Replace both settings even with an empty
   store. Keep roster order, reader refusals and undated evidence by id."
  [store raw]
  (if (or (:refusal raw) (nil? (:roster raw)))
    raw
    (let [by-id (into {} (map (fn [[id saved]] [id (feasibility/from-save saved)])) store)
          problem (some (fn [[id {:keys [refusal]}]]
                          (when refusal (into [(first refusal) id] (rest refusal))))
                        by-id)]
      (if problem
        ;; A reader refusal is written as EDN. Raw can contain functions.
        {:refusal problem}
        (let [initial (feasibility/from-save nil)
              typed (into #{} (keep (fn [[id saved]] (when (pending saved) id))) store)
              marked (-> raw
                         (update :roster #(mapv (partial mark store) %))
                         (assoc :preference feasibility/preference
                                :feasible (fn [id] (:chance (get by-id id initial)))
                                :feasibility-readings
                                (into {} (map (fn [{:keys [id]}]
                                                [id (:readings (get by-id id initial))]))
                                      (:roster raw))))]
          (cond
            (empty? typed) marked
            (fn? (:pending raw)) (assoc marked :pending #(or ((:pending raw) %) (contains? typed %)))
            :else (update marked :pending (fnil into #{}) typed)))))))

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

(def planned-length
  "WholeClick.plannedLength. A shorter run only limits the moves taken."
  {:value 4 :reason "Fit, type, attempt, one more move. Provisional."})

(defn plan
  "WholeClick.plan. Use the full horizon even for the last move."
  [saved view patterns]
  (move/decide-move view saved patterns (:value planned-length)))

(defn- action-of [{:keys [kind action row key reasons]}]
  (case kind
    :act action
    :held-already :done
    :missing-pattern [:missing-pattern row key]
    :returned [:returned reasons]))

(defn decision-for-target
  "WholeClick.Decision.work and chosen_is_layer1. Only a found row can
   request a reading. Only its own starting fact is read, and only when it
   has no saved state. Keep the local trial beside its chosen action."
  [{:keys [text view saved fact conditions patterns] :as input} result target]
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
            (let [supply (if patterns (or (patterns id) []) [])
                  decision (plan (:before handoff) current supply)]
              (if-let [cause (:refusal decision)]
                (assoc (outside [:plan-refusal cause]) :run result)
                (assoc handoff :run result :target target :row row :view current
                       :patterns supply :action (action-of decision) :decision decision)))))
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

(defn extend-patterns
  "WholeClick.extend. A fit supplies every pattern, even a refused one.
   A write supplies its proposed additions. Earlier matches stay first."
  [patterns saved view action verdict]
  (into patterns (if (and (vector? verdict) (= :fit (first verdict)))
                   (map first (second verdict))
                   (lifecycle/proposed view saved action verdict))))

(defn step
  "WholeClick.step. Apply the planned action once and retain both tie lists.
   The caller carries the new view and extends the supply separately."
  [saved view {:keys [action plan-ties hole-ties] :as decision} verdict]
  (let [{:keys [error] :as next} (move/step view saved action verdict)]
    (if error
      (outside error)
      {:move {:action action :verdict verdict :before saved :after (:saved next)
              :plan-ties plan-ties :hole-ties hole-ties}
       :decision decision :view (:view next)})))

(defn- tie-counts [moves]
  (let [plan-ties (count (filter (comp seq :plan-ties) moves))
        hole-ties (count (filter (comp seq :hole-ties) moves))]
    (cond-> {:plan-ties plan-ties :hole-ties hole-ties :tie-order :listed-order}
      (pos? (+ plan-ties hole-ties)) (assoc :tie-note "Tied, taken in listed order."))))

(defn drive
  "WholeClick.drive. Each move plans afresh, with only the run bounded by n.
   A direct drive has :list-issue :no-list. Ties are taken in listed order.
   The last state precedes any saved return."
  ([reply n saved view] (drive reply n saved view []))
  ([reply n saved view patterns] (drive reply n saved view patterns nil))
  ([reply n saved view patterns first-decision]
   (when-not (and (nat-int? n) (fn? reply))
     (throw (ex-info "Expected a natural length and a reply function" {:length n})))
   (loop [trace {:moves [] :decisions [] :last saved :view view
                 :patterns patterns :list-issue :no-list}
          initial first-decision]
     (let [{:keys [last view moves patterns]} trace
           trace (merge trace (tie-counts moves))]
       (cond
         (lifecycle/delivered last) (assoc trace :ending :delivered)
         (= n (count moves)) (assoc trace :ending [:length-reached n])
         :else
         (let [decision (or initial (plan last view patterns))]
           (cond
             (:refusal decision)
             (assoc trace :ending (outside [:plan-refusal (:refusal decision)]))

             (not= :act (:kind decision))
             (assoc trace :ending (action-of decision) :end-decision decision)

             :else
             (let [action (:action decision)
                   verdict (reply last view action)
                   result (step last view decision verdict)]
               (if (:move result)
                 (recur (-> trace
                            (update :moves conj (:move result))
                            (update :decisions conj decision)
                            (assoc :last (get-in result [:move :after]) :view (:view result)
                                   :patterns (extend-patterns patterns last view action verdict)))
                        nil)
                 (assoc trace :ending result))))))))))

(defn complete
  "WholeClick.complete. Reuse the initial result and keep the prefix on error."
  ([decision reply] (complete decision reply (:value planned-length)))
  ([{:keys [kind run row before action view decision patterns] :as selected} reply n]
   (if (= :work kind)
     (let [trace (drive reply n before view patterns decision)
           record (merge {:kind :work :run run :id (:id row) :action action :length n :trace trace}
                         (select-keys trace [:plan-ties :hole-ties :tie-order :tie-note]))]
       (if (= :outside-lean (get-in trace [:ending :kind]))
         (merge record (:ending trace))
         record))
     selected)))

(defn save-moves
  "WholeClick.saveMoves. Only completed moves write the selected entry."
  [store id moves]
  (reduce (fn [st move] (assoc st id (:after move))) store moves))

(defn held-result?
  "WholeClick.MoveOn.heldResult at 82cecabe99. An attempt holds a result
   when it records a fill of either verdict or a worker's report."
  [{:keys [action after]}]
  (and (vector? action)
       (= :attempt-fill (first action))
       (contains? #{:fill :not-done} (first (peek (:trail after))))))

(defn close-store
  "WholeClick.closeStore and TraceOn.saved. At the final checkpoint append
   every return. Only this trace's moves count, so a return without moves
   records false. The trace itself keeps the pre-return state."
  [store id {:keys [moves last ending]} k]
  (if (and (<= (count moves) k) (vector? ending) (= :returned (first ending)))
    (assoc store id (lifecycle/append-return last (second ending) (boolean (some held-result? moves))))
    store))

(defn store-at
  "WholeClick.storeAt and checkpoint. A short run saturates at its last move."
  [store record k]
  (if-let [trace (:trace record)]
    (let [id (:id record)]
      (close-store (save-moves store id (take k (:moves trace))) id trace k))
    store))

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
  "WholeClick.replay. Apply recorded [action verdict] pairs without choosing.
   Return the prefix store, saved state and view, before any closing return."
  [id pairs store saved view]
  (reduce (fn [[store saved view] [action verdict]]
            (let [result (move/step view saved action verdict)]
              (if (:error result)
                (reduced result)
                [(assoc store id (:saved result)) (:saved result) (:view result)])))
          [store saved view] pairs))

(defn- trace-failures [expected trace]
  (let [fields (into (set (keys expected)) (keys trace))
        differences (set (remove #(= (find expected %) (find trace %)) fields))
        decisions (cond-> (:decisions trace) (:end-decision trace) (conj (:end-decision trace)))]
    (cond-> differences
      (not= (count (:moves trace)) (count (:decisions trace))) (conj :moves)
      (not (every? move/certificates-valid? decisions)) (conj :certificate)
      (= :outside-lean (get-in expected [:ending :kind])) (conj :outside-lean))))

(defn check-trace
  "Replan once per decision from the original supply, then check the
   stored certificates. The default is an empty supply and no list."
  ([n saved view trace] (check-trace n saved view [] trace :no-list))
  ([n saved view trace expected-issue] (check-trace n saved view [] trace expected-issue))
  ([n saved view patterns trace expected-issue]
   (let [expected (assoc (drive (recorded-replies (map :verdict (:moves trace))) n saved view patterns)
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
         expected (click input (recorded-replies (map :verdict (:moves trace))) n)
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
        library (delay (mapv (fn [pattern]
                               {:key [(:id pattern) (:hash pattern)]
                                :parts (select-keys pattern [:if :however :because :then])
                                :writer nil})
                             (:patterns (catalogue/read-library))))]
    {:raw raw :saved saved :titles (:titles data) :fact identity
     :text (fn [id] (when-let [pin (pins id)] (read-text id pin ref)))
     :view (fn [id] (when-let [pin (pins id)] (read-view id pin library)))}))

(defn read-input!
  "Read the field once. The caller supplies the in-memory store."
  [paths saved]
  (click-input (inputs/read-inputs! paths) saved))
