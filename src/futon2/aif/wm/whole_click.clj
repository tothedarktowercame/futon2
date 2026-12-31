(ns futon2.aif.wm.whole-click
  "WholeClickUnnamed. The input supplies Raw, a mission reading function and a
   map of saved missions. The verdict enters only after the decision. An unnamed
   mission starts by fitting its initial hole. Until there is a separate rule for
   recording a benefit name, it stays unnamed even after an accepted typing."
  (:require [futon2.aif.wm.lifecycle-click :as lifecycle]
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

(defn row-to-start
  "WholeClick.decide's row checks in Failure order, then LifecycleStart.fromRow
   and LifecycleClick.resume. A missing target is handled before reading text."
  [{:keys [id pin kind]} text store]
  (cond
    (= [:set []] kind) {:kind :error :why [:empty-set id]}
    (nil? pin) {:kind :error :why [:missing-pin id]}
    (:refusal text) (outside (:refusal text))
    (or (not= pin (:source text)) (not= (:sha256 pin) (:content-sha256 text)))
    {:kind :error :why [:stale-reading id]}
    :else
    (let [input (start/start-input id text kind)
          before (:saved (lifecycle/resume input (get store id)))]
      (if (= id (get-in before [:mission :entry :id]))
        {:kind :work :start input :before before}
        {:kind :error :why [:wrong-saved-id id]}))))

(defn decision-for-target
  "WholeClick.Decision.work and chosen_is_layer1. Only a found row can
   request a reading. Keep the local trial beside its chosen action."
  [{:keys [text view saved] :as input} result target]
  (if-let [row (lookup input target)]
    (let [handoff (row-to-start row (text (:id row)) saved)]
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

(defn complete
  "WholeClick.complete. Apply a valid verdict only to a work decision.
   The record contains neither a reading function nor a store lookup."
  [{:keys [kind run row before action view] :as decision} verdict]
  (cond
    (= :outside-lean kind) decision
    (not (lifecycle/verdict? verdict)) (assoc (outside :invalid-verdict) :run run)
    (= :work kind)
    (let [after (lifecycle/apply view before action verdict)]
      {:kind :work :run run :id (:id row) :action action :verdict verdict
       :before before :after after :delivered (lifecycle/delivered after)})
    :else decision))

(defn- next-store
  "WholeClick.store' and others_untouched. Only a work record replaces a value."
  [store {:keys [kind id after]}]
  (if (= :work kind) (assoc store id after) store))

(defn click
  "WholeClickDelivered.click and delivered_never_chosen. Return the record, next store
   and local decision certificate from a single evaluation of decide."
  [input verdict]
  (let [decision (decide input)
        record (complete decision verdict)]
    (cond-> {:record record :store (next-store (:saved input) record)}
      (= :work (:kind record)) (assoc :decision (:decision decision)))))

(defn store'
  "WholeClickDelivered.store', projected from the same click function."
  [input verdict]
  (:store (click input verdict)))

(defn check
  "Replay WholeClick.exactly_one and worked. Check both component records
   against their inputs and compare all other fields and the entire store.
   Reproducing an ending outside the Lean cases never validates it."
  [input verdict result]
  (let [expected (click input verdict)
        record (:record result)
        actual (:record expected)
        keys-to-check (into (set (keys actual)) (keys record))
        failures (set (remove #(= (find actual %) (find record %)) keys-to-check))
        selection (run/check (:raw (ready input)) (:run record))
        local (when (= :work (:kind actual))
                (lifecycle/check ((:view input) (:id actual)) (:before actual) verdict
                                 {:saved (:after record) :decision (:decision result)}))
        failures (cond-> failures
                   (not= (:store expected) (:store result)) (conj :store)
                   (not= (:decision expected) (:decision result)) (conj :decision)
                   (not (:valid? selection)) (conj :run)
                   (and local (not (:valid? local))) (conj :lifecycle)
                   (= :outside-lean (:kind actual)) (conj :outside-lean))]
    {:valid? (empty? failures) :failures failures}))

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
    {:raw raw :saved saved :titles (:titles data)
     :text (fn [id] (when-let [pin (pins id)] (read-text id pin ref)))
     :view (fn [id] (when-let [pin (pins id)] (read-view id pin library)))}))

(defn read-input!
  "Read the field once. The caller supplies the in-memory store."
  [paths saved]
  (click-input (inputs/read-inputs! paths) saved))
