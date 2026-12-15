(ns futon2.aif.kinds.observe
  "Idempotent installation boundary for the first-model carrier adapter."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.first-model-carrier :as carrier]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def state-schema :wm/kinds-observation-state-v1)
(def installation-schema :wm/adapter-installation-receipt-v1)
(def adapter-id :wm/run-to-carrier-v1)

(defn empty-state [] {:schema/id state-schema :consumptions {}})

(defn- refusal [state reason & [detail]]
  {:status :refused :reason reason :detail detail :state state})

(defn adapt-and-consume
  "Run the pure carrier and consume its output once.  INSTALLATION must carry
  code and test pins.  An identical replay returns :duplicate with unchanged
  state; a changed replay for the same run refuses."
  [state adapter-input installation]
  (cond
    (not= state-schema (:schema/id state))
    (refusal state :installation/state-schema)
    (not= installation-schema (:schema/id installation))
    (refusal state :installation/schema)
    (not= adapter-id (:adapter/id installation))
    (refusal state :installation/adapter-identity)
    (not (and (carrier/content-pin? (:code-pin installation))
              (carrier/content-pin? (:test-receipt-pin installation))))
    (refusal state :installation/pins)
    :else
    (let [input-digest (identity/digest adapter-input)
          adapted (carrier/adapt adapter-input)]
      (if (not= :ready (:status adapted))
        (refusal state :installation/adapter-refused
                 (select-keys adapted [:reason :ending-class :runtime-stage]))
        (let [observation (:observation adapted)
              run-id (:run/id observation)
              output-digest (identity/digest observation)
              previous (get-in state [:consumptions run-id])]
          (cond
            (not= run-id (get-in adapter-input [:ending :run-id]))
            (refusal state :installation/run-identity)
            (and previous (= input-digest (:input-digest previous))
                 (= output-digest (:output-digest previous)))
            {:status :duplicate :state state :receipt (:receipt previous)}
            previous
            (refusal state :installation/changed-duplicate
                     {:previous-input (:input-digest previous)
                      :new-input input-digest})
            :else
            (let [receipt {:schema/id installation-schema
                           :adapter/id adapter-id
                           :code-pin (:code-pin installation)
                           :test-receipt-pin (:test-receipt-pin installation)
                           :run/id run-id
                           :input-digest input-digest
                           :output-digest output-digest
                           :consumption {:consumer/id :wm/outer-state
                                         :run/id run-id
                                         :observation-digest output-digest
                                         :count 1}}
                  entry {:input-digest input-digest :output-digest output-digest
                         :observation observation :receipt receipt}]
              {:status :consumed
               :observation observation
               :receipt receipt
               :state (assoc-in state [:consumptions run-id] entry)})))))))
