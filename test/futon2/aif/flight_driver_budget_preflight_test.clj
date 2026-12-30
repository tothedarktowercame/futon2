(ns futon2.aif.flight-driver-budget-preflight-test
  (:require [clojure.test :refer [deftest is]]
            [cheshire.core :as json]
            [futon2.aif.flight-runner :as fr]))

(def live-click-get-body
  "{\"ordinary-click-budget\":{\"schema\":\"wm/ordinary-click-availability-v1\",\"authorization\":{\"path\":\"futon2/holes/labs/wm-contract/AUTH-ordinary-click-budget-renewal-7-2026-09-24.md\",\"sha\":\"326826ac\"},\"allocated\":168,\"consumed\":167,\"available\":1,\"unit\":\"ordinary-click\",\"ledger-source\":{\"path\":\"/home/joe/code/futon2/data/wm-ordinary-clicks/consumption.jsonl\",\"sha256\":\"57b2be80e74c2ff7fe29724e4d214948be41d600c04fe772590b3cc97485e69a\"}}}")

(defn- live-availability-fn []
  (fr/http-click-availability-fn
   {:get! (fn [] {:status 200
                  :body (json/parse-string live-click-get-body true)})}))

(deftest live-route-shape-is-readable
  (let [budget ((live-availability-fn))]
    (is (= 1 (:available budget)))
    (is (= :wm/ordinary-click-availability-v1 (:schema budget)))
    (is (= :ordinary-click (:unit budget)))))
