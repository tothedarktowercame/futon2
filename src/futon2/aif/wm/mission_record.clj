(ns futon2.aif.wm.mission-record
  "SelectionLiveInputs and SelectionExplanation. A live input has :pub,
   :roster, :stated, :budget and the mission-choice inputs other than
   :stop-g and :habit. The publication and readings come from the caller.
   live-run returns the explanation under :record and gate information
   beside it. check takes the original input and that record."
  (:require [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-menu :as menu]))

(defn stop-score
  "SelectionLiveInputs.stopScore, stopOne and stopRefusal.
   SelectionGOverChains.chainG on the empty chain has no target and
   SelectionCascadeScores.rate supplies certainty. It starts at the empty
   token set. With no picks the observed class is always not-yet-evaluated.
   There is no enabled occurrence and stopping_no_novelty gives zero."
  [preference]
  (let [score (choice/benefit-score {:patterns [] :initial {#{} 1} :ending :stop-the-line}
                                    preference)]
    (if-let [cause (:score-refusal score)]
      {:refusal [cause]}
      {:value {:law (:law score) :preference preference :novelty (:novelty score)}
       :interval (:g score)})))

(defn stop-value
  "SelectionLiveInputs.stopValue, in the exact form used by eligible."
  [preference]
  (:value (stop-score preference)))

(defn- uniform-habit [menu]
  (vec (repeat (count (:policies menu)) 1)))

(defn counts
  "SelectionExplanation.counts, in the seven disposition tags."
  [menu]
  (:counts menu))

(defn supports
  "SelectionExplanation.supports, in library order."
  [menu]
  (:supports menu))

(defn groups
  "SelectionExplanation.groups. Candidate profiles retain field order even
   when a budget refusal prevents the construction of the scored rows."
  [{:keys [profiles candidate-profiles]}]
  (let [targets (reduce-kv (fn [m i profile] (update m profile (fnil conj []) (menu/target i)))
                           {} candidate-profiles)]
    (mapv (fn [profile] [profile (targets profile)]) profiles)))

(defn read-value
  "SelectionExplanation.readValue. Use the picked mission's readFor result.
   Only a successful reading at a pick supplies an origin and q."
  [{:keys [pick reading q]}]
  (when (and pick (not (:refusal reading)))
    [(:origin reading) q]))

(defn components
  "SelectionExplanation.components and splitScore."
  [{:keys [risk novelty g]}]
  (when g [risk novelty]))

(defn rank-step?
  "SelectionExplanation.rankStep and SelectionExpandedExplanation.structural."
  [step]
  {:pre []}
  (= [:order :rank] step))

(defn line
  "SelectionExplanation.line. The pattern set comes from the constructed
   cascade, while the steps and rank flag come from its compiled policy."
  [menu {:keys [index policy pick g score-refusal] :as row}]
  {:pre []}
  (let [units (get-in menu [:rows index :units])
        steps (:steps policy)
        [risk novelty] (components row)]
    {:index index :patterns (set (map :pattern units)) :steps steps
     :rank (boolean (some rank-step? steps))
     :pick pick :link (when pick (nth (:kinds menu) (dec pick)))
     :reading (read-value row) :risk risk :novelty novelty
     :g (if score-refusal [:error score-refusal] g)}))

(defn lines
  "SelectionExplanation.lines. An over-budget result has no row list."
  [menu result]
  (when (<= (:work menu) (:budget menu))
    (mapv #(line menu %) (:rows result))))

(defn used
  "SelectionExplanation.used and SelectionExpandedExplanation.used."
  [result]
  (when (= :chosen (:outcome result)) (:used result)))

(defn comparison
  "SelectionExplanation.compare. Only a nonempty admitted menu has a trial.
   The decision retains its eligible and tied sets even on a draw refusal."
  [result]
  (when (:record result)
    {:masses (mapv :mass (:rows result))
     :eligible (:eligible result) :tied (:tied result) :used (used result)}))

(defn top
  "SelectionExplanation.top. Apply just rankStep to the complete field."
  [menu]
  (:target (choice/cascade-pick menu {:steps [[:order :rank]]})))

(defn chosen
  "SelectionExplanation.chosen and SelectionExpandedExplanation.chosen."
  [result]
  (when (= :chosen (:outcome result)) (first (:alternative result))))

(defn ranking
  "SelectionExplanation.ranking. Include every indexed score for the top
   target, even when the winner picked a different target."
  [menu result rows]
  (when-let [target (chosen result)]
    (let [leader (top menu)]
      [target (nth (:rank-keys menu) (dec target))
       (boolean (some #(and (:rank %) (= target (:pick %))) rows))
       leader
       (vec (for [row rows :when (= leader (:pick row))]
              [(:index row) (:g row)]))])))

(defn rank-flags
  "SelectionExplanation.rankFlags and rankReadOff."
  [{:keys [ranking rows comparison]}]
  [(when ranking (= (first ranking) (nth ranking 3)))
   (boolean (some #(and (:rank %) (contains? (:eligible comparison) (:index %))) rows))])

(def ^:private precision
  "The record's interval contract. The tolerance limits widths, never
   the ordering used by SelectionDecision. List row risk, row G, stop G,
   comparison masses and ranking scores in that order."
  {:tolerance 1/1000000000
   :intervals [[:rows :risk] [:rows :g] [:stop-g] [:comparison :masses] [:ranking :scores]]
   :exact :all-other-fields})

(defn write
  "SelectionExplanation.write. The first twelve fields are Explanation.
   The engine record and interval contract accompany the Lean fields."
  [pub menu stop result]
  (let [rows (lines menu result)]
    {:ref (:ref pub) :account (:account menu) :counts (counts menu)
     :support (supports menu) :profiles (groups menu) :rows rows
     :stop-g stop :comparison (comparison result)
     :outcome (select-keys result [:refusal :receipt :outcome :alternative :indices :tied :used])
     :work (:work menu) :budget (:budget menu) :ranking (ranking menu result rows)
     :precision precision :trial (:record result)
     :certificate (select-keys (:certificate result) [:run :reads-as :delta])}))

(defn without-record
  "SelectionLiveInputs.Failure outside the domain of SelectionExplanation."
  [stage refusal data]
  (assoc data :explanation? false :stage stage :refusal refusal))

(defn- finish
  "SelectionExplanation.explain on a disposed input with a defined stop."
  [pub menu stop result]
  (let [cause (first (:refusal result))]
    (if (#{:unseparated :trial :missing-argument} cause)
      (without-record cause (:refusal result)
                      {:menu menu :stop-g stop :result result})
      (let [record (write pub menu stop result)]
        {:explanation? true :record record :flags (rank-flags record)
         :gates (mapv #(assoc (:gates %) :index (:index %)) (:rows result))}))))

(defn- prepare
  "SelectionExplanation.Input. Derive account and full menu from the
   publication and roster instead of taking either from the record."
  [{:keys [pub roster stated budget]}]
  (menu/menu pub roster stated budget))

(defn explain
  "SelectionExplanation.explain with an explicitly supplied stop and habit.
   This also represents SelectionLiveInputs.Example.control."
  [{:keys [pub stop-g] :as inputs}]
  (let [menu (prepare inputs)]
    (if (and (:refusal menu) (not (:account menu)))
      (without-record :publication (:refusal menu) {})
      (finish pub menu (choice/stop-interval stop-g) (choice/bounded-run menu inputs)))))

(defn- live-explanation
  "SelectionLiveInputs.liveRun, liveRun_eq, massOrder and rowBelowStop.
   Budget refusal precedes the stop check. A defined stop is still
   available for the over-budget explanation. The live comparison uses
   the exact stop and unit habit weights, ignoring any supplied values."
  [{:keys [pub preference] :as inputs} certify?]
  (let [menu (prepare inputs)
        refusal (:refusal menu)]
    (cond
      (and refusal (not (:account menu)))
      (without-record :publication refusal {})

      refusal
      (let [stop (stop-score preference)]
        (if (:refusal stop)
          (without-record :stop refusal {:menu menu :stop-refusal (:refusal stop)})
          (finish pub menu (:interval stop) {:refusal refusal})))

      :else
      (let [stop (stop-score preference)]
        (if (:refusal stop)
          (without-record :stop (:refusal stop) {:menu menu})
          (let [live (-> inputs (assoc :stop-g (:value stop)) (assoc :habit (uniform-habit menu)))
                result (choice/bounded-run menu live)
                explanation (finish pub menu (:interval stop) result)]
            (if (and certify? (:record result))
              (assoc explanation :intended-settings (choice/selection-settings menu live (:rows result)))
              explanation)))))))

(defn live-run
  "SelectionLiveInputs.liveRun and liveRun_eq."
  [inputs]
  {:pre [(map? inputs)]}
  (live-explanation inputs false))

(defn- interval?
  "Accept exact rational bounds of the prescribed width only."
  [box tolerance]
  (and (map? box) (= #{:lo :hi} (set (keys box)))
       (every? rational? [(:lo box) (:hi box)])
       (<= 0 (- (:hi box) (:lo box)) tolerance)))

(defn meets?
  [a b tolerance]
  (and (interval? a tolerance) (interval? b tolerance)
       (<= (:lo a) (:hi b)) (<= (:lo b) (:hi a))))

(defn live?
  "SelectionLiveInputs.Live. Check the recorded stop against the menu
   preference and the trial's weights against Habit.uniform. Without
   a trial the live run has no stored habit to inspect."
  [inputs record]
  (let [stop (stop-score (:preference inputs))
        weights (get-in record [:trial :step 0 :E])]
    (and (meets? (:stop-g record) (:interval stop) (:tolerance precision))
         (or (nil? (:trial record))
             (= (vec (repeat (count (:rows record)) 1)) (mapv :value weights))))))

(defn score-match? [a b tolerance]
  (if (map? b) (meets? a b tolerance) (= a b)))

(defn list-match? [a b match?]
  (if (nil? b)
    (nil? a)
    (and (vector? a) (= (count a) (count b))
         (every? true? (map match? a b)))))

(defn rows-match? [a b tolerance]
  (list-match? a b
               (fn [x y]
                 (and (map? x) (= (dissoc x :risk :g) (dissoc y :risk :g))
                      (contains? x :risk) (contains? x :g)
                      (score-match? (:risk x) (:risk y) tolerance)
                      (score-match? (:g x) (:g y) tolerance)))))

(defn comparison-match? [a b tolerance]
  (if (nil? b)
    (nil? a)
    (and (map? a) (= (dissoc a :masses) (dissoc b :masses))
         (list-match? (:masses a) (:masses b) #(meets? %1 %2 tolerance)))))

(defn ranking-match? [a b tolerance]
  (if (nil? b)
    (nil? a)
    (and (vector? a) (= (count b) (count a)) (= (pop a) (pop b))
         (list-match? (peek a) (peek b)
                      (fn [x y]
                        (and (vector? x) (= 2 (count x)) (= (first x) (first y))
                             (score-match? (second x) (second y) tolerance)))))))

(defn- field-match? [field actual expected tolerance]
  (and (contains? actual field)
       (let [a (get actual field) b (get expected field)]
         (case field
           :rows (rows-match? a b tolerance)
           :comparison (comparison-match? a b tolerance)
           :ranking (ranking-match? a b tolerance)
           :stop-g (meets? a b tolerance)
           (= a b)))))

(defn- certified?
  "SelectionLiveInputs.checked. Certify the intended trial. At horizon
   one the stored posterior is the point action mass vector."
  [record expected settings]
  (let [trial (:trial record)]
    (if (:trial expected)
      (and (map? trial)
           (= :valid (:run (engine/check-record trial settings)))
           (= trial (:trial expected))
           (= (get-in trial [:step 0 :posterior])
              (get-in trial [:step 0 :point-action-masses]))
           (= (get-in trial [:step 0 :engine-action :masses])
              (get-in expected [:comparison :masses])))
      (nil? trial))))

(defn check
  "SelectionExplanation.Valid, sound, complete and unique, with the
   interval rule for the four real quantities. SelectionLiveInputs.checked
   additionally requires Live and the engine's run certificate. Compare
   against a fresh live run, naming every failed field."
  [inputs record]
  (let [fresh (live-explanation inputs true)
        expected (:record fresh)]
    (if-not expected
      {:valid? false :failures #{:live}}
      (let [tolerance (get-in expected [:precision :tolerance])
            fields (keys expected)
            failures (set (remove #(field-match? % record expected tolerance) fields))
            failures (cond-> failures
                       (not= (set fields) (set (keys record)))
                       (into (remove (set fields) (keys record)))
                       (not (certified? record expected (:intended-settings fresh))) (conj :trial)
                       (not (live? inputs record)) (conj :live))]
        {:valid? (empty? failures) :failures failures}))))
