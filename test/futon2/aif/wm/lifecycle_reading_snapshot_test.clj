(ns futon2.aif.wm.lifecycle-reading-snapshot-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.util HexFormat]))

(defn- api [sym]
  (if (io/resource "futon2/aif/wm/lifecycle_reading_snapshot.clj")
    (requiring-resolve (symbol "futon2.aif.wm.lifecycle-reading-snapshot" (name sym)))
    (fn [& _] {:status :snapshot-not-implemented})))

(defn- temp-root []
  (.toFile (java.nio.file.Files/createTempDirectory
            "lifecycle-reading-snapshot"
            (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- sha256 [^String text]
  (.formatHex (HexFormat/of)
              (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes text StandardCharsets/UTF_8))))

(def d1 (apply str (repeat 64 "1")))
(def d2 (apply str (repeat 64 "2")))
(def d3 (apply str (repeat 64 "3")))
(def d4 (apply str (repeat 64 "4")))

(defn- publication [analysis-digest published-at]
  (array-map
   :schema :wm/target-reading-v1 :status :current-candidate
   :target-id "M-prepared" :source-path "/replaceable/M-prepared.md"
   :excerpt-digest d1 :source-file-digest d2
   :request {:task {:target_id "M-prepared" :excerpt_sha256 d1 :content_sha256 d2}}
   :analysis {:status "analyzed" :sentences [{:id "s1"}]}
   :analysis-digest analysis-digest :validator-version 1
   :validation {:status :valid :cascade-count 1}
   :published-at published-at))

(defn- publication-bytes [publication] (str (pr-str publication) "\n"))

(def expected
  {:target-id "M-prepared" :excerpt-digest d1 :source-file-digest d2
   :analysis-digest d3})

(deftest immutable-content-pointed-snapshots-across-two-publications
  (let [root (temp-root)
        first-bytes (publication-bytes (publication d3 "prepared/t1"))
        second-bytes (publication-bytes (publication d4 "prepared/t2"))
        residuals [{:id "prepared/local" :resolver :local}
                   {:id "prepared/operator" :resolver :operator}]
        retain! (api 'retain!) read-back (api 'read-back)
        p1 (retain! root first-bytes expected residuals)
        p1-again (retain! root first-bytes expected residuals)
        p2 (retain! root second-bytes (assoc expected :analysis-digest d4) [])]
    (testing "exact publication bytes determine a stable pointer"
      (is (= :retained (:status p1)))
      (is (= (sha256 first-bytes) (:content-sha256 p1)))
      (is (= (:pointer p1) (:pointer p1-again)))
      (is (= :existing (:disposition p1-again)))
      (is (= [:refused :content-address-collision]
             ((juxt :status :kind) (retain! root first-bytes expected [])))))
    (testing "a successive publication has another pointer and cannot alter the first"
      (is (= :retained (:status p2)))
      (is (not= (:pointer p1) (:pointer p2)))
      (is (= first-bytes (:publication-bytes (read-back root (:pointer p1) expected))))
      (is (= second-bytes
             (:publication-bytes
              (read-back root (:pointer p2) (assoc expected :analysis-digest d4))))))
    (testing "an explicit empty residual set is successful, not absent"
      (is (= {:status :current :residuals []}
             (select-keys (read-back root (:pointer p2) (assoc expected :analysis-digest d4))
                          [:status :residuals]))))
    (testing "only typed residual identities and resolvers are retained"
      (is (= residuals (:residuals (read-back root (:pointer p1) expected)))))))

(deftest absent-stale-and-independent-disagreement-refuse-distinctly
  (let [root (temp-root)
        publication-bytes (publication-bytes (publication d3 "prepared/t1"))
        retain! (api 'retain!) read-back (api 'read-back)
        retained (retain! root publication-bytes expected [])
        absent-pointer {:schema :wm.lifecycle/reading-snapshot-pointer-v1
                        :content-sha256 (apply str (repeat 64 "f"))}]
    (is (= [:absent :snapshot-not-found]
           ((juxt :status :kind) (read-back root absent-pointer expected))))
    (is (= [:stale :expected-reading-pins-disagree]
           ((juxt :status :kind)
            (read-back root (:pointer retained) (assoc expected :excerpt-digest d4)))))
    (doseq [[label changed]
            [[:target (assoc expected :target-id "M-foreign")]
             [:excerpt (assoc expected :excerpt-digest d4)]
             [:source (assoc expected :source-file-digest d4)]
             [:analysis (assoc expected :analysis-digest d4)]]]
      (testing (name label)
        (is (= [:refused :publication-pin-disagreement]
               ((juxt :status :kind) (retain! root publication-bytes changed []))))))))

(deftest malformed-publications-residuals-and-colliding-store-bytes-refuse
  (let [root (temp-root) retain! (api 'retain!)
        publication-bytes (publication-bytes (publication d3 "prepared/t1"))]
    (is (= [:refused :invalid-reading-publication]
           ((juxt :status :kind) (retain! root "{:schema :other}\n" expected []))))
    (doseq [residuals [[{:id "" :resolver :local}]
                       [{:id "same" :resolver :local} {:id "same" :resolver :operator}]
                       [{:id "x" :resolver :invented}]
                       nil]]
      (is (= [:refused :invalid-residual-bindings]
             ((juxt :status :kind) (retain! root publication-bytes expected residuals)))))
    (let [pointer-sha (sha256 publication-bytes)
          object-file (io/file root "objects" (str pointer-sha ".edn"))]
      (.mkdirs (.getParentFile object-file))
      (spit object-file "different bytes")
      (is (= [:refused :content-address-collision]
             ((juxt :status :kind) (retain! root publication-bytes expected [])))))))
