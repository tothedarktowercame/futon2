(ns futon2.aif.pattern-trial-edges-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.pattern-belief :as pattern-belief]
            [futon2.aif.pattern-trial-edges :as sut]))

;; DERIVED fixture, not a live pin: no stored test record names rows by
;; :row-id (every entry in the three general-run files uses an integer :row),
;; so the two records of test/resources/wm/want-test-history/records.edn are
;; taken and each integer :row replaced by a made-up row-id string.
(defn- with-row-ids [record]
  (update record :kept
          (fn [kept] (mapv #(-> % (assoc :row-id (str (:target record) "#row-" (:row %)))
                                (dissoc :row))
                           kept))))

(def records
  (mapv with-row-ids
        (edn/read-string (slurp "test/resources/wm/want-test-history/records.edn"))))

(defn- fold [rs] (pattern-belief/history (pattern-belief/advance pattern-belief/empty-state rs)))

(deftest round-trip-gives-the-fold-of-the-source-records
  (let [edges (vec (mapcat sut/record->edges records))
        out (sut/history-of-edges edges)]
    (is (= 4 (count edges)))
    (is (every? #(= "wm/pattern-trial" (:type %)) edges))
    (is (= (fold records) (:history out)))
    (is (= (count (:trials (pattern-belief/advance pattern-belief/empty-state records)))
           (:trials out)))
    (is (= (set (map pattern-belief/record-id records)) (:record-hashes out)))
    (is (= [] (:incomplete out)))
    (testing "every edge declares its record's edge count"
      (is (= (frequencies (map #(get-in % [:props :record-hash]) edges))
             (into {} (map (fn [e] [(get-in e [:props :record-hash]) (get-in e [:props :record-edges])]))
                   edges))))
    (testing "the edge id is the hash of [record-hash pattern row-id]"
      (let [{[p r] :endpoints {h :record-hash} :props id :id} (first edges)]
        (is (= id (sut/edge-id h p r)))))))

(deftest shuffled-edges-give-the-same-records-in-the-same-order
  (let [edges (vec (mapcat sut/record->edges records))
        expected (sut/edges->records edges)]
    ;; changed assertions (3b commit 1): edges->records returns
    ;; {:records :incomplete}; before: (vector? expected) and (map :job-id expected)
    (is (vector? (:records expected)))
    (is (= [] (:incomplete expected)))
    (is (= (map :job-id (sort-by pattern-belief/job-ms records)) (map :job-id (:records expected))))
    (doseq [seed [1 7 42 1234 99991]]
      (let [rnd (java.util.Random. seed)
            shuffled (let [al (java.util.ArrayList. ^java.util.Collection edges)]
                       (java.util.Collections/shuffle al rnd) (vec al))]
        (is (= expected (sut/edges->records shuffled)) (str "seed " seed))))))

(deftest equal-job-time-the-lower-record-hash-keeps-the-trial
  ;; Two records of one trial at the same job ms with opposite observations.
  ;; advance keeps the first record seen when job times are equal, and the
  ;; edges are ordered by job time then record hash, so the record with the
  ;; lower record hash wins whatever order the edges arrive in.
  (let [base {:target "M-a" :job-id "invoke-5000-x"
              :kept [{:row-id "M-a#r1" :pattern "p/x" :in-effect "yes" :predicted "not-seen"}]}
        other (-> base (assoc :job-id "invoke-5000-y")
                  (assoc-in [:kept 0 :predicted] "seen"))
        low (first (sort-by pattern-belief/record-id [base other]))
        expected (if (= low base) {"p/x" {:stood 1 :refuted 0}} {"p/x" {:stood 0 :refuted 1}})
        ea (sut/record->edges base)
        eb (sut/record->edges other)]
    (is (= 5000 (pattern-belief/job-ms base) (pattern-belief/job-ms other)))
    (is (= expected (:history (sut/history-of-edges (into ea eb)))))
    (is (= expected (:history (sut/history-of-edges (into eb ea)))))))

(deftest record->edges-refusals
  (let [good (first records)]
    (is (= {:status :refused :reason :record-without-job-time}
           (sut/record->edges (assoc good :job-id "job-without-time"))))
    (is (= {:status :refused :reason :entry-outcome-without-observation}
           (sut/record->edges (update good :kept conj {:row-id "M-a#r9" :pattern "p/z" :outcome "stood"}))))
    (is (= {:status :refused :reason :entry-without-row-id}
           (sut/record->edges (update-in good [:kept 0] #(-> % (dissoc :row-id) (assoc :row 76))))))
    (testing "two observed entries for one pattern on one row"
      (is (= {:status :refused :reason :record-repeats-a-trial}
             (sut/record->edges (update good :kept conj
                                        (assoc (first (:kept good)) :predicted "not-seen")))))
      (is (= {:status :refused :reason :record-repeats-a-trial}
             (sut/record->edges (update good :kept conj (first (:kept good)))))))
    (testing "a stored record (integer rows) refuses"
      (is (= {:status :refused :reason :entry-without-row-id}
             (sut/record->edges (first (edn/read-string
                                        (slurp "test/resources/wm/want-test-history/records.edn")))))))))

(deftest edges->records-refusals
  (let [edges (vec (mapcat sut/record->edges records))
        e0 (first edges)]
    (doseq [[label bad] [["prop" (update e0 :props dissoc :predicted)]
                         ["record hash" (update e0 :props dissoc :record-hash)]
                         ["record edge count" (update e0 :props dissoc :record-edges)]
                         ["record edge count zero" (assoc-in e0 [:props :record-edges] 0)]
                         ["record edge count a string" (assoc-in e0 [:props :record-edges] "2")]
                         ["endpoint" (assoc e0 :endpoints [(first (:endpoints e0))])]
                         ["nil endpoint" (assoc e0 :endpoints [nil (second (:endpoints e0))])]
                         ["id" (dissoc e0 :id)]]]
      (is (= :edge-incomplete (:reason (sut/edges->records (conj (vec (rest edges)) bad)))) label))
    (is (= {:status :refused :reason :edge-incomplete :id (:id e0)}
           (sut/edges->records [(update e0 :props dissoc :target)])))
    (is (= {:status :refused :reason :not-a-pattern-trial-edge :id (:id e0)}
           (sut/edges->records [(assoc e0 :type "wm/other")])))
    (is (= {:status :refused :reason :record-without-job-time :id (:id e0)}
           (sut/edges->records [(assoc-in e0 [:props :job-id] "no-time")])))
    (testing "an id that is not the one derived from record hash and endpoints"
      (is (= {:status :refused :reason :edge-id-not-derived :id "abc"}
             (sut/edges->records [(assoc e0 :id "abc")])))
      (let [moved (assoc e0 :endpoints [(first (:endpoints e0)) "M-other#row"])]
        (is (= {:status :refused :reason :edge-id-not-derived :id (:id e0)}
               (sut/edges->records [moved])))))
    (is (= {:status :refused :reason :edge-id-conflict :id (:id e0)}
           (sut/edges->records [e0 (assoc-in e0 [:props :in-effect] "yes")])))
    (is (= (sut/edges->records edges) (sut/edges->records (conj edges e0)))
        "the same edge twice is one edge")
    (let [e1 (second edges)
          h (get-in e1 [:props :record-hash])]
      (is (= h (get-in e0 [:props :record-hash])) "e0 and e1 come from one record")
      (is (= {:status :refused :reason :edge-record-disagrees :record-hash h}
             (sut/edges->records [e0 (assoc-in e1 [:props :target] "M-other")])))
      (is (= {:status :refused :reason :edge-record-disagrees :record-hash h}
             (sut/edges->records [e0 (assoc-in e1 [:props :job-id] "invoke-9-z")])))
      (is (= {:status :refused :reason :edge-record-disagrees :record-hash h}
             (sut/edges->records [e0 (update-in e1 [:props :record-edges] inc)]))))))

;; Two small records for the partial-record cases: A gives two edges, B one.
(def rec-a {:target "M-a" :job-id "invoke-1000-a"
            :kept [{:row-id "M-a#r1" :pattern "p/x" :in-effect "yes" :predicted "not-seen"}
                   {:row-id "M-a#r1" :pattern "p/y" :in-effect "yes" :predicted "seen"}]})
(def rec-b {:target "M-b" :job-id "invoke-2000-b"
            :kept [{:row-id "M-b#r1" :pattern "p/z" :in-effect "no" :predicted "seen"}]})

(deftest a-record-in-the-store-only-in-part-is-left-out-and-listed
  (let [ea (sut/record->edges rec-a)
        eb (sut/record->edges rec-b)
        ha (pattern-belief/record-id rec-a)
        hb (pattern-belief/record-id rec-b)]
    (is (= [2 2] (map #(get-in % [:props :record-edges]) ea)))
    (is (= [1] (map #(get-in % [:props :record-edges]) eb)))
    (testing "all edges present: both records fold"
      (is (= {:history {"p/x" {:stood 1 :refuted 0}
                        "p/y" {:stood 0 :refuted 1}
                        "p/z" {:stood 1 :refuted 0}}
              :trials 3
              :record-hashes #{ha hb}
              :incomplete []}
             (sut/history-of-edges (into ea eb)))))
    (testing "one of A's two edges missing: A is left out and listed, B folds alone"
      (doseq [present [[(first ea)] [(second ea)]]]
        (is (= {:records [{:target "M-b" :job-id "invoke-2000-b"
                           :kept [{:row-id "M-b#r1" :pattern "p/z" :in-effect "no" :predicted "seen"}]}]
                :incomplete [{:record-hash ha :declared 2 :present 1}]}
               (sut/edges->records (into present eb))))
        (is (= {:history {"p/z" {:stood 1 :refuted 0}}
                :trials 1
                :record-hashes #{hb}
                :incomplete [{:record-hash ha :declared 2 :present 1}]}
               (sut/history-of-edges (into eb present))))))
    (testing "an extra edge under a record hash refuses"
      (let [{[p _] :endpoints props :props} (first eb)
            extra {:type sut/edge-type :endpoints [p "M-b#r2"]
                   :id (sut/edge-id hb p "M-b#r2") :props props}]
        (is (= {:status :refused :reason :record-has-more-edges-than-declared
                :record-hash hb :declared 1 :present 2}
               (sut/edges->records (conj (into ea eb) extra))))))))

(deftest history-of-edges-passes-refusals-through
  (let [e0 (first (sut/record->edges (first records)))]
    (is (= {:status :refused :reason :edge-id-conflict :id (:id e0)}
           (sut/history-of-edges [e0 (assoc-in e0 [:props :in-effect] "yes")])))))

(deftest an-entry-without-observations-or-outcome-gives-no-edge
  (let [record {:target "M-a" :job-id "invoke-4100-skip"
                :kept [{:row-id "M-a#r1" :pattern "p/x" :in-effect "yes" :predicted "seen"}
                       {:row-id "M-a#r2" :pattern "p/y"}
                       {:row 3 :pattern "p/z"}]}
        edges (sut/record->edges record)]
    (is (vector? edges))
    (is (= [["p/x" "M-a#r1"]] (mapv :endpoints edges)))))
