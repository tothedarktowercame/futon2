#!/usr/bin/env bb
(ns wm-house-style
  "Read the closed set as syntax. No source namespace is loaded or evaluated."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is run-tests]]
            [rewrite-clj.node :as node]
            [rewrite-clj.parser :as parser]))

(def roots ["generic/src" "src/futon2/aif/wm"])

(def allowances
  {["generic/src/futon2/aif/generic/shell/convert.clj" 1]
   "The shell converts an incoming double to a ratio and records the conversion receipt."
   ;; Edge files named by claude-77, 2027-01-01: no function here is checked against the Lean.
   ["src/futon2/aif/wm/mission_files.clj" 3] "Reads mission files from the checkouts on disk."
   ["src/futon2/aif/wm/entry_field.clj" 3] "Reads the store over HTTP and hashes source files."
   ["src/futon2/aif/wm/mission_inputs.clj" 3]
   "Reads Giraffe's run and the object database and assembles layer 1's input."
   ["src/futon2/aif/wm/pattern_catalogue.clj" 3] "Reads and parses the pattern library."
   ["src/futon2/aif/wm/pattern_catalogue.clj" 5] "Reads and parses the pattern library."
   ;; Edge file named by claude-78 (C73, merged 2027-01-01): whole_click's file readers.
   ["src/futon2/aif/wm/click_readings.clj" 3] "Reads mission text and inputs from disk for a click."})

(def edge-functions
  "Functions at the edge inside files that also hold checked functions (claude-79, 2027-01-01).
  A violation inside one of these top-level definitions is not reported; reviews still are."
  (let [wm #(str "src/futon2/aif/wm/" % ".clj")]
    {(wm "click_entry") '#{new-directory replace-text! write-text! last-choice! move! click!}
     (wm "saved_store") '#{read-store write-temp! force-directory! publish! compare-and-write! write!}
     (wm "click_run") '#{begin! click-once! write-briefing!}
     (wm "click_steps") '#{decimal}
     (wm "click_briefing") '#{read-click}
     (wm "seat_requests") '#{passage}
     (wm "condition_requests") '#{line-before}}))

(def conversions '#{double float bigdec})
(def observers '#{int? class instance? type pr-str print-str})
(def higher-order
  '#{apply comp partial map mapv mapcat filter filterv remove keep keep-indexed
     some every? not-every? not-any? sort sort-by group-by reduce reduce-kv
     juxt complement distinct-by partition-by take-while drop-while})
(def sorted-forms '#{sorted-map sorted-map-by sorted-set sorted-set-by})
(def definitions '#{defrecord deftype defstruct})
(def mutable-forms '#{atom ref agent volatile! transient})
(def arrays '#{make-array into-array object-array boolean-array byte-array char-array
               short-array int-array long-array float-array double-array})
(def primitive-hints
  '#{boolean byte char short int long float double
     booleans bytes chars shorts ints longs floats doubles})
(def collections
  #{"ArrayList" "LinkedList" "Vector" "Stack" "ArrayDeque" "PriorityQueue"
    "HashMap" "IdentityHashMap" "WeakHashMap" "LinkedHashMap" "TreeMap"
    "HashSet" "LinkedHashSet" "TreeSet" "EnumMap" "Hashtable" "Properties" "BitSet"
    "ConcurrentHashMap" "ConcurrentSkipListMap" "ConcurrentSkipListSet"
    "CopyOnWriteArrayList" "CopyOnWriteArraySet" "ConcurrentLinkedQueue"
    "ConcurrentLinkedDeque" "ArrayBlockingQueue" "LinkedBlockingQueue"
    "LinkedBlockingDeque" "PriorityBlockingQueue" "DelayQueue" "SynchronousQueue"
    "LinkedTransferQueue"})

(defn- children [form]
  (when (node/inner? form)
    (remove #(#{:whitespace :newline :comma :comment :uneval} (node/tag %))
            (node/children form))))

(defn- token [form]
  (when (and form (#{:token :keyword} (node/tag form)))
    (node/sexpr form)))

(defn- core-name [form]
  (let [value (token form)]
    (when (and (symbol? value) (or (nil? (namespace value)) (= "clojure.core" (namespace value))))
      (symbol (name value)))))

(defn- unhinted [form]
  (if (= :meta (node/tag form))
    (recur (last (children form)))
    form))

(defn- map-value [form key]
  (when (and form (= :map (node/tag form)))
    (some (fn [[k v]] (when (= key (token k)) v))
          (partition 2 (children form)))))

(defn- primitive-hint? [tag]
  (or (primitive-hints tag)
      (and (string? tag) (re-matches #"\[+[ZBCSIJFD]" tag))
      (and (symbol? tag) (namespace tag)
           (primitive-hints (symbol (namespace tag)))
           (re-matches #"[1-9]" (name tag)))))

(defn- hint [form]
  (let [annotation (first (children form))]
    (or (token annotation) (token (map-value annotation :tag)))))

(defn- private-name? [form]
  (when (= :meta (node/tag form))
    (let [[annotation target] (children form)]
      (or (= :private (token annotation))
          (true? (token (map-value annotation :private)))
          (private-name? target)))))

(defn- precondition? [[args conditions & body]]
  (and (= :vector (node/tag (unhinted args)))
       (seq body)
       (map-value conditions :pre)))

(defn- unchecked-defn? [[_ fname & tail]]
  (let [docstring? (or (string? (token (first tail)))
                       (= :multi-line (some-> (first tail) node/tag)))
        tail (if docstring? (next tail) tail)
        attrs (when (= :map (node/tag (first tail))) (first tail))
        signatures (if attrs (next tail) tail)
        arities (if (= :vector (node/tag (unhinted (first signatures))))
                  [signatures]
                  (map children (filter #(= :list (node/tag %)) signatures)))]
    (and (not (private-name? fname))
         (not (true? (token (map-value attrs :private))))
         (not (true? (token (map-value (last signatures) :private))))
         (not-every? precondition? arities))))

(defn- class-name [sym]
  (when (symbol? sym)
    (last (str/split (str/replace (name sym) #"\.$" "") #"\."))))

(defn- java-collection? [op args]
  (or (and (symbol? op) (str/ends-with? (name op) ".") (collections (class-name op)))
      (and (= 'new op) (collections (class-name (token (first args)))))
      (and (symbol? op) (namespace op)
           (let [owner (class-name (symbol (namespace op)))]
             (or (and (#{"Map" "Set" "List"} owner) (#{"of" "ofEntries" "copyOf"} (name op)))
                 (and (= "Collections" owner)
                      (#{"newSetFromMap" "synchronizedMap" "synchronizedList" "synchronizedSet"}
                       (name op))))))))

(defn- queue? [value]
  (and (symbol? value)
       (= "PersistentQueue" (class-name (if (namespace value) (symbol (namespace value)) value)))))

(defn- call-rule [[head & args :as forms]]
  (let [op (token head)
        core (core-name head)]
    (cond
      (conversions core) [1 :numeric-conversion]
      (and (symbol? op) (#{"Math" "java.lang.Math" "StrictMath" "java.lang.StrictMath"} (namespace op)))
      [1 :math-call]
      (sorted-forms core) [3 :sorted-collection]
      (definitions core) [3 :custom-data-type]
      (mutable-forms core) [3 :mutable-state]
      (arrays core) [3 :array-constructor]
      (= 'vector-of core) [3 :primitive-vector]
      (java-collection? op args) [3 :java-collection]
      (observers core) [4 :observer-call]
      (and (= 'defn core) (unchecked-defn? forms)) [6 :missing-pre])))

(defn- token-rule [form]
  (let [value (token form)]
    (cond
      (and (double? value) (or (Double/isNaN value) (Double/isInfinite value))) [1 :non-finite]
      (or (double? value) (decimal? value)) [1 :decimal-literal]
      (queue? value) [3 :persistent-queue])))

(defn- finding [file owner form [rule reason]]
  (let [kind (if (#{4 6} rule) :review :violation)]
    (when (and rule
               (not (allowances [file rule]))
               (not (and (= :violation kind) (contains? (get edge-functions file #{}) owner))))
      {:file file :line (:row (meta form)) :rule rule :reason reason
       :kind kind
       :form (node/string form)})))

(defn- walk [file owner form]
  (let [tag (node/tag form)
        parts (children form)
        op (core-name (first parts))
        owner (or owner
                  (when (and (= :list tag) ('#{defn defn- def} op))
                    (token (unhinted (second parts)))))]
    (when-not (or (#{:quote :syntax-quote :uneval} tag)
                  (and (= :list tag) (#{'quote 'comment} op)))
      (let [rule (case tag
                   (:list :fn) (call-rule parts)
                   :meta (when (primitive-hint? (hint form)) [5 :primitive-hint])
                   :token (token-rule form)
                   nil)
            members (case tag
                      :map (map first (partition 2 parts))
                      :set parts
                      nil)
            vectors (for [member members :when (= :vector (node/tag (unhinted member)))]
                      (finding file owner member [3 (if (= :map tag) :vector-map-key :vector-set-element)]))
            callbacks (when (and (#{:list :fn} tag) (higher-order op))
                        (for [arg (rest parts) :when (observers (core-name arg))]
                          (finding file owner arg [4 :observer-argument])))
            descendants (if (= :meta tag) [(last parts)] parts)]
        (concat (when-let [hit (finding file owner form rule)] [hit])
                vectors callbacks (mapcat #(walk file owner %) descendants))))))

(defn- scan [file source]
  (->> (parser/parse-string-all source)
       (walk file nil)
       (sort-by :line)
       vec))

(defn- files []
  (->> roots
       (mapcat #(fs/glob % "**.{clj,cljc,cljs}"))
       (map str)
       sort))

(defn- findings []
  (vec (mapcat (fn [file] (scan file (slurp file))) (files))))

(defn- totals [hits]
  (let [counts (frequencies (map :kind hits))]
    [(get counts :violation 0) (get counts :review 0)]))

(defn- print-totals [label groups]
  (println)
  (println (str label "\tviolations\treviews"))
  (doseq [[key hits] groups]
    (println (str/join "\t" (cons key (totals hits)))))
  (println (str/join "\t" (cons "Total" (totals (mapcat second groups))))))

(defn- print-table [hits]
  (println "axolotl-exact-v1 | Rule 2 omitted (plain arithmetic). Rule 7 requires a support check.")
  (println "file\tline\trule\tkind\treason\tform")
  (doseq [{:keys [file line rule kind reason form]} hits]
    (println (str/join "\t" [file line rule kind reason (pr-str form)])))
  (print-totals "rule" (for [rule [1 3 4 5 6]]
                         [rule (filter #(= rule (:rule %)) hits)]))
  (let [by-file (group-by :file hits)]
    (print-totals "file" (for [file (files)] [file (get by-file file)]))))

(deftest syntax-and-lines
  (let [fixture (str/join "\n"
                          ["; 1.25 (Math/log 2)" "\"3.14 ##NaN\"" "#_(double 1.0)"
                           "(comment (atom 3.0))" "1/2" "42N" "1.25" "1e-4" "4M"
                           "(Math/log 1)" "(java.lang.Math/exp 2)" "##Inf" "##-Inf" "##NaN"
                           "(double x)" "(float x)" "(clojure.core/bigdec x)"
                           "(sorted-map)" "(sorted-set)" "(sorted-map-by cmp)" "(sorted-set-by cmp)"
                           "(defrecord R [])" "(deftype T [])" "(defstruct S :a)"
                           "(atom 0)" "(ref 0)" "(agent 0)" "(volatile! 0)" "(transient [])"
                           "(make-array String 1)" "(into-array xs)" "(int-array 2)"
                           "(java.util.HashMap.)" "(new ArrayList)" "(vector-of :int)"
                           "clojure.lang.PersistentQueue/EMPTY" "{[1 2] :key}"
                           "(int? x)" "(class x)" "(instance? X x)" "(type x)"
                           "(= (pr-str x) (print-str y))"
                           "^long x" "^int x" "^double x" "^float x" "^longs xs"
                           "^ints xs" "^doubles xs" "^{:tag bytes} data"
                           "(defn public [x] x)" "(defn- private [x] x)"
                           "(defn ^:private hidden [x] x)" "(defn ok [x] {:pre [(number? x)]} x)"
                           "(defn multi ([] {:pre []} 0) ([x] x))"
                           "^BigInteger x" "^String x" "^objects xs"
                           "(sort-by pr-str xs)" "(every? int? xs)" "^\"[D\" ds" "#{[1] :ok}" "#{:ok :other}"
                           "(defn documented \"first line\nsecond line\" [x] {:pre [(number? x)]} x)"])
        hits (scan "fixture.clj" fixture)
        expected (concat (map #(vector % 1) (range 7 18))
                         (map #(vector % 3) (range 18 38))
                         (map #(vector % 4) [38 39 40 41 42 42])
                         (map #(vector % 5) (range 43 51))
                         [[51 6] [55 6] [59 4] [60 4] [61 5] [62 3]])]
    (is (= expected (map (juxt :line :rule) hits)))
    (is (every? #(= (:kind %) (if (#{4 6} (:rule %)) :review :violation)) hits))
    (is (= ["(pr-str x)" "(print-str y)"] (map :form (filter #(= 42 (:line %)) hits))))))

(deftest allowance-is-file-and-rule-specific
  (let [file "generic/src/futon2/aif/generic/shell/convert.clj"
        source (str (slurp file) "\n(double 0.125)\n(sorted-set)\n")]
    (is (= [3] (map :rule (scan file source))))
    (is (= [1 1 3] (map :rule (scan "other.clj" source))))))

(deftest edge-function-allowance-is-by-function
  (let [file "src/futon2/aif/wm/click_steps.clj"
        source "(defn- decimal [x] (double x))\n(defn other [x] (double x))\n(double 1)\n"]
    (is (= [[2 6] [2 1] [3 1]] (map (juxt :line :rule) (scan file source))))
    (is (= [[1 1] [2 6] [2 1] [3 1]] (map (juxt :line :rule) (scan "other.clj" source))))))

(defn- main [args]
  (if (= ["--self-test"] args)
    (let [{:keys [fail error]} (run-tests 'wm-house-style)]
      (if (zero? (+ fail error)) 0 1))
    (let [hits (findings)]
      (if (= ["--edn"] args) (prn hits) (print-table hits))
      (if (some #(= :violation (:kind %)) hits) 1 0))))

(when (= *file* (System/getProperty "babashka.file"))
  (System/exit (main *command-line-args*)))
