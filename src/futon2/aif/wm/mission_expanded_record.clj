(ns futon2.aif.wm.mission-expanded-record
  "SelectionExpandedExplanation.Explanation and Valid describe unit 18's
   liveRun. SelectionLumped.lumpedDecision and lumpedMass justify writing
   its decision and member masses from the unit 20 class run. The caller
   supplies :sources by benefit and :unread-count alongside the live inputs."
  (:refer-clojure :exclude [compare])
  (:require [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-classes :as lump]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-record :as record]
            [futon2.aif.wm.mission-survivors :as survivors]))

(defn ordered
  "SelectionExpandedExplanation.ordered. A gate alone supplies no order."
  [step]
  (or (contains? #{:by-unblocks :by-cone} step)
      (and (vector? step) (= :order (first step)))))

(defn structural
  "SelectionExpandedExplanation.Structural and structural. Preserve the
   original row order and the order left by the compiled steps."
  [menu i]
  (let [{:keys [patterns steps]} (get-in menu [:policies i])]
    {:index i :patterns patterns :steps steps
     :survivors (mapv :target (survivors/survivors menu i))
     :tied (survivors/best-tied menu i)
     :ordered (boolean (some ordered steps))
     :rank (boolean (some #{[:order :rank]} steps))}))

(defn alternative
  "SelectionExpandedExplanation.Alternative, alternative and components.
   Use SelectionExplanation.readValue and the same risk and novelty split.
   Keep the named score error separately from a missing reading."
  [menu {:keys [pair pick g score-refusal] :as row}]
  (let [[risk novelty] (record/components row)]
    {:pair pair :link (nth (:kinds menu) (dec pick))
     :reading (record/read-value row) :risk risk :novelty novelty
     :g (if score-refusal [:error score-refusal] g)}))

(defn reached
  "SelectionExpandedExplanation.reached. Only the budget can prevent
   writing the two lists in a defined explanation."
  [result]
  (<= (:work result) (:budget result)))

(defn compare
  "SelectionExpandedExplanation.compare and used. The admitted nonempty
   menu has one mass per member, including on a failed draw."
  [result]
  (when (:trial result)
    {:masses (mapv :mass (:rows result))
     :eligible (:eligible result) :tied (:tied result) :used (record/used result)}))

(defn ranking
  "SelectionExpandedExplanation.ranking and chosen. Use the complete
   winning index set for the second rank flag. Apply rankStep alone to
   the whole field for the top target."
  [menu result rows alternatives]
  (when-let [target (record/chosen result)]
    (let [leader (record/top menu)
          reads-rank? (fn [j] (:rank (rows (first (:pair (alternatives j))))))]
      [target (nth (:rank-keys menu) (dec target))
       (boolean (some :rank rows)) (boolean (some reads-rank? (:indices result)))
       leader
       (vec (for [[j {:keys [pair g]}] (map-indexed vector alternatives)
                  :when (= leader (second pair))]
              [j g]))])))

(defn original
  "SelectionExpandedExplanation.original. The full structural menu's work."
  [menu]
  (:work menu))

(defn added
  "SelectionExpandedExplanation.added. The unit 18 charge for all pairs
   is the difference between the expanded and original work."
  [menu result]
  (- (:work result) (original menu)))

(def ^:private precision
  {:tolerance 1/1000000000
   :intervals #{[:stop-g] [:alternatives :risk] [:alternatives :g]
                [:comparison :masses] [:ranking :scores]
                [:classes :risk] [:classes :g] [:classes :mass] [:classes :member-mass]}
   :exact :all-other-fields})

(defn- diagnostics
  "Outside SelectionExpandedExplanation.Explanation. Keep observation
   sources for every singly linked candidate, including those never picked."
  [menu inputs result]
  (let [benefits (distinct (for [[kind b] (filter vector? (:kinds menu))
                                 :when (= :single kind)] b))]
    (merge (:outside-lean-record result)
           (select-keys result [:classes :trial :certificate
                                :largest-class-total-not-the-layer-1-choice])
           {:precision precision :unread-count (:unread-count inputs)
            :sources (into {} (for [b benefits] [b (get (:sources inputs) b [])]))})))

(defn write
  "SelectionExpandedExplanation.write and everyTied. The fourteen fields
   precede the separate class trial and observation diagnostics."
  [menu inputs result stop]
  (let [rows (when (reached result) (mapv #(structural menu %) (range (count (:policies menu)))))
        alternatives (when (reached result) (mapv #(alternative menu %) (:rows result)))]
    {:ref (get-in inputs [:pub :ref]) :account (:account menu)
     :counts (record/counts menu) :support (record/supports menu) :profiles (record/groups menu)
     :rows rows :alternatives alternatives :stop-g stop :comparison (compare result)
     :outcome (select-keys result [:refusal :receipt :outcome :alternative :indices :tied :used])
     :original (original menu) :added (added menu result) :budget (:budget result)
     :ranking (ranking menu result rows alternatives)
     :outside-lean-record (diagnostics menu inputs result)}))

(defn- full-menu
  "SelectionExplanation.Input supplies a complete menu before the expanded
   budget test. Build it even when the original charge exceeds the budget."
  [{:keys [pub roster stated]}]
  (menu/menu pub roster stated Long/MAX_VALUE))

(defn- explain-run
  "SelectionExpandedExplanation.explain on a disposed input. Keep the
   already reached data for failures outside the domain of Valid."
  [inputs explicit?]
  (let [menu (full-menu inputs)
        budget (:budget inputs)]
    (if (:refusal menu)
      (record/without-record :publication (:refusal menu) {})
      (let [result (if explicit?
                     (let [prepared (lump/prepare menu inputs budget)
                           trial (lump/class-trial prepared inputs)]
                       (lump/finish menu inputs (assoc trial :stop-value (:stop-g inputs))))
                     (lump/run menu inputs budget))
            cause (first (:refusal result))
            stop (cond
                   (= :inadmissible-risk cause) {:refusal (:refusal result)}
                   explicit? {:interval (choice/stop-interval (:stop-g inputs))}
                   (:stop-g result) {:interval (:stop-g result)}
                   (= :over-budget cause) (record/stop-score (:preference inputs))
                   :else {:refusal (:refusal result)})]
        (cond
          (lump/build-ending? result)
          (record/without-record cause (:refusal result)
                                 {:menu menu :result result :build-ending? true
                                  :reason (:reason result)})

          (= :missing-argument cause)
          (record/without-record cause (:refusal result) {:menu menu :result result})

          (:refusal stop)
          (record/without-record :stop (:refusal result)
                                 {:menu menu :result result :stop-refusal (:refusal stop)})

          :else {:explanation? true :record (write menu inputs result (:interval stop))})))))

(defn explain
  "SelectionExpandedExplanation.explain with an explicit stop, for
   Example.wrongStop. The class trial still uses uniform member weights."
  [inputs]
  (explain-run inputs true))

(defn live-run
  "SelectionExpandedExplanation.explain under SelectionLiveInputs.Live.
   Ignore any supplied stop or habit. The class run checks unit 18 work."
  [inputs]
  (explain-run inputs false))

(defn live?
  "SelectionLiveInputs.Live. Check the empty-chain stop and uniform
   member habit. A class of n members contributes n unit weights."
  [inputs record]
  (let [stop (record/stop-score (:preference inputs))
        {:keys [trial classes]} (:outside-lean-record record)]
    (and (record/meets? (:stop-g record) (:interval stop) (:tolerance precision))
         (or (nil? trial)
             (and (vector? classes)
                  (= (mapv :size classes) (mapv :value (get-in trial [:step 0 :E]))))))))

(defn- class-match? [a b tolerance]
  (let [fields [:g :risk :mass :member-mass]]
    (and (map? a) (= (apply dissoc a fields) (apply dissoc b fields))
         (every? #(and (= (contains? a %) (contains? b %))
                       (record/score-match? (get a %) (get b %) tolerance)) fields))))

(defn- certified?
  "SelectionLumped.lumpedMass and classMass. Check the engine's own
   record, then divide each certified class total by its exact size."
  [actual expected tolerance]
  (let [{:keys [trial classes certificate]} (:outside-lean-record actual)
        other (:outside-lean-record expected)]
    (and (= trial (:trial other)) (= certificate (:certificate other))
         (if trial
           (let [totals (get-in trial [:step 0 :engine-action :masses])
                 masses (get-in actual [:comparison :masses])]
             (and (vector? classes) (vector? masses)
                  (= :valid (:run (engine/check-record trial)))
                  (= (get-in trial [:step 0 :posterior]) (get-in trial [:step 0 :point-action-masses]))
                  (= (count totals) (count classes))
                  (every? true?
                          (map (fn [{:keys [size members mass member-mass]} total]
                                 (and (pos-int? size) (vector? members)
                                      (= size (count members))
                                      (record/meets? mass total tolerance)
                                      (let [share (real/scale-interval (/ 1 size) total)]
                                        (and (record/meets? member-mass share tolerance)
                                             (every? #(record/meets? (get masses %) share tolerance)
                                                     members)))))
                               classes totals))))
           (nil? (:comparison actual))))))

(defn- field-match?
  "SelectionExpandedExplanation.Valid. Match list presence as well as
   contents. Scores in the ranking use the same interval rule as G."
  [field actual expected tolerance]
  (and (contains? actual field)
       (let [a (get actual field) b (get expected field)]
         (case field
           :alternatives (record/rows-match? a b tolerance)
           :comparison (record/comparison-match? a b tolerance)
           :ranking (record/ranking-match? a b tolerance)
           :stop-g (record/meets? a b tolerance)
           :outside-lean-record
           (and (map? a) (= (dissoc a :classes) (dissoc b :classes))
                (= (contains? a :classes) (contains? b :classes))
                (record/list-match? (:classes a) (:classes b) #(class-match? %1 %2 tolerance)))
           (= a b)))))

(defn check
  "SelectionExpandedExplanation.Valid, sound, complete and unique.
   Recompute from the original inputs, including exact score terms for
   ties. The engine certifies G per class and class masses. This check
   vouches for the choice, the member shares and every recorded field."
  [inputs actual]
  (let [fresh (live-run inputs)
        expected (:record fresh)
        tolerance (:tolerance precision)]
    (cond
      (or (lump/build-ending? fresh) (lump/build-ending? actual))
      (lump/build-check fresh actual)

      (not (and expected (map? actual)))
      {:valid? false :failures #{:live}}

      :else
      (let [fields (set (keys expected))
            failures (into (set (remove fields (keys actual)))
                           (remove #(field-match? % actual expected tolerance) fields))
            failures (cond-> failures
                       (not (live? inputs actual)) (conj :live)
                       (not (certified? actual expected tolerance)) (conj :trial))]
        {:valid? (empty? failures) :failures failures}))))
