(ns futon2.aif.wm.lifecycle-skim-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-skim :as skim]
            [futon2.aif.wm.selection-feasibility-test :as ex]))

(def question (skim/question-key "a" "hash"))
(defn note [answer failure refusal]
  [:skim {:key question :failure failure :refusal refusal :reply {:answer answer}}])

(deftest lastFailureSkim
  (is (= ["a" [:only-what-can-start-now
               "is there an open, useful part of this mission that can be started now without a person?"]
          "hash"] question))
  (is (nil? (skim/last-failure {:trail [(note :no nil nil)]})))
  (is (= 1 (skim/last-failure
            {:trail [ex/passed [:returned [] false] [:operator-answer 1 "yes" "r" true []]
                     (note :no 1 nil)]})))
  (is (= 2 (skim/last-failure {:trail [ex/failed ex/passed ex/report]}))))

(deftest failureOfRow
  (let [again (assoc ex/failed 3 1/10)
        other (assoc-in ex/report [1 :row] "B")
        trail [ex/failed (note :no 0 nil) again other]]
    (is (= 1/2 (click/before-failures "initial" trail)))
    (is (= 2 (skim/row-failure {:trail trail} "initial")))
    (is (= 3 (skim/row-failure {:trail trail} "B")))
    (is (nil? (skim/row-failure {:trail (conj trail ex/passed)} "initial")))
    (is (nil? (skim/row-failure
               {:trail (conj trail [:operator-answer 3 "yes" "r" true ["initial"]])} "initial")))
    (is (= 2 (skim/row-failure
              {:trail (conj trail [:operator-answer 3 "yes" "r" true ["B"]])} "initial")))))

(deftest spent-noThird-changedQuestion
  (let [first-read (note :cannot-tell nil nil)
        after {:trail [first-read ex/failed]}
        both {:trail [first-read ex/failed (note :yes 1 nil) ex/report]}]
    (is (skim/can-read? {:trail [(note :no nil :wrong-hash)]} question))
    (is (not (skim/can-read? {:trail [first-read]} question)))
    (is (skim/can-read? after question))
    (is (skim/consumed? both question false))
    (is (skim/consumed? both question true))
    (is (not (skim/can-read? both question)))
    (is (skim/can-read? both (skim/question-key "a" "other")))))
