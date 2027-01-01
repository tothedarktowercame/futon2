(ns futon2.aif.wm.plan-situated-model-lean-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.plan-observation :as plan]
            [futon2.aif.wm.plan-situated-model :as situated]))

(def certain {:unit {:needs #{} :yields #{:unit} :in-effect 1}})

(deftest full-product-counts
  ;; 6c69a2b116 CascadeBuild.Partial, Hidden, SituatedBuildState, SituatedOpenOutcome,
  ;; SituatedFixedExample.sizes. J is empty, X is Unit.
  (let [facts #{:unit :other :third}
        two (assoc certain :other {:needs #{:unit} :yields #{:other} :in-effect 1})]
    (doseq [[squares n m] [[{} 192 384] [certain 1536 1536] [two 9216 4608]]]
      (is (= {:states n :outcomes m} (situated/space-counts facts squares)))
      (is (= n (count (set (situated/states facts squares)))))
      (is (= m (count (set (situated/outcomes facts squares))))))
    (is (= {:states 48 :outcomes 192} (situated/space-counts #{:a :b} {})))))

(deftest independent-partial-and-verdict-fields
  ;; 6c69a2b116 CascadeBuild.Partial, SituatedBuildState, SituatedOpenOutcome.
  (let [partial {:squares #{} :joinings #{} :phase :done :last :unit}
        state {:start #{:unit} :finish #{} :partial partial :hidden {:unit false}}
        outcome {:snapshot [#{:unit} partial] :fit :fits :review :does-not}]
    (is (some #(= state %) (situated/states #{:unit} certain)))
    (is (some #(= outcome %) (situated/outcomes #{:unit} certain)))))

(deftest s3-fixture-initial-masses
  ;; 6c69a2b116 CascadeBuildSituatedModel.situatedOpenModelFixture examples
  ;; modelFixtureState and modelFixtureWrongStart, with situatedHiddenFixtureMass.
  ;; The public model fixes X to Unit. Supply the fixture's Bool mass directly.
  (let [row {#{} 1/4 #{false} 1/4 #{true} 1/4 #{false true} 1/4}
        state {:start #{} :finish #{} :partial plan/partial-start :hidden {0 false 1 false}}
        wrong (assoc state :start #{false})]
    (is (= 1/32 (#'situated/initial-mass #{} row 1/8 state)))
    (is (= 0 (#'situated/initial-mass #{} row 1/8 wrong)))))

(deftest old-finish-becomes-new-start
  ;; 6c69a2b116 CascadeBuildSituatedState.situatedBuildKernel,
  ;; with the original supplied Q and fixed hidden bit.
  (let [args {:facts #{:unit} :squares certain :sigma0 #{:unit} :capacity 96
              :readers (get-in settings/settings [:plan :readers]) :q (fn [squares _]
                   (if (empty? squares) {#{} 1} {#{} 1/2 #{:unit} 1/2}))}
        {:keys [states actions B]} (situated/model args)
        move [:add-square :unit]
        source {:start #{:unit} :finish #{} :partial plan/partial-start :hidden {:unit true}}
        target (assoc source :start #{} :partial (plan/step move plan/partial-start))
        row (get-in B [(.indexOf actions move) (.indexOf states source)])]
    (is (= 1/2 (get row (.indexOf states target))))
    (is (= 1/2 (get row (.indexOf states (assoc target :finish #{:unit})))))
    (is (= 0 (get row (.indexOf states (assoc target :start #{:unit})) 0)))
    (is (= 0 (get row (.indexOf states (assoc target :partial plan/partial-start)) 0)))
    (is (= 0 (get row (.indexOf states (assoc target :hidden {:unit false})))))))

(deftest visible-snapshot-only
  ;; 6c69a2b116 CascadeBuildSituatedOutcome.Readers.situatedOpenA,
  ;; situatedOpenA_finish_irrelevant, situatedReadersFixture and CascadeBuild.Readers.fitA, reviewA.
  (let [args {:facts #{:unit} :squares certain :sigma0 #{} :capacity 96
              :readers (get-in settings/settings [:plan :readers]) :q (fn [squares _]
                   (if (empty? squares) {#{} 1} {#{} 1/2 #{:unit} 1/2}))}
        {:keys [states outcomes A]} (situated/model args)
        partial (plan/step [:add-square :unit] plan/partial-start)
        state {:start #{} :finish #{} :partial partial :hidden {:unit true}}
        row (get A (.indexOf states state))
        outcome {:snapshot [#{} partial] :fit :fits :review nil}]
    (is (= row (get A (.indexOf states (assoc state :finish #{:unit})))))
    (is (= 1/3 (get row (.indexOf outcomes outcome))))
    (is (= 0 (get row (.indexOf outcomes (assoc outcome :snapshot [#{:unit} partial])))))
    (is (= 0 (get row (.indexOf outcomes (assoc outcome :review :fits)))))))

(deftest certain-square-initial-finish
  ;; 6c69a2b116 CascadeBuildSituatedModel.Readers.situatedOpenModel.q₀,
  ;; evaluated at a point mass on the empty finish and two equiprobable bits.
  (let [args {:facts #{:unit} :squares certain :sigma0 #{} :capacity 96
              :readers (get-in settings/settings [:plan :readers]) :q (constantly {#{} 1})}
        {:keys [states D]} (situated/model args)]
    (is (= [1/2 1/2] (filterv pos? D)))
    (is (= [#{} #{}] (for [[state mass] (map vector states D) :when (pos? mass)]
                       (:finish state))))))

(deftest full-model-normalization
  ;; 6c69a2b116 ClosedTrial.restrict, CascadeBuildSituatedModel.Readers.situatedOpenModel,
  ;; CascadeBuildSituatedState.situatedBuildKernel_rowsum, CascadeBuildSituatedOutcome.Readers.situatedOpenA_sum.
  (let [args {:facts #{:unit :other :third}
              :squares (assoc certain :other {:needs #{:unit} :yields #{:other} :in-effect 1})
              :sigma0 #{} :capacity 9216 :q (constantly {#{} 1})
              :readers (get-in settings/settings [:plan :readers])}
        {:keys [states outcomes actions A B D]} (situated/model args)]
    (is (= 1 (reduce +' D)))
    (is (= (count states) (count A) (count D)))
    (is (= (count actions) (count B)))
    (is (every? #(= (count states) (count %)) B))
    (is (every? #(and (= (count outcomes) (count %)) (= 1 (reduce +' %))) A))
    (is (every? #(and (= (count states) (count %)) (= 1 (reduce +' %))) (mapcat identity B)))))

(deftest empty-support-and-changed-q
  ;; 6c69a2b116 SituatedEmptySupport.kept, atPhase, three, apparatus,
  ;; Example.first and Example.control. The changed Q escapes the old support.
  (let [args {:facts #{:unit} :squares {} :sigma0 #{} :capacity 3 :q (constantly {#{} 1})
              :readers (get-in settings/settings [:plan :readers])}
        expected (mapv (fn [phase] {:start #{} :finish #{} :hidden {}
                                    :partial (assoc plan/partial-start :phase phase)})
                       [:building :just-handed :done])
        model (situated/model args)
        changed (assoc args :capacity 4 :q (constantly {#{:unit} 1}))
        other (situated/model changed)]
    (is (= expected (situated/closed-states args) (:states model)))
    (is (= [1 0 0] (:D model)))
    (is (= 96 (count (:outcomes model))))
    (is (= {:start #{} :finish #{:unit} :hidden {} :partial plan/partial-start}
           (first (:states other))))
    (is (= [1 0 0] (:D other)))
    (is (= 3 (count (:states other))))
    (is (= (:outcomes model) (:outcomes other)))
    (with-redefs [situated/closed-states (constantly expected)]
      (is (= [:refused :not-closed :initial]
             ((juxt :status :reason :clause) (situated/model changed)))))))

(deftest reject-incomplete-support
  ;; 6c69a2b116 ClosedTrial.Closed.initial, Closed.step, Example.notClosed.
  ;; Here the escaped destination is the final phase of the empty build.
  (let [args {:facts #{:unit} :squares {} :sigma0 #{} :capacity 3 :q (constantly {#{} 1})
              :readers (get-in settings/settings [:plan :readers])}
        support (situated/closed-states args)]
    (doseq [[bad clause] [[(pop support) :step] [(subvec support 1) :initial]]]
      (with-redefs [situated/closed-states (constantly bad)]
        (is (= [:refused :not-closed clause]
               ((juxt :status :reason :clause) (situated/model args))))))))

(deftest end-prediction-is-a-distribution
  ;; 6c69a2b116 CascadeBuildSituatedState.EndPrediction.nonneg and rowsum.
  ;; The first row sums to one with a negative mass, the second is non-negative
  ;; and sums to one half, so each condition is checked by itself.
  (let [args {:facts #{:unit} :squares certain :sigma0 #{} :capacity 96
              :readers (get-in settings/settings [:plan :readers])}]
    (doseq [row [{#{} 2 #{:unit} -1} {#{} 1/2}]]
      (is (= [:refused :invalid-q]
             ((juxt :status :reason) (situated/model (assoc args :q (constantly row)))))))))

(deftest reader-rows-are-distributions
  ;; 6c69a2b116 CascadeBuild.Readers.reader_nonneg and reader_sum, each by itself.
  (let [args {:facts #{:unit} :squares certain :sigma0 #{} :capacity 96 :q (constantly {#{} 1})
              :readers (get-in settings/settings [:plan :readers])}]
    (doseq [kind [:fit :review]
            row [{:fits -1/3 :does-not 1 :could-not-say 1/3}
                 {:fits 1/2 :does-not 1/3 :could-not-say 1/3}]]
      (is (= [:refused :invalid-readers]
             ((juxt :status :reason) (situated/model (assoc-in args [:readers kind] row))))))))
