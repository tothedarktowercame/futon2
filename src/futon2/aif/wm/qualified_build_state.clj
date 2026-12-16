(ns futon2.aif.wm.qualified-build-state
  "Qualified build-state records for M-run-produces-its-own-brief.

  A claim is a number plus a classification and a basis. Established and
  stale claims must pin a source revision; declared-unestablishable claims
  must name the missing observation instead. The validator refuses invented
  success rather than filling an absent basis."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def ledger-schema :wm/qualified-build-state-ledger-v1)
(def claim-schema :wm/qualified-build-state-claim-v1)
(def classifications #{:established :stale :declared-unestablishable})

(defn- nonblank? [x]
  (and (string? x) (not (str/blank? x))))

(defn- present-basis? [basis]
  (and (= :present (:status basis))
       (nonblank? (:source basis))
       (nonblank? (:revision basis))))

(defn- absent-basis? [basis]
  (and (= :absent (:status basis))
       (nonblank? (:source basis))
       (keyword? (:reason basis))))

(defn validate-claim
  "Return nil for a qualified numeric claim, otherwise a typed error.

  The classification controls the admissible basis. In particular, an
  observation that cannot be established is data only when it says why; it
  can never default to :established."
  [claim]
  (let [classification (:build-state/classification claim)
        basis (:build-state/basis claim)
        common? (and (= claim-schema (:schema claim))
                     (nonblank? (:build-state/id claim))
                     (number? (:build-state/value claim))
                     (contains? classifications classification))
        qualified? (case classification
                     :established (present-basis? basis)
                     :stale (and (present-basis? basis)
                                 (number? (:stale/by basis))
                                 (pos? (:stale/by basis))
                                 (keyword? (:stale/unit basis)))
                     :declared-unestablishable (absent-basis? basis)
                     false)]
    (when-not (and common? qualified?)
      {:schema :wm/qualified-build-state-error-v1
       :kind (if (and common? (= :declared-unestablishable classification))
               :unestablishable-missing-absence-basis
               :invalid-qualified-claim)
       :entry claim})))

(defn validate-ledger [ledger]
  (let [claims (:claims ledger)
        errors (keep validate-claim claims)
        ids (map :build-state/id claims)
        classes (set (map :build-state/classification claims))]
    (cond
      (not= ledger-schema (:schema ledger))
      {:schema :wm/qualified-build-state-error-v1 :kind :invalid-ledger-schema}

      (not (nonblank? (:occasion/id ledger)))
      {:schema :wm/qualified-build-state-error-v1 :kind :occasion-id-absent}

      (seq errors)
      {:schema :wm/qualified-build-state-error-v1 :kind :invalid-claims
       :claim-errors (vec errors)}

      (not= (count ids) (count (distinct ids)))
      {:schema :wm/qualified-build-state-error-v1 :kind :duplicate-claim-id}

      (not= classifications classes)
      {:schema :wm/qualified-build-state-error-v1
       :kind :classification-incomplete
       :missing (vec (sort (remove classes classifications)))}

      :else ledger)))

(defn load-ledger [path]
  (if (.isFile (io/file path))
    (validate-ledger (edn/read-string (slurp path)))
    {:schema :wm/qualified-build-state-error-v1
     :kind :ledger-absent :path (str path)}))

(defn render
  "Render every numeric claim with its qualification and basis."
  [ledger]
  (let [validated (validate-ledger ledger)]
    (if (= :wm/qualified-build-state-error-v1 (:schema validated))
      validated
      (str/join
       "\n"
       (concat
        [(str "## Qualified build state (occasion " (:occasion/id ledger) ")") ""]
        (for [{:keys [build-state/id build-state/value
                      build-state/classification build-state/basis]}
              (sort-by :build-state/id (:claims ledger))]
          (str "- **" id "**: " value " [" (name classification) "]\n"
               "  basis: " (:source basis)
               (if (= :present (:status basis))
                 (str " @ " (:revision basis)
                      (when (= :stale classification)
                        (str "; stale by " (:stale/by basis) " "
                             (name (:stale/unit basis)))))
                 (str "; absent because " (name (:reason basis))))))
        [""])))))
