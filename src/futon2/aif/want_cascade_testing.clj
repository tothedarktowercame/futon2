(ns futon2.aif.want-cascade-testing
  "Pure prompt, evidence check, and history projection for recruited tests."
  (:require [cheshire.core :as json]
            [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.handoff-contract :as handoff])
  (:import [java.nio.file Path Paths]))

(def outcomes #{"stood" "refuted" "not-testable"})

(defn test-prompt
  "Ask for observations of every recruited regularity in CASCADE."
  ([target cascade] (test-prompt target cascade nil))
  ([target cascade mission-path]
  (str "Requisition: " target " — War Machine test recruited regularities\n\n"
       "For each recruited regularity below, go and look in the repositories under "
       "/home/joe/code (read-only) for what its test sentence says would be observed.\n"
       "Reply with one JSON object: {\"tests\":[{\"row\":N,\"pattern\":\"...\","
       "\"outcome\":\"stood\"|\"refuted\"|\"not-testable\",\"observation\":\"one or two sentences\","
       "\"evidence\":[{\"path\":\"/absolute/path\",\"quote\":\"verbatim text from that file\"}],"
       "\"reason\":\"required only for not-testable\"}]}\n\n"
       "Evidence must come from files other than the mission file, and a quote that also appears "
       "in the mission file does not count. Both stood and refuted "
       "need at least one evidence item. Use absolute paths and verbatim quotes. "
       "not-testable is an acceptable answer and is preferred to a guess.\n\n"
       "TEST INPUTS (JSON):\n"
       (json/generate-string
        (cond-> {:target target
                 :nodes (mapv #(select-keys % [:row :pattern :because :test]) (:nodes cascade))}
          mission-path (assoc :mission-file mission-path))
        {:pretty true}))))

(defn- normalise-space [value]
  (str/trim (str/replace (str value) #"\s+" " ")))

(defn- path-of [value]
  (when (string? value)
    (try (.normalize (Paths/get value (make-array String 0)))
         (catch Throwable _ nil))))

(defn- resolved
  "PATH with symbolic links followed when it exists on disk, else PATH as normalised.
  Without this a link under an allowed root can point at the mission file or outside the roots."
  [^Path path]
  (when path
    (try (.toRealPath path (make-array java.nio.file.LinkOption 0))
         (catch Throwable _ path))))

(defn- under-root? [^Path path root]
  (when-let [root-path (resolved (path-of root))]
    (.startsWith path root-path)))

(defn- evidence-result [evidence mission-path mission-text allowed-roots read-file]
  (let [stated (path-of (:path evidence))
        path (resolved stated)
        mission (resolved (path-of mission-path))
        quote (normalise-space (:quote evidence))]
    (cond
      (or (nil? stated) (not (.isAbsolute stated))) {:reason :path-outside-roots}
      (not-any? #(under-root? path %) allowed-roots) {:reason :path-outside-roots}
      (= path mission) {:reason :evidence-is-the-mission}
      (< (count quote) 20) {:reason :quote-too-short}
      ;; A copy of the mission, or a file that repeats its wording, is not an
      ;; observation from outside it.
      (and mission-text (str/includes? mission-text quote)) {:reason :quote-is-in-the-mission}
      :else
      (try
        (let [text (read-file (str path))]
          (if (str/includes? (normalise-space text) quote)
            {:evidence (assoc evidence :path (str path)
                              :sha256 (identity/sha256 (str text)))}
            {:reason :quote-not-found}))
        (catch Throwable _ {:reason :file-unreadable})))))

(defn- check-entry [entry mission-path mission-text allowed-roots read-file]
  (let [outcome (:outcome entry)]
    (cond
      (not (contains? outcomes outcome)) {:reason :unknown-outcome}
      (= "not-testable" outcome)
      (if (str/blank? (str (:reason entry)))
        {:reason :no-reason}
        {:entry entry})
      (empty? (:evidence entry)) {:reason :no-evidence}
      :else
      (let [results (mapv #(evidence-result % mission-path mission-text allowed-roots read-file)
                          (:evidence entry))]
        (if-let [bad (first (filter :reason results))]
          bad
          {:entry (assoc entry :evidence (mapv :evidence results))})))))

(defn check-test-reply
  "Validate RAW-REPLY against CASCADE and evidence-access options."
  [cascade raw-reply {:keys [mission-path read-file allowed-roots]
                      :or {read-file slurp allowed-roots []}}]
  (let [reply (handoff/response-json-object raw-reply)]
    (if-not (and (map? reply) (vector? (:tests reply)))
      {:kept [] :dropped [] :status :unparseable}
      (let [nodes (set (map (juxt :row :pattern) (:nodes cascade)))
            mission-text (when mission-path
                           (try (normalise-space (read-file (str mission-path)))
                                (catch Throwable _ nil)))]
        (loop [entries (:tests reply) seen #{} result {:kept [] :dropped []}]
          (if-let [entry (first entries)]
            (let [key [(:row entry) (:pattern entry)]]
              (cond
                (not (contains? nodes key))
                (recur (next entries) seen
                       (update result :dropped conj {:entry entry :reason :not-a-node}))

                (contains? seen key)
                (recur (next entries) seen
                       (update result :dropped conj {:entry entry :reason :duplicate}))

                :else
                (let [checked (check-entry entry mission-path mission-text allowed-roots read-file)]
                  (if-let [reason (:reason checked)]
                    (recur (next entries) (conj seen key)
                           (update result :dropped conj {:entry entry :reason reason}))
                    (recur (next entries) (conj seen key)
                           (update result :kept conj (:entry checked)))))))
            result))))))

(defn test-history
  "Count stood/refuted checked observations by pattern id."
  [records]
  (reduce
   (fn [history entry]
     (if-let [outcome ({"stood" :stood "refuted" :refuted} (:outcome entry))]
       (update history (:pattern entry)
               #(update (merge {:stood 0 :refuted 0} %) outcome inc))
       history))
   {}
   (mapcat :kept records)))
