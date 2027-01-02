(ns futon2.aif.wm.closed-set-test
  "Inspect source without loading the layer namespaces or running their effects."
  (:require [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [clojure.tools.reader :as reader]
            [clojure.tools.reader.reader-types :as rt]))

(def entries
  '[futon2.aif.wm.benefit-observations
    futon2.aif.wm.click-entry
    futon2.aif.wm.click-briefing
    futon2.aif.wm.click-run
    futon2.aif.wm.click-steps
    futon2.aif.wm.entry-choice
    futon2.aif.wm.entry-field
    futon2.aif.wm.mission-choice
    futon2.aif.wm.mission-expanded-record
    futon2.aif.wm.mission-inputs
    futon2.aif.wm.mission-menu
    futon2.aif.wm.mission-record
    futon2.aif.wm.mission-run-record
    futon2.aif.wm.mission-survivors
    futon2.aif.wm.mission-classes
    futon2.aif.wm.pattern-catalogue
    futon2.aif.wm.pattern-requests
    futon2.aif.wm.condition-requests
    futon2.aif.wm.naming-requests
    futon2.aif.wm.seat-requests
    futon2.aif.wm.seat-jobs
    futon2.aif.wm.step-cost
    futon2.aif.wm.split-requests
    futon2.aif.wm.plan-typing-choice
    futon2.aif.wm.plan-split-row
    futon2.aif.wm.plan-next-move
    futon2.aif.wm.plan-move
    futon2.aif.wm.plan-retype
    futon2.aif.wm.plan-steps
    futon2.aif.wm.hole-steps
    futon2.aif.wm.plan-trial
    futon2.aif.wm.plan-turn
    futon2.aif.wm.saved-store
    futon2.aif.wm.cost-store
    futon2.aif.wm.occasion-store
    futon2.aif.wm.operator-answer
    futon2.aif.wm.whole-click
    futon2.aif.wm.lifecycle-click
    futon2.aif.wm.lifecycle-retype
    futon2.aif.wm.lifecycle-split
    futon2.aif.wm.lifecycle-split-move
    futon2.aif.wm.lifecycle-entry
    futon2.aif.wm.lifecycle-start
    futon2.aif.wm.lifecycle-first-step
    futon2.aif.wm.lifecycle-first-fit
    futon2.aif.wm.lifecycle-exit-order
    futon2.aif.wm.lifecycle-exit-step
    futon2.aif.wm.lifecycle-hole-choice])

(def allowed #{})

(def ^:private allowed-writers #{'futon2.aif.wm.click-entry 'futon2.aif.wm.operator-answer})
(def ^:private writer 'futon2.aif.wm.saved-store/write!)
(def ^:private review-writer 'futon2.aif.wm.click-review/write!)
(def ^:private answer-writer 'futon2.aif.wm.operator-answer/write!)

(defn- root [lib]
  (cond
    (str/starts-with? (str lib) "futon2.aif.wm.") "src"
    (str/starts-with? (str lib) "futon2.aif.generic.") "generic/src"))

(defn- platform? [lib]
  (boolean (re-find #"^(?:clojure|java|javax)\." (str lib))))

(defn- specs [header]
  (for [clause (drop 2 header)
        :when (and (seq? clause) (#{:require :use} (first clause)))
        spec (rest clause)]
    (if (symbol? spec)
      [spec {}]
      [(first spec) (apply hash-map (rest spec))])))

(defn- aliases [specs]
  (into {} (for [[lib opts] specs, alias (keep opts [:as :as-alias])]
             [alias lib])))

(defn- forms [lib text]
  (let [file (io/file (root lib) (str (-> (str lib)
                                          (str/replace "." "/")
                                          (str/replace "-" "_")) ".clj"))
        opts {:eof ::end :read-cond :allow :features #{:clj}}]
    (with-open [r (if text (java.io.StringReader. text) (io/reader file))]
      (binding [reader/*read-eval* false]
        (let [input (rt/indexing-push-back-reader r)
              header (reader/read opts input)]
          (binding [reader/*alias-map* (aliases (specs header))]
            (loop [out [header]]
              (let [form (reader/read opts input)]
                (if (= ::end form) out (recur (conj out form)))))))))))

(defn- literal [x]
  (when (and (seq? x) (= 'quote (first x)) (= 2 (count x)) (symbol? (second x)))
    (second x)))

(defn- imported-classes [clauses]
  (into (set (keys (ns-imports 'clojure.core)))
        (for [clause clauses :when (= :import (first clause))
              spec (rest clause)
              class (if (symbol? spec)
                      [(symbol (last (str/split (str spec) #"\.")))]
                      (rest spec))]
          class)))

(defn- scan [from text]
  (let [[header & body] (forms from text)
        clauses (filter seq? (drop 2 header))
        classes (imported-classes clauses)
        specs (specs header)
        aliases (aliases specs)
        referred (into {} (for [[lib opts] specs
                                :when (sequential? (:refer opts))
                                v (:refer opts) :when (symbol? v)]
                            [(get (:rename opts) v v) (symbol (str lib) (name v))]))
        writer-refs (into {} (for [[lib opts] specs
                                   :when (or (= :all (:refer opts))
                                             (some #(= :use (first %)) clauses))
                                   target [writer review-writer answer-writer]
                                   :when (= (str lib) (namespace target))]
                               [(get (:rename opts) 'write! 'write!) target]))
        writers (atom #{})
        deps (atom #{})
        edges (atom #{})
        errors (atom [])
        fail! #(swap! errors conj [from %1 %2])]
    (letfn [(dependency! [lib]
              (cond
                (root lib) (swap! deps conj lib)
                ;; The JSONL reader uses the same JSON library as the WM snapshot reader.
                (and (= from 'futon2.aif.wm.benefit-observations) (= lib 'cheshire.core)) nil
                (or (platform? lib) (classes lib)) nil
                :else (fail! :outside-namespace lib)))
            (var! [sym]
              (when (= writer sym) (swap! writers conj from))
              (when (or (= review-writer sym) (= answer-writer sym)) (fail! :operator-only sym))
              (let [lib (symbol (namespace sym))
                    edge [from lib (symbol (name sym))]]
                (if (allowed edge)
                  (swap! edges conj edge)
                  (dependency! lib))))
            (qualified [sym]
              (if-let [prefix (namespace sym)]
                (let [lib (symbol prefix)]
                  (symbol (str (get aliases lib lib)) (name sym)))
                (or (get referred sym) (get writer-refs sym))))
            (lookup! [op args]
              (let [target (literal (first args))]
                (cond
                  (#{'resolve 'requiring-resolve 'find-var} op)
                  (if (and (= 1 (count args)) target (namespace target))
                    (var! target)
                    (fail! :nonliteral-lookup (cons op args)))

                  (= 'ns-resolve op)
                  (if (and (= 2 (count args)) target (literal (second args)))
                    (var! (symbol (str target) (name (literal (second args)))))
                    (fail! :nonliteral-lookup (cons op args)))

                  (#{'require 'use 'find-ns 'the-ns 'ns-publics 'ns-interns 'ns-map
                     'ns-aliases 'ns-refers 'ns-imports 'refer 'in-ns} op)
                  (if (seq args)
                    (doseq [arg args]
                      (if-let [lib (literal arg)]
                        (dependency! lib)
                        (fail! :nonliteral-lookup (cons op args))))
                    (fail! :nonliteral-lookup (cons op args)))

                  :else (fail! :dynamic-loading (cons op args)))))
            (walk! [form locals]
              (when-let [tag (:tag (meta form))]
                (when (symbol? tag) (walk! tag locals)))
              (cond
                (symbol? form)
                (if-let [sym (qualified form)]
                  (var! sym)
                  (when (and (str/includes? (str form) ".")
                             (not (str/starts-with? (str form) "."))
                             (not (platform? form))
                             (not (classes (symbol (str/replace (str form) #"\.$" "")))))
                    (fail! :outside-symbol form)))

                (seq? form)
                (let [[head & args] form
                      op (when (symbol? head)
                           (let [sym (or (qualified head) head)]
                             (when (or (nil? (namespace sym)) (= "clojure.core" (namespace sym)))
                               (symbol (name sym)))))
                      bindings (cond
                                 (#{'defn 'defn- 'fn 'fn*} op) (first (filter vector? args))
                                 (#{'let 'let* 'loop 'loop*} op) (take-nth 2 (first args)))
                      locals (into locals (filter symbol? bindings))]
                  (when (and (not (locals head))
                             (#{'resolve 'requiring-resolve 'ns-resolve 'find-var 'require 'use
                                'find-ns 'the-ns 'ns-publics 'ns-interns 'ns-map 'ns-aliases
                                'ns-refers 'ns-imports 'refer 'in-ns 'load 'load-file
                                'load-string 'eval 'intern 'import 'create-ns} op))
                    (lookup! op args))
                  (doseq [child form] (walk! child locals)))

                (coll? form) (doseq [child form] (walk! child locals))))]
      (when-not (= ['ns from] (vec (take 2 header)))
        (fail! :wrong-namespace header))
      (doseq [[lib _] specs]
        (dependency! lib))
      (doseq [clause clauses :when (not (#{:require :use} (first clause)))]
        (walk! clause #{}))
      (doseq [form body] (walk! form #{}))
      {:deps @deps :edges @edges :errors @errors :writers @writers})))

(defn audit
  "Optionally include one additional [namespace source] in memory."
  ([] (audit nil))
  ([extra] (audit entries extra))
  ([roots [extra text]]
   (loop [pending (cond-> roots extra (conj extra)) seen #{} edges #{} errors [] writers #{}]
     (if-let [lib (first pending)]
       (if (seen lib)
         (recur (rest pending) seen edges errors writers)
         (let [result (scan lib (when (= lib extra) text))]
           (recur (concat (rest pending) (:deps result))
                  (conj seen lib) (into edges (:edges result)) (into errors (:errors result))
                  (into writers (:writers result)))))
       {:namespaces seen :edges edges :errors errors :writers writers}))))

(deftest no-saved-store-writers
  (is (= allowed-writers (:writers (audit)))))

(defn- source-files []
  (for [root ["src/futon2/aif/wm" "generic/src"]
        file (file-seq (io/file root))
        :when (and (.isFile file) (re-find #"\.clj[cs]?$" (.getName file)))]
    file))

(defn- store-mentions
  "Every closed-set file naming the store, reachable from entries or not."
  [files]
  (set (for [file files
             :when (and (not= "saved_store.clj" (.getName file))
                        (str/includes? (slurp file) "saved-store"))]
         (.getName file))))

(deftest no-unlisted-file-names-the-store
  (is (< 100 (count (source-files))))
  (is (= #{"click_entry.clj" "operator_answer.clj" "cost_store.clj" "occasion_store.clj"} (store-mentions (source-files)))))

(deftest no-review-writers
  ;; Check even files outside the entry closure. The review namespace defines
  ;; the function, and the briefing may refer to its reader.
  (doseq [file (source-files)
          :let [text (slurp file)]
          :when (str/includes? text "click-review")]
    (let [lib (second (first (forms 'futon2.aif.wm.click-review text)))]
      (is (not-any? #(= :operator-only (second %)) (:errors (scan lib text))) (str file)))))

(deftest no-caller-of-operator-answer
  (doseq [file (source-files)
          :let [text (slurp file)]
          :when (str/includes? text "operator-answer")]
    (let [lib (second (first (forms 'futon2.aif.wm.operator-answer text)))]
      (is (not-any? #(= [:operator-only answer-writer] (subvec % 1))
                    (:errors (scan lib text))) (str file))))
  (let [lib 'futon2.aif.wm.planted
        text "(ns futon2.aif.wm.planted (:require [futon2.aif.wm.operator-answer :as a]))
              (a/write! dir id index words receipt true)"]
    (is (some #{[lib :operator-only answer-writer]} (:errors (audit [lib text]))))))

(deftest detects-review-writer
  (let [lib 'futon2.aif.wm.planted]
    (doseq [source ["(ns futon2.aif.wm.planted) (futon2.aif.wm.click-review/write! root id answer)"
                    "(ns futon2.aif.wm.planted (:require [futon2.aif.wm.click-review :as r]))
                     (r/write! root id answer)"
                    "(ns futon2.aif.wm.planted (:require [futon2.aif.wm.click-review :refer [write!]
                                                         :rename {write! save!}]))
                     (save! root id answer)"
                    "(ns futon2.aif.wm.planted (:require [futon2.aif.wm.click-review :refer :all]))
                     (write! root id answer)"
                    "(ns futon2.aif.wm.planted (:use [futon2.aif.wm.click-review :only [write!]]))
                     (write! root id answer)"
                    "(ns futon2.aif.wm.planted) (requiring-resolve 'futon2.aif.wm.click-review/write!)"]]
      (is (some #{[lib :operator-only review-writer]} (:errors (audit [lib source]))) source))))

;; A12 moves these authored clauses. Both mention the jobs route in prose.
(def ^:private a12-agency-mentions
  {"src/futon2/aif/wm/authored/req_b8731316.clj" 'futon2.aif.wm.authored.req-b8731316
   "src/futon2/aif/wm/authored/req_e9bbe66d.clj" 'futon2.aif.wm.authored.req-e9bbe66d})

(deftest only-seat-jobs-names-agency-routes
  (let [mentions (set (for [file (source-files)
                            :when (re-find #"api/alpha/bell|invoke/jobs" (slurp file))]
                        (.getPath file)))
        reachable (:namespaces (audit))]
    (is (= (conj (set (keys a12-agency-mentions)) "src/futon2/aif/wm/seat_jobs.clj")
           mentions))
    (is (empty? (set/intersection reachable (set (vals a12-agency-mentions)))))))

(deftest detects-writer-references
  (let [lib 'futon2.aif.wm.planted]
    (doseq [source ["(ns futon2.aif.wm.planted) (futon2.aif.wm.saved-store/write! d p r)"
                    "(ns futon2.aif.wm.planted (:require [futon2.aif.wm.saved-store :as anywhere]))
                     (anywhere/write! d p r)"
                    "(ns futon2.aif.wm.planted (:require [futon2.aif.wm.saved-store :refer [write!]]))
                     (write! d p r)"
                    "(ns futon2.aif.wm.planted (:require [futon2.aif.wm.saved-store :refer [write!]
                                                         :rename {write! save!}]))
                     (save! d p r)"
                    "(ns futon2.aif.wm.planted (:require [futon2.aif.wm.saved-store :refer :all]))
                     (write! d p r)"
                    "(ns futon2.aif.wm.planted (:use [futon2.aif.wm.saved-store :only [write!]]))
                     (write! d p r)"]]
      (is (= #{lib} (:writers (scan lib source))) source))))

(deftest closed-set
  (let [{:keys [edges errors]} (audit)]
    (is (empty? errors) (pr-str errors))
    (is (= allowed edges) (str "Unused exceptions: " (set/difference allowed edges)))))

(deftest planted-namespace
  (let [lib 'futon2.aif.wm.planted
        inspect (fn [text] (audit [lib text]))]
    (doseq [[text outside]
            [["(ns futon2.aif.wm.planted (:require [futon2.aif.belief :as b]))"
              'futon2.aif.belief]
             ["(ns futon2.aif.wm.planted) (requiring-resolve 'futon2.aif.belief/read)"
              'futon2.aif.belief]
             ["(ns futon2.aif.wm.planted) (futon2.aif.belief/read)"
              'futon2.aif.belief]
             ["(ns futon2.aif.wm.planted) (requiring-resolve 'futon3c.cascade.live-r1/item-r1)"
              'futon3c.cascade.live-r1]]]
      (is (some #{[lib :outside-namespace outside]} (:errors (inspect text))) text))
    (let [result (inspect "(ns futon2.aif.wm.planted (:require [futon2.aif.wm.lifecycle-exit-order :as exits])) (exits/order false)")]
      (is (contains? (:namespaces result) lib))
      (is (empty? (:errors result)))
      (is (= allowed (:edges result))))))

(def ^:private field-entries
  '[futon2.aif.wm.whole-click futon2.aif.wm.lifecycle-click futon2.aif.wm.lifecycle-entry futon2.aif.wm.entry-choice
    futon2.aif.wm.entry-field futon2.aif.wm.mission-inputs
    futon2.aif.wm.mission-run-record])

(def ^:private table-namespaces
  '#{futon2.aif.wm.lifecycle-hole-table futon2.aif.wm.lifecycle-hole-lines
     futon2.aif.wm.lifecycle-write-back})

(defn- table-dependencies [extra]
  (set/intersection table-namespaces (:namespaces (audit field-entries extra))))

(deftest no-table-in-layer-one
  (let [found (table-dependencies nil)]
    (is (empty? found) (pr-str found)))
  (doseq [lib table-namespaces]
    (let [plant ['futon2.aif.wm.planted
                 (str "(ns futon2.aif.wm.planted (:require [" lib " :as planted]))")]]
      (is (contains? (table-dependencies plant) lib)))))
