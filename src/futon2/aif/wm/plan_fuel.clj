(ns futon2.aif.wm.plan-fuel
  "SituatedPlanFuel at 761fc87acf. The recorded sums are the engine's
   masses over the looked plans, with a common positive normaliser.
   Division preserves the order of the sums in PlanSearch."
  (:require [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-next-move :as next-move]
            [futon2.aif.wm.plan-split-row :as split]
            [futon2.aif.wm.plan-typing-choice :as plan]))

(defn- extend-sublists [sublists entry horizon]
  {:pre [(vector? sublists)]}
  (let [n (count sublists) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result sublists]
      (if (= i n)
        result
        (let [prefix (get sublists i)]
          (recur (inc' i)
                 (if (< (inc' (count prefix)) horizon)
                   (conj result (conj prefix entry))
                   result)))))))

(defn sublists
  "List.sublists in order, discarding lists at least as long as horizon."
  [entries horizon]
  {:pre [(vector? entries) (integer? horizon) (pos? horizon)]}
  (let [n (count entries) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result [[]]]
      (if (= i n)
        result
        (recur (inc' i) (extend-sublists result (get entries i) horizon))))))

(defn- append-suffix [ordering i result]
  {:pre [(vector? ordering) (integer? i) (<= 0 i) (<= i (count ordering))]
   :decreases (-' (count ordering) i)}
  (if (= i (count ordering))
    result
    (recur ordering (inc' i) (conj result (get ordering i)))))

(defn- insert-before [entry ordering tail result]
  {:pre [(vector? ordering) (vector? tail) (vector? result)]}
  (let [n (count ordering) i 0]
    ^{:decreases (-' n i)}
    (loop [i i prefix [] result result]
      (if (= i n)
        result
        (let [inserted (into (append-suffix ordering i (conj prefix entry)) tail)]
          (recur (inc' i) (conj prefix (get ordering i)) (conj result inserted)))))))

(defn- insert-orderings [entry orderings tail]
  {:pre [(vector? orderings) (vector? tail)]}
  (let [n (count orderings) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result []]
      (if (= i n)
        result
        (recur (inc' i) (insert-before entry (get orderings i) tail result))))))

(defn- permutation-tail [entries seen]
  {:pre [(vector? entries) (vector? seen)]
   :decreases (+' (*' (+' (count entries) (count seen))
                     (inc' (+' (count entries) (count seen))))
                 (count entries))}
  (if (empty? entries)
    []
    (let [entry (first entries)
          tail (vec (rest entries))
          orderings (into [seen] (permutation-tail seen []))]
      (into (insert-orderings entry orderings tail)
            (permutation-tail tail (into [entry] seen))))))

(defn permutations
  "Mathlib List.permutations, with the original order first."
  [entries]
  {:pre [(vector? entries)]}
  (into [entries] (permutation-tail entries [])))

(defn- entry-action [entry]
  {:pre [(map? entry)]}
  (case (:kind entry)
    :request [:fit-row (:row-id entry)]
    :question (next-move/split-action (:row-id entry))
    :split (next-move/split-action (:proposal entry))
    (if (or (nil? (:kind entry)) (= :fit (:kind entry)))
      [:type-hole (:row-id entry) (:pattern entry)]
      nil)))

(defn- fit-index [fits actions action i]
  {:pre [(vector? fits) (map? actions) (integer? i) (<= 0 i) (<= i (count fits))]
   :decreases (-' (count fits) i)}
  (when (< i (count fits))
    (let [index (get fits i)]
      (if (= action (get actions index))
        index
        (recur fits actions action (inc' i))))))

(defn- ordered-entries [entries menu]
  {:pre [(vector? entries) (vector? menu)]}
  (let [n (count entries) i 0
        indexed
        ^{:decreases (-' n i)}
        (loop [i i fits [] requests {} extras [] actions {}]
          (if (= i n)
            {:fits fits :requests requests :extras extras :actions actions}
            (let [entry (get entries i)
                  actions (assoc actions i (entry-action entry))]
              (case (:kind entry)
                :request (recur (inc' i) fits (assoc requests (:row-id entry) i) extras actions)
                (:question :split) (recur (inc' i) fits requests (conj extras i) actions)
                (recur (inc' i) (conj fits i) requests extras actions)))))
        m (count menu)]
    ^{:decreases (-' m i)}
    (loop [i i fits [] requests []]
      (if (= i m)
        {:entries (into (into fits requests) (:extras indexed)) :actions (:actions indexed)}
        (let [action (get menu i)
              kind (when (vector? action) (first action))]
          (case kind
            :type-hole (recur (inc' i) (conj fits (fit-index (:fits indexed) (:actions indexed) action 0))
                              requests)
            :fit-row (recur (inc' i) fits (conj requests (get (:requests indexed) (get action 1))))
            (recur (inc' i) fits requests)))))))

(defn- pad [ordering horizon]
  {:pre [(vector? ordering) (integer? horizon) (< (count ordering) horizon)]}
  (let [n (count ordering) i 0]
    ^{:decreases (-' horizon i)}
    (loop [i i result []]
      (if (= i horizon)
        result
        (recur (inc' i)
               (conj result (if (< i n) [:add-square (get ordering i)] [:hand-over])))))))

(defn- append-plans [orders horizon plans]
  {:pre [(vector? orders) (vector? plans)]}
  (let [n (count orders) i 0]
    ^{:decreases (-' n i)}
    (loop [i i plans plans]
      (if (= i n)
        plans
        (recur (inc' i) (conj plans (pad (get orders i) horizon)))))))

(defn- allowed-plans [saved prepared ids horizon]
  {:pre [(map? saved) (map? prepared) (vector? ids)]}
  ;; Entry indices are distinct. A padded policy determines its sublist
  ;; and permutation, so each admitted policy is generated exactly once.
  (let [subsets (sublists ids horizon)
        entries (:entries prepared)
        eligibility (:eligibility prepared)
        n (count subsets) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result []]
      (if (= i n)
        result
        (let [group (get subsets i)]
          (recur (inc' i)
                 (if (split/allowed saved entries eligibility (set group) #{})
                   (append-plans (permutations group) horizon result)
                   result)))))))

(defn- prepare [view saved candidates request chances]
  {:pre [(map? view) (map? saved)]}
  (if (seq candidates)
    (split/prepared view saved candidates request false chances)
    (plan/prepare view saved request chances)))

(defn listing
  "List allowed policies without building their transition rows or computing G."
  ([view saved horizon]
   {:pre [(map? view) (map? saved)]}
   (listing view saved horizon nil))
  ([view saved horizon chances]
   {:pre [(map? view) (map? saved)]}
   (let [candidates (next-move/extra view saved)]
     (if (:refusal candidates)
       candidates
       (let [prepared (prepare view saved candidates {:horizon horizon :stage :listing} chances)]
         (if (:refusal prepared)
           prepared
           (let [order (ordered-entries (:entries prepared) (:menu prepared))]
             (assoc (assoc (assoc order :plans (allowed-plans saved prepared (:entries order) horizon))
                           :menu (:menu prepared))
                    :candidates candidates))))))))

(defn- scan-partition [plans fuel]
  {:pre [(vector? plans) (integer? fuel) (<= 0 fuel)]}
  (let [n (count plans) i 0]
    ^{:decreases (-' n i)}
    (loop [i i looked [] left []]
      (cond
        (= i n) {:looked looked :left left}
        (< i fuel) (recur (inc' i) (conj looked (get plans i)) left)
        :else (recur (inc' i) looked (conj left (get plans i)))))))

(defn- label [fuel looked left]
  {:pre [(vector? looked) (vector? left)]}
  (cond
    (empty? left) [:complete fuel (count looked)]
    (empty? looked) [:nothing-looked-at fuel (count left)]
    :else [:best-found-within fuel (count looked) (count left)]))

(defn- translate [actions first-move]
  {:pre [(map? actions) (vector? first-move)]}
  (if (= [:hand-over] first-move) :hand-over (get actions (get first-move 1))))

(defn- plan-mass [scored first-move]
  {:pre [(map? scored) (vector? first-move)]}
  (let [index (if (= [:hand-over] first-move)
                (count (:entries scored))
                (get first-move 1))]
    (select-keys (get-in scored [:record :step 0 :engine-action :masses index]) [:lo :hi])))

(defn- sums [looked actions scored]
  {:pre [(vector? looked) (map? actions)]}
  (let [selected (:selected scored)
        leaders (if (set? selected) selected #{selected})
        n (count looked) i 0]
    ^{:decreases (-' n i)}
    (loop [i i indices #{} result [] translated []]
      (if (= i n)
        {:sums result :leaders (vec (distinct translated))}
        (let [first-move (first (get looked i))
              id (if (= [:hand-over] first-move) :hand-over (get first-move 1))]
          (if (contains? indices id)
            (recur (inc' i) indices result translated)
            (let [action (translate actions first-move)]
              (recur (inc' i) (conj indices id)
                     (conj result {:first first-move :mass (plan-mass scored first-move)})
                     (if (contains? leaders (if (= :hand-over id) first-move [:add-square id]))
                       (conj translated action)
                       translated)))))))))

(defn- scan-record [listing partition fuel scored]
  {:pre [(map? listing) (map? partition)]}
  (let [{:keys [looked left]} partition
        result (sums looked (:actions listing) scored)]
    (assoc (assoc (merge (select-keys listing [:entries :actions]) partition result)
                  :fuel fuel)
           :label (label fuel looked left))))

(defn- winning-attempts [menu winners]
  {:pre [(vector? menu) (set? winners)]}
  (let [n (count menu) i 0]
    ^{:decreases (-' n i)}
    (loop [i i result []]
      (if (= i n)
        result
        (let [action (get menu i)]
          (recur (inc' i)
                 (if (and (vector? action) (= :attempt-fill (first action))
                          (contains? winners action))
                   (conj result action)
                   result)))))))

(defn- exit-move [saved menu readings chances]
  {:pre [(map? saved) (vector? menu)]}
  (let [model (next-move/hole-model saved menu chances)
        hole (if (:refusal model) model (step/run-trial model))
        selected (:selected hole)
        winners (if (set? selected) selected #{selected})
        available (when (and (some? chances) (not (:refusal hole)))
                    (plan/attempts-for saved menu chances))
        attempts (when-not (or (contains? winners :stop)
                               (:refusal available)
                               (and (some? chances) (empty? available)))
                   (winning-attempts menu winners))]
    (cond
      (:refusal hole) {:refusal [:hole (:refusal hole)]}
      (:refusal available) available
      (seq attempts) {:move {:kind :act :action (first attempts) :plan-ties []
                             :hole-ties (if (< 1 (count attempts)) attempts [])}
                      :hole (:trial hole)}
      :else (let [reasons (move/reasons saved readings)]
              (if (:refusal reasons)
                reasons
                {:move {:kind :returned :reasons reasons} :hole (:trial hole)})))))

(defn- scoring-refusal [scored looked]
  (cond
    (:refusal scored) {:refusal [:plan (:refusal scored)]}
    (:reason scored) {:refusal [:plan (:reason scored)]}
    (and (seq looked) (nil? (:certificate scored))) {:refusal :missing-plan-certificate}
    :else nil))

(defn- exhaustion [view saved horizon listing partition fuel readings chances]
  {:pre [(map? view) (map? saved) (map? listing) (map? partition)]}
  (let [looked (:looked partition)
        prepared (when (seq looked)
                   (prepare view saved (:candidates listing) {:horizon horizon :looked looked} chances))
        scored (when (some? prepared) (plan/choose-trial saved prepared))
        refusal (scoring-refusal scored looked)]
    (if refusal
      refusal
      (let [exit (exit-move saved (:menu listing) readings chances)]
        (if (:refusal exit)
          exit
          (assoc (assoc exit :record (scan-record listing partition fuel scored))
                 :trial (:record scored)))))))

(defn decide
  "SituatedPlanFuel.decideMove. Caller fuel is independent of the
   engine's log/exp precision. The scan's leaders are evidence only
   until the partition is complete. Readings are not in the record."
  ([view saved patterns horizon fuel]
   {:pre [(map? view) (map? saved)]}
   (decide view saved patterns horizon fuel nil))
  ([view saved patterns horizon fuel readings]
   {:pre [(map? view) (map? saved)]}
   (cond
     (not (and (integer? fuel) (<= 0 fuel))) {:refusal :invalid-plan-fuel}
     (and (click/delivered saved) (nil? (click/save-error saved))) {:move {:kind :held-already}}
     :else
     (let [validated (plan/chances-from-readings saved [] readings)
           catalogue (if (:refusal validated) validated (move/catalogue view saved patterns))]
       (cond
         (:refusal catalogue) catalogue
         (:missing-pattern catalogue)
         (let [name (:missing-pattern catalogue)]
           {:move {:kind :missing-pattern :row (first name) :key (get name 1)}})
         :else
         (let [chances (move/decision-chances view saved readings)
               listed (if (:refusal chances) chances (listing view saved horizon chances))]
           (if (:refusal listed)
             listed
             (let [partition (scan-partition (:plans listed) fuel)]
               (if (empty? (:left partition))
                 (let [ordinary (move/decide-move view saved patterns horizon readings)]
                   (if (:refusal ordinary)
                     ordinary
                     {:move ordinary
                      :record (scan-record listed partition fuel (get-in ordinary [:decision :plan]))}))
                 (exhaustion view saved horizon listed partition fuel readings chances))))))))))

(defn- valid-trial? [record settings]
  {:pre []}
  (and (step/checkable-record? record) (map? settings) (nil? (:refusal settings))
       (= :valid (:run (engine/check-record record settings)))))

(defn- valid-exit? [view saved horizon decision readings]
  {:pre [(map? view) (map? saved) (map? decision)]}
  (let [looked (get-in decision [:record :looked])
        chances (move/decision-chances view saved readings)
        listed (listing view saved horizon chances)
        hole (next-move/hole-model saved (:menu listed) chances)
        prepared (when (seq looked)
                   (prepare view saved (:candidates listed) {:horizon horizon :looked looked} chances))]
    (and (valid-trial? (:hole decision) (step/settings-for hole))
         (if (empty? looked)
           (nil? (:trial decision))
           (valid-trial? (:trial decision) (plan/settings-for (:model prepared)))))))

(defn check
  "Replay fuel, ordering, partition and outcome, and independently check
   the certificates against the caller's readings. The record omits them.
   False for unusable readings: decide names the refusal."
  ([view saved patterns horizon fuel decision]
   {:pre [(map? view) (map? saved) (map? decision)]}
   (check view saved patterns horizon fuel decision nil))
  ([view saved patterns horizon fuel decision readings]
   {:pre [(map? view) (map? saved) (map? decision)]}
   (and (nil? (:refusal decision))
        (= decision (decide view saved patterns horizon fuel readings))
        (if (seq (get-in decision [:record :left]))
          (valid-exit? view saved horizon decision readings)
          (move/certificates-valid? view saved horizon (:move decision) readings)))))

(defn- context-actions [entries]
  (let [n (count entries)
        i 0]
    ^{:decreases (-' n i)}
    (loop [i i actions {}]
      (if (= i n)
        actions
        (recur (inc' i) (assoc actions i (entry-action (get entries i))))))))

(defn- context-listing [view saved context horizon readings]
  {:pre [(map? view) (map? saved) (map? context)]}
  (let [prepared (split/prepared-context view saved context
                                        {:horizon horizon :stage :listing} readings)]
    (if (:refusal prepared)
      prepared
      (let [entries (:entries prepared)
            indices (vec (range (count entries)))]
        {:entries indices
         :actions (context-actions entries)
         :plans (allowed-plans saved prepared indices horizon)
         :attempt-menu (:attempt-menu prepared)
         :chances (:chances prepared)}))))

(defn- scoring-request [horizon partition]
  (if (empty? (:left partition))
    horizon
    {:horizon horizon :looked (:looked partition)}))

(defn- finish-search [saved listed partition fuel scored readings]
  {:pre [(map? saved) (map? listed) (map? partition)]}
  (let [complete? (empty? (:left partition))
        result {:record (scan-record listed partition fuel scored)
                :scored scored :complete? complete?}]
    (if complete?
      result
      (let [exit (exit-move saved (:attempt-menu listed) readings (:chances listed))]
        (if (:refusal exit)
          exit
          (assoc (into result exit) :trial (:record scored)))))))

(defn search
  "SituatedRetyping.scan. Enumerate the handed catalogue in order.
   Only exhaustion chooses a move. The record omits the caller's readings."
  ([view saved context horizon fuel]
   {:pre [(map? view) (map? saved) (map? context)]}
   (search view saved context horizon fuel nil))
  ([view saved context horizon fuel readings]
   {:pre [(map? view) (map? saved) (map? context)]}
   (if (not (and (integer? fuel) (<= 0 fuel)))
     {:refusal :invalid-plan-fuel}
     (let [validated (plan/chances-from-readings saved [] readings)
           listed (if (:refusal validated) validated
                    (context-listing view saved context horizon readings))]
       (if (:refusal listed)
         listed
         (let [partition (scan-partition (:plans listed) fuel)
               looked (:looked partition)
               scored (when (seq looked)
                        (plan/choose-trial
                         saved (split/prepared-context
                                view saved context (scoring-request horizon partition) readings)))
               refusal (scoring-refusal scored looked)]
           (if refusal
             refusal
             (finish-search saved listed partition fuel scored readings))))))))

(defn check-search
  "Replay a handed search and check its certificates against rebuilt
   settings. Readings come from the caller and are omitted by the record."
  ([view saved context horizon fuel result]
   {:pre [(map? view) (map? saved) (map? context) (map? result)]}
   (check-search view saved context horizon fuel result nil))
  ([view saved context horizon fuel result readings]
   {:pre [(map? view) (map? saved) (map? context) (map? result)]}
   (let [chances (plan/chances-from-readings saved [] readings)]
     (and (nil? (:refusal chances))
          (nil? (:refusal result))
          (= result (search view saved context horizon fuel readings))
          (let [partition (:record result)
                looked (:looked partition)
                prepared (when (seq looked)
                           (split/prepared-context view saved context
                                                   (scoring-request horizon partition) readings))
                scored (:scored result)]
            (and (if (seq looked)
                   (valid-trial? (:record scored) (plan/settings-for (:model prepared)))
                   (nil? scored))
                 (or (true? (:complete? result))
                     (let [menu (click/actions view saved)
                           hole (next-move/hole-model saved menu chances)]
                       (and (valid-trial? (:hole result) (step/settings-for hole))
                            (= (:trial result) (:record scored)))))))))))
