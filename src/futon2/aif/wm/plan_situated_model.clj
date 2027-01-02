(ns futon2.aif.wm.plan-situated-model
  "Closed finite situated model on supplied inputs. The provisional reading
  (claude-67, 2026-12-29) fixes J empty and X Unit. Hidden is therefore a
  map from square IDs to fit bits, with a uniform prior."
  (:require [futon2.aif.wm.plan-observation :as plan]))

(def ^:private phases [:building :just-handed :done])
(def ^:private verdicts [nil :fits :does-not :could-not-say])

(defn- power-of-two
  "Two multiplied N times onto one with *'. N is a count."
  [n]
  {:pre [(nat-int? n)]}
  (let [k n acc 1]
    ^{:decreases k}
    (loop [k k acc acc]
      (if (pos? k)
        (recur (dec k) (*' acc 2))
        acc))))

(defn space-counts
  "Count the full products before allocation. Partial has a square subset,
  a phase, and an independent optional last square (CascadeBuild.lean:143–157).
  Each of the two verdict channels has four levels including none."
  [facts squares]
  (let [n (count squares)
        situations (power-of-two (count facts))
        bits (power-of-two n)
        partials (*' (*' bits (count phases)) (inc n))]
    {:states (*' (*' (*' situations situations) partials) bits)
     :outcomes (*' (*' (*' situations partials) (count verdicts)) (count verdicts))}))

(defn- with-each
  "SETS followed by each set of SETS with ID added, in order."
  [sets id]
  {:pre [(vector? sets)]}
  (let [index 0 out sets]
    ^{:decreases (-' (count sets) index)}
    (loop [index index out out]
      (if (< index (count sets))
        (recur (inc index) (conj out (conj (get sets index) id)))
        out))))

(defn- subsets
  "Every subset of IDS, taking IDS in their seq order: for each id, the
  sets so far followed by the same sets with that id."
  [ids]
  (let [ids (vec ids) index 0 sets [#{}]]
    ^{:decreases (-' (count ids) index)}
    (loop [index index sets sets]
      (if (< index (count ids))
        (recur (inc index) (with-each sets (get ids index)))
        sets))))

(defn- partials-with
  "OUT followed by one Partial per last id of LAST-IDS, in order."
  [out selected phase last-ids]
  {:pre [(vector? out) (vector? last-ids)]}
  (let [index 0 out out]
    ^{:decreases (-' (count last-ids) index)}
    (loop [index index out out]
      (if (< index (count last-ids))
        (recur (inc index)
               (conj out {:squares selected :joinings #{} :phase phase
                          :last (get last-ids index)}))
        out))))

(defn- partials-of-set
  "OUT followed by the Partials of one square set, phase-major."
  [out selected last-ids]
  {:pre [(vector? out)]}
  (let [index 0 out out]
    ^{:decreases (-' (count phases) index)}
    (loop [index index out out]
      (if (< index (count phases))
        (recur (inc index) (partials-with out selected (get phases index) last-ids))
        out))))

(defn- partials
  "Every Partial over IDS: square set, then phase, then last id (nil
  first, then IDS in their seq order)."
  [ids]
  (let [selections (subsets ids)
        last-ids (into [nil] ids)
        index 0
        out []]
    ^{:decreases (-' (count selections) index)}
    (loop [index index out out]
      (if (< index (count selections))
        (recur (inc index) (partials-of-set out (get selections index) last-ids))
        out))))

(defn- assignment
  "The map from each id of IDS, in order, to whether TRUTHS holds it."
  [ids truths]
  {:pre [(vector? ids)]}
  (let [index 0 bits {}]
    ^{:decreases (-' (count ids) index)}
    (loop [index index bits bits]
      (if (< index (count ids))
        (recur (inc index)
               (assoc bits (get ids index) (contains? truths (get ids index))))
        bits))))

(defn- hidden-assignments
  "One assignment of fit bits per subset of IDS, in subset order."
  [ids]
  (let [ids (vec ids)
        selections (subsets ids)
        index 0
        out []]
    ^{:decreases (-' (count selections) index)}
    (loop [index index out out]
      (if (< index (count selections))
        (recur (inc index) (conj out (assignment ids (get selections index))))
        out))))

(defn- state-at
  "The INDEX-th state of the enumeration start, finish, partial, hidden
  assignment, with the hidden assignment varying fastest."
  [situations builds hidden index]
  {:pre [(vector? situations) (vector? builds) (vector? hidden) (nat-int? index)]}
  (let [h (count hidden)
        b (count builds)
        s (count situations)]
    {:start (get situations (quot (quot (quot index h) b) s))
     :finish (get situations (rem (quot (quot index h) b) s))
     :partial (get builds (rem (quot index h) b))
     :hidden (get hidden (rem index h))}))

(defn states
  "SituatedBuildState (CascadeBuildSituatedState.lean:31–43). Enumerate
  every start, finish, partial and hidden assignment, including states
  that cannot be reached by step."
  [facts squares]
  (let [ids (keys squares)
        situations (subsets facts)
        builds (partials ids)
        hidden (hidden-assignments ids)
        size (*' (*' (*' (count situations) (count situations)) (count builds)) (count hidden))
        index 0
        out []]
    ;; INDEX walks start, finish, partial and hidden assignment with the
    ;; last varying fastest, the order of the nested enumeration.
    ^{:decreases (-' size index)}
    (loop [index index out out]
      (if (< index size)
        (recur (inc' index)
               (conj out (state-at situations builds hidden index)))
        out))))

(defn- outcome-at
  "The INDEX-th outcome of the enumeration start, partial, fit verdict,
  review verdict, with the review verdict varying fastest."
  [situations builds index]
  {:pre [(vector? situations) (vector? builds) (nat-int? index)]}
  (let [v (count verdicts)
        b (count builds)]
    {:snapshot [(get situations (quot (quot (quot index v) v) b))
                (get builds (rem (quot (quot index v) v) b))]
     :fit (get verdicts (rem (quot index v) v))
     :review (get verdicts (rem index v))}))

(defn outcomes
  "SituatedOpenOutcome (CascadeBuildSituatedOutcome.lean:19–24). Keep
  even impossible verdict combinations for the preference denominator."
  [facts squares]
  (let [situations (subsets facts)
        builds (partials (keys squares))
        size (*' (*' (*' (count situations) (count builds)) (count verdicts)) (count verdicts))
        index 0
        out []]
    ^{:decreases (-' size index)}
    (loop [index index out out]
      (if (< index size)
        (recur (inc' index) (conj out (outcome-at situations builds index)))
        out))))

(defn- exact-mass? [x]
  (and (or (integer? x) (ratio? x)) (<= 0 x)))

(defn- distribution? [row]
  (and (map? row)
       (every? exact-mass? (vals row))
       (= 1 (reduce +' 0 (vals row)))))

(defn- within?
  "Whether every element of the vector XS is a member of the set FACTS."
  [xs facts]
  {:pre [(vector? xs)]}
  (let [index 0]
    ^{:decreases (-' (count xs) index)}
    (loop [index index]
      (cond
        (= (count xs) index) true
        (contains? facts (get xs index)) (recur (inc index))
        :else false))))

(defn- fact-sets?
  "Whether every finish of the vector FINISHES is a set within FACTS."
  [finishes facts]
  {:pre [(vector? finishes)]}
  (let [index 0]
    ^{:decreases (-' (count finishes) index)}
    (loop [index index]
      (cond
        (= (count finishes) index) true
        (and (set? (get finishes index)) (within? (vec (get finishes index)) facts))
        (recur (inc index))
        :else false))))

(defn- positive-part
  "The entries of ROW with positive mass, put in ROW's own entry order."
  [row]
  (let [entries (vec row) index 0 kept {}]
    ^{:decreases (-' (count entries) index)}
    (loop [index index kept kept]
      (if (< index (count entries))
        (recur (inc index)
               (if (pos? (val (get entries index)))
                 (assoc kept (key (get entries index)) (val (get entries index)))
                 kept))
        kept))))

(defn- finish-row [q facts partial start]
  (let [row (q partial start)]
    (cond
      (= :refused (:status row)) row
      (and (distribution? row) (fact-sets? (vec (keys row)) facts))
      (positive-part row)
      :else {:status :refused :reason :invalid-q :input [(:squares partial) start]})))

(defn- printed-key
  "The printed text of an entry's key. The order of destinations is by
  this text on main, and is kept."
  [entry]
  (pr-str (key entry)))

(defn- edges-from
  "One [destination mass] pair per entry of the vector ENTRIES, in order."
  [source finish next-partial entries]
  {:pre [(vector? entries)]}
  (let [index 0 out []]
    ^{:decreases (-' (count entries) index)}
    (loop [index index out out]
      (if (< index (count entries))
        (recur (inc index)
               (conj out [(assoc source :start finish :finish (key (get entries index))
                                 :partial next-partial)
                          (val (get entries index))]))
        out))))

(defn- destinations [q facts {:keys [finish partial] :as source} move]
  (let [next-partial (plan/step move partial)
        row (finish-row q facts next-partial finish)]
    (if (= :refused (:status row))
      row
      (edges-from source finish next-partial (vec (sort-by printed-key row))))))

(defn- square-move [id]
  [:add-square id])

(defn- moves [squares]
  (conj (mapv square-move (keys squares)) [:hand-over]))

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

(defn- with-hidden
  "Each state of QUEUE, in order, once per assignment of HIDDEN, in order."
  [queue hidden]
  {:pre [(vector? queue) (vector? hidden)]}
  (let [size (*' (count queue) (count hidden)) index 0 out []]
    ^{:decreases (-' size index)}
    (loop [index index out out]
      (if (< index size)
        (recur (inc' index)
               (conj out (assoc (get queue (quot index (count hidden)))
                                :hidden (get hidden (rem index (count hidden))))))
        out))))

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
      :else (with-hidden queue (hidden-assignments (keys squares))))))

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

(defn- reader-row?
  "A reader distribution over exactly the three present verdicts."
  [row]
  (and (distribution? row) (= (set (rest verdicts)) (set (keys row)))))

(defn- initial-column
  "D over STATES, in order (initial-mass of each state)."
  [states sigma0 prediction hidden-mass]
  {:pre [(vector? states)]}
  (let [index 0 out []]
    ^{:decreases (-' (count states) index)}
    (loop [index index out out]
      (if (< index (count states))
        (recur (inc index)
               (conj out (initial-mass sigma0 prediction hidden-mass (get states index))))
        out))))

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
    (not (and (set? sigma0) (within? (vec sigma0) facts)))
    {:status :refused :reason :invalid-start}
    (not (ifn? q)) {:status :refused :reason :invalid-q}
    (not (and (map? readers) (= #{:fit :review} (set (keys readers)))
              (every? reader-row? (vals readers))))
    {:status :refused :reason :invalid-readers}
    :else
    (let [q (memoize q)
          states (closed-states (assoc inputs :q q))]
      (if (= :refused (:status states))
        states
        (let [actions (moves squares)
              initial (finish-row (square-prediction q) facts plan/partial-start sigma0)
              hidden-mass (/ 1 (power-of-two (count squares)))
              D (initial-column states sigma0 initial hidden-mass)
              B (transitions states actions (square-prediction q) facts)]
          (cond
            ;; Nonnegative D has total one iff no positive initial mass
            ;; was lost. Closed.read holds by the identity outcome embedding.
            (not= 1 (reduce +' 0 D)) {:status :refused :reason :not-closed :clause :initial}
            (= :refused (:status B)) B
            :else
            (let [outcomes (outcomes facts squares)]
              (with-meta
                {:states states :outcomes outcomes :observations outcomes :actions actions
                 :facts facts :A (likelihood states outcomes readers) :B B :D D}
                {:closure-pin pin}))))))))
