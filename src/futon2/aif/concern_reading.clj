(ns futon2.aif.concern-reading
  "Record-only reader handoff for one mission concern.

  The boundary asks one seat, mechanically checks its concern graph, builds a
  concern record, and pins the resulting manifest. Nothing here is called by
  the click path."
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.concern-graph :as concern-graph]
            [futon2.aif.concern-record :as concern-record]
            [futon2.aif.handoff-contract :as handoff]
            [futon2.aif.mission-hole-wants :as mhw])
  (:import [java.time Instant]))

(def ^:private pack-resource "wm/concern/pack-v2.json")
(def ^:private reader-resource "wm/concern/concern-reader-v1.md")

(def reader-contract
  (handoff/contract
   {:id :wm/concern-reading
    :version 1
    :response {:mints [] :statements []}
    :validator {:id :concern-graph/check :version 1}}))

(defn- card? [token]
  (contains? #{"benefit" "capability" "gap"} (:kind token)))

(defn prompt-inputs
  "Render the complete card vocabulary, compact other tokens, and numbered
  mission text that are inlined into the reader prompt."
  [pack mission-text]
  (let [cards (filterv card? (:tokens pack))
        other-tokens (mapv #(select-keys % [:id :name])
                           (remove card? (:tokens pack)))
        numbered (->> (str/split-lines (str mission-text))
                      (map-indexed (fn [i line] (str (inc i) ": " line)))
                      (str/join "\n"))]
    (str "BENEFIT, CAPABILITY, AND GAP CARDS (JSON, FULL):\n"
         (json/generate-string cards {:pretty true})
         "\n\nOTHER TOKENS (JSON, ID AND NAME ONLY):\n"
         (json/generate-string other-tokens {:pretty true})
         "\n\nMISSION TEXT (1-BASED LINE NUMBERS):\n"
         numbered)))

(defn reader-prompt
  "The full brief-mode prompt, including a format complaint on the one allowed
  correction round."
  [{:keys [prompt format-correction]}]
  (str prompt
       (when format-correction
         (str "\n\nYour previous reply was not one JSON object ("
              (:parser-error format-correction)
              "). Reply with exactly one JSON object and nothing else."))))

(defn- load-inputs []
  (let [pack-text (slurp (io/resource pack-resource))]
    {:pack-text pack-text
     :pack (json/parse-string pack-text true)
     :instructions (slurp (io/resource reader-resource))}))

(defn concern-prompt
  "Return the exact brief-mode prompt used to read TARGET's concern."
  [target mission-text]
  (let [{:keys [pack instructions]} (load-inputs)
        inputs (prompt-inputs pack mission-text)]
    (str (when-not (str/blank? (str target))
           (str "Requisition: " target " — War Machine concern reading\n\n"))
         instructions "\n\n" inputs "\n\n"
         (handoff/prompt-block reader-contract))))

(defn- graph-reply? [value]
  (and (map? value) (vector? (:mints value)) (vector? (:statements value))))

(defn- dispatch-reader!
  [reader-contact reader-seat prompt]
  (let [request {:kind :concern-reading :target "concern" :prompt prompt}
        formatted (when (fn? reader-contact)
                    (handoff/contact-with-format-correction
                     {:contact reader-contact
                      :request request
                      :decode handoff/response-map}))
        exchange (handoff/exchange
                  {:contact (when formatted (constantly (:response formatted)))
                   :request request
                   :decode handoff/response-json-object
                   :validate (fn [value]
                               (when-not (graph-reply? value)
                                 (throw (ex-info "reply is not a concern graph" {:reply value})))
                               value)})
        raw (some-> formatted :response handoff/response-payload)]
    {:seat reader-seat
     :job-id (:job-id exchange)
     :exchange exchange
     :raw-reply (when (string? raw) raw)
     :format-correction (:format-correction formatted)}))

(defn- failure-reason [exchange]
  (cond
    (= :not-contacted (:status exchange)) :not-contacted
    (= :response-invalid (:reason exchange)) :reply-unparseable
    :else :reader-handoff-refused))

(defn- write-manifest!
  [dir manifest]
  (let [content (str (pr-str manifest) "\n")
        sha (identity/sha256 content)
        file (io/file dir (str "concern-" sha ".edn"))]
    (.mkdirs (.getParentFile file))
    (spit file content)
    {:status :ok :path (.getCanonicalPath file) :sha256 sha :manifest manifest}))

(defn read-concern!
  "Ask a reader for one target concern, check it, build the record, and pin it.

  Reader transport and parse failures are persisted as typed statement
  absences; checklist wants are still formed from the supplied mission text."
  [{:keys [target mission-text source reader-contact reader-seat manifest-dir as-of
           reader-raw-reply reader-job-id focus-manifest focus-manifest-pin
           area-row relation giraffe-entry]
    :or {reader-seat "猴-1"}
    :as _opts}]
  (let [{:keys [pack-text pack]} (load-inputs)
        ;; Kimi seats refuse a call with no requisition line (the designated
        ;; reader 猴-1 is a Kimi seat since 2026-12-03); the target is the mission.
        prompt (concern-prompt target mission-text)
        prompt-sha (identity/sha256 prompt)
        pack-sha (identity/sha256 pack-text)
        raw-dispatch (if (some? reader-raw-reply)
                       {:seat reader-seat :job-id reader-job-id
                        :raw-reply reader-raw-reply
                        :exchange (if-let [value (handoff/response-json-object reader-raw-reply)]
                                    (if (graph-reply? value)
                                      {:status :validated :value value}
                                      {:status :refused :reason :response-invalid})
                                    {:status :refused :reason :response-invalid})}
                       (dispatch-reader! reader-contact reader-seat prompt))
        exchange (:exchange raw-dispatch)
        graph (when (= :validated (:status exchange)) (:value exchange))
        checked (when graph (concern-graph/check pack mission-text graph))
        statement (if checked
                    (concern-graph/statement-part
                     {:reader reader-seat
                      :pack-sha256 pack-sha
                      :mission-sha256 (:sha256 source)
                      :checked checked})
                    {:status :absent :reason (failure-reason exchange)})
        record (concern-record/build
                {:target target
                 :focus-manifest focus-manifest
                 :focus-manifest-pin focus-manifest-pin
                 :area-row area-row
                 :relation relation
                 :giraffe-entry giraffe-entry
                 :statement statement
                 :checkbox-rows (mhw/checkbox-rows target mission-text)
                 :source source})
        raw (:raw-reply raw-dispatch)
        manifest {:schema :wm/concern-manifest-v1
                  :as-of (or as-of (str (Instant/now)))
                  :record record
                  :reader {:seat reader-seat
                           :job-id (:job-id raw-dispatch)
                           :prompt-sha256 prompt-sha
                           :pack-sha256 pack-sha
                           :raw-reply raw
                           :raw-reply-sha256 (when raw (identity/sha256 raw))
                           :dropped (or (:dropped checked) [])}}]
    (write-manifest! manifest-dir manifest)))

(defn replay
  "Read a pinned concern manifest and return only its concern record."
  [path]
  (:record (edn/read-string (slurp path))))
