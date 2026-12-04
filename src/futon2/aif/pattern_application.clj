(ns futon2.aif.pattern-application
  "Append-only, non-causal evidence that a recruited pattern was used toward a row."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.row-id :as row-id])
  (:import [java.nio.file Files StandardOpenOption]))

(def outcomes #{:applied :adapted :rejected :obvious})

(defn- refuse! [reason]
  (throw (ex-info "Pattern application refused" {:refusal reason})))

(defn event
  "Construct a non-causal application event for one stable mission row."
  [{:keys [mission row-text pattern manifest-sha outcome witness by at prediction-errors]}]
  (let [outcome (some-> outcome name keyword)
        prediction-errors (vec (or prediction-errors []))]
    (when (str/blank? (str mission)) (refuse! :mission-missing))
    (when (str/blank? (row-id/normal-text row-text)) (refuse! :row-text-missing))
    (when (str/blank? (str pattern)) (refuse! :pattern-missing))
    (when-not (contains? outcomes outcome) (refuse! :unknown-outcome))
    (when (str/blank? (str witness)) (refuse! :witness-missing))
    (when (some #(str/blank? (str %)) prediction-errors)
      (refuse! :prediction-error-blank))
    ;; Joe, 2026-12-04: a bare "rejected" could be an agent malfunction; a
    ;; rejection counts only when it says what the pattern got wrong.
    (when (and (= :rejected outcome) (empty? prediction-errors))
      (refuse! :rejected-without-reason))
    (cond-> {:schema :wm/pattern-application-v1
             :mission mission
             :row-id (row-id/row-id mission row-text)
             :row-text row-text
             :pattern pattern
             :manifest-sha manifest-sha
             :outcome outcome
             :witness witness
             :by by
             :at at}
      (seq prediction-errors) (assoc :prediction-errors prediction-errors))))

(defn- manifest-row-id [mission want]
  (or (:row-id want)
      (when-let [text (or (:row-text want) (:text want))]
        (row-id/row-id mission text))))

(defn recruited?
  "True only when MANIFEST explicitly carries enough row identity to join EVENT."
  [manifest application]
  (let [record (:record manifest)
        mission (:target record)]
    (boolean
     (and (= mission (:mission application))
          (some (fn [want]
                  (and (= (:row-id application) (manifest-row-id mission want))
                       (some #(= (:pattern application) (:pattern %))
                             (:recruited want))))
                (:wants record))))))

(defn- event-path [dir application]
  (let [hash (identity/sha256
              (identity/printed false (identity/canonical (dissoc application :at))))]
    (io/file dir (str "pattern-application-" hash ".edn"))))

(defn record!
  "Record APPLICATION once. First writing at its content identity stands."
  [dir manifest application]
  (when-not (recruited? manifest application) (refuse! :not-recruited))
  (.mkdirs (io/file dir))
  (let [file (event-path dir application)
        bytes (.getBytes (str (identity/printed false application) "\n") "UTF-8")]
    (try
      (Files/write (.toPath file) bytes
                   (into-array StandardOpenOption [StandardOpenOption/CREATE_NEW
                                                   StandardOpenOption/WRITE]))
      {:status :recorded :path (.getCanonicalPath file) :event application}
      (catch java.nio.file.FileAlreadyExistsException _
        {:status :already-recorded :path (.getCanonicalPath file)
         :event (edn/read-string (slurp file))}))))

(defn events
  "Read recorded application events from DIR, oldest :at first."
  [dir]
  (let [root (io/file dir)]
    (if-not (.exists root)
      []
      (->> (.listFiles root)
           (filter #(and (.isFile %) (str/starts-with? (.getName %) "pattern-application-")
                         (str/ends-with? (.getName %) ".edn")))
           (map #(edn/read-string (slurp %)))
           (sort-by :at)
           vec))))
