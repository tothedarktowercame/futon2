(ns futon2.aif.wm.click-steps
  "Read layer 1 of a SelectionRunRecord without rerunning the inference.
   Only the prose shortens lists and rounds numbers. A missing reading is
   recorded as absent, never inferred from another part of the run."
  (:require [clojure.set :as set]
            [clojure.string :as str]
            [futon2.aif.wm.mission-choice :as mission-choice])
  (:import [java.util Locale]))

(defn- decimal [x]
  (when (number? x)
    (String/format Locale/ROOT "%.4f" (object-array [(double x)]))))

(defn- number-text [x]
  (if (map? x)
    (let [lo (decimal (:lo x)) hi (decimal (:hi x))]
      (if (= lo hi) lo (str lo " to " hi)))
    (decimal x)))

(defn- words [k]
  (str/replace (name k) "-" " "))

(defn- step [part title lean values text absent]
  (cond-> {:layer 1 :part part :title title :lean lean :values values :text text}
    (seq absent) (assoc :absent absent)))

(defn- setting [run key]
  (get-in run [:outside-lean-record :provisional key :value]))

(defn- mission-names [account]
  ;; SelectionMissionField.atTarget numbers the candidate ledger from one.
  (mapv #(get-in % [:row :id]) (filter #(= :candidate (:status %)) account)))

(defn- mission [names target]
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
    (= :none link) "no benefit named yet, starting belief"
    (= :set (first link)) (str/join ", " (second link))
    :else (second link)))

(defn- starting? [alternative]
  (contains? #{:prior :stored :set} (first (:reading alternative))))

(defn- belief [alternatives]
  (let [starting (filter starting? alternatives)
        shown (if (> (count alternatives) 5) (map second (lowest alternatives)) alternatives)
        lines (distinct (for [{:keys [link reading]} (filter starting? shown)]
                          (str (benefit-name link) " — " (decimal (second reading)))))]
    (step :belief "Starting beliefs" "SelectionMissionReading.readAt"
          {:readings (mapv #(select-keys % [:link :reading]) starting)}
          (str "The run starts with a belief about whether each benefit has reached working capability. "
               (when (and (some #(= :none (:link %)) starting)
                          (not-any? #(= :none (:link %)) shown))
                 "For an alternative with no benefit named yet, starting belief is the uniform prior. ")
               "The record keeps the starting probability only where no report changed it."
               (when (seq alternatives)
                 (str "\n" (count starting) " of " (count alternatives) " alternatives kept it."
                      (when (> (count alternatives) 5) " Showing only the five lowest by G.")
                      (if (seq lines)
                        (str "\nProbability of falling short of capability\n" (str/join "\n" lines))
                        "\nNone of these has a recorded starting probability."))))
          [:starting-belief-by-benefit])))

(defn- observation [run names alternatives]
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

(defn- reading-line [names {:keys [pair link reading]}]
  (let [[origin q] reading
        description (cond
                      (= :updated (first (when (vector? origin) origin)))
                      (str "after " (second origin) (if (= 1 (second origin)) " report" " reports"))
                      (= :none link) "uniform prior"
                      (= :prior origin) "starting belief retained"
                      (= :stored origin) "stored belief retained"
                      (= :set origin) "one starting belief for the set"
                      :else "no linked benefit")]
    (str (mission names (second pair)) " — " (when link (benefit-name link))
         " " (decimal q) " (" description ")")))

(defn- update-step [run names alternatives]
  (let [readings (mapv #(select-keys % [:pair :link :reading]) alternatives)
        scored (set (map #(mission names (second (:pair %))) alternatives))
        shown (if (> (count alternatives) 5) (map second (lowest alternatives)) alternatives)
        calibration (setting run :calibration)]
    (step :update "Beliefs after the reports" "SelectionExpandedExplanation.alternative"
          {:readings readings :calibration calibration}
          (str "The run uses reports of starts to update its beliefs. "
               "Each number gives the probability that the benefit is still below the level of a working capability.\n"
               "Provisional assumption — while a benefit is pending, a report says so with probability "
               (decimal calibration) ". A start counts as such a report.\n"
               (list-heading (count alternatives))
               (when-let [lines (seq (distinct (map (partial reading-line names) (filter :reading shown))))]
                 (str "\n" (str/join "\n" lines))))
          (cond-> [:full-beliefs]
            (some #(not (contains? scored (first %)))
                  (:contributors run)) (conj :beliefs-for-unscored-missions)
            (some #(nil? (:reading %)) readings) (conj :missing-readings)))))

(defn- preference [run stop]
  (let [pref (setting run :preference)
        temp (setting run :temperature)
        endings ["in focus" "related" "useful elsewhere" "stop" "not yet evaluated"]]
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
    :no-benefit-stated (str n " with no benefit named")
    :benefit-realised (str n " whose benefit is already reached")))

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

(defn- scores [names alternatives]
  (let [values (mapv #(select-keys % [:pair :risk :novelty :g]) alternatives)
        lines (for [[_ {:keys [pair risk novelty g]}] (lowest alternatives)]
                (str (label names pair) " — risk " (number-text risk)
                     ", novelty " (number-text novelty) ", G " (number-text g)))]
    (step :g "Expected free energy" "SelectionExpandedExplanation.components"
          {:scores values}
          (str "Risk measures how far the predicted endings are from the preferred mix. "
               "G is risk less the allowance for novelty. Lower is better.\n"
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
  (set/map-invert mission-choice/tags))

(defn- pattern-text [patterns]
  (str/join ", " (map (comp words pattern-names) patterns)))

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
        initial [(belief alternatives) (observation run names alternatives)]]
    (cond
      (= :over-budget (first (:refusal outcome)))
      (conj initial (preference run stop-g) (budget-ending record))

      (#{:missing :refused} (first (:refusal outcome)))
      (conj initial (update-step run names alternatives) (preference run stop-g)
            (policies record names alternatives)
            (-> (scores names alternatives)
                (assoc-in [:values :outcome] outcome)
                (update :text str "\n" (ending names outcome))))

      (empty? alternatives)
      (conj initial (preference run stop-g) (policies record names alternatives)
            (choice run names alternatives))

      :else
      (conj initial (update-step run names alternatives) (preference run stop-g)
            (policies record names alternatives) (scores names alternatives)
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
      (let [scored (scores names alternatives)
            preceding [(belief []) (observation run names alternatives)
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
