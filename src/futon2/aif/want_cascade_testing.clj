(ns futon2.aif.want-cascade-testing
  "Pure prompt, evidence check, and history projection for recruited tests."
  (:require [cheshire.core :as json]
            [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.handoff-contract :as handoff])
  (:import [java.nio.file Path Paths]))

(def outcomes #{"stood" "refuted" "not-testable"})

(defn outcome-of
  "The outcome the two observations of ENTRY give, or nil when either is not one
  of its allowed values. A test sentence says what would be observed if the
  regularity were not in effect. The reader reports two things separately:
  whether the regularity is in effect at the place the row points to, and
  whether what the sentence predicts is seen there.

    not in effect, predicted seen      stood    (absent, and the trouble is there)
    in effect,     predicted not seen  stood    (present, and the trouble is not)
    in effect,     predicted seen      refuted  (present, and the trouble remains)
    not in effect, predicted not seen  not-testable

  The last line first read 'refuted (absent, and nothing goes wrong)'. In the
  re-asked pilot 64 entries fell there, and of six read by hand four or five
  said the thing is not built so the situation has not arisen ('no dispatch
  has fired at all', 'cannot be seen'): no occasion, which is no evidence
  either way. So only a regularity that is in effect with its predicted trouble
  still seen is refuted.

  Before this the reader chose stood or refuted itself, and chose refuted when
  the regularity was simply not built yet (48 of 49 refutations in the pilot,
  2026-12-03), which counted against a regularity in the missions that
  recruited it because they lack it."
  [{:keys [in-effect predicted]}]
  (when (and (contains? #{"yes" "no" "unknown"} in-effect)
             (contains? #{"seen" "not-seen" "unknown"} predicted))
    (cond
      (or (= "unknown" in-effect) (= "unknown" predicted)) "not-testable"
      (and (= "no" in-effect) (= "not-seen" predicted)) "not-testable"
      (and (= "yes" in-effect) (= "seen" predicted)) "refuted"
      :else "stood")))

(defn- prompt-node
  "A node as the reader sees it: the row named by its row-id, and the line
  of the mission file where that row sits now, as the place to look."
  [node]
  (cond-> (select-keys node [:row-id :pattern :because :test])
    (contains? node :row) (assoc :line (:row node))))

(defn test-prompt
  "Ask for observations of every recruited regularity in CASCADE. Each node
  is named by its row-id, which the reply copies back; the line is only
  where the row is in the mission file today."
  ([target cascade] (test-prompt target cascade nil))
  ([target cascade mission-path]
  (str "Requisition: " target " — War Machine test recruited regularities\n\n"
       "Each recruited regularity below has a test sentence saying what would be observed "
       "if the regularity were NOT in effect. Go and look in the repositories under "
       "/home/joe/code (read-only), at the place the row is about, and report two things "
       "separately for each:\n"
       "- in-effect: is the regularity practised there now? \"yes\", \"no\", or \"unknown\".\n"
       "- predicted: is what the test sentence describes seen there now? \"seen\", "
       "\"not-seen\", or \"unknown\".\n"
       "Do not decide whether the test passed; the two observations are combined afterwards. "
       "Something not built yet is in-effect \"no\", which is an ordinary answer. "
       "If the situation the test sentence is about has not arisen yet (nothing has run, "
       "nothing exists to go wrong), predicted is \"unknown\", not \"not-seen\".\n"
       "Reply with one JSON object: {\"tests\":[{\"row-id\":\"...\",\"pattern\":\"...\","
       "\"in-effect\":\"yes\"|\"no\"|\"unknown\",\"predicted\":\"seen\"|\"not-seen\"|\"unknown\","
       "\"observation\":\"one or two sentences\","
       "\"evidence\":[{\"path\":\"/absolute/path\",\"quote\":\"verbatim text from that file\"}],"
       "\"reason\":\"required when either answer is unknown\"}]}\n"
       "Copy each node's row-id back unchanged; its line is only where to look in the mission file.\n\n"
       "Evidence must come from files other than the mission file, and a quote that also appears "
       "in the mission file does not count. An entry with no unknown "
       "needs at least one evidence item. Use absolute paths and verbatim quotes. "
       "unknown is an acceptable answer and is preferred to a guess.\n\n"
       "TEST INPUTS (JSON):\n"
       (json/generate-string
        (cond-> {:target target
                 :nodes (mapv prompt-node (:nodes cascade))}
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
  (let [outcome (outcome-of entry)
        ;; the outcome is derived here; one the reader wrote is not used
        entry (assoc entry :outcome outcome)]
    (cond
      (nil? outcome) {:reason :unknown-outcome}
      ;; a reason is owed for an unknown; "no" with "not-seen" carries its
      ;; observation and evidence like any other answer
      (and (= "not-testable" outcome)
           (or (= "unknown" (:in-effect entry)) (= "unknown" (:predicted entry))))
      (if (str/blank? (str (:reason entry)))
        {:reason :no-reason}
        {:entry entry})
      (empty? (:evidence entry)) {:reason :no-evidence}
      :else
      ;; A path outside the allowed roots is evidence that cannot be checked
      ;; here, so that item is not counted; the entry stays if another item
      ;; holds. Any other failure, such as a quote the file does not contain,
      ;; drops the whole entry.
      (let [results (mapv #(evidence-result % mission-path mission-text allowed-roots read-file)
                          (:evidence entry))
            outside? #(= :path-outside-roots (:reason %))
            good (filterv :evidence results)]
        (if-let [bad (first (filter #(and (:reason %) (not (outside? %))) results))]
          bad
          (if (empty? good)
            {:reason :path-outside-roots}
            {:entry (cond-> (assoc entry :evidence (mapv :evidence good))
                      (some outside? results)
                      (assoc :evidence-not-counted (count (filter outside? results))))}))))))

(defn check-test-reply
  "Validate RAW-REPLY against CASCADE and evidence-access options. A reply
  entry is matched to a node by [row-id pattern]; an entry that names its
  row only by line, or by a row-id the cascade does not hold, is dropped
  :not-a-node. Kept entries carry the :row-id they were matched by."
  [cascade raw-reply {:keys [mission-path read-file allowed-roots]
                      :or {read-file slurp allowed-roots []}}]
  (let [reply (handoff/response-json-object raw-reply)]
    (if-not (and (map? reply) (vector? (:tests reply)))
      {:kept [] :dropped [] :status :unparseable}
      (let [nodes (set (map (juxt :row-id :pattern) (:nodes cascade)))
            mission-text (when mission-path
                           (try (normalise-space (read-file (str mission-path)))
                                (catch Throwable _ nil)))]
        (loop [entries (:tests reply) seen #{} result {:kept [] :dropped []}]
          (if-let [entry (first entries)]
            (let [key [(:row-id entry) (:pattern entry)]]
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

(defn- hex64? [x]
  (boolean (and (string? x) (re-matches #"[0-9a-f]{64}" x))))

(defn- kept-entry-defect
  "What check-entry guarantees of an entry it kept, restated for a stored
   record: an outcome from `outcomes`; a not-testable unknown carries a
   reason; any other entry carries evidence, each item with an absolute
   :path, a quote of at least 20 characters and the file's sha256.

   The row is named by a string :row-id, as check-test-reply now keeps it.
   An old-form entry (an integer :row and no :row-id, as in the general
   run's stored records) is also well-shaped: test-history counts by
   :pattern only, and an old line cannot be turned into a row-id because it
   does not say which row text it meant (the same reasoning as the old
   proposal files, item 21 slice 4). An entry with neither is :entry-shape."
  [entry]
  (cond
    (not (and (map? entry)
              (if (contains? entry :row-id)
                (string? (:row-id entry))
                (integer? (:row entry)))
              (string? (:pattern entry)) (not (str/blank? (:pattern entry)))))
    :entry-shape
    (not (contains? outcomes (:outcome entry))) :unknown-outcome
    (and (= "not-testable" (:outcome entry)) (not (str/blank? (str (:reason entry)))))
    nil
    (empty? (:evidence entry)) :no-evidence
    (not-every? (fn [{:keys [path quote sha256]}]
                  (and (string? path) (.isAbsolute (Paths/get path (make-array String 0)))
                       (string? quote) (>= (count quote) 20)
                       (hex64? sha256)))
                (:evidence entry))
    :evidence-shape
    :else nil))

(defn record-defect
  "nil when RECORD has the shape check-test-reply's result was stored in (a
   :cascade-id, the reply's :raw-sha256, a :kept vector) and every kept entry
   meets kept-entry-defect; otherwise {:reason kw [:entry i]}. The quotes
   are not re-read against their files here: the stored record holds neither
   the raw reply nor the cascade, so check-test-reply cannot be re-run on it;
   this checks that the record is one that checker could have kept."
  [record]
  (cond
    (not (map? record)) {:reason :not-a-record}
    (not (string? (:cascade-id record))) {:reason :no-cascade-id}
    (not (hex64? (:raw-sha256 record))) {:reason :no-raw-sha256}
    (not (vector? (:kept record))) {:reason :no-kept-entries}
    :else (first (keep-indexed (fn [i entry]
                                 (when-let [reason (kept-entry-defect entry)]
                                   {:reason reason :entry i}))
                               (:kept record)))))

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
