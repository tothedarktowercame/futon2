(ns futon2.aif.cascade-construction-policy
  "Live WM construction policy for refining a tied family of want cascades.

  The AIF scorer remains the judge.  This namespace only proposes structural
  successors justified by the retained family and current test history.  A
  proposal is never a lexical tie-break: it is appended to the family and the
  whole family is rescored."
  (:require [futon2.aif.cascade-refinement :as refinement]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.want-cascade-acceptance :as acceptance]
            [futon2.aif.want-reading-policies :as reading-policies]))

(def schema :wm/live-cascade-construction-v1)

(def operations [:extend :replace :split :reconnect])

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

(defn- successor-id [target operation nodes]
  (str target "#ref-" (name operation) "-"
       (subs (evidence/value-digest
              {:operation operation
               :nodes (mapv #(select-keys % [:row-id :pattern]) nodes)}) 0 12)))

(defn- policy [target operation nodes]
  (let [nodes (vec (distinct nodes))]
    {:cascade-id (successor-id target operation nodes)
     :wants (vec (sort (distinct (map :row-id nodes))))
     :nodes nodes
     :construction-operation operation}))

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
                    [(policy target :reconnect (vec (mapcat :nodes tied)))])
        split (for [p tied
                    :when (< 1 (count (distinct (map :row-id (:nodes p)))))
                    [_ nodes] (sort-by key (group-by :row-id (:nodes p)))]
                (policy target :split nodes))
        extend (for [p tied, q untied, n (:nodes q)
                     :when (not (some #(= (select-keys % [:row-id :pattern])
                                          (select-keys n [:row-id :pattern]))
                                      (:nodes p)))]
                 (policy target :extend (conj (vec (:nodes p)) n)))
        replacements (for [p tied, old (:nodes p), q family, n (:nodes q)
                           :when (and (= (:row-id old) (:row-id n))
                                      (not= (:pattern old) (:pattern n)))]
                       (policy target :replace
                               (mapv #(if (= % old) n %) (:nodes p))))]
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
              (let [used (set (keep #(get-in % [:receipt :candidate :cascade-id]) trail))
                    candidate (first (remove #(used (:cascade-id %))
                                             (proposals target family tie)))]
                (if-not candidate
                  {:status :no-legal-refinement
                   :receipt {:schema schema
                             :target target
                             :searched-operations operations
                             :family-digest (evidence/value-digest family)}}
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
                               :successor-digest (evidence/value-digest successor)}}))))}))
