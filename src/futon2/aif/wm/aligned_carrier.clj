(ns futon2.aif.wm.aligned-carrier
  "Pre-selection carrier for one aligned War Machine click.

  This carrier exists before any of the three trials run.  It binds the click
  identity, the two specification authorities, the exact ordered layer types,
  and the source records from which the trials must be produced.  It does not
  contain selected tasks, cascades or actions; those belong to the later trial
  receipts and completed aligned shadow."
  (:require [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.wm-profile :as profile]))

(def schema :wm/aligned-preselection-carrier-v1)
(def required-source-ids
  #{:meta-field :pattern-corpus :operator-turns})

(defn- pin? [x]
  (and (string? x) (not (str/blank? x))))

(defn- sha256-pin? [x]
  (and (string? x) (boolean (re-matches #"sha256:[0-9a-f]{64}" x))))

(defn check
  "Check the information that must be fixed before ordinary selection."
  [carrier]
  (let [authority (:authority carrier)
        sources (:sources carrier)
        clauses
        {:schema (= schema (:schema carrier))
         :run-id-pinned (pin? (:run-id carrier))
         :click-id-pinned (pin? (:click-id carrier))
         :exact-layer-types (= profile/layers (:layer-types carrier))
         :lean-authority-pinned (pin? (:lean-revision authority))
         ;; Hazel is pinned twice (Joe, 2026-12-22): the engine checkout and
         ;; the futon2 revision holding the WM rooms (holes/types/wm).
         :hazel-authority-pinned (and (pin? (:hazel-engine-revision authority))
                                      (pin? (:hazel-rooms-revision authority)))
         :exact-source-inventory (and (map? sources)
                                      (= required-source-ids (set (keys sources))))
         :source-inventory-pinned
         (boolean
          (and (map? sources)
               (= required-source-ids (set (keys sources)))
               (every? (fn [[source-id source-pin]]
                         (and (keyword? source-id) (sha256-pin? source-pin)))
                       sources)))}]
    {:schema :wm/aligned-preselection-carrier-check-v1
     :valid? (every? true? (vals clauses))
     :clauses clauses}))

(defn produce!
  "Produce a checked carrier without inventing or defaulting any input.

  The digest binds the exact checked bytes used by later trial producers."
  [{:keys [run-id click-id authority layer-types sources] :as input}]
  (let [carrier {:schema schema
                 :run-id run-id
                 :click-id click-id
                 :authority authority
                 :layer-types layer-types
                 :sources sources}
        result (check carrier)]
    (when-not (:valid? result)
      (throw (ex-info "Aligned pre-selection carrier refused"
                      {:kind :wm-aligned-carrier/invalid
                       :check result
                       :input-keys (set (keys input))})))
    (assoc carrier :carrier-digest (identity/digest carrier))))

(defn bound-to-click?
  "True only when CARRIER belongs to the exact canonical invocation."
  [carrier run-id click-id]
  (and (:valid? (check carrier))
       (= run-id (:run-id carrier))
       (= click-id (:click-id carrier))))
