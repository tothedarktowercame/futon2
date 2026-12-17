(ns futon2.aif.cascade-construction-policy
  "Live WM construction policy for refining a tied family of want cascades.

  The AIF scorer remains the judge.  This namespace only proposes structural
  successors justified by the retained family and current test history.  A
  proposal is never a lexical tie-break: it is appended to the family and the
  whole family is rescored."
  (:require [clojure.set :as set]
            [futon2.aif.cascade-refinement :as refinement]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.want-cascade-acceptance :as acceptance]
            [futon2.aif.want-cascade-testing :as testing]
            [futon2.aif.want-reading-policies :as reading-policies]))

(def schema :wm/live-cascade-construction-v1)

(def operations [:extend :replace :split :reconnect])

(def observation-outcomes [:stood :refuted])

(def observation-request-schema :wm/cascade-discriminating-observation-request-v1)
(def observation-receipt-schema :wm/cascade-discriminating-observation-receipt-v1)

(defn- scored [policy history]
  (assoc policy :score (acceptance/score
                        {:id (:cascade-id policy) :nodes (:nodes policy)}
                        history)))

(defn evaluate-family [family history]
  (let [family (mapv #(scored % history) family)
        eligible (remove #(contains? (:score %) :refusal) family)
        minimum (when (seq eligible) (apply min (map #(get-in % [:score :G]) eligible)))
        winners (filterv #(zero? (compare minimum (get-in % [:score :G]))) eligible)]
    (cond
      (empty? eligible) {:status :refused :reason :no-scorable-cascade}
      (= 1 (count winners)) {:status :chosen
                             :choice (:cascade-id (first winners))
                             :G minimum
                             :G-decomposition (:score (first winners))}
      :else {:status :tie :G minimum
             :tied-cascade-ids (mapv :cascade-id winners)
             :G-decompositions (mapv #(select-keys % [:cascade-id :score]) winners)})))

(defn discriminating-observations
  "Find source-grounded observations that would distinguish the tied minimum.

  This is the slow structure-learning seam, not a tie breaker.  For every
  regularity occurring in only some tied cascades and having no recorded
  trials, rescore the *same* family under one hypothetical stood/refuted
  observation. Retain only probes whose every outcome removes at least one
  tied candidate; some probes yield a strict choice immediately and others
  narrow a larger tie for the next observation. The probe eliminating the
  most candidates in its worst case is most informative, but no hypothetical
  score is enacted as though it had been observed."
  [family history tie]
  (let [tied? (set (:tied-cascade-ids tie))
        tied (filterv #(tied? (:cascade-id %)) family)
        carriers (reduce (fn [m {:keys [cascade-id nodes]}]
                           (reduce (fn [m pattern]
                                     (update m pattern (fnil conj #{}) cascade-id))
                                   m (distinct (map :pattern nodes))))
                         {} tied)
        candidates (for [[pattern ids] carriers
                         :when (and (< (count ids) (count tied))
                                    (nil? (get history pattern)))]
                     (let [counterfactuals
                           (mapv (fn [outcome]
                                   (let [next-history (assoc history pattern {outcome 1})
                                         result (evaluate-family family next-history)]
                                     {:outcome outcome
                                      :result result
                                      :strict-winner? (= :chosen (:status result))
                                      :remaining-ties (case (:status result)
                                                        :chosen 1
                                                        :tie (count (:tied-cascade-ids result))
                                                        (count tied))
                                      :progress? (or (= :chosen (:status result))
                                                     (and (= :tie (:status result))
                                                          (< (count (:tied-cascade-ids result))
                                                             (count tied))))
                                      :G-separation
                                      (when (= :chosen (:status result))
                                        (let [scores (sort (map #(get-in % [:score :G])
                                                                (map #(scored % next-history) tied)))]
                                          (- (second scores) (first scores))))}))
                                 observation-outcomes)
                           separations (keep :G-separation counterfactuals)]
                       {:pattern pattern
                        :carried-by (vec (sort ids))
                        :test-inputs (vec (for [cascade tied
                                                node (:nodes cascade)
                                                :when (= pattern (:pattern node))]
                                            node))
                        :current-history :absent
                        :counterfactuals counterfactuals
                        :distinguishes? (every? :progress? counterfactuals)
                        :worst-case-eliminated
                        (apply min (map #(- (count tied) (:remaining-ties %))
                                        counterfactuals))
                        :worst-case-separation (when (seq separations)
                                                 (apply min separations))}))]
    (->> candidates
         (filter :distinguishes?)
         (sort-by (juxt (comp - :worst-case-eliminated)
                        (comp - #(or % 0.0) :worst-case-separation)
                        :pattern))
         vec)))

(defn- successor-id [target operation nodes]
  (str target "#ref-" (name operation) "-"
       (subs (evidence/value-digest
              {:operation operation
               :nodes (mapv #(select-keys % [:row-id :pattern]) nodes)}) 0 12)))

(defn- policy [target operation nodes predecessors]
  (let [nodes (vec (distinct nodes))]
    {:cascade-id (successor-id target operation nodes)
     :wants (vec (sort (distinct (map :row-id nodes))))
     :nodes nodes
     :construction-predecessors (mapv :cascade-id predecessors)
     :required-predecessor-rows
     (set (mapcat #(map :row-id (:nodes %)) predecessors))
     :construction-operation operation}))

(defn- structurally-grounded?
  "A low G is not itself authority to change topology. REPLACE is grounded by
  its same-row substitution. EXTEND and RECONNECT require an actual shared row
  or regularity. SPLIT needs a family-level successor (all pieces together),
  which this one-candidate producer does not yet implement."
  [proposal family]
  (let [by-id (into {} (map (juxt :cascade-id identity)) family)
        predecessors (mapv by-id (:construction-predecessors proposal))
        signatures (mapv (fn [p] {:rows (set (map :row-id (:nodes p)))
                                  :patterns (set (map :pattern (:nodes p)))})
                         predecessors)
        predecessor-nodes (set (mapcat :nodes predecessors))
        introduced (remove predecessor-nodes (:nodes proposal))
        predecessor-rows (set (map :row-id predecessor-nodes))
        predecessor-patterns (set (map :pattern predecessor-nodes))
        introduced-rows (set (map :row-id introduced))
        introduced-patterns (set (map :pattern introduced))
        pair-overlap?
        (boolean
         (some true?
               (for [i (range (count signatures))
                     j (range (inc i) (count signatures))]
                 (or (seq (set/intersection (:rows (signatures i))
                                            (:rows (signatures j))))
                     (seq (set/intersection (:patterns (signatures i))
                                            (:patterns (signatures j))))))))]
    (case (:construction-operation proposal)
      :replace true
      :split false
      :extend (boolean (or (seq (set/intersection introduced-rows predecessor-rows))
                           (seq (set/intersection introduced-patterns predecessor-patterns))))
      :reconnect pair-overlap?
      false)))

(defn proposals
  "Return every legal one-step structural successor, in live-policy order.

  RECONNECT composes disjoint tied components. SPLIT isolates the row groups
  of a multi-row tied cascade. EXTEND adds one evidenced node from an untied
  cascade. REPLACE substitutes another evidenced regularity for the same row.
  Operations with no witness are absent, rather than fabricated."
  [target family tie]
  (let [by-id (into {} (map (juxt :cascade-id identity)) family)
        tied (mapv by-id (:tied-cascade-ids tie))
        tied-ids (set (:tied-cascade-ids tie))
        untied (remove #(tied-ids (:cascade-id %)) family)
        reconnect (when (< 1 (count tied))
                    [(policy target :reconnect (vec (mapcat :nodes tied)) tied)])
        split (for [p tied
                    :when (< 1 (count (distinct (map :row-id (:nodes p)))))
                    [_ nodes] (sort-by key (group-by :row-id (:nodes p)))]
                (policy target :split nodes [p]))
        extend (for [p tied, q untied, n (:nodes q)
                     :when (not (some #(= (select-keys % [:row-id :pattern])
                                          (select-keys n [:row-id :pattern]))
                                      (:nodes p)))]
                 (policy target :extend (conj (vec (:nodes p)) n) [p]))
        replacements (for [p tied, old (:nodes p), q family, n (:nodes q)
                           :when (and (= (:row-id old) (:row-id n))
                                      (not= (:pattern old) (:pattern n)))]
                       (policy target :replace
                               (mapv #(if (= % old) n %) (:nodes p)) [p]))]
    (->> (concat reconnect split extend replacements)
         (reduce (fn [m p] (assoc m (:cascade-id p) p)) {})
         vals
         (sort-by (juxt #(.indexOf operations (:construction-operation %)) :cascade-id))
         vec)))

(defn construct
  "Rescore a live family while consuming legal structural proposals.
  The returned trail is the replay payload: every evaluation retains the full
  predecessor family and G decomposition; every refinement retains operation,
  candidate and successor identity."
  [{:keys [target policies test-history budget]}]
  (refinement/run
   {:family (mapv #(scored % test-history) policies)
    :budget budget
    :evaluate #(evaluate-family % test-history)
    :refine (fn [{:keys [tie family trail]}]
              (let [probes (discriminating-observations family test-history tie)
                    used (set (keep #(get-in % [:receipt :candidate :cascade-id]) trail))
                    proposed (remove #(used (:cascade-id %))
                                     (proposals target family tie))
                    candidate (first
                               (for [proposal proposed
                                     :let [scored-proposal (scored proposal test-history)
                                           candidate-rows (set (map :row-id (:nodes proposal)))
                                           preserves-scope?
                                           (every? candidate-rows
                                                   (:required-predecessor-rows proposal))
                                           grounded? (structurally-grounded? proposal family)
                                           delta (- (get-in scored-proposal [:score :G])
                                                    (:G tie))]
                                     :when (and preserves-scope? grounded? (neg? delta))]
                                 (assoc scored-proposal
                                        :structural-hypothesis
                                        {:term :G
                                         :predicted-delta delta
                                         :basis :rescored-current-evidence})))]
                (cond
                  candidate
                  (let [candidate (assoc candidate :precedence
                                         (reading-policies/precedence
                                          {:id (:cascade-id candidate)
                                           :nodes (:nodes candidate)}
                                          target test-history))
                        successor (conj (vec family) (scored candidate test-history))]
                    {:status :refined
                     :operation (:construction-operation candidate)
                     :family successor
                     :receipt {:schema schema
                               :target target
                               :predecessor-digest (evidence/value-digest family)
                               :candidate (scored candidate test-history)
                               :successor-digest (evidence/value-digest successor)}})

                  (seq probes)
                  {:status :no-legal-refinement
                   :receipt {:schema schema
                             :target target
                             :reason :discriminating-observation-required
                             :tie-G (:G tie)
                             :probes probes
                             :family-digest (evidence/value-digest family)}}

                  :else
                  {:status :no-legal-refinement
                   :receipt {:schema schema
                             :target target
                             :reason :no-evidence-improving-structural-proposal
                             :searched-operations operations
                             :rejected-proposals
                             (mapv (fn [proposal]
                                     (let [s (scored proposal test-history)]
                                       {:operation (:construction-operation proposal)
                                        :cascade-id (:cascade-id proposal)
                                        :G (get-in s [:score :G])
                                        :delta-G (- (get-in s [:score :G]) (:G tie))}))
                                   proposed)
                             :family-digest (evidence/value-digest family)}})))}))

(defn- observation-request [target construction]
  (when-let [probe (first (get-in construction [:receipt :probes]))]
    {:schema observation-request-schema
     :target target
     :pattern (:pattern probe)
     :carried-by (:carried-by probe)
     :test-inputs (:test-inputs probe)
     :counterfactuals (:counterfactuals probe)
     :construction-receipt-digest (evidence/value-digest (:receipt construction))}))

(defn- checked-observation [request response]
  (cond
    (not (map? response))
    {:status :refused :reason :observation-response-absent}

    (not= :observed (:status response))
    {:status :refused :reason :observation-not-observed :response response}

    (not= (:pattern request) (:pattern response))
    {:status :refused :reason :observation-pattern-mismatch
     :expected (:pattern request) :actual (:pattern response)}

    (not (contains? (set observation-outcomes) (:outcome response)))
    {:status :refused :reason :observation-outcome-invalid
     :outcome (:outcome response)}

    (not (map? (:receipt response)))
    {:status :refused :reason :observation-receipt-absent}

    :else
    {:status :accepted
     :pattern (:pattern response)
     :outcome (:outcome response)
     :receipt {:schema observation-receipt-schema
               :request-digest (evidence/value-digest request)
               :producer-receipt (:receipt response)}}))

(defn checked-test-observer
  "Adapt the existing want-cascade-testing reader/checker port to the
  construction observation boundary. ASK receives the generated test prompt
  and returns {:status :ok :raw string :job-id ... :reader-seat ...}."
  [{:keys [target mission-path ask read-file allowed-roots]
    :or {read-file slurp allowed-roots []}}]
  (fn [request]
    (let [cascade {:cascade-id (str target "#tie-probe")
                   :nodes (:test-inputs request)}
          prompt (testing/test-prompt target cascade mission-path)
          reply (when (fn? ask) (ask prompt))]
      (cond
        (not (fn? ask)) {:status :refused :reason :test-reader-port-absent}
        (not= :ok (:status reply)) {:status :refused :reason :test-reader-refused
                                    :reader-response reply}
        (not (string? (:raw reply))) {:status :refused :reason :test-reader-raw-absent}
        :else
        (let [checked (testing/check-test-reply
                       cascade (:raw reply)
                       {:mission-path mission-path :read-file read-file
                        :allowed-roots allowed-roots})
              entries (filterv #(= (:pattern request) (:pattern %)) (:kept checked))
              outcomes (set (map :outcome entries))]
          (cond
            (empty? entries) {:status :refused :reason :test-reader-no-checked-entry
                              :checked checked}
            (not= 1 (count outcomes))
            {:status :refused :reason :test-reader-conflicting-outcomes
             :outcomes outcomes :checked checked}
            :else
            {:status :observed
             :pattern (:pattern request)
             :outcome (keyword (first outcomes))
             :receipt {:checker 'futon2.aif.want-cascade-testing/check-test-reply
                       :raw-sha256 (identity/sha256 (:raw reply))
                       :job-id (:job-id reply)
                       :reader-seat (:reader-seat reply)
                       :kept entries
                       :dropped (:dropped checked)}}))))))

(defn construct-with-observations
  "Run construction and, when its honest result is observation-required, use
  OBSERVE to obtain one checked stood/refuted result and replay the same family.

  OBSERVE is the effect boundary. It receives a typed request and must return
  `{:status :observed :pattern ... :outcome :stood|:refuted :receipt {...}}`.
  Hypothetical counterfactuals are never promoted to history. Every request,
  checked result, history delta and successor construction is retained."
  [{:keys [target policies test-history observation-budget observe
           persist-observation-intent] :as opts}]
  (if-not (fn? observe)
    (assoc (construct opts) :observation-loop {:status :unavailable
                                                :reason :observe-port-absent})
    (loop [history (or test-history {})
           remaining (or observation-budget 0)
           replay []]
      (let [construction (construct (assoc opts :test-history history))
            request (observation-request target construction)]
        (cond
          (or (= :chosen (:status construction)) (nil? request))
          (assoc construction :test-history history :observation-replay replay)

          (zero? remaining)
          (assoc construction :test-history history
                 :observation-replay replay
                 :observation-loop {:status :budget-exhausted
                                    :remaining-budget 0
                                    :next-request request})

          :else
          (let [intent {:dispatch/id (evidence/value-digest request)
                        :dispatch/action :observe-cascade-regularity
                        :dispatch/parameters request
                        :pre-state/version 1
                        :pre-state/digest (evidence/value-digest
                                           {:family (:family construction)
                                            :test-history history})
                        :expected/postcondition
                        {:checker 'futon2.aif.want-cascade-testing/check-test-reply
                         :pattern (:pattern request)
                         :outcome-one-of observation-outcomes}}
                intent-receipt (when (fn? persist-observation-intent)
                                 (persist-observation-intent intent))
                resume? (true? (:already-persisted? intent-receipt))
                response (when (and intent-receipt (not resume?)) (observe request))
                checked (cond
                          (nil? intent-receipt)
                          {:status :refused :reason :observation-intent-not-persisted}
                          resume?
                          {:status :refused :reason :observation-intent-awaiting-reconciliation
                           :dispatch/id (:dispatch/id intent)}
                          :else (checked-observation request response))
                event {:intent intent :intent-receipt intent-receipt
                       :request request :response response :checked checked}]
            (if-not (= :accepted (:status checked))
              (assoc construction :test-history history
                     :observation-replay (conj replay event)
                     :observation-loop checked)
              (let [pattern (:pattern checked)
                    outcome (:outcome checked)
                    next-history (update history pattern
                                         #(update (merge {:stood 0 :refuted 0} %)
                                                  outcome inc))]
                (recur next-history (dec remaining)
                       (conj replay
                             (assoc event
                                    :history-before history
                                    :history-after next-history)))))))))))
