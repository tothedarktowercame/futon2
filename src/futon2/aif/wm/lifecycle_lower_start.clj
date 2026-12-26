(ns futon2.aif.wm.lifecycle-lower-start
  "Prepared lower H=1 step-zero computation only; no enactment or acceptance."
  (:require [futon2.aif.generic.trial :as trial]
            [futon2.aif.wm.lifecycle-lower-model-input :as p2]))

(defn- step-zero-receipt? [receipt]
  (and (map? receipt)
       (try
         (and (= #{:kind} (set (keys receipt)))
              (= :nothing (:kind receipt)))
         (catch Exception _
           false))))

(defn lower-start
  "Drive stock begin and precisely the first step on a prepared P2 binding
  (separately supplied :declaration and :authority), an explicit stock
  {:kind :nothing} receipt, and explicit nonnegative stock int? fuel.

  :result retains the unmodified P2 refusal or stock return at :stage;
  :model-input is the exact P2 input sent to begin when P2 succeeds. On a
  step, :decision is the actual stock engine-action when it exists. The
  trace status preserves any non-ok stock step status, otherwise reports
  the decision status when present. Neither :ok nor a computed decision
  asserts learning, enactment, or acceptance of a finished record."
  [binding receipt fuel]
  (cond
    (not (step-zero-receipt? receipt))
    {:status :refused :stage :step-0-input :reason :invalid-step-0-receipt}

    (not (and (int? fuel) (>= fuel 0)))
    {:status :refused :stage :step-0-input :reason :invalid-fuel}

    :else
    (let [{:keys [status input] :as lowered} (p2/lower-model-input binding)]
      (if (not= :ok status)
        {:status status :stage :p2 :result lowered}
        (let [begun (trial/begin input)
              trace {:model-input input :receipt receipt :fuel fuel}]
          (if (not= :ok (:status begun))
            (assoc trace :stage :trial-begin :status (:status begun) :result begun)
            (let [result (trial/step fuel begun receipt)
                  decision (get-in result [:state :record :step 0 :engine-action])
                  status (if (and (= :ok (:status result)) (some? decision))
                           (:status decision)
                           (:status result))]
              (cond-> (assoc trace :stage :trial-step :status status :result result)
                (some? decision) (assoc :decision decision)))))))))
