(ns futon2.aif.live-field-only-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.cascade-sources :as archival-sources]
            [futon2.report.war-machine :as wm]))

(defn- ns-form [file]
  (with-open [r (java.io.PushbackReader. (io/reader file))] (read r)))

(defn- required-namespaces [form]
  (->> form
       (filter #(and (seq? %) (= :require (first %))))
       first rest
       (keep #(cond (symbol? %) % (vector? %) (first %) :else nil))))

(defn- source-file [sym]
  (let [rel (str/replace (str sym) #"[.-]" {"." "/" "-" "_"})]
    (some #(let [f (io/file % (str rel ".clj"))] (when (.isFile f) f))
          ["src" "scripts"])))

(defn- closure [roots]
  (loop [todo (seq roots) seen #{}]
    (if-let [n (first todo)]
      (if (seen n) (recur (next todo) seen)
          (let [f (source-file n)
                deps (if f (required-namespaces (ns-form f)) [])]
            (recur (concat (next todo) deps) (conj seen n))))
      seen)))

(deftest click-and-preview-have-no-prepared-target-directory
  (testing "the production require closure cannot resolve the archival loader"
    (let [reachable (closure ['futon2.aif.full-loop-runtime 'futon2.report.war-machine])
          production-source (slurp "scripts/futon2/report/war_machine.clj")]
      (is (not (contains? reachable 'futon2.aif.cascade-sources)))
      (is (contains? reachable 'futon2.aif.live-cascade-values))
      (is (not (str/includes? production-source "(:cascade-sources judge-opts)"))
          "production has no caller-supplied prepared-source override"))))

(deftest planted-prepared-target-cannot-enter-live-construction
  (let [planted (archival-sources/load-declared "test/fixtures/prepared-target-trap")
        makeup (outer-state/load-makeup "/home/joe/code/futon2/data/wm-learning/outer-makeup.edn")
        mission {:id "M-live-fixture" :path "/tmp/futon2/holes/missions/M-live-fixture.md"
                 :status-class :active :text "# live\n- [ ] live want\n"
                 :open-holes [{:id "M-live-fixture#one" :kind :unchecked-task
                               :line 2 :text "- [ ] live want"}]}
        sources (wm/live-cascade-source-map makeup [mission] [] "/tmp")]
    (is (= 999 (get-in planted [:beta-by-context :WM :beta]))
        "negative control: the planted prepared target is readable and conflicting")
    (is (= #{"M-live-fixture"} (set (keys (:universes sources)))))
    (is (nil? (get-in sources [:universes "M-prepared-trap"])))
    (is (= 1 (get-in sources [:beta-by-context :WM :beta])))
    (is (= ["M-live-fixture"] (vec (keys (:wants sources)))))))

