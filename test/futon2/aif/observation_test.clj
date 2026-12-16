(ns futon2.aif.observation-test
  "Tests for the War Machine AIF observation layer.

   These tests verify normalised observation construction from raw scan
   data — moved from `futon2.report.war-machine-test` 2026-05-17 as
   part of the M-war-machine-aif-completion namespace carve."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.free-energy :as fe]
            [futon2.aif.observation :as obs]))

(def ^:private sample-data
  "Minimal scan data for testing the observe function."
  {:loop-health {:overall 0.65
                 :arrows [{:arrow-id :work→proof :health 0.9}
                          {:arrow-id :proof→patterns :health 0.0}]
                 :healthy-count 4
                 :total-count 6
                 :loop-complete? false}
   :support-attack {:support-coverage 0.8
                    :attack-coverage 0.5
                    :claims []}
   :mission-triage {:health 0.4
                    :total 100
                    :active 20
                    :completed 50}
   :graph {:dynamics {:commit-percentages {:stack 0.7
                                           :consulting 0.1
                                           :portfolio 0.15
                                           :mathematics 0.05}
                      :ticks [{:id :hermit-warning :fired? true}
                              {:id :hobby-warning :fired? false}]}
           :summary {:total-repos 16
                     :active-repos 10
                     :total-sorrys 8
                     :coupling-edges 12
                     :ticks-firing 1}}})

(deftest observation-channels-test
  (testing "15 channels declared, all keywords, no duplicates"
    (is (= 15 (count obs/observation-channels)))
    (is (every? keyword? obs/observation-channels))
    (is (= (count obs/observation-channels)
           (count (set obs/observation-channels))))
    (is (contains? (set obs/observation-channels) :annotation-health))))

(deftest typed-operator-turn-enters-inference
  (let [pin (apply str (repeat 64 "a"))
        without (obs/observe sample-data)
        with (obs/observe (assoc sample-data :operator-turn
                                 {:mark "🈯" :turn-pin pin :value 3/4}))
        absent-result (fe/channel-prediction-error
                       without :operator-turn {:mean 1/4 :variance 1/4})
        present-result (fe/channel-prediction-error
                        with :operator-turn {:mean 1/4 :variance 1/4})]
    (is (= :absent (:status absent-result)))
    (is (= :present (:status present-result)))
    (is (= 2.0 (:weighted-error present-result)))
    (is (= {:variant :observed :mark "🈯" :turn-pin pin}
           (obs/observation-status with :operator-turn)))
    (doseq [[turn reason]
            [[{:mark "?" :turn-pin pin :value 3/4} :unknown-operator-mark]
             [{:mark "🈯" :turn-pin "unpinned" :value 3/4}
              :operator-turn-pin-invalid]]]
      (let [entry (get-in (obs/observation-envelope
                           (obs/observe (assoc sample-data :operator-turn turn)))
                          [:channels :operator-turn])]
        (is (= :invalid (:variant entry)))
        (is (= reason (:reason entry)))))))

(deftest observe-test
  (testing "observation vector has all expected channels"
    (let [o (obs/observe sample-data)]
      (is (= 0.65 (:loop-health o)))
      (is (= 0.8 (:support-coverage o)))
      (is (= 0.5 (:attack-coverage o)))
      (is (= 0.4 (:mission-health o)))
      (is (= 0.7 (:stack-pct o)))
      (is (= 0.1 (:consulting-pct o)))
      (is (= 0.15 (:portfolio-pct o)))
      (is (= 0.05 (:mathematics-pct o)))))

  (testing "active-repo-ratio normalized correctly"
    (let [o (obs/observe sample-data)]
      (is (= (/ 10.0 16) (:active-repo-ratio o)))))

  (testing "sorry-count-norm capped at 1.0"
    (let [data (assoc-in sample-data [:graph :summary :total-sorrys] 20)
          o (obs/observe data)]
      (is (= 1.0 (:sorry-count-norm o)))))

  (testing "ticks-firing-ratio"
    (let [o (obs/observe sample-data)]
      (is (= 0.5 (:ticks-firing-ratio o)))))

  (testing "sense->vector produces ordered vector"
    (let [o (obs/observe sample-data)
          v (obs/sense->vector o (obs/observation-envelope o))]
      (is (= (count obs/observation-channels) (count v))
          "vector length matches declared channel count")
      (is (every? number? v) "all values should be numbers")
      (is (= (mapv #(get o % 0.0) obs/observation-channels) v)
          "vector order matches observation-channels order"))))

(deftest absent-value-uses-coerced-to-test
  (testing "explicit nil and missing key produce the same envelope entry"
    (let [explicit-nil (obs/observation-envelope (obs/observe {:loop-health {:overall nil}}))
          missing (obs/observation-envelope (obs/observe {:loop-health {}}))]
      (is (= 0.0 (get-in explicit-nil [:channels :loop-health :value]))
          "absent :coerced-to supplies the envelope value")
      (is (= (get-in explicit-nil [:channels :loop-health])
             (get-in missing [:channels :loop-health]))))))

(deftest invalid-observed-value-tagged-test
  (testing "out-of-range numbers are tagged :invalid/:out-of-range without :value"
    (doseq [v [1.5 -0.1]]
      (let [entry (get-in (obs/observation-envelope
                           (obs/observe {:loop-health {:overall v}}))
                          [:channels :loop-health])]
        (is (= :invalid (:variant entry)))
        (is (= :out-of-range (:reason entry)))
        (is (not (contains? entry :value)))
        (is (= (pr-str v) (:raw entry))))))
  (testing "non-number values are tagged :invalid/:not-a-number"
    (let [entry (get-in (obs/observation-envelope
                         (obs/observe {:loop-health {:overall "bad"}}))
                        [:channels :loop-health])]
      (is (= {:variant :invalid :reason :not-a-number :raw "\"bad\""} entry))
      (is (not (contains? entry :value)))))
  (testing "non-finite numbers are tagged :invalid/:not-finite"
    (doseq [v [##NaN ##Inf ##-Inf]]
      (let [entry (get-in (obs/observation-envelope
                           (obs/observe {:loop-health {:overall v}}))
                          [:channels :loop-health])]
        (is (= :invalid (:variant entry)))
        (is (= :not-finite (:reason entry)))
        (is (not (contains? entry :value))))))
  (testing "valid observed values are unchanged"
    (doseq [v [0 1 0.0 1.0 0.7 1/2]]
      (let [entry (get-in (obs/observation-envelope
                           (obs/observe {:loop-health {:overall v}}))
                          [:channels :loop-health])]
        (is (= {:variant :observed :value v} entry))))))

(deftest annotation-health-observation-test
  (testing ":annotation-health is sourced from (:annotation-graph data)"
    (let [data {:annotation-graph {:health 0.85 :anomaly-count 2 :section-count 14}}
          o (obs/observe data)]
      (is (= 0.85 (:annotation-health o)))))
  (testing "missing :annotation-graph yields 0.0"
    (let [o (obs/observe {})]
      (is (= 0.0 (:annotation-health o)))))
  (testing ":annotation-health appears at its declared position in sense->vector"
    (let [data {:annotation-graph {:health 0.7}}
          o (obs/observe data)
          v (obs/sense->vector o (obs/observation-envelope o))]
      (is (= 0.7 (nth v (.indexOf obs/observation-channels :annotation-health)))
          ":annotation-health matches its declared channel position"))))

(deftest observe-empty-data-test
  (testing "observe handles empty/nil data gracefully"
    (let [o (obs/observe {})]
      (is (every? #(= 0.0 (val %)) o)
          "all channels should be 0.0 for empty data"))))

(deftest absent-input-is-distinct-from-measured-zero-test
  (testing "the compatible numeric projection no longer erases provenance"
    (let [absent (obs/observe {})
          measured-zero (obs/observe
                         {:loop-health {:overall 0.0}
                          :support-attack {:support-coverage 0.0
                                           :attack-coverage 0.0}
                          :mission-triage {:health 0.0}
                          :graph {:dynamics {:commit-percentages
                                             {:stack 0.0 :consulting 0.0
                                              :portfolio 0.0 :mathematics 0.0}
                                            :ticks []}
                                  :summary {:active-repos 0
                                            :total-repos 0
                                            :total-sorrys 0
                                            :coupling-edges 0
                                            :ticks-firing 0}}
                          :frames {:depositing-signal 0.0}
                          :annotation-graph {:health 0.0}})]
      (is (= absent measured-zero) "legacy numeric consumers see no change")
      (is (= :absent (:variant (obs/observation-status absent :loop-health))))
      (is (= :observed (:variant (obs/observation-status measured-zero :loop-health))))
      (is (not= (obs/observation-envelope absent)
                (obs/observation-envelope measured-zero)))))

  (testing "the tagged form survives an ordinary EDN round trip"
    (let [envelope (obs/observation-envelope (obs/observe {}))]
      (is (= envelope (edn/read-string (pr-str envelope)))))))

(deftest vector-boundary-requires-matching-envelope-test
  (let [o (obs/observe sample-data)
        envelope (obs/observation-envelope o)]
    (is (= (mapv #(get o % 0.0) obs/observation-channels)
           (obs/sense->vector o envelope)))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo
                          #"requires its matching envelope"
                          (obs/sense->vector o
                                             (obs/observation-envelope
                                              (obs/observe {})))))
    (is (thrown? clojure.lang.ArityException
                 (apply obs/sense->vector [o]))
        "a new caller cannot obtain the vector without supplying an envelope")))

(deftest observe-never-throws-test
  (testing "nil inputs coerce to 0.0 with :absent provenance, no throw"
    (doseq [[data channel]
            [[{:graph {:summary {:total-repos nil :active-repos 3}}} :active-repo-ratio]
             [{:graph {:summary {:total-repos 4 :active-repos nil}}} :active-repo-ratio]
             [{:graph {:summary {:total-sorrys nil}}} :sorry-count-norm]
             [{:graph {:summary {:total-repos 4 :coupling-edges nil}}} :coupling-density]
             [{:graph {:dynamics {:ticks [{:id :a}]}
                       :summary {:ticks-firing nil}}} :ticks-firing-ratio]]]
      (let [o (obs/observe data)
            status (obs/observation-status o channel)]
        (is (= 0.0 (get o channel)) (str channel " coerces to 0.0"))
        (is (= :absent (:variant status)))
        (is (= :source-field-missing (:reason status)))
        (is (= 0.0 (:coerced-to status))))))
  (testing "present-but-non-numeric inputs coerce to 0.0 with :invalid provenance, no throw"
    (doseq [[data channel raw]
            [[{:graph {:summary {:total-repos "many" :active-repos 3}}}
              :active-repo-ratio "\"many\""]
             [{:graph {:summary {:total-sorrys "lots"}}}
              :sorry-count-norm "\"lots\""]
             [{:graph {:dynamics {:ticks 5}
                       :summary {:ticks-firing 1}}}
              :ticks-firing-ratio "5"]]]
      (let [o (obs/observe data)
            status (obs/observation-status o channel)]
        (is (= 0.0 (get o channel)) (str channel " coerces to 0.0"))
        (is (= {:variant :invalid :reason :not-a-number :raw raw} status))))))

(deftest undefined-ratio-not-observed-test
  (testing "a ratio whose denominator is not positive is :absent/:undefined-ratio, never :observed"
    (doseq [[data channel]
            [[{:graph {:summary {:total-repos 0 :active-repos 3}}} :active-repo-ratio]
             [{:graph {:summary {:total-repos -3 :active-repos 1}}} :active-repo-ratio]
             [{:graph {:summary {:total-repos ##NaN :active-repos 1}}} :active-repo-ratio]
             [{:graph {:summary {:total-repos 1 :coupling-edges 0}}} :coupling-density]
             [{:graph {:dynamics {:ticks []}
                       :summary {:ticks-firing 0}}} :ticks-firing-ratio]]]
      (let [o (obs/observe data)
            status (obs/observation-status o channel)]
        (is (= 0.0 (get o channel)))
        (is (not= :observed (:variant status)))
        (is (= :absent (:variant status)))
        (is (= :undefined-ratio (:reason status)))
        (is (= 0.0 (:coerced-to status)))))))

(deftest valid-input-values-pinned-test
  (testing "a full valid input gives exactly the values main gave before this change"
    (let [pin (apply str (repeat 64 "a"))
          data {:loop-health {:overall 0.65}
                :support-attack {:support-coverage 0.8 :attack-coverage 0.5}
                :mission-triage {:health 0.4}
                :graph {:dynamics {:commit-percentages {:stack 0.7 :consulting 0.1
                                                        :portfolio 0.15 :mathematics 0.05}
                                   :ticks [{:id :a :fired? true} {:id :b :fired? false}]}
                        :summary {:total-repos 16 :active-repos 10 :total-sorrys 8
                                  :coupling-edges 12 :ticks-firing 1}}
                :frames {:depositing-signal 0.3}
                :annotation-graph {:health 0.85}
                :operator-turn {:mark "🈯" :turn-pin pin :value 0.75}}
          o (obs/observe data)]
      (is (= {:loop-health 0.65
              :support-coverage 0.8
              :attack-coverage 0.5
              :mission-health 0.4
              :stack-pct 0.7
              :consulting-pct 0.1
              :portfolio-pct 0.15
              :mathematics-pct 0.05
              :active-repo-ratio 0.625
              :sorry-count-norm 0.8
              :coupling-density 0.1
              :ticks-firing-ratio 0.5
              :depositing-signal 0.3
              :annotation-health 0.85
              :operator-turn 0.75}
             (into {} o))
          "values pinned from a run on main (bb81943) before this change")
      (is (every? #(= :observed (:variant (obs/observation-status o %)))
                  obs/observation-channels)))))

(deftest infinite-denominator-is-undefined-test
  (testing "a ratio over an infinite denominator is not labelled :observed"
    (doseq [[data channel]
            [[{:graph {:summary {:active-repos 3 :total-repos ##Inf}}} :active-repo-ratio]
             [{:graph {:summary {:coupling-edges 2 :total-repos ##Inf}}} :coupling-density]]]
      (let [obs (obs/observe data)]
        (is (= 0.0 (get obs channel)))
        (is (= :undefined-ratio (:reason (obs/observation-status obs channel))))))))
