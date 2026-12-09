(ns futon2.aif.want-selection-census-test
  "R8 step 1 / R14 B1: the census of validated want selections.

  The run records here are built by hand, not by the runner: a real click
  needs the hermetic stores and the private click fixture of
  want-after-selection-click-test. Their want-selection shape (validated?,
  after-selection entry action with :target, :arrangement and a co-apply
  :precedence carrying theta and row-ids) is copied from three records that
  fixture wrote to disk in R8 step 0 (ready, held, score-refused). Each record
  is printed to a file and read back, so the EDN round trip is real; one
  carries a tagged literal, as real records do."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.want-selection-census :as census]))

(defn- temp-dir []
  (.toFile (java.nio.file.Files/createTempDirectory
            "want-selection-census-" (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- delete-tree! [^java.io.File f]
  (when (.isDirectory f) (run! delete-tree! (.listFiles f)))
  (io/delete-file f true))

(defn- with-dir
  "Call F with a fresh temp directory, and delete it afterwards."
  [f]
  (let [dir (temp-dir)]
    (try (f dir) (finally (delete-tree! dir)))))

(defn- action
  "A want action of TARGET whose cascade orders PATTERNS one after another.
  ROW and THETA go only where the runner puts them: the co-apply units and
  the cascade id, not the arrangement."
  [{:keys [target patterns row theta theta-source cascade-id]
    :or {target "M-test" row "M-test#48132f908621" theta 1/2
         theta-source :test-history-mean}}]
  (let [occ (mapv #(vector % 0) patterns)]
    {:kind :want-cascade
     :target target
     :id (or cascade-id (str target "#c-" (hash [row patterns])))
     :cascade-id (or cascade-id (str target "#c-" (hash [row patterns])))
     :wants [row]
     :nodes (mapv (fn [p] {:row-id row :row 3 :pattern p}) patterns)
     :precedence {:co-apply
                  {:units (mapv #(vector row %) patterns)
                   :descent []
                   :patterns (into {} (map (fn [p] [[row p] {:id [row p] :pattern-id p
                                                              :target target :theta theta
                                                              :theta-source theta-source}]))
                                   patterns)}}
     :arrangement {:nodes (mapv (fn [o] {:occurrence-id o :pattern (first o)
                                         :fragment-index 0}) occ)
                   :edges (mapv (fn [[a b]] {:from a :to b :kind :precedes})
                                (partition 2 1 occ))
                   :precedence occ}}))

(def cascade-a (action {:patterns ["test/one" "test/two"]}))
(def cascade-b (action {:patterns ["test/three" "test/four"]}))

(defn- record [run-id validated? act]
  {:run/id run-id
   :startedAt (tagged-literal 'wm/opaque {:at "2026-12-09"})
   :want-selection {:schema :wm/want-selection-v1
                    :selection-id (str run-id "-sel")
                    :validated? validated?
                    :after-selection {:entry {:action act}}}})

(defn- write! [dir file value]
  (binding [*print-namespace-maps* true *print-length* nil *print-level* nil]
    (spit (io/file dir file) (pr-str value))))

(defn- write-record! [dir run-id value]
  (write! dir (str "tick-run-record-" run-id ".edn") value))

(deftest t1-an-empty-directory-is-a-complete-census-of-nothing
  (with-dir (fn [dir]
    (let [c (census/census dir)
          cert (census/certified-zero-history c cascade-a)]
      (is (= :complete (:status c)))
      (is (= 0 (:records c)))
      (is (= {:status :not-applicable :reason :certified-zero-history
              :basis :no-validated-selection-in-complete-census
              :policy-key (census/policy-key cascade-a) :history-count 0
              :ledger {:digest (:digest c) :dir (:dir c) :records 0}}
             cert))))))


(deftest t2-a-selected-cascade-has-history-and-another-does-not
  (with-dir (fn [dir]
    (write-record! dir "ready" (record "ready" true cascade-a))
    (let [c (census/census dir)]
      (is (= :complete (:status c)))
      (is (= 1 (count (:selections c))))
      (is (= 1 (census/history-count c (census/policy-key cascade-a))))
      (is (nil? (census/certified-zero-history c cascade-a)))
      (is (= 0 (census/history-count c (census/policy-key cascade-b))))
      (is (= :certified-zero-history
             (:reason (census/certified-zero-history c cascade-b))))))))


(deftest t3-bad-case-same-rows-different-patterns-are-different-keys
  (let [x (action {:patterns ["test/one" "test/two"] :cascade-id "M-test#c-same"})
        y (action {:patterns ["test/one" "test/three"] :cascade-id "M-test#c-same"})]
    (is (= (:cascade-id x) (:cascade-id y)) "the bad case: one cascade id, one row")
    (is (= (get-in x [:precedence :co-apply :units 0 0])
           (get-in y [:precedence :co-apply :units 0 0])))
    (is (not= (census/policy-key x) (census/policy-key y))))
  (testing "order is part of the key"
    (is (not= (census/policy-key (action {:patterns ["test/one" "test/two"]}))
              (census/policy-key (action {:patterns ["test/two" "test/one"]}))))))

(deftest t3b-same-structure-moved-theta-is-the-same-key
  (let [before (action {:patterns ["test/one" "test/two"] :theta 1/2})
        after (action {:patterns ["test/one" "test/two"] :theta 3/4
                       :theta-source :other-source
                       :row "M-test#ffffffffffff"})]
    (is (not= (:precedence before) (:precedence after)))
    (is (not= (:cascade-id before) (:cascade-id after)))
    (is (string? (census/policy-key before)))
    (is (= (census/policy-key before) (census/policy-key after)))))

(deftest t4-bad-case-a-refused-selection-is-read-and-not-counted
  (with-dir (fn [dir]
    (write-record! dir "score-refused" (record "score-refused" false cascade-a))
    (write-record! dir "no-want" {:run/id "no-want" :route :reading})
    (let [c (census/census dir)]
      (is (= :complete (:status c)))
      (is (= 2 (:records c)))
      (is (= [] (:selections c)))
      (is (= #{["no-want" :no-want-selection] ["score-refused" :selection-not-validated]}
             (set (map (juxt :run-id :why) (:not-selections c)))))
      (is (some? (census/certified-zero-history c cascade-a)))))))


(deftest t4b-a-held-click-counts-by-the-superset-rule
  ;; A held click was validly selected; whether its cascade finished is not
  ;; in the record. Selections are a superset of steps, so it counts as
  ;; history: the safe error is a cascade with no steps going uncertified.
  (with-dir (fn [dir]
    (write-record! dir "held" (-> (record "held" true cascade-a)
                                  (assoc :failure {:stage :cascade-execution})))
    (let [c (census/census dir)]
      (is (= :complete (:status c)))
      (is (= 1 (census/history-count c (census/policy-key cascade-a))))
      (is (nil? (census/certified-zero-history c cascade-a)))))))


(deftest t5-bad-case-one-unparseable-file-certifies-nothing
  (with-dir (fn [dir]
    (write-record! dir "ready" (record "ready" true cascade-a))
    (spit (io/file dir "tick-run-record-broken.edn") "{:run/id \"broken\" :want-selection")
    (let [c (census/census dir)]
      (is (= :incomplete (:status c)))
      (is (= ["tick-run-record-broken.edn"] (mapv :file (:unreadable c))))
      (is (= :parse-error (:why (first (:unreadable c)))))
      (is (nil? (census/history-count c (census/policy-key cascade-b))))
      (is (nil? (census/certified-zero-history c cascade-a)))
      (is (nil? (census/certified-zero-history c cascade-b)))))))


(deftest t5b-a-validated-selection-with-no-key-certifies-nothing
  (with-dir (fn [dir]
    (write-record! dir "keyless" (record "keyless" true (dissoc cascade-a :arrangement)))
    (let [c (census/census dir)]
      (is (= :incomplete (:status c)))
      (is (= [:no-arrangement] (mapv (comp :reason :why) (:unattributed c))))
      (is (nil? (census/certified-zero-history c cascade-b)))))))


(deftest t6-bad-case-an-absent-directory-certifies-nothing
  (let [dir (io/file (temp-dir) "absent")
        c (census/census dir)]
    (delete-tree! (.getParentFile dir))
    (is (= :incomplete (:status c)))
    (is (= :dir-absent (:reason c)))
    (is (nil? (census/certified-zero-history c cascade-a))))
  (is (= :dir-absent (:reason (census/census nil)))))

(deftest t7-the-digest-covers-the-matching-files-only
  (with-dir (fn [dir]
    (write-record! dir "ready" (record "ready" true cascade-a))
    (let [one (census/census dir)
          again (census/census dir)]
      (is (string? (:digest one)))
      (is (= (:digest one) (:digest again)) "stable across two reads")
      (.mkdirs (io/file dir "sub"))
      (write-record! (io/file dir "sub") "nested" (record "nested" true cascade-b))
      (write! dir "other.edn" (record "other" true cascade-b))
      (write! dir "tick-run-record-x.edn.bak" (record "bak" true cascade-b))
      (let [ignored (census/census dir)]
        (is (= (:digest one) (:digest ignored)))
        (is (= 1 (:records ignored)))
        (is (some? (census/certified-zero-history ignored cascade-b))))
      (write-record! dir "held" (record "held" true cascade-b))
      (let [two (census/census dir)]
        (is (= 2 (:records two)))
        (is (not= (:digest one) (:digest two))))))))


(deftest t8-an-action-with-no-arrangement-or-target-is-refused
  (with-dir (fn [dir]
    (let [c (census/census dir)]
      (is (= {:status :refused :reason :no-arrangement}
             (census/policy-key (dissoc cascade-a :arrangement))))
      (is (= {:status :refused :reason :no-target}
             (census/policy-key (dissoc cascade-a :target))))
      (is (= :complete (:status c)))
      (is (nil? (census/certified-zero-history c (dissoc cascade-a :arrangement))))
      (is (nil? (census/certified-zero-history c (dissoc cascade-a :target))))))))
