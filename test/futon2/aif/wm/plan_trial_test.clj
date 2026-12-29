(ns futon2.aif.wm.plan-trial-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.free-energy :as free]
            [futon2.aif.generic.model :as generic]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.plan-generated-end :as generated]
            [futon2.aif.wm.plan-observation :as observation]
            [futon2.aif.wm.plan-situated-model :as situated]
            [futon2.aif.wm.plan-trial :as plan]))

(def square {:needs #{} :yields #{:unit} :spoiled-by #{} :in-effect 1})
(def inputs {:facts #{:unit} :squares {:unit square} :sigma0 #{}
             :capacity 96 :settings settings/settings})
(def pi [[:add-square :unit] [:hand-over]])
(def rho [[:hand-over] [:hand-over]])

(deftest scores-read-the-finish-column
  ;; SituatedFixtureSettlesUpper.x: restrict to the 32 states with positive
  ;; q0. The start and partial are fixed. Four finishes x eight hidden
  ;; assignments each have 1/32. A and B do not enter the zero-step F.
  (let [finishes [#{} #{true} #{false} #{true false}]
        states (vec (for [finish finishes hidden (range 8)]
                      {:start #{} :partial observation/partial-start
                       :finish finish :hidden hidden}))
        model {:states states :D (vec (repeat 32 1/32))}
        target #{true}
        likelihood (plan/point-message-likelihood states target 1/10)
        messages [(generic/received :soft likelihood)]
        q (belief/belief-under model [0] messages 0)
        f (free/step-free-energy 8 model [0] messages 0)
        log-evidence (real/ln-interval 16 13/40)]
    (is (= 13/40 (reduce + (map * likelihood (:D model)))))
    (doseq [finish finishes]
      (is (= (if (= target finish) 10/13 1/13)
             (reduce + (map (fn [s mass] (if (= finish (:finish s)) mass 0)) states q)))))
    (is (<= (:lo f) (- (:hi log-evidence)) (- (:lo log-evidence)) (:hi f)))
    (is (= :invalid-finish (:reason (plan/point-message-likelihood states #{:other} 1/10))))))

(defn separation []
  ;; SituatedPlanSeparation.lean:28–46 fixes deterministic readers and
  ;; a point on the true fit bit. Production K47 uses uniform hidden bits.
  (let [{:keys [facts squares sigma0 capacity]} inputs
        reader {:fits 1 :does-not 0 :could-not-say 0}
        model (situated/model {:facts facts :squares squares :sigma0 sigma0
                               :capacity capacity :readers {:fit reader :review reader}
                               :q #(generated/end-row squares %1 %2 1)})
        initial {:start #{} :finish #{} :partial observation/partial-start
                 :hidden {:unit true}}
        point (mapv #(if (= % initial) 1 0) (:states model))]
    (#'plan/start-trial (assoc model :D point) facts squares sigma0 (:plan settings/settings) [#{}])))

(defn wanted-mass [choice policy]
  (let [{:keys [menu policies model beliefs]} (:trial choice)
        i (.indexOf menu policy)
        pred (belief/predicted-outcomes (assoc model :D (beliefs i)) (policies i) 2)]
    (reduce + (map (fn [outcome mass]
                     (if (contains? (first (:snapshot outcome)) :unit) mass 0))
                   (:outcomes model) pred))))

(deftest preference-uses-the-full-product
  (let [started (separation)
        c (first (get-in started [:model :C]))]
    (is (= :ok (:status started)))
    (is (= 384 (count c)))
    (is (= #{1/576 1/288} (set c)))))

(deftest separation-and-ranking
  (let [started (separation)
        choice (plan/plan-choice started)
        flat (vec (repeat 384 1/384))
        constant (plan/plan-choice (assoc-in started [:model :C] [flat flat flat]))]
    (is (= [:selected :stopped-by-test 0] ((juxt :status :phase :stop) choice)))
    (is (= [0] (:test-values choice)))
    (is (= [1/2 0] (mapv #(wanted-mass choice %) [pi rho])))
    (is (= {:squares #{:unit} :joinings #{}} (get-in choice [:built pi])))
    (is (= {:squares #{} :joinings #{}} (get-in choice [:built rho])))
    (is (= [0 1/4 0 1/4] (get-in started [:model :E :weights])))
    (doseq [result [choice constant]]
      (is (< (get-in result [:G pi :hi]) (get-in result [:G rho :lo])))
      (is (< (get-in result [:G [[:add-square :unit] [:add-square :unit]] :hi])
             (get-in result [:G rho :lo])))
      (is (every? #(= 0 (:lo %) (:hi %)) (vals (:F result))))
      (is (= 0 (get-in result [:posterior [[:add-square :unit] [:add-square :unit]] :hi])))
      (is (= 0 (get-in result [:posterior [[:hand-over] [:add-square :unit]] :hi]))))))

(deftest uniform-hidden-needs-another-reading
  (let [choice (plan/plan-choice (plan/plan-trial (assoc-in inputs [:settings :plan :plan-fuel] 1)))]
    (is (= :plan-fuel-exhausted (:reason choice)))
    (is (= [1/2] (get-in choice [:trial :test-values])))
    (is (= :active (get-in choice [:trial :phase])))))

(deftest cascade-needs-and-connection
  (let [squares {:a (assoc square :yields #{:x})
                 :b (assoc square :needs #{:x} :yields #{:y})
                 :c (assoc square :yields #{:z})
                 :cycle (assoc square :needs #{:y} :yields #{:x})}
        good? #(#'plan/good? squares #{} % #{})]
    (is (good? #{:a :b}))
    (is (not (good? #{:b})))
    (is (not (good? #{:a :c})))
    (is (not (good? #{:a :cycle})))
    (is (not (good? #{:b :cycle})))
    (is (not (#'plan/good? squares #{} #{} #{:joining})))))

(deftest collapse-stays-uncertain
  ;; K50's collapse with two uninformative messages. The second state
  ;; is certain but the first remains a fair split.
  (let [started (plan/plan-trial (assoc inputs :finishes [#{} #{}]))
        model (assoc (:model started)
                     :states [{:finish #{}} {:finish #{}}]
                     :observations [:a :b] :actions [[:hand-over]]
                     :A [[1 0] [0 1]] :B [[[1 0] [1 0]]] :D [1/2 1/2]
                     :C (vec (repeat 3 [1/2 1/2])) :novelty [[0 0] [0 0]]
                     :E {:policies [[0 0]] :weights [1]} :policy-order [[0 0]])
        result (plan/plan-choice (assoc started :model model :menu [rho]
                                        :policies [[0 0]] :beliefs [[1/2 1/2]]))]
    (is (= :plan-fuel-exhausted (:reason result)))
    (is (= [1/2 1/2] (get-in result [:trial :test-values])))
    (is (= :active (get-in result [:trial :phase])))))

(deftest refusals-and-empty-catalogue
  (is (= {:status :refused :reason :state-space-too-large :states 96 :outcomes 384}
         (plan/plan-trial (assoc inputs :capacity 95))))
  (is (= :invalid-plan-settings
         (:reason (plan/plan-trial (assoc-in inputs [:settings :plan :stop-bound] 0)))))
  (let [refusal {:status :refused :reason :want-unstated :rows ["A2"]}]
    (is (= refusal (plan/plan-trial (assoc inputs :facts refusal)))))
  (let [choice (plan/plan-choice (plan/plan-trial (assoc inputs :squares {})))]
    (is (= :selected (:status choice)))
    (is (= [rho] (keys (:G choice))))
    (is (= 0 (:stop choice)))))

(deftest belief-reads-the-kept-state
  (let [started (separation)
        before (plan/plan-belief started)
        advanced (:state (plan/score-step started))
        after (plan/plan-belief advanced)
        posterior (get-in advanced [:posterior-enclosure :posterior])]
    (is (= 0 (:t before)))
    (is (nil? (:posterior before)))
    (is (= 1 (:t after)))
    (is (= (set (:menu started)) (set (keys (:beliefs after))) (set (keys (:posterior after)))))
    (doseq [[policy masses bounds] (map vector (:menu advanced) (:beliefs advanced) posterior)]
      (is (= masses (mapv #(get-in after [:beliefs policy %] 0) (get-in advanced [:model :states]))))
      (is (identical? bounds (get-in after [:posterior policy]))))
    (is (nil? (get-in (plan/plan-belief (assoc-in advanced [:beliefs 0] nil))
                      [:beliefs (first (:menu advanced))])))))
