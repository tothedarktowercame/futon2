(ns futon2.aif.incident-report
  "Bounded, human-readable incident report producer for stopped runs."
  (:require [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.first-model-carrier :as carrier]
            [futon2.aif.load-identity :as load-identity]))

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
                     :task-station station
                     :report-path report-path
                     :report-content-digest (identity/digest content)
                     :readable-sections required-sections
                     :source-record-pin record-pin
                     :bytes byte-count}})))))
