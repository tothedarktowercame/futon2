(ns futon2.aif.wm.entry-choice-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-select :as outer]
            [futon2.aif.task-execution-evidence :as evidence]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.wm.entry-choice :as choice]
            [futon2.aif.wm.entry-field :as field]))

;; Synthetic K64 result for the mechanism tests only.
(def pins {:mission-sha256 "fixture-mission"
           :edges [{:benefit "fixture-benefit" :builds "fixture-build" :of "fixture-of"}]})
(def fixture
  {:status :ok :entries [{:id "M-x" :tag :admitted} {:id "M-y" :tag :admitted}]
   :counts {:admitted 2 :selectable 1}
   :rows [{:id "M-x" :pins pins} {:id "M-y" :pins pins :delivered true}]
   :selectable #{"M-x"} :pins {:p1 {"M-x" {:status :ok} "M-y" {:status :ok}}}})

(def matching {:mission "M-x" :mission-sha (:mission-sha256 pins)
               :benefit-pins (:edges pins) :field-run fixture})

(deftest synthetic-choice-check
  (is (= {:status :ok} (choice/choice-ok? fixture matching)))
  (let [other-read (into {} fixture)]
    (is (= fixture other-read))
    (is (not (identical? fixture other-read)))
    (doseq [[detail candidate] [[:no-choice nil]
                                [:not-selectable (assoc matching :mission "M-y")]
                                [:mission-sha-mismatch (assoc matching :mission-sha "different")]
                                [:benefit-pins-mismatch (assoc-in matching [:benefit-pins 0 :of] "different")]
                                [:other-field-read (assoc matching :field-run other-read)]]]
      (is (= {:status :refused :reason :no-entry-field-choice :detail detail}
             (choice/choice-ok? fixture candidate))))))

(def expected-details
  {:detail :no-layer-1-chooser :futon0-sha "fixture-head"
   :counts {:ids 2 :admitted 2 :selectable 1 :selectable-with-p1 1}})

(defn- check-ingress [opts invoke reason]
  (let [calls (atom [])
        record (fn [key value]
                 (fn [& _] (swap! calls conj key) value))
        result (with-redefs-fn
                 {#'field/read-field! (fn [] (swap! calls conj :read) fixture)
                  #'evidence/observe-repo-head (record :head {:head "fixture-head"})
                  #'runtime/select-outer-action (record :old-selection {:task {:id "M-x"}})
                  #'outer/select (record :outer-select {:task {:id "M-x"}})
                  #'runtime/trial-click! (record :continuation {})
                  #'runtime/find-giraffe-run (record :giraffe nil)
                  #'runtime/run-ordinary-opportunity-with-task! (record :task-runner {})
                  #'runner/run-opportunity! (record :runner {})
                  #'runtime/retain-selection! (record :retained {})}
                 #(invoke opts))]
    (is (= {:status :refused :reason reason
            :details (if (= reason :layer-1-handoff-unbuilt)
                       (dissoc expected-details :detail)
                       expected-details)}
           result))
    (is (= [:read :head] @calls))))

(deftest ordinary-ingress-refuses-every-source
  (doseq [[label opts] [["caller task" {:task {:id "M-x"}}]
                        ["hand-placed flight" {:flight {:target "M-x"}}]
                        ["old selection" {:outer/selection {:task "M-x" :status :chosen}}]
                        ["forged choice" {:entry-field/choice matching}]
                        ["open trial" {:outer/trial {:epoch 2 :trial-id "trial-x"}}]]]
    (testing label
      (check-ingress opts #'runtime/run-ordinary-opportunity-impl! :no-entry-field-choice))))

(deftest direct-task-route-removed
  (is (nil? (resolve 'futon2.aif.full-loop-runtime/direct-task-entry)))
  (is (not (contains? runner/want-operating-conditions :direct-task-has-no-outer-selection)))
  (check-ingress {:task {:id "M-x"}} #'runtime/run-ordinary-opportunity-impl!
                 :no-entry-field-choice))

(deftest valid-choice-stops-before-handoff
  (with-redefs [choice/layer-1-choice (fn [field] (assoc matching :field-run field))]
    (check-ingress {:task {:id "M-x"}} #'runtime/run-ordinary-opportunity-impl!
                   :layer-1-handoff-unbuilt)))

(deftest retry-reads-the-field-again
  (with-redefs [debugger/attached? (constantly true)
                debugger/stoppable-failure? (constantly true)
                debugger/await-restart! (constantly {:action :retry})]
    (check-ingress {:task {:id "M-x"}}
                   #(#'runtime/outer-selection-failure % (ex-info "retry" {}))
                   :no-entry-field-choice)))

(deftest chooser-must-return-a-choice-from-this-read
  (with-redefs [field/read-field! #(into {} fixture)
                evidence/observe-repo-head (constantly {:head "fixture-head"})
                choice/layer-1-choice (constantly matching)]
    (is (= :other-field-read (:detail (choice/entry-choice! {}))))))
