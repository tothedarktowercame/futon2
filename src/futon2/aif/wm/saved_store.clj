(ns futon2.aif.wm.saved-store
  "Provisional disk representation for WholeClick.Store, LifecycleClick.Saved
   and resume, and the saved-id clause of WholeClickTotal.Consistent.
   Lean says nothing about disk. The directory is always supplied by the caller.
   On 2026-12-31 the live mission field had 375 IDs, of which 0 failed the
   filename checks with the .edn suffix."
  (:require [clojure.edn :as edn]
            [clojure.string :as str])
  (:import [java.io IOException PushbackReader StringReader]
           [java.nio ByteBuffer]
           [java.nio.charset CharacterCodingException StandardCharsets]
           [java.nio.file DirectoryIteratorException Files NoSuchFileException Path]))

(def ^:private marker :wm/saved-mission-provisional-1)

(defn- valid-id? [id]
  (and (string? id)
       (not (empty? id))
       (not (str/starts-with? id "."))
       (not (re-find #"[/\\\x00]" id))
       (.canEncode (.newEncoder StandardCharsets/UTF_8) id)
       (<= (alength (.getBytes ^String (str id ".edn") StandardCharsets/UTF_8)) 255)))

(defn- saved-error [id saved]
  (let [mission (:mission saved)]
    (cond
      (not (map? mission)) :mission
      (not= id (get-in mission [:entry :id])) :entry-id
      (not (vector? (:rows mission))) :rows
      (not (vector? (:trail saved))) :trail)))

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
  "Return the saved value or {:file filename :refusal check}."
  [filename text]
  (let [failure (fn [check] {:file filename :refusal check})]
    (try
      (let [{:keys [value refusal]} (read-form text)
            {:keys [form mission-id saved]} value]
        (cond
          refusal (failure refusal)
          (not (map? value)) (failure :envelope)
          (not= marker form) (failure :form)
          (not= #{:form :mission-id :saved} (set (keys value))) (failure :envelope)
          (not (valid-id? mission-id)) (failure :mission-id)
          (not= filename (str mission-id ".edn")) (failure :filename)
          :else (if-let [check (saved-error mission-id saved)]
                  (failure check)
                  saved)))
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
  [id saved]
  (let [failure (fn [check] {:mission-id id :refusal check})
        check (saved-error id saved)]
    (cond
      (not (valid-id? id)) (failure :mission-id)
      check (failure check)
      :else
      (try
        (let [text (binding [*print-length* nil
                             *print-level* nil
                             *print-meta* false
                             *print-namespace-maps* false
                             *print-dup* false
                             *print-readably* true]
                     (pr-str {:form marker :mission-id id :saved saved}))]
          (if (and (.canEncode (.newEncoder StandardCharsets/UTF_8) text)
                   (= (shape saved) (shape (decode (str id ".edn") text))))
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
        (if (contains? result :mission)
          (assoc-in store [:saved (get-in result [:mission :entry :id])] result)
          (update store :failures conj result))))))

(defn read-store
  "Read all visible .edn entries, or an empty store for a missing directory.
   Return :ignored names in order. On any failure return all :failures and
   no partial :saved map."
  [dir]
  (let [empty-store {:saved {} :ignored []}
        directory (Path/of (str dir) (make-array String 0))]
    (try
      (with-open [stream (Files/newDirectoryStream directory)]
        (let [result (reduce collect-file (assoc empty-store :failures [])
                             (sort (iterator-seq (.iterator stream))))]
          (if (seq (:failures result))
            (assoc (dissoc result :saved) :refusal :saved-store)
            (dissoc result :failures))))
      (catch NoSuchFileException _ empty-store)
      (catch IOException _ {:refusal :saved-store :failures [{:file (str dir) :refusal :directory}]})
      (catch DirectoryIteratorException _
        {:refusal :saved-store :failures [{:file (str dir) :refusal :directory}]}))))
