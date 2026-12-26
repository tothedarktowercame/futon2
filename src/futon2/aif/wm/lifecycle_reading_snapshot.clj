(ns futon2.aif.wm.lifecycle-reading-snapshot
  "Private-root, content-addressed retention for a validated target reading and
  the lifecycle residual identities explicitly bound to it.  This namespace
  neither finds publications nor assigns authority; callers supply all bytes,
  pins, residuals, and the store root."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.string :as str])
  (:import [java.io PushbackReader StringReader]
           [java.nio.charset StandardCharsets]
           [java.nio.file FileAlreadyExistsException Files LinkOption Path StandardOpenOption]
           [java.nio.file.attribute PosixFilePermission]
           [java.security MessageDigest]
           [java.util HexFormat]))

(def ^:private publication-schema :wm/target-reading-v1)
(def ^:private pointer-schema :wm.lifecycle/reading-snapshot-pointer-v1)
(def ^:private object-schema :wm.lifecycle/reading-snapshot-v1)
(def ^:private pin-keys
  [:target-id :excerpt-digest :source-file-digest :analysis-digest])
(def ^:private digest-pattern #"[0-9a-f]{64}")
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
        ;; Files/write returns only after its channel is closed, so TEMPORARY
        ;; names complete bytes before the publication primitive runs.
        (Files/write temporary (stored-bytes value)
                     (into-array StandardOpenOption
                                 [StandardOpenOption/TRUNCATE_EXISTING StandardOpenOption/WRITE]))
        (*before-publish* temporary final)
        (try
          ;; createLink atomically installs a new directory entry for the
          ;; complete inode and explicitly fails if FINAL already exists.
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
        (finally
          ;; Only the unique sibling minted by this invocation is removed.
          (Files/deleteIfExists temporary))))))

(defn- read-object [^Path file]
  (cond
    (not (Files/exists file nofollow)) {:presence :absent}
    (or (Files/isSymbolicLink file) (not (Files/isRegularFile file nofollow)))
    {:presence :corrupt}
    :else
    (try {:presence :present :value (edn/read-string (slurp (.toFile file)))}
         (catch RuntimeException _ {:presence :corrupt}))))

(defn retain!
  "Retain exact validated publication bytes and explicit residual bindings in
  ROOT. EXPECTED contains exactly the four independent registry pins. Returns
  a deterministic content pointer. Existing content is compared, never
  replaced."
  [root publication-bytes expected residuals]
  (let [private-root (trusted-private-root root)
        publication (when (string? publication-bytes) (read-one publication-bytes))]
    (cond
      (nil? private-root)
      {:status :refused :kind :invalid-private-root}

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
  "Resolve POINTER only inside supplied ROOT and verify exact retained bytes.
  Missing content is :absent. A retained object whose independent expected
  pins no longer agree is :stale. An empty :residuals vector remains current."
  [root p expected]
  (let [private-root (trusted-private-root root)]
    (cond
      (nil? private-root)
      {:status :refused :kind :invalid-private-root}

      (not (valid-pointer? p))
      {:status :refused :kind :invalid-snapshot-pointer}

      (not (valid-expected? expected))
      {:status :refused :kind :invalid-expected-reading-pins}

      :else
      (let [content-sha256 (:content-sha256 p)
            location (object-location private-root false content-sha256)
            read-result (when (= :ok (:status location)) (read-object (:final location)))
            object (:value read-result)]
        (cond
          (= :refused (:status location)) location

          (or (= :absent (:status location)) (= :absent (:presence read-result)))
          {:status :absent :kind :snapshot-not-found :pointer p}

          (= :corrupt (:presence read-result))
          {:status :refused :kind :corrupt-snapshot :pointer p}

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
           :publication-bytes (:publication-bytes object)})))))
