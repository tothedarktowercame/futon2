(ns futon2.aif.kinds.campaign
  "Shadow/advisory campaign accounting and the explicit gate into guarded
  enactment.  Passing unit fixtures alone never grants enactment."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/advisory-campaign-v1)

(defn start [{:keys [campaign-id model-pin roster-pin gates]}]
  (if (and (string? campaign-id) (string? model-pin) (string? roster-pin)
           (integer? (:min-runs gates)) (pos? (:min-runs gates))
           (set? (:required-kinds gates)) (number? (:max-residual gates))
           (number? (:max-latency-ms gates)) (integer? (:max-record-bytes gates)))
    {:status :ready
     :campaign {:schema/id schema :campaign/id campaign-id :model-pin model-pin
                :roster-pin roster-pin :gates gates :events {}}}
    {:status :refused :reason :campaign/config}))

(defn observe [campaign event]
  (let [run-id (:run/id event)
        prior (get-in campaign [:events run-id])]
    (cond
      (not= schema (:schema/id campaign)) {:status :refused :reason :campaign/schema}
      (not (string? run-id)) {:status :refused :reason :campaign/run-id}
      (not= (:model-pin campaign) (:model-pin event))
      {:status :refused :reason :campaign/model-drift}
      (not= (:roster-pin campaign) (:roster-pin event))
      {:status :refused :reason :campaign/roster-drift}
      (not= true (:record-valid? event)) {:status :refused :reason :campaign/record-invalid}
      (and prior (= prior event)) {:status :duplicate :campaign campaign}
      prior {:status :refused :reason :campaign/changed-duplicate}
      :else {:status :observed :campaign (assoc-in campaign [:events run-id] event)})))

(defn evaluate [campaign]
  (let [events (vals (:events campaign))
        gates (:gates campaign)
        observed-kinds (set (mapcat :observed-kinds events))
        clauses {:sample-size (>= (count events) (:min-runs gates))
                 :kind-coverage (every? observed-kinds (:required-kinds gates))
                 :falsifiers (every? true? (map :falsifiers-passed? events))
                 :residual (every? #(<= (double (:max-check-residual %))
                                         (double (:max-residual gates))) events)
                 :latency (every? #(<= (double (:elapsed-ms %))
                                        (double (:max-latency-ms gates))) events)
                 :bytes (every? #(<= (:record-bytes %) (:max-record-bytes gates)) events)
                 :shadow-only (every? #(= :shadow (:mode %)) events)}
        pass? (every? true? (vals clauses))
        body {:schema/id :wm/advisory-gate-v1 :campaign/id (:campaign/id campaign)
              :model-pin (:model-pin campaign) :roster-pin (:roster-pin campaign)
              :event-digests (mapv identity/digest (sort-by :run/id events))
              :clauses clauses :pass? pass?}]
    {:status (if pass? :passed :not-ready)
     :clauses clauses :receipt (assoc body :gate-pin (identity/digest body))}))

(defn authorize
  "Create a one-dispatch guard only from a passing campaign gate and explicit
  operator authority."
  [gate-receipt {:keys [operator-authorized? selected-roster-pin
                        selected-candidate-index fitted-unit-pin dispatch-pin]}]
  (cond
    (not= true (:pass? gate-receipt)) {:status :refused :reason :enactment/gate}
    (not= true operator-authorized?) {:status :refused :reason :enactment/operator}
    (not= (:roster-pin gate-receipt) selected-roster-pin)
    {:status :refused :reason :enactment/roster-pin}
    (not (and (integer? selected-candidate-index) (string? fitted-unit-pin)
              (string? dispatch-pin)))
    {:status :refused :reason :enactment/dispatch-evidence}
    :else
    (let [body {:schema/id :wm/guarded-enactment-v1
                :campaign-gate-pin (:gate-pin gate-receipt)
                :roster-pin selected-roster-pin
                :candidate-index selected-candidate-index
                :fitted-unit-pin fitted-unit-pin :dispatch-pin dispatch-pin}]
      {:status :authorized :guard (assoc body :guard-pin (identity/digest body))})))

(defn validate-dispatch [guard actual]
  (let [clauses {:guard-intact (= (:guard-pin guard)
                                  (identity/digest (dissoc guard :guard-pin)))
                 :roster (= (:roster-pin guard) (:roster-pin actual))
                 :candidate (= (:candidate-index guard) (:candidate-index actual))
                 :fitted-unit (= (:fitted-unit-pin guard) (:fitted-unit-pin actual))
                 :dispatch (= (:dispatch-pin guard) (:dispatch-pin actual))}]
    {:valid? (every? true? (vals clauses)) :clauses clauses}))
