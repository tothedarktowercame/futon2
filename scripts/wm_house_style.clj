#!/usr/bin/env bb
(ns wm-house-style
  "Read the closed set as syntax. No source namespace is loaded or evaluated."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is run-tests]]
            [rewrite-clj.node :as node]
            [rewrite-clj.parser :as parser]))

(def roots ["generic/src" "src/futon2/aif/wm"])
(def census-root "/home/joe/storage/axolotl-census")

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
    {(wm "click_entry") '#{new-directory replace-text! write-text! last-choice! move! click!
                            step-id measured-step}
     (wm "saved_store") '#{read-store write-temp! force-directory! publish! compare-and-write! write!}
     (wm "click_run") '#{begin! click-once! write-briefing!}
     (wm "click_steps") '#{decimal}
     (wm "click_briefing") '#{read-click answers-text answer-paragraph changed-answer-row
                               answer-history known-step-tokens unlevelled-review-line
                               unlevelled-reviews-text}
     ;; These dispatch seat or measurement calls, or pass their sources through.
     (wm "whole_click") '#{seat-replies seat-frame drive-indexed drive complete-indexed complete
                           click-indexed click carry-to store'}
     (wm "seat_requests") '#{passage unknown-history-text work-failure-text skim-history-text
                              skim-citation}
     ;; claude-79, EDGE-FILES.md blocks for P-A9-43, P-A9-49, P-A9-52A and P-A9-53 (2027-01-02):
     ;; job records read from Agency, a mission's save written, and words for a page.
     (wm "seat_jobs") '#{instant timed token-cost}
     (wm "operator_answer") '#{write!}
     (wm "split_requests") '#{failure-line}
     (wm "click_ending") '#{skim-text skim-answer-text skim-refusal-words skim-failure-text
                            missing-jobs step-cost-text unmeasured-text unlevelled-review-text}
     (wm "condition_requests") '#{line-before}
     ;; Cache wrappers around the plain belief calculation (claude-77, P-EN-4, futon2 d9b7b6b27).
     ;; The run checker calls the plain calculation, never these.
     "generic/src/futon2/aif/generic/belief_reuse.clj"
     '#{with-rollouts prepared validated-transition? shared-rollout predicted-state
        q-predicted-state rollout-state q-rollout-state novelty-rows predicted-outcomes
        q-predicted-outcomes}
     ;; Reuse tables for logarithms, used only by code that builds a record (P-EN-5, bcbb29504).
     "generic/src/futon2/aif/generic/logcert_reuse.clj"
     '#{with-exp-taylor-cache exp-taylor-key exp-taylor with-certificate-cache print-cache-key
        certificate-key cached-tightening certify-log}
     "generic/src/futon2/aif/generic/precision.clj"
     '#{reuse-record-weights reuse-record-precision-cell}}))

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

(defn- top-definitions [file tree]
  (loop [forms (children tree) ns-name nil result []]
    (if-let [form (first forms)]
      (let [[op name-form] (when (= :list (node/tag form)) (children form))
            op (core-name op)
            name (some-> name-form unhinted token)]
        (cond
          (= 'ns op) (recur (next forms) name result)
          (and ns-name (symbol? name) (#{'def 'defonce 'defn 'defn- 'defmacro 'defmulti
                                        'defrecord 'deftype 'defstruct 'defprotocol} op))
          (recur (next forms) ns-name
                 (conj result {:file file :line (:row (meta form)) :ns ns-name :name name}))
          :else (recur (next forms) ns-name result)))
      result)))

(defn- files []
  (->> roots
       (mapcat #(fs/glob % "**.{clj,cljc,cljs}"))
       (map str)
       sort))

(defn- inspect-files [paths syntax?]
  (reduce (fn [result file]
            (let [tree (parser/parse-string-all (slurp file))
                  definitions (top-definitions file tree)]
              (cond-> (update result :definitions into definitions)
                syntax? (update :findings into (sort-by :line (walk file nil tree))))))
          {:definitions [] :findings []}
          paths))

(defn- git [repo & args]
  (apply process/shell {:dir repo :out :string :err :string :continue true} "git" args))

(defn- nearest-pin [repo census]
  (when (fs/directory? census)
    (->> (fs/list-dir census)
         (keep (fn [dir]
                 (when-let [[_ sha] (re-matches #"futon2-([0-9a-f]{40})" (fs/file-name dir))]
                   (let [verdicts (fs/path dir "verdicts.tsv")]
                     (when (and (fs/regular-file? verdicts)
                                (zero? (:exit (git repo "merge-base" "--is-ancestor" sha "HEAD"))))
                       (let [{:keys [exit out]} (git repo "rev-list" "--count" (str sha "..HEAD"))]
                         (when (zero? exit)
                           {:pin sha :ahead (parse-long (str/trim out)) :verdicts verdicts})))))))
         (sort-by (juxt :ahead :pin))
         first)))

(defn- read-verdicts [path]
  (let [[header & rows] (str/split-lines (slurp (fs/file path)))]
    (when-not (= header "scope\tpath\tline\tns\tname\tstatus\tgap\tgaps\tdetail")
      (throw (ex-info "Unexpected Axolotl TSV header" {:path (str path)})))
    (into {} (map (fn [row]
                    (let [[_ path _ ns-name definition status gap] (str/split row #"\t" -1)]
                      [[(symbol ns-name) (symbol definition)]
                       {:path path :pin-status (keyword status) :gap (not-empty gap)}])))
          rows)))

(def verdict-columns
  [:checked :refused :dependency-only :not-classified :stale :edge])

(defn- verdict-counts [rows]
  (merge (zipmap verdict-columns (repeat 0)) (frequencies (map :status rows))))

(defn- classify [edge-files changed verdicts {:keys [file ns name] :as definition}]
  (let [{:keys [path gap pin-status]} (verdicts [ns name])
        stale? (and pin-status (or (changed file) (changed path)))
        edge? (or (edge-files file) (contains? (get edge-functions file) name))]
    (cond-> (assoc definition :status (cond edge? :edge
                                           stale? :stale
                                           pin-status pin-status
                                           :else :not-classified))
      pin-status (assoc :pin-status pin-status)
      gap (assoc :gap gap)
      stale? (assoc :note "stale: file changed since the pin"))))

(defn- changed-paths [repo & args]
  (let [{:keys [exit out err]} (apply git repo "diff" "--name-only" "--no-renames" "-z" args)]
    (when-not (zero? exit)
      (throw (ex-info "Could not read the changed files" {:error err})))
    (vec (remove empty? (str/split out #"\u0000")))))

(defn- census [repo root paths definitions]
  (if-let [{:keys [pin ahead verdicts]} (nearest-pin repo root)]
    (let [changed (changed-paths repo pin "HEAD")
          dirty (apply changed-paths repo "HEAD" "--" roots)
          edge-files (into #{} (map (comp first key)) allowances)
          rows (mapv (partial classify edge-files (into (set changed) dirty) (read-verdicts verdicts))
                     definitions)
          by-file (group-by :file rows)]
      {:status :ok :pin pin :ahead ahead :changed-files changed :working-tree-files dirty
       :files (mapv (fn [path]
                      (let [definitions (get by-file path [])]
                        {:file path :counts (verdict-counts definitions) :definitions definitions}))
                    paths)
       :scopes (into (sorted-map)
                     (for [[scope root] (map vector ["A" "B"] roots)]
                       [scope (verdict-counts (filter #(str/starts-with? (:file %) (str root "/")) rows))]))
       :counts (verdict-counts rows)})
    {:status :unavailable :reason "no saved Axolotl census pin is an ancestor of HEAD"}))

(defn- totals [hits]
  (let [counts (frequencies (map :kind hits))]
    [(get counts :violation 0) (get counts :review 0)]))

(defn- print-totals [label groups]
  (println)
  (println (str label "\tviolations\treviews"))
  (doseq [[key hits] groups]
    (println (str/join "\t" (cons key (totals hits)))))
  (println (str/join "\t" (cons "Total" (totals (mapcat second groups))))))

(defn- print-table [paths hits]
  (println "axolotl-exact-v1 | Rule 2 omitted (plain arithmetic). Rule 7 requires a support check.")
  (println "file\tline\trule\tkind\treason\tform")
  (doseq [{:keys [file line rule kind reason form]} hits]
    (println (str/join "\t" [file line rule kind reason (pr-str form)])))
  (print-totals "rule" (for [rule [1 3 4 5 6]]
                         [rule (filter #(= rule (:rule %)) hits)]))
  (let [by-file (group-by :file hits)]
    (print-totals "file" (for [file paths] [file (get by-file file)]))))

(defn- verdict-label [status]
  (if (= :not-classified status) "not classified at this pin" (name status)))

(defn- census-summary [{:keys [status pin ahead counts reason]}]
  (if (= :ok status)
    (str "Axolotl pin " pin " | HEAD ahead by " ahead " commits | "
         (str/join ", " (for [key verdict-columns] (str (verdict-label key) "=" (counts key)))))
    (str "Axolotl unavailable | " reason)))

(defn- print-census [{:keys [status files changed-files working-tree-files] :as report}]
  (when (= :ok status)
    (println "Files changed from the pin to HEAD:")
    (doseq [path changed-files] (println path))
    (when (seq working-tree-files)
      (println "Additional closed-set working-tree changes:")
      (doseq [path working-tree-files] (println path)))
    (println (str/join "\t" (cons "file" (map verdict-label verdict-columns))))
    (doseq [{:keys [file counts]} files]
      (println (str/join "\t" (cons file (map counts verdict-columns)))))
    (println "file\tline\tdefinition\tstatus\tfirst gap\tnote")
    (doseq [{:keys [file line ns name status gap note]} (mapcat :definitions files)
            :when (#{:refused :stale :edge} status)]
      (println (str/join "\t" [file line (str ns "/" name) (verdict-label status) gap note]))))
  (println (census-summary report)))

(defn- print-edn [hits report]
  (println "{:findings" (pr-str hits))
  (println " :axolotl" (pr-str report))
  (println " :axolotl-summary" (str (pr-str (census-summary report)) "}")))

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

(defn- fixture-git [repo & args]
  (let [{:keys [exit out err]} (apply git repo "-c" "user.name=Style fixture"
                                     "-c" "user.email=style-fixture@example.invalid" args)]
    (when-not (zero? exit) (throw (ex-info "Fixture git command failed" {:args args :error err})))
    (str/trim out)))

(deftest joins-saved-verdicts-at-the-nearest-ancestor
  (let [temp (fs/create-temp-dir {:prefix "wm-style-test-"})
        repo (fs/create-dir (fs/path temp "repo"))
        published (fs/create-dir (fs/path temp "census"))
        file "generic/src/fixture.clj"
        stale-file "generic/src/stale.clj"
        edge-file "src/futon2/aif/wm/click_steps.clj"
        allowed-file "src/futon2/aif/wm/mission_files.clj"
        sources {file "(ns fixture)\n\n(defn checked [] 1)\n(defn- refused [] 2)\n(def dependency 3)\n(defonce absent 4)"
                 stale-file "(ns stale)\n(defn value [] 1)"
                 edge-file "(ns edge)\n(defn- decimal [] 1)"
                 allowed-file "(ns allowed)\n(defn- read-mission [] 1)"}
        paths (sort (keys sources))
        publish! (fn [pin]
                   (let [dir (fs/create-dir (fs/path published (str "futon2-" pin)))]
                     (spit (fs/file dir "verdicts.tsv")
                           (str/join "\n"
                                     ["scope\tpath\tline\tns\tname\tstatus\tgap\tgaps\tdetail"
                                      (str "A\t" file "\t18\tfixture\tchecked\tchecked\t\t#{}\t")
                                      (str "A\t" file "\t19\tfixture\trefused\trefused\t:gap/seqs\t#{}\tdetail")
                                      (str "A\t" file "\t20\tfixture\tdependency\tdependency-only\t\t#{}\t")
                                      (str "A\t" stale-file "\t2\tstale\tvalue\tchecked\t\t#{}\t")
                                      (str "B\t" edge-file "\t2\tedge\tdecimal\trefused\t:gap/calls\t#{}\tdetail")
                                      (str "B\t" allowed-file "\t2\tallowed\tread-mission\trefused\t:gap/calls\t#{}\tdetail")]))))
        commit! (fn [message]
                  (fixture-git repo "add" ".")
                  (let [tree (fixture-git repo "write-tree")
                        parent (git repo "rev-parse" "--verify" "HEAD")
                        revision (apply fixture-git repo "commit-tree" tree "-m" message
                                        (when (zero? (:exit parent)) ["-p" (str/trim (:out parent))]))]
                    (fixture-git repo "update-ref" "HEAD" revision)
                    revision))]
    (try
      (fixture-git repo "init" "--quiet")
      (doseq [[path source] sources
              :let [target (fs/path repo path)]]
        (fs/create-dirs (fs/parent target))
        (spit (fs/file target) source))
      (let [older (commit! "older")
            pin (commit! "census")
            tree (fixture-git repo "rev-parse" "HEAD^{tree}")
            unrelated (fixture-git repo "commit-tree" tree "-m" "unrelated")]
        (spit (fs/file repo stale-file) "(ns stale)\n(defn value [] 2)")
        (commit! "changed")
        (publish! unrelated)
        (let [definitions (mapcat (fn [path]
                                    (top-definitions path (parser/parse-string-all (slurp (fs/file repo path)))))
                                  paths)]
          (is (= :unavailable (:status (census repo published paths definitions))))
          (publish! older)
          (publish! pin)
          (let [report (census repo published paths definitions)
                by-name (into {} (map (juxt :name identity)) (mapcat :definitions (:files report)))]
            (is (= [pin 1 [stale-file]] ((juxt :pin :ahead :changed-files) report)))
            (is (= {:checked 1 :refused 1 :dependency-only 1 :not-classified 1 :stale 1 :edge 2}
                   (:counts report)))
            (is (= [3 :checked] ((juxt :line :status) (by-name 'checked))))
            (is (= :not-classified (:status (by-name 'absent))))
            (is (= ":gap/seqs" (:gap (by-name 'refused))))
            (is (= [:stale :checked "stale: file changed since the pin"]
                   ((juxt :status :pin-status :note) (by-name 'value))))
            (is (= [:edge :edge] (mapv (comp :status by-name) '[decimal read-mission]))))
          ;; The working tree is what the syntax reader sees.
          (spit (fs/file repo file) (str (sources file) "\n; uncommitted edit"))
          (is (= [file] (:working-tree-files (census repo published paths definitions))))))
      (finally (fs/delete-tree temp)))))

(defn- main [args]
  (if (= ["--self-test"] args)
    (let [{:keys [fail error]} (run-tests 'wm-house-style)]
      (if (zero? (+ fail error)) 0 1))
    (let [axolotl? (= ["--axolotl"] args)
          paths (files)
          {:keys [findings definitions]} (inspect-files paths (not axolotl?))
          report (census "." census-root paths definitions)]
      (cond
        axolotl? (print-census report)
        (= ["--edn"] args) (print-edn findings report)
        :else (do (print-table paths findings)
                  (println (census-summary report))))
      (if (if axolotl? (not= :ok (:status report)) (some #(= :violation (:kind %)) findings))
        1 0))))

(when (= *file* (System/getProperty "babashka.file"))
  (System/exit (main *command-line-args*)))
