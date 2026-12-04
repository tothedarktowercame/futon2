(ns pattern-use
  "Command-line PUR: record use of a recruited pattern toward one mission row."
  (:require [clojure.edn :as edn]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.pattern-application :as application]
            [futon2.aif.row-id :as row-id])
  (:import [java.time Instant]))

(def usage
  "usage: clojure -M scripts/pattern_use.clj --manifest PATH --row ROW --pattern ID --outcome applied|adapted|rejected|obvious --witness TEXT --by AGENT-ID [--prediction-error TEXT]... [--dir DIR]")

(def ^:private valued-options
  #{"--manifest" "--row" "--pattern" "--outcome" "--witness" "--by"
    "--prediction-error" "--dir"})

(defn- parse-args [args]
  (loop [remaining args parsed {:prediction-errors []}]
    (if (empty? remaining)
      parsed
      (let [[option value & more] remaining]
        (when-not (and (contains? valued-options option) (some? value))
          (throw (ex-info usage {:exit 2 :usage true})))
        (recur more
               (case option
                 "--manifest" (assoc parsed :manifest value)
                 "--row" (assoc parsed :row-text value)
                 "--pattern" (assoc parsed :pattern value)
                 "--outcome" (assoc parsed :outcome value)
                 "--witness" (assoc parsed :witness value)
                 "--by" (assoc parsed :by value)
                 "--prediction-error" (update parsed :prediction-errors conj value)
                 "--dir" (assoc parsed :dir value)))))))

(defn- row-patterns [manifest event]
  (let [mission (get-in manifest [:record :target])]
    (->> (get-in manifest [:record :wants])
         (filter (fn [want]
                   (= (:row-id event)
                      (or (:row-id want)
                          (when-let [text (or (:text want) (:row-text want))]
                            (row-id/row-id mission text))))))
         (mapcat :recruited)
         (keep :pattern)
         vec)))

(defn command
  "Run ARGS without exiting. Returns {:exit N :result MAP}; NOW is injectable."
  ([args] (command args #(str (Instant/now))))
  ([args now]
   (try
     (let [{:keys [manifest row-text pattern outcome witness by prediction-errors dir]}
           (parse-args args)]
       (when-not (every? some? [manifest row-text pattern outcome witness by])
         (throw (ex-info usage {:exit 2 :usage true})))
       (let [manifest-text (slurp manifest)
             manifest-value (edn/read-string manifest-text)
             event (application/event
                    {:mission (get-in manifest-value [:record :target])
                     :row-text row-text :pattern pattern :outcome outcome
                     :manifest-sha (identity/sha256 manifest-text)
                     :witness witness :by by :at (now)
                     :prediction-errors prediction-errors})
             destination (or dir (str (System/getProperty "user.home")
                                      "/storage/cascade-live/pattern-applications"))]
         (try
           (let [recorded (application/record! destination manifest-value event)]
             {:exit 0
              :result (assoc (select-keys recorded [:status :path]) :row-id (:row-id event))})
           (catch clojure.lang.ExceptionInfo e
             (let [reason (:refusal (ex-data e))]
               {:exit 1
                :result (cond-> {:status :refused :refusal reason}
                          (= :not-recruited reason)
                          (assoc :recruited-for-row (row-patterns manifest-value event)))})))))
     (catch clojure.lang.ExceptionInfo e
       (if (:usage (ex-data e))
         {:exit 2 :usage usage}
         {:exit 1 :result {:status :refused :refusal (:refusal (ex-data e))}}))
     (catch Throwable _
       {:exit 2 :usage usage}))))

(defn -main [& args]
  (let [{:keys [exit result usage]} (command args)]
    (println (or (some-> result pr-str) usage))
    (System/exit exit)))

(when-not (System/getProperty "futon2.test-run")
  (apply -main *command-line-args*))
