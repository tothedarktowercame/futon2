(ns futon2.aif.wm.benefit-observations-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.benefit-observations :as obs]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-record-test :as fixture])
  (:import [java.nio.file Files]))

;; SelectionBenefitObservations.Example.item and history.
(defn item [mission time state]
  {:mission mission :about ["x"] :at time :state state})

(def history
  (vec (concat (map #(item "a" % :started) (range 10))
               (map #(item "b" % :backlog) (range 19))
               (map #(item "c" % :started) (range 10)))))

(def empty-store (constantly nil))
(def absent (constantly false))

(defn q [records]
  (choice/read-q (obs/read-with records empty-store absent [:single "x"])))

(deftest count-law
  ;; SelectionBenefitObservations.numbers, priorCount and decodedCount.
  (let [a (item "a" 1 :started)
        b (item "b" 1 :started)
        c (item "c" 1 :started)]
    (is (= 3/5 (q [])))
    (is (= 5/7 (q [a])))
    (is (= 11/13 (q [a b])))
    (is (= 29/31 (q [a b c]))))
  ;; R1ThreeAxesWitness.pendingReading.
  (is (= 3/4 (obs/pending-reading [:pending false :none] true)))
  (is (= 1/4 (obs/pending-reading [:capability true :witness] true)))
  (is (= 1/4 (obs/pending-reading [:pending false :none] false)))
  (is (= 3/4 (obs/pending-reading [:none false :none] false))))

(deftest sample-and-contrast
  ;; SelectionBenefitObservations.Example.sample and contrast.
  (is (= 39 (count history)))
  (is (= 20 (count (filter #(= :started (:state %)) history))))
  (is (= {:sources ["a" "c"]} (obs/sources history "x")))
  (is (= {:observations [true true]} (obs/decode history "x")))
  (is (= 11/13 (q history)))
  (is (not= 3486784403/3486784405 (q history)))
  (is (= 3486784403/3486784405
         (choice/read-q (choice/read-at {:store empty-store :promised absent
                                        :observations (constantly (vec (repeat 20 true)))
                                        :kernel obs/pending-reading}
                                       [:single "x"])))))

(deftest pair-and-last
  ;; SelectionBenefitObservations.Example.pair, last and moved.
  (let [pair [{:mission "a" :about ["x" "y"] :at 1 :state :started}]]
    (is (= {:observations [true]} (obs/decode pair "x")))
    (is (= {:observations [true]} (obs/decode pair "y"))))
  (let [records [(item "a" 1 :started) (item "a" 2 :completed)]]
    (is (= {:latest [2 :completed]} (obs/latest records "x" "a")))
    (is (= {:latest nil} (obs/latest records "x" "b")))
    (is (= {:sources []} (obs/sources records "x")))
    (is (= {:observations []} (obs/decode records "x"))))
  ;; SelectionBenefitObservations.onlyTrue.
  (is (= {:observations []} (obs/decode [(item "a" 1 :not-in-run)] "x"))))

(deftest conflicts
  ;; SelectionBenefitObservations.Example.conflict.
  (let [backlog (item "a" 1 :backlog)
        start (item "a" 1 :started)
        conflict {:refusal [:conflict "a" 1]}]
    (is (= {:observations []} (obs/decode [backlog] "x")))
    (is (= conflict (obs/decode [backlog start] "x")))
    (is (= conflict (obs/read-with [start backlog] empty-store absent [:single "x"])))
    (let [calls (atom [])
          store (fn [b] (swap! calls conj b) nil)]
      (is (= conflict (obs/read-with [start backlog] store absent [:single "x"])))
      (is (empty? @calls)))
    ;; SelectionBenefitObservations.bad and check include superseded times.
    (is (= conflict (obs/decode [backlog (item "a" 2 :completed) start] "x")))
    (is (= conflict (obs/latest [start backlog (item "a" 3 :started)] "x" "a")))
    (is (= {:observations [true]} (obs/decode [start (assoc backlog :about ["y"])] "x")))
    (is (= {:observations []} (obs/decode [start (assoc backlog :about ["y"])] "y")))
    ;; SelectionBenefitObservations.readWith. A set and an absent link
    ;; bypass the conflicting single-link decoder.
    (let [set-read (obs/read-with [start backlog] empty-store absent [:set ["x" "y"]])
          absent-read (obs/read-with [start backlog] empty-store absent :none)]
      (is (= [:set 3/5] [(:origin set-read) (choice/read-q set-read)]))
      (is (= [:unlinked 1] [(:origin absent-read) (choice/read-q absent-read)]))))
  ;; SelectionBenefitObservations.check orders by mission first, then time.
  (let [records [(item "z" 1 :started) (item "z" 1 :backlog)
                 (item "a" 5 :completed) (item "a" 5 :started)
                 (item "a" 3 :backlog) (item "a" 3 :started)]]
    (is (= {:refusal [:conflict "a" 3]} (obs/decode records "x")))
    (is (= {:refusal [:conflict "a" 3]} (obs/decode (reverse records) "x")))
    (is (= {:refusal [:conflict "z" 1]} (obs/latest records "x" "z")))))

(deftest order-repetition-and-movement
  ;; SelectionBenefitObservations.orderFree, repeated, repeatFree, moved.
  (let [a (item "a" 1 :started)
        b (item "b" 2 :started)
        records [b a (item "c" 3 :backlog)]]
    (is (= {:sources ["a" "b"]} (obs/sources records "x")))
    (is (= {:sources ["a" "b"]} (obs/sources (reverse records) "x")))
    (is (= {:observations [true]} (obs/decode [a a a a] "x")))
    (is (= {:observations [true true]} (obs/decode (conj records b) "x")))
    (is (= {:sources ["b"]} (obs/sources (conj records (item "a" 2 :not-in-run)) "x")))))

(deftest joined-live-run
  ;; SelectionBenefitObservations.Example.observed, reading, scoreNow,
  ;; chosen and SelectionBenefitRequired.Example.cost.
  (let [records [(item "a" 1 :started)]
        result (obs/live-run fixture/first-input records 17)
        explanation (:record result)
        g (get-in explanation [:rows 0 :g])]
    (is (= [[:updated 1] 5/7] (get-in explanation [:rows 0 :reading])))
    (is (<= (:lo g) 5744422896307707/10000000000000000 (:hi g)))
    (is (< (- (:hi g) (:lo g)) 1/1000000000))
    (is (= [1 [0]] (get-in explanation [:outcome :alternative])))
    (is (= [42 42] (get-in explanation [:outcome :receipt])))
    (is (= 42 (:work explanation)))
    (is (= {:sources {"x" ["a"]} :unread-count 17} (:outside-lean-record result)))
    (is (not (contains? explanation :outside-lean-record)))
    (is (= {:valid? true :failures #{}} (obs/check-run fixture/first-input records explanation)))
    (is (false? (:valid? (obs/check-run fixture/first-input [] explanation))))))

(deftest joined-conflict
  ;; Provisional join of readWith and SelectionDecision.run. Only a
  ;; picked single link can make a score missing.
  (let [records [(item "a" 1 :backlog) (item "a" 1 :started)]
        picked (obs/live-run fixture/first-input records 0)
        unpicked (obs/live-run fixture/first-input
                               (mapv #(assoc % :about ["y"]) records) 0)]
    (is (= {0 {:mission "a" :benefit "x" :conflict [:conflict "a" 1]}}
           (:reading-refusals picked)))
    ;; The reporting mission need not be the scored one.
    (is (= {0 {:mission "a" :benefit "x" :conflict [:conflict "z" 1]}}
           (:reading-refusals
            (obs/live-run fixture/first-input
                          (mapv #(assoc % :mission "z") records) 0))))
    (is (= [:missing 0] (get-in picked [:record :outcome :refusal])))
    (is (nil? (get-in picked [:record :rows 0 :reading])))
    (is (nil? (get-in picked [:record :comparison])))
    (is (:valid? (obs/check-run fixture/first-input records (:record picked))))
    (is (= {"y" [:conflict "a" 1]} (:conflicts unpicked)))
    (is (= {} (:reading-refusals unpicked)))
    (is (= :chosen (get-in unpicked [:record :outcome :outcome])))
    (is (= [:prior 3/5] (get-in unpicked [:record :rows 0 :reading])))
    (is (= {} (get-in unpicked [:outside-lean-record :sources])))))

;; The file boundary supplies SelectionBenefitObservations.Record data.
(def good-line
  "{\"type\":\"item enters state\",\"sentence\":{\"subject\":\"item:a\",\"object\":\"state:started\"},\"roles\":{\"about\":[\"benefit:x\",\"benefit:y\"]},\"at\":\"1970-01-01T00:00:01.234Z\"}")

(defn read-fixture [text]
  (let [path (Files/createTempFile "benefit-records" ".jsonl"
                                   (make-array java.nio.file.attribute.FileAttribute 0))]
    (try
      (spit (.toFile path) text :encoding "UTF-8")
      (obs/read-records (.toFile path))
      (finally (Files/deleteIfExists path)))))

(deftest state-file
  (is (= [:invalid-json 2] (:refusal (read-fixture (str good-line "\n\n")))))
  (is (= 0 (:line-count (read-fixture ""))))
  (is (= {:line-count 1
          :sha256 "5c3f0c433fc5c4a5ce337375968da0bf23f8b0c75d736bb44cc034b0087053c1"
          :records [{:mission "a" :about ["x" "y"] :at 1234 :state :started}]}
         (read-fixture (str good-line "\n"))))
  (doseq [[line refusal] [["{broken" [:invalid-json 2]]
                          [(str good-line " trailing") [:invalid-json 2]]
                          [(str good-line " {}") [:invalid-json 2]]
                          [(str/replace good-line "state:started" "state:paused")
                           [:unknown-state 2 "paused"]]
                          ["{\"type\":\"item enters state\"}" [:invalid-field 2 :subject]]
                          [(str/replace good-line "benefit:y" "y")
                           [:invalid-field 2 :about]]
                          [(str/replace good-line "1970-01-01T00:00:01.234Z" "never")
                           [:invalid-field 2 :at]]]]
    (let [result (read-fixture (str good-line "\n" line "\n" good-line))]
      (is (= refusal (:refusal result)))
      (is (= 3 (:line-count result)))
      (is (not (contains? result :records))))))
