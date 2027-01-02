(ns futon2.aif.wm.lifecycle-first-step-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.lifecycle-start-test :as fixture]))

;; LifecycleFirstStep.exampleVerdict and LifecycleTurn.Examples.obs.
(def adequate
  {:proposal "proposal" :verdict :adequate :pattern ["proposal" "proposal-v1"]
   :evidence {:hole-id "initial" :value :passing-witness
              :instrument {:modality "test" :revision "tool" :code-hash "code" :reliability 9/10}
              :artifact-revision "commit" :author "author" :judge "judge"
              :evidence [:independent-replay "proof"]}})
(def inadequate
  (assoc-in (assoc adequate :verdict :inadequate) [:evidence :value] :recorded-mismatch))

(defn- contains-real? [{:keys [lo hi]} expected]
  (and (<= (double lo) expected (double hi)) (< (double (- hi lo)) 1e-10)))

(deftest scores-and-selection
  ;; LifecycleFirstStep.fixtures, first_actions, scores, free, first_defined,
  ;; first_types and selected. Evaluate the exact expressions independently:
  ;; log(33/2) - 1.5 log(2) - .9 log(.9) - .1 log(.1), log(33/2), then normalize exp(-G).
  (doseq [input fixture/fixtures]
    (let [state (start/start input)
          result (step/decide state)
          by-action (into {} (map (juxt :action identity)) (:actions result))
          typing (by-action [:type-hole "initial"])
          stop (by-action :stop)]
      (is (= #{[:type-hole "initial"] :stop} (step/actions state) (set (keys by-action))))
      (is (= [:type-hole "initial"] (:selected result)))
      (is (contains-real? (:g typing) 2.088722583458065))
      (is (contains-real? (:g stop) 2.803360380906535))
      (is (contains-real? (:mass typing) 0.6714251324423679))
      (is (contains-real? (:mass stop) 0.3285748675576321))
      (is (= 0 (:f typing) (:f stop)))
      (is (= :valid (get-in result [:certificate :run])))
      (is (= {:valid? true :failures #{}} (step/check state result)))
      (is (= {:valid? false :failures #{:actions}}
             (step/check state (update-in result [:actions 0 :g :lo] inc))))
      (is (false? (:valid? (step/check state (update-in result [:trial :step 0 :G 0] inc))))))))

(deftest model
  ;; LifecycleTurnModel.likelihood, transition and initial, LifecycleFirstStep.channel.
  (let [state (start/start (first fixture/fixtures))
        model (step/first-step state)]
    ;; LifecycleHoleChoice.pref in nil, pass, mismatch order.
    (is (= [2/33 2/33 1/33 1/33 8/33 8/33 4/33 4/33 1/33 1/33 1/66 1/66]
           (first (:C model))))
    (is (= [0 1/2 0 1/2] (:D model)))
    (is (= [[0 0 0 0 9/10 0 0 0 1/10 0 0 0]
            [1 0 0 0 0 0 0 0 0 0 0 0]
            [0 0 0 0 1/10 0 0 0 9/10 0 0 0]
            [1 0 0 0 0 0 0 0 0 0 0 0]] (:A model)))
    (is (= 1 (step/transition :hand-over [:fails :not-probed] [:fails :probed])))
    (is (= 0 (step/transition :hand-over [:fails :not-probed] [:holds :probed])))
    (is (= :return-to-operator (step/channel :stop)))
    (is (= :attempt (step/channel :hand-over) (step/channel [:type-hole "initial"])))
    (is (= 1 (:horizon model) (:beta-prior model)))
    (is (= 1/2 (step/initial 1/2 [:holds :not-probed])))
    (is (= 0 (step/initial 1/2 [:holds :probed])))
    (is (= (:D model) (:D (step/first-step (assoc-in state [:rows 0 :belief] 1/3)))))))

(deftest judging
  ;; LifecycleFirstStep.exampleValid, judged, strict, typed_then and rejected_then.
  (doseq [input fixture/fixtures
          [observation posterior typing actions]
          [[adequate 9/10 {:kind :typed :statement "proposal"} #{:hand-over :stop}]
           [inadequate 1/10 {:kind :untyped} #{[:type-hole "initial"] :stop}]]]
    (let [before (start/start input)
          result (step/record input before observation)
          after (:state result)
          crumb (first (:breadcrumbs result))
          saved (edn/read-string (pr-str result))]
      (is (= 1 (count (:breadcrumbs result))))
      (is (= {:before (get-in before [:rows 0 :hole]) :observation observation
              :prior-adequate 1/2 :posterior-adequate posterior :threshold {:owner "joe" :value 4/5}
              :after (assoc (get-in before [:rows 0 :hole]) :typing typing)}
             crumb))
      (is (= 1/2 (get-in after [:rows 0 :belief])))
      (is (= actions (step/actions after)))
      (is (= [:partial #{"initial"}] (start/report after #{})))
      (when (= :inadequate (:verdict observation)) (is (= before after)))
      (is (= result saved))
      (is (= {:state after :source-changed? false} (start/initial (:state saved) input))))))

(deftest invalid-judgments
  ;; LifecycleHole.TypingBreadcrumb.Valid, TypingObservation.ValidFor and JudgeIndependent.
  (let [input (first fixture/fixtures)
        state (start/start input)]
    (doseq [bad [(dissoc adequate :pattern) (assoc adequate :pattern nil)
                 (assoc adequate :pattern ["proposal"]) (assoc adequate :pattern ["proposal" 1])]]
      (is (= {:refusal :invalid-pattern} (step/record input state bad))))
    (doseq [[key value error] [[:judge "author" :independent-judge-required]
                               [:evidence :author-assertion :independent-judge-required]
                               [:hole-id "another" :wrong-hole]
                               [:value :recorded-mismatch :verdict-mismatch]
                               [:instrument (assoc (get-in adequate [:evidence :instrument])
                                                   :revision "other") :wrong-instrument]]]
      (is (= {:refusal error} (step/record input state (assoc-in adequate [:evidence key] value)))))
    (is (= {:refusal :not-fresh-start}
           (step/record input (assoc-in state [:rows 0 :belief] 1/3) adequate)))))

(deftest other-rows
  ;; LifecycleFirstStep.actions and LifecycleHoleWork.CanWork.
  (let [state (start/start (first fixture/fixtures))
        typed (assoc-in state [:rows 0 :hole :typing] {:kind :typed :statement "claim"})]
    (is (= #{:stop :hand-over} (step/actions typed)))
    (is (= #{:stop} (step/actions (assoc-in state [:rows 0 :scope] :set-aside))))
    (is (= #{:stop} (step/actions (assoc-in state [:rows 0 :hole :resolver] {:kind :operator}))))
    (is (= #{:stop} (step/actions (assoc-in state [:rows 0 :hole :typing] {:kind :filled}))))
    ;; CanWork does not read needs, so a row naming an unfilled row is typeable.
    (is (= #{:stop [:type-hole "initial"] [:type-hole "second"]}
           (step/actions (-> state
                             (update :rows conj (assoc-in (first (:rows state)) [:hole :id] "second"))
                             (assoc-in [:rows 0 :needs] ["second"])))))
    (is (= #{:stop [:type-hole "initial"] [:type-hole "second"]}
           (step/actions (update state :rows conj (assoc-in (first (:rows state)) [:hole :id] "second")))))))

(deftest typing-evidence-rejects-a-cost-label
  (let [input (first fixture/fixtures)
        before (start/start input)]
    (doseq [level [:low :medium :high :over-budget nil]]
      (let [labelled (assoc-in adequate [:evidence :cost] level)]
        (is (= {:refusal :observation-cost-label} (step/record input before labelled)))
        (is (= (step/record input before adequate)
               (step/record input before (update labelled :evidence dissoc :cost))))))))
