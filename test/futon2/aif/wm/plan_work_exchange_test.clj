(ns futon2.aif.wm.plan-work-exchange-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-first-step :as lifecycle]
            [futon2.aif.wm.plan-work-exchange :as exchange]))

(def target {:mission "map then derive" :row "derive" :statement "derive-v1"
             :pattern {:name "reuse mapping" :version "v1"}})
(def step {:target target :attempt "derive-1"})
(def forecast {:step step :chance 2/3 :source "supplied provisional forecast" :saved-at 1 :used []})
(def mapped {:id "map-checked" :target target :saved-at 1 :observed :passing-witness})
(def mismatch (assoc mapped :id "earlier-mismatch" :observed :recorded-mismatch))
(def click-instrument (:instrument lifecycle/provisional))
(def ratio-two (assoc click-instrument :reliability 2/3))
(def settings {:expected forecast :instrument ratio-two :saved [mapped] :learned-before []})
(def passed {:kind :attempted :step step :at-index 2 :opening 4/5
             :verdict [:read :passing-witness] :cost [:read :low]
             :method [:read (:pattern target)] :bookkeeping [:read {:receipt "pass-check" :agrees true}]
             :learned [:missing]})
(def returned {:kind :returned :step step :at-index 2 :reason "premise open"
               :cost [:missing] :bookkeeping [:read {:receipt "return-check" :agrees true}]})
(def failed (assoc passed :verdict [:read :recorded-mismatch] :cost [:read :high]
                   :bookkeeping [:read {:receipt "failure-check" :agrees true}]
                   :learned [:read {:receipt "cost-1" :about "high attempt count" :before 5/42 :after 47/42}]))
(def pass-up {:result [:read [:attempted :passing-witness]] :cost [:read :low]
              :method [:read (:pattern target)] :bookkeeping [:read {:receipt "pass-check" :agrees true}]
              :learned [:missing]})
(def return-up {:result [:read [:returned "premise open"]] :cost [:missing] :method [:missing]
                :bookkeeping [:read {:receipt "return-check" :agrees true}] :learned [:missing]})
(def failure-up {:result [:read [:attempted :recorded-mismatch]] :cost [:read :high]
                 :method [:read (:pattern target)] :bookkeeping [:read {:receipt "failure-check" :agrees true}]
                 :learned [:read {:receipt "cost-1" :about "high attempt count" :before 5/42 :after 47/42}]})
(def pass-record {:down forecast :up pass-up})
(def return-record {:down forecast :up return-up})
(def failure-record {:down forecast :up failure-up})
(def valid {:valid? true :disagreements []})

(defn fault [reason field]
  {:reason reason :field field})

(deftest remaining-ids
  ;; PlanWorkExchange.remaining and alreadyUsed apply at every list position.
  (is (= [mismatch (assoc mismatch :id "last")]
         (exchange/remaining (assoc forecast :used ["map-checked"])
                             [mismatch mapped (assoc mismatch :id "last") mapped])))
  (is (= [mapped mapped] (exchange/remaining forecast [mapped mapped]))))

(deftest binary-distribution
  ;; PlanWorkExchange.binary.
  (is (= {:holds 2/3 :fails 1/3} (exchange/binary 2/3)))
  (is (= {:holds 0 :fails 1} (exchange/binary 0)))
  (is (= {:holds -1/2 :fails 3/2} (exchange/binary -1/2)))
  (is (= {:status :refused :reason :malformed :field [:probability]} (exchange/binary 0.5))))

(deftest read-point
  ;; PlanWorkExchange.read and Example.point.
  (is (= {:holds 4/5 :fails 1/5} (exchange/read ratio-two mapped {:holds 2/3 :fails 1/3})))
  (is (= {:holds 2/11 :fails 9/11} (exchange/read click-instrument mismatch {:holds 2/3 :fails 1/3})))
  (is (nil? (exchange/read (assoc ratio-two :reliability 1) mapped {:holds 0 :fails 1}))))

(deftest opening-examples
  ;; PlanWorkExchange.Example.ratioExample, clickExample, clickMismatch, reusedExample.
  (is (= 4/5 (:holds (exchange/start ratio-two forecast [mapped]))))
  (is (= 18/19 (:holds (exchange/start click-instrument forecast [mapped]))))
  (is (= 2/11 (:holds (exchange/start click-instrument forecast [mismatch]))))
  (is (= 2/3 (:holds (exchange/start ratio-two (assoc forecast :used ["map-checked"]) [mapped])))))

(deftest start-folds-without-recounting
  ;; PlanWorkExchange.fresh, unused and alreadyUsed. V-LEAN-170 readOrders and impossibleEnds.
  (let [used (assoc forecast :used ["map-checked"])
        p {:holds 2/3 :fails 1/3}]
    (is (= p (exchange/start ratio-two forecast [])))
    (is (= (exchange/read ratio-two mapped p) (exchange/start ratio-two forecast [mapped])))
    (is (= (exchange/start click-instrument used [mismatch])
           (exchange/start click-instrument used [mapped mismatch mapped])))
    (is (= p (exchange/start click-instrument forecast [mapped mismatch])
           (exchange/start click-instrument forecast [mismatch mapped])))
    (is (nil? (exchange/start (assoc click-instrument :reliability 1)
                              (assoc forecast :chance 0) [mapped mismatch])))))

(deftest actual-projections
  ;; PlanWorkExchange.Actual.step, atIndex and readings.
  (doseq [[actual up] [[passed pass-up] [returned return-up] [failed failure-up]]]
    (is (= step (exchange/actual-step actual)))
    (is (= 2 (exchange/actual-at-index actual)))
    (is (= up (exchange/actual-readings actual))))
  (doseq [v [[:missing] [:refused "verdict unreadable"]]]
    (is (= (assoc pass-up :result v) (exchange/actual-readings (assoc passed :verdict v))))))

(deftest method-and-learning
  ;; PlanWorkExchange.methodMatches and learningFresh.
  (is (exchange/method-matches? (:pattern target) [:missing]))
  (is (exchange/method-matches? (:pattern target) [:refused "method unreadable"]))
  (is (exchange/method-matches? (:pattern target) [:read (:pattern target)]))
  (is (not (exchange/method-matches? (:pattern target) [:read (assoc (:pattern target) :version "v2")])))
  (is (exchange/learning-fresh? ["cost-1"] [:missing]))
  (is (exchange/learning-fresh? [] (:learned failure-up)))
  (is (not (exchange/learning-fresh? ["cost-1"] (:learned failure-up)))))

(deftest confirmed-returns
  ;; PlanWorkExchange.Example.passChecks, returnChecks and failureChecks.
  (is (= valid (exchange/check settings passed pass-record)))
  (is (= valid (exchange/check settings returned return-record)))
  (is (= valid (exchange/check settings failed failure-record)))
  (is (= [:read {:receipt "cost-1" :about "high attempt count" :before 5/42 :after 47/42}]
         (:learned (exchange/actual-readings failed))))
  (is (exchange/earns-credit? pass-up))
  (is (not (exchange/earns-credit? failure-up)))
  (is (not (exchange/earns-credit? return-up))))

(deftest changes-line-by-line
  ;; PlanWorkExchange.recordsAgree, Example.anotherStatement, anotherPattern,
  ;; forecastIsNotResult and resultWithoutAttempt.
  (doseq [[path value field]
          [[[:down :step :target :mission] "other mission" [:down :step :target :mission]]
           [[:down :step :target :row] "other row" [:down :step :target :row]]
           [[:down :step :target :statement] "derive-v2" [:down :step :target :statement]]
           [[:down :step :target :pattern :name] "other pattern" [:down :step :target :pattern :name]]
           [[:down :step :target :pattern :version] "v2" [:down :step :target :pattern :version]]
           [[:down :step :attempt] "derive-2" [:down :step :attempt]]
           [[:down :chance] 4/5 [:down :chance]]
           [[:down :source] "different forecast" [:down :source]]
           [[:down :saved-at] 0 [:down :saved-at]]
           [[:down :used] ["map-checked"] [:down :used]]
           [[:up :result] [:read [:attempted :recorded-mismatch]] [:up :result]]
           [[:up :cost] [:read :medium] [:up :cost]]
           [[:up :method] [:missing] [:up :method]]
           [[:up :bookkeeping] [:read {:receipt "pass-check" :agrees false}] [:up :bookkeeping]]
           [[:up :learned] (:learned failure-up) [:up :learned]]]]
    (testing (pr-str path)
      (let [result (exchange/check settings passed (assoc-in pass-record path value))]
        (is (false? (:valid? result)))
        (is (some #{(fault :reading-mismatch field)} (:disagreements result))))))
  (is (= [(fault :reading-mismatch [:up :result])]
         (:disagreements (exchange/check settings failed (assoc-in failure-record [:up :result] (:result pass-up))))))
  (is (some #{(fault :reading-mismatch [:up :result])}
            (:disagreements (exchange/check settings returned {:down forecast :up pass-up}))))
  (let [wrong (assoc pass-up :method [:read {:name "derive directly" :version "v1"}])]
    (is (= [(fault :method-mismatch [:up :method])]
           (exchange/records-agree settings (assoc passed :method (:method wrong)) {:down forecast :up wrong})))))

(deftest structural-check-independent-of-opening
  ;; PlanWorkExchange.checkReadings, openingAgrees, checkExact, Example.wrongOpeningRefused.
  (is (exchange/check-readings settings passed pass-record))
  (is (not (exchange/check-readings settings passed (assoc-in pass-record [:up :cost] [:missing]))))
  (let [wrong (assoc passed :opening 1/2)]
    (is (exchange/check-readings settings wrong pass-record))
    (is (not (exchange/opening-agrees? settings wrong)))
    (is (= {:valid? false :disagreements [(fault :opening-mismatch [:actual :opening])]}
           (exchange/check settings wrong pass-record)))
    (is (= #{(fault :opening-mismatch [:actual :opening]) (fault :reading-mismatch [:up :cost])}
           (set (:disagreements (exchange/check settings wrong (assoc-in pass-record [:up :cost] [:missing])))))))
  (let [zero (-> settings (assoc-in [:instrument :reliability] 1) (assoc-in [:expected :chance] 0))
        record (assoc pass-record :down (:expected zero))]
    (is (= [(fault :zero-evidence [:actual :opening])]
           (:disagreements (exchange/check zero (assoc passed :opening 0) record))))
    (is (= valid (exchange/check zero returned (assoc return-record :down (:expected zero)))))))

(deftest evidence-record-conditions
  ;; PlanWorkExchange.recordsAgree, Example.duplicateEvidenceRefused.
  (let [dup (assoc settings :saved [mapped mapped])]
    (is (some #{(fault :duplicate-evidence [:settings :saved])}
              (:disagreements (exchange/check dup passed pass-record)))))
  ;; One id carrying two different readings is a duplicate too (R-LT-4 section 6, A).
  (let [dup (assoc settings :saved [mapped (assoc mapped :observed :recorded-mismatch)])]
    (is (some #{(fault :duplicate-evidence [:settings :saved])}
              (:disagreements (exchange/check dup passed pass-record)))))
  (is (= [(fault :step-mismatch [:down :step])]
         (exchange/records-agree settings (assoc-in passed [:step :attempt] "another") pass-record)))
  (is (= [(fault :forecast-time [:down :saved-at]) (fault :evidence-time [:settings :saved 0 :saved-at])]
         (exchange/records-agree settings (assoc passed :at-index 1) pass-record)))
  (is (= [(fault :evidence-target [:settings :saved 0 :target])]
         (exchange/records-agree (assoc-in settings [:saved 0 :target :statement] "other")
                                 passed pass-record)))
  (doseq [[used at expected] [[["map-checked" "map-checked"] 1 (fault :duplicate-used-evidence [:down :used])]
                              [["not saved"] 1 (fault :used-evidence-unavailable [:down :used 0])]
                              [["map-checked"] 0 (fault :used-evidence-unavailable [:down :used 0])]]]
    (let [f (assoc forecast :saved-at at :used used)]
      (is (some #{expected}
                (exchange/records-agree (assoc settings :expected f) passed (assoc pass-record :down f))))))
  ;; A chance of exactly 1 is in range, and opens at 1 (R-LT-4 section 6, B2).
  (let [f (assoc forecast :chance 1)]
    (is (= valid (exchange/check (assoc settings :expected f) (assoc passed :opening 1)
                                 (assoc pass-record :down f)))))
  (let [f (assoc forecast :chance -1/2)]
    (is (= [(fault :forecast-range [:down :chance])]
           (exchange/records-agree (assoc settings :expected f) returned (assoc return-record :down f)))))
  ;; A used reading can share the forecast timestamp. An unused reading can be later.
  (let [f (assoc forecast :used ["map-checked"])]
    (is (= valid (exchange/check (assoc settings :expected f)
                                 (assoc passed :opening 2/3) (assoc pass-record :down f)))))
  (is (= valid (exchange/check (assoc-in settings [:expected :saved-at] 0) passed
                               (assoc-in pass-record [:down :saved-at] 0)))))

(deftest receipt-is-carried-and-checked
  ;; PlanWorkExchange.noReplay, Example.repeatedReceipt and rememberLearning.
  (let [s (assoc settings :learned-before ["older"])
        remembered (exchange/remember-learning s failure-record)]
    (is (= ["cost-1" "older"] (:learned-before remembered)))
    (is (= s (exchange/remember-learning s pass-record)))
    (is (= [(fault :repeated-receipt [:up :learned])]
           (:disagreements (exchange/check remembered failed failure-record))))))

(deftest readings-agree-with-supplied-facts
  ;; V-LEAN-170 sameFactAccepted and falseDeltaAccepted. IDs and equality do
  ;; not prove the readings' provenance or the correctness of a learning delta.
  (let [alias (assoc mapped :id "alias")
        learned [:read {:receipt "cost-1" :about "high attempt count" :before 5/42 :after -1}]]
    (is (= valid (exchange/check (assoc settings :saved [mapped alias]) (assoc passed :opening 8/9) pass-record)))
    (is (= valid (exchange/check settings (assoc failed :learned learned)
                                 (assoc-in failure-record [:up :learned] learned))))
    (is (exchange/earns-credit? (assoc-in pass-up [:bookkeeping 1 :agrees] false)))))

(deftest malformed-exchanges-refuse
  (doseq [[argument path value]
          [[0 [] nil] [0 [:expected] false] [0 [:instrument] :unknown]
           [0 [:instrument :reliability] 1/4] [0 [:instrument :reliability] 1.0]
           [0 [:instrument :reliability] 5/4] [0 [:saved] "not evidence"]
           [0 [:saved 0 :observed] :no-result] [0 [:saved 0 :saved-at] -1]
           [0 [:learned-before] [nil]]
           [1 [] 42] [1 [:step] {}] [1 [:at-index] -1] [1 [:opening] 0.8]
           [1 [:kind] :skipped] [1 [:verdict] [:read]]
           [1 [:method] [:read "no version"]] [1 [:bookkeeping 1 :agrees] 1]
           [1 [:learned] [:read {:receipt "r" :about "x" :before :bad :after 1}]]
           [2 [] (list :down forecast)] [2 [:down] nil] [2 [:down :step :attempt] 0]
           [2 [:down :step :target :pattern :version] nil] [2 [:down :chance] "4/5"]
           [2 [:down :used] #{"map-checked"}] [2 [:down :saved-at] 1/2]
           [2 [:up] []] [2 [:up :result] [:read [:returned :bad]]]
           [2 [:up :result] [:read [:attempted :unknown]]] [2 [:up :cost] [:read :free]]
           [2 [:up :method] [:missing :extra]] [2 [:up :bookkeeping] [:refused 12]]
           [2 [:up :learned] [:read {:receipt 2 :about "x" :before 0 :after 1}]]]]
    (testing (pr-str [argument path value])
      (let [inputs [settings passed pass-record]
            changed (if (empty? path) (assoc inputs argument value) (assoc-in inputs (into [argument] path) value))
            result (apply exchange/check changed)]
        (is (false? (:valid? result)))
        (is (some #(and (= :malformed (:reason %)) (seq (:field %))) (:disagreements result)))))))
