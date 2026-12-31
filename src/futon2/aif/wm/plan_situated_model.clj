(ns futon2.aif.wm.plan-situated-model
  "Closed finite situated model on supplied inputs. The provisional reading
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

(defn- hidden-assignments [ids]
  (mapv (fn [truths]
          (into {} (map (fn [id] [id (contains? truths id)])) ids))
        (subsets ids)))

(defn states
  "SituatedBuildState (CascadeBuildSituatedState.lean:31–43). Enumerate
  every start, finish, partial and hidden assignment, including states
  that cannot be reached by step."
  [facts squares]
  (let [ids (keys squares)
        situations (subsets facts)
        builds (partials ids)
        hidden (hidden-assignments ids)]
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

(defn- finish-row [q facts partial start]
  (let [row (q partial start)]
    (cond
      (= :refused (:status row)) row
      (and (distribution? row)
           (every? #(and (set? %) (set/subset? % facts)) (keys row)))
      (into {} (filter (comp pos? val)) row)
      :else {:status :refused :reason :invalid-q :input [(:squares partial) start]})))

(defn- destinations [q facts {:keys [finish partial] :as source} move]
  (let [next-partial (plan/step move partial)
        row (finish-row q facts next-partial finish)]
    (if (= :refused (:status row))
      row
      (mapv (fn [[target mass]]
              [(assoc source :start finish :finish target :partial next-partial) mass])
            (sort-by (comp pr-str key) row)))))

(defn- moves [squares]
  (conj (mapv #(vector :add-square %) (keys squares)) [:hand-over]))

(defn- extend-support [q facts actions support source]
  (reduce (fn [current move]
            (let [edges (destinations q facts source move)]
              (if (= :refused (:status edges))
                (reduced edges)
                (reduce (fn [{:keys [seen] :as acc} [target _]]
                          (if (contains? seen target)
                            acc
                            (-> acc (update :seen conj target) (update :queue conj target))))
                        current edges))))
          support actions))

(defn- square-prediction [q]
  (fn [partial start] (q (:squares partial) start)))

(defn visible-states
  "Close the start, finish and partial build in discovery order. Every
   move counts, including those in policies with zero habit weight."
  [{:keys [facts squares sigma0 q end-prediction]}]
  (let [q (or end-prediction (square-prediction q))
        initial (finish-row q facts plan/partial-start sigma0)
        actions (moves squares)]
    (if (= :refused (:status initial))
      initial
      (let [seeds (mapv #(hash-map :start sigma0 :finish % :partial plan/partial-start)
                        (sort-by pr-str (keys initial)))]
        (loop [support {:queue seeds :seen (set seeds)} i 0]
          (let [queue (:queue support)]
            (cond
              (= :refused (:status support)) support
              (< i (count queue))
              (recur (extend-support q facts actions support (queue i)) (inc i))
              :else queue)))))))

(defn closed-states
  "Least ClosedTrial.Closed initial/step support. Expand all fixed hidden
   assignments only after checking the retained capacity."
  [{:keys [facts squares capacity] :as input}]
  (let [queue (visible-states input)
        n (*' (power-of-two (count squares)) (count queue))]
    (cond
      (= :refused (:status queue)) queue
      (> n capacity) (assoc (space-counts facts squares)
                            :status :refused :reason :state-space-too-large :retained-states n)
      :else (let [hidden (hidden-assignments (keys squares))]
              (vec (for [state queue assignment hidden]
                     (assoc state :hidden assignment)))))))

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

(defn transitions
  "SituatedBuildKernel. Use the same partial-build prediction as closure.
   A destination law can distribute an edge over new hidden values."
  ([states actions q facts]
   (transitions states actions q facts vector))
  ([states actions q facts expand]
   ;; Independently check Closed.step when indexing positive destinations.
   (let [index (zipmap states (range))
         zero-row (vec (repeat (count states) 0))]
     (reduce (fn [matrices move]
               (let [rows (reduce (fn [rows source]
                                    (let [visible (destinations q facts source move)
                                          edges (when-not (:status visible) (mapcat expand visible))]
                                      (cond
                                        (= :refused (:status visible)) (reduced visible)
                                        (some #(not (contains? index (first %))) edges)
                                        (reduced {:status :refused :reason :not-closed
                                                  :clause :step :source source :move move})
                                        :else
                                        (conj rows (reduce (fn [row [target mass]]
                                                             (assoc row (index target) mass))
                                                           zero-row edges)))))
                                  [] states)]
                 (if (= :refused (:status rows))
                   (reduced rows)
                   (conj matrices rows))))
             [] actions))))

(defn- initial-mass [sigma0 prediction hidden-mass state]
  (if (and (= sigma0 (:start state)) (= plan/partial-start (:partial state)))
    (*' (get prediction (:finish state) 0) hidden-mass)
    0))

(defn model
  "Readers.situatedOpenModel (CascadeBuildSituatedModel.lean:30–51).
  Check the retained state capacity before building matrices. q takes the
  partial square set and start, returning a distribution over finishes.
  A[state][outcome] and B[move][source][destination] sum to one over
  their final index. D is q0. :observations aliases :outcomes for the
  generic engine, and :actions gives B's move order."
  [{:keys [facts squares sigma0 q readers capacity pin] :as inputs}]
  (cond
    (not (and (integer? capacity) (<= 0 capacity)))
    {:status :refused :reason :invalid-capacity}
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
    (let [q (memoize q)
          states (closed-states (assoc inputs :q q))]
      (if (= :refused (:status states))
        states
        (let [actions (moves squares)
              initial (finish-row (square-prediction q) facts plan/partial-start sigma0)
              hidden-mass (/ 1 (power-of-two (count squares)))
              D (mapv #(initial-mass sigma0 initial hidden-mass %) states)
              B (transitions states actions (square-prediction q) facts)]
          (cond
            ;; Nonnegative D has total one iff no positive initial mass
            ;; was lost. Closed.read holds by the identity outcome embedding.
            (not= 1 (reduce +' D)) {:status :refused :reason :not-closed :clause :initial}
            (= :refused (:status B)) B
            :else
            (let [outcomes (outcomes facts squares)]
              (with-meta
                {:states states :outcomes outcomes :observations outcomes :actions actions
                 :facts facts :A (likelihood states outcomes readers) :B B :D D}
                {:closure-pin pin}))))))))
