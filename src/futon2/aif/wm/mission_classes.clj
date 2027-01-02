(ns futon2.aif.wm.mission-classes
  "SelectionLumped. Score exact classes once, then decide on their members.
   Lean compares reals. At the final precision an unresolved G comparison
   refuses with the indices involved. This result is outside the Lean record."
  (:require [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-record :as record]
            [futon2.aif.wm.mission-survivors :as survivors]))

(defn firing
  "SelectionLumped.firing. Count occurrences, including repeated patterns."
  [patterns tokens]
  (filterv #(menu/guard? (patterns %) tokens) (range (count patterns))))

(defn shape
  "SelectionLumped.shape. The exact key precedes any logarithm or score."
  [policy tokens ending q]
  (let [patterns (mapv menu/interpret (:patterns policy))
        enabled (firing patterns tokens)
        next-tokens (choice/co-step patterns enabled tokens)]
    [q ending (contains? next-tokens :can-begin) (count enabled)]))

(defn class-of
  "SelectionLumped.classOf. The class key pairs the label with chance."
  [label chance]
  [label chance])

(defn label
  "SelectionLumped.label and WholeClickUnnamed.prior. Nil is the missing
   reading class. A picked unnamed mission has the uniform prior."
  [menu inputs index [i target :as pair]]
  (let [{:keys [link reading]} (choice/menu-inputs menu inputs)
        key (link target)
        read (if key (reading key) (choice/read-for inputs nil :none))
        ending (choice/pick-ending (:focus inputs) (:relation inputs) {:target target})
        policy (survivors/target-policy menu i target)
        tokens (menu/initial-tokens (get-in menu [:facts target]))
        q (when-not (:refusal read) (choice/read-q read))
        label (when q (shape policy tokens ending q))
        chance (choice/rate (:feasible inputs) target)]
    {:index index :pair pair :pick target :policy policy :link (second key)
     :reading read :ending ending :q q
     :label label :chance chance :key (class-of label chance)}))

(defn predict-mass
  "SelectionLumped.predictMass. Add both contributions if the two
   endings coincide."
  [q ending can-begin? d]
  {:pre []}
  (if can-begin?
    (+ (if (= ending d) q 0) (if (= :unrelated d) (-' 1 q) 0))
    (if (= :not-yet-evaluated d) 1 0)))

(defn forecast
  "SelectionFeasibility.forecast."
  [chance q ending can-begin?]
  (choice/mix chance (mapv #(predict-mass q ending can-begin? %) choice/endings)))

(defn terms-of
  "SelectionLumped.termsOf and sameTerms. Exact law and novelty, even
   when distinct keys induce the same prediction."
  ([label] (terms-of label 1))
  ([[q ending can-begin? enabled :as label] chance]
   (when label
     [(forecast chance q ending can-begin?) (* enabled 1/4)])))

(defn assess
  "SelectionLumped.assess. Missing terms and inadmissible risk differ."
  [preference [law novelty :as terms]]
  (when terms
    (choice/score-terms law novelty preference)))

(defn evaluate
  "SelectionLumped.evaluate and scoredBy. A score depends only on the
   common preference and the key."
  ([preference label] (evaluate preference label 1))
  ([preference label chance]
   (assess preference (terms-of label chance))))

(defn classes
  "SelectionLumped.classes, members and size. Partition original indices
   in first-occurrence order. This order only indexes the engine trial."
  [rows]
  (let [groups (group-by :key rows)]
    (mapv (fn [index [label chance :as key]]
            (let [members (mapv :index (groups key))]
              {:index index :key key :label label :chance chance
               :members members :size (count members)}))
          (range) (distinct (map :key rows)))))

(defn lumped-work
  "SelectionLumped.lumpedWork. Count one slot per member, then the
   remainder of the per-policy charge once per class."
  [menu pairs classes]
  (let [library (count (:order menu/code))
        charge (+ (* (menu/longest menu/code) library (count (:field menu))) library)]
    (+ (survivors/work menu []) (* (count classes) (dec charge)) (count pairs))))

(defn fault
  "SelectionLumped.fault. The index is the expanded member, never its class."
  [row]
  {:pre [(map? row) (vector? (:key row))]}
  (let [key (:key row)
        index (:index row)
        score-refusal (:score-refusal row)]
    (cond
      (nil? (get key 0)) [:missing index]
      score-refusal [:refused index score-refusal])))

(defn- unnamed-row? [row]
  (not (choice/named? row)))

(defn- separate-mixed
  "WholeClickUnnamed.named. Refine only mixed keys. The label
   and the chance determine the score, while namedness determines the member weight."
  [rows]
  (let [groups (group-by :key rows)
        mixed (set (for [[key members] groups
                         :when (and key (some choice/named? members)
                                    (some unnamed-row? members))]
                     key))]
    (mapv (fn [row]
            (if (mixed (:key row))
              (update row :key conj (if (choice/named? row) :named :unnamed))
              row))
          rows)))

(defn- expand-scores [rows classes]
  (let [by-key (into {} (map (juxt :key identity) classes))]
    (mapv (fn [row]
            (let [class (by-key (:key row))]
              (merge row (select-keys class [:law :novelty :risk :g :score-refusal])
                     (when-let [mass (:member-mass class)] {:mass mass}))))
          rows)))

(defn prepare
  "SelectionLumped.run through evaluate, before the trial. The budget and
   receipt use SelectionSurvivors.work by ruling. The diagnostic lumped
   charge is available only after the budget and stop permit keying."
  [menu inputs budget]
  (let [pairs (survivors/pairs menu)
        work (survivors/work menu pairs)
        base {:lean-record? false :pairs pairs :work work :budget budget}]
    (if-let [cause (menu/budget-refusal work budget)]
      (assoc base :refusal cause)
      (let [stop (when (:preference inputs) (record/stop-score (:preference inputs)))
            missing (choice/missing-input (assoc inputs :stop-g (:value stop) :habit []))]
        (cond
          (:refusal stop) (merge base stop)
          (nil? stop) (assoc base :refusal [:missing-argument :preference])
          missing (assoc base :refusal missing)
          :else
          (let [labels (separate-mixed (mapv (partial label menu inputs) (range) pairs))
                classes (mapv #(merge % (evaluate (:preference inputs) (:label %) (:chance %)))
                              (classes labels))
                rows (expand-scores labels classes)
                cause (some fault rows)]
            (cond-> (assoc base :stop-g (:interval stop) :stop-value (:value stop)
                           :rows rows :classes classes
                           :outside-lean-record {:lumped-work (lumped-work menu pairs classes)})
              cause (assoc :refusal cause))))))))

(defn- share
  "SelectionLumped.share, lumpedMass and classMass. The engine normalizes
   size × weight over Z, including ineligible classes. Divide its certified
   class total by size to recover the individual weight/Z."
  [{:keys [mass size] :as class}]
  (assoc class :member-mass (real/scale-interval (/ 1 size) mass)))

(def build-reasons
  "Executable limits outside SelectionLumped.run."
  {:class-limit "a limit of the build, not a Lean refusal"
   :uncertified-class-action "the Lean decides this case; the build refuses because the engine cannot certify an action"
   :unseparated "The certified intervals do not establish an order."
   :trial "The engine refused the trial."})

(defn build-ending?
  "A build ending cannot satisfy SelectionLumped.sameRun."
  [result]
  (contains? build-reasons (first (:refusal result))))

(defn build-check
  "Replay an executable refusal without certifying a Lean result."
  [expected stored]
  (let [same? (= expected stored)]
    {:valid? false :build-ending? true :reproduced? same?
     :failures (if same? #{} #{:build-ending})}))

(defn- eligible-classes
  "WholeClickUnnamed.priority and comparison. A class has one score,
   so its first member suffices for the strict stop comparison."
  [rows classes inputs]
  (let [flags (mapv #(choice/eligible (rows (first (:members %))) inputs) classes)]
    (or (first (filter :refusal flags))
        (let [active (keep-indexed (fn [i flag] (when (true? flag) (classes i))) flags)]
          {:active active
           :eligible (into #{} (mapcat :members) active)
           :priority? (choice/priority? (map #(rows (first (:members %))) active))}))))

(defn weights
  "WholeClickUnnamed.weights. The engine receives class totals, including
   the stopped named classes. A zero weight leaves the actual size intact."
  [rows classes priority?]
  (mapv (fn [{:keys [size members]}]
          (* size (choice/weight priority? (rows (first members)))))
        classes))

(defn- selection
  "WholeClickUnnamed.priority for the class trial."
  [rows classes stop-value inputs]
  (when (some unnamed-row? rows)
    (eligible-classes rows classes (assoc inputs :stop-g stop-value))))

(defn intended-settings
  "The SelectionLumped class trial settings from fresh classes and inputs."
  [result inputs]
  {:pre [(map? result) (map? inputs) (vector? (:classes result)) (vector? (:rows result))]}
  (let [rows (:rows result)
        classes (:classes result)
        active (selection rows classes (:stop-value result) inputs)
        habit (weights rows classes (:priority? active))]
    (choice/intended-settings classes (assoc inputs :habit habit))))

(defn class-trial
  "SelectionLumped.weight and Z via SelectionCascadeTrial.taskMass.
   One policy per class, weighted by the sum of its members. An unresolved
   overlap without an exact tie cannot certify the active step's action."
  [{:keys [classes rows refusal] :as prepared} {:keys [class-limit] :as inputs}]
  (cond
    (or refusal (empty? classes)) prepared
    (and class-limit (> (count classes) class-limit))
    (assoc prepared :refusal [:class-limit (count classes) class-limit]
           :build-ending? true :reason (:class-limit build-reasons))
    :else
    (let [selection (selection rows classes (:stop-value prepared) inputs)
          habit (weights rows classes (:priority? selection))
          trial (if (:refusal selection) selection (choice/trial classes (assoc inputs :habit habit)))]
      (if-let [cause (:refusal trial)]
        (let [refusal (if (= [:unseparated :mass] (take 2 cause))
                        [:uncertified-class-action (last cause)]
                        cause)]
          (assoc prepared :refusal refusal :build-ending? true
                 :reason (build-reasons (first refusal))))
        (let [scored (mapv (fn [class entry] (share (assoc class :mass (:mass entry))))
                           classes (:rows trial))]
          (assoc prepared :classes scored :rows (expand-scores rows scored)
                 :trial (:record trial) :certificate (:certificate trial)))))))

(defn- minimum
  "SelectionLumped.sameTerms and prefers. Only classes whose lower bound
   reaches the smallest upper bound can win. Equal terms prove a tie.
   Lean has no interval refusal."
  [active]
  (let [ceiling (apply min (map #(get-in % [:g :hi]) active))
        possible (filterv #(<= (get-in % [:g :lo]) ceiling) active)
        first-class (first possible)]
    (if-let [other (first (remove #(= (select-keys first-class [:law :novelty])
                                      (select-keys % [:law :novelty]))
                                  possible))]
      {:refusal [:unseparated :g [(:index first-class) (:index other)]]}
      {:winners (set (map :key possible))})))

(defn choose
  "WholeClickUnnamed.outcome, namedWins, unnamedWins and noUnnamed.
   Positive member weights are equal. Minimize G within eligible support,
   retaining all eligible indices. Twins share a target and its namedness."
  [field rows classes inputs]
  (let [{:keys [active eligible priority? refusal]} (eligible-classes rows classes inputs)]
    (cond
      (empty? rows) (if (empty? field) {:outcome :abstain-empty-field}
                        {:refusal [:empty-menu]})
      refusal {:refusal refusal}
      (empty? active) {:outcome :stop-epoch :eligible #{} :tied #{}}
      :else
      (let [supported (filter #(pos? (choice/weight priority? (rows (first (:members %))))) active)
            {:keys [winners refusal]} (minimum supported)]
        (if refusal
          {:refusal refusal :eligible eligible}
          (let [tied (into #{} (comp (filter #(winners (:key %))) (map choice/alternative)) rows)]
            (if-let [[key used] (choice/draw-at tied (:draw inputs))]
              {:outcome :chosen :alternative key :indices (choice/group rows key)
               :eligible eligible :tied tied :used used}
              {:refusal [:draw] :eligible eligible :tied tied})))))))

(defn- engine-diagnostic
  "Copy the engine's recorded class index only after the decision."
  [result]
  (if-let [trial (:trial result)]
    (assoc result :largest-class-total-not-the-layer-1-choice (get-in trial [:step 0 :action]))
    result))

(defn finish
  "SelectionLumped.choose with the unit 18 receipt."
  [menu inputs {:keys [rows classes stop-value refusal work budget] :as result}]
  (let [decision (when-not refusal
                   (choose (:field menu) rows classes (assoc inputs :stop-g stop-value)))
        result (merge result decision)
        reason (build-reasons (first (:refusal result)))]
    (engine-diagnostic
     (cond-> (assoc result :unseparated (if (= :unseparated (first (:refusal result))) 1 0))
       reason (assoc :build-ending? true :reason reason)
       (not (:refusal result)) (assoc :receipt [work budget])))))

(defn run
  "SelectionLumped.run and sameRun. Apply unit 18's budget before the
   computed stop. WholeClickUnnamed supplies the habit from eligibility.
   The optional :class-limit argument is a limit of the build, not a Lean refusal."
  [menu inputs budget]
  (finish menu inputs (class-trial (prepare menu inputs budget) inputs)))

(def ^:private tolerance 1/1000000000)

(defn- meets? [a b]
  (cond
    (nil? a) (nil? b)
    (= a {:lo 0 :hi 0}) (= a b)
    :else (record/meets? a b tolerance)))

(defn- intervals-match? [expected stored fields]
  (and (= (count expected) (count stored))
       (every? true? (map (fn [a b] (every? #(meets? (a %) (b %)) fields))
                          expected stored))))

(defn check
  "SelectionLumped.scoredBy, lumpedMass, classMass and lumpedDecision.
   Rebuild from the inputs, validate the stored trial, and name each
   discrepancy. The engine certifies class totals, not the member choice."
  [menu inputs budget stored]
  (let [expected (run menu inputs budget)
        classes (:classes expected)
        saved (:classes stored)
        rows (:rows expected)
        members (:rows stored)
        trial (:trial stored)
        decision [:outcome :alternative :indices :eligible :tied :used :refusal]
        failures
        (cond-> #{}
          (not= (mapv :key classes) (mapv :key saved)) (conj :keys)
          (not= (mapv #(select-keys % [:index :members]) classes)
                (mapv #(select-keys % [:index :members]) saved)) (conj :membership)
          (not= (mapv :size classes) (mapv :size saved)) (conj :size)
          (not= (mapv #(dissoc % :mass :g :risk) rows)
                (mapv #(dissoc % :mass :g :risk) members)) (conj :members)
          (not= (mapv #(dissoc % :g :risk :mass :member-mass) classes)
                (mapv #(dissoc % :g :risk :mass :member-mass) saved)) (conj :terms)
          (not (and (intervals-match? classes saved [:risk :g])
                    (intervals-match? rows members [:risk :g])
                    (meets? (:stop-g expected) (:stop-g stored)))) (conj :scores)
          (not (and (intervals-match? classes saved [:mass :member-mass])
                    (intervals-match? rows members [:mass]))) (conj :masses)
          (not= (mapv :value (get-in expected [:trial :step 0 :E]))
                (mapv :value (get-in trial [:step 0 :E]))) (conj :weights)
          (not= (select-keys expected decision) (select-keys stored decision)) (conj :choice)
          (not= (select-keys expected [:pairs :work :budget :receipt :outside-lean-record
                                       :stop-value :lean-record? :unseparated])
                (select-keys stored [:pairs :work :budget :receipt :outside-lean-record
                                     :stop-value :lean-record? :unseparated])) (conj :receipt)
          (not (and (= (select-keys expected [:largest-class-total-not-the-layer-1-choice])
                       (select-keys stored [:largest-class-total-not-the-layer-1-choice]))
                    (or (nil? trial)
                        (and (:trial expected) (map? trial)
                             (= :valid (:run (engine/check-record trial (intended-settings expected inputs))))))
                    (= (:trial expected) trial)
                    (= (:certificate expected) (:certificate stored))))
          (conj :certificate))]
    (if (or (build-ending? expected) (build-ending? stored))
      (build-check expected stored)
      {:valid? (empty? failures) :failures failures})))
