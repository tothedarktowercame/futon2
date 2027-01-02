(ns futon2.aif.wm.plan-steps
  "The planner's first decision, as recorded. The page is outside Lean.
   Read the saved columns in order. Only the display groups, counts, sorts
   and rounds. In particular, it does not rerun a trial or settle a tie."
  (:require [clojure.string :as str]
            [futon2.aif.wm.click-ending :as ending]
            [futon2.aif.wm.click-steps :as page]))

(defn decision-result [result]
  ;; decision.edn keeps the inner decision and the action of an actual move.
  (if (and (not (:kind result)) (:action result) (get-in result [:decision :plan]))
    (assoc result :kind :act)
    result))

(defn step [part title lean values lines absent]
  (let [missing (vec (distinct (concat absent (filter #(nil? (get values %)) (keys values)))))
        text (str/join "\n" (remove nil? lines))]
    (cond-> {:layer 2 :part part :title title :lean lean :values values :text text}
      (seq missing) (assoc :absent missing))))

(defn number [x]
  (or (page/number-text x) "not in the record"))

(defn counted [n noun]
  (str n " " noun (when (not= 1 n) "s")))

(defn action-text [action]
  (let [[kind row detail] (when (vector? action) action)]
    (case kind
      :fit-row (str "ask for a pattern that fits “" row "”")
      :type-hole (str "judge the statement for “" row "” from pattern “" (first detail) "”")
      :ask-split (str "get a division of the hole “" (or row "not in the record") "” into parts")
      :split-by (str "judge the division “" (or detail "not in the record") "” of the hole “"
                     (or row "not in the record") "”")
      :write-pattern (str "write a pattern for “" row "”")
      :attempt-fill (str "do the work for “" row "”")
      (case action
        :hand-over "hand over"
        :stop "stop"
        "not in the record"))))

(defn- split-entry? [entry]
  (#{:question :split} (:kind entry)))

(defn- move-text [entries [kind i]]
  (case kind
    :hand-over "hand over"
    :add-square (let [{:keys [kind row pattern proposal]} (get entries i)]
                  (case kind
                    :request (action-text [:fit-row row])
                    :fit (action-text [:type-hole row pattern])
                    :question (action-text [:ask-split row])
                    :split (action-text [:split-by row (:name proposal)])
                    (str "piece " (inc i) " (its name is not in the record)")))
    "not in the record"))

(defn- plan-text [entries {:keys [plan]}]
  ;; A handover ends the plan. The remaining places repeat it.
  (str/join ", then " (map #(move-text entries %) (dedupe plan))))

(defn- fact-text [x]
  ;; A fact may be a quoted passage with line breaks of its own.
  (str "“" (if (keyword? x) (page/words x) (str/replace (str/trim (str x)) #"\s+" " ")) "”"))

(defn- facts [xs]
  (cond
    (nil? xs) "not in the record"
    (empty? xs) "no facts"
    (< 3 (count xs)) (str (count xs) " facts")
    :else (str/join ", " (map fact-text (sort-by pr-str xs)))))

(defn- partial-text [{:keys [squares joinings phase last]} entries]
  (str (case phase
         :building "The plan is still being built."
         :just-handed "The plan has just been handed over."
         :done "The plan has ended."
         "The stage is not in the record.")
       (if (and (empty? squares) (empty? joinings))
         " No pieces have been added."
         (str " Pieces added: "
              (str/join ", " (map #(move-text entries [:add-square %]) (sort squares)))
              (when (seq joinings) (str ". Links added: " (count joinings))) "."))
       (when (some? last) (str " Last added: " (move-text entries [:add-square last]) "."))))

(defn- situation [names i entries]
  (if-let [{:keys [start finish partial adequacy]} (get names i)]
    ;; SituatedMissionTrial.startsAt. Before any move the two sets are equal.
    (str (if (= start finish)
           (str "The mission holds " (facts start) ". ")
           (str "The mission starts with " (facts start) " and would end with " (facts finish) ". "))
         (partial-text partial entries)
         (when (some? (:last partial))
           (if (split-entry? (get entries (:last partial)))
             (str " The last piece is marked " (case adequacy
                                                true "adequate."
                                                false "inadequate."
                                                "with a value not in the record."))
             (str " The last statement is " (if adequacy "adequate." "inadequate.")))))
    (str "Situation " (inc i) " has no name in the record.")))

(defn- row-text [split-rows {:keys [hole belief]}]
  (str "“" (:id hole) "” "
       (case (get-in hole [:typing :kind])
         :untyped (if (contains? split-rows (:id hole))
                    "has no accepted statement. An earlier statement was refused."
                    "has no statement.")
         :typed "has a statement."
         :filled "has a statement and finished work that still awaits credit."
         "has no recorded statement status.")
       " Saved chance that its work succeeds: " (number belief) "."))

(defn open-rows [mission held]
  ;; Group the recorded rows by the facts visible in the starting situation.
  ;; A row with all its wanted facts already visible needs no further work.
  (filter (fn [{:keys [scope hole]}]
            (let [wanted (get-in mission [:want-of (:id hole)])]
              (and (= :in-scope scope)
                   (or (empty? wanted) (some #(not (contains? held %)) wanted)))))
          (:rows mission)))

(defn- start-step [saved {:keys [state-names entries]} {:keys [D]}]
  (let [i (when D (first (keep-indexed #(when (= 1 %2) %1) D)))
        held (:start (get state-names i))
        rows (when held (open-rows (:mission saved) held))
        split-rows (into #{} (map :row) (filter split-entry? entries))]
    (step :belief "What the planner starts with" "SituatedSmallState.initial"
          {:saved saved :D D :state-names state-names :entries entries}
          (concat [(if (and saved held)
                     (str "The mission has " (counted (count rows) "open hole") ".")
                     "The open holes cannot be identified from this record.")]
                  (map (partial row-text split-rows) rows)
                  [(if i
                     (str "The planner is certain of one situation. " (situation state-names i entries))
                     "The starting belief is not in the record.")])
          (when (some #(nil? (:belief %)) rows) [:belief]))))

(defn- observation-step [{:keys [observation-names entries]} {:keys [obs]}]
  (let [[{:keys [snapshot fit review]} verdict] (get observation-names obs)
        [held partial] snapshot]
    (step :observation "What the planner saw" "SituatedSmallState.seen"
          {:obs obs :observation-names observation-names :entries entries}
          [(cond
             snapshot (str (if (empty? held) "No facts were held yet. " (str "The facts held were " (facts held) ". "))
                           (partial-text partial entries)
                           (when (or fit review verdict)
                             (str " The answers were " (str/join ", " (map page/words
                                                                      (remove nil? [fit review verdict]))) "."))
                           (when-not (or fit review verdict) " No judgment was due."))
             obs (str "Observation " (inc obs) " has no name in the record.")
             :else "The observation is not in the record.")] nil)))

(defn- belief-step [{:keys [state-names entries]} {:keys [D belief]}]
  (step :belief "What the planner believes now" "StepRecord.belief"
        {:D D :belief belief :state-names state-names :entries entries}
        [(cond
           (or (nil? D) (empty? belief)) "The change in belief is not in the record."
           (every? #(= D %) belief) "The observation left the starting belief unchanged for every plan."
           :else (str/join "\n" (for [[i distribution] (map-indexed vector belief)
                                      [j chance] (map-indexed vector distribution) :when (pos? chance)]
                                  (str "Plan " (inc i) ", chance " (number chance) ". "
                                       (situation state-names j entries)))))] nil))

(defn- group-text [wanted [weight outcomes]]
  (let [one? (= 1 (count outcomes))
        visible (map (comp first :snapshot first) outcomes)
        ;; A fact may be false, which the set itself would not count.
        counts (distinct (map (fn [held] (count (filter #(contains? wanted %) held))) visible))]
    (str "Weight " (number weight) " for " (when-not one? "each of ") (counted (count outcomes) "outcome") ". "
         (cond
           (some nil? visible) "The outcome names are not in the record."
           (empty? wanted) "The wanted facts are not in the record."
           (= [0] counts) (if one? "It shows no wanted fact." "None shows a wanted fact.")
           (= 1 (count counts)) (str (if one? "It shows " "Each shows ") (counted (first counts) "wanted fact") ".")
           :else "They show different numbers of wanted facts."))))

(defn- preference-step [saved {:keys [observation-names price retained-mass]} {:keys [C]}]
  (let [mission (:mission saved)
        wanted (into #{} (mapcat #(get-in mission [:want-of (get-in % [:hole :id])]))
                     (filter #(= :in-scope (:scope %)) (:rows mission)))
        weights (first C)
        groups (group-by first (map-indexed #(vector %2 (get observation-names %1)) weights))]
    (step :preference "What the planner prefers" "StepRecord.C"
          {:saved saved :C C :observation-names observation-names :price price :retained-mass retained-mass}
          (concat ["This provisional preference is about how the mission ends."
                   "It gives more weight to outcomes that show more of the wanted facts."
                   (str "On the full scale, which covers every outcome that could be written down, "
                        "one outcome showing the facts held now has weight "
                        (if (ratio? price) (str price) (number price)) ".")
                   (str "The plans below can only lead to some of those outcomes. Together these carry " (number retained-mass)
                        " of the full weight. The planner scores on them alone, with their weights scaled to add up to 1.")
                   "On that kept scale the weights are:"]
                  (if (seq groups)
                    (map (fn [[w pairs]] (group-text wanted [w (map second pairs)]))
                         (sort-by first > groups))
                    ["The weights are not in the record."]))
          (when (empty? weights) [:C]))))

(defn common-weights [label plans weights]
  (cond
    (or (empty? weights) (some nil? weights) (not= (count weights) (count plans)))
    (str label " is not in the record for every plan.")
    (apply = weights) (str label " is " (number (first weights)) " for every plan.")
    :else (str/join "\n" (map-indexed #(str "Plan " (inc %1) ". " label " is " (number %2) ".") weights))))

(def shown-plans 5)

(defn- split-lines [menu entries adequacy]
  (let [extra (filter #(and (vector? %) (#{:ask-split :split-by} (first %))) menu)]
    (concat
     (when (seq extra)
       [(str "The planner also considered " (if (= 1 (count extra)) "this move: " "these moves: ")
             (str/join "; " (map action-text extra)) ".")
        "A piece stands for one move in the plan. The facts listed for it are what the hole wants."])
     (for [entry entries :when (split-entry? entry)]
       (str "For “" (or (:row entry) "not in the record") "” the listed facts are " (facts (:yield entry)) "."))
     (when adequacy
       [(str "Before review, the chance that a proposed division is adequate is "
             (number (:value adequacy)) "."
             (when (:provisional? adequacy) " This is a provisional setting."))]))))

(defn- policies-step [{:keys [plans entries horizon left-out]} {:keys [E]}
                      {:keys [menu proposal-adequacy]}]
  (let [weights (mapv :value E)]
    (step :policies "Which plans were compared" "SituatedAllowedRecord.checkList"
          (cond-> {:plans plans :entries entries :horizon horizon :left-out left-out :E E}
            (some split-entry? entries) (assoc :menu menu)
            proposal-adequacy (assoc :proposal-adequacy proposal-adequacy))
          (concat [(if horizon (str "The planner looked " (counted horizon "move") " ahead.")
                       "The number of moves ahead is not in the record.")
                   (if left-out (str "It left out " (counted left-out "sequence") ".")
                       "The number left out is not in the record.")
                   "A plan may add only distinct usable pieces. It must end by handing over."
                   (when (some split-entry? entries)
                     "It cannot add two pieces for the same hole or two that give the same facts.")
                   "After handing over, the plan stays there for the remaining moves."
                   (common-weights "The habit weight before looking at the evidence" plans weights)]
                  (split-lines menu entries proposal-adequacy)
                  (cond
                    (empty? plans) ["The plans are not in the record."]
                    ;; Several holes give hundreds of plans. The score step
                    ;; describes the same few in full.
                    (< shown-plans (count plans))
                    [(str "It compared " (count plans) " plans. The next step describes the "
                          shown-plans " with the lowest G.")]
                    :else (map-indexed #(str "Plan " (inc %1) ". " (plan-text entries %2) ".") plans)))
          (concat (when (or (empty? E) (some nil? weights)) [:E])
                  (when (and proposal-adequacy (nil? (:value proposal-adequacy))) [:proposal-adequacy])
                  (when (some #(and (= :split (:kind %)) (nil? (get-in % [:proposal :name]))) entries)
                    [:division-name])
                  (when (some #(and (split-entry? %) (nil? (:row %))) entries) [:row])
                  (when (some #(and (split-entry? %) (nil? (:yield %))) entries) [:yield])))))

(defn- score-line [entries {:keys [plans G risk ambiguity novelty]} i]
  (let [{:keys [full-g] :as plan} (get plans i)]
    (str "Plan " (inc i) ". " (plan-text entries plan) ". "
         "Risk " (number (:value (get risk i))) ", ambiguity " (number (:value (get ambiguity i)))
         ", novelty " (number (:value (get novelty i))) ". "
         "G " (number (get G i)) " on the kept scale, " (number full-g) " on the full scale.")))

(defn- score-step [{:keys [plans entries]} {:keys [G risk ambiguity novelty F]}]
  (let [values {:plans plans :entries entries :G G :risk risk :ambiguity ambiguity :novelty novelty :F F}
        order (sort-by #(vector (nil? (get G %)) (get G %)) (range (count plans)))
        shown (take shown-plans order)
        omitted (count (drop shown-plans order))
        missing (for [k [:G :risk :ambiguity :novelty :F]
                      :let [column (get values k)]
                      :when (or (not= (count column) (count plans))
                                (some nil? (if (= k :G) column (map :value column))))]
                  k)]
    (step :g "How the plans scored" "StepRecord.GValid.sum_eq" values
          (concat ["Risk measures how far the expected outcomes are from the preferred ones."
                   "Ambiguity measures how uncertain the observation would be even if the situation were known."
                   "Novelty gives credit for expected new information."
                   "G is risk plus ambiguity less novelty. Lower is better."
                   "The full scale adds the same amount to every G, so the order of the plans is the same on both."
                   (common-weights "Free energy F (the cost of explaining what was seen)" plans (map :value F))]
                  (map #(score-line entries values %) shown)
                  [(when (pos? omitted) (str "Scores for " (counted omitted "other plan") " are left off this page."))
                   (when (seq missing) "Some scores are not in the record.")])
          (concat missing (when (some #(nil? (:full-g %)) plans) [:full-g])))))

(defn- first-weights [entries masses]
  (if (seq masses)
    (map-indexed (fn [i mass]
                   (let [move (if (= i (count entries)) [:hand-over] [:add-square i])]
                     (str "Weight " (number mass) " to " (move-text entries move) ".")))
                 masses)
    ["The weights of the first moves are not in the record."]))

;; SplitEntry.active at 6c69a2b116: a division a note has ended is history.
(defn- not-ended? [entry]
  (not (true? (get entry :ended))))

(defn- division-left? [splits]
  (boolean (some not-ended? splits)))

(defn- choice-step [action {:keys [plan selected]} {:keys [engine-action beta0 beta]}]
  (let [{:keys [entries tied tie-order]} plan
        masses (:masses engine-action)
        chosen (when (and selected (:selected plan) action) (first tied))
        handed? (= :hand-over chosen)]
    (step :choice "What the planner chose" "SituatedNextMove.ordered, handOver"
          (cond-> {:entries entries :selected (:selected plan) :tied tied :engine-action engine-action
                 :beta0 beta0 :beta beta :action action}
            (< 1 (count tied)) (assoc :tie-order tie-order))
          (concat ["Temperature controls how strongly the scores separate the plans."
                   (str "It was " (number beta0) " before the choice and " (number beta) " after it.")
                   "The record does not give gamma, the precision of the choice."
                   "Each first move gets the weight of the plans that start with it."]
                  (first-weights entries masses)
                  [(when (< 1 (count tied))
                     (str "Tied: " (str/join "; " (map action-text tied)) ". "
                          (if (= :listed-order tie-order)
                            "The first in listed order wins." "The tie rule is not in the record.")))
                   (if chosen
                     (str "The planner chose to " (action-text chosen) ".")
                     "The move chosen is not in the record.")
                   (when handed?
                     "The next layer compares doing the work with stopping.")
                   (when (and handed? (division-left? (get-in plan [:saved :splits]))
                              (vector? action) (= :attempt-fill (first action)))
                     (str "The next layer chose to " (action-text action) "."))
                   (when (and handed? (vector? action) (= :write-pattern (first action)))
                     (str "There was no work to take up. The next move is to " (action-text action) "."))])
          (concat [:gamma]
                  (when (nil? selected) [:selected])
                  (when (empty? masses) [:masses])
                  (when (and (< 1 (count tied)) (nil? tie-order)) [:tie-order])))))

(defn- reason-text [current-hash cause]
  (case cause
    :no-judged-list (str "a pattern was refused for leaving something out, and a split needs a "
                         "current judged list of conditions, which there is not")
    :operator "you must act"
    :not-better "trying again scores worse than stopping"
    :nothing-to-ask "there is nothing to ask"
    (case (first cause)
      :waiting (str "it waits for “" (second cause) "”")
      :no-answer (ending/decline-cause current-hash cause)
      "the reason is not in the record")))

(defn- return-step [reasons view saved]
  ;; A bare planner result has no view. LifecycleClick.refresh brings
  ;; untyped rows up to date, while a typed row can keep an old reading.
  (let [readings (into {} (for [{:keys [hole]} (get-in saved [:mission :rows])
                                :when (= :untyped (get-in hole [:typing :kind]))]
                            [(:id hole) (get-in hole [:place :reading :content-sha256])]))]
    (step :choice "Why the mission comes back to you" "SituatedMove.why"
          {:reasons reasons}
          (if (seq reasons)
            (for [[row causes] reasons
                  :let [hash (or (:text-hash view) (get readings row))]]
              (str "“" row "”: " (str/join "; " (map (partial reason-text hash) causes)) "."))
            ["The reasons are not in the record."]) nil)))

(defn- trial-steps [{:keys [action decision kind reasons view writer-judged]}]
  (let [{:keys [saved plan]} decision
        record (get-in plan [:record :step 0])
        last-entry (peek (:trail saved))
        rejected? (and (= :rejected (first last-entry)) (#{:copy :writer-judged} (nth last-entry 2 nil)))]
    (cond-> [(start-step saved plan record)
             (observation-step plan record)
             (belief-step plan record)
             (preference-step saved plan record)
             (policies-step plan record decision)
             (score-step plan record)
             (choice-step (if (= kind :returned) (:selected decision) action) decision record)
             (step :update "What has been learned" "SituatedSmallState.initial"
                   (cond-> {:step (:step record)}
                     rejected? (assoc :previous-entry last-entry)
                     writer-judged (assoc :writer-judged writer-judged))
                   [(when rejected? (ending/entry-text saved saved last-entry))
                    (cond
                      writer-judged (ending/writer-judged-text writer-judged)
                      (= kind :returned) "Nothing has been learned from this choice. No seat is asked."
                      :else "Nothing has been learned from this choice yet. Only a seat’s answer can change what the mission has saved.")] nil)]
      (= kind :returned) (conj (return-step reasons view saved)))))

(defn- ending-step [{:keys [kind row key refusal]}]
  (step :choice "Why there was no plan" "SituatedMove.Result"
        (case kind
          :held-already {:kind kind}
          :missing-pattern {:kind kind :row row :key key}
          {:refusal refusal})
        [(case kind
           :held-already "Everything the mission asks for is already held. No move is needed."
           :missing-pattern (str "The hole “" row "” has an accepted fit for pattern “" (first key)
                                 "”. The full pattern was not kept, so the planner stopped.")
           (if refusal "The calculation failed. The planner could not choose a move."
               "The decision is not in the record."))]
        nil))

(defn steps
  "Read a plan-move result or the decision and action saved for a move."
  [result]
  (let [result (decision-result result)
        parts (if (#{:act :returned} (:kind result))
                (trial-steps result)
                [(ending-step result)])]
    (mapv #(assoc %1 :n %2) parts (iterate inc 1))))
