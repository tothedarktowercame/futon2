(ns futon2.aif.incident-report
  "Bounded, human-readable incident report producer for stopped runs."
  (:require [clojure.string :as str]
            [clojure.java.io :as io]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.first-model-carrier :as carrier]
            [futon2.aif.load-identity :as load-identity])
  (:import [java.nio.file Files StandardCopyOption]
           [java.util UUID]))

(load-identity/register! *ns* *file*)

(def schema :wm/incident-report-receipt-v1)
(def max-bytes 4096)
(def required-sections [:station :cause :needed-outside :paths])

(defn- refusal [reason & [detail]]
  (merge {:status :refused :reason reason} detail))

(defn- nonblank [x]
  (when (and (string? x) (not (str/blank? x))) x))

(defn produce
  "Produce report content and a receipt.  CALLER persists CONTENT at
  REPORT-PATH and replaces :report-content-digest with the resulting content
  pin before installation.  The producer never embeds the referenced record."
  [{:keys [run-id failure record-pin record-path full-causes-path
           needed-outside report-path]}]
  (let [stage (:stage failure)
        station (carrier/stage->station stage)
        cause (or (nonblank (:error failure))
                  (some-> (:kind failure) name (str/replace "-" " ")))
        needed (nonblank needed-outside)]
    (cond
      (not (string? run-id)) (refusal :incident/run-identity)
      (not (carrier/content-pin? record-pin)) (refusal :incident/record-pin)
      (not (map? failure)) (refusal :incident/failure-required)
      (nil? stage) (refusal :incident/stage-required)
      (nil? station) (refusal :incident/stage-unmapped {:runtime-stage stage})
      (nil? cause) (refusal :incident/cause-required)
      (nil? needed) (refusal :incident/needed-outside-required)
      (not-every? nonblank [record-path full-causes-path report-path])
      (refusal :incident/paths-required)
      :else
      (let [content (str "Station: " (name station) ".\n"
                         "Cause: " cause "\n"
                         "Needed outside: " needed "\n"
                         "Run record: " record-path "\n"
                         "Full causes: " full-causes-path "\n")
            byte-count (count (.getBytes content java.nio.charset.StandardCharsets/UTF_8))]
        (if (> byte-count max-bytes)
          (refusal :incident/report-too-large {:bytes byte-count :limit max-bytes})
          {:status :ready
           :content content
           :receipt {:schema/id schema
                     :run/id run-id
                     :failure-kind (:kind failure)
                     :runtime-stage stage
                     :stage-source :supplied
                     :task-station station
                     :report-path report-path
                     :report-content-digest (identity/digest content)
                     :readable-sections required-sections
                     :source-record-pin record-pin
                     :bytes byte-count}})))))

(defn- write-new! [path content]
  (io/make-parents path)
  (let [target (io/file path)
        bytes (.getBytes content java.nio.charset.StandardCharsets/UTF_8)
        tmp (io/file (str path "." (UUID/randomUUID) ".tmp"))]
    (try
      (with-open [out (io/output-stream tmp)] (.write out bytes))
      (Files/move (.toPath tmp) (.toPath target) (make-array StandardCopyOption 0))
      {:path (.getCanonicalPath target) :sha256 (identity/digest content)}
      (finally (Files/deleteIfExists (.toPath tmp))))))

(def renderer-default-stage :selection)

(defn persist-refusal!
  "Persist a bounded report for a canonical-click refusal.  The selection
  record remains the source; the report contains paths and pins, not copies."
  [{:keys [run-id click-id record-ref report-dir reason stage] :as refusal}]
  (let [record-file (some-> (:path record-ref) io/file)
        source-valid? (and record-file (.isFile record-file)
                           (= (:sha256 record-ref)
                              (load-identity/sha256
                               (Files/readAllBytes (.toPath record-file)))))
        safe-id (when (and (string? click-id)
                           (re-matches #"[A-Za-z0-9._-]+" click-id)) click-id)
        report-path (when safe-id (str (io/file report-dir (str "incident-" safe-id ".md"))))
        receipt-path (when report-path (str report-path ".receipt.edn"))
        failure (merge {:kind (or reason :click-refused)}
                       (if (some? stage)
                         {:stage stage}
                         {:stage renderer-default-stage
                          :error (str "Canonical click refused: " (name (or reason :unknown)))})
                       (select-keys refusal [:refusal-case :error :cause]))
        built (produce {:run-id run-id
                        :failure failure
                        :record-pin record-ref
                        :record-path (:path record-ref)
                        :full-causes-path (:path record-ref)
                        :needed-outside "Inspect the pinned record and repair the machine externally before retrying."
                        :report-path report-path})]
    (if-not source-valid?
      {:status :refused :reason :incident/source-pin-invalid}
      (if-not (= :ready (:status built))
      built
      (try
        (let [report-ref (write-new! report-path (:content built))
              receipt (merge (:receipt built)
                             (select-keys refusal [:refusal-case :error :cause])
                             {:report-ref report-ref
                              :prospective? true
                              :stage-source (if (some? stage) :supplied :renderer-default)})
              receipt-ref (write-new! receipt-path (str (pr-str receipt) "\n"))]
          {:status :written :report report-ref :receipt receipt-ref})
        (catch java.nio.file.FileAlreadyExistsException _
          {:status :refused :reason :incident/already-exists}))))))
