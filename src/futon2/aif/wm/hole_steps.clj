(ns futon2.aif.wm.hole-steps
  "Read the trial after a handover, without running it again. The page is
   outside Lean. The state and outcome names follow LifecycleTurnModel's
   fixed order. Only the display groups, counts, sorts and rounds."
  (:require [clojure.string :as str]
            [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-first-step :as first-step]
            [futon2.aif.wm.plan-steps :as plan]))

(defn- step [part title lean values lines absent]
  (assoc (plan/step part title lean values lines absent) :layer 3))

(defn- work-line [row open]
  (let [id (get-in row [:hole :id])
        ;; An offered attempt has no waiting need. Its needs that are
        ;; still open at the recorded start are the ones it assumes.
        assumed (when open (filter open (:needs row)))]
    (str "“" id "” has a saved chance of success of " (plan/number (:belief row)) "."
         (when (seq assumed)
           (str " The work takes " (str/join ", " (map #(str "“" % "”") assumed)) " for granted.")))))

(defn- belief-lines [distribution]
  (if (= (count first-step/states) (count distribution))
    (for [[[truth tried] chance] (map vector first-step/states distribution)
          :when (or (nil? chance) (pos? chance))]
      (str (if (= truth :holds) "The work can be done" "The work cannot be done")
           (if (= tried :not-probed) " and has not been tried" " and has been tried")
           ". Chance " (plan/number chance) "."))
    ["The belief is not in the record."]))

(defn- start-step [{:keys [saved plan hole]} {:keys [D]}]
  (let [actions (:actions hole)
        names (:state-names plan)
        held (:start (first names))
        rows (get-in saved [:mission :rows])
        by-id (group-by #(get-in % [:hole :id]) rows)
        open (when held (set (map #(get-in % [:hole :id]) (plan/open-rows (:mission saved) held))))
        offered (for [{:keys [action]} actions :when (vector? action)]
                  (first (get by-id (second action))))]
    (step :belief "What the trial starts with" "LifecycleClick.trialOn, assumed"
          {:saved saved :actions actions :state-names names :D D}
          (concat [(cond
                     (empty? actions) "The moves on offer are not in the record."
                     (empty? offered) "No hole is on offer."
                     :else (str "Work is on offer for " (plan/counted (count offered) "hole") "."))]
                  (map #(work-line % open) offered)
                  [(when (nil? held) "The starting situation is not in the record. Open needs cannot be named.")
                   "The trial starts from one shared belief for all moves. Each hole’s saved chance enters the forecast of what its attempt will show."]
                  (belief-lines D))
          (concat (when (some #(nil? (:belief %)) offered) [:belief])
                  (when (or (some nil? D) (not= (count D) (count first-step/states))) [:D])))))

(defn- observation-step [{:keys [obs]}]
  (step :observation "What the trial saw" "LifecycleFirstStep.obs"
        {:obs obs}
        [(case (get first-step/observations obs)
           [nil :low] "The model starts with nothing tried, no result and low cost. This is a convention, not a report from a seat."
           "The opening observation is not in the record.")]
        nil))

(defn- belief-step [actions {:keys [D belief]}]
  (step :belief "What the trial believes now" "StepRecord.belief"
        {:D D :belief belief}
        (cond
          (empty? belief) ["The belief after the observation is not in the record."]
          (and D (every? #(= D %) belief)) ["The observation left the starting belief unchanged for every move."]
          (apply = belief) (belief-lines (first belief))
          ;; The entries follow the listed moves. Name the move each is for.
          :else (mapcat (fn [i distribution]
                          (cons (if-let [action (:action (get actions i))]
                                  (str "If the move is to " (plan/action-text action) ".")
                                  "The move this belief is for is not in the record.")
                                (belief-lines distribution)))
                        (range) belief))
        nil))

(defn- outcome-text [[result cost]]
  (str (case result
         :passing-witness "a pass"
         :recorded-mismatch "a recorded mismatch"
         nil "no result")
       " at " (case cost
                :over-budget "over-budget cost"
                (str (name cost) " cost"))))

(defn- group-text [[weight pairs]]
  (str "Weight " (plan/number weight) " for " (plan/counted (count pairs) "outcome") ": "
       (str/join ", " (map (comp outcome-text second) pairs)) "."))

(defn- learned-readings
  "LifecycleGuardedPreference.learn adds one to a cell for each reading that
   moves a weight, from the seed's strength. COUNTS is the readout's learned
   column, or nil when the record does not hold it."
  [counts]
  (when (map? counts)
    (-' (reduce +' 0 (vals counts))
        (reduce +' 0 (vals (get-in (preferences/initial-book) [:lower :counts]))))))

(defn- learned-text [readings]
  (str "These weights were learned. They began at the provisional ones and changed with the results of earlier attempts"
       (if (some? readings)
         (str ": " (plan/counted readings "reading") " moved a weight.")
         ". How many readings moved them is missing from the record.")))

(defn- preference-step [provisional {:keys [C]} saved]
  (let [weights (first C)
        groups (group-by first (map vector weights first-step/observations))
        learned? (= :learned (get-in provisional [:preference :source]))
        owner (get-in provisional [:preference :owner])]
    (step :preference "What the trial prefers" "LifecycleHoleChoice.pref"
          {:provisional provisional :C C}
          (concat [(if learned?
                     (learned-text (learned-readings (get-in saved [:current :learned])))
                     (str "The preference is provisional. "
                          (if owner (str (str/capitalize owner) " can change it.")
                              "Who can change it is not in the record.")))
                   "The trial gives each result a weight at each of four costs. More weight means a stronger preference."]
                  (map group-text (sort-by first > (dissoc groups nil)))
                  [(when (or (some nil? weights) (not= (count weights) (count first-step/observations)))
                     "Some weights are not in the record.")])
          (concat (when-not (or learned? owner) [:owner])
                  (when (or (some nil? weights) (not= (count weights) (count first-step/observations))) [:C])))))

(defn- common-weight [label actions weights]
  (str/replace (plan/common-weights label actions weights) "every plan" "every move"))

(defn- policies-step [actions {:keys [policy E]}]
  (step :policies "Which moves were compared" "LifecycleClick.trialOn"
        {:actions actions :policy policy :E E}
        (concat [(if (seq actions)
                   (str "The trial compared " (plan/counted (count actions) "move") ".")
                   "The moves are not in the record.")
                 (when (nil? policy) "The list of plans is not in the record.")
                 (common-weight "The habit weight before looking at the evidence" actions (map :value E))]
                (map #(str "It could " (plan/action-text (:action %)) ".") actions))
        nil))

(defn- score-line [{:keys [actions G risk ambiguity novelty]} i]
  (str "To " (plan/action-text (:action (get actions i))) ". "
       "Risk " (plan/number (:value (get risk i))) ", ambiguity " (plan/number (:value (get ambiguity i)))
       ", novelty " (plan/number (:value (get novelty i))) ". G " (plan/number (get G i)) "."))

(defn- score-step [actions {:keys [G risk ambiguity novelty F] :as reading}]
  (let [values {:actions actions :step (:step reading) :G G :risk risk :ambiguity ambiguity :novelty novelty :F F}
        order (sort-by #(vector (nil? (get G %)) (get G %)) (range (count actions)))
        omitted (count (drop plan/shown-plans order))
        missing (for [k [:G :risk :ambiguity :novelty :F]
                      :let [column (get values k)]
                      :when (or (not= (count column) (count actions))
                                (some nil? (if (= k :G) column (map :value column))))]
                  k)]
    (step :g "How the moves scored" "StepRecord.GValid.sum_eq" values
          (concat ["Risk measures how far the expected outcomes are from the preferred ones."
                   "Ambiguity measures how uncertain the observation would be even if the situation were known."
                   "Novelty gives credit for expected new information."
                   "G is risk plus ambiguity less novelty. Lower is better."
                   (if (some? (:step reading))
                     "These scores come from the first reading. The second closes the trial."
                     "Which reading gave these scores is not in the record.")
                   (common-weight "Free energy F (the cost of explaining what was seen)" actions (map :value F))]
                  (map #(score-line values %) (take plan/shown-plans order))
                  [(when (pos? omitted) (str "Scores for " (plan/counted omitted "other move") " are left off this page."))
                   (when (seq missing) "Some scores are not in the record.")])
          missing)))

(defn- stop-text [{:keys [kind action]}]
  (cond
    (= :returned kind) "The mission comes back to you. The reasons are on the layer 2 page."
    (= :held-already kind) "The mission is done."
    (and (vector? action) (= :write-pattern (first action)))
    (str "The next move is to " (plan/action-text action) ".")
    :else "What follows stopping is not in the record."))

(defn- choice-step [{:keys [kind action decision] :as result} {:keys [beta0 beta]}]
  (let [{:keys [selected tied tie-order actions]} (:hole decision)
        chosen (when selected (first tied))
        after (if (= kind :returned) (:selected decision) action)]
    (step :choice "What the trial chose" "SituatedNextMove.handOver"
          (cond-> {:actions actions :selected selected :tied tied :beta0 beta0 :beta beta :action after}
            (< 1 (count tied)) (assoc :tie-order tie-order))
          (concat ["Temperature controls how strongly the scores separate the moves."
                   (str "It was " (plan/number beta0) " before the choice and " (plan/number beta) " after it.")
                   "The record does not give gamma, the precision of the choice."]
                  (for [{:keys [action mass]} actions]
                    (str "Weight " (plan/number mass) " to " (plan/action-text action) "."))
                  [(when (< 1 (count tied))
                     (str "Tied: " (str/join "; " (map plan/action-text tied)) ". "
                          (if (= :listed-order tie-order)
                            "The first in listed order wins, with stop last."
                            "The tie rule is not in the record.")))
                   (if chosen
                     (str "The trial chose to " (plan/action-text chosen) ".")
                     "The move chosen is not in the record.")
                   (when (= :stop chosen) (stop-text result))])
          (concat [:gamma]
                  (when (some #(nil? (:mass %)) actions) [:mass])
                  (when (empty? actions) [:actions])))))

(defn- update-step [{:keys [kind action decision]}]
  (step :update "What has been learned" "LifecycleClick.EntryOn"
        {:kind kind :action (if (= kind :returned) (:selected decision) action)}
        [(cond
           (= :returned kind) "There is no new result. No seat is asked."
           (and (vector? action) (= :write-pattern (first action)))
           "No work was tried. Nothing is learned before a writer answers."
           (and (vector? action) (= :attempt-fill (first action)))
           "Nothing has been learned from this choice yet. The seat’s result will update the saved chance that the work succeeds."
           :else "What happens next is not in the record.")] nil))

(defn- trial-steps [{:keys [decision refusal] :as result}]
  (let [{:keys [actions provisional trial]} (:hole decision)
        reading (get-in trial [:step 0])
        failed? (= :hole (first refusal))
        parts (when (or reading (not failed?))
                [(start-step decision reading)
                 (observation-step reading)
                 (belief-step actions reading)
                 (preference-step provisional reading (:saved decision))
                 (policies-step actions reading)
                 (score-step actions reading)])]
    (if failed?
      (conj (vec parts)
            (step :choice "Why the trial stopped" "SituatedMove.Result"
                  {:refusal refusal} ["The calculation failed. The trial could not choose a move."] nil))
      (conj parts (choice-step result reading) (update-step result)))))

(defn steps
  "Read the handover from a plan-move result or a saved move's decision
   and action. An absent hole trial gives no layer 3 page."
  [result]
  (let [result (plan/decision-result result)]
    (if (get-in result [:decision :hole])
      (mapv #(assoc %1 :n %2) (trial-steps result) (iterate inc 1))
      [])))
