(ns futon2.aif.wm.lifecycle-reading-snapshot
  "Private-root, content-addressed retention for a validated target reading and
  the lifecycle residual identities explicitly bound to it.  This namespace
  neither finds publications nor assigns authority; callers supply all bytes,
  pins, residuals, and the store root."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str])
  (:import [java.io PushbackReader StringReader]
           [java.nio.charset StandardCharsets]
           [java.nio.file FileAlreadyExistsException Files StandardOpenOption]
           [java.security MessageDigest]
           [java.util HexFormat]))

(def ^:private publication-schema :wm/target-reading-v1)
(def ^:private pointer-schema :wm.lifecycle/reading-snapshot-pointer-v1)
(def ^:private object-schema :wm.lifecycle/reading-snapshot-v1)
(def ^:private pin-keys
  [:target-id :excerpt-digest :source-file-digest :analysis-digest])
(def ^:private digest-pattern #"[0-9a-f]{64}")

(defn- digest? [x]
  (and (string? x) (boolean (re-matches digest-pattern x))))

(defn- named-string? [x]
  (and (string? x) (not (str/blank? x))))

(defn- sha256 [^String text]
  (.formatHex (HexFormat/of)
              (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes text StandardCharsets/UTF_8))))

(defn- read-one [text]
  (try
    (let [eof (Object.)]
      (with-open [in (PushbackReader. (StringReader. text))]
        (let [form (edn/read {:eof eof} in)]
          (when (and (not (identical? eof form))
                     (identical? eof (edn/read {:eof eof} in)))
            form))))
    (catch RuntimeException _ nil)))

(defn- publication-pins [publication]
  (select-keys publication pin-keys))

(defn- valid-publication? [publication]
  (let [pins (publication-pins publication)
        task (get-in publication [:request :task])]
    (and (map? publication)
         (= publication-schema (:schema publication))
         (= :current-candidate (:status publication))
         (named-string? (:target-id publication))
         (every? digest? (map pins (rest pin-keys)))
         (= :valid (get-in publication [:validation :status]))
         (pos-int? (get-in publication [:validation :cascade-count]))
         (map? (:request publication))
         (map? (:analysis publication))
         (= (:target-id publication) (:target_id task))
         (= (:excerpt-digest publication) (:excerpt_sha256 task))
         (= (:source-file-digest publication) (:content_sha256 task)))))

(defn- valid-expected? [expected]
  (and (map? expected)
       (= (set pin-keys) (set (keys expected)))
       (named-string? (:target-id expected))
       (every? digest? (map expected (rest pin-keys)))))

(defn- valid-residuals? [residuals]
  (and (vector? residuals)
       (every? #(and (map? %)
                     (= #{:id :resolver} (set (keys %)))
                     (named-string? (:id %))
                     (#{:local :operator} (:resolver %)))
               residuals)
       (= (count residuals) (count (into #{} (map :id) residuals)))))

(defn- pointer [content-sha256]
  {:schema pointer-schema :content-sha256 content-sha256})

(defn- valid-pointer? [value]
  (and (map? value) (= pointer-schema (:schema value))
       (= #{:schema :content-sha256} (set (keys value)))
       (digest? (:content-sha256 value))))

(defn- object-file [root content-sha256]
  (io/file root "objects" (str content-sha256 ".edn")))

(defn- stored-bytes [value]
  (.getBytes (str (pr-str value) "\n") StandardCharsets/UTF_8))

(defn- write-new! [file value]
  (.mkdirs (.getParentFile file))
  (try
    (Files/write (.toPath file) (stored-bytes value)
                 (into-array StandardOpenOption
                             [StandardOpenOption/CREATE_NEW StandardOpenOption/WRITE]))
    :created
    (catch FileAlreadyExistsException _ :existing)))

(defn- read-object [file]
  (when (.isFile file)
    (try (edn/read-string (slurp file))
         (catch RuntimeException _ nil))))

(defn retain!
  "Retain exact validated publication bytes and explicit residual bindings in
  ROOT. EXPECTED contains exactly the four independent registry pins. Returns
  a deterministic content pointer. Existing content is compared, never
  replaced."
  [root publication-bytes expected residuals]
  (let [publication (when (string? publication-bytes) (read-one publication-bytes))]
    (cond
      (not (valid-publication? publication))
      {:status :refused :kind :invalid-reading-publication}

      (not (valid-expected? expected))
      {:status :refused :kind :invalid-expected-reading-pins}

      (not= expected (publication-pins publication))
      {:status :refused :kind :publication-pin-disagreement
       :expected expected :found (publication-pins publication)}

      (not (valid-residuals? residuals))
      {:status :refused :kind :invalid-residual-bindings}

      :else
      (let [content-sha256 (sha256 publication-bytes)
            p (pointer content-sha256)
            object {:schema object-schema
                    :content-sha256 content-sha256
                    :reading-pins expected
                    :residuals residuals
                    :publication-bytes publication-bytes}
            file (object-file root content-sha256)
            disposition (write-new! file object)
            retained (read-object file)]
        (if (= object retained)
          {:status :retained :disposition disposition
           :content-sha256 content-sha256 :pointer p}
          {:status :refused :kind :content-address-collision
           :content-sha256 content-sha256 :pointer p})))))

(defn read-back
  "Resolve POINTER only inside supplied ROOT and verify exact retained bytes.
  Missing content is :absent. A retained object whose independent expected
  pins no longer agree is :stale. An empty :residuals vector remains current."
  [root p expected]
  (cond
    (not (valid-pointer? p))
    {:status :refused :kind :invalid-snapshot-pointer}

    (not (valid-expected? expected))
    {:status :refused :kind :invalid-expected-reading-pins}

    :else
    (let [content-sha256 (:content-sha256 p)
          object (read-object (object-file root content-sha256))]
      (cond
        (nil? object)
        {:status :absent :kind :snapshot-not-found :pointer p}

        (not (and (= object-schema (:schema object))
                  (= content-sha256 (:content-sha256 object))
                  (= content-sha256 (some-> (:publication-bytes object) sha256))
                  (valid-residuals? (:residuals object))
                  (valid-publication? (some-> (:publication-bytes object) read-one))
                  (= (:reading-pins object)
                     (publication-pins (read-one (:publication-bytes object))))))
        {:status :refused :kind :corrupt-snapshot :pointer p}

        (not= expected (:reading-pins object))
        {:status :stale :kind :expected-reading-pins-disagree
         :pointer p :expected expected :found (:reading-pins object)}

        :else
        {:status :current :pointer p :content-sha256 content-sha256
         :reading-pins (:reading-pins object)
         :residuals (:residuals object)
         :publication-bytes (:publication-bytes object)}))))
