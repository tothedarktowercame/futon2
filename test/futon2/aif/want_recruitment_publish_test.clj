(ns futon2.aif.want-recruitment-publish-test
  "PC-C1e: publishing a recruitment-derived reading through the registry."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.occurrence-square-authoring :as authoring]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.target-reading-registry :as readings]
            [futon2.aif.want-recruitment-publish :as sut]))

(def ^:private mission-text
  "# M-two-rows

Some prose before the first row.

- [ ] first open row
- [x] a ticked row, not recruited
- [ ] second open row
")

(def ^:private record
  {:schema :wm/want-recruitment-v1 :target "M-two-rows"
   :mission-sha256 (identity/sha256 (.getBytes ^String mission-text "UTF-8"))
   :library-commit "l"
   :wants [{:row 5 :row-id (row-id/row-id "M-two-rows" "- [ ] first open row")
            :recruited [{:pattern "a/one" :relation "explains-why-open"
                                :judgement "strong" :because "one because"
                                :why "w" :test "t"}]}
           {:row 7 :row-id (row-id/row-id "M-two-rows" "- [ ] second open row")
            :recruited [{:pattern "b/alone" :relation "says-why-should-close"
                                :judgement "strong" :because "alone because"
                                :why "w" :test "t"}]}]})

(def ^:private two-pattern-record
  (assoc-in record [:wants 0 :recruited]
            [{:pattern "a/one" :relation "explains-why-open"
              :judgement "strong" :because "one because"
              :why "w" :test "t"}
             {:pattern "a/two" :relation "bears-against-the-plan"
              :judgement "moderate" :because "two because"
              :why "w" :test "t"}]))

(def ^:private ^:dynamic *root* nil)
(def ^:private ^:dynamic *mission-file* nil)
(def ^:private ^:dynamic *library* nil)

(defn- fixture [f]
  (let [tmp (java.nio.file.Files/createTempDirectory
             "pc-c1e" (make-array java.nio.file.attribute.FileAttribute 0))
        dir (.toFile tmp)]
    (binding [*root* (io/file dir "readings")
              *mission-file* (io/file dir "M-two-rows.md")
              *library* (io/file dir "library")]
      (spit *mission-file* mission-text)
      (doseq [pattern ["a/one" "a/two" "b/alone"]]
        (let [pf (io/file *library* (str pattern ".flexiarg"))]
          (.mkdirs (.getParentFile pf))
          (spit pf (str "flexiarg body of " pattern))))
      (f))))

(use-fixtures :each fixture)

(defn- sha-fn []
  (fn [pattern]
    (let [pf (io/file *library* (str pattern ".flexiarg"))]
      (when (.isFile pf)
        (identity/sha256 (.getBytes (slurp pf) "UTF-8"))))))

(defn- publish
  [rec]
  (sut/publish! *root* {:record rec :mission-text mission-text
                        :source-path (str *mission-file*)
                        :pattern-sha256 (sha-fn)}))

(defn- excerpt-digest-of
  [text]
  (identity/sha256 (.getBytes ^String text "UTF-8")))

(deftest two-row-record-publishes-and-is-current
  (let [published (publish record)
        digest (excerpt-digest-of mission-text)]
    (is (map? published))
    (is (= :wm/target-reading-v1 (:schema published)))
    (is (= :current-candidate (:status published)))
    (is (= "want-recruitment-analysis/v1" (:validator-version published)))
    (is (= "M-two-rows" (:target-id published)))
    (is (= digest (:excerpt-digest published)))
    (is (= digest (get-in published [:request :task :excerpt_sha256]))
        "request excerpt digest agrees with the record's")
    (is (= mission-text (get-in published [:request :source_text]))
        "the request carries the whole mission text as :source_text")
    (is (= (readings/source-file-digest (str *mission-file*))
           (:source-file-digest published)))
    (let [current (readings/current-reading *root* "M-two-rows" digest)]
      (is (map? current))
      (is (= digest (:excerpt-digest current)))
      (is (= "want-recruitment-analysis/v1" (:validator-version current))
          "current-reading returns the published record as current")
      (is (= (:analysis-digest published) (:analysis-digest current))))))

(deftest refs-list-exactly-the-recruited-pairs
  (let [published (publish record)
        refs (#'authoring/refs published)
        pairs (mapv :occurrence-id refs)]
    (is (= [["a/one" 0] ["b/alone" 1]] (sort-by second pairs))
        "one pair per recruited (pattern, fragment-index), in reading order")
    (is (= "a/one" (:pattern (first refs))))
    (is (= "a/one" (first (:occurrence-id (first refs)))))
    (is (re-matches #"[0-9a-f]{64}"
                    (:pattern-sha256 (first refs)))
        "pattern sha is the library file digest")
    (is (= "- [ ] first open row"
           (:text (:fragment (first refs)))))))

(deftest a-row-with-two-patterns-appears-both-in-refs
  (let [published (publish two-pattern-record)
        pairs (mapv :occurrence-id (#'authoring/refs published))]
    (is (= [["a/one" 0] ["a/two" 0] ["b/alone" 1]]
           (sort-by (juxt second first) pairs))
        "both patterns of row 5 are occurrence ids on fragment 0")))

(deftest builder-refusal-writes-nothing
  (let [stale-record (assoc record :mission-sha256 "deadbeef")
        result (sut/publish! *root* {:record stale-record
                                     :mission-text mission-text
                                     :source-path (str *mission-file*)
                                     :pattern-sha256 (sha-fn)})]
    (is (= {:refusal :mission-text-changed} result)
        "the builder refusal is returned unchanged")
    (is (not (.exists *root*))
        "no directory, hence no file, under the registry root")))

(deftest changed-mission-text-is-not-served-the-old-record
  (let [published (publish record)
        _ (is (map? published))
        changed (str mission-text "- [ ] a third open row\n")
        current (readings/current-reading
                 *root* "M-two-rows" (excerpt-digest-of changed))]
    (is (= :absent (:status current)))
    (is (= :stale-target-reading (:kind current))
        "the old record stays filed under its own digest")
    (is (= [(excerpt-digest-of mission-text)] (:found-digests current))
        "current-reading reports the old digest as found, not current")))

(deftest absent-source-file-refuses-and-writes-nothing
  (doseq [path [nil (str *mission-file* ".gone")]]
    (let [result (sut/publish! *root* {:record record
                                       :mission-text mission-text
                                       :source-path path
                                       :pattern-sha256 (sha-fn)})]
      (is (= {:refusal :source-file-absent :source-path path} result))
      (is (not (.exists *root*))))))
