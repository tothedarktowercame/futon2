(ns futon2.aif.roster
  "Finite provenance-bearing candidate rosters, fitted double squares, and
  exact selected/enacted identity.  Retrieval quality is not asserted here."
  (:require [clojure.set :as set]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def roster-schema :wm/candidate-roster-v1)
(def fit-schema :wm/fitted-double-square-v1)
(def cascade-schema :wm/fitted-cascade-v1)
(def required-corners #{:if :however :because :then})

(defn- refusal [reason & [detail]]
  (merge {:status :refused :reason reason} detail))

(defn build-roster
  [{:keys [bound source-pin projection-pin index-pin retrievers candidates]}]
  (cond
    (not (and (integer? bound) (pos? bound))) (refusal :roster/bound)
    (> (count candidates) bound) (refusal :roster/over-bound)
    (empty? candidates) (refusal :roster/empty)
    (not-every? string? [source-pin projection-pin index-pin]) (refusal :roster/source-pins)
    (not (and (vector? retrievers) (seq retrievers) (every? keyword? retrievers)))
    (refusal :roster/retrievers)
    (not= (count candidates) (count (set (map :pattern-id candidates))))
    (refusal :roster/duplicate-pattern)
    (not-every? #(and (keyword? (:pattern-id %)) (string? (:content-pin %))
                      (map? (:retrieval-receipt %))
                      (contains? (set retrievers) (get-in % [:retrieval-receipt :retriever]))
                      (integer? (get-in % [:retrieval-receipt :source-rank]))
                      (string? (get-in % [:retrieval-receipt :rationale]))
                      (= true (get-in % [:gate-receipt :admitted?]))
                      (string? (get-in % [:gate-receipt :reason]))) candidates)
    (refusal :roster/candidate-provenance)
    :else
    (let [body {:schema/id roster-schema :bound bound :source-pin source-pin
                :projection-pin projection-pin :index-pin index-pin
                :retrievers retrievers :candidates candidates}]
      {:status :ready :roster (assoc body :roster-pin (identity/digest body))})))

(defn fit
  "Fill every load-bearing double-square corner from pinned evidence."
  [candidate fillers]
  (let [corners (set (keys fillers))]
    (cond
      (not= required-corners corners) (refusal :fit/corners
                                               {:missing (set/difference required-corners corners)
                                                :extra (set/difference corners required-corners)})
      (not-every? (fn [[_ {:keys [value source-pin guard]}]]
                    (and (some? value) (string? source-pin) (= true guard))) fillers)
      (refusal :fit/source-or-guard)
      (not (and (keyword? (:pattern-id candidate)) (string? (:content-pin candidate))))
      (refusal :fit/pattern)
      :else
      (let [body {:schema/id fit-schema :pattern-id (:pattern-id candidate)
                  :pattern-content-pin (:content-pin candidate)
                  :fillers fillers
                  :learning-key (or (:learning-key candidate)
                                    [(:pattern-id candidate) (:content-pin candidate)])}]
        {:status :ready :application (assoc body :binding-pin (identity/digest body))}))))

(defn- acyclic? [node-ids edges]
  (loop [remaining node-ids edges edges]
    (if (empty? remaining)
      true
      (let [targets (set (map :to edges))
            roots (set/difference remaining targets)]
        (if (empty? roots)
          false
          (recur (set/difference remaining roots)
                 (remove #(contains? roots (:from %)) edges)))))))

(defn- connected? [node-ids edges]
  (if (= 1 (count node-ids))
    true
    (loop [seen #{(first node-ids)}]
      (let [next (reduce (fn [s {:keys [from to]}]
                           (cond-> s
                             (contains? seen from) (conj to)
                             (contains? seen to) (conj from))) seen edges)]
        (if (= seen next) (= seen node-ids) (recur next))))))

(defn build-cascade [applications edges]
  (let [ids (set (map :binding-pin applications))]
    (cond
      (empty? applications) (refusal :cascade/empty-roster-candidate)
      (not-every? #(= fit-schema (:schema/id %)) applications) (refusal :cascade/unfitted-node)
      (not= (count applications) (count ids)) (refusal :cascade/duplicate-node)
      (not-every? #(and (contains? ids (:from %)) (contains? ids (:to %))
                        (contains? #{:if :however :because} (:corner %))) edges)
      (refusal :cascade/edge)
      (not (acyclic? ids edges)) (refusal :cascade/cycle)
      (not (connected? ids edges)) (refusal :cascade/disconnected)
      :else
      (let [body {:schema/id cascade-schema :nodes applications :edges (vec edges)}]
        {:status :ready :cascade (assoc body :cascade-pin (identity/digest body))}))))

(defn enabled-frontier [cascade completed-binding-pins]
  (let [done (set completed-binding-pins)
        prerequisites (group-by :to (:edges cascade))]
    (->> (:nodes cascade)
         (remove #(contains? done (:binding-pin %)))
         (filter #(every? (fn [edge] (contains? done (:from edge)))
                          (get prerequisites (:binding-pin %) [])))
         (mapv :binding-pin))))

(defn select [roster candidate-index]
  (if (and (= roster-schema (:schema/id roster))
           (integer? candidate-index) (<= 0 candidate-index)
           (< candidate-index (count (:candidates roster))))
    {:status :ready
     :selection {:roster-pin (:roster-pin roster) :candidate-index candidate-index
                 :candidate (get (:candidates roster) candidate-index)}}
    (refusal :selection/not-in-fixed-roster)))

(defn enact [selection fitted-unit]
  (let [candidate (:candidate selection)
        fitted-pattern (if (= cascade-schema (:schema/id fitted-unit))
                         (set (map :pattern-id (:nodes fitted-unit)))
                         #{(:pattern-id fitted-unit)})]
    (cond
      (not (string? (:roster-pin selection))) (refusal :enactment/roster-pin)
      (not (contains? fitted-pattern (:pattern-id candidate)))
      (refusal :enactment/selected-binding-mismatch)
      :else
      {:status :ready
       :receipt {:schema/id :wm/enacted-binding-v1
                 :roster-pin (:roster-pin selection)
                 :candidate-index (:candidate-index selection)
                 :pattern-id (:pattern-id candidate)
                 :fitted-unit-pin (or (:cascade-pin fitted-unit) (:binding-pin fitted-unit))}})))

(defn learning-label
  "Keep retrieval relevance, fitting, and enacted efficacy separate."
  [{:keys [retrieval fit efficacy]}]
  (if (and (contains? #{:best :multiple :none :ambiguous} retrieval)
           (contains? #{:fitted :adapted :rejected} fit)
           (contains? #{:effective :ineffective :not-enacted} efficacy)
           (or (not= fit :rejected) (= efficacy :not-enacted)))
    {:status :ready :labels {:retrieval retrieval :fit fit :efficacy efficacy}}
    (refusal :learning/labels)))
