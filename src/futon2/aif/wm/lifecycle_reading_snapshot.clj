(ns futon2.aif.wm.lifecycle-reading-snapshot
  "Validate and retain one exact, pinned prose-to-hole/2 reading in a
  caller-supplied private root. This namespace does not select missions,
  publish a field, run a search, or assign work to a hole."
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.string :as str])
  (:import [java.nio.charset StandardCharsets]
           [java.nio.file FileAlreadyExistsException Files LinkOption Path StandardOpenOption]
           [java.nio.file.attribute PosixFilePermission]
           [java.security MessageDigest]
           [java.util HexFormat]))

(def ^:private reading-schema "prose-to-hole/2")
(def ^:private pointer-schema :wm.lifecycle/reading-snapshot-pointer-v1)
(def ^:private object-schema :wm.lifecycle/reading-snapshot-v2)
(def ^:private digest-pattern #"[0-9a-f]{64}")
(def ^:private untyped-hole-label (str "wa" "nt-unknown"))
(def ^:private nofollow (into-array LinkOption [LinkOption/NOFOLLOW_LINKS]))
(def ^:private non-owner-permissions
  #{PosixFilePermission/GROUP_READ PosixFilePermission/GROUP_WRITE
    PosixFilePermission/GROUP_EXECUTE PosixFilePermission/OTHERS_READ
    PosixFilePermission/OTHERS_WRITE PosixFilePermission/OTHERS_EXECUTE})

(def ^:dynamic *before-publish*
  "Locally bindable fault seam after temporary close and before publication."
  (fn [_temporary _final] nil))

(defn- digest? [x]
  (and (string? x) (boolean (re-matches digest-pattern x))))

(defn- named-string? [x]
  (and (string? x) (not (str/blank? x))))

(defn- sha256 [^String text]
  (.formatHex (HexFormat/of)
              (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes text StandardCharsets/UTF_8))))

(defn- parse-record [record-bytes]
  (try
    (when (string? record-bytes)
      (json/parse-string-strict record-bytes))
    (catch Exception _ nil)))

(declare canonical-json)

(defn- canonical-map [value]
  (when (every? string? (keys value))
    (let [members (map (fn [[k v]]
                         (when-let [encoded (canonical-json v)]
                           (str (json/generate-string k) ":" encoded)))
                       (sort-by key value))]
      (when (every? some? members)
        (str "{" (str/join "," members) "}")))))

(defn- canonical-json [value]
  ;; This is the exact rule in prose_to_hole_gate.py at
  ;; 8365f2bd9644e9a5c4b8f5cc89e0a93b4696f960: sorted string keys,
  ;; compact UTF-8 JSON, and no floating-point values.
  (cond
    (map? value) (canonical-map value)
    (vector? value) (let [items (map canonical-json value)]
                      (when (every? some? items)
                        (str "[" (str/join "," items) "]")))
    (string? value) (json/generate-string value)
    (or (true? value) (false? value) (nil? value) (integer? value))
    (json/generate-string value)
    :else nil))

(defn- canonical-receipt [record]
  (some-> (dissoc record "receipt_digest") canonical-json sha256))

(defn- valid-expected? [expected]
  (and (map? expected)
       (= #{:subject-id :source} (set (keys expected)))
       (named-string? (:subject-id expected))
       (= #{:path :sha256} (set (keys (:source expected))))
       (named-string? (get-in expected [:source :path]))
       (digest? (get-in expected [:source :sha256]))))

(defn- hole-projection [record]
  ;; The stored JSON field remains `residuals`; its rows name the holes whose
  ;; cite records carry the source span and the settled working typing state.
  (let [rows (get-in record ["entry" "residuals"])
        cites (get record "cites")]
    (when (and (vector? rows) (map? cites))
      (let [holes
            (mapv (fn [row]
                    (let [id (get row "id")
                          cite (get cites id)
                          typing-state (condp = (get cite "hole")
                                         "value-missing" :typed
                                         untyped-hole-label :untyped
                                         nil)]
                      (when (and (named-string? id)
                                 (map? cite)
                                 (map? (get cite "span"))
                                 (vector? (get-in cite ["span" "lines"]))
                                 (= 2 (count (get-in cite ["span" "lines"])))
                                 (every? pos-int? (get-in cite ["span" "lines"]))
                                 (named-string? (get cite "anchor"))
                                 (string? (get cite "excerpt"))
                                 typing-state)
                        {:id id
                         :span (get cite "span")
                         :anchor (get cite "anchor")
                         :excerpt (get cite "excerpt")
                         :typing-state typing-state})))
                  rows)]
        (when (and (every? some? holes)
                   (= (count holes) (count (into #{} (map :id) holes)))
                   (= (set (map :id holes)) (set (keys cites))))
          holes)))))

(defn- validate-record [record-bytes expected]
  (let [record (parse-record record-bytes)]
    (cond
      (nil? record) {:status :refused :kind :malformed-reading}
      (not= reading-schema (get record "schema"))
      {:status :refused :kind :unknown-reading-schema}
      (not (valid-expected? expected))
      {:status :refused :kind :invalid-expected-reading-pin}
      (not= (:subject-id expected) (get record "subject_id"))
      {:status :refused :kind :subject-mismatch}
      (not= (get-in expected [:source :path]) (get-in record ["source" "path"]))
      {:status :refused :kind :path-mismatch}
      (not= (get-in expected [:source :sha256]) (get-in record ["source" "sha256"]))
      {:status :refused :kind :stale-reading}
      (not (digest? (get record "receipt_digest")))
      {:status :refused :kind :malformed-reading}
      (nil? (canonical-receipt record))
      {:status :refused :kind :malformed-reading}
      (not= (get record "receipt_digest") (canonical-receipt record))
      {:status :refused :kind :receipt-mismatch}
      :else
      (if-let [holes (hole-projection record)]
        {:status :valid
         :reading {:source (:source expected)
                   :content-hash (get-in expected [:source :sha256])
                   :receipt-hash (get record "receipt_digest")}
         :holes holes}
        {:status :refused :kind :malformed-reading}))))

(defn validate
  "Validate exact RECORD-INPUT bytes against EXPECTED without retaining them.
  The keywords :absent and :v1-only preserve discovery provenance as distinct
  typed refusals; every present v2 input must be its exact JSON byte string."
  [record-input expected]
  (case record-input
    :absent {:status :refused :kind :absent-reading}
    :v1-only {:status :refused :kind :v1-only-reading}
    (validate-record record-input expected)))

(defn- pointer [content-sha256]
  {:schema pointer-schema :content-sha256 content-sha256})

(defn- valid-pointer? [value]
  (and (map? value) (= pointer-schema (:schema value))
       (= #{:schema :content-sha256} (set (keys value)))
       (digest? (:content-sha256 value))))

(defn- stored-bytes [value]
  (.getBytes (str (pr-str value) "\n") StandardCharsets/UTF_8))

(defn- symlink-component? [^Path path]
  (some #(Files/isSymbolicLink ^Path %)
        (rest (reductions (fn [^Path parent component]
                            (.resolve parent ^Path component))
                          (.getRoot path) (iterator-seq (.iterator path))))))

(defn- trusted-private-root [root]
  (try
    (let [path (cond
                 (instance? Path root) root
                 (instance? java.io.File root) (.toPath ^java.io.File root)
                 (and (string? root) (not (str/blank? root))) (.toPath (io/file root))
                 :else nil)
          path (some-> path .normalize)]
      (when (and path (.isAbsolute path)
                 (Files/isDirectory path nofollow)
                 (not (symlink-component? path))
                 (= (System/getProperty "user.name") (.getName (Files/getOwner path nofollow)))
                 (empty? (set/intersection
                          non-owner-permissions
                          (set (Files/getPosixFilePermissions path nofollow)))))
        path))
    (catch Exception _ nil)))

(defn- object-location [^Path root create? content-sha256]
  (let [objects (.resolve root "objects")]
    (try
      (when (and create? (not (Files/exists objects nofollow)))
        (Files/createDirectory objects (make-array java.nio.file.attribute.FileAttribute 0)))
      (cond
        (not (Files/exists objects nofollow)) {:status :absent}
        (or (Files/isSymbolicLink objects) (not (Files/isDirectory objects nofollow)))
        {:status :refused :kind :redirected-object-location}
        :else
        (let [root-real (.toRealPath root nofollow)
              objects-real (.toRealPath objects nofollow)
              final (.normalize (.resolve objects (str content-sha256 ".edn")))]
          (if (and (.startsWith objects-real root-real)
                   (= objects (.getParent final))
                   (not (and (Files/exists final nofollow) (Files/isSymbolicLink final))))
            {:status :ok :objects objects :final final}
            {:status :refused :kind :redirected-object-location})))
      (catch Exception _ {:status :refused :kind :private-root-unusable}))))

(defn- write-new! [^Path objects ^Path final value]
  (let [temporary (try
                    (Files/createTempFile objects ".reading-snapshot-" ".tmp"
                                          (make-array java.nio.file.attribute.FileAttribute 0))
                    (catch Exception _ nil))]
    (if-not temporary
      {:status :refused :kind :incomplete-publication}
      (try
        (Files/write temporary (stored-bytes value)
                     (into-array StandardOpenOption
                                 [StandardOpenOption/TRUNCATE_EXISTING StandardOpenOption/WRITE]))
        (*before-publish* temporary final)
        (try
          (Files/createLink final temporary)
          (if (Files/isSameFile temporary final)
            {:status :ok :disposition :created}
            (do (Files/deleteIfExists final)
                {:status :refused :kind :atomic-no-replace-unsupported}))
          (catch FileAlreadyExistsException _ {:status :ok :disposition :existing})
          (catch UnsupportedOperationException _
            {:status :refused :kind :atomic-no-replace-unsupported})
          (catch java.io.IOException _
            {:status :refused :kind :atomic-no-replace-unsupported}))
        (catch Exception _ {:status :refused :kind :incomplete-publication})
        (finally (Files/deleteIfExists temporary))))))

(defn- read-object [^Path file]
  (cond
    (not (Files/exists file nofollow)) {:presence :absent}
    (or (Files/isSymbolicLink file) (not (Files/isRegularFile file nofollow)))
    {:presence :corrupt}
    :else
    (try {:presence :present :value (edn/read-string (slurp (.toFile file)))}
         (catch RuntimeException _ {:presence :corrupt}))))

(defn retain!
  "Validate and retain exact prose-to-hole/2 RECORD-INPUT bytes in ROOT.
  EXPECTED is {:subject-id string :source {:path string :sha256 hex}}.
  Existing content is compared and never replaced."
  [root record-input expected]
  (let [private-root (trusted-private-root root)
        validation (when private-root (validate record-input expected))]
    (cond
      (nil? private-root) {:status :refused :kind :invalid-private-root}
      (not= :valid (:status validation)) validation
      :else
      (let [content-sha256 (sha256 record-input)
            p (pointer content-sha256)
            object {:schema object-schema
                    :content-sha256 content-sha256
                    :expected expected
                    :reading (:reading validation)
                    :holes (:holes validation)
                    :record-bytes record-input}
            location (object-location private-root true content-sha256)]
        (if (not= :ok (:status location))
          location
          (let [publication-result (write-new! (:objects location) (:final location) object)
                retained (read-object (:final location))]
            (cond
              (not= :ok (:status publication-result)) publication-result
              (= object (:value retained))
              (if (= :created (:disposition publication-result))
                {:status :retained :disposition :created
                 :content-sha256 content-sha256 :pointer p}
                {:status :refused :kind :duplicate-publication
                 :content-sha256 content-sha256 :pointer p})
              :else
              {:status :refused :kind :content-address-collision
               :content-sha256 content-sha256 :pointer p})))))))

(defn read-back
  "Resolve POINTER only inside ROOT, verify the exact retained record, and
  return its reading authority and cited holes."
  [root p expected]
  (let [private-root (trusted-private-root root)]
    (cond
      (nil? private-root) {:status :refused :kind :invalid-private-root}
      (not (valid-pointer? p)) {:status :refused :kind :invalid-snapshot-pointer}
      (not (valid-expected? expected))
      {:status :refused :kind :invalid-expected-reading-pin}
      :else
      (let [content-sha256 (:content-sha256 p)
            location (object-location private-root false content-sha256)
            read-result (when (= :ok (:status location)) (read-object (:final location)))
            object (:value read-result)
            validation (when (map? object)
                         (validate (:record-bytes object) (:expected object)))]
        (cond
          (= :refused (:status location)) location
          (or (= :absent (:status location)) (= :absent (:presence read-result)))
          {:status :absent :kind :snapshot-not-found :pointer p}
          (= :corrupt (:presence read-result))
          {:status :refused :kind :corrupt-snapshot :pointer p}
          (not (and (= object-schema (:schema object))
                    (= content-sha256 (:content-sha256 object))
                    (= content-sha256 (some-> (:record-bytes object) sha256))
                    (= :valid (:status validation))
                    (= (:reading validation) (:reading object))
                    (= (:holes validation) (:holes object))))
          {:status :refused :kind :corrupt-snapshot :pointer p}
          (not= expected (:expected object))
          {:status :stale :kind :stale-reading :pointer p
           :expected expected :found (:expected object)}
          :else
          {:status :current :pointer p :content-sha256 content-sha256
           :reading (:reading object) :holes (:holes object)
           :record-bytes (:record-bytes object)})))))
