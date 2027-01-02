(ns futon2.aif.generic.kind-trial-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.run-record :as run-record]
            [futon2.aif.generic.run-settings :as settings]
            [futon2.aif.generic.trial :as trial]))

(def options {:delta 1/100 :delta-l 1/1200 :epsilon 1/5 :n 4096
              :exponent-bound 2 :fuel 12 :bisect-fuel 12})
(def input
  {:states [0 1] :observations [0 1] :actions [0] :horizon 1
   :B [[[1 0] [0 1]]] :beta-prior 1 :delta-beta 1/8
   :record-options {:n 4096 :fuel 8}
   :counts {:a [[3 1] [1 3]] :c [1 1] :d [1 1] :e [1]}
   :rates {:eta-a 1 :eta-c 1 :eta-e 1 :omega-a 1 :omega-c 1 :omega-d 1 :omega-e 1}
   :likelihood-precision {:rate0 1 :floor 1/2 :omega 1 :muted false :options options}})

(defn run-trial [input readings]
  (loop [state (trial/begin input) readings readings]
    (cond
      (not= :ok (:status state)) state
      (or (empty? readings) (not= :active (:phase state))) (trial/finish state)
      :else
      (let [reading (if (nil? (first readings)) (model/received :nothing)
                        (model/received :said (first readings)))
            step (trial/step 8 state reading)]
        (if (= :ok (:status step)) (recur (:state step) (rest readings)) step)))))

(deftest precision-admission-requires-the-complete-counted-model
  (doseq [[bad reason] [[(dissoc input :counts) :QKinds/counted-model-required]
                        [(assoc input :likelihood-precision nil) :QKinds/group-required]
                        [(update input :likelihood-precision dissoc :muted) :QKinds/group-required]
                        [(assoc-in input [:likelihood-precision :rate0] 0) :QKinds/rate]
                        [(assoc-in input [:likelihood-precision :floor] 0) :QKinds/floor]
                        [(assoc-in input [:likelihood-precision :omega] 2) :QKinds/omega]
                        [(assoc-in input [:likelihood-precision :muted] 1) :QKinds/muted]
                        [(update-in input [:likelihood-precision :options] dissoc :fuel) :QKinds/options]
                        [(assoc-in input [:record-options :n] 64) :QKinds/record-options]
                        [(assoc-in input [:counts :a 0 0] 0) :QCounts/a_pos]
                        [(assoc-in input [:counts :c 1] 0) :QCounts/c_pos]
                        [(assoc-in input [:counts :a 1] [1]) :QKinds/dimensions]
                        [(assoc-in input [:counts :b] [[[1 1] [1 1]]]) :QKinds/no-joint-transition-check]]]
    (is (= reason (:reason (trial/begin bad)))))
  (let [state (trial/begin input)]
    (is (= [[1/24 3/8] [3/8 1/24]] (get-in state [:model :novelty])))
    (is (= (:model state) (:model (trial/begin (:model state)))))
    (doseq [receipt [{:kind :could-not-say} {:kind :said :value 2} {:kind :said :value -1}
                     {:kind :said :value 1/2} {:kind :said} {:kind :soft}]]
      (let [result (trial/step 8 state receipt)]
        (is (= :refused (:status result)))
        (is (= state (:state result)))))
    (let [step (trial/step 8 state (model/received :said 1))]
      (is (= [0 1] (get-in step [:received :xi])))
      (is (not (contains? (:received step) :logK)))
      (is (= 1 (get-in step [:state :record :step 0 :obs]))))))

(deftest saved-kinds-are-required-and-replayed
  (let [result (run-trial input [1 nil])
        {:keys [record kinds verdict]} result
        read-back (edn/read-string (pr-str [record kinds]))
        replay (fn [r k] (trial/check-with-kinds r k options))]
    (is (:valid verdict) (pr-str (select-keys result [:reason :errors :status])))
    (is (= :QKinds/side-record-required (:reason (trial/check-record record))))
    (is (= :learned (:carry/precision record) (:mode kinds)))
    (is (= [:soft :nothing] (mapv :kind (:rcv record))))
    (is (vector? (get-in record [:rcv 0 :logK])))
    (is (= [true false] (mapv :rcvK (:tables kinds))))
    (is (= [[0 1] [0 0]] (mapv :vecK (:tables kinds))))
    (is (= [1 2] (get-in kinds [:counts :cAfter])))
    (is (= (dissoc verdict :settings-source)
           (dissoc (apply replay read-back) :settings-source)))
    (is (= verdict (trial/check-with-kinds (first read-back) (second read-back)
                                           options (trial/intended-settings (:state result)))))
    (doseq [[bad part] [[nil :kind_bundle]
                        [(dissoc kinds :mode) :precision_mode]
                        [(assoc kinds :options nil) :kind_options]
                        [(assoc kinds :counts nil) :kind_counts_link]
                        [(assoc-in kinds [:initial :Az] nil) :kind_prior_Az]
                        [(assoc-in kinds [:tables 0 :obsK] 2) :obsK]
                        [(assoc-in kinds [:tables 1 :vecK] [1 0]) :vecK_unreceived]
                        [(assoc-in kinds [:tables 1 :Az] [[1 0]]) :Az_shape]
                        [(assoc-in kinds [:tables 0 :Ak] [[1 0]]) :kind_same]
                        [(assoc-in kinds [:certificates :flatten 0 :w 0] [1]) :weight_shape]
                        [(assoc-in kinds [:precision :zeta] nil) :exponent_bound]
                        [(assoc-in kinds [:certificates :precision :Tz] {}) :Az_shape]
                        [(assoc kinds :tables []) :kind_steps_shape]]]
      (is (= part (get-in (replay record bad) [:errors 0 :part])) (pr-str part)))
    (is (= :kind_options (get-in (trial/check-with-kinds record kinds (assoc options :fuel 1))
                                [:errors 0 :part])))
    (is (= :kind_n (get-in (replay (assoc record :n 32) kinds) [:errors 0 :part])))
    (is (= :record_shape (get-in (replay nil kinds) [:errors 0 :part])))
    (is (= :precision_mode (get-in (replay (dissoc record :carry/precision) kinds) [:errors 0 :part])))))

(deftest stops-and-muting
  (let [longer (assoc input :horizon 2)
        stop (fn [bound] (assoc longer :stop-test {:statistic :estimate-uncertainty :bound bound}))]
    (doseq [[model readings expected] [[longer [0 0 0] 2]
                                       [(stop 1/10) [0 0 0] 1]
                                       [(stop 1/2) [0 0 0] 0]
                                       [(assoc-in input [:likelihood-precision :muted] true) [0 nil] 1]]]
      (let [result (run-trial model readings)]
        (is (:valid (:verdict result)) (pr-str (select-keys result [:reason :errors :status])))
        (is (= expected (get-in result [:record :stop])))
        (is (= (inc expected) (count (remove nil? (get-in result [:kinds :tables])))))
        (when (get-in model [:likelihood-precision :muted])
          (is (= [[1/2 1/2] [1/2 1/2]] (get-in result [:record :step 0 :A])))
          (is (= 0 (get-in result [:kinds :precision :zeta]))))))
    (let [result (run-trial (assoc-in input [:likelihood-precision :options :bisect-fuel] 0) [0 0])]
      (is (= :indeterminate (:status result)))
      (is (= [0 2] (:bracket result)))
      (is (nil? (:verdict result))))))

(deftest saved-precision-does-not-inherit-missing-settings
  (let [result (run-trial input [nil nil])
        record (:record result)
        kinds (:kinds result)]
    (is (:valid (:verdict result)))
    (is (= (:counts kinds) (:wholeCounts record)))
    (let [prior (get-in result [:state :model :kind-prior])]
      (doseq [[r p tables] [[nil prior (:tables kinds)]
                            [record nil (:tables kinds)]
                            [record prior nil] [(assoc record :smoothed 1.0) prior (:tables kinds)]]]
        (is (= :QKinds/trace-shape (:reason (run-record/kind-bundle r p tables))))))
    (is (= (:aBefore (:counts kinds)) (:aAfter (:counts kinds))))
    (is (= (:cBefore (:counts kinds)) (:cAfter (:counts kinds))))
    (is (= (get-in (trial/check-with-kinds [] kinds options) [:errors 0 :part])
           :record_shape))
    (is (= :kind_options (get-in (trial/check-with-kinds record kinds (dissoc options :fuel))
                                 [:errors 0 :part])))
    (doseq [path [[:initial] [:precision] [:tables] [:tables 0] [:tables 0 :obsK]
                  [:tables 0 :vecK] [:tables 0 :Az] [:certificates] [:certificates :precision]
                  [:certificates :flatten] [:counts] [:options]]]
      (doseq [value [nil [] {} 1.0 [1 0]]]
        (is (false? (:valid (trial/check-with-kinds record (assoc-in kinds path value) options)))
            (pr-str [path value]))))))

(defn- one-outcome-input []
  (-> input
      (assoc :states [0] :observations [0] :B [[[1]]])
      (assoc :counts {:a [[1]] :c [1] :d [1] :e [1]})
      (assoc-in [:record-options :n] 64)
      (assoc-in [:likelihood-precision :options :n] 64)))

(deftest intended-settings-remember-the-admitted-precision-mode
  (let [one (one-outcome-input)
        learned (trial/intended-settings (trial/begin one))
        ordinary (trial/intended-settings (trial/begin (dissoc one :likelihood-precision)))]
    (is (= :learned (:carry/precision learned)))
    (is (not (contains? ordinary :carry/precision)))))

(deftest intended-precision-mode-survives-the-side-record-boundary
  (let [one (one-outcome-input)
        opts (get-in one [:likelihood-precision :options])
        {learned :record side :kinds state :state} (run-trial one [0 nil])
        fixed (run-trial (dissoc one :likelihood-precision) [0 nil])
        omitted (dissoc learned :carry/precision)
        intended (trial/intended-settings state)
        ordinary (trial/intended-settings (:state fixed))
        missing-mode {:part :settings-mismatch :field :carry/precision :t nil
                      :recorded :missing :supplied :learned}
        added-mode (assoc missing-mode :recorded :learned :supplied :missing)]
    (is (= [[1]] (get-in side [:initial :Ak]) (get-in side [:initial :Az])))
    (is (= :learned (:carry/precision intended)))
    (is (not (contains? ordinary :carry/precision)))
    (is (= :valid (:run (trial/check-record omitted))))
    (is (= :valid (:run (trial/check-record (:record fixed) ordinary))))
    (is (= {:run :invalid :settings-source :supplied :errors [missing-mode]}
           (trial/check-record omitted intended)
           (run-record/check-run-valid omitted intended)))
    (is (= [added-mode]
           (:errors (trial/check-record (assoc (:record fixed) :carry/precision :learned) ordinary))))
    (is (:valid (trial/check-with-kinds learned side opts intended)))
    (doseq [[record-mode intended-mode recorded supplied]
            [[{:carry/precision nil} {} nil :missing]
             [{} {:carry/precision nil} :missing nil]
             [{:carry/precision :missing} {} :missing :missing]]]
      (is (= [(assoc missing-mode :recorded recorded :supplied supplied)]
             (settings/mismatches (merge (:record fixed) record-mode)
                                  (merge ordinary intended-mode)))))
    (let [wrong-settings (assoc (assoc intended :delta-beta -1) :A [[0]])]
      (is (= [:delta-beta :carry/precision :A :A]
             (mapv :field (settings/mismatches omitted wrong-settings)))))))
