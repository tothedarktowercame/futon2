(ns futon2.aif.concern-graph-test
  "Stop 1 reader concern graph checking and record projection, record-only."
  (:require [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.concern-graph :as concern-graph]
            [futon2.aif.concern-record :as concern-record]
            [futon2.aif.mission-hole-wants :as mhw]))

(def ^:private fixture-dir "test/resources/concern-graph")
(def ^:private mission-id "M-typed-memories")

(defn- read-json [name]
  (json/parse-string (slurp (str fixture-dir "/" name)) true))

(def ^:private pack (read-json "pack-v2.json"))
(def ^:private mission-text (slurp (str fixture-dir "/M-typed-memories.md")))
(def ^:private seal (read-json "stop-1b-concern-graph-M-typed-memories.json"))

(defn- reader [name]
  (read-json (str name ".json")))

(defn- mission-graph [reader-value]
  (or (get-in reader-value [:graphs (keyword mission-id)])
      (get-in reader-value [:graphs (keyword (str "mission:" mission-id))])))

(defn- sha256 [^String value]
  (let [digest (java.security.MessageDigest/getInstance "SHA-256")]
    (apply str (map #(format "%02x" %)
                    (.digest digest (.getBytes value "UTF-8"))))))

(defn- checked [reader-value]
  (concern-graph/check pack mission-text (mission-graph reader-value)))

(deftest all-three-reader-graphs-pass-the-reference-check
  (doseq [name ["zai-2" "zai-3" "zai-17"]]
    (let [graph (mission-graph (reader name))
          result (concern-graph/check pack mission-text graph)]
      (is (= (count (:statements graph)) (count (:kept result))) name)
      (is (= [] (:dropped result)) name))))

(deftest malformed-statements-have-distinct-reasons
  (let [base (mission-graph (reader "zai-2"))
        first-statement (first (:statements base))
        bad-quote (assoc-in base [:statements 0 :quote]
                            "is captured only as typed dialogue — raw material, not memory.")
        about-index (first (keep-indexed #(when (= "about" (:type %2)) %1)
                                         (:statements base)))
        bad-object (assoc-in base [:statements about-index :object] "thing:does-not-exist")
        bad-mint (assoc-in base [:mints 0 :links]
                           [{:type "needs" :to "thing:does-not-exist"}])
        wants-index (first (keep-indexed #(when (= "wants" (:type %2)) %1)
                                         (:statements base)))
        bad-want (assoc-in base [:statements wants-index :object] "row:1")
        extra-serves (update base :statements conj first-statement)]
    (testing "quote changed by one word"
      (is (= [:quote-not-at-lines] (mapv :why (:dropped (concern-graph/check pack mission-text bad-quote))))))
    (testing "unknown pack token"
      (is (= [:object-unknown] (mapv :why (:dropped (concern-graph/check pack mission-text bad-object))))))
    (testing "mint with no link to a pack token"
      (is (= [:object-unknown] (mapv :why (:dropped (concern-graph/check pack mission-text bad-mint))))))
    (testing "want object is not a checklist row"
      (is (= [:not-a-checklist-row] (mapv :why (:dropped (concern-graph/check pack mission-text bad-want))))))
    (testing "second serves exceeds the declared limit"
      (is (= [:over-limit] (mapv :why (:dropped (concern-graph/check pack mission-text extra-serves))))))))

(defn- statement-part [reader-value]
  (concern-graph/statement-part
   {:reader (:reader reader-value)
    ;; This computed authority pin moved again when B19 was added by Joe's
    ;; 2026-12-04 ruling.
    :pack-sha256 (sha256 (slurp (str fixture-dir "/pack-v2.json")))
    :mission-sha256 (sha256 mission-text)
    :checked (checked reader-value)}))

(deftest checked-graph-populates-the-record-and-agrees-with-the-seal
  (let [reader-value (reader "zai-2")
        part (statement-part reader-value)
        record (concern-record/build
                {:target mission-id
                 :statement part
                 :checkbox-rows (mhw/checkbox-rows mission-id mission-text)})
        agreement (concern-graph/agrees-with-seal? record seal)]
    (is (= :wm/concern-statement-v1 (:schema part)))
    (is (= "capability:K10" (get-in part [:serves :token])))
    (is (= "agent-initiated typed memory write tool (memory_record over the futon1b hypergraph)"
           (get-in part [:lacks 0 :name])))
    (is (seq (get-in part [:lacks 0 :links])))
    (is (:agrees? agreement))
    (is (= #{86 88 89} (get-in agreement [:wants :record])))
    (is (= #{86 88 89} (get-in agreement [:wants :sealed])))))

(deftest a-different-primary-serves-does-not-agree
  (let [reader-value (reader "zai-2")
        part (assoc-in (statement-part reader-value) [:serves :token] "capability:K7")
        record (concern-record/build
                {:target mission-id
                 :statement part
                 :checkbox-rows (mhw/checkbox-rows mission-id mission-text)})
        agreement (concern-graph/agrees-with-seal? record seal)]
    (is (false? (:agrees? agreement)))
    (is (false? (get-in agreement [:serves :agrees?])))
    (is (true? (get-in agreement [:wants :agrees?])))))

(deftest an-absent-serves-never-agrees
  (let [record (concern-record/build
                {:target mission-id
                 :checkbox-rows (mhw/checkbox-rows mission-id mission-text)})]
    (is (false? (:agrees? (concern-graph/agrees-with-seal? record {:statements []}))))
    (is (false? (:agrees? (concern-graph/agrees-with-seal? record seal))))))

(deftest the-seals-card-as-a-secondary-agrees-and-says-it-is-not-primary
  (let [part (-> (statement-part (reader "zai-2"))
                 (assoc-in [:serves :token] "capability:K5")
                 (assoc :also-serves [{:token "capability:K7"} {:token "capability:K10"}]))
        record (concern-record/build
                {:target mission-id :statement part
                 :checkbox-rows (mhw/checkbox-rows mission-id mission-text)})
        agreement (concern-graph/agrees-with-seal? record seal)]
    (is (true? (:agrees? agreement)))
    (is (false? (get-in agreement [:serves :sealed-is-primary?])))))
