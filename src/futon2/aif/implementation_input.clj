(ns futon2.aif.implementation-input
  "Retained, diagnostic lineage for the implementing job's actual inputs."
  (:require [futon2.aif.load-identity :as load-identity])
  (:import (java.security MessageDigest)))

(load-identity/register! *ns* *file*)

(def schema :wm/diagnostic-implementation-input-v1)

(defn- sha256 [x]
  (let [bytes (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes (pr-str x) "UTF-8"))]
    (apply str (map #(format "%02x" (bit-and 0xff %)) bytes))))

(defn receipt
  [{:keys [author-job-id author-prompt construction review-job-id
           reviewer-prompt repo commit files occurrence-ids]}]
  {:schema schema
   :status :diagnostic
   :effect :none
   :author-job-id author-job-id
   :author-request-sha256 (sha256 author-prompt)
   :construction-sha256 (sha256 construction)
   :occurrence-ids (vec occurrence-ids)
   :decision-packet-sha256
   (sha256 (get-in construction [:selected-action :arrangement]))
   :review-job-id review-job-id
   :review-request-sha256 (sha256 reviewer-prompt)
   :reviewed-patch {:repo repo :commit commit :files (vec files)}
   :not-read-by [:selection :G :habit-mass :pattern-credit
                 :want-accounting :learning-update]})
