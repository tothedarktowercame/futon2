(ns futon2.aif.wm.click-dispatch
  "WholeClickSkim.dispatch at d05413fffe. Input :text, :view and :fact
   are maps of captured values keyed by mission id. The frame supplies
   each seat answer as data."
  (:require [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-naming :as naming]
            [futon2.aif.wm.lifecycle-skim :as reading]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.selection-naming :as names]
            [futon2.aif.wm.selection-skim :as skim]
            [futon2.aif.wm.whole-click :as whole]))

(defn- refused? [result]
  {:pre []}
  (or (= :refused (:status result)) (some? (:refusal result))
      (contains? #{:error :outside-lean} (:kind result))))

(defn begin
  "Read saved names before forming the question pool. Keep the original
   file roster with the caller for waiting-count."
  [input]
  {:pre [(map? input)]}
  (let [named (names/ready input)]
    (if (refused? named)
      named
      (let [ready (skim/skim-ready named)]
        {:input ready :left (skim/skim-pool ready) :history []
         :skipped (skim/skim-skipped ready)}))))

(defn- roster-row [rows id]
  {:pre [(vector? rows)]}
  (let [n (count rows)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i]
      (when (< i n)
        (let [row (get rows i)]
          (if (= id (:id row)) row (recur (inc' i))))))))

(defn- reading-base [input id]
  {:pre [(map? input) (string? id)]}
  (let [store (:saved input)
        saved (get store id)]
    (if saved
      {:before saved}
      (whole/row-to-start (roster-row (get-in input [:raw :roster]) id)
                          (get (:text input) id) store (get (:fact input) id)))))

(defn- install-reading [{:keys [input left history] :as state} ask saved]
  {:pre [(map? input) (map? ask) (map? saved)]}
  (let [chance (feasibility/from-save saved)
        id (:id ask)]
    (if (refused? chance)
      chance
      (let [asked (assoc (assoc ask :note (second (peek (:trail saved)))) :after (:chance chance))]
        (-> state
            (assoc :input (assoc input :saved (assoc (:saved input) id saved)))
            (assoc :left (disj left id))
            (assoc :history (conj history asked)))))))

(defn take-reading
  "WholeClickSkim.Offer.take. The question and fields come from the same
   pre-write input. A well-formed mechanical refusal still uses the id."
  [{:keys [input left history] :as state} reply]
  {:pre [(map? input) (set? left) (vector? history)]}
  (let [round (skim/skim-next input left)
        ask (:ask round)]
    (cond
      (refused? round) round
      (nil? ask) {:refusal :no-open-question}
      (not (reading/skim-reply? reply)) {:refusal :malformed-skim-reply}
      :else
      (let [id (:id ask)
            fields (skim/skim-fields input id)
            base (reading-base input id)
            view (get (:view input) id)]
        (cond
          (refused? fields) fields
          (nil? fields) {:refusal :missing-skim-fields}
          (refused? base) base
          (or (not (map? view)) (not (string? (:text view))) (not (string? (:text-hash view))))
          {:refusal :missing-skim-view}
          :else
          (let [saved (reading/save-reading (:before base) view reply fields)]
            (if (refused? saved)
              saved
              (install-reading state ask saved))))))))

(defn after-readings
  "WholeClickSkim.handoff and dispatch. A naming request stops before
   ordinary work. Otherwise choose again on the same saved readings.
   WholeClickNaming.naming gives no turn when the wide decision is an error,
   so ordinary work still runs. Every result keeps the readings already made."
  [{:keys [input left history skipped]}]
  {:pre [(map? input) (set? left) (vector? history)]}
  (let [round (skim/skim-next input left)]
    (cond
      (refused? round) round
      (some? (:ask round)) {:refusal :reading-pending}
      :else
      (let [tie (get round :tie [])
            handoff (skim/skim-handoff input tie)
            choice (names/naming-choice handoff)
            wide (:decision choice)
            result {:input handoff :store (:saved handoff) :history history
                    :skipped skipped :tie tie :wide wide}]
        (cond
          (refused? choice) choice
          ;; Without a wide decision, who comes first is unknown. An :error
          ;; is a decision, and gives no naming turn.
          (= :outside-lean (:kind wide)) (-> result
                                             (assoc :kind :outside-lean)
                                             (assoc :reason (:reason wide)))
          (:naming? choice) (-> result
                                (assoc :kind :naming)
                                (assoc :id (get-in wide [:row :id]))
                                (assoc :start (:start wide))
                                (assoc :before (:before wide))
                                (assoc :view (:view wide)))
          :else (-> result
                    (assoc :kind :work)
                    (assoc :ordinary (whole/decide handoff :ordinary))))))))

(defn naming-turn
  "WholeClickNaming.Turn. A naming turn changes the save at its positive
   checkpoints. Its next machine carries the starting tables unchanged."
  [{:keys [id start before view store]} proposal]
  {:pre [(string? id) (map? start) (map? before) (map? view) (map? store)]}
  (if (or (nil? proposal) (vector? proposal))
    (let [turned (naming/turn start before view proposal)]
      (if (refused? turned)
        turned
        (merge {:id id :start start :before before :view view
                :store store :proposal proposal} turned)))
    {:refusal :malformed-naming-proposal}))

(defn turn-store-at
  "WholeClickNaming.Turn.storeAt. Only the named mission can change."
  [{:keys [id store closed]} k]
  {:pre [(string? id) (map? store) (map? closed) (integer? k) (<= 0 k)]}
  (if (zero? k) store (assoc store id closed)))

(defn checkpoint
  "WholeClickSkim.checkpoint. The readings precede every work checkpoint."
  [record k]
  {:pre [(map? record) (integer? k) (<= 0 k)]}
  (case (:kind record)
    :naming (turn-store-at (:turn record) k)
    :work (whole/store-at (:handoff-store record) (get-in record [:work :record]) k)
    {:refusal :invalid-dispatch-kind}))

(defn machine-at
  "WholeClickSkim.machineAt. Follow the recorded store at a checkpoint.
   Only ordinary work reads receipts and closes the preference book."
  [input record k]
  {:pre [(map? input) (map? record) (integer? k) (<= 0 k)]}
  (if (refused? record)
    record
    (case (:kind record)
      :naming (let [turn (:turn record)
                    table (whole/start-costs input)
                    book (whole/start-book input)]
                (or (when (refused? turn) turn)
                    (cost/table-error table)
                    (preferences/book-error book)
                    {:store (turn-store-at turn k) :costs table :preferences book}))
      :work (let [work (:work record)
                  clicked (:record work)
                  store (:handoff-store record)]
              (cond
                (refused? work) work
                (refused? store) store
                (or (:refusal clicked) (= :refused (:status clicked))) clicked
                (not (map? clicked)) {:refusal :missing-work-result}
                :else
                (let [machine (whole/machine-at (assoc input :saved store) clicked k)]
                  (cond
                    (refused? (:costs machine)) (:costs machine)
                    (refused? (:preferences machine)) (:preferences machine)
                    :else machine))))
      {:refusal :invalid-dispatch-kind})))

(defn carry-to
  "WholeClickSkim.carryTo. Start the next click from the final recorded
   checkpoint and keep the file roster for its next reading."
  [input record frame click-id]
  {:pre [(map? input) (map? record)]}
  (let [machine (machine-at input record (:value whole/planned-length))]
    (if (refused? machine)
      machine
      (-> input
          (assoc :saved (:store machine))
          (assoc :costs (:costs machine))
          (assoc :preferences (:preferences machine))
          (assoc :frame frame)
          (assoc :click-id click-id)))))

(defn waiting-count
  "WholeClickSkim.waitingCount. Use the file roster after this click writes."
  [input record]
  {:pre [(map? input) (map? record)]}
  (names/awaiting (assoc input :saved (checkpoint record (:value whole/planned-length)))))

(defn- recorded-reply [asking]
  {:pre [(map? asking)]}
  (get-in asking [:note :reply]))

(defn dispatch-record
  "WholeClickSkim.DispatchRecord. For naming, answer is the proposal. For
   work, answer is the frame's WholeClick result. There is no seat call."
  [file-input handoff answer]
  {:pre [(map? file-input) (map? handoff)]}
  (if (refused? handoff)
    handoff
    (let [common (-> (select-keys handoff [:kind :history :skipped :tie :wide :ordinary])
                     (assoc :handoff-store (:store handoff))
                     (assoc :replies (mapv recorded-reply (:history handoff))))
          result (case (:kind handoff)
                   :naming (let [turn (naming-turn handoff answer)]
                             (if (refused? turn)
                               turn
                               (assoc (assoc common :proposal answer) :turn turn)))
                   :work (if (and (map? answer) (map? (:record answer)) (map? (:store answer)))
                           (assoc common :work answer)
                           {:refusal :missing-work-result})
                   {:refusal :invalid-dispatch-kind})]
      (if (refused? result)
        result
        (let [n (:value whole/planned-length)
              awaiting (waiting-count file-input result)]
          (if (refused? awaiting)
            awaiting
            (-> result
                (assoc :awaiting-purpose awaiting)
                (assoc :store (checkpoint result n)))))))))

(defn- replay-readings [input replies]
  {:pre [(map? input) (vector? replies)]}
  (let [n (count replies)
        i 0]
    ^{:decreases (-' n i)}
    (loop [state (begin input) i i]
      (cond
        (refused? state) state
        (= n i) (after-readings state)
        :else (recur (take-reading state (get replies i)) (inc' i))))))

(defn- changed-fields [expected recorded]
  {:pre [(map? expected) (map? recorded)]}
  (let [fields (vec (into (set (keys expected)) (keys recorded)))
        n (count fields)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i failures #{}]
      (if (= i n)
        failures
        (let [field (get fields i)]
          (recur (inc' i)
                 (if (and (= (contains? expected field) (contains? recorded field))
                          (= (get expected field) (get recorded field)))
                   failures
                   (conj failures field))))))))

(defn check-naming
  "Replay the recorded readings and proposal against the original input.
   The work path delegates the work record and store to WholeClick.check."
  ([input recorded]
   {:pre [(map? input) (map? recorded)]}
   (check-naming input (:replies recorded) (:proposal recorded) recorded))
  ([input replies proposal recorded]
   {:pre [(map? input) (map? recorded)]}
   (if (not (vector? replies))
     {:valid? false :failures #{:replies}}
     (let [handoff (replay-readings input replies)]
       (if (refused? handoff)
         {:valid? false :failures #{:replies} :refusal handoff}
         (let [work? (= :work (:kind handoff))
               expected (dispatch-record input handoff (if work? (:work recorded) proposal))]
           (if (refused? expected)
             {:valid? false :failures #{(if work? :work :proposal)} :refusal expected}
             (let [differences (changed-fields expected recorded)
                   checked (when work? (whole/check (:input handoff) (:work recorded)))
                   failures (if (and work? (not (:valid? checked)))
                              (conj differences :work)
                              differences)]
               {:valid? (empty? failures) :failures failures}))))))))
