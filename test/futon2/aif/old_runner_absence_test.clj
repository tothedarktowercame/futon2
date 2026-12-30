(ns futon2.aif.old-runner-absence-test
  "Check source text without loading or evaluating the files under review."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]))

(def ^:private retired
  (edn/read-string (slurp (io/resource "futon2/aif/old_runner_absence_names.edn"))))

(def ^:private by-namespace
  (group-by namespace (filter qualified-symbol? retired)))

(def ^:private runner-ns "futon2.aif.full-loop-runner")

(defn- tokens [source]
  (re-seq #"[\w.!+?*/-]+" source))

(defn- references [source]
  ;; Keep executable strings and reader quotes. Ignore comments and docstrings.
  ;; A bare symbol in a policy set has no namespace. A namespace/name pair,
  ;; import, qualified name or resolution form identifies the actual var.
  (let [code (str/replace source #"(\((?:ns|defn-?|defmacro|defmulti)\s+[\w.-]+\s+)?\"(?:[^\"\\]++|\\.)*+\"|;[^\r\n]*"
                          (fn [[text doc-prefix]]
                            (cond doc-prefix doc-prefix
                                  (str/starts-with? text ";") " "
                                  :else text)))
        words (set (tokens code))
        aliases (group-by second (re-seq #"([\w.-]+)\s+:as(?:-alias)?\s+([\w.-]+)" code))
        definitions (set (map second (re-seq #"\(def(?:n-?|once|macro)?\s+(?:\^\S+\s+)*([\w!?-]+)" code)))
        private-defs (set (map second (re-seq #"\(defn-\s+([\w!?-]+)" code)))
        current (second (re-find #"\(ns\s+([\w.-]+)" code))]
    (for [[module vars] by-namespace
          :let [prefixes (conj (map last (aliases module)) module)
                locals (set (map name vars))]
          :when (or (= module runner-ns) (some words prefixes)
                    (some #(str/includes? code (str % "/")) prefixes))
          :let [imports (for [[_ target spec] (re-seq #"\[\s*([\w.-]+)\s+([^\[\]]*?:(?:refer|only)\s+(?:\[[^\]]*\]|:all))" code)
                              :when (= module target)]
                          spec)
                referred (for [spec imports
                               [_ names all] (re-seq #":(?:refer|only)\s+(?:\[([^\]]*)\]|(:all))" spec)]
                           (if all locals (tokens names)))
                local-refs (concat
                             (when (= current module) definitions)
                             (when (= module runner-ns)
                               (filter (set (map name (filter #(-> % meta :entry) vars))) private-defs))
                             (mapcat identity referred)
                             (for [[_ target local] (re-seq #"(?:ns-resolve|resolve|requiring-resolve)\s+['\"]?([\w.-]+)[\"]?\s+['\"]?([\w!?-]+)" code)
                                   :when (some #{target} prefixes)]
                               local)
                             (for [[_ target local] (re-seq #"\[\s*['\"]?([\w.-]+)[\"]?\s+['\"]([\w!?-]+)" code)
                                   :when (some #{target} prefixes)]
                               local))]
          var vars
          :when (or (some #(words (str % "/" (name var))) prefixes)
                    (some #{(name var)} local-refs))]
      var)))

(defn- script-references [source]
  (let [words (set (tokens source))]
    (filter #(and (:entry (meta %)) (words (str %))) (by-namespace runner-ns))))

(deftest retired-runner-is-absent
  (let [hits (for [root ["src" "dev" "test" "scripts"]
                   file (file-seq (io/file root))
                   :when (and (.isFile file)
                              (not (str/starts-with? (.getPath file) "test/fixtures/")))
                   :let [scan (cond
                                (re-find #"\.clj[cs]?$" (.getName file)) references
                                (and (= "scripts" root)
                                     (re-find #"\.(sh|py|bb)$" (.getName file))) script-references)]
                   :when scan
                   hit (scan (slurp file))]
               [(.getPath file) hit])]
    (is (every? #(.isDirectory (io/file %)) ["src" "test" "scripts"]))
    (is (empty? hits) (pr-str hits))))

(deftest reference-forms-are-recognized
  (let [var (first (by-namespace runner-ns))
        local (name var)
        imported (str "(ns example (:require [" runner-ns " :as r]))\n")]
    (doseq [form [(str imported "(r/" local ")")
                  (str imported "@#'r/" local)
                  (str "(ns-resolve '" runner-ns " '" local ")")
                  (str "(resolve '" var ")")
                  (pr-str (str var))]]
      (is (= [var] (references form)) form))))

(deftest other-entries-are-legal
  (is (empty? (references "(full-loop-runtime/run-ordinary-opportunity!)")))
  (is (empty? (references "(meta-self-heal-production/close-cause-ticket!)"))))
