(ns futon2.aif.wm-transition-learning
  "Checked B-learning receipt for each War Machine control layer.

  This records one observed transition as a count increment and binds the
  resulting table to the next decision that consumes it.  It does not choose
  state meanings or infer an unobserved transition."
  (:require [clojure.string :as str]
            [futon2.aif.action-identity :as identity]))

(def schema :wm/layer-transition-learning-v1)
(def roles #{:task-selection :cascade-construction :action-selection})

(defn- pin? [x] (and (string? x) (not (str/blank? x))))

(defn check
  [{:keys [role trial-id prior-counts observation updated-counts next-decision
           source-pin]}]
  (let [{:keys [from to weight]} observation
        cell [from to]
        expected (when (and (map? prior-counts) (number? weight))
                   (update prior-counts cell (fnil + 0) weight))
        update-pin (when (map? updated-counts) (identity/digest updated-counts))
        clauses
        {:known-role (contains? roles role)
         :trial-pinned (pin? trial-id)
         :source-pinned (pin? source-pin)
         :prior-recorded (and (map? prior-counts) (seq prior-counts)
                              (every? number? (vals prior-counts)))
         :transition-observed (and (some? from) (some? to)
                                   (number? weight) (pos? weight))
         :update-is-observation (and expected (= expected updated-counts))
         :next-decision-named (and (map? next-decision)
                                   (pin? (:trial-id next-decision)))
         :next-consumes-update (and update-pin
                                    (= update-pin
                                       (:consumed-transition-pin next-decision)))}]
    {:schema :wm/layer-transition-learning-check-v1
     :valid? (every? true? (vals clauses))
     :clauses clauses
     :update-pin update-pin}))

(defn receipt
  [record]
  (let [result (check record)]
    (when-not (:valid? result)
      (throw (ex-info "War Machine transition-learning receipt refused"
                      {:kind :wm-transition-learning/invalid
                       :check result})))
    (assoc record :schema schema :update-pin (:update-pin result))))
