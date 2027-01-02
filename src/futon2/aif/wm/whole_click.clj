(ns futon2.aif.wm.whole-click
  "WholeClick.ClickInputOn at 70c5987089, with item 56 at b000c54228. The input supplies Raw, a mission reading and
   a starting fact and optional judged list per id, and saved missions. Replies enter only
   after each decision. Ordinary work uses named candidates. The naming
   handoff may ask for the wider list, including unnamed candidates."
  (:require [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.plan-replan :as replan]
            [futon2.aif.wm.selection-feasibility :as feasibility]))

(defn mark
  "WholeClickDelivered.mark and feed_keeps. A saved mission contributes
   delivery only when all its in-scope rows are settled."
  [store row]
  (let [saved (get store (:id row))]
    (assoc row :delivered (or (:delivered row)
                              (and (some? saved) (lifecycle/delivered saved))))))

(defn- adequate-judgment? [judgment]
  {:pre []}
  (= :adequate (get-in judgment [:observation :verdict])))

(defn pending
  "WholeClickDelivered.pending. Only an adequate typing judgment counts."
  [saved]
  {:pre []}
  (boolean (some adequate-judgment? (lifecycle/judgments (:trail saved)))))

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
  "WholeClick.ClickInputOn.fed and startingPreference. Read the machine
   preference after feeding the saved missions."
  [input]
  {:pre [(map? input)]}
  (let [raw (feed (:saved input) (:raw input))]
    (if (:refusal raw)
      (assoc input :raw raw)
      (let [book (if (contains? input :preferences)
                   (:preferences input)
                   (preferences/initial-book))
            preference (preferences/selection-preference book)]
        (assoc input :raw (if (= :refused (:status preference))
                            {:refusal [(:reason preference)]}
                            (assoc raw :preference preference)))))))

(defn- lookup-in
  "WholeClick.lookup and WholeClickUnnamed.lookup use the same list as the run."
  [raw target mission-list]
  (let [account (:account (run/dispose raw mission-list))]
    (when account (menu/at-target (menu/intake account) target))))

(defn lookup
  "WholeClick.lookup. Number candidates in the ordinary disposed intake."
  [input target]
  {:pre [(map? input)]}
  (lookup-in (:raw (ready input)) target :ordinary))

(defn- outside [reason]
  {:kind :outside-lean :lean-record? false :reason reason})

(defn start-issue
  "WholeClick.startIssue. A begun mission takes precedence over the list.
   A preamble alone still allows a list to start the mission."
  [{:keys [conditions saved text]} id]
  (let [judged (when conditions (conditions id))]
    (cond
      (nil? judged) :no-list
      (lifecycle/begun? (get saved id)) :already-saved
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

(defn- valid-fuel? [fuel]
  {:pre []}
  (and (integer? fuel) (not (neg? fuel))))

(defn fuel-refusal
  "WholeClick.ClickInputOn.fuel. An absent fuel is the Lean's none. A
   present value that is not a natural number is refused by name."
  [input]
  {:pre [(map? input)]}
  (when (and (contains? input :fuel) (not (valid-fuel? (get input :fuel))))
    {:refusal :invalid-plan-fuel}))

(defn- given-fuel-refusal
  "The fuel of drive and recorded-trace: nil is none."
  [fuel]
  {:pre []}
  (when (and (some? fuel) (not (valid-fuel? fuel)))
    {:refusal :invalid-plan-fuel}))

(defn- choose
  "WholeClick.plan and compared. Without fuel, the ordinary plan. With
   fuel, SituatedReplan with the whole allowance and the full length."
  [saved view patterns fuel]
  {:pre [(map? saved) (map? view)]}
  (if (nil? fuel)
    {:decision (plan saved view patterns)}
    (let [comparison (replan/decide view saved patterns (:value planned-length) fuel)]
      (if (:refusal comparison)
        {:decision {:refusal (:refusal comparison)}}
        {:decision (:move comparison) :comparison comparison}))))

(defn- with-comparison [m choice]
  {:pre [(map? m) (map? choice)]}
  (if (contains? choice :comparison)
    (assoc m :comparison (get choice :comparison))
    m))

(defn- choice-of
  "The first decision of a click, made once and used."
  [selected]
  {:pre [(map? selected)]}
  (with-comparison {:decision (get selected :decision)} selected))

(defn- action-of [{:keys [kind action row key reasons]}]
  (case kind
    :act action
    :held-already :done
    :missing-pattern [:missing-pattern row key]
    :returned [:returned reasons]))

(defn start-costs
  "The input's own cost table, or the starting one where the input has none.
   A present malformed value is returned as it is, for its validator."
  [input]
  {:pre [(map? input)]}
  (if (contains? input :costs) (:costs input) (cost/initial-costs)))

(defn start-book
  "The input's own preference book, or the starting one where the input has none.
   A present malformed value is returned as it is, for its validator."
  [input]
  {:pre [(map? input)]}
  (if (contains? input :preferences) (:preferences input) (preferences/initial-book)))

(defn working
  "WholeClick.working. Either cost receipts or lower history mark the save."
  ([table saved]
   {:pre [(map? table) (map? saved)]}
   (working table (preferences/initial-book) saved))
  ([table book saved]
   {:pre [(map? table) (map? saved)]}
   (let [error (preferences/book-error book)]
     (cond
       error error
       (and (empty? (:seen table)) (preferences/lower-history-empty? book)) saved
       :else (assoc saved :current (preferences/project (:counts table) book))))))

(defn answer-machine
  "WholeClick.answerMachine. Apply an operator answer under the machine's
   current prices and retain only the persistent mission state."
  [input id index words receipt yes]
  {:pre [(map? input) (map? (:saved input))]}
  (let [table (start-costs input)
        book (start-book input)
        error (or (cost/table-error table) (preferences/book-error book))
        store (:saved input)
        saved (get store id)]
    (cond
      error error
      (nil? saved) input
      :else (let [result (lifecycle/answer (working table book saved) index words receipt yes)]
              (if (:refusal result)
                result
                (assoc input :saved (assoc store id (cost/persisted result))))))))

(defn- decision-for-row
  "WholeClick.Decision.work and chosen_is_layer1. Only a found row can
   request a reading. Only its own starting fact is read, and only when it
   has no saved state. A preamble alone still allows a judged list.
   Keep the local trial beside its chosen action."
  [{:keys [text view saved fact conditions patterns] :as input} result target row]
  (if row
    (let [id (:id row)
          reading (text id)
          snapshot (get saved id)
          fresh? (nil? snapshot)
          judged (when (and conditions (not (lifecycle/begun? snapshot))) (conditions id))
          starting-fact (when (and fresh? (ifn? fact)
                                   (or (nil? judged)
                                       (lifecycle/list-issue judged (:content-sha256 reading))))
                          (fact id))
          handoff (row-to-start row reading saved starting-fact judged)
          table (start-costs input)
          cost-error (cost/table-error table)]
      (if (= :work (:kind handoff))
        (let [current (view (:id row))]
          (cond
            cost-error (assoc (outside (:reason cost-error)) :run result)
            (:refusal current) (assoc (outside (:refusal current)) :run result)
            (not= (:text-hash current) (get-in handoff [:start :text :content-sha256]))
            {:kind :error :run result :why [:stale-reading (:id row)]}
            :else
            (let [supply (if patterns (or (patterns id) []) [])
                  before (working table (start-book input) (cost/persisted (:before handoff)))
                  choice (choose before current supply (:fuel input))
                  decision (:decision choice)
                  cause (:refusal decision)]
              (if cause
                (assoc (outside [:plan-refusal cause]) :run result)
                (let [action (action-of decision)]
                  (with-comparison
                    (-> handoff
                        (assoc :before before)
                        (assoc :run result)
                        (assoc :target target)
                        (assoc :row row)
                        (assoc :view current)
                        (assoc :patterns supply)
                        (assoc :action action)
                        (assoc :decision decision))
                    choice))))))
        (assoc handoff :run result)))
    {:kind :error :run result :why [:missing-target target]}))

(defn decision-for-target
  "WholeClick.Decision.work for an ordinary target. Read the row from the
   ordinary list before reading its text."
  [input result target]
  {:pre [(map? input)]}
  (or (fuel-refusal input)
      (decision-for-row input result target (lookup input target))))

(defn- decide-on [input mission-list]
  (or (fuel-refusal input)
      (let [raw (:raw (ready input))
            result (if (= :ordinary mission-list) (run/run raw) (run/run raw mission-list))
            target (run/selected result)]
        (cond
          (not (:lean-record? result))
          (assoc (outside [:layer-1 (:stage result) (:refusal result)]) :run result)
          target (decision-for-row input result target (lookup-in raw target mission-list))
          :else {:kind :no-mission :run result}))))

(defn decide
  "WholeClick.decide or WholeClickUnnamed.decide after feeding saved
   deliveries. Selection and lookup use the same intended list."
  ([input]
   {:pre [(map? input)]}
   (decide-on input :ordinary))
  ([input mission-list]
   {:pre [(map? input) (contains? #{:ordinary :wide} mission-list)]}
   (decide-on input mission-list)))

(defn kind
  "WholeClick.Decision.kind and ClickRecord.kind. The work case retains
   the mission and action independently of the verdict."
  [{:keys [kind why id row action]}]
  (case kind
    :no-mission :no-mission
    :error [:error why]
    :work [:work (or id (:id row)) action]
    :outside-lean :outside-lean))

(defn- fit-pattern [entry]
  {:pre []}
  (first entry))

(defn extend-patterns
  "WholeClick.extend. A fit supplies every pattern, even a refused one.
   A write supplies its proposed additions. Earlier matches stay first."
  [patterns saved view action verdict]
  {:pre []}
  (into patterns (if (and (vector? verdict) (= :fit (first verdict)))
                   (map fit-pattern (second verdict))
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

(defn- with-withdrawal [move w]
  {:pre [(map? move)]}
  (if (some? w) (assoc move :withdrawal w) move))

(defn- with-convention [move convention]
  {:pre [(map? move)]}
  (if (some? convention) (assoc move :convention convention) move))

(defn- fuel-move
  "WholeClick.performed's move. The comparison is the decision itself; a
   withdrawal and a convention are kept only when there is one."
  [saved action verdict after decision comparison w]
  {:pre [(map? saved) (map? after) (map? decision) (map? comparison)]}
  (let [ties (vec (:plan-ties decision))
        move {:action action :verdict verdict :before saved :after after
              :plan-ties ties :hole-ties (:hole-ties decision) :comparison comparison}]
    (with-convention (with-withdrawal move w) (retype/by-convention w ties))))

(defn- performed
  "WholeClick.performed and resultOf with fuel. The withdrawal is read from
   the save and supply before the move. The save after the move is remember
   over write. The next view is the ordinary step's, from the save before."
  [saved view patterns choice verdict]
  {:pre [(map? saved) (map? view) (map? choice)]}
  (let [decision (:decision choice)
        action (:action decision)
        w (retype/withdrawal view saved (vec patterns) action)
        written (when-not (:refusal w) (retype/write view saved w action verdict))
        after (when (and (map? written) (nil? (:error written)))
                (retype/remember view saved action verdict (:saved written)))]
    (cond
      (:refusal w) (outside [:withdrawal-refusal (:refusal w)])
      (:error written) (outside (:error written))
      (:refusal after) (outside [:remember-refusal (:refusal after)])
      :else {:move (fuel-move saved action verdict after decision (:comparison choice) w)
             :decision decision
             :view (lifecycle/next view saved action verdict)})))

(defn- step-with
  "WholeClick.step without fuel, performed with it."
  [saved view patterns choice verdict fuel]
  {:pre [(map? choice)]}
  (if (nil? fuel)
    (step saved view (:decision choice) verdict)
    (performed saved view patterns choice verdict)))

(defn- convention-count
  "WholeClick.TraceOn.conventions. Moves with a convention, not moves with ties."
  [moves]
  {:pre [(vector? moves)]}
  (let [n (count moves) i 0]
    ^{:decreases (-' n i)}
    (loop [i i found 0]
      (if (= n i)
        found
        (recur (inc' i) (if (some? (:convention (get moves i))) (inc' found) found))))))

(defn- tie-counts
  ([moves]
   {:pre [(vector? moves)]}
   (tie-counts moves false))
  ([moves fuel?]
   {:pre [(vector? moves)]}
   (let [n (count moves)
         i 0]
     ^{:decreases (-' n i)}
     (loop [i i plan 0 hole 0]
       (if (= n i)
         (let [counts {:plan-ties plan :hole-ties hole :tie-order :listed-order}
               noted (if (or (pos? plan) (pos? hole))
                       (assoc counts :tie-note "Tied, taken in listed order.")
                       counts)]
           (if fuel? (assoc noted :conventions (convention-count moves)) noted))
         (let [move (get moves i)]
           (recur (inc' i)
                  (if (seq (:plan-ties move)) (inc' plan) plan)
                  (if (seq (:hole-ties move)) (inc' hole) hole))))))))

(def ^:private tie-fields [:plan-ties :hole-ties :tie-order :tie-note :conventions])

(defn- append-tie-fields [record counts]
  {:pre []}
  (let [n (count tie-fields) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result record]
      (if (= n i)
        result
        (let [field (get tie-fields i)
              entry (find counts field)]
          (recur (inc' i)
                 (if entry
                   (assoc result field (get entry 1))
                   result)))))))

(defn- seat-replies [reply]
  {:pre []}
  (if (fn? reply)
    (fn [_ saved view action] (reply saved view action))
    reply))

(defn receipt-for
  "WholeClick.measure, after the frame supplies a step id and a mark."
  [action measurement]
  {:pre []}
  (let [kind (cost/cost-kind action)]
    (when kind
      (let [receipt {:id (get measurement 0) :kind kind :mark (get measurement 1)}]
        (if (and (vector? measurement) (= 2 (count measurement)))
          (or (cost/receipt-error receipt) receipt)
          {:status :refused :reason :invalid-receipt})))))

(declare learn-move)

(defn after-receipt
  "WholeClick.afterReceipt. A whole measurement teaches before marking the
   next save. A cut retains the move's own after state."
  ([table stepped receipt]
   {:pre [(map? stepped)]}
   (after-receipt table (preferences/initial-book) stepped receipt))
  ([table book stepped receipt]
   {:pre [(map? stepped)]}
   (let [move (:move stepped)
         error (or (cost/receipt-error receipt) (preferences/book-error book))]
     (cond
       (nil? move) stepped
       error error
       (not= (cost/cost-kind (:action move)) (:kind receipt))
       {:status :refused :reason :receipt-kind}
       :else
       (let [level (cost/receipt-level receipt)
             costs (cost/update-costs table receipt)
             recorded (assoc move :receipt receipt)]
         (cond
           (= :refused (:status costs)) costs
           (nil? level)
           (-> stepped
               (assoc :move recorded)
               (assoc :costs costs)
               (assoc :preferences book)
               (assoc :next-saved (:after move))
               (assoc :cut [:unmeasured (:mark receipt)]))
           :else
           (let [learned (learn-move book recorded)
                 readout (preferences/project (:counts costs) learned)]
             (-> stepped
                 (assoc :move recorded)
                 (assoc :costs costs)
                 (assoc :preferences learned)
                 (assoc :next-saved (assoc (:after move) :current readout))))))))))

(defn- seat-frame [frame]
  {:pre []}
  (when (fn? frame)
    (fn [_ saved view action] (frame saved view action))))

(defn- bind-starting-book
  "Record the input for equality checking. Even a receipt that changes
   no score can affect a later observation. Replay takes its book from
   the caller and reconstructs this field independently."
  [record book]
  {:pre [(map? record)]}
  (if (= book (preferences/initial-book))
    record
    (assoc record :starting-preferences book)))

(defn- initial-trace
  ([saved view patterns]
   {:pre []}
   (initial-trace saved view patterns (preferences/initial-book)))
  ([saved view patterns book]
   {:pre []}
   (initial-trace saved view patterns book nil))
  ([saved view patterns book fuel]
   {:pre []}
   (bind-starting-book (if (nil? fuel)
                         {:moves [] :decisions [] :last saved :view view
                          :patterns patterns :list-issue :no-list}
                         {:moves [] :last saved :view view
                          :patterns patterns :list-issue :no-list})
                       book)))

(defn- fuel-ending
  "WholeClick.drive with fuel. Held already ends as delivered."
  [decision]
  {:pre [(map? decision)]}
  (if (= :held-already (:kind decision)) :delivered (action-of decision)))

(defn- finish-plan
  "End on a decision without a move. With fuel the comparison is kept as
   :terminal in place of :end-decision."
  [trace choice]
  {:pre [(map? trace) (map? choice)]}
  (let [decision (:decision choice)]
    (if (contains? choice :comparison)
      (-> trace
          (assoc :ending (fuel-ending decision))
          (assoc :terminal (:comparison choice)))
      (-> trace
          (assoc :ending (action-of decision))
          (assoc :end-decision decision)))))

(declare left)

(defn- finish-length
  "End at the length. Without the comparisons that decide what is left,
   no length entry can be written: end as a refused decision does."
  [trace n]
  {:pre [(map? trace) (integer? n) (<= 0 n)]}
  (let [work (left trace)]
    (assoc trace :ending (if (:refusal work)
                           (outside [:plan-refusal (:refusal work)])
                           [:length-reached n]))))

(defn- decision-choice [first-decision]
  {:pre []}
  (when first-decision {:decision first-decision}))

(defn- trace-request
  "Choose which value the trace needs. A finished request already holds
   the final trace, including tie counts. With fuel, a delivered save with
   moves left is found through the decision, which holds it already."
  ([trace n initial measured?]
   {:pre [(map? trace) (integer? n) (<= 0 n)]}
   (trace-request trace n (decision-choice initial) measured? nil))
  ([trace n initial measured? fuel]
   {:pre [(map? trace) (integer? n) (<= 0 n)]}
   (let [{:keys [last view moves patterns]} trace
         counted (append-tie-fields trace (tie-counts moves (some? fuel)))
         at-length (= n (count moves))]
     (cond
       (and (lifecycle/delivered last) (or (nil? fuel) at-length))
       {:kind :finished :trace (assoc counted :ending :delivered)}
       at-length {:kind :finished :trace (finish-length counted n)}
       :else
       (let [choice (or initial (choose last view patterns fuel))
             decision (:decision choice)]
         (cond
           (:refusal decision)
           {:kind :finished :trace (assoc counted :ending (outside [:plan-refusal (:refusal decision)]))}
           (= :act (:kind decision))
           {:kind :verdict :trace counted :choice choice :decision decision :action (:action decision)}
           (and measured? (= :returned (:kind decision)))
           {:kind :wait :trace counted :choice choice :decision decision :action :stop}
           :else {:kind :finished :trace (finish-plan counted choice)}))))))

(defn- trace-with-wait [trace choice measurement]
  {:pre [(map? trace) (map? choice)]}
  (let [wait (receipt-for :stop measurement)]
    (if (= :refused (:status wait))
      (assoc trace :ending (outside (:reason wait)))
      (assoc (finish-plan trace choice) :wait wait))))

(defn- advance-trace
  "With fuel the move carries its comparison, so no decision is added."
  [trace decision stepped fuel?]
  {:pre [(map? trace) (map? decision) (map? stepped)]}
  (let [move (:move stepped)
        advanced (-> trace
                     (assoc :moves (conj (:moves trace) move))
                     (assoc :last (or (:next-saved stepped) (:after move)))
                     (assoc :view (:view stepped))
                     (assoc :patterns (extend-patterns (:patterns trace) (:last trace) (:view trace)
                                                       (:action move) (:verdict move))))]
    (if fuel?
      advanced
      (assoc advanced :decisions (conj (:decisions trace) decision)))))

(defn- trace-after-step
  "Complete a verdict's prepared step. Only a whole receipt advances the
   book. Keep loop state beside the trace, outside the record."
  ([trace decision stepped measured? measurement table]
   {:pre [(map? trace) (map? decision) (map? stepped) (map? table)]}
   (trace-after-step trace decision stepped measured? measurement table (preferences/initial-book)))
  ([trace decision stepped measured? measurement table book]
   {:pre [(map? trace) (map? decision) (map? stepped) (map? table)]}
   (trace-after-step trace decision stepped measured? measurement table book false))
  ([trace decision stepped measured? measurement table book fuel?]
   {:pre [(map? trace) (map? decision) (map? stepped) (map? table)]}
   (let [result (if (and (:move stepped) measured?)
                  (let [receipt (receipt-for (:action decision) measurement)]
                    (if (= :refused (:status receipt))
                      receipt
                      (after-receipt table book stepped receipt)))
                  stepped)]
     (if (:move result)
       (let [advanced (advance-trace trace decision result fuel?)]
         (if (:cut result)
           {:kind :finished :preferences book
            :trace (assoc (append-tie-fields advanced (tie-counts (:moves advanced) fuel?))
                          :ending (:cut result))}
           {:kind :continue :trace advanced :costs (or (:costs result) table)
            :preferences (:preferences result)}))
       {:kind :finished
        :trace (assoc trace :ending (if (= :refused (:status result))
                                     (outside (:reason result))
                                     result))}))))

(defn- drive-indexed
  "Call the seats and the measurement frame for the requests of the trace.
   With fuel, every decision gets the whole fuel again."
  ([reply n saved view patterns first-decision frame start]
   {:pre [(nat-int? n) (fn? reply)]}
   (drive-indexed reply n saved view patterns first-decision frame start (preferences/initial-book)))
  ([reply n saved view patterns first-decision frame start start-book]
   {:pre [(nat-int? n) (fn? reply)]}
   (drive-indexed reply n saved view patterns (decision-choice first-decision) frame start start-book nil))
  ([reply n saved view patterns first-choice frame start start-book fuel]
   {:pre [(nat-int? n) (fn? reply)]}
   (let [measured? (boolean frame)
         trace (initial-trace saved view patterns start-book fuel)]
     ^{:decreases (-' n (count (:moves trace)))}
     (loop [trace trace initial first-choice table start book (when measured? start-book)]
       (let [{:keys [kind trace action choice]} (trace-request trace n initial measured? fuel)
             {:keys [moves last view patterns]} trace]
         (case kind
           :wait (trace-with-wait trace choice (frame moves last view action))
           :verdict
           (let [verdict (reply moves last view action)
                 stepped (step-with last view patterns choice verdict fuel)
                 measurement (when (and frame (:move stepped))
                               (frame moves last view action))
                 result (trace-after-step trace (:decision choice) stepped measured? measurement table book
                                          (some? fuel))]
             (case (:kind result)
               :continue (recur (:trace result) nil (:costs result) (:preferences result))
               (:trace result)))
           trace))))))

(defn drive
  "WholeClick.drive. Each move plans afresh, with only the run bounded by n.
   A direct drive has :list-issue :no-list. Ties are taken in listed order.
   The last state precedes any saved return. A nil fuel is the Lean's none."
  ([reply n saved view]
   {:pre []}
   (drive reply n saved view []))
  ([reply n saved view patterns]
   {:pre []}
   (drive reply n saved view patterns nil))
  ([reply n saved view patterns first-decision]
   {:pre []}
   (drive-indexed (seat-replies reply) n saved view patterns (decision-choice first-decision) nil
                  (cost/initial-costs) (preferences/initial-book) nil))
  ([reply n saved view patterns frame table]
   {:pre []}
   (drive reply n saved view patterns frame table (preferences/initial-book)))
  ([reply n saved view patterns frame table book]
   {:pre []}
   (drive reply n saved view patterns frame table book nil))
  ([reply n saved view patterns frame table book fuel]
   {:pre []}
   (let [error (or (given-fuel-refusal fuel) (cost/table-error table) (preferences/book-error book))]
     (if error
       error
       (drive-indexed (seat-replies reply) n (working table book saved) view patterns nil
                      (seat-frame frame) table book fuel)))))

(defn- complete-record
  [{:keys [kind run row action] :as selected} n trace]
  {:pre []}
  (if (= :work kind)
    (let [record (append-tie-fields {:kind :work :run run :id (:id row) :action action :length n :trace trace}
                                    trace)]
      (if (= :outside-lean (get-in trace [:ending :kind]))
        (merge record (:ending trace))
        record))
    selected))

(defn- complete-indexed
  [{:keys [kind before view patterns] :as selected} reply n frame table book fuel]
  {:pre []}
  (complete-record selected n (when (= :work kind)
                                (drive-indexed reply n before view patterns (choice-of selected)
                                               frame table book fuel))))

(defn complete
  "WholeClick.complete. Reuse the initial result and keep the prefix on error."
  ([decision reply]
   {:pre []}
   (complete decision reply (:value planned-length)))
  ([decision reply n]
   {:pre []}
   (complete decision reply n (preferences/initial-book)))
  ([decision reply n book]
   {:pre []}
   (complete decision reply n book nil))
  ([decision reply n book fuel]
   {:pre []}
   (or (given-fuel-refusal fuel)
       (preferences/book-error book)
       (complete-indexed decision (seat-replies reply) n nil (cost/initial-costs) book fuel))))

(defn save-moves
  "WholeClick.saveMoves. Only completed moves write the selected entry."
  [store id moves]
  (let [latest (last moves)]
    (if latest (assoc store id (cost/persisted (:after latest))) store)))

(defn held-result?
  "WholeClick.MoveOn.heldResult. An attempt holds a result when it
   records a fill, a worker's report or a judgment on a failed part."
  [{:keys [action after] :as move}]
  {:pre [(map? move)]}
  (and (vector? action)
       (= :attempt-fill (first action))
       (contains? #{:fill :not-done :part-refuted} (first (peek (:trail after))))))

(defn typed?
  "WholeClick.MoveOn.typed. An accepted split counts even if its parent
   is restored immediately. A refused review can also extend the ledger."
  [move]
  {:pre [(map? move)]}
  (let [after (:after move)
        entry (peek (:trail after))]
    (case (first (:action move))
      :type-hole (and (= :typing (first entry))
                      (= :adequate (get-in entry [1 :observation :verdict])))
      :split-by (and (< (count (get-in move [:before :splits])) (count (:splits after)))
                     (true? (:accepted (peek (:splits after)))))
      false)))

(defn- listing-key [listing]
  {:pre [(map? listing)]}
  (:key listing))

(defn- draft-name [draft]
  {:pre [(map? draft)]}
  (:name draft))

(defn- written-left [saved view data]
  {:pre [(map? saved) (map? view) (map? data)]}
  (let [id (:row data)
        hash (:text-hash data)
        row (lifecycle/find-row saved id)
        open? (and (= hash (:text-hash view))
                   (not (lifecycle/needs-write? id hash (:trail saved)))
                   (some? row)
                   (= hash (get-in row [:hole :place :reading :content-sha256]))
                   (not (lifecycle/settled? saved row))
                   (or (= :untyped (get-in row [:hole :typing :kind]))
                       (split/can-ask? view saved row)))]
    (cond
      (:refusal open?) open?
      open?
      (let [keys (mapv listing-key (:library view))
            answered (lifecycle/answered id hash saved)
            pairs (:patterns data) i 0]
        ^{:decreases (-' (count pairs) i)}
        (loop [i i left []]
          (if (= i (count pairs))
            left
            (let [key (get-in pairs [i 0])]
              (recur (inc' i)
                     (if (and (lifecycle/includes-key? keys key 0)
                              (not (lifecycle/includes-key? answered (second key) 0)))
                       (conj left [:written id hash key])
                       left))))))
      :else [])))

(defn- fitted-left [saved view data]
  {:pre [(map? saved) (map? view) (map? data)]}
  (let [id (:row data)
        hash (:text-hash data)
        key (:pattern data)
        revision (second key)
        judge (and (not (lifecycle/includes-key? (lifecycle/refused id (:text-hash view) saved)
                                                revision 0))
                   (lifecycle/positive? data)
                   (= hash (:text-hash view))
                   (lifecycle/may-judge? view saved revision (:judge data)))
        offered (when (and judge (not (:refusal judge))) (lifecycle/actions view saved))]
    (cond
      (:refusal judge) judge
      (:refusal offered) offered
      (and judge (lifecycle/includes-key? offered [:type-hole id key] 0)) [[:fitted id hash key]]
      :else [])))

(defn- drafts-left [saved view id hash drafts]
  {:pre [(map? saved) (map? view) (vector? drafts)]}
  (if (= hash (:text-hash view))
    (let [names (mapv draft-name (split/pending view saved id)) i 0]
      ^{:decreases (-' (count drafts) i)}
      (loop [i i left []]
        (if (= i (count drafts))
          left
          (let [name (:name (get drafts i))]
            (recur (inc' i)
                   (if (lifecycle/includes-key? names name 0)
                     (conj left [:draft id hash name])
                     left))))))
    []))

(defn remaining
  "WholeClick.remaining. Check a single contribution against the final save
   and view. A narrow fit stays in the trail but gives no typing."
  [saved view entry]
  {:pre [(map? saved) (map? view) (vector? entry)]}
  (case (first entry)
    :written (written-left saved view (second entry))
    :fitted (if (= :fits (get entry 2)) (fitted-left saved view (second entry)) [])
    :proposals (drafts-left saved view (second entry) (get entry 2) (get entry 3))
    []))

(defn- created? [move]
  {:pre [(map? move)]}
  (let [reply (get-in move [:verdict 0])]
    (case (first (:action move))
      :fit-row (= :fit reply)
      :write-pattern (= :supply reply)
      :ask-split (= :proposals reply)
      false)))

(defn- new-work [saved view move left]
  {:pre [(map? saved) (map? view) (map? move) (vector? left)]}
  (if (created? move)
    (let [trail (get-in move [:after :trail])
          i (count (get-in move [:before :trail]))]
      ^{:decreases (-' (count trail) i)}
      (loop [i i work left]
        (if (>= i (count trail))
          work
          (let [found (remaining saved view (get trail i))]
            (if (:refusal found)
              found
              (recur (inc' i) (into work found)))))))
    left))

(defn left
  "WholeClick.TraceOn.left. Visit each new entry in move and trail order.
   The first comparison without a result is returned in place of the list."
  [trace]
  {:pre [(map? trace) (vector? (:moves trace))]}
  (let [moves (:moves trace) i 0]
    ^{:decreases (-' (count moves) i)}
    (loop [i i work []]
      (if (or (:refusal work) (= i (count moves)))
        work
        (recur (inc' i) (new-work (:last trace) (:view trace) (get moves i) work))))))

(defn length-entry
  "WholeClick.TraceOn.lengthEntry. Only the moves of this click count."
  [trace n]
  {:pre [(map? trace) (vector? (:moves trace)) (integer? n) (<= 0 n)]}
  (let [moves (:moves trace)
        work (left trace)]
    (if (:refusal work)
      work
      [:length-reached n (boolean (some typed? moves)) (boolean (some held-result? moves))
       work (lifecycle/previous-bare? (get-in trace [:last :trail]))])))

(defn close-store
  "WholeClick.closeStore and TraceOn.saved. Only the final checkpoint
   records an ending. The trace itself keeps the pre-ending state."
  [store id trace k]
  {:pre [(map? store) (map? trace) (integer? k)]}
  (let [moves (:moves trace)
        saved (:last trace)
        ending (:ending trace)]
    (if (and (<= (count moves) k) (vector? ending))
      (case (first ending)
        :returned (assoc store id
                         (cost/persisted
                          (lifecycle/append-return saved (second ending)
                                                   (boolean (some held-result? moves)))))
        :length-reached (let [entry (length-entry trace (second ending))]
                          ;; finish-length never ends such a run at its length.
                          ;; A supplied one gets no entry, so check refuses it.
                          (if (:refusal entry)
                            store
                            (assoc store id (cost/persisted (lifecycle/append-passive saved entry)))))
        store)
      store)))

(defn store-at
  "WholeClick.storeAt and checkpoint. A short run saturates at its last move."
  [store record k]
  {:pre []}
  (let [trace (:trace record)]
    (if trace
      (let [id (:id record)]
        (close-store (save-moves store id (take k (:moves trace))) id trace k))
      store)))

(defn- click-selection [input]
  {:pre []}
  ;; Decide and report the issue from the same reading and list.
  (let [conditions (:conditions input)
        input (if conditions
                (assoc (assoc input :conditions (memoize conditions))
                       :text (memoize (:text input)))
                input)]
    {:input input :selected (decide input)}))

(defn- with-fuel
  "A record made with fuel names it, so check can refuse another number."
  [record input]
  {:pre [(map? record) (map? input)]}
  (if (contains? input :fuel) (assoc record :fuel (get input :fuel)) record))

(defn- click-output [input record n]
  {:pre []}
  (let [record (if (:trace record)
                 (assoc record :trace (assoc (:trace record) :list-issue (start-issue input (:id record))))
                 (if (contains? #{:no-mission :error} (:kind record))
                   (bind-starting-book record (start-book input))
                   record))]
    {:record (with-fuel record input) :store (store-at (:saved input) record n)}))

(defn- click-indexed [input reply n frame]
  {:pre []}
  (or (fuel-refusal input)
      (let [{:keys [input selected]} (click-selection input)
            record (complete-indexed selected reply n frame (start-costs input) (start-book input)
                                     (:fuel input))]
        (click-output input record n))))

(defn click
  "WholeClick.click. Select once and carry the selected mission to its ending."
  ([input reply] (click input reply (:value planned-length)))
  ([input reply n]
   (click-indexed input (seat-replies reply) n (seat-frame (:frame input)))))

(defn receipts-at
  "WholeClick.TraceOn.receiptsAt. Include a return's wait only at the end."
  [trace k]
  {:pre [(integer? k) (<= 0 k)]}
  (let [moves (:moves trace)
        limit (min k (count moves))
        wait (:wait trace)
        i 0]
    ^{:decreases (-' limit i)}
    (loop [i i found []]
      (if (= i limit)
        (if (and wait (<= (count moves) k)) (conj found wait) found)
        (let [receipt (:receipt (get moves i))]
          (recur (inc' i) (if receipt (conj found receipt) found)))))))

(defn receipts
  "WholeClick.TraceOn.receipts. Receipts in action order, then the wait."
  [trace]
  {:pre []}
  (receipts-at trace (count (:moves trace))))

(defn costs-at
  "WholeClick.costAt. Fold recorded measurements at the requested checkpoint."
  [table record k]
  {:pre [(map? record) (integer? k) (<= 0 k)]}
  (cost/carry-costs table (receipts-at (:trace record) k)))

(defn cost-issue
  "WholeClick.TraceOn.costIssue. A partial return retains its return reasons."
  [trace]
  {:pre []}
  (let [ending (:ending trace)
        wait (:wait trace)]
    (cond
      (and (vector? ending) (= :unmeasured (first ending))) (second ending)
      (and wait (nil? (cost/receipt-level wait))) (:mark wait)
      :else nil)))

(defn outcome
  "WholeClick.MoveOn.outcome. Read the fill added by this attempt, before
   any entries appended after it."
  [move]
  {:pre [(map? move)]}
  (let [action (:action move)]
    (when (and (vector? action) (= :attempt-fill (first action)))
      (let [entry (get (get-in move [:after :trail])
                       (count (get-in move [:before :trail])))]
        (when (= :fill (first entry))
          (case (get-in entry [2 :value])
            :passing-witness :passing-witness
            :recorded-mismatch :recorded-mismatch
            nil))))))

(defn- passing? [move]
  {:pre [(map? move)]}
  (= :passing-witness (outcome move)))

(defn- relation-class [relation]
  {:pre []}
  (case relation
    :focus :focused
    :associated :related
    :useful-elsewhere :unrelated
    nil))

(defn- length-grace? [trace work]
  {:pre [(map? trace) (vector? work)]}
  (and (seq work)
       (not (lifecycle/previous-bare? (get-in trace [:last :trail])))))

(defn ending-class
  "WholeClick.TraceOn.endingClass. Nil means the Lean gives no class.
   The relation is for the mission that was worked."
  [trace relation]
  {:pre [(map? trace)]}
  (let [ending (:ending trace)
        tag (when (vector? ending) (first ending))
        moves (:moves trace)
        work (if (= :length-reached tag) (left trace) [])]
    (cond
      (:refusal work) work
      (or (= :outside-lean (:kind trace))
          (= :outside-lean (:kind ending))) {:refusal :outside-lean}
      (lifecycle/delivered (:last trace)) (or (relation-class relation) :not-yet-evaluated)
      (some passing? moves) nil
      (some held-result? moves) :stop-the-line
      (and (= :returned tag) (not (some typed? moves))) :stop-the-line
      (and (= :length-reached tag)
           (not (some typed? moves))
           (not (length-grace? trace work))) :stop-the-line
      :else nil)))

(defn record-class
  "WholeClick.ClickRecordOn.endingClass. The caller supplies the relation
   for the record's mission id."
  [record relation]
  {:pre [(map? record)]}
  (case (:kind record)
    :work (ending-class (:trace record) relation)
    :outside-lean {:refusal :outside-lean}
    nil))

(defn learn-move
  "WholeClick.MoveOn.learn. Every measured action uses its receipt id."
  [book move]
  {:pre [(map? move)]}
  (preferences/observe book (:receipt move) (cost/cost-kind (:action move)) (outcome move)))

(defn learn-wait
  "WholeClick.TraceOn.learnWait. A return also records an absent wait."
  [trace book]
  {:pre [(map? trace)]}
  (let [ending (:ending trace)]
    (if (and (vector? ending) (= :returned (first ending)))
      (preferences/observe book (:wait trace) :stop nil)
      book)))

(defn learn-at
  "WholeClick.TraceOn.learnAt. Read the prefix before its possible wait."
  [trace book k]
  {:pre [(map? trace) (integer? k) (<= 0 k)]}
  (let [moves (:moves trace)
        n (count moves)
        limit (min k n)
        i 0]
    ^{:decreases (-' limit i)}
    (loop [i i current book]
      (cond
        (= :refused (:status current)) current
        (= i limit) (if (<= n k) (learn-wait trace current) current)
        :else (recur (inc' i) (learn-move current (get moves i)))))))

(defn closed-at?
  "WholeClick.ClickRecordOn.closedAt. A record without work is already closed."
  [record k]
  {:pre [(map? record) (integer? k) (<= 0 k)]}
  (or (not= :work (:kind record)) (<= (count (get-in record [:trace :moves])) k)))

(defn- worked-relation [raw record]
  {:pre [(map? record)]}
  (when (= :work (:kind record))
    (let [id (:id record)]
      (get (run/supplied-relations raw [id]) id))))

(defn preference-at
  "WholeClick.preferenceAt. Learn from the moves, then the wait, then the
   click. Outside-Lean records have no ClickRecordOn and teach nothing.
   A class that could not be decided is returned as its own refusal."
  [input record k]
  {:pre [(map? input) (map? record) (integer? k) (<= 0 k)]}
  (let [book (start-book input)
        error (preferences/book-error book)
        trace (:trace record)]
    (cond
      error error
      (or (= :outside-lean (:kind record))
          (= :outside-lean (:kind trace))
          (= :outside-lean (get-in trace [:ending :kind])))
      {:refusal :outside-lean}
      :else
      (let [after (if (= :work (:kind record)) (learn-at trace book k) book)]
        (if (or (= :refused (:status after)) (not (closed-at? record k)))
          after
          (let [class (record-class record (worked-relation (:raw input) record))]
            (if (:refusal class)
              class
              (preferences/close-click after (:click-id input) class))))))))

(defn machine-at
  "WholeClick.machineAt. The mission store, costs and preferences at a checkpoint."
  [input record k]
  {:pre [(map? input) (map? record) (integer? k) (<= 0 k)]}
  {:store (store-at (:saved input) record k)
   :costs (costs-at (start-costs input) record k)
   :preferences (preference-at input record k)})

(defn carry-to
  "WholeClick.carryTo. Carry the machine state and the next click's id."
  ([input reply frame]
   {:pre [(map? input)]}
   (carry-to input reply frame nil))
  ([input reply frame click-id]
   {:pre [(map? input)]}
   (let [n (:value planned-length)
         result (click input reply n)
         after (when-not (:refusal result) (machine-at input (:record result) n))]
     (if (:refusal result)
       result
       (-> input
           (assoc :saved (:store after))
           (assoc :costs (:costs after))
           (assoc :preferences (:preferences after))
           (assoc :frame frame)
           (assoc :click-id click-id))))))

(defn store'
  "WholeClick.store', projected from the same run."
  ([input reply] (store' input reply (:value planned-length)))
  ([input reply n] (:store (click input reply n))))

(defn- recorded-verdict [moves index]
  {:pre [(vector? moves) (integer? index) (<= 0 index)]}
  (:verdict (get moves index)))

(defn- has-receipt? [move]
  {:pre []}
  (and (map? move) (contains? move :receipt)))

(defn- measurement-fields? [trace]
  {:pre []}
  (or (contains? trace :wait) (boolean (some has-receipt? (:moves trace)))))

(defn- recorded-measurement [receipt]
  {:pre []}
  [(:id receipt) (:mark receipt)])

(defn- recorded-indexed
  "Replan through the recorded verdicts and measurement data, with the
   caller's fuel at every decision."
  [n saved view patterns first-choice measured? start start-book fuel recorded]
  {:pre [(nat-int? n) (map? start)]}
  (or (given-fuel-refusal fuel)
      (preferences/book-error start-book)
      (let [trace (initial-trace (working start start-book saved) view patterns start-book fuel)
            moves (vec (:moves recorded))
            i 0]
        ^{:decreases (-' n i)}
        (loop [i i trace trace initial first-choice table start book (when measured? start-book)]
          (let [{:keys [kind trace choice]} (trace-request trace n initial measured? fuel)]
            (case kind
              :wait (trace-with-wait trace choice (recorded-measurement (:wait recorded)))
              :verdict
              (let [verdict (recorded-verdict moves i)
                    stepped (step-with (:last trace) (:view trace) (:patterns trace) choice verdict fuel)
                    measurement (when (and measured? (:move stepped))
                                  (recorded-measurement (get-in recorded [:moves i :receipt])))
                    result (trace-after-step trace (:decision choice) stepped measured? measurement table book
                                             (some? fuel))]
                (if (= :continue (:kind result))
                  (recur (inc' i) (:trace result) nil (:costs result) (:preferences result))
                  (:trace result)))
              trace))))))

(defn- first-choice
  "With fuel the first decision given is the comparison itself."
  [first-decision fuel]
  {:pre []}
  (cond
    (nil? first-decision) nil
    (nil? fuel) {:decision first-decision}
    :else {:decision (:move first-decision) :comparison first-decision}))

(defn recorded-trace
  "Replan through the recorded verdicts and measurement data. Exhausting
   the recorded moves does not end the run: the next reply is nil."
  ([n saved view patterns first-decision measured? start recorded]
   {:pre [(nat-int? n) (map? start)]}
   (recorded-trace n saved view patterns first-decision measured? start (preferences/initial-book) recorded))
  ([n saved view patterns first-decision measured? start start-book recorded]
   {:pre [(nat-int? n) (map? start)]}
   (recorded-indexed n saved view patterns (decision-choice first-decision) measured? start start-book
                     nil recorded))
  ([n saved view patterns first-decision measured? start start-book fuel recorded]
   {:pre [(nat-int? n) (map? start)]}
   (recorded-indexed n saved view patterns (first-choice first-decision fuel) measured? start start-book
                     fuel recorded)))

(defn trace-step
  "WholeClick.TraceStep. The withdrawal, and whether the move was compared."
  [move]
  {:pre [(map? move)]}
  [(get move :withdrawal) (contains? move :comparison)])

(defn- read-at
  "WholeClick.replay's reads. The recorded :current of the save before."
  [saved reads i]
  {:pre [(map? saved) (vector? reads) (integer? i)]}
  (if (< i (count reads))
    (let [current (get reads i)]
      (if (nil? current) (dissoc saved :current) (assoc saved :current current)))
    saved))

(defn- change-at [changes i]
  {:pre [(vector? changes) (integer? i)]}
  (if (< i (count changes)) (get changes i) [nil false]))

(defn- result-of
  "WholeClick.resultOf. A compared move is remember over write."
  [view before action verdict change]
  {:pre [(map? view) (map? before)]}
  (if (true? (get change 1))
    (let [written (retype/write view before (get change 0) action verdict)
          after (when (nil? (:error written))
                  (retype/remember view before action verdict (:saved written)))]
      (cond
        (:error written) written
        (:refusal after) {:error [:remember-refusal (:refusal after)] :saved before}
        :else {:saved after}))
    (move/step view before action verdict)))

(defn replay
  "WholeClick.replay. Apply recorded [action verdict] pairs without choosing.
   Return the prefix store, saved state and view, before any closing return.
   reads and changes are per move: the recorded :current of the save before,
   and trace-step. Without them this is the replay without fuel."
  ([id pairs store saved view]
   {:pre []}
   (replay id pairs store saved view [] []))
  ([id pairs store saved view reads changes]
   {:pre []}
   (let [pairs (vec pairs) reads (vec reads) changes (vec changes) n (count pairs) i 0]
     ^{:decreases (-' n i)}
     (loop [i i store store saved saved view view]
       (if (= i n)
         [store saved view]
         (let [pair (get pairs i)
               action (get pair 0)
               verdict (get pair 1)
               before (read-at saved reads i)
               result (result-of view before action verdict (change-at changes i))]
           (if (:error result)
             result
             (recur (inc' i) (assoc store id (cost/persisted (:saved result))) (:saved result)
                    (lifecycle/next view before action verdict)))))))))

(defn- decision-certificate? [view move decision]
  {:pre [(map? view) (map? move)]}
  (move/certificates-valid? view (:before move) (:value planned-length) decision))

(defn- trace-certificates? [view expected trace]
  {:pre []}
  (let [moves (vec (:moves expected))
        decisions (:decisions trace)
        ending (:end-decision trace)
        i 0]
    (and (= (count moves) (count decisions))
         (or (empty? moves) (map? view))
         ^{:decreases (-' (count moves) i)}
         (loop [i i current view]
           (if (= i (count moves))
             (or (nil? ending)
                 (and (:end-decision expected)
                      (move/certificates-valid? (:view expected) (:last expected)
                                                (:value planned-length) ending)))
             (let [work (get moves i)]
               (and (decision-certificate? current work (get decisions i))
                    (recur (inc' i) (lifecycle/next current (:before work)
                                                    (:action work) (:verdict work))))))))))

(defn- review-receipt-failure [move]
  {:pre []}
  (let [receipt (:receipt move)
        verdict (:verdict move)]
    (when (and (= :split-by (get-in move [:action 0]))
               (vector? verdict) (= :review (first verdict))
               (= :split-by (:kind receipt))
               (nil? (cost/receipt-error receipt)))
      (let [level (cost/receipt-level receipt)
            form (split/review-level-form (second verdict))]
        (cond
          (and (= :levelled form) (nil? level)) :split-review-requires-whole-receipt
          (= :mixed-split-cost-levels form) :mixed-split-cost-levels
          (and level (or (nil? form) (= :unlevelled form)))
          :split-review-requires-unmeasured-receipt
          :else nil)))))

(defn- compared-fields [left right]
  {:pre []}
  (let [fields (vec (into (set (keys left)) (keys right))) n (count fields) i 0]
    ^{:decreases (-' n i)}
    (loop [i i found #{}]
      (if (= i n)
        found
        (let [field (get fields i)]
          (recur (inc' i) (if (= (find left field) (find right field)) found (conj found field))))))))

(defn- differing-fields
  "The keys whose entries differ between two maps."
  [left right]
  {:pre [(map? left) (map? right)]}
  (compared-fields left right))

(defn- flagged [failures flag? failure]
  {:pre [(set? failures)]}
  (if flag? (conj failures failure) failures))

(defn- trace-failures [view expected trace]
  {:pre []}
  (let [differences (compared-fields expected trace)
        review-errors (disj (set (mapv review-receipt-failure (:moves trace))) nil)]
    (-> (into differences review-errors)
        (flagged (not= (count (:moves trace)) (count (:decisions trace))) :moves)
        ;; Only compare certificates at the matched replay checkpoints.
        (flagged (and (= (:moves expected) (:moves trace))
                      (= (count (:moves expected)) (count (:decisions trace)))
                      (not (trace-certificates? view expected trace))) :certificate)
        (flagged (= :outside-lean (get-in expected [:ending :kind])) :outside-lean))))

(def ^:private fuel-fields [:withdrawal :convention :comparison])

(defn- move-field-failures
  "A changed :withdrawal, :convention or :comparison is named, move by move."
  [expected actual found]
  {:pre [(map? expected) (map? actual) (set? found)]}
  (let [n (count fuel-fields) i 0]
    ^{:decreases (-' n i)}
    (loop [i i found found]
      (if (= i n)
        found
        (let [field (get fuel-fields i)]
          (recur (inc' i) (if (= (find expected field) (find actual field)) found (conj found field))))))))

(defn- named-move-failures [expected-moves moves]
  {:pre [(vector? expected-moves) (vector? moves)]}
  (let [n (min (count expected-moves) (count moves)) i 0]
    ^{:decreases (-' n i)}
    (loop [i i found #{}]
      (if (= i n)
        found
        (recur (inc' i) (move-field-failures (get expected-moves i) (get moves i) found))))))

(defn- review-failures [moves]
  {:pre [(vector? moves)]}
  (let [n (count moves) i 0]
    ^{:decreases (-' n i)}
    (loop [i i found #{}]
      (if (= i n)
        found
        (let [failure (review-receipt-failure (get moves i))]
          (recur (inc' i) (if (some? failure) (conj found failure) found)))))))

(defn- terminal-certified?
  [expected recorded fuel]
  {:pre [(map? expected) (map? recorded)]}
  (let [terminal (:terminal recorded)]
    (or (nil? terminal)
        (replan/check (:view expected) (:last expected) (:patterns expected)
                      (:value planned-length) fuel terminal))))

(defn- fuel-certificates?
  "SituatedReplan check of every recorded comparison on its move's own
   save, view and supply, rebuilt from the start, then of :terminal."
  [view patterns expected recorded fuel]
  {:pre [(map? view) (map? expected) (map? recorded)]}
  (let [moves (vec (:moves expected)) n (count moves) i 0]
    ^{:decreases (-' n i)}
    (loop [i i current view supply (vec patterns)]
      (if (= i n)
        (terminal-certified? expected recorded fuel)
        (let [work (get moves i)
              before (:before work)
              comparison (get-in recorded [:moves i :comparison])]
          (and (map? comparison)
               (replan/check current before supply (:value planned-length) fuel comparison)
               (recur (inc' i)
                      (lifecycle/next current before (:action work) (:verdict work))
                      (extend-patterns supply before current (:action work) (:verdict work)))))))))

(defn- fuel-trace-failures
  "The trace failures of a run with fuel. Comparisons take the place of
   the decisions, and are checked on settings rebuilt at each move."
  [view patterns expected trace fuel]
  {:pre [(map? view) (map? expected) (map? trace)]}
  (let [moves (vec (:moves trace))
        found (into (into (differing-fields expected trace)
                          (named-move-failures (vec (:moves expected)) moves))
                    (review-failures moves))
        matched (= (:moves expected) moves)]
    (-> found
        (flagged (and matched (not (fuel-certificates? view patterns expected trace fuel))) :certificate)
        (flagged (= :outside-lean (get-in expected [:ending :kind])) :outside-lean))))

(defn- check-trace-with-costs [n saved view patterns trace expected-issue table book]
  {:pre [(map? saved) (map? view)]}
  (let [error (or (cost/table-error table) (preferences/book-error book))]
    (if error
      {:valid? false :failures #{(:reason error)}}
      (let [replayed (recorded-trace n saved view patterns nil (measurement-fields? trace) table book trace)
            expected (assoc replayed :list-issue expected-issue)
            failures (trace-failures view expected trace)]
        {:valid? (empty? failures) :failures failures}))))

(defn check-trace
  "Replan from the original supply and verify the stored certificates.
   A measured trace requires the starting cost table and uses the caller's book."
  ([n saved view trace]
   {:pre [(map? saved) (map? view)]}
   (check-trace n saved view [] trace :no-list))
  ([n saved view trace expected-issue]
   {:pre [(map? saved) (map? view)]}
   (check-trace n saved view [] trace expected-issue))
  ([n saved view patterns trace expected-issue]
   {:pre [(map? saved) (map? view)]}
   (if (measurement-fields? trace)
     {:valid? false :failures #{:missing-cost-table}}
     (check-trace-with-costs n saved view patterns trace expected-issue
                             (cost/initial-costs) (preferences/initial-book))))
  ([n saved view patterns trace expected-issue table]
   {:pre [(map? saved) (map? view)]}
   (check-trace n saved view patterns trace expected-issue table (preferences/initial-book)))
  ([n saved view patterns trace expected-issue table book]
   {:pre [(map? saved) (map? view)]}
   (check-trace-with-costs n (cost/persisted saved) view patterns trace expected-issue table book)))

(defn- check-result [input n {:keys [record store] :as result} measured?]
  (let [trace (:trace record)
        fuel (:fuel input)
        {read-input :input selected :selected} (click-selection input)
        table (start-costs read-input)
        replayed (when (= :work (:kind selected))
                   (recorded-indexed n (:before selected) (:view selected) (:patterns selected)
                                     (choice-of selected) measured? table (start-book read-input)
                                     fuel trace))
        expected (click-output read-input (complete-record selected n replayed) n)
        actual (:record expected)
        failures (compared-fields actual record)
        traces? (and (map? (:trace actual)) (map? trace))
        differences (cond
                      (and (some? fuel) traces?)
                      (fuel-trace-failures (:view selected) (:patterns selected) (:trace actual) trace fuel)
                      traces? (into (trace-failures (:view selected) (:trace actual) trace)
                                    (named-move-failures (vec (:moves (:trace actual))) (vec (:moves trace))))
                      :else (trace-failures (:view selected) (:trace actual) trace))
        selection (run/check (:raw (ready input)) (:run record))
        failures (-> (into failures differences)
                     (flagged (not= store (:store expected)) :store)
                     (flagged (not= (set (keys result)) #{:record :store}) :result)
                     (flagged (not (:valid? selection)) :run)
                     (flagged (= :outside-lean (:kind actual)) :outside-lean))]
    {:valid? (empty? failures) :failures failures}))

(defn check
  "Replay the stored verdicts against the original input and expected length.
   Compare the whole trace, store and layer 1 record and verify each trial.
   This cannot establish that the verdicts came from the seats named."
  ([input result]
   {:pre [(map? input)]}
   (check input (:value planned-length) result))
  ([input n {:keys [record] :as result}]
   {:pre [(map? input)]}
   (let [trace (:trace record)
         measured? (measurement-fields? trace)
         refused (fuel-refusal input)
         error (preferences/book-error (start-book input))]
     (cond
       refused {:valid? false :failures #{(:refusal refused)}}
       error {:valid? false :failures #{(:reason error)}}
       (and measured? (not (contains? input :costs)))
       {:valid? false :failures #{:missing-cost-table}}
       :else (check-result input n result (or measured? (fn? (:frame input))))))))

(defn- plans-looked
  "The plans one decision compared, or nil when it made no search."
  [comparison]
  {:pre []}
  (let [record (:record comparison)]
    (when (map? record) (count (:looked record)))))

(defn plans-compared
  "How many plans each decision that made a search compared, in move
   order and then the terminal decision. Read from the record alone."
  [trace]
  {:pre [(map? trace)]}
  (let [moves (vec (:moves trace)) n (count moves) i 0]
    ^{:decreases (-' n i)}
    (loop [i i found []]
      (if (= i n)
        (let [last-count (plans-looked (:terminal trace))]
          (if (some? last-count) (conj found last-count) found))
        (let [looked (plans-looked (:comparison (get moves i)))]
          (recur (inc' i) (if (some? looked) (conj found looked) found)))))))
