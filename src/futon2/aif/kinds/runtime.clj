(ns futon2.aif.kinds.runtime
  "Pure orchestration of the first aligned shadow path.  All component state
  changes are returned together only after carrier adaptation, complete record
  checking, outer-consumption attachment, campaign observation, and CAS close
  have succeeded."
  (:require [futon2.aif.kinds.campaign :as campaign]
            [futon2.aif.kinds.observe :as observe]
            [futon2.aif.kinds.record :as record]
            [futon2.aif.kinds.store :as store]
            [futon2.aif.load-identity :as load-identity]
            [futon2.aif.outer-state :as outer]
            [futon2.aif.wm-profile :as wm-profile]))

(load-identity/register! *ns* *file*)

(defn- refusal [reason & [detail]]
  {:status :refused :reason reason :detail detail})

(defn process-shadow
  [{:keys [adapter-state outer-state campaign store-state]}
   {:keys [adapter-input installation record epsilon measurement]}]
  (let [adapted (observe/adapt-and-consume adapter-state adapter-input installation)
        run-id (get-in adapted [:receipt :run/id])]
    (cond
      (not (contains? #{:consumed :duplicate} (:status adapted)))
      (refusal :runtime/adapter adapted)
      (not= run-id (:run/id record)) (refusal :runtime/run-join)
      :else
      (let [checked (record/check record epsilon)]
        (if-not (:valid? checked)
          (refusal :runtime/record (:clauses checked))
          (try
            (let [attached (outer/attach-kinds-shadow outer-state adapted)
                  event {:run/id run-id :model-pin (:model-pin campaign)
                         :roster-pin (:roster-pin campaign) :record-valid? true
                         :observed-kinds (set (map :id (get-in adapted [:observation :kinds])))
                         :falsifiers-passed? true
                         :max-check-residual (:max-check-residual measurement)
                         :elapsed-ms (:elapsed-ms measurement)
                         :record-bytes (:record-bytes measurement) :mode :shadow}
                  observed (campaign/observe campaign event)
                  closed (store/close-state store-state (store/digest store-state)
                                            record epsilon)]
              (cond
                (not (contains? #{:observed :duplicate} (:status observed)))
                (refusal :runtime/campaign observed)
                (not (contains? #{:committed :duplicate} (:status closed)))
                (refusal :runtime/store closed)
                :else
                {:status :ready
                 :states {:adapter (:state adapted) :outer (:state attached)
                          :campaign (:campaign observed) :store (:state closed)}
                 :receipts {:adapter (:receipt adapted) :record checked
                            :campaign-event event :store (:receipt closed)}}))
            (catch clojure.lang.ExceptionInfo e
              (refusal :runtime/outer-attachment (ex-data e)))))))))

(defn observe-live
  "Canonical-entrypoint seam for the aligned runtime.  Invocation is recorded
  even when a legacy click cannot yet supply the complete profile and shadow
  transaction.  A ready result requires BOTH the exact three-layer WM profile
  carrier and :aligned-shadow; neither may stand in for the other.  Absence is
  typed and never replaced with fixture data."
  [opts]
  (let [profile (:wm-profile opts)
        profile-check (when profile (wm-profile/check profile))
        shadow (:aligned-shadow opts)]
    (cond
      (nil? profile)
      {:status :input-absent :reason :runtime/wm-profile-input-absent
       :invoked? true}

      (not (:valid? profile-check))
      {:status :refused :reason :runtime/wm-profile-invalid
       :profile-check profile-check :invoked? true}

      (nil? shadow)
      {:status :input-absent :reason :runtime/aligned-shadow-input-absent
       :profile-check profile-check :invoked? true}

      :else
      (let [{:keys [states input]} shadow]
        (assoc (process-shadow states input)
               :profile-check profile-check :invoked? true)))))
