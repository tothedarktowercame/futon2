(ns futon2.aif.wm.mission-expanded-record
  "SelectionExpandedExplanation.Explanation and Valid describe unit 18's
   liveRun. SelectionLumped.lumpedDecision and lumpedMass justify writing
   its decision and member masses from the unit 20 class run. The caller
   supplies :sources by mission and :unread-count alongside the live inputs."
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
  {:pre []}
  (let [{:keys [patterns steps]} (get-in menu [:policies i])]
    {:index i :patterns patterns :steps steps
     :survivors (mapv :target (survivors/survivors menu i))
     :tied (survivors/best-tied menu i)
     :ordered (boolean (some ordered steps))
     :rank (boolean (some record/rank-step? steps))}))

(defn alternative
  "SelectionExpandedExplanation.Alternative, alternative and components.
   Use SelectionExplanation.readValue and the same risk and novelty split.
   Keep the named score error separately from a missing reading."
  [menu preference {:keys [pair pick g score-refusal label chance] :as row}]
  (let [[risk novelty] (record/components row)]
    {:pair pair :link (nth (:kinds menu) (dec pick))
     :chance chance :key label :preference preference
     :reading (record/read-value row) :risk risk :novelty novelty
     :g (if score-refusal [:error score-refusal] g)}))

(defn recompute
  "SelectionExpandedExplanation.Alternative.recompute."
  [{:keys [key chance preference]}]
  (let [{:keys [g score-refusal]} (lump/evaluate preference key chance)]
    (if score-refusal [:error score-refusal] g)))

(defn reached
  "SelectionExpandedExplanation.reached. Only the budget can prevent
   writing the two lists in a defined explanation."
  [result]
  (<= (:work result) (:budget result)))

(defn comparison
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
  "List stop G, alternative risk and G, comparison masses, ranking scores,
   then class risk, G, mass and member mass in that order."
  {:tolerance 1/1000000000
   :intervals [[:stop-g] [:alternatives :risk] [:alternatives :g]
                [:comparison :masses] [:ranking :scores]
                [:classes :risk] [:classes :g] [:classes :mass] [:classes :member-mass]]
   :exact :all-other-fields})

(defn- diagnostics
  "Outside SelectionExpandedExplanation.Explanation. Keep observation
   sources for every candidate, including those never picked."
  [menu inputs result]
  (merge (:outside-lean-record result)
         (select-keys result [:classes :trial :certificate
                              :largest-class-total-not-the-layer-1-choice])
         {:precision precision :unread-count (:unread-count inputs)
          :sources (into {} (for [id (:mission-ids menu)] [id (get (:sources inputs) id [])]))}))

(defn write
  "SelectionExpandedExplanation.write and everyTied. The fourteen fields
   precede the separate class trial and observation diagnostics."
  [menu inputs result stop]
  (let [rows (when (reached result) (mapv #(structural menu %) (range (count (:policies menu)))))
        alternatives (when (reached result) (mapv #(alternative menu (:preference inputs) %) (:rows result)))]
    {:ref (get-in inputs [:pub :ref]) :account (:account menu)
     :counts (record/counts menu) :support (record/supports menu) :profiles (record/groups menu)
     :rows rows :alternatives alternatives :stop-g stop :comparison (comparison result)
     :outcome (select-keys result [:refusal :receipt :outcome :alternative :indices :tied :used])
     :original (original menu) :added (added menu result) :budget (:budget result)
     :ranking (ranking menu result rows alternatives)
     :outside-lean-record (diagnostics menu inputs result)}))

(defn- full-menu
  "SelectionExplanation.Input supplies a complete menu before the expanded
   budget test. Build it even when the original charge exceeds the budget."
  [{:keys [pub roster stated] :as inputs}]
  (menu/menu pub roster stated Long/MAX_VALUE (get inputs :mission-list :ordinary)))

(defn- explain-run
  "SelectionExpandedExplanation.explain on a disposed input. Keep the
   already reached data for failures outside the domain of Valid."
  [inputs explicit? certify?]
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

          :else
          (let [explanation {:explanation? true :record (write menu inputs result (:interval stop))}]
            (if (and certify? (:trial result))
              (assoc explanation :intended-settings (lump/intended-settings result inputs))
              explanation)))))))

(defn explain
  "SelectionExpandedExplanation.explain with an explicit stop, for
   Example.wrongStop. The trial uses the live habit."
  [inputs]
  (explain-run inputs true false))

(defn live-run
  "SelectionExpandedExplanation.explain under SelectionLiveInputs.Live.
   Ignore any supplied stop or habit. The class run checks unit 18 work."
  [inputs]
  (explain-run inputs false false))

(defn live?
  "WholeClickUnnamed.weights and SelectionLiveInputs.Live. Check the stop
   and derive class weights from the eligible alternatives. The full check
   independently replays the account, eligibility and class membership."
  [inputs record]
  (let [stop (record/stop-score (:preference inputs))
        {:keys [trial classes]} (:outside-lean-record record)
        eligible (get-in record [:comparison :eligible])
        rows (mapv #(update % :link choice/benefit-key) (:alternatives record))]
    (and (record/meets? (:stop-g record) (:interval stop) (:tolerance precision))
         (or (nil? trial)
             (and (vector? classes) (set? eligible)
                  (every? #(contains? rows %) eligible)
                  (every? #(and (pos-int? (:size %)) (vector? (:members %)) (seq (:members %))
                                (every? (fn [i] (contains? rows i)) (:members %))) classes)
                  (let [priority? (choice/priority? (map rows eligible))]
                    (= (lump/weights rows classes priority?)
                       (mapv :value (get-in trial [:step 0 :E])))))))))

(defn- class-match? [a b tolerance]
  (let [fields [:g :risk :mass :member-mass]]
    (and (map? a) (= (apply dissoc a fields) (apply dissoc b fields))
         (every? #(and (= (contains? a %) (contains? b %))
                       (record/score-match? (get a %) (get b %) tolerance)) fields))))

(defn- mass-match?
  "WholeClickUnnamed.comparison. Zero weight means exactly zero mass."
  [actual expected tolerance]
  (if (= {:lo 0 :hi 0} expected)
    (= actual expected)
    (record/meets? actual expected tolerance)))

(defn- certified?
  "SelectionLumped.lumpedMass and classMass. Certify the intended trial,
   then divide each certified class total by its exact size."
  [actual expected tolerance settings]
  (let [{:keys [trial classes certificate]} (:outside-lean-record actual)
        other (:outside-lean-record expected)]
    (and (if trial
           (and (:trial other) (map? trial) (= :valid (:run (engine/check-record trial settings))))
           (nil? (:trial other)))
         (= trial (:trial other)) (= certificate (:certificate other))
         (if trial
           (let [totals (get-in trial [:step 0 :engine-action :masses])
                 masses (get-in actual [:comparison :masses])]
             (and (vector? classes) (vector? masses)
                  (= (get-in trial [:step 0 :posterior]) (get-in trial [:step 0 :point-action-masses]))
                  (= (count totals) (count classes))
                  (every? true?
                          (map (fn [{:keys [size members mass member-mass]} total]
                                 (and (pos-int? size) (vector? members)
                                      (= size (count members))
                                      (mass-match? mass total tolerance)
                                      (let [share (real/scale-interval (/ 1 size) total)]
                                        (and (mass-match? member-mass share tolerance)
                                             (every? #(mass-match? (get masses %) share tolerance)
                                                     members)))))
                               classes totals))))
           (nil? (:comparison actual))))))

(defn- recomputes?
  "Alternative.recompute. Reuse the score for identical inputs, as in
   SelectionLumped.sameScore, and check every member against it."
  [alternatives tolerance]
  (let [groups (group-by (juxt :key :chance :preference) alternatives)]
    (every? (fn [members]
              (let [score (recompute (first members))]
                (every? #(record/score-match? (:g %) score tolerance) members)))
            (vals groups))))

(defn- field-match?
  "SelectionExpandedExplanation.Valid. Match list presence as well as
   contents. Scores in the ranking use the same interval rule as G."
  [field actual expected tolerance]
  (and (contains? actual field)
       (let [a (get actual field) b (get expected field)]
         (case field
           :alternatives (and (record/rows-match? a b tolerance)
                              (recomputes? a tolerance))
           :comparison (record/comparison-match? a b tolerance)
           :ranking (record/ranking-match? a b tolerance)
           :stop-g (record/meets? a b tolerance)
           :outside-lean-record
           (and (map? a) (= (dissoc a :classes) (dissoc b :classes))
                (= (contains? a :classes) (contains? b :classes))
                (record/list-match? (:classes a) (:classes b) #(class-match? %1 %2 tolerance)))
           (= a b)))))

(defn faithful?
  "SelectionDecision.Keying.faithful. Equal picks and codes must name
   equal policies, including their steps."
  [menu]
  (let [key (fn [policy] [(:target (choice/cascade-pick menu policy)) (choice/code policy)])]
    (every? #(apply = %) (vals (group-by key (:policies menu))))))

(defn- profile-order
  "SelectionCandidateReading.profiles. Compare pattern IDs before lengths."
  [a b]
  (loop [xs (seq a) ys (seq b)]
    (cond
      (nil? xs) (if ys -1 0)
      (nil? ys) 1
      (= (first xs) (first ys)) (recur (next xs) (next ys))
      :else (clojure.core/compare (first xs) (first ys)))))

(defn- profile-groups
  "SelectionCandidateReading.profile and profiles, SelectionExplanation.groups.
   Evaluate each guard on the recorded candidate's own facts. Compare the
   sequences lexicographically, including a proper prefix before its extension."
  [field facts]
  (let [{:keys [order pattern]} menu/code
        profile (fn [{:keys [target]}]
                  (let [tokens (menu/initial-tokens (facts target))]
                    (filterv #(menu/guard? (menu/interpret (pattern %)) tokens) order)))
        groups (group-by profile field)]
    (mapv (fn [ids] [ids (mapv :target (groups ids))])
          (sort profile-order (remove empty? (keys groups))))))

(defn- fragments
  "SelectionCandidateReading.pieces and readingOf. The fixed library uses
   the three components of SelectionFieldReading.component. Keep the first
   occurrence of each component, then number its citations by Nat.pair."
  [ids]
  (let [component {0 0, 1 1, 2 0, 3 2, 4 0}
        pieces (group-by component ids)]
    (mapv (fn [i label]
            (mapv (fn [j pattern]
                    [(if (< i j) (+ (* j j) i) (+ (* i i) i j)) pattern i])
                  (range) (pieces label)))
          (range) (distinct (map component ids)))))

(defn- identity-of
  "CascadeSpec.Cascade.structuralIdentity. Unit IDs and patterns determine
   the vertices. Adjacent fragments give precedence and increasing IDs
   within one fragment give overlap."
  [units]
  [(set (map #(subvec % 0 2) units))
   (set (for [[a _ i] units [b _ j] units :when (= (inc i) j)] [a b]))
   (set (for [[a _ i] units [b _ j] units :when (and (= i j) (< a b))] [a b]))])

(defn- enumerated-patterns
  "SelectionCandidateReading.raw and rows. CascadeSpec.allReadingCascades
   takes one citation per fragment in product order, then all citations.
   Deduplicate structural identities before projecting ordered patterns.
   This enumeration is independent of the menu builder."
  [profiles]
  (let [raw (for [[ids _] profiles
                  :let [pieces (fragments ids)
                        alternatives (reduce (fn [prefixes piece]
                                               (for [prefix prefixes, unit piece] (conj prefix unit)))
                                             [[]] pieces)]
                  units (concat alternatives [(apply concat pieces)])]
              (identity-of units))
        {:keys [order pattern]} menu/code]
    (mapv (fn [[units]]
            (let [used (set (map second units))]
              (mapv pattern (filter used order))))
          (distinct raw))))

(defn full
  "SelectionBoundedChoice.Full and SelectionRunRecord.full. Reconstruct
   the field and facts from the account, then check the recorded profiles,
   compiled rows and keys independently of the construction used to run.
   A malformed account gives :full :failed at :account even if its ledger can be rebuilt.
   An over-budget explanation has no recorded policies to check."
  [{:keys [account profiles rows outcome]}]
  (cond
    (not (and (vector? account) (every? map? account)))
    {:full :failed :full-failures #{:account}}

    (and (nil? rows) (= :over-budget (first (:refusal outcome))))
    {:full :not-recorded}

    :else
    (let [ledger (menu/intake account)
          field (menu/field ledger)
          facts (into {} (for [{:keys [target]} field] [target (menu/facts ledger target)]))
          groups (profile-groups field facts)
          patterns (enumerated-patterns groups)
          steps (mapv #(vec (mapcat (:steps menu/code) %)) patterns)
          policies (mapv #(select-keys % [:patterns :steps]) rows)
          candidate-menu {:field field :facts facts :policies policies
                          :rank-keys (mapv #(menu/rank-key ledger (:target %)) field)}
          compiled? (and (= patterns (mapv :patterns rows)) (= steps (mapv :steps rows)))
          failures (cond-> #{}
                     (not (menu/sound? menu/code)) (conj :sound)
                     (not= groups profiles) (conj :profiles)
                     (or (not (vector? rows)) (not= (count patterns) (count rows))) (conj :size)
                     (not= (vec (range (count rows))) (mapv :index rows)) (conj :indices)
                     (not= patterns (mapv :patterns rows)) (conj :patterns)
                     (not= steps (mapv :steps rows)) (conj :steps)
                     (not (every? #(apply = (map :steps %)) (vals (group-by :patterns rows))))
                     (conj :keys)
                     (and compiled? (not (faithful? candidate-menu))) (conj :keys)
                     (and compiled? (not= rows (mapv #(structural candidate-menu %) (range (count rows)))))
                     (conj :field-or-facts))]
      (if (seq failures)
        {:full :failed :full-failures failures}
        {:full :passed}))))

(defn check
  "SelectionExpandedExplanation.Valid, sound, complete and unique.
   Recompute from the original inputs, including exact score terms for
   ties. The engine certifies G per class and class masses. This check
   vouches for the choice, the member shares and every recorded field."
  [inputs actual]
  (let [fresh (explain-run inputs false true)
        expected (:record fresh)
        tolerance (:tolerance precision)]
    (cond
      (or (lump/build-ending? fresh) (lump/build-ending? actual))
      (assoc (lump/build-check fresh actual) :full :not-recorded)

      (not (and expected (map? actual)))
      {:valid? false :failures #{:live} :full :not-recorded}

      :else
      (let [full-check (full actual)
            fields (set (keys expected))
            failures (into (set (remove fields (keys actual)))
                           (remove #(field-match? % actual expected tolerance) fields))
            failures (cond-> failures
                       (= :failed (:full full-check)) (conj :full)
                       (contains? (:full-failures full-check) :account) (conj :account)
                       (not (live? inputs actual)) (conj :live)
                       (not (certified? actual expected tolerance (:intended-settings fresh))) (conj :trial))]
        (assoc full-check :valid? (empty? failures) :failures failures)))))
