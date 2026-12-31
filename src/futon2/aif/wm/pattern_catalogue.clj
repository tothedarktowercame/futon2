(ns futon2.aif.wm.pattern-catalogue
  "Supply the identity and four texts for LifecyclePatternInput.FittedPattern
   and LifecycleFirstFit.question. The catalogue makes no fit judgment."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.mission-files :as missions])
  (:import [java.io IOException]
           [java.nio ByteBuffer]
           [java.nio.charset CharacterCodingException StandardCharsets]
           [java.nio.file FileVisitOption Files LinkOption Path]))

(def default-library-root
  (io/file missions/default-code-root "futon3" "library"))

(def ^:private parts [:if :however :because :then])
(def ^:private part-by-name (zipmap (map name parts) parts))

(defn- headings
  "Keep offsets into the original text so nested headings and line endings
   survive intact. A margin @ line always ends the preceding section."
  [text]
  (let [matcher (re-matcher #"(?m)^(?:([ \t]*)[+!][ \t]*([^:\r\n]+?):|@)" text)]
    (loop [result []]
      (if-let [[_ indent name] (re-find matcher)]
        (recur (conj result {:start (.start matcher) :end (.end matcher)
                             :indent (count indent)
                             :part (some-> name str/trim str/lower-case part-by-name)}))
        result))))

(defn- sections [text]
  (let [marks (headings text)]
    (reduce-kv
     (fn [found i {:keys [part indent end]}]
       (if part
         (let [next-heading (first (drop-while #(> (:indent %) indent) (subvec marks (inc i))))
               body (subs text end (or (:start next-heading) (count text)))]
           (update found part (fnil conj []) (str/trim body)))
         found))
     {} marks)))

(defn- section-reasons [sections part]
  (let [bodies (get sections part)
        n (count bodies)]
    (cond-> []
      (zero? n) (conj [:missing part n])
      (some str/blank? bodies) (conj [:empty part n])
      (> n 1) (conj [:repeated part n]))))

(defn- inspect-file [path bytes]
  (let [decoded (try
                  (str (.decode (.newDecoder StandardCharsets/UTF_8) (ByteBuffer/wrap bytes)))
                  (catch CharacterCodingException _ nil))
        ;; Replacement characters are only for reporting other faults.
        text (or decoded (String. ^bytes bytes StandardCharsets/UTF_8))
        ids (mapv second (re-seq #"(?m)^[ \t]*@(?:flexiarg|arg)[ \t]+(\S+)" text))
        sections (sections text)
        reasons (cond-> []
                  (nil? decoded) (conj :invalid-utf8)
                  (empty? ids) (conj :missing-id)
                  (> (count ids) 1) (conj [:duplicate-id-lines (count ids)]))
        reasons (into reasons (mapcat #(section-reasons sections %) parts))]
    {:ids ids
     :result (if (seq reasons)
               {:path path :unread reasons}
               (into {:path path :id (first ids) :hash (host/sha256 bytes)}
                     (map (fn [part] [part (first (sections part))]) parts)))}))

(defn parse
  "Parse one relative path and its bytes. Return exactly one text per part
   or all applicable reasons for refusing the file."
  [path bytes]
  (:result (inspect-file path bytes)))

(defn- read-file [^Path root ^Path file]
  (let [path (str (.relativize root file))]
    (try
      (inspect-file path (Files/readAllBytes file))
      (catch IOException _
        {:ids [] :result {:path path :unread [:read-failed]}}))))

(defn- catalogue [files]
  (let [paths (reduce (fn [by-id {:keys [ids result]}]
                        (reduce #(update %1 %2 (fnil conj []) (:path result))
                                by-id (distinct ids)))
                      {} files)]
    (reduce
     (fn [out {:keys [ids result]}]
       (let [path (:path result)
             duplicates (for [id (distinct ids)
                              :let [others (filterv #(not= path %) (paths id))]
                              :when (seq others)]
                          [:duplicate-id id others])
             reasons (into (vec (:unread result)) duplicates)]
         (if (seq reasons)
           (update out :unread conj {:path path :unread reasons})
           (update out :patterns conj result))))
     {:patterns [] :unread []} files)))

(defn read-library
  "Read all .flexiarg files in relative path order. Report every colliding
   path, including a file that also has a section error."
  ([] (read-library default-library-root))
  ([root]
   (let [root (.toPath (io/file root))
         options (make-array LinkOption 0)]
     (with-open [tree (Files/walk root (make-array FileVisitOption 0))]
       (->> (iterator-seq (.iterator tree))
            (filter #(str/ends-with? (str %) ".flexiarg"))
            (remove #(Files/isDirectory % options))
            (sort-by #(str (.relativize root %)))
            (mapv #(read-file root %))
            catalogue)))))
