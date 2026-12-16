(ns futon2.aif.wm.qualified-build-state
  "Qualified build-state records for M-run-produces-its-own-brief.

  A claim is a number plus a classification and a basis. Established and
  stale claims must pin a source revision; declared-unestablishable claims
  must name the missing observation instead. The validator refuses invented
  success rather than filling an absent basis."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.pprint :as pprint]
            [clojure.string :as str]
            [futon2.aif.load-identity :as load-identity])
  (:import [java.security MessageDigest]))

(load-identity/register! *ns* *file*)

(def ledger-schema :wm/qualified-build-state-ledger-v1)
(def claim-schema :wm/qualified-build-state-claim-v1)
(def observation-ledger-schema :wm/run-build-state-observations-v1)
(def observation-schema :wm/run-build-state-observation-v1)
(def classifications #{:established :stale :declared-unestablishable})

(defn- nonblank? [x]
  (and (string? x) (not (str/blank? x))))

(defn- file-sha256 [file]
  (format "%064x"
          (BigInteger. 1
                       (.digest (doto (MessageDigest/getInstance "SHA-256")
                                  (.update (java.nio.file.Files/readAllBytes
                                            (.toPath file))))))))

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

(defn validate-observation
  "Validate one run-owned measurement before classification. Observed values
  pin both the revision measured and the revision current during the run;
  unavailable values must carry an explicit reason."
  [observation]
  (let [status (:observation/status observation)
        common? (and (= observation-schema (:schema observation))
                     (nonblank? (:observation/id observation))
                     (number? (:observation/value observation))
                     (nonblank? (:observation/source observation)))
        status-valid?
        (case status
          :observed
          (and (nonblank? (:observation/observed-revision observation))
               (nonblank? (:observation/current-revision observation))
               (or (= (:observation/observed-revision observation)
                      (:observation/current-revision observation))
                   (and (number? (:observation/stale-by observation))
                        (pos? (:observation/stale-by observation))
                        (keyword? (:observation/stale-unit observation)))))

          :not-observable (keyword? (:observation/reason observation))
          false)]
    (when-not (and common? status-valid?)
      {:schema :wm/qualified-build-state-error-v1
       :kind (if (= :not-observable status)
               :not-observable-missing-reason
               :invalid-run-observation)
       :entry observation})))

(defn validate-observations [input]
  (let [observations (:observations input)
        errors (keep validate-observation observations)
        ids (map :observation/id observations)]
    (cond
      (not= observation-ledger-schema (:schema input))
      {:schema :wm/qualified-build-state-error-v1
       :kind :invalid-observation-ledger-schema}

      (not (nonblank? (:occasion/id input)))
      {:schema :wm/qualified-build-state-error-v1 :kind :occasion-id-absent}

      (seq errors)
      {:schema :wm/qualified-build-state-error-v1
       :kind :invalid-run-observations :observation-errors (vec errors)}

      (not= (count ids) (count (distinct ids)))
      {:schema :wm/qualified-build-state-error-v1
       :kind :duplicate-observation-id}

      :else input)))

(defn- observation->claim [observation]
  (let [observed (:observation/observed-revision observation)
        current (:observation/current-revision observation)
        unavailable? (= :not-observable (:observation/status observation))
        stale? (and (not unavailable?) (not= observed current))]
    {:schema claim-schema
     :build-state/id (:observation/id observation)
     :build-state/value (:observation/value observation)
     :build-state/classification (cond unavailable? :declared-unestablishable
                                       stale? :stale
                                       :else :established)
     :build-state/basis
     (if unavailable?
       {:status :absent
        :source (:observation/source observation)
        :reason (:observation/reason observation)}
       (cond-> {:status :present
                :source (:observation/source observation)
                :revision observed}
         stale? (assoc :stale/by (:observation/stale-by observation)
                       :stale/unit (:observation/stale-unit observation))))}))

(defn derive-ledger
  "Derive classifications from observed run results. The caller supplies no
  classification: equality of pinned revisions establishes a value, revision
  distance makes it stale, and explicit observation absence makes it declared
  unestablishable."
  [input]
  (let [validated (validate-observations input)]
    (if (= :wm/qualified-build-state-error-v1 (:schema validated))
      validated
      (validate-ledger
       {:schema ledger-schema
        :occasion/id (:occasion/id input)
        :claims (mapv observation->claim (:observations input))}))))

(defn produce-ledger!
  "Read run observations, derive qualified claims, and persist the ledger.
  Invalid or incomplete observations return a typed error without writing."
  [observation-path output-path]
  (let [input-file (io/file observation-path)
        result (if (.isFile input-file)
                 (derive-ledger (edn/read-string (slurp input-file)))
                 {:schema :wm/qualified-build-state-error-v1
                  :kind :observation-ledger-absent
                  :path (str observation-path)})]
    (if (= :wm/qualified-build-state-error-v1 (:schema result))
      result
      (let [output-file (io/file output-path)
            persisted (assoc result :production/source
                             {:path (.getPath input-file)
                              :sha256 (file-sha256 input-file)
                              :producer :futon2.aif.wm.qualified-build-state})]
        (io/make-parents output-file)
        (with-open [writer (io/writer output-file)]
          (binding [*out* writer]
            (pprint/pprint persisted)))
        {:schema :wm/qualified-build-state-production-v1
         :status :written
         :occasion/id (:occasion/id persisted)
         :claim-count (count (:claims persisted))
         :path (.getPath output-file)}))))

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

(defn -main [& args]
  (if (not= 2 (count args))
    (do (binding [*out* *err*]
          (println "usage: clojure -M:wm-build-state OBSERVATIONS OUTPUT"))
        (System/exit 2))
    (let [result (apply produce-ledger! args)]
      (if (= :written (:status result))
        (prn result)
        (do (binding [*out* *err*] (prn result))
            (System/exit 1))))))
