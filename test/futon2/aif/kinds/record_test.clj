(ns futon2.aif.kinds.record-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.kinds.learn :as learn]
            [futon2.aif.kinds.model :as model]
            [futon2.aif.kinds.precision :as precision]
            [futon2.aif.kinds.record :as record]
            [futon2.aif.kinds.smoothing :as smoothing]
            [futon2.aif.kinds.stack :as stack]
            [futon2.aif.kinds.transitions :as transitions]
            [futon2.aif.kinds.trial :as trial]))

(def model-input {:kind-order [:linked :outside]
                  :outcomes [[:open :eased] [:no :yes]]
                  :a [[[3 1] [1 3]] [[2 2] [2 2]]]
                  :c [[1 2] [1 1]] :d [1 1] :e [1]})
(def model-precision {:zeta [1 0] :muted [false true]})
(def built-model (:model (model/build-model model-input model-precision)))
(def smoothing-observations
  [[{:received? true :vector [1 0]} {:received? false :vector [0 0]}]
   [{:received? true :vector [0 1]} {:received? true :vector [1 0]}]])
(def transition-before [[[2 1] [1 2]]])
(def recomputed-smoothed
  (get-in (smoothing/recompute built-model (transitions/kernel transition-before)
                               [1/2 1/2] smoothing-observations [0])
          [:result :smoothed]))
(def steps [{:kinds [{:kind-index 0 :received? true :vector [1 0]}
                     {:kind-index 1 :received? false :vector [0 0]}]
             :smoothed (get recomputed-smoothed 0) :posterior [1]
             :action-index 0 :enactment-receipt-pin "enact-a"}
            {:kinds [{:kind-index 0 :received? true :vector [0 1]}
                     {:kind-index 1 :received? true :vector [1 0]}]
             :smoothed (get recomputed-smoothed 1) :posterior [1]}])
(def transition-rates {:omega 3/4 :eta 1 :enacted-binding-count 1})
(def transition-after (:after (transitions/advance transition-before steps transition-rates)))
(def counts-before (assoc model-input :schema/id :wm/kind-counts-v1))
(def count-rates {:eta-a 1 :eta-c 1 :eta-e 1
                  :omega-a 3/4 :omega-c 3/4 :omega-d 3/4 :omega-e 3/4})
(def count-after (:after (learn/advance counts-before steps count-rates)))
(def precision-settings {:floor 1/10 :omega 3/4 :rate0 [1 2] :rate1 [1 2]
                         :muted [false true]})
(def settled (:precision (precision/settle built-model steps precision-settings)))
(def opening {:trial-id "integrated-1" :horizon 2 :model-pin "model-pin"
              :roster-pin "roster-pin" :policy-pin "policy-pin"
              :stop-test {:kind :completion-residual :state-index 1 :bound 1/3}})
(def trial-steps [{:epoch 0 :model-pin "model-pin" :roster-pin "roster-pin"
                   :policy-pin "policy-pin" :smoothed (get recomputed-smoothed 0)
                   :test-value (- 1.0 (get-in recomputed-smoothed [0 1]))}
                  {:epoch 1 :model-pin "model-pin" :roster-pin "roster-pin"
                   :policy-pin "policy-pin" :smoothed (get recomputed-smoothed 1)
                   :test-value (- 1.0 (get-in recomputed-smoothed [1 1]))}])
(def closed-trial (:trial (trial/replay opening trial-steps
                                        {:learning-receipt {:counts "after"}
                                         :carry-receipt {:rate "next"}})))
(def stack-base
  {:schema/id :wm/kinds-stack-certificate-v1 :tolerance 1.0e-12 :linked-kind 0
   :link-table [[1 0] [0 1]]
   :previous-lower-after {:counts "lc-a"}
   :lower {:valid? true :run-pin "lower-1" :stopped-estimate [1/4 3/4]
           :before-state {:counts "lc-a"} :after-state {:counts "lc-b"}}
   :upper {:valid? true :lower-run-pin "lower-1"
           :kind-vectors [[1/4 3/4] [0 1]] :outside-observations [nil [0 1]]}})
(def stack-cert (stack/seal stack-base))

(def good-record
  {:schema/id :wm/kinds-run-record-v1 :schema/version 1 :run/id "run-integrated-1"
   :whole-counts nil
   :source-pins {:lean "491b50e352" :roster "roster-pin" :model "model-pin"}
   :model-input model-input :model built-model
   :transition-input {:before transition-before :rates transition-rates}
   :transition transition-after
   :smoothing-input {:initial-belief [1/2 1/2]
                     :observations smoothing-observations :actions [0]}
   :recorded-smoothed (mapv :smoothed steps)
   :count-input {:before counts-before :rates count-rates} :count-learning count-after
   :precision settled :precision-settings precision-settings :steps steps
   :trial closed-trial :stack stack-cert
   :evidence-refs {:run {:path "data/runs/integrated-1.edn" :sha256 "run-sha"}
                   :lower {:path "data/runs/lower-1.edn" :sha256 "lower-sha"}}})

(deftest whole-integrated-record-passes-one-clause-tree
  (let [checked (record/check good-record 1.0e-9)]
    (is (:valid? checked) (pr-str (:clauses checked)))
    (is (every? true? (vals (get-in checked [:clauses :precision]))))
    (is (every? true? (vals (get-in checked [:clauses :stack]))))))

(deftest record-refuses-defaults-copies-and-independent-valid-sides
  (doseq [[label changed path]
          [[:whole-default (assoc good-record :whole-counts {:a 1})
            [:clauses :whole-counts :explicitly-absent]]
           [:missing-field (dissoc good-record :precision) [:clauses :required :present]]
           [:embedded-copy (assoc good-record :embedded-evidence {:five-megabytes "..."})
            [:clauses :pins :no-embedded-evidence]]
           [:invented-transition (update-in good-record [:transition 0 0 0] + 1)
            [:clauses :transitions :equal]]
           [:forged-smoothing (assoc good-record :recorded-smoothed [[1/2 1/2] [1/2 1/2]])
            [:clauses :smoothing :equal]]
           [:bad-join (assoc-in good-record [:stack :upper :kind-vectors 0] [1 0])
            [:clauses :stack :linked-vector]]]]
    (testing label
      (let [checked (record/check changed 1.0e-9)]
        (is (false? (:valid? checked)))
        (is (false? (get-in checked path)))))))
