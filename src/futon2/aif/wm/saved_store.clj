(ns futon2.aif.wm.saved-store
  "Provisional disk representation for WholeClick.Store, LifecycleClick.Saved
   and resume, and the saved-id clause of WholeClickTotal.Consistent.
   WholeClick.store' replaces only the chosen entry on work. Lean says nothing
   about disk, locks, temporary files or stale writers. The directory is
   always supplied by the caller. Compare only the chosen mission with its
   previous state and ordered full pattern supply, so unrelated work cannot
   discard a completed step. WholeClick.extend keeps repeats. The supply and
   the state are published together because a note cannot restore predicates.
   On 2026-12-31 the live mission field had 375 IDs, of which 0 failed the
   filename checks with the .edn suffix.
   A fill must carry its ordered assumptions. A typing must carry the
   judge's omissions and stated verdict, the omissions found by comparison
   and the covered facts, with the judge's words. A fitted entry needs a readable FitReply.
   LifecycleClick.refused handles a difference between the entry verdict
   and the judgment."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [futon2.aif.wm.lifecycle-click :as lifecycle])
  (:import [java.io IOException PushbackReader StringReader]
           [java.nio ByteBuffer]
           [java.nio.channels FileChannel]
           [java.nio.charset CharacterCodingException StandardCharsets]
           [java.nio.file DirectoryIteratorException Files LinkOption NoSuchFileException
            Path StandardCopyOption StandardOpenOption]
           [java.nio.file.attribute FileAttribute]))

(def ^:private marker :wm/saved-mission-provisional-2)

(defn- valid-id? [id]
  (and (string? id)
       (not (empty? id))
       (not (str/starts-with? id "."))
       (not (re-find #"[/\\\x00]" id))
       (.canEncode (.newEncoder StandardCharsets/UTF_8) id)
       (<= (alength (.getBytes ^String (str id ".edn") StandardCharsets/UTF_8)) 255)))

(defn- not-done? [entry]
  (let [report (second entry)]
    (and (vector? entry) (= 2 (count entry)) (map? report)
         (string? (:text-hash report))
         (every? #(or (ratio? %) (integer? %)) [(:prior report) (:posterior report)])
         (lifecycle/verdict? [:not-done (dissoc report :prior :posterior :text-hash)]))))

(defn- trail-error [index entry]
  (when (sequential? entry)
    (case (first entry)
      :fill (let [ids (nth entry 5 nil)]
              (cond
                (not (and (vector? entry) (= 6 (count entry))
                          (vector? ids) (every? string? ids))) :fill-assumptions
                (not (lifecycle/observation? (nth entry 2))) :fill-observation))
      :not-done (when-not (not-done? entry) :not-done)
      :fitted (when-not (lifecycle/read-fit-reply (get-in entry [1 :judgment])) :fit-judgment)
      :typing (cond
                (not (and (vector? entry) (<= 6 (count entry))
                          (set? (nth entry 2)) (#{:adequate :inadequate} (nth entry 3))
                          (set? (nth entry 4)) (set? (nth entry 5)))) :typing-omissions
                (not (and (= 7 (count entry)) (string? (nth entry 6)))) :judge-words)
      :rejected (let [answer (nth entry 3 nil)]
                  (when (and (sequential? answer) (= :typing (first answer))
                             (not (and (vector? answer) (= 9 (count answer))
                                       (string? (nth answer 8)))))
                    :judge-words))
      ;; The bit distinguishes a return after work from an immediate return.
      :returned (when-not (and (vector? entry) (= 3 (count entry))
                               (vector? (nth entry 1)) (boolean? (nth entry 2)))
                  :return-held-result)
      :conditions (let [judged (second entry)]
                    (when-not (and (zero? index) (vector? entry) (= 2 (count entry))
                                   (nil? (lifecycle/list-issue judged (:text-hash judged))))
                      :conditions))
      nil)))

(defn- first-trail-error [trail]
  ;; Keep the existing precedence across checks, then the earliest entry
  ;; failing that check. Report the same zero-based position on both paths.
  (let [errors (keep-indexed (fn [index entry]
                               (when-let [reason (trail-error index entry)]
                                 {:refusal reason :entry index}))
                             trail)
        by-check (group-by :refusal errors)]
    (some #(first (get by-check %))
          [:fill-assumptions :fill-observation :not-done :fit-judgment
           :typing-omissions :judge-words :return-held-result :conditions])))

(defn- saved-error [id saved]
  (let [mission (:mission saved)]
    (cond
      (not (map? mission)) :mission
      (not= id (get-in mission [:entry :id])) :entry-id
      (not (vector? (:rows mission))) :rows
      ;; LifecycleClick's account of settled rows assumes unique IDs, and
      ;; resume does not check them.
      (not (or (empty? (:rows mission))
               (apply distinct? (map #(get-in % [:hole :id]) (:rows mission))))) :row-ids
      (not (vector? (:trail saved))) :trail
      ;; An older save has no :splits and resumes with none. Each entry of
      ;; LifecycleClick.SavedOn.splits (1ecc53eb72) holds the whole save
      ;; before it, so the file would double with every proposal. Until a
      ;; form by reference is settled a split is refused, never dropped.
      ;; No move of the click makes one yet.
      (not (vector? (:splits saved []))) :splits
      (seq (:splits saved)) :splits-form-open
      :else (first-trail-error (:trail saved)))))

(defn- patterns? [patterns]
  (and (vector? patterns)
       (every? (fn [{:keys [pattern row-id] :as p}]
                 (and (map? p) (string? row-id)
                      (vector? pattern) (= 2 (count pattern)) (every? string? pattern)))
               patterns)))

(defn- read-form [text]
  (let [eof (Object.)
        opts {:eof eof}]
    (with-open [reader (PushbackReader. (StringReader. text))]
      (let [value (edn/read opts reader)]
        (if (or (identical? eof value)
                (not (identical? eof (edn/read opts reader))))
          {:refusal :one-form}
          {:value value})))))

(defn decode
  "Return the saved state and patterns or {:file filename :refusal check}."
  [filename text]
  (let [failure (fn [check] {:file filename :refusal check})]
    (try
      (let [{:keys [value refusal]} (read-form text)
            {:keys [form mission-id saved patterns]} value]
        (cond
          refusal (failure refusal)
          (not (map? value)) (failure :envelope)
          (not= marker form) (failure :form)
          (not= #{:form :mission-id :saved :patterns} (set (keys value))) (failure :envelope)
          (not (valid-id? mission-id)) (failure :mission-id)
          (not= filename (str mission-id ".edn")) (failure :filename)
          (not (patterns? patterns)) (failure :patterns)
          :else (if-let [check (saved-error mission-id saved)]
                  (if (map? check) (assoc check :file filename) (failure check))
                  {:saved saved :patterns patterns})))
      (catch Exception _ (failure :edn)))))

(defn- shape
  "Compare EDN values including collection kinds, even inside keys and sets.
   Clojure equality alone would equate lists with vectors."
  [x]
  (cond
    (map? x) [:map (into {} (map (fn [[k v]] [(shape k) (shape v)])) x)]
    (set? x) [:set (into #{} (map shape) x)]
    (vector? x) [:vector (mapv shape x)]
    (list? x) [:list (mapv shape x)]
    :else [(class x) x]))

(defn encode
  "Return EDN text or {:mission-id id :refusal check}. Verify the text using
   the same decoder as the directory reader before returning it."
  [id saved patterns]
  (let [failure (fn [check] {:mission-id id :refusal check})
        check (saved-error id saved)]
    (cond
      (not (valid-id? id)) (failure :mission-id)
      check (if (map? check) (assoc check :mission-id id) (failure check))
      (not (patterns? patterns)) (failure :patterns)
      :else
      (try
        (let [text (binding [*print-length* nil
                             *print-level* nil
                             *print-meta* false
                             *print-namespace-maps* false
                             *print-dup* false
                             *print-readably* true]
                     (pr-str {:form marker :mission-id id :saved saved :patterns patterns}))]
          (if (and (.canEncode (.newEncoder StandardCharsets/UTF_8) text)
                   (= (shape {:saved saved :patterns patterns}) (shape (decode (str id ".edn") text))))
            text
            (failure :round-trip)))
        (catch Exception _ (failure :round-trip))))))

(defn- read-file [^Path path filename]
  (try
    (let [bytes (Files/readAllBytes path)
          text (str (.decode (.newDecoder StandardCharsets/UTF_8) (ByteBuffer/wrap bytes)))]
      (decode filename text))
    (catch CharacterCodingException _ {:file filename :refusal :utf-8})
    (catch IOException _ {:file filename :refusal :read})))

(defn- collect-file [store ^Path path]
  (let [filename (str (.getFileName path))]
    (cond
      (str/starts-with? filename ".") store
      (not (str/ends-with? filename ".edn")) (update store :ignored conj filename)
      :else
      (let [result (read-file path filename)]
        (if-let [saved (:saved result)]
          (let [id (get-in saved [:mission :entry :id])]
            (-> store
                (assoc-in [:saved id] saved)
                (assoc-in [:patterns id] (:patterns result))))
          (update store :failures conj result))))))

(defn read-store
  "Read all visible .edn entries, or an empty store for a missing directory.
   Return :ignored names in order. On any failure return all :failures and
   neither :saved nor :patterns."
  [dir]
  (let [empty-store {:saved {} :patterns {} :ignored []}
        directory (Path/of (str dir) (make-array String 0))]
    (try
      (with-open [stream (Files/newDirectoryStream directory)]
        (let [result (reduce collect-file (assoc empty-store :failures [])
                             (sort (iterator-seq (.iterator stream))))]
          (if (seq (:failures result))
            (assoc (dissoc result :saved :patterns) :refusal :saved-store)
            (dissoc result :failures))))
      (catch NoSuchFileException _ empty-store)
      (catch IOException _ {:refusal :saved-store :failures [{:file (str dir) :refusal :directory}]})
      (catch DirectoryIteratorException _
        {:refusal :saved-store :failures [{:file (str dir) :refusal :directory}]}))))

;; FileLock rejects overlapping locks in one JVM instead of waiting for them.
(defonce ^:private writer-lock (Object.))

(defn- write-temp! [^Path temp ^String text]
  (with-open [channel (FileChannel/open temp (into-array StandardOpenOption
                                                         [StandardOpenOption/WRITE]))]
    (let [buffer (ByteBuffer/wrap (.getBytes text StandardCharsets/UTF_8))]
      (while (.hasRemaining buffer)
        (.write channel buffer))
      (.force channel true))))

(defn- force-directory! [^Path dir]
  (with-open [channel (FileChannel/open dir (into-array StandardOpenOption
                                                        [StandardOpenOption/READ]))]
    (.force channel true)))

(defn- publish! [^Path dir ^Path target filename text value phase]
  (vreset! phase :temporary-file)
  (let [temp (Files/createTempFile dir ".saved-" ".tmp" (make-array FileAttribute 0))]
    (try
      (vreset! phase :write)
      (write-temp! temp text)
      (vreset! phase :read-back)
      (if (= (shape value) (shape (read-file temp filename)))
        (do
          (vreset! phase :move)
          (Files/move temp target (into-array StandardCopyOption
                                              [StandardCopyOption/ATOMIC_MOVE
                                               StandardCopyOption/REPLACE_EXISTING]))
          (vreset! phase :force-directory)
          (force-directory! dir)
          (vreset! phase :after-move)
          {:status :written :file filename})
        {:refusal :read-back})
      (finally
        (when-not (#{:force-directory :after-move} @phase)
          (Files/deleteIfExists temp))))))

(defn- compare-and-write! [^Path dir filename previous id value text phase]
  (vreset! phase :read)
  (let [target (.resolve dir filename)
        absent? (Files/notExists target (into-array LinkOption [LinkOption/NOFOLLOW_LINKS]))
        current (when-not absent? (read-file target filename))
        old (when (contains? (:saved previous) id)
              {:saved (get-in previous [:saved id]) :patterns (get-in previous [:patterns id])})]
    (cond
      (and (not absent?) (not (contains? current :saved))) current
      (not= (shape old) (shape current))
      {:refusal :stale}
      (= (shape old) (shape value)) {:status :unchanged :file filename}
      :else (publish! dir target filename text value phase))))

(defn write!
  "Publish the work record's after value and patterns under its ID. A refusal returns the
   entire unsaved value. A :force-directory or :after-move refusal means the
   replacement already happened. Only the chosen entry is compared."
  [dir previous result]
  (let [{:keys [kind id after patterns]} (:record result)]
    (if (not= :work kind)
      {:status :nothing-to-save}
      (let [filename (str id ".edn")
            phase (volatile! :encode)
            refuse (fn [check] {:status :refused :file filename :refusal check :unsaved after :patterns patterns})]
        (try
          (let [text (encode id after patterns)]
            (if-not (string? text)
              (merge (refuse (:refusal text)) (select-keys text [:entry]))
              (let [directory (Path/of (str dir) (make-array String 0))]
                (vreset! phase :directory)
                (Files/createDirectories directory (make-array FileAttribute 0))
                (vreset! phase :lock)
                (locking writer-lock
                  (with-open [channel (FileChannel/open (.resolve directory ".saved-store.lock")
                                                        (into-array StandardOpenOption
                                                                    [StandardOpenOption/CREATE
                                                                     StandardOpenOption/WRITE]))
                              _lock (.lock channel)]
                    (let [outcome (compare-and-write! directory filename previous id
                                                      {:saved after :patterns patterns} text phase)]
                      (if-let [check (:refusal outcome)]
                        (merge (refuse check) (select-keys outcome [:entry]))
                        outcome)))))))
          (catch Exception _ (refuse @phase)))))))
