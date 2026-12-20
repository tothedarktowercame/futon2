(ns futon2.aif.diagnostic-use-rows-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.cascade-feedback :as feedback]
            [futon2.aif.diagnostic-use-rows :as sut]))

(def occurrences [["p/a" 0] ["p/b" 1]])

(defn row [occurrence use]
  {:occurrence occurrence :use use :completion-check :held
   :artifact {:path "src/x.clj"
              :sha256 "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}
   :added "constrained the implementation beyond the mission text"})

(defn text [rows]
  (apply str (map #(str "FULL_LOOP_PATTERN_USE: " (pr-str %) "\n") rows)))

(deftest census-and-job-2-join-are-fail-closed
  (testing "incomplete census is rejected"
    (is (= :diagnostic-use-census-incomplete
           (-> (sut/receipt occurrences (text [(row (first occurrences) :applied)]))
               :errors first :kind))))
  (testing "an occurrence outside the job-2 decisions is rejected"
    (is (= :diagnostic-use-occurrence-unknown
           (-> (sut/receipt occurrences
                            (text [(row (first occurrences) :applied)
                                   (row ["p/other" 9] :obvious)]))
               :errors second :kind))))
  (testing "duplicate occurrence is rejected"
    (is (some #(= :diagnostic-use-occurrence-duplicate (:kind %))
              (:errors (sut/receipt occurrences
                                    (text [(row (first occurrences) :applied)
                                           (row (first occurrences) :obvious)
                                           (row (second occurrences) :rejected)])))))))

(deftest valid-rows-are-retained-verbatim-as-diagnostic
  (let [rows [(row (first occurrences) :applied)
              (row (second occurrences) :obvious)]
        receipt (sut/receipt occurrences (text rows))]
    (is (= :diagnostic (:status receipt)))
    (is (= rows (:rows receipt))
        "parent failure before implementation: expected retained rows, got nil")))

(def base-feedback-input
  {:run-id "run" :target "M" :outcome :grounded-change
   :selected-action {:target "M" :want [["M" :done]]
                     :precedence [{:id "p/a"} {:id "p/b"}]}
   :accepted-increment {:accepted? true
                        :criterion-step {:id "p/a" :source :recorded-decision}}
   :want-outcome-accounting {:status :verified
                             :by-class {:reached [["M" :done]]
                                        :progressed [] :blocked [] :untouched []}}
   :d-task-enactment
   {:verification {:status :admitted
                   :candidate-to-minted-join
                   {:status :verified
                    :selected-action-sha256 "same-action"
                    :enacted-action-sha256 "same-action"}}}})

(deftest diagnostic-rows-do-not-change-pattern-credit-or-learning-values
  (let [applied (sut/receipt occurrences
                             (text (map #(row % :applied) occurrences)))
        obvious (sut/receipt occurrences
                             (text (map #(row % :obvious) occurrences)))
        a (feedback/receipt (assoc base-feedback-input
                                   :diagnostic-occurrence-use applied))
        b (feedback/receipt (assoc base-feedback-input
                                   :diagnostic-occurrence-use obvious))]
    (is (seq (get-in a [:patterns :applications])))
    (is (= (:applications a) (:applications b)))
    (is (= (:selected-only a) (:selected-only b)))
    (is (= (dissoc a :diagnostic/occurrence-use)
           (dissoc b :diagnostic/occurrence-use)))
    (let [ma (feedback/construction-metadata {:events [a]})
          mb (feedback/construction-metadata {:events [b]})
          pa (feedback/pattern-evidence-prior (get ma "M")
                                              (:selected-action base-feedback-input))
          pb (feedback/pattern-evidence-prior (get mb "M")
                                              (:selected-action base-feedback-input))]
      (is (= ma mb))
      (is (= pa pb))
      (is (> (:factor pa) 1.0)))))
