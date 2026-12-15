(ns futon2.aif.roster-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.roster :as roster]))

(def candidate-a {:pattern-id :pattern/a :content-pin "sha-a" :learning-key :move/a
                  :retrieval-receipt {:retriever :bm25 :source-rank 0 :rationale "literal hit"}
                  :gate-receipt {:admitted? true :reason "task kind matches"}})
(def candidate-b {:pattern-id :pattern/b :content-pin "sha-b" :learning-key :move/b
                  :retrieval-receipt {:retriever :semantic :source-rank 1 :rationale "semantic hit"}
                  :gate-receipt {:admitted? true :reason "guard evidence present"}})
(def input {:bound 4 :source-pin "corpus-v7" :projection-pin "projection-v3"
            :index-pin "index-v9" :retrievers [:bm25 :semantic]
            :candidates [candidate-a candidate-b]})
(def fillers {:if {:value :task/open :source-pin "task-1" :guard true}
              :however {:value :tension/high :source-pin "state-1" :guard true}
              :because {:value :history/repeated :source-pin "runs-1" :guard true}
              :then {:value :task/eased :source-pin "pattern-sha" :guard true}})

(deftest bounded-roster-fitted-cascade-and-enactment
  (let [r (:roster (roster/build-roster input))
        a (:application (roster/fit candidate-a fillers))
        b (:application (roster/fit candidate-b fillers))
        c (:cascade (roster/build-cascade [a b]
                                          [{:from (:binding-pin a) :to (:binding-pin b)
                                            :corner :because}]))
        s (:selection (roster/select r 0))
        enacted (roster/enact s c)]
    (is (string? (:roster-pin r)))
    (is (= [(:binding-pin a)] (roster/enabled-frontier c [])))
    (is (= [(:binding-pin b)] (roster/enabled-frontier c [(:binding-pin a)])))
    (is (= :ready (:status enacted)))
    (is (= :pattern/a (get-in enacted [:receipt :pattern-id])))))

(deftest provenance-fitting-and-topology-falsifiers
  (doseq [[label result reason]
          [[:over-bound (roster/build-roster (assoc input :bound 1)) :roster/over-bound]
           [:missing-receipt (roster/build-roster (update-in input [:candidates 0] dissoc :gate-receipt))
            :roster/candidate-provenance]
           [:missing-corner (roster/fit candidate-a (dissoc fillers :because)) :fit/corners]
           [:failed-guard (roster/fit candidate-a (assoc-in fillers [:if :guard] false))
            :fit/source-or-guard]]]
    (testing label (is (= reason (:reason result)))))
  (let [a (:application (roster/fit candidate-a fillers))
        b (:application (roster/fit candidate-b fillers))]
    (is (= :cascade/disconnected (:reason (roster/build-cascade [a b] []))))
    (is (= :cascade/cycle
           (:reason (roster/build-cascade
                     [a b] [{:from (:binding-pin a) :to (:binding-pin b) :corner :if}
                            {:from (:binding-pin b) :to (:binding-pin a) :corner :however}]))))))

(deftest retrieval-fit-and-efficacy-never-collapse
  (is (= :ready (:status (roster/learning-label
                          {:retrieval :best :fit :fitted :efficacy :ineffective}))))
  (is (= :ready (:status (roster/learning-label
                          {:retrieval :none :fit :rejected :efficacy :not-enacted}))))
  (is (= :learning/labels
         (:reason (roster/learning-label
                   {:retrieval :best :fit :rejected :efficacy :effective})))))
