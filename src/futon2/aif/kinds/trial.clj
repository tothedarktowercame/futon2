(ns futon2.aif.kinds.trial
  "Pure lifecycle for one kinds trial.  Events are replayable; the stopping
  value is recomputed from the stored smoothed estimate rather than trusted
  as an assertion from the caller."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/kinds-trial-v1)

(defn- refusal [trial reason & [detail]]
  {:status :refused :reason reason :detail detail :trial trial})

(defn open
  [{:keys [trial-id horizon model-pin roster-pin policy-pin stop-test]}]
  (cond
    (not (string? trial-id)) {:status :refused :reason :trial/identity}
    (not (and (integer? horizon) (pos? horizon))) {:status :refused :reason :trial/horizon}
    (not-every? string? [model-pin roster-pin policy-pin]) {:status :refused :reason :trial/pins}
    (not (and (= :completion-residual (:kind stop-test))
              (integer? (:state-index stop-test))
              (number? (:bound stop-test))
              (<= 0 (:bound stop-test))))
    {:status :refused :reason :trial/stop-test}
    :else
    {:status :ready
     :trial {:schema/id schema :trial/id trial-id :horizon horizon
             :model-pin model-pin :roster-pin roster-pin :policy-pin policy-pin
             :stop-test stop-test :status :open :steps []}}))

(defn completion-residual [smoothed state-index]
  (- 1.0 (double (get smoothed state-index -1.0))))

(defn append-step
  "Append the next epoch.  The caller may record its test value, but it must
  equal the value recomputed here from the smoothed state estimate."
  [trial {:keys [epoch model-pin roster-pin policy-pin smoothed test-value] :as step}]
  (let [expected (count (:steps trial))
        prior (get-in trial [:steps epoch])
        input-digest (identity/digest step)
        state-index (get-in trial [:stop-test :state-index])
        computed (when (vector? smoothed) (completion-residual smoothed state-index))]
    (cond
      (not= schema (:schema/id trial)) (refusal trial :trial/schema)
      (not= :open (:status trial)) (refusal trial :trial/not-open)
      (and (< epoch expected) (= (:input-digest prior) input-digest))
      {:status :duplicate :trial trial}
      (< epoch expected) (refusal trial :trial/changed-duplicate)
      (not= epoch expected) (refusal trial :trial/epoch)
      (not= model-pin (:model-pin trial)) (refusal trial :trial/model-drift)
      (not= roster-pin (:roster-pin trial)) (refusal trial :trial/roster-drift)
      (not= policy-pin (:policy-pin trial)) (refusal trial :trial/policy-drift)
      (not (and (vector? smoothed) (seq smoothed)
                (every? #(and (number? %) (<= 0 % 1)) smoothed)))
      (refusal trial :trial/smoothed)
      (not (and (number? test-value) (< (Math/abs (- computed test-value)) 1.0e-12)))
      (refusal trial :trial/stop-evidence {:recorded test-value :computed computed})
      :else
      (let [stop? (<= computed (double (get-in trial [:stop-test :bound])))
            horizon? (= (inc epoch) (:horizon trial))
            stored (assoc step :computed-test-value computed :input-digest input-digest
                          :step-digest (identity/digest (dissoc step :step-digest)))
            next (-> trial (update :steps conj stored)
                     (assoc :status (if (or stop? horizon?) :stopped :open)
                            :stop-reason (cond stop? :test horizon? :horizon :else nil)
                            :stop-epoch (when (or stop? horizon?) epoch)))]
        {:status :accepted :trial next}))))

(defn close
  "Close a stopped trial atomically around its learning and carry receipts."
  [trial {:keys [learning-receipt carry-receipt incident-receipt]}]
  (cond
    (not= :stopped (:status trial)) (refusal trial :trial/not-stopped)
    (not (map? learning-receipt)) (refusal trial :trial/learning-required)
    (not (map? carry-receipt)) (refusal trial :trial/carry-required)
    (and (= :horizon (:stop-reason trial)) (not (map? incident-receipt)))
    (refusal trial :trial/incident-required)
    :else
    (let [closed (assoc trial :status :closed
                        :learning-receipt learning-receipt
                        :carry-receipt carry-receipt
                        :incident-receipt incident-receipt)]
      {:status :closed
       :trial (assoc closed :trial-digest (identity/digest closed))})))

(defn replay [opening steps closing]
  (let [opened (open opening)]
    (if (not= :ready (:status opened))
      opened
      (let [advanced (reduce (fn [r step]
                               (if (= :refused (:status r))
                                 (reduced r)
                                 (append-step (:trial r) step)))
                             {:status :accepted :trial (:trial opened)} steps)]
        (if (= :refused (:status advanced))
          advanced
          (close (:trial advanced) closing))))))
