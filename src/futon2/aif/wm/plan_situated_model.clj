(ns futon2.aif.wm.plan-situated-model
  "Full finite situated model on supplied inputs. The provisional reading
  (claude-67, 2026-12-29) fixes J empty and X Unit. Hidden is therefore a
  map from square IDs to fit bits, with a uniform prior."
  (:require [clojure.set :as set]
            [futon2.aif.wm.plan-observation :as plan]))

(def ^:private phases [:building :just-handed :done])
(def ^:private verdicts [nil :fits :does-not :could-not-say])

(defn- power-of-two [n]
  (reduce *' 1 (repeat n 2)))

(defn space-counts
  "Count the full products before allocation. Partial has a square subset,
  a phase, and an independent optional last square (CascadeBuild.lean:143–157).
  Each of the two verdict channels has four levels including none."
  [facts squares]
  (let [n (count squares)
        situations (power-of-two (count facts))
        bits (power-of-two n)
        partials (*' bits (count phases) (inc n))]
    {:states (*' situations situations partials bits)
     :outcomes (*' situations partials (count verdicts) (count verdicts))}))

(defn- subsets [ids]
  (reduce (fn [sets id] (into sets (map #(conj % id) sets))) [#{}] ids))

(defn- partials [ids]
  (vec (for [selected (subsets ids)
             phase phases
             last-id (cons nil ids)]
         {:squares selected :joinings #{} :phase phase :last last-id})))

(defn states
  "SituatedBuildState (CascadeBuildSituatedState.lean:31–43). Enumerate
  every start, finish, partial and hidden assignment, including states
  that cannot be reached by step."
  [facts squares]
  (let [ids (keys squares)
        situations (subsets facts)
        builds (partials ids)
        hidden (mapv (fn [truths]
                       (into {} (map (fn [id] [id (contains? truths id)])) ids))
                     (subsets ids))]
    (vec (for [start situations finish situations partial builds bits hidden]
           {:start start :finish finish :partial partial :hidden bits}))))

(defn outcomes
  "SituatedOpenOutcome (CascadeBuildSituatedOutcome.lean:19–24). Keep
  even impossible verdict combinations for the preference denominator."
  [facts squares]
  (vec (for [start (subsets facts) partial (partials (keys squares))
             fit verdicts review verdicts]
         {:snapshot [start partial] :fit fit :review review})))

(defn- distribution? [row]
  (and (map? row)
       (every? #(and (or (integer? %) (ratio? %)) (<= 0 %)) (vals row))
       (= 1 (reduce +' (vals row)))))

(defn- prediction-rows [q facts squares]
  (reduce (fn [rows [selected start :as pair]]
            (let [row (q selected start)]
              (cond
                (= :refused (:status row)) (reduced row)
                (and (distribution? row)
                     (every? #(and (set? %) (set/subset? % facts)) (keys row)))
                (assoc rows pair row)
                :else (reduced {:status :refused :reason :invalid-q :input pair}))))
          {} (for [selected (subsets (keys squares)) start (subsets facts)]
               [selected start])))

(defn- likelihood [states outcomes readers]
  ;; Each snapshot has exactly one block of verdict pairs.
  ;; Share the full row across hidden assignments and finishes: K43's
  ;; supplied reader distributions are constant functions of the state.
  (let [channels (update-vals readers constantly)
        zero-row (vec (repeat (count outcomes) 0))
        blocks (group-by (comp :snapshot second) (map-indexed vector outcomes))
        rows (into {}
                   (for [[[start partial :as snapshot] block] blocks]
                     [snapshot
                      (reduce (fn [row [index outcome]]
                                (let [mass (plan/situated-open-a channels
                                                                {:start start :partial partial}
                                                                outcome)]
                                  (if (zero? mass) row (assoc row index mass))))
                              zero-row block)]))]
    (mapv #(rows [(:start %) (:partial %)]) states)))

(defn- transitions [states actions predictions]
  ;; Share the zero vector. Index only the possible targets into each
  ;; full B[move][source] row, with the old finish as the new start.
  (let [index (zipmap states (range))
        zero-row (vec (repeat (count states) 0))]
    (mapv (fn [move]
            (mapv (fn [{:keys [finish partial hidden]}]
                    (let [next-partial (plan/step move partial)
                          row (predictions [(:squares next-partial) finish])]
                      (reduce-kv (fn [result target mass]
                                   (let [state {:start finish :finish target
                                                :partial next-partial :hidden hidden}]
                                     (assoc result (index state) mass)))
                                 zero-row row)))
                  states))
          actions)))

(defn- initial-mass [sigma0 prediction hidden-mass state]
  (if (and (= sigma0 (:start state)) (= plan/partial-start (:partial state)))
    (*' (get prediction (:finish state) 0) hidden-mass)
    0))

(defn model
  "Readers.situatedOpenModel (CascadeBuildSituatedModel.lean:30–51).
  Require a state capacity before allocating any product. q takes the
  partial square set and start, returning a distribution over finishes.
  A[state][outcome] and B[move][source][destination] sum to one over
  their final index. D is q0. :observations aliases :outcomes for the
  generic engine, and :actions gives B's move order."
  [{:keys [facts squares sigma0 q readers capacity]}]
  (let [{n :states m :outcomes} (space-counts facts squares)]
    (cond
      (not (and (integer? capacity) (<= 0 capacity)))
      {:status :refused :reason :invalid-capacity}
      (> n capacity)
      {:status :refused :reason :state-space-too-large :states n :outcomes m}
      (or (not (set? facts)) (not (map? squares)) (contains? squares nil))
      {:status :refused :reason :invalid-domain}
      (not (and (set? sigma0) (set/subset? sigma0 facts)))
      {:status :refused :reason :invalid-start}
      (not (ifn? q)) {:status :refused :reason :invalid-q}
      (not (and (map? readers) (= #{:fit :review} (set (keys readers)))
                (every? #(and (distribution? %) (= (set (rest verdicts)) (set (keys %))))
                        (vals readers))))
      {:status :refused :reason :invalid-readers}
      :else
      (let [predictions (prediction-rows q facts squares)]
        (if (= :refused (:status predictions))
          predictions
          (let [states (states facts squares)
                outcomes (outcomes facts squares)
                actions (conj (mapv #(vector :add-square %) (keys squares)) [:hand-over])
                initial (predictions [#{} sigma0])
                hidden-mass (/ 1 (power-of-two (count squares)))]
            {:states states :outcomes outcomes :observations outcomes :actions actions
             :A (likelihood states outcomes readers)
             :B (transitions states actions predictions)
             :D (mapv #(initial-mass sigma0 initial hidden-mass %) states)}))))))
