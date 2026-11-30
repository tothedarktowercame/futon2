(ns futon2.aif.full-loop-enactment
  "Immutable habit-join records emitted by completed full-loop clicks."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [futon2.data-paths :as data-paths]
            [futon2.aif.interpretation-evidence :as evidence]
            [futon2.aif.temporal-update :as temporal-update]))

(def default-record-dir
  (data-paths/path "wm-interpretations/flights/full-loop-enactments"))

(defn- absent [reason & [detail]]
  (cond-> {:status :absent :reason reason}
    detail (assoc :detail detail)))

(defn- digest [^bytes bytes]
  (evidence/sha256 bytes))

(defn- read-d-task [{:keys [path sha256] :as ref}]
  (if-not (and (string? path) (string? sha256))
    (absent :d-task-reference-incomplete {:reference ref})
    (try
      (let [file (io/file path)
          bytes (java.nio.file.Files/readAllBytes (.toPath file))
          actual (digest bytes)]
        (if (not= sha256 actual)
        (absent :d-task-reference-sha256-mismatch {:path path :expected sha256 :actual actual})
          {:record (edn/read-string {:default tagged-literal} (String. bytes "UTF-8"))}))
      (catch Throwable e
        (absent :d-task-record-unreadable {:path path :message (ex-message e)})))))

(defn- record-id [run-id click candidate]
  (str "full-loop-" (subs (evidence/sha256 (.getBytes (pr-str [run-id click candidate]) "UTF-8")) 0 24)))

(defn publish!
  "Publish the one immutable join record for a completed full-loop click.
   OPTS admits :record-dir and a two-argument :publish-fn for bounded tests."
  [{:keys [record-dir publish-fn] :as _opts} run-record]
  (let [d-task (:d-task-enactment run-record)]
    (if-not (and (map? d-task) (map? (:source d-task)))
      (absent :no-d-task-completion)
      (let [source (:source d-task)
            read-result (read-d-task source)]
        (if-let [task (:record read-result)]
          (let [run-id (:run/id run-record)
                click (:click/id run-record)
                candidate (get-in task [:dispatch :candidate-to-minted-join :identity :id])
                policy-key (get-in run-record [:selection-event :policy-key])
                action-id (:action/id task)
                transition-id (:transition/id task)
                agent (get-in task [:author-job :agent-id])
                job (get-in task [:author-job :job-id])
                completed-at (get-in run-record [:registered-run/timing :finished-at])
                missing (vec (keep (fn [[k v]] (when (nil? v) k))
                                   [[:run/id run-id] [:click click] [:candidate candidate]
                                    [:policy-key policy-key] [:action/id action-id]
                                    [:transition/id transition-id] [:author-agent agent]
                                    [:author-job job] [:completed-at completed-at]]))]
            (if (seq missing)
              (absent :enactment-identity-missing {:missing missing})
              (let [id (record-id run-id click candidate)
                    record {:schema :wm/enactment-v1
                            :enactment/id id
                            :run/id run-id
                            :click click
                            :candidate candidate
                            :policy-key policy-key
                            :action/id action-id
                            :transition/id transition-id
                            :d-task-enactment (select-keys source [:path :sha256])
                            :author {:agent agent :job job}
                            :completed-at completed-at
                            :wc-verdict (absent :not-computed-for-full-loop)
                            :operator-answer (absent :not-reviewed)
                            :use-logged (absent :no-use-record)}
                    target (io/file (or record-dir default-record-dir) (str id ".edn"))]
                (try
                  (let [published ((or publish-fn
                                       (fn [path value]
                                         (temporal-update/publish! path value nil nil)))
                                   target record)
                        receipt (:receipt published)]
                    (if (and (map? (:record published))
                             (= record (dissoc (:record published) :temporal-receipt)))
                      (let [path (or (:record-path receipt) (.getCanonicalPath target))
                            bytes (java.nio.file.Files/readAllBytes (.toPath (io/file path)))]
                        {:path path :sha256 (or (:digest receipt) (digest bytes))})
                      (absent :enactment-publication-failed
                              {:publication (select-keys published [:receipt])})))
                  (catch Throwable e
                    (absent :enactment-publication-failed {:message (ex-message e)}))))))
          read-result)))))
