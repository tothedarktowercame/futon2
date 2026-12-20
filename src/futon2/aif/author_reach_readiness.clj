(ns futon2.aif.author-reach-readiness
  "Fail-closed, read-only admission for a planned click reaching an author."
  (:require [clojure.java.io :as io]
            [futon2.aif.load-identity :as load-identity])
  (:import (java.security MessageDigest)))

(load-identity/register! *ns* *file*)

(def schema :wm/author-reach-readiness-v1)

(defn- sha256-file [path]
  (let [bytes (java.nio.file.Files/readAllBytes (.toPath (io/file path)))
        digest (.digest (MessageDigest/getInstance "SHA-256") bytes)]
    (apply str (map #(format "%02x" (bit-and 255 %)) digest))))

(defn assess
  "Assess an inert preview packet. READY means its chosen source, constructed
  cascade, selected wants, occurrence decisions, and author seat are all
  present. The packet is evidence from preview; this function never selects,
  allocates, dispatches, or writes."
  [{:keys [outer-selection construction author-readiness] :as preview}]
  (let [target (get-in outer-selection [:selection :selected :target])
        source (:selected-source outer-selection)
        action (:selected-action construction)
        nodes (get-in action [:arrangement :nodes])
        clauses
        {:chosen-target (boolean (and (string? target) (not-empty target)))
         :source-pinned
         (try (and (string? (:path source))
                   (string? (:sha256 source))
                   (= (:sha256 source) (sha256-file (:path source))))
              (catch Throwable _ false))
         :constructed-cascade (boolean (and (map? construction) (seq nodes)))
         :occurrences-decided (boolean (and (seq nodes) (every? :occurrence-id nodes)))
         :selected-wants (boolean (seq (:want action)))
         :same-target (= target (:target action))
         :author-invoke-ready (true? (:available? author-readiness))}]
    (if (every? true? (vals clauses))
      {:schema schema :status :ready :target target :clauses clauses
       :prediction :reaches-implementing-author
       :side-effects :none}
      {:schema schema :status :refused
       :reason :author-reach-not-demonstrated
       :clauses clauses
       :preview-keys (set (keys preview))
       :side-effects :none})))
