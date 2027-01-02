(ns futon2.aif.wm.click-steps
  "Read layer 1 of a SelectionRunRecord without rerunning the inference.
   Only the prose shortens lists and rounds numbers. A missing reading is
   recorded as absent, never inferred from another part of the run."
  (:require [clojure.string :as str])
  (:import [java.util Locale]))

(defn decimal [x]
  (when (number? x)
    (String/format Locale/ROOT "%.4f" (object-array [(double x)]))))

(defn number-text [x]
  (if (map? x)
    (let [lo (decimal (:lo x)) hi (decimal (:hi x))]
      (if (= lo hi) lo (str lo " to " hi)))
    (decimal x)))

(defn words [k]
  (str/replace (name k) "-" " "))

(defn- step [part title lean values text absent]
  (cond-> {:layer 1 :part part :title title :lean lean :values values :text text}
    (seq absent) (assoc :absent absent)))

(defn- setting [run key]
  (get-in run [:outside-lean-record :provisional key :value]))

(defn mission-names [account]
  ;; SelectionMissionField.atTarget numbers the candidate ledger from one.
  (mapv #(get-in % [:row :id]) (filter #(= :candidate (:status %)) account)))

(defn mission [names target]
  (or (get names (dec target)) (str "target " target)))

(defn- label [names [row target]]
  (str (mission names target) " (row " row ")"))

(defn- lowest [alternatives]
  ;; Sorting is for display only. Keep the original position for the mass.
  (->> alternatives
       (map-indexed vector)
       (filter #(number? (get-in % [1 :g :lo])))
       (sort-by #(get-in % [1 :g :lo]))
       (take 5)))

(defn- list-heading [total]
  (str total " alternatives" (when (> total 5) ", showing the five lowest by G") "."))

(defn- benefit-name [link]
  (cond
    (= :none link) "no benefit named yet"
    (= :set (first link)) (str/join ", " (second link))
    :else (second link)))

(defn- refused? [{:keys [start end]}]
  (or (:refusal start) (:refusal end)))

(defn- shown-missions
  "Match entries by mission id, so that one missing from the beliefs cannot
   put another mission's numbers on the page."
  [names beliefs outcome alternatives]
  (let [by-id (into {} (map (juxt :id identity)) beliefs)
        chosen (when (= :chosen (:outcome outcome)) (first (:alternative outcome)))
        targets (map (comp second :pair second) (lowest alternatives))
        scored (keep #(by-id (get names (dec %))) (remove nil? (cons chosen targets)))]
    ;; A refused reading has no numeric score and cannot appear in the five.
    (distinct (concat scored (filter refused? beliefs)))))

(defn- result-text [{:keys [kind value]}]
  ;; SelectionFeasibility.observation. An unknown kind must surface here.
  (case kind
    :fill (case value
            :passing-witness "work that passed"
            :recorded-mismatch "work that did not match")
    :not-done "a worker’s “not done”"
    :length-reached "a click that reached its length without getting the mission further"
    :skim (case value
            :passing-witness "a skim that found the mission can be worked"
            :recorded-mismatch "a skim that found the mission cannot be worked now")
    :return-without-attempt "a click that came back without attempting any work"))

(defn- results-text [readings]
  (let [n (count readings)]
    (cond
      (nil? readings) "the results behind it are not recorded"
      (zero? n) "no result yet"
      :else (str n (if (= n 1) " result counts — " " results count — ")
                 (str/join "; " (map result-text (take 3 readings)))
                 (when (> n 3) (str "; " (- n 3) " more"))))))

(defn- chance-text [{:keys [chance readings]}]
  (str (if (number? chance) (str "chance " (decimal chance)) "chance missing")
       " (" (results-text readings) ")"))

(defn- other-failures [feasibility shown]
  (let [visible (set (map :id shown))
        failed (->> feasibility
                    (remove #(contains? visible (:id %)))
                    (filter #(some (fn [r] (= :recorded-mismatch (:value r))) (:readings %)))
                    (sort-by :id))]
    (when (seq failed)
      (str "\nOther missions with a failed result and their chances — "
           (str/join ", " (for [{:keys [id chance]} (take 5 failed)]
                            (str id " (" (or (decimal chance) "chance missing") ")")))
           (when (> (count failed) 5) (str ", " (- (count failed) 5) " more")) "."))))

(defn- chance-summary [feasibility]
  (if (nil? feasibility)
    "\nThe chances of useful work are missing from this record."
    (let [fresh (some #(when (and (= [] (:readings %)) (number? (:chance %))) (:chance %))
                      feasibility)]
      (str "\nThe chance tells how likely a click is to get at least a useful part of the mission done."
           (when fresh (str " Without any result that counts it is " (decimal fresh) "."))
           (if (every? (comp some? :readings) feasibility)
             (str " Candidates with results that count — "
                  (count (filter (comp seq :readings) feasibility)) " of " (count feasibility) ".")
             " The record does not say how many candidates have results.")))))

(defn- start-line [common? by-id {:keys [id link start]}]
  (str id " — " (benefit-name link)
       (when-not common?
         (str " — " (if (:refusal start) "reading refused" (decimal (:q start)))))
       (when by-id (str " — " (chance-text (get by-id id))))))

(defn- belief [beliefs shown feasibility]
  (let [by-id (when feasibility (into {} (map (juxt :id identity)) feasibility))
        starts (map :start beliefs)
        q (:q (first starts))
        common? (and (number? q) (every? #(= q (:q %)) starts))]
    (step :belief "Starting beliefs" "SelectionMissionEvidence.readFor"
          (cond-> {:beliefs beliefs} feasibility (assoc :feasibility feasibility))
          (str (cond
                 (empty? beliefs) "No missions were considered."
                 common? (str (if (= 1 (count beliefs)) "One mission" (str "All " (count beliefs) " missions"))
                              " started with the same probability of falling short of working capability — "
                              (decimal q) ".")
                 :else "These are the starting probabilities of falling short of working capability.")
               (chance-summary feasibility)
               (when (seq shown)
                 (str "\nShown are the chosen mission, if there is one, and those with the lowest scores, each with the benefit it is for"
                      (when-not common? " and its probability of falling short")
                      (when feasibility " and its chance of useful work") ".\n"
                      (str/join "\n" (map (partial start-line common? by-id) shown))))
               (other-failures feasibility shown))
          (when (or (nil? feasibility)
                    (some #(not (number? (:chance %))) feasibility)
                    (some #(not (contains? by-id (:id %))) beliefs))
            [:feasibility]))))

(defn- report-count [reports]
  (str (count reports) (if (= 1 (count reports)) " report" " reports")))

(defn- record-time [at]
  (-> (str (java.time.Instant/ofEpochMilli at))
      (str/replace "T" " ")
      (str/replace "Z" " UTC")))

(defn- report-line [{:keys [id reports supplied-by]}]
  (str id " — " (report-count reports)
       (case (:kind supplied-by)
         :typing " from an accepted typing."
         :records (let [{:keys [state at]} (apply max-key :at (:records supplied-by))]
                    (str " from its own records. Latest entry — " (words state)
                         " on " (record-time at) "."))
         :none ". No matching record or accepted typing.")))

(defn- observation [run beliefs shown]
  (let [reported (filter (comp seq :reports) beliefs)
        sources (frequencies (map #(get-in % [:supplied-by :kind]) reported))
        quiet (count (filter #(and (= :records (get-in % [:supplied-by :kind]))
                                   (empty? (:reports %))) beliefs))]
    (step :observation "Reports of work started" "SelectionRunRecord.reports"
          (assoc (select-keys run [:contributors :unread-count :slice :ignored]) :beliefs beliefs)
          (str (count reported) " of " (count beliefs) " missions had a report. "
               (get sources :records 0) " from their own records and "
               (get sources :typing 0) " from an accepted typing.\n"
               quiet " had records but no report. " (:unread-count run) " records were not read."
               (when (seq shown) (str "\n" (str/join "\n" (map report-line shown)))))
          [])))

(defn- update-line [{:keys [id start end reports] :as entry}]
  (str id " — "
       (cond
         (refused? entry) "reading refused"
         (= :same end) (str (decimal (:q start)) " unchanged")
         :else (str (decimal (:q start)) " to " (decimal (:q end))
                    " after " (report-count reports)))))

(defn- update-step [run beliefs shown]
  (let [calibration (setting run :calibration)]
    (step :update "Beliefs after the reports" "SelectionMissionEvidence.readFor"
          {:beliefs beliefs :calibration calibration}
          (str "A report that work has started is a sign that the benefit is still pending, not yet reached.\n"
               "The run provisionally assumes that while a benefit is pending, the probability of a report of work started is "
               (decimal calibration) "."
               (when (seq shown) (str "\n" (str/join "\n" (map update-line shown)))))
          [])))

(defn- missing-beliefs [part title]
  (step part title "SelectionMissionEvidence.readFor" {}
        "This run has no recorded mission readings." [:beliefs]))

(defn- first-steps [run names alternatives outcome]
  (if-let [beliefs (get-in run [:outside-lean-record :beliefs])]
    (let [shown (shown-missions names beliefs outcome alternatives)]
      [(belief beliefs shown (get-in run [:outside-lean-record :feasibility]))
       (observation run beliefs shown)
       (update-step run beliefs shown)])
    [(missing-beliefs :belief "Starting beliefs")
     (missing-beliefs :observation "Reports of work started")
     (missing-beliefs :update "Beliefs after the reports")]))

(defn- build-observation [run names alternatives]
  (let [sources (:contributors run)
        unread (:unread-count run)
        by-id (into {} sources)
        shown (if (> (count sources) 5)
                (->> (lowest alternatives)
                     (map (fn [[_ {:keys [pair]}]] (mission names (second pair))))
                     distinct
                     (keep #(find by-id %)))
                sources)
        lines (for [[id reports] shown]
                (str id " — " (if (seq reports) (str/join ", " reports) "no current report")))]
    (step :observation "Reports of work started" "SelectionRunRecord.contributors"
          (select-keys run [:contributors :unread-count :slice :ignored])
          (str "For each mission the run uses its own latest matching record. "
               "Without a matching record, an adequate typing supplies one pending report.\n"
               (count sources) " missions checked. " unread " records were not read."
               (when (> (count sources) 5) "\nMissions among the five lowest scores:")
               (when (seq lines) (str "\n" (str/join "\n" lines))))
          [:individual-start-records])))

(defn- preference [run stop]
  (let [pref (setting run :preference)
        temp (setting run :temperature)
        ;; SelectionFeasibilityCore.nowhere weighs a click that got nowhere.
        ;; CTauClassPreference.stopTheLine has that place in the preference before it.
        fourth (if (get-in run [:outside-lean-record :provisional :feasibility]) "got nowhere" "stop")
        endings ["in focus" "related" "useful elsewhere" fourth "not yet evaluated"]]
    (step :preference "Preferred endings and stopping" "SelectionLiveInputs.stopOne"
          (cond-> {:preference pref :temperature temp} stop (assoc :stop-g stop))
          (str "The run compares predicted endings with the preferred mix. "
               "Temperature controls how strongly the scores separate the alternatives.\n"
               "Provisional preferences — "
               (str/join ", " (map #(str %1 " " (decimal %2)) endings pref))
               ".\nProvisional temperature " (decimal temp) "."
               (when stop (str " Stopping scores " (number-text stop) ".")))
          (when-not stop [:stop-g]))))

(defn- row-line [row]
  (str "Row " (:index row) " — " (str/join ", " (map words (:patterns row)))
       ". " (count (:survivors row)) " remain, " (count (:tied row)) " in first place."))

(defn- status-text [n status]
  (case status
    :delivered (str n " already delivered")
    :out-of-scope (str n " out of scope")
    :unpinned (str n " without a fixed version of the text")
    :waiting (str n " waiting on another mission")
    :no-benefit-stated (str n (if (= n 1)
                                " awaiting an analysis of its expected benefit"
                                " awaiting an analysis of their expected benefit"))
    :benefit-realised (str n " whose benefit is already reached")
    nil))

(defn- field-line [account]
  (let [totals (frequencies (map (fn [{:keys [status]}] (if (vector? status) (first status) status))
                                 account))]
    (str (count account) " missions on the list. " (:candidate totals 0) " can be considered."
         (when-let [others (seq (sort-by key (dissoc totals :candidate)))]
           (str " Left out — " (str/join ", " (for [[status n] others] (status-text n status))) ".")))))

(defn- policies [record names alternatives]
  (let [rows (:rows record)
        pairs (mapv :pair alternatives)
        shown (if (> (count rows) 5)
                (keep #(get rows %) (distinct (map (comp first :pair second) (lowest alternatives))))
                rows)]
    (step :policies "Patterns and alternatives" "SelectionExpandedExplanation.structural"
          {:rows rows :pairs pairs :missions names
           :account (mapv (fn [entry] [(get-in entry [:row :id]) (:status entry)]) (:account record))}
          (str (field-line (:account record)) "\n"
               "Each row applies its patterns to the field. Each mission in first place on that row becomes a separate alternative.\n"
               (count rows) " rows. " (count pairs) " alternatives."
               (when (seq shown) (str "\n" (str/join "\n" (map row-line shown))))
               (when (seq pairs)
                 (str "\n" (if (> (count pairs) 5) "Five lowest by G" "Alternatives") " — "
                      (str/join ", " (map #(label names (:pair (second %))) (lowest alternatives))))))
          [])))

(defn- scores [run names alternatives]
  (let [values (mapv #(select-keys % [:pair :risk :novelty :g]) alternatives)
        lines (for [[_ {:keys [pair risk novelty g]}] (lowest alternatives)]
                (str (label names pair) " — risk " (number-text risk)
                     ", novelty " (number-text novelty) ", G " (number-text g)))]
    (step :g "Expected free energy" "SelectionExpandedExplanation.components"
          {:scores values}
          (str "Risk measures how far the predicted endings are from the preferred mix. "
               "G is risk less the allowance for novelty. Lower is better.\n"
               (when (get-in run [:outside-lean-record :feasibility])
                 "The run gives the predicted endings the chance of useful work as their weight and puts the rest on getting nowhere.\n")
               (list-heading (count alternatives))
               (when (seq lines) (str "\n" (str/join "\n" lines))))
          (when (some #(nil? (:risk %)) values) [:unavailable-score-components]))))

(defn- draw-text [draw used]
  (cond
    (some? used) (str "The draw " (decimal used) " was used.")
    (some? draw) (str "The draw " (decimal draw) " was not used.")
    :else "No draw was supplied."))

(def ^:private pattern-names
  "SelectionDecision.tag, read backwards."
  {0 :only-what-can-start-now
   1 :prepare-the-ground
   2 :what-others-wait-on-first
   3 :find-out-before-building
   4 :serves-a-way})

(defn pattern-text [patterns]
  (str/join ", " (mapv (fn [pattern] (words (get pattern-names pattern))) patterns)))

(defn- ending [names {:keys [outcome alternative refusal]}]
  (case outcome
    :chosen (str "Chosen mission " (mission names (first alternative))
                 ", by these patterns — " (pattern-text (second alternative)) ".")
    :stop-epoch "The run stopped. No alternative beat stopping."
    :abstain-empty-field "The run ended with an empty field."
    (case (first refusal)
      :draw "The run ended without a choice. The tie needed a valid draw."
      :empty-menu "The run ended without an alternative to score."
      :missing "The run ended because a required belief was missing."
      :refused "The run ended because a score could not be calculated."
      (str "The run ended with a refusal. " (words (first refusal)) "."))))

(defn- choice [run names alternatives]
  (let [{:keys [comparison outcome]} (:record run)
        {:keys [masses eligible tied used]} comparison
        draw (setting run :draw)
        priority? (and (some #(= :none (:link %)) alternatives)
                       (some #(not= :none (:link (get alternatives %))) eligible))
        lines (for [[index {:keys [pair]}] (lowest alternatives)
                    :when (get masses index)]
                (str (label names pair) " — mass " (number-text (get masses index))
                     (if (contains? eligible index) ", beats stopping" ", does not beat stopping")))]
    (step :choice "The choice" "SelectionExpandedExplanation.compare"
          (cond-> {:outcome outcome}
            comparison (assoc :comparison comparison)
            (some? draw) (assoc :draw draw))
          (str (when comparison
                 (str (when priority?
                        "Missions naming a benefit go first because at least one beats stopping. The others get no mass.\n")
                      "Among alternatives with the same positive weight, mass falls as G rises. The greatest mass wins, if it beats stopping. A tie needs a draw.\n"))
               (when comparison
                 (str (count eligible) " of " (count alternatives) " beat stopping. "
                      (count tied) " in first place.\n"
                      (when (seq lines) (str (str/join "\n" lines) "\n"))
                      (when (> (count tied) 1)
                        (str "Tied alternatives — "
                             (str/join ", " (for [[target patterns] (take 5 (sort tied))]
                                              (str (mission names target) " ("
                                                   (pattern-text patterns) ")"))) ".\n"))
                      (draw-text draw used) "\n"))
               (ending names outcome))
          (cond-> []
            (nil? comparison) (conj :comparison)
            (nil? draw) (conj :draw)))))

(defn- early [run]
  (let [{:keys [stage why refusal context]} run]
    (case stage
      :reader
      [(step :observation "Reading the field" "SelectionRunRecord.Raw"
             {:refusal refusal}
             (str "The field could not be read. The run ended outside the Lean record. "
                  (words (first refusal)) ".") [])]

      :publication
      [(step :observation "Checking the mission list" "SelectionRunRecord.evidence"
             (select-keys run [:evidence :why])
             (str "The mission list failed its check. The run ended before reading any beliefs. "
                  (words (first why)) " — " (second why) ".") [])]

      :decoder
      (let [[benefit id time states] why]
        [(step :observation "Conflicting reports" "SelectionRunRecord.failure"
               {:why why :slice (:slice context) :ignored (:ignored context)}
               (str "The run ended before scoring. " id " gave conflicting reports for " benefit
                    " at the same time (" time "): " (str/join ", " (map words states)) ".")
               [:contributors :unread-count])])

      :stop
      [(step :preference "Stopping could not be scored" "SelectionLiveInputs.stopOne"
             (assoc (select-keys run [:support :profiles :original :added :budget :why])
                    :preference (setting run :preference))
             "The run ended before scoring alternatives. It could not give stopping a finite score under these preferences."
             [:stop-g])])))

(defn- budget-ending [record]
  (let [[_ work budget] (get-in record [:outcome :refusal])]
    (step :policies "Work limit" "SelectionExpandedExplanation.reached"
          (select-keys record [:support :profiles :original :added :budget :outcome])
          (str "The run ended before listing or scoring alternatives. The required work was "
               work ", above the provisional limit of " budget ".")
          [:rows :pairs])))

(defn- finished [run]
  (let [{:keys [account alternatives stop-g outcome] :as record} (:record run)
        names (mission-names account)
        [start reports updated] (first-steps run names alternatives outcome)
        initial [start reports]]
    (cond
      (= :over-budget (first (:refusal outcome)))
      (conj initial (preference run stop-g) (budget-ending record))

      (#{:missing :refused} (first (:refusal outcome)))
      (conj initial updated (preference run stop-g)
            (policies record names alternatives)
            (-> (scores run names alternatives)
                (assoc-in [:values :outcome] outcome)
                (update :text str "\n" (ending names outcome))))

      (empty? alternatives)
      (conj initial (preference run stop-g) (policies record names alternatives)
            (choice run names alternatives))

      :else
      (conj initial updated (preference run stop-g)
            (policies record names alternatives) (scores run names alternatives)
            (choice run names alternatives)))))

(defn- build-ending [run]
  (let [{:keys [result menu refusal reason]} run
        rows (:rows result)
        names (mission-names (get-in run [:context :account]))
        alternatives (mapv #(select-keys % [:pair :link :reading :q :risk :novelty :g]) rows)
        ending-text (str "The run ended outside the Lean record. "
                         (case (first refusal)
                           :class-limit (str "The build found " (second refusal)
                                             " groups of equal inputs. Its provisional limit is " (last refusal) ".")
                           :uncertified-class-action "The engine could not certify a choice between groups."
                           :unseparated "The score bounds overlap, so the build could not establish the order."
                           :trial "The engine refused the trial."
                           :missing-argument (str "Missing input — " (words (second refusal)) ".")
                           (or reason (words (first refusal)))))
        failure (select-keys run [:refusal :reason])]
    (if (seq rows)
      (let [scored (scores run names alternatives)
            preceding [(step :belief "Starting beliefs" "SelectionMissionReading.readAt"
                             {:readings []} "The build did not record starting beliefs."
                             [:starting-belief-by-benefit])
                       (build-observation run names alternatives)
                       (step :update "Beliefs after the reports" "SelectionLumped.label"
                             {:readings (mapv #(select-keys % [:pair :link :reading :q]) rows)}
                             "The build recorded the readings for the alternatives before the refusal."
                             [:beliefs-for-unscored-missions])
                       (preference run (:stop-g result))
                       (step :policies "Patterns and alternatives" "SelectionSurvivors.pairs"
                             {:rows (:policies menu) :pairs (:pairs result) :missions names}
                             (str (count (:policies menu)) " pattern rows gave " (count rows) " alternatives.")
                             [:survivors])]]
        (if (:trial result)
          (conj preceding scored
                (step :choice "Build refusal" "SelectionLumped.choose"
                      (merge failure (select-keys result [:eligible :tied])
                             {:masses (mapv :mass rows)})
                      ending-text [:winner]))
          (conj preceding (-> scored
                              (update :values merge failure)
                              (update :text str "\n" ending-text)))))
      [(step :policies "Build refusal" "SelectionLumped.prepare"
             (merge failure (select-keys result [:pairs :work :budget]))
             ending-text [:rows :scores])])))

(defn steps
  "Layer 1 steps in reading order, numbered from one. The run's own stage
   decides where the reading ends."
  [run]
  (let [parts (case (:stage run)
                :finished (finished run)
                (:reader :publication :decoder :stop) (early run)
                (build-ending run))]
    (mapv #(assoc %1 :n %2) parts (iterate inc 1))))

(defn page
  "Join an ordered list of steps into one page. No input or output effects."
  [steps]
  (str/join "\n\n" (for [{:keys [n layer title text]} steps]
                    (str "Layer " layer " · " n ". " title "\n" text))))

(defn- asked? [item]
  (true? (:asked? item)))

(defn- skim-answer-text [{:keys [mission reply before after note file]}]
  (str mission
       (cond
         file (str " was read. The saved answer was “" (if-let [answer (:answer reply)] (words answer) "missing") "”."
                   (when (:refusal note)
                     (str " The reading was refused (" (words (:refusal note)) ").")))
         reply " was asked about. Its save was not confirmed."
         :else " was asked about. No reading was saved for that question.")
       (if file
         (str " Its chance went from " (or before "missing") " to " (or after "missing") ".")
         (str " Its chance before the question was " (or before "missing") "."))))

(defn- skim-bid-text [{:keys [id price]}]
  (str id " (" (or (number-text price) "price missing") ")"))

(defn- leader-name [bid]
  (:id bid))

(defn- skim-scores [{:keys [note best by-rank leaders]}]
  ;; SelectionSkim.price and WholeClick.skimNote at 27417f110c.
  ;; The two conditional fields hold best scores, not mission chances.
  (str "Expected best score after asking " (or (number-text (:price note)) "missing")
       ", best score without asking " (or (number-text best) "missing") ". Lower is better."
       (when by-rank
         (str " The operator’s ranking decided among " (str/join ", " (mapv leader-name leaders))
              ", tied at the same price."))
       (when note
         (str " The best score with yes was " (or (number-text (:if-yes note)) "missing")
              " and with no " (or (number-text (:if-no note)) "missing")
              "."))))

(defn- skim-seats [{:keys [reply record file]}]
  (let [report (get-in record [:judge :request :answer :report])
        reader (or (:reader reply) (get-in record [:reader :agent-id])
                   (get-in record [:reader :request :to]))
        judge (or (:judge reply) (get-in record [:judge :agent-id])
                  (get-in record [:judge :request :to]))
        disagreement (:disagreed reply)]
    (str (when reader (str reader (if (or report reply) " answered." " was asked.")))
         (when judge (str " " judge (if reply " judged the answer." " was asked to judge.")))
         (when (or reply report)
           (str " Passage cited “" (or (:quote report) "missing") "”."
                " Reader’s words “" (or (:words reply) (:words report) "missing") "”."))
         (when disagreement
           (str " The reader answered “" (words (:answer disagreement))
                "”. The judge disagreed and said “" (:judge-words disagreement)
                "”. The frame therefore " (if file "kept" "gave")
                " the answer as “cannot tell”.")))))

(defn- skim-paragraph [item]
  (str (skim-answer-text item)
       (when-let [question (get-in item [:key 1 1])] (str " The question was “" question "”."))
       " " (skim-scores item) " " (skim-seats item)))

(defn- skim-lines [asked]
  (let [n (count asked)]
    (mapv (fn [i]
            (let [item (get asked i)]
              (if (or (< i 5) (= i (dec' n)))
                (skim-paragraph item)
                (skim-answer-text item))))
          (range n))))

(defn- skim-choice-text [choice]
  (or (:mission choice) (when (= :no-mission (:kind choice)) "no mission") "missing"))

(defn- no-choice-text [run]
  (let [outcome (get-in run [:record :outcome])
        reason (first (:refusal outcome))]
    (case reason
      :draw "the leading choices were tied"
      :over-budget "the choices exceeded the budget"
      :empty-menu "there was no alternative to score"
      (cond
        (= :stop-epoch (:outcome outcome)) "no mission beat stopping"
        (= :abstain-empty-field (:outcome outcome)) "the field was empty"
        reason (str "the choice was refused [" reason "]")
        :else "the reason is missing"))))

(defn- list-comparison [wide ordinary run]
  (when (and wide ordinary (not= (skim-choice-text wide) (skim-choice-text ordinary)))
    (str "With unnamed missions in the list, "
         (if (:mission wide) (str (:mission wide) " came first.") "no mission was chosen.")
         " Among the named missions "
         (if (:mission ordinary)
           (str (:mission ordinary) " came first, so " (:mission ordinary) " was chosen for work.")
           (str "no mission could be chosen because " (no-choice-text run) ".")))))

(defn- origin-text [skim]
  (let [origin (:origin skim)]
    (cond
      (not (contains? skim :origin)) "The source of the benefit is missing."
      (= :file origin) "The benefit came from the mission file."
      (nil? origin) "The benefit is a saved name with nothing to back it."
      (= :naming (get origin 0)) (str "The benefit came from a naming turn at trail entry " (get origin 1) ".")
      (= :operator (get origin 0)) (str "The benefit came from the operator’s answer at trail entry " (get origin 1) ".")
      (:reason origin) (str "The source of the benefit could not be read [" (:reason origin) "].")
      :else "The source of the benefit is missing.")))

(defn- work-score [run]
  (let [record (:record run)
        index (first (sort (get-in record [:outcome :indices])))]
    (str "The mission chosen for work scored "
         (or (number-text (get-in record [:alternatives index :g])) "missing") ".")))

(defn skim-opening
  "Read the recorded questions and the ordinary layer 1 decision. A missing
   value stays missing, including on an interrupted question."
  ([skim] (skim-opening skim nil))
  ([{:keys [questions tie wide ordinary] :as skim} run]
   (let [asked (filterv asked? questions)
         n (count asked)]
     (str/join "\n\n"
               (remove nil?
                       (concat [(str "Before choosing, the click asked " n
                                     (if (= 1 n) " question." " questions."))
                                (when (> n 6)
                                  (str (-' n 6) (if (= n 7) " question is" " questions are")
                                       " shown in brief."))]
                               (skim-lines asked)
                               [(when (seq tie)
                                  (str "These questions were equally good, so none was asked. The tied missions were "
                                       (str/join ", " (mapv skim-bid-text tie)) "."))
                                (list-comparison wide ordinary run)
                                (when (= :work (:kind ordinary)) (work-score run))
                                (when (= :work (:kind ordinary)) (origin-text skim))]))))))
