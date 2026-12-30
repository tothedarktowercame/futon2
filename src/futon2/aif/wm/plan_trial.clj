(ns futon2.aif.wm.plan-trial
  "SituatedBuildRunModel.situatedOpenBuildTrial on supplied facts and squares."
  (:require [clojure.set :as set]
            [futon2.aif.generic.model :as generic]
            [futon2.aif.generic.trial :as trial]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]
            [futon2.aif.wm.plan-generated-end :as generated]
            [futon2.aif.wm.plan-habit :as habit]
            [futon2.aif.wm.plan-observation :as observation]
            [futon2.aif.wm.plan-preference :as preference]
            [futon2.aif.wm.plan-situated-model :as situated]))

(defn pin-check
  "Compare the plan pin with K6 committed-reading. A different commit
  may contain identical mission bytes. K6 supplies only the reading and
  commit. Owners are determined by those bytes. When the caller supplies
  a current catalogue's :owners, check that map independently as well."
  [plan-pin current]
  (let [reading (:reading current)
        differs (cond-> []
                  (or (nil? (:path plan-pin))
                      (not= (:path plan-pin) (:path reading)))
                  (conj :path)
                  (or (nil? (:sha256 plan-pin))
                      (not= (:sha256 plan-pin) (:content-sha256 reading)))
                  (conj :sha256)
                  (or (not (map? (:owners plan-pin)))
                      (and (contains? current :owners)
                           (not= (:owners plan-pin) (:owners current))))
                  (conj :owners)
                  (or (nil? (:commit plan-pin)) (nil? (:commit current)))
                  (conj :commit))]
    (if (seq differs)
      {:status :refused :reason :plan-pin-mismatch
       :plan plan-pin :current current :differs differs}
      (cond-> {:status :ok}
        (not= (:commit plan-pin) (:commit current)) (assoc :same-bytes-new-commit true)))))

(defn point-message-likelihood
  "The point-message column of softEndKernel (SituatedBuildJoin.lean:22–26,
  SituatedPlanSeparation.lean:53–54, SoftPerception.softLikelihood_point).
  The finish alphabet is the full fact powerset, even for a message
  absent from every retained state. The three-argument form takes the
  represented finishes of an explicitly supplied state list."
  ([states finish leak]
   (point-message-likelihood states nil finish leak))
  ([states facts finish leak]
   (cond
     (not (and (set? finish) (if facts (set/subset? finish facts)
                                      (some #(= finish (:finish %)) states))))
     {:status :refused :reason :invalid-finish}
     (not (and (or (integer? leak) (ratio? leak)) (<= 0 leak) (< leak 1)))
     {:status :refused :reason :invalid-leak}
     (zero? leak) {:status :refused :reason :nonpositive-finish-kernel}
     :else (mapv #(if (= finish (:finish %)) 1 leak) states))))

(defn- reachable [edges id]
  (loop [pending (seq (edges id)) seen #{}]
    (if-let [next-id (first pending)]
      (if (contains? seen next-id)
        (recur (next pending) seen)
        (recur (into (rest pending) (edges next-id)) (conj seen next-id)))
      seen)))

(defn- good? [squares start selected joinings]
  ;; Construction.lean:256–290, SituatedPlanSeparation.lean:17.
  ;; The default horizon permits at most one square before hand-over.
  (let [yields #(get-in squares [% :yields])
        needs #(get-in squares [% :needs])
        edges (into {} (for [a selected]
                         [a (set (for [b selected
                                       :when (and (not= a b)
                                                  (seq (set/intersection (yields a) (needs b))))]
                                   b))]))
        undirected (reduce-kv (fn [graph a targets]
                                (reduce #(update %1 %2 conj a) graph targets))
                              edges edges)]
    (and (empty? joinings)
         (every? (fn [a]
                   (and (every? #(or (= a %) (empty? (set/intersection (yields a) (yields %))))
                                selected)
                        (not (contains? (reachable edges a) a))
                        (set/subset? (needs a)
                                     (reduce set/union start (map yields (disj selected a))))
                        (= selected (conj (reachable undirected a) a))))
                 selected))))

(defn- built [policy]
  (select-keys (reduce #(observation/step %2 %1) observation/partial-start policy)
               [:squares :joinings]))

(defn- start-trial [model facts squares sigma0 plan finishes]
  (let [{:keys [T2 beta2-prior delta-beta stop-bound]} plan
        ids (vec (keys squares))
        menu (habit/policies ids #{} T2)
        weights (habit/build-habit ids #{} T2 (partial good? squares sigma0)
                                   (provisional/uniform-e0 menu))
        c (preference/canonical-plan facts (:outcomes model))]
    (cond
      (= :refused (:status weights)) weights
      (= :refused (:status c)) c
      :else
      (let [input (assoc model
                         :C (vec (repeat (inc T2) (mapv c (:outcomes model))))
                         :preference-extension :repeat-last
                         :E {:policies (generic/enumerate-policies (:actions model) T2)
                             :weights (mapv weights menu)}
                         :horizon T2 :beta-prior beta2-prior :delta-beta delta-beta
                         :stop-test {:statistic :first-state-uncertainty :bound stop-bound})
            state (trial/begin input)]
        (if (= :ok (:status state))
          (assoc state :menu menu :plan plan :finishes finishes)
          state)))))

(defn plan-trial
  "Build A, B and D on the least closed state support with generated Q,
  canonical C, masked E2 and the engine's zero novelty default
  (SituatedBuildRunModel.lean:27–70). Facts are the complete wanted set.
  Supply the plan settings or the enclosing settings map. The initial
  empty build has finish sigma0 with certainty. An explicit :finishes
  vector supplies the point messages in order, including step zero.
  ClosedTrialScores.same requires positive likelihood and zero novelty.
  Keep the full outcome order and preference, and recompute for each pin."
  [{:keys [facts squares sigma0 capacity settings finishes pin] :as catalogue}]
  (let [plan (get settings :plan settings)
        error (provisional/plan-settings-error plan)
        result (cond
                 (= :refused (:status catalogue)) catalogue
                 (= :refused (:status facts)) facts
                 error {:status :refused :reason error}
                 (zero? (:leak plan)) {:status :refused :reason :nonpositive-finish-kernel}
                 :else
                 (let [model (situated/model
                              {:facts facts :squares squares :sigma0 sigma0 :capacity capacity :pin pin
                               :readers (:readers plan)
                               :q #(generated/end-row squares %1 %2 (:T1 plan))})]
                   (if (= :refused (:status model))
                     model
                     (start-trial model facts squares sigma0 plan (or finishes [sigma0])))))]
    (cond-> result pin (assoc :pin pin))))

(defn plan-belief
  "Read the kept trial's filtered belief per policy (Trial.softBeliefUnder).
  State labels include start, finish, partial build and hidden bits. Omitted
  states have zero mass. A nil belief means impossible evidence. At intake
  t is zero, beliefs are D and there is no scored posterior yet. After
  reading message n, t is n+1. Reuse the engine's posterior enclosures."
  [{:keys [t menu model beliefs posterior-enclosure]}]
  (let [states (:states model)
        labelled (fn [masses]
                   (when masses
                     (into {} (keep (fn [[state mass]]
                                      (when-not (zero? mass) [state mass])))
                           (map vector states masses))))]
    {:t t
     :beliefs (zipmap menu (map labelled beliefs))
     :posterior (when-let [posterior (:posterior posterior-enclosure)]
                  (zipmap menu posterior))}))

(defn- scores [{:keys [menu G F action posterior-enclosure test-values phase] :as state}]
  (let [posterior (:posterior posterior-enclosure)]
    (assoc action
           :G (zipmap menu G) :F (zipmap menu F)
           :posterior (zipmap menu posterior)
           :built (zipmap menu (map built menu))
           :phase phase :stop (:stop state) :test-values test-values
           :trial state)))

(defn- finish-message
  "The full softEndKernel on the finish alphabet in the model's situation
  order. The plan reads one point and contributes zero outcome counts."
  [{:keys [states facts outcomes observations]} finish leak]
  (let [likelihood (point-message-likelihood states facts finish leak)]
    (if (= :refused (:status likelihood))
      likelihood
      (let [alphabet (vec (distinct (map (comp first :snapshot) outcomes)))
            xi (mapv #(if (= % finish) 1 0) alphabet)
            kernel (mapv (fn [state]
                           (mapv #(if (= (:finish state) %) 1 leak) alphabet))
                         states)]
        (generic/received :soft {:K kernel :xi xi :likelihood likelihood
                                 :l (vec (repeat (count observations) 0))})))))

(defn- stopped? [state]
  (#{:stopped-by-test :stopped-at-horizon} (:phase state)))

(defn- certify-stop [state]
  ;; K77's private helper accepts a hard, one-step label. The plan is a
  ;; direct model with soft receipts. Keep the engine's exact scope and
  ;; theorem, including QFirstStop when the statistic requires it.
  (let [{:keys [record verdict] :as finished} (trial/finish state)
        first-state? (= :first-state-uncertainty (:testStatistic record))
        certificate (select-keys verdict [:reads-as :soundness])
        expected (if first-state?
                   {:reads-as "RunValid at 3δ with FirstStop, soft receipts checked at δ/12"
                    :soundness "DarkTower.AIF.QTrialRecord.checkFirstRun_sound"}
                   {:reads-as "TrialRecord.RunValid at 3δ (checkRun_sound), soft receipts checked at δ/12"
                    :soundness "DarkTower.AIF.QTrialRecord.checkRun_sound"})
        evidence {:record record :verdict verdict}
        reason (cond
                 (or (nil? record) (#{:refused :indeterminate} (:status finished))) :finish-refused
                 (or (nil? (:delta record)) (nil? (:delta-l record))) :missing-record-tolerance
                 (not= :valid (:run verdict)) :run-invalid
                 (or (:counts-source state)
                     (not= :model-not-from-counts (get-in record [:wholeCounts :reason]))
                     (not= :model-not-from-counts (get-in verdict [:counts :reason]))
                     (not= expected certificate)) :uncertified-record)]
    (if reason
      (cond-> (assoc evidence :status :refused :reason reason
                     :withheld [:counts :carry :continuation])
        (= :finish-refused reason) (assoc :cause finished))
      (assoc evidence :certificate certificate))))

(defn score-step
  "Read one finish. Only a stopping step needs a finished run certificate."
  [state]
  (let [finish (get (:finishes state) (:t state))
        message (finish-message (:model state) finish (get-in state [:plan :leak]))]
    (if (= :refused (:status message))
      message
      (let [step (trial/step 8 state message)]
        (if (and (= :ok (:status step)) (stopped? (:state step)))
          (let [checked (certify-stop (:state step))]
            (if (= :refused (:status checked)) checked (merge step checked)))
          step)))))

(defn- stopped-scores [state checked]
  (if (= :refused (:status checked))
    checked
    (merge (if (= :stopped-by-test (:phase state))
             (scores state)
             {:status :refused :reason :plan-fuel-exhausted :trial state})
           (select-keys checked [:record :verdict :certificate]))))

(defn- score-prefix [trial]
  (let [{:keys [plan-fuel]} (:plan trial)]
    (loop [state trial remaining plan-fuel]
      (cond
        (not= :ok (:status state)) state
        (stopped? state) (stopped-scores state (certify-stop state))
        (zero? remaining) {:status :refused :reason :plan-fuel-exhausted :trial state}
        (>= (:t state) (count (:finishes state)))
        {:status :refused :reason :missing-plan-evidence :trial state}
        :else
        (let [result (score-step state)
              advanced (:state result)]
          (cond
            (not= :ok (:status result)) result
            (stopped? advanced) (stopped-scores advanced result)
            :else (recur advanced (dec remaining))))))))

(defn plan-choice
  "Score supplied point messages (SituatedPlanScores.lean:15–58). Keep
  the catalogue pin on the result, including refusals. The engine selects
  an action index. Scores and built pairs are keyed by move sequence.
  Plan fuel counts received steps separately from the enclosure budget.
  No action is enacted or handed down here."
  [trial]
  (let [result (score-prefix trial)]
    (cond-> result (:pin trial) (assoc :pin (:pin trial)))))
