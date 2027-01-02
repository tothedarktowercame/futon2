(ns futon2.aif.wm.plan-typing-choice-test
  (:require [clojure.edn :as edn]
            [clojure.set :as set]
            [clojure.test :refer [deftest is]]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as ex]
            [futon2.aif.wm.lifecycle-first-fit-test :as fixture]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.plan-observation :as observation]
            [futon2.aif.wm.plan-preference :as preference]
            [futon2.aif.wm.plan-situated-model :as situated]
            [futon2.aif.wm.plan-typing-choice :as choice]))

;; SituatedTypingChoice.Example.trial, wanted and LifecycleFirstFit.Example.two.
(def input {:mission fixture/two :text fixture/text :trail [] :catalogue fixture/catalogue
            :wanted #{0 1} :prior choice/settled :reader choice/reader})
(def single (assoc input :catalogue [fixture/pattern]))
(def hand [[:hand-over] [:hand-over]])
(defn add [i] [[:add-square i] [:hand-over]])

(defn- encloses? [{:keys [lo hi]} expected]
  (and (<= (double lo) expected (double hi)) (< (double (- hi lo)) 1e-9)))

(defn- by-plan [result]
  (into {} (map (juxt :plan identity)) (:plans result)))

(deftest scores
  ;; Example.price, scores, strict, handAllowed and exampleWins.
  ;; 2 log 147456 and 2 log 147456 - log 2 - .9 log .9 - .1 log .1.
  ;; The masses are the authors' calculation, not Lean theorems.
  (let [result (choice/choose-two input)
        plans (by-plan result)
        allowed (filter :allowable? (:plans result))]
    (is (= [232 41 16] [(:states result) (:outcomes result) (count plans)]))
    (is (= 1/147456 (:price result)))
    (is (= 41/147456 (:retained-mass result)))
    (is (= #{hand (add 0) (add 1) (add 2)} (set (map :plan allowed))))
    (is (= #{[:add-square 0] [:add-square 1] [:add-square 2]} (:selected result)))
    (is (encloses? (:full-g (plans hand)) 23.802570210350908))
    (is (encloses? (:mass (plans hand)) 0.18744829589619033))
    (doseq [i (range 3)]
      (let [typing (plans (add i))]
        (is (encloses? (:full-g typing) 23.434506003182413))
        (is (encloses? (:mass typing) 0.2708505680346032))
        (is (= (:full-g (plans (add 0))) (:full-g typing)))
        (is (< (get-in typing [:full-g :hi]) (get-in plans [hand :full-g :lo])))))
    (is (every? #(= {:lo 0 :hi 0} (:mass %)) (remove :allowable? (:plans result))))
    (is (= :valid (get-in result [:certificate :run])))
    (is (= 0 (get-in result [:record :stop])))
    (is (= :selected-tied (get-in result [:record :step 0 :engine-action :status])))))

(deftest one-pattern
  ;; Example.strict for the uniform fit prior. Author-calculated masses.
  (doseq [[prior states] [[choice/settled 12] [choice/uniform 24]]]
    (let [result (choice/choose-two (assoc single :prior prior))
          plans (by-plan result)]
      (is (= states (:states result)))
      (is (= [:add-square 0] (:selected result)))
      (is (encloses? (:mass (plans (add 0))) 0.5909911399551355))
      (is (encloses? (:mass (plans hand)) 0.40900886004486453))
      (is (< (get-in plans [(add 0) :full-g :hi]) (get-in plans [hand :full-g :lo])))
      (is (= :valid (get-in result [:certificate :run]))))))

(deftest kept-preference
  ;; ClosedTrialScores.hard. The kept preference is canonical, with
  ;; the same value at every outcome of the retained alphabet.
  (let [model (choice/model single :kept 2)]
    (is (= 7/18432 (:retained-mass model)))
    (is (= (vec (repeat 7 1/7)) (first (:C model))))
    (is (= 1 (reduce + (first (:C model)))))))

(deftest product-and-restriction
  ;; channelValues, likelihood, preference and ClosedTrialScores.hard.
  ;; A one-fact case has 2 starts, 12 partials, 4 x 4 verdicts, 3 adequacy
  ;; values. Half the starts triple their weight. Eight outcomes survive.
  (let [entry (assoc fixture/pattern :square {:if #{} :however #{0} :because #{} :then #{0}}
                     :cite {0 {:start-byte 0 :end-byte 11}})
        case (assoc single :mission (assoc fixture/mission :want-of {"initial" #{0}})
                    :wanted #{0} :catalogue [entry])
        full (choice/model case :full)
        kept (choice/model case)
        shift (real/scale-interval 3 (real/ln-interval 12 1152/5))]
    (is (= [1152 8] (mapv (comp count :observations) [full kept])))
    (is (= 5/1152 (:retained-mass kept)))
    (is (= {1/10 7 3/10 1} (frequencies (first (:C kept)))))
    (let [prices (zipmap (:observations full) (first (:C full)))]
      (is (= (mapv prices (:observations kept))
             (mapv #(* (:retained-mass kept) %) (first (:C kept))))))
    (is (= #{1/2304 1/768} (set (first (:C full)))))
    (is (= #{[1] [1/10 9/10]} (set (map #(vec (sort (filter pos? %))) (:A kept)))))
    (doseq [policy (get-in kept [:E :policies])]
      (let [g-full (efe/horizon-efe 12 full policy 0)
            g-kept (efe/horizon-efe 12 kept policy 0)
            shifted (real/add-interval g-kept shift)]
        (is (<= (:lo shifted) (:hi g-full)))
        (is (<= (:lo g-full) (:hi shifted)))
        (is (< (double (- (:hi shifted) (:lo shifted))) 1e-9))))))

(deftest good-and-masked
  ;; LifecycleFirstFit.good, noPair, allowable and handAllowed. Indices
  ;; 0 and 2 have different rows but the same THEN. Indices 0 and 1
  ;; have the same row. Partial overlap alone is permitted.
  (let [eligible (get (choice/model input) :eligibility)
        overlap (assoc-in fixture/catalogue [2 :square :then] #{1 2})]
    (is (false? (choice/good? fixture/catalogue eligible #{0 2} #{})))
    (is (false? (choice/good? fixture/catalogue eligible #{0 1} #{})))
    (is (choice/good? overlap eligible #{0 2} #{})))
  (doseq [case [(assoc single :mission fixture/typed-two)
                (assoc single :trail [fixture/refused])]]
    (let [result (choice/choose-two case)]
      (is (= [:hand-over] (:selected result)))
      (is (= [hand] (mapv :plan (filter :allowable? (:plans result)))))
      (is (= {:lo 1 :hi 1} (:mass ((by-plan result) hand))))
      (is (= :valid (get-in result [:certificate :run]))))))

(deftest certificate
  (let [result (choice/choose single)
        record (:record result)]
    (is (choice/check single 3 result))
    (is (= :valid (:run (engine/check-record record))))
    (doseq [edited [(update-in record [:step 0 :G 1] inc)
                    (assoc-in record [:step 0 :C 0 0] 1)]]
      (is (not= :valid (:run (engine/check-record edited))))
      (is (false? (choice/check single 3 (assoc result :record edited)))))
    ;; Malformed stored records differ from the recomputed one, so check
    ;; refuses them before the engine's checker reads their fields.
    (doseq [malformed [nil {} {:delta 0 :delta-l 0} {:delta 0 :delta-l 0 :stop 0 :step []}
                       (dissoc record :stop)]]
      (is (false? (choice/check single 3 (assoc result :record malformed)))))))

;; Forecast.whole, cat, hand and add. The other row still owes #{1}.
(def forecast-input
  (assoc input :catalogue [(assoc-in fixture/pattern [:square :then] #{0 1}) fixture/alt]))
(def hand3 [[:hand-over] [:hand-over] [:hand-over]])
(defn add3 [i] [[:add-square i] [:hand-over] [:hand-over]])

(deftest passing-and-adequate
  ;; Forecast.passing, adequateValue, chance and fresh.
  (doseq [[prior expected] [[0 1/10] [1/2 1/2] [1 9/10]]]
    (is (= expected (choice/pass prior) (choice/adequate prior))))
  (is (= 1/4 (choice/chance 1 1/2 1/2)))
  (is (= 9/40 (choice/chance 1/2 1/2 1)))
  (let [changed (assoc-in forecast-input [:mission :rows 0 :belief] 3/4)
        missing (update-in forecast-input [:mission :rows 0] dissoc :belief)
        reader (assoc choice/reader :fit (fn [_ bit] (if bit {:fits 1} {:does-not 1})))
        mixed (assoc changed :prior choice/uniform :reader reader)]
    (is (= {0 7/20 1 7/20} (:chances (choice/model changed))))
    (is (= {0 1/4 1 1/4} (:chances (choice/model missing))))
    (is (= {0 7/40 1 7/40} (:chances (choice/model mixed))))))

(deftest slot-and-timing
  ;; Forecast.noSlot, slot, mix, timing, atThree, outcomeThree and ambiguityThree.
  (let [squares (zipmap [0 1] (:catalogue forecast-input))
        built (observation/step [:add-square 0] observation/partial-start)
        handed (observation/step [:hand-over] built)
        done (observation/step [:hand-over] handed)
        predict #(choice/example-forecast squares {0 1/4 1 1/4} % #{2})]
    (doseq [p [observation/partial-start built done (assoc handed :squares #{})
               (assoc handed :squares #{0 1})]]
      (is (= {#{2} 1} (predict p))))
    (is (= {#{2} 3/4 #{0 1 2} 1/4} (predict handed)))
    (is (= {#{0 1} 1} (choice/mix 1/4 #{0 1} #{0})))
    (let [model (choice/model forecast-input)
          policy [0 2 2]
          visible (fn [n]
                    (into {} (for [[[obs verdict] p]
                                   (map vector (:observations model)
                                        (belief/predicted-outcomes model policy n))
                                   :when (pos? p)]
                               [[(:snapshot obs) (:fit obs) (:review obs) verdict] p])))]
      (is (= {[[#{} built] :fits nil :adequate] 1/2
              [[#{} built] :fits nil :inadequate] 1/2} (visible 1)))
      (is (= {[[#{} handed] nil :fits nil] 1} (visible 2)))
      (is (= {[[#{} done] nil nil nil] 3/4
              [[#{0 1} done] nil nil nil] 1/4} (visible 3)))
      (is (= 0 (:lo (efe/step-ambiguity 12 model policy 3))))
      (is (= 0 (:hi (efe/step-ambiguity 12 model policy 3)))))))

(deftest forecast-scores
  ;; Forecast.price3, scores and strict. Third-step risk is proved in
  ;; riskThree. The first two terms, hand total and posterior are calculations.
  ;; Hand = 3 log Z. Add = hand + H(.9) - log 2 - H(q) - q log grade,
  ;; H(p) = -p log p - (1-p) log(1-p). Z = 3 × 36 × 16 × 2 × 4².
  ;; Masses normalize exp(-G) over the three allowed plans.
  (let [result (choice/choose forecast-input)
        plans (by-plan result)
        allowed (filter :allowable? (:plans result))
        full (choice/model forecast-input :full)
        kept (choice/model forecast-input)
        prices (zipmap (:observations full) (first (:C full)))
        difference (real/scale-interval 1/4 (real/ln-interval 12 9))]
    (is (= [3 68 19 27] [(:horizon result) (:states result) (:outcomes result) (count plans)]))
    (is (= #{hand3 (add3 0) (add3 1)} (set (map :plan allowed))))
    (is (= 1/55296 (:price result)))
    (is (= 1/2048 (:retained-mass result)))
    (is (= {1/55296 3456 1/18432 6912 1/6144 3456} (frequencies (first (:C full)))))
    (is (= {1/27 18 1/3 1} (frequencies (first (:C kept)))))
    (is (= (mapv prices (:observations kept)) (mapv #(* 1/2048 %) (first (:C kept)))))
    (is (= [:add-square 0] (:selected result)))
    (is (= :valid (get-in result [:certificate :run])))
    (doseq [[plan g mass] [[hand3 32.76136755649118 0.12614836527220852]
                           [(add3 0) 31.281662060369815 0.5539997372788595]
                           [(add3 1) 31.83096820470387 0.3198518974489319]]]
      (is (encloses? (:full-g (plans plan)) g))
      (is (encloses? (:mass (plans plan)) mass)))
    (let [a (:full-g (plans (add3 0))) b (:full-g (plans (add3 1)))
          gap (real/add-interval b (real/negate-interval a))]
      (is (< (:hi a) (:lo b)))
      (is (<= (:lo gap) (:lo difference) (:hi difference) (:hi gap))))
    (let [uniform (by-plan (choice/choose (assoc forecast-input :prior choice/uniform)))]
      (doseq [plan [hand3 (add3 0) (add3 1)]]
        (is (= (:full-g (plans plan)) (:full-g (uniform plan))))
        (let [a (:mass (plans plan)) b (:mass (uniform plan))]
          (is (<= (:lo a) (:hi b)))
          (is (<= (:lo b) (:hi a))))))))

(deftest certain-failure
  ;; Forecast.zeroFinish and failComparison. The control sets the end
  ;; probability to zero, leaving the adequacy channel unchanged.
  (let [zero (with-redefs [choice/chance (constantly 0)] (choice/choose forecast-input))
        plans (by-plan zero)
        two (by-plan (choice/choose-two forecast-input))
        gap (fn [p a b] (real/add-interval (:full-g (p a))
                                            (real/negate-interval (:full-g (p b)))))]
    (is (= #{[:add-square 0] [:add-square 1]} (:selected zero)))
    (is (= (:full-g (plans (add3 0))) (:full-g (plans (add3 1)))))
    (is (encloses? (:mass (plans hand3)) 0.2570780249954115))
    (doseq [i [0 1]]
      (is (encloses? (:full-g (plans (add3 i))) 32.39330334932268))
      (is (encloses? (:mass (plans (add3 i))) 0.3714609875022943))
      (let [g2 (gap two (add i) hand) g3 (gap plans (add3 i) hand3)]
        (is (<= (:lo g2) (:hi g3)))
        (is (<= (:lo g3) (:hi g2)))))))

(deftest part-better
  ;; Forecast.partBetter, q = 1/4. The same formula with grade 3.
  (let [partial-input (assoc-in forecast-input [:catalogue 0 :square :then] #{0})
        result (choice/choose partial-input)
        partial (:full-g ((by-plan result) (add3 0)))
        unwanted (:full-g ((by-plan result) (add3 1)))]
    (is (encloses? partial 31.55631513253684))
    (is (< 31.281662060369815 (double (:lo partial))))
    (is (< (:hi partial) (:lo unwanted)))
    (is (= [:add-square 0] (:selected result)))))

(deftest forecast-ties
  ;; Forecast.tie: equal missing counts and both starts change.
  (doseq [[a b] [[#{0} #{1}] [#{0 1} #{0 1 2}]]]
    ;; One row owes both facts so neither singleton duplicates another goal.
    (let [case (assoc forecast-input
                      :mission (assoc fixture/mission :want-of {"initial" #{0 1}})
                      :catalogue [(assoc-in fixture/pattern [:square :then] a)
                                  (assoc-in fixture/alt [:square :then] b)])
          result (choice/choose case)
          plans (by-plan result)]
      (is (every? :allowable? (map plans [(add3 0) (add3 1)])))
      (is (= #{[:add-square 0] [:add-square 1]} (:selected result)))
      (is (= (:full-g (plans (add3 0))) (:full-g (plans (add3 1)))))
      (is (= :selected-tied (get-in result [:record :step 0 :engine-action :status])))))
  (is (= [3 1 9 9] (mapv #(preference/plan-preference #{0 1} {:snapshot [% nil]})
                           [#{0} #{2} #{0 1} #{0 1 2}]))))

(deftest one-row-foreign-goals
  ;; Forecast.tie. Both yields miss the original goal and change the
  ;; start. Use the forecast-scores formula with Z = 3 × 36 × 16 × 2² × 4
  ;; and grade 1 for both.
  (let [case (assoc forecast-input :mission (assoc fixture/mission :want-of {"initial" #{0}})
                    :wanted #{0} :catalogue [(assoc-in fixture/pattern [:square :then] #{1}) fixture/alt])
        result (choice/choose case)
        plans (by-plan result)]
    (is (= #{[:add-square 0] [:add-square 1]} (:selected result)))
    (is (encloses? (:full-g (plans hand3)) 30.681926014811346))
    (is (encloses? (:mass (plans hand3)) 0.16471634061095))
    (doseq [i [0 1]]
      (is (encloses? (:full-g (plans (add3 i))) 29.75152666302404))
      (is (encloses? (:mass (plans (add3 i))) 0.41764182969452)))))

;; SituatedMissionTrial.Example.view and saved. Q is supplied explicitly.
(def view {:text fixture/text :text-hash (:content-sha256 fixture/reading)
           :library (mapv ex/listing [["press" "press-v1"] ["press-alt" "press-v1"] ["other-press" "press-v1"]])})

(defn fitted-note [pattern]
  [:fitted (click/note (dissoc pattern :statement :verdict) (:statement pattern)) :fits])

(def saved {:mission (assoc-in fixture/two [:rows 1 :hole :resolver] {:kind :operator})
            :trail (mapv fitted-note (:catalogue forecast-input))})
(def prediction (partial choice/example-forecast (zipmap [0 1] (:catalogue forecast-input)) {0 1/4 1 1/4}))

(deftest uncertain
  ;; Forecast.uncertain. Use the same alphabet and grade 9, varying only Q.
  ;; G(1) - G(9/10) = H(9/10) - log 9 / 10 = log (10/9).
  (let [case (assoc forecast-input :catalogue [(first (:catalogue forecast-input))])
        score (fn [q]
                (with-redefs [choice/chance (constantly q)]
                  (:full-g ((by-plan (choice/choose case)) (add3 0)))))
        uncertain (score 9/10)
        certain (score 1)]
    (is (< (:hi uncertain) (:lo certain)))))

(deftest alphabet-prices
  ;; Forecast.price3: enumerate the full product independently of full-price.
  (doseq [wanted [#{} #{0} #{0 1} #{0 1 2}]]
    (let [case (assoc single :wanted wanted)
          full (choice/model case :full)
          kept (choice/model case)
          prices (preference/canonical-plan wanted (map first (:observations full)))
          expected (fn [[outcome _]] (/ (prices outcome) 3))]
      (is (= (mapv expected (:observations full)) (first (:C full))))
      (is (= (mapv expected (:observations kept))
             (mapv #(* (:retained-mass kept) %) (first (:C kept)))))))
  (with-redefs [settings/settings (assoc-in settings/settings [:plan-preference :base] 5/2)]
    ;; 3 × 12 × 16 × 2 × (1 + 5/2)²
    (is (= 1/14112 (:price (choice/model single)))))
  (with-redefs [settings/settings (assoc-in settings/settings [:plan-preference :base] 1)]
    (is (= {:refusal :invalid-plan-weights} (choice/choose single)))))

(defn- unchanged [_ start] {start 1})

(defn- supported [model]
  (mapv first (filter #(pos? (second %)) (map vector (:plans model) (get-in model [:E :weights])))))

(defn- rollout-readings [model]
  ;; SituatedSmallState.rows. Include the initial law and every depth
  ;; for each retained policy. Absent rows have mass 0.
  (into {} (for [[policy weight] (map vector (get-in model [:E :policies])
                                       (get-in model [:E :weights]))
                 :when (pos? weight)
                 n (range (inc (:horizon model)))
                 :let [law (belief/rollout-state model policy n)]]
             [[policy n]
              [(belief/predicted-outcomes model law)
               (reduce (fn [m [row mass]]
                         (if (zero? mass) m (update m row (fnil + 0) mass)))
                       {} (map vector (:A model) law))]])))

(defn- positive-rows [model row]
  (into {} (filter (comp pos? val)) (zipmap (:observations model) row)))

(defn- named-readings [model]
  (into {} (for [[key [forecast likelihoods]] (rollout-readings model)]
             [key [(positive-rows model forecast)
                   (into {} (map (fn [[row mass]] [(positive-rows model row) mass])) likelihoods)]])))

(defn- overlaps? [a b]
  (<= (max (:lo a) (:lo b)) (min (:hi a) (:hi b))))

(defn compare-support [full short]
  ;; SituatedAllowedRecord.bothMass and bothTiesEq. Compare by observation
  ;; name: the state and outcome dimensions can both change.
  (let [old (#'choice/decide full)
        new (#'choice/decide short)
        old-steps (get-in old [:record :step 0])
        new-steps (get-in new [:record :step 0])
        old-index (zipmap (:plans full) (range))]
    (is (= :valid (get-in old [:certificate :run]) (get-in new [:certificate :run])))
    (is (= (:selected old) (:selected new)))
    (is (= (set (supported full)) (set (:plans short))))
    (is (= (named-readings full) (named-readings short)))
    (is (every? #(= {:lo 0 :hi 0} (:mass %)) (remove :allowable? (:plans old))))
    (doseq [[i plan] (map-indexed vector (:plans short))]
      (let [j (old-index plan)
            a (get-in old [:plans j])
            b (get-in new [:plans i])]
        (is (= (select-keys a [:plan :allowable?]) (select-keys b [:plan :allowable?])))
        (is (overlaps? (:full-g a) (:full-g b)))
        ;; Retaining the supported columns in their original order
        ;; preserves even the posterior's exponential reference point.
        (is (overlaps? (:mass a) (:mass b)))
        (is (= (get-in old-steps [:F j]) (get-in new-steps [:F i])))))))

(defn- compare-models [full small]
  (doseq [k [:actions :price :horizon :beta-prior]]
    (is (= (k full) (k small)) (str k)))
  (let [prices (fn [model] (zipmap (:observations model)
                                  (map #(* (:retained-mass model) %) (first (:C model)))))]
    (is (= (prices small) (select-keys (prices full) (:observations small))))
    (is (= (:retained-mass small) (reduce + (vals (prices small))))))
  (is (= (set (supported full)) (set (:plans small))))
  (is (= (named-readings full) (named-readings small)))
  (is (= 1 (reduce + (:D small))))
  (is (every? #(= 1 (reduce + %)) (concat (:A small) (mapcat identity (:B small)) (:C small))))
  (is (every? #(= #{:start :finish :partial :adequacy} (set (keys %))) (:states small)))
  (doseq [[visible states] (group-by #(dissoc % :adequacy) (:states small))]
    (is (= (if (nil? (get-in visible [:partial :last])) [false] [false true])
           (mapv :adequacy states)))))

(deftest saved-trial-agrees
  ;; Example.agrees with a supplied forecast. The example still has the
  ;; independent full hidden law. The mission uses the one-bit reduction.
  (let [model (choice/mission-model view saved prediction 3)
        example (choice/model (assoc forecast-input :prior choice/uniform))
        control (choice/model (assoc forecast-input :prior choice/uniform
                                    :catalogue [(first (:catalogue forecast-input))]))
        starting (filter #(pos? (second %)) (map vector (:states model) (:D model)))]
    (is (= #{0 1} (choice/wanted saved)))
    (is (= [272 19 27] (mapv count [(:states example) (:observations example) (:plans example)])))
    (is (= [9 8 2] (mapv count [(:states model) (:observations model) (:plans model)])))
    (compare-models control model)
    (is (= 1 (:beta-prior model)))
    (is (= {1 2} (frequencies (get-in model [:E :weights]))))
    (is (= #{hand3 (add3 0)} (set (supported model))))
    (is (= [[{:start #{} :finish #{} :partial observation/partial-start :adequacy false} 1]]
           starting))))

(deftest partial-start
  ;; Example.partialStart, startsAt, firstReading and turnZero.
  (let [partial (-> saved (assoc-in [:mission :stated] #{1}) (assoc :trail [(fitted-note (assoc-in fixture/alt [:square :then] #{0 2}))]))
        one view
        model (choice/mission-model one partial unchanged 3)
        result (choice/choose-mission one partial 3)]
    (is (= #{0 1} (choice/wanted partial)))
    (is (= [{:snapshot [#{1} {:squares #{} :joinings #{} :phase :building :last nil}]
             :fit nil :review nil} nil]
           (choice/initial partial) (first (:observations model))))
    (is (= [{:row fixture/row :failed #{}}] (:eligibility model)))
    (is (= 1 (reduce + (map * (:D model) (map first (:A model))))))
    (is (= [0 0] (mapv :value (get-in result [:record :step 0 :F]))))
    (is (= :valid (get-in result [:certificate :run])))
    (is (choice/check one partial 3 result))
    (is (false? (choice/check one partial 3 (assoc result :selected [:hand-over]))))
    (is (false? (choice/check one partial 3 (assoc-in result [:record :step 0 :F 0 :value] 1))))
    (is (false? (choice/check one partial 3 (assoc-in result [:plans 0 :full-g :lo] 0))))
    (is (false? (choice/check one partial 3 (assoc-in result [:record :step 0 :D 0] 0))))
    (is (false? (choice/check one (assoc-in partial [:mission :stated] #{0}) 3 result)))))

(deftest wants-and-held-facts
  ;; wants and startsAt. A filled set-aside row contributes to neither
  ;; finish nor wants. Q supplies a different next finish even at hand-over.
  (let [filled (assoc-in fixture/typed-row [:hole :typing :kind] :filled)
        reserved (assoc-in fixture/other [:hole :resolver] {:kind :operator})
        aside (-> filled (assoc :scope :set-aside) (assoc-in [:hole :id] "aside"))
        state {:mission (assoc fixture/two :rows [filled reserved aside]
                               :want-of {"initial" #{0} "other" #{1} "aside" #{2}})
               :trail []}
        q (fn [_ _] {#{1} 1})
        model (choice/mission-model (assoc view :text "") state q 2)
        positive (keep-indexed (fn [i p] (when (pos? p) i)) (:D model))]
    (is (= #{0 1} (choice/wanted state)))
    (is (= #{0} (first (get-in (choice/initial state) [0 :snapshot]))))
    (is (= [0] positive))
    (doseq [i positive]
      (is (= {:start #{0} :finish #{0} :partial observation/partial-start}
             (select-keys (get-in model [:states i]) [:start :finish :partial]))))
    (is (= #{1} (get-in model [:states 1 :finish])))
    (is (= 1 (get-in model [:B 0 0 1])))
    (is (= 1 (reduce + (map * (:D model) (map first (:A model))))))))

(deftest supported-squares
  ;; supported, square and handAllowed. The typed row has no typing entry.
  (let [typed (assoc-in fixture/typed-row [:hole :id] "typed")
        state {:mission (-> fixture/two (update :rows conj typed)
                            (assoc-in [:want-of "typed"] #{3})
                            (assoc-in [:want-of "initial"] #{2}))
               :trail (mapv fitted-note [fixture/pattern (assoc-in fixture/second-pattern [:square :then] #{0 1})
                                         (assoc fixture/alt :row-id "typed")])}
        model (choice/mission-model view state unchanged 3)
        allowed (supported model)]
    (is (= 5 (count (:plans model))))
    (is (= #{hand3 (add3 0) (add3 1)
             [[:add-square 0] [:add-square 1] [:hand-over]]
             [[:add-square 1] [:add-square 0] [:hand-over]]}
           (set allowed)))
    (is (= {1 5} (frequencies (get-in model [:E :weights]))))
    (is (= [{:row fixture/row :failed #{}} {:row fixture/other :failed #{}}] (:eligibility model)))))

(deftest only-hand-over
  ;; handOnly, emptyCatalogue, noOpenRow and firstReading. A rejected
  ;; click is not a typing judgment. The refusal remains the latest one.
  (let [one view
        rejected [:rejected [:fit-row "initial"] :wrong-action :nothing]
        writing [:none-fits {:row "initial" :text-hash "hash" :fitter "writer" :tension "new"}]]
    (doseq [[v s] [[(assoc view :text "") (assoc saved :trail [writing])]
                   [one (assoc saved :trail [[:typing fixture/refused #{} :inadequate #{} #{} ""] rejected writing])]
                   [one {:mission (assoc fixture/typed-two :stated #{1}) :trail []}]
                   [one (assoc-in saved [:mission :stated] #{0 1})]]]
      (let [result (choice/choose-mission v s 3)]
        (is (= [:hand-over] (:selected result)))
        (is (= [hand3] (mapv :plan (filter :allowable? (:plans result)))))
        (is (= {:lo 1 :hi 1} (:mass ((by-plan result) hand3))))
        (is (= :valid (get-in result [:certificate :run])))
        (is (every? zero? (map :value (get-in result [:record :step 0 :F]))))
        (is (choice/check v s 3 result))))))

(deftest mission-refusals
  ;; The trial control requires Q. Mission choice requires the horizon
  ;; witness ht. A malformed entry is an input error.
  (is (= {:refusal :missing-prediction} (choice/mission-model view saved nil 3)))
  (is (= {:refusal :invalid-horizon} (choice/mission-model view saved prediction 1)))
  (is (= {:refusal :invalid-horizon} (choice/choose-mission view saved 1)))
  (is (= {:refusal :unexpected-catalogue}
         (choice/choose-mission (assoc view :catalogue [fixture/pattern]) saved 3)))
  ;; EndPrediction is a law on the mission's facts for every build and start.
  (let [one view]
    (doseq [q [(fn [_ _] {#{:elsewhere} 1}) (fn [_ start] {start 1/2})
               (fn [_ start] {start 2 #{0 1} -1}) (constantly nil) (constantly {}) :no-law]]
      (is (= [:model :invalid-q] (:refusal (choice/mission-model one saved q 3)))))))

(def one-fit view)
(def handed (observation/step [:hand-over] observation/partial-start))
(defn mixed [b]
  (let [typed (-> fixture/other
                  (assoc-in [:hole :typing] {:kind :typed :statement "Jobs clash."})
                  (assoc :belief b))]
    {:mission (assoc fixture/two :rows [fixture/row typed]
                     :want-of {"initial" #{2} "other" #{1}})
     :trail [(fitted-note fixture/alt)]}))

(deftest offered-and-excluded
  ;; SituatedHandOver.offered, excluded and Example.offeredRow.
  (let [s (mixed 9/10)
        row (get-in s [:mission :rows 1])]
    (is (= #{"other"} (choice/attempts view s)))
    (is (= #{"other"} (choice/attempts view (update-in s [:mission :rows] conj row))))
    ;; LifecycleClick.waitingNeed: an absent row cannot supply the need.
    (is (= #{} (choice/attempts view (assoc-in s [:mission :rows 1 :needs] ["waiting"]))))
    (doseq [excluded [(assoc-in s [:mission :rows 1 :hole :typing :kind] :filled)
                      (assoc-in s [:mission :stated] #{1})
                      (assoc-in s [:mission :rows 1 :hole :resolver] {:kind :operator})
                      (assoc-in s [:mission :rows 1 :scope] :set-aside)
                      saved]]
      (is (= #{} (choice/attempts view excluded))))))

(deftest belief-matters
  ;; retryOut, halfIn, highIn, failed and failedHand. The direct rate
  ;; still exists for an excluded fill. Its goal never enters the law.
  (doseq [[belief p included] [[-1 1/10 false] [0 1/10 false] [1/10 9/50 false]
                               [4/25 57/250 false] [17/100 59/250 true]
                               [nil 1/2 true] [1/2 1/2 true] [9/10 41/50 true]
                               [1 9/10 true] [2 9/10 true]]]
    (let [s (mixed belief)]
      (is (= p (choice/rate s "other")))
      (is (= (if included #{"other"} #{}) (choice/attempts view s)))
      (is (= (if included {#{} (- 1 p) #{1} p} {#{} 1})
             (choice/predict one-fit s handed #{})))))
  (let [failed (assoc-in (mixed 1/10) [:mission :rows 0 :scope] :set-aside)]
    (is (= :stop (:selected (click/choose view failed))))
    (is (= {#{} 1} (choice/predict one-fit failed handed #{})))))

(deftest comparison-refusal
  ;; SituatedHandOver.comparison. The click's refusal must reach the plan
  ;; whether it comes from a prerequisite or the offered fill itself.
  (let [s (mixed 1/2)
        dependent (-> s
                      (assoc-in [:mission :rows 0 :hole :typing] {:kind :typed :statement "First"})
                      (assoc-in [:mission :rows 1 :needs] ["initial"]))]
    (with-redefs [click/beats (fn [_ id] {:refusal [:unseparated-attempt id]})]
      (doseq [[state id] [[s "other"] [dependent "initial"]]]
        (let [refused {:refusal [:unseparated-attempt id]}]
          (is (= refused (choice/mission-model one-fit state 3)))
          (is (= refused (choice/choose-mission one-fit state 3))))))))

(deftest once-per-forecast
  (let [calls (atom [])
        beats click/beats]
    (with-redefs [click/beats (fn [s id] (swap! calls conj id) (beats s id))]
      (let [model (choice/mission-model one-fit (mixed 9/10) 3)]
        (is (seq (:states model)))
        (is (= ["other"] @calls))))))

(defn retries [n]
  (let [s (mixed 1/10)
        other (get-in s [:mission :rows 1])
        ids (take (dec n) ["another" "third" "fourth"])
        goals (take (dec n) [#{0} #{3} #{4}])]
    (-> s
        (update-in [:mission :rows] into (map #(assoc-in other [:hole :id] %) ids))
        (update-in [:mission :want-of] into (map vector ids goals))
        (assoc :trail [[:fitted (click/note (dissoc fixture/alt :statement :verdict) "Separate jobs") :fits]]))))

(deftest two-retries
  ;; Example.twoRetries and V-LEAN-80 calculations. Four retries extend
  ;; the example. With Z = 4^(n+1) * 3 * 2 * 2 * 16 * 3, hand G = T log Z.
  ;; The gain is log 2 - H(1/10) + (T-2)(H(1/4) + log(3)/4).
  (let [v (assoc one-fit :library [(ex/listing ["press-alt" "press-v1"])])]
    (is (= [[:type-hole "initial" ["press-alt" "press-v1"]] [:attempt-fill "other"]
            [:attempt-fill "another"] :stop] (click/actions v (retries 2))))
    (doseq [[n h hand-g add-g hand-mass add-mass]
            [[2 3 31.544972 30.339920 0.230578 0.769422]
             [4 4 53.150318 51.108277 0.114859 0.885141]]]
      (let [s (retries n)
            result (choice/choose-mission v s h)
            plans (by-plan result)
            hand (plans (vec (repeat h [:hand-over])))
            add (plans (into [[:add-square 0]] (repeat (dec h) [:hand-over])))]
        (is (= #{} (choice/attempts v s)))
        (is (= {#{} 1} ((choice/forecast v s) handed #{})))
        (is (= [:add-square 0] (:selected result)))
        (is (= :valid (get-in result [:certificate :run])))
        (doseq [[plan g mass] [[hand hand-g hand-mass] [add add-g add-mass]]]
          (is (< (Math/abs (- g (double (get-in plan [:full-g :lo])))) 0.0000005))
          (is (< (Math/abs (- mass (double (get-in plan [:mass :lo])))) 0.0000005)))))))

(deftest products
  ;; total, nonnegative, unchanged, single, pairMass and pair.
  (let [both (assoc handed :squares #{0 1})
        one (assoc handed :squares #{0})
        q (choice/forecast view saved (:catalogue forecast-input))
        units (choice/units (:catalogue forecast-input) saved both #{})]
    (is (= 1/4 (choice/added)))
    (is (= #{0 1} (choice/yields (:catalogue forecast-input) 0)))
    (is (= #{[:square 0] [:square 1]} (set (keys units))))
    (is (= [9/16 3/16 3/16 1/16]
           (mapv #(choice/weight units %)
                 [#{} #{[:square 0]} #{[:square 1]} #{[:square 0] [:square 1]}])))
    (is (= {#{} 9/16 #{0 1} 3/16 #{2} 3/16 #{0 1 2} 1/16} (q both #{})))
    (is (= {#{0} 3/4 #{0 1} 1/4} (q one #{0})))
    (is (= {#{2} 3/4 #{0 1 2} 1/4} (q both #{2})))
    (is (= {#{0 1 2} 1} (q both #{0 1 2})))
    (doseq [s [saved (mixed 9/10) (mixed 1/10)]
            :let [q (choice/forecast view s)]
            phase [:building :just-handed :done]
            build [#{} #{0} #{1} #{0 1}]
            start [#{} #{1} #{2} #{0 1 2}]]
      (let [law (q (assoc handed :phase phase :squares build) start)]
        (is (= 1 (reduce + (vals law))))
        (is (every? #(and (rational? %) (<= 0 %)) (vals law)))
        (when (not= phase :just-handed)
          (is (= {start 1} law)))))))

(deftest hand-and-joint
  ;; Example.handMass and jointMass. Neither, old only, new only, both.
  (let [s (mixed 9/10)
        p (assoc handed :squares #{0})
        q (choice/forecast one-fit s)
        joint (q p #{})
        covered (choice/mass (choice/units [{:square {:then #{1}}}] s p #{"other"}) #{})]
    (is (= {#{} 9/50 #{1} 41/50} (q handed #{})))
    (is (= {#{} 27/200 #{1} 123/200 #{2} 9/200 #{1 2} 41/200} joint))
    (is (= {#{} 27/200 #{1} 173/200} covered))
    ;; rowCover. Only the old row supplies 1 in joint. In covered,
    ;; either unit can supply it, so the probability is strictly higher.
    (is (= 41/50 (+ (joint #{1}) (joint #{1 2}))))
    (is (< 41/50 (covered #{1})))
    (is (= joint (choice/predict one-fit (update-in s [:mission :rows] reverse) p #{})))))

(deftest order
  ;; SituatedHandOver.order. Two distinct attempted rows, with different
  ;; rates, have the same finish law in either row order.
  (let [s (assoc-in (mixed 9/10) [:mission :rows 0] fixture/typed-row)
        reversed (update-in s [:mission :rows] reverse)
        p (assoc handed :squares #{0})
        ;; Initial and square 0 both yield 2. At least one succeeds
        ;; with probability 1 - (1/2)(3/4) = 5/8.
        expected {#{} 27/400 #{1} 123/400 #{2} 45/400 #{1 2} 205/400}]
    (is (= #{"initial" "other"} (choice/attempts view s)))
    (is (= expected (choice/mass (choice/units [fixture/alt] s p (choice/attempts view s)) #{})
           (choice/mass (choice/units [fixture/alt] reversed p (choice/attempts view reversed)) #{})))))

(deftest supported-forecast-agrees
  ;; Example.agrees and SameG at turn zero, on the positive-weight plans.
  (let [q (choice/forecast view saved)
        result (choice/choose-mission view saved 3)
        example (choice/choose (assoc forecast-input :prior choice/uniform
                                     :catalogue [(first (:catalogue forecast-input))]))]
    (doseq [phase [:building :just-handed :done] build [#{} #{0}]
            start [#{} #{0} #{1} #{2} #{0 1} #{0 2} #{1 2} #{0 1 2}]]
      (let [p (assoc handed :phase phase :squares build)]
        (is (= (prediction p start) (q p start)))))
    (is (= [:add-square 0] (:selected example) (:selected result)))
    (doseq [plan [hand3 (add3 0)]]
      (let [expected (:full-g ((by-plan example) plan))
            actual (:full-g ((by-plan result) plan))]
        (is (<= (:lo actual) (:hi expected)))
        (is (<= (:lo expected) (:hi actual)))))))

(deftest mixed-scores
  ;; V-LEAN-75 calculations, not theorems. R(p) = H(p) + p log 3,
  ;; A = H(.9) - log 2, L = log 18432. Hand = T L - (T-1) R(41/50).
  ;; Add = T L + A - (T-2) (R(41/50) + R(1/4)). Normalize exp(-G).
  (let [s (mixed 9/10)]
    (doseq [[h selected hand-g add-g hand-mass add-mass]
            [[3 [:hand-over] 26.721020 26.888223 0.541704 0.458296]
             [4 [:add-square 0] 35.170608 34.500822 0.338545 0.661455]]]
      (let [result (choice/choose-mission one-fit s h)
            plans (by-plan result)
            hand (plans (vec (repeat h [:hand-over])))
            add (plans (into [[:add-square 0]] (repeat (dec h) [:hand-over])))]
        (is (= selected (:selected result)))
        (is (= 2 (count (filter :allowable? (:plans result)))))
        (doseq [[plan g mass] [[hand hand-g hand-mass] [add add-g add-mass]]]
          (is (< (Math/abs (- g (double (get-in plan [:full-g :lo])))) 0.0000005))
          (is (< (Math/abs (- mass (double (get-in plan [:mass :lo])))) 0.0000005)))
        (is (choice/check one-fit s h result))
        (is (false? (choice/check one-fit (mixed 1/10) h result)))))))

;; SituatedFitRow.Example. The fresh fixture has Fin 3 as its fact
;; domain. Name the two unused facts in the total want map at absent
;; ids so that the visible alphabet includes them without adding rows.
(def fresh-request
  {:mission (assoc fixture/mission :want-of {"initial" #{2} "unused" #{0 1}}) :trail []})
(def mixed-menu
  {:mission (assoc fixture/two :want-of {"initial" #{2} "other" #{1}})
   :trail [(fitted-note (assoc fixture/alt :statement "Separate jobs"))]})
(def fit-view (assoc view :library [(ex/listing ["press-alt" "press-v1"])]))

(defn- plan-at [h & indices]
  (into (mapv #(vector :add-square %) indices) (repeat (- h (count indices)) [:hand-over])))

(defn- close-to? [actual expected]
  (< (Math/abs (- expected (double (:lo actual)))) 0.0000005))

(deftest fresh-plans
  ;; freshRequest, freshPlans and noFills. V-LEAN-80 calculations.
  ;; Hand = T log 9216. Gain = log 2 - H(.1) + (T-2)(H(.25) + log(3)/4).
  (is (= #{"initial"} (choice/requests fit-view fresh-request)))
  (is (= #{} (choice/attempts fit-view fresh-request)))
  (is (= {#{} 3/4 #{2} 1/4}
         ((choice/forecast fit-view fresh-request) (assoc handed :squares #{0}) #{})))
  (doseq [[h hand-g add-g hand-mass add-mass]
          [[3 27.386089 26.181037 0.230578 0.769422]
           [4 36.514786 34.472745 0.114859 0.885141]]]
    (let [result (choice/choose-mission fit-view fresh-request h)
          plans (by-plan result)]
      (is (= [{:kind :request :row "initial" :pattern nil :yield #{2}}] (:entries result)))
      (is (= [:add-square 0] (:selected result)))
      (is (= #{(plan-at h) (plan-at h 0)} (set (map :plan (filter :allowable? (:plans result))))))
      (is (= :valid (get-in result [:certificate :run])))
      (doseq [[plan g mass] [[(plan-at h) hand-g hand-mass] [(plan-at h 0) add-g add-mass]]]
        (is (close-to? (:full-g (plans plan)) g))
        (is (close-to? (:mass (plans plan)) mass))))))

(deftest mixed-plans
  ;; mixedMenu, twoEntries, supported and order. V-LEAN-78/80 calculated
  ;; the scores. Each first addition's mass sums the two supported orders.
  (is (= [[:type-hole "initial" ["press-alt" "press-v1"]] [:fit-row "other"] :stop]
         (click/actions fit-view mixed-menu)))
  (is (= #{"other"} (choice/requests fit-view mixed-menu)))
  (is (= #{} (choice/attempts fit-view mixed-menu)))
  (doseq [[h hand-g single-g pair-g hand-mass first-mass]
          [[3 32.761368 31.556315 32.025239 0.084391 0.457804]
           [4 43.681823 41.639783 41.271719 0.025851 0.487074]]]
    (let [result (choice/choose-mission fit-view mixed-menu h)
          plans (by-plan result)
          reversed (update-in mixed-menu [:mission :rows] reverse)]
      (is (= [{:kind :fit :row "initial" :pattern ["press-alt" "press-v1"] :yield #{2}}
              {:kind :request :row "other" :pattern nil :yield #{1}}] (:entries result)))
      (is (= #{[:add-square 0] [:add-square 1]} (:selected result)))
      (is (= :certified-equal-signatures (get-in result [:record :step 0 :engine-action :witness])))
      (is (= :valid (get-in result [:certificate :run])))
      (is (= #{(plan-at h) (plan-at h 0) (plan-at h 1) (plan-at h 0 1) (plan-at h 1 0)}
             (set (map :plan (filter :allowable? (:plans result))))))
      (is (close-to? (:full-g (plans (plan-at h))) hand-g))
      (is (close-to? (:mass (plans (plan-at h))) hand-mass))
      (doseq [[i j] [[0 1] [1 0]]]
        (let [single (plans (plan-at h i))
              pair (plans (plan-at h i j))]
          (is (close-to? (:full-g single) single-g))
          (is (close-to? (:full-g pair) pair-g))
          (is (close-to? (real/add-interval (:mass single) (:mass pair)) first-mass))))
      (is (= (choice/mission-model fit-view mixed-menu h)
             (choice/mission-model fit-view reversed h))))))

(deftest request-constraints
  ;; allowed. Requests need no eligibility, but share the owner and
  ;; yield restrictions. The same owner case is a lower-level control.
  (let [requests [{:kind :request :row-id "a" :square {:then #{0}}}
                  {:kind :request :row-id "a" :square {:then #{1}}}
                  {:kind :request :row-id "b" :square {:then #{0}}}]
        allowed #(choice/good? requests [nil nil nil] % #{})]
    (is (allowed #{0}))
    (is (not (allowed #{0 1})))
    (is (not (allowed #{0 2})))
    (is (allowed #{1 2}))))

(deftest saved-hand-only
  ;; separate, noRequests and V-LEAN-78 answer 3. The first passing
  ;; note fixes the yield even when a later note has the same key.
  (let [one (assoc mixed-menu :mission fixture/mission)
        repeated (update one :trail into (:trail one))
        changed (assoc-in fixture/alt [:square :then] #{0})
        substituted (update one :trail conj (fitted-note changed))
        writing (assoc fresh-request :trail [[:none-fits {:row "initial" :text-hash "hash"
                                                          :fitter "writer" :tension "new"}]])
        result (choice/choose-mission fit-view one 3)]
    (is (= #{} (choice/requests fit-view one)))
    (is (= #{} (choice/requests fit-view writing)))
    (is (= [[:write-pattern "initial"] :stop] (click/actions fit-view writing)))
    (is (= [] (:entries (choice/choose-mission fit-view writing 3))))
    (is (= [{:kind :fit :row "initial" :pattern ["press-alt" "press-v1"] :yield #{2}}]
           (:entries result)))
    (is (= (choice/mission-model fit-view one 3) (choice/mission-model fit-view repeated 3)
           (choice/mission-model fit-view substituted 3)))
    (is (= {#{} 3/4 #{2} 1/4} ((choice/forecast fit-view substituted) (assoc handed :squares #{0}) #{})))
    (is (= {:refusal :unexpected-catalogue}
           (choice/mission-model (assoc fit-view :catalogue [changed]) one 3)
           (choice/choose-mission (assoc fit-view :catalogue [changed]) one 3)))
    (is (choice/check fit-view one 3 result))
    (is (false? (choice/check fit-view repeated 3 result)))
    (is (false? (choice/check fit-view (assoc-in one [:mission :rows 0 :belief] 1/10) 3 result)))
    (is (false? (choice/check fit-view one 3 (assoc-in result [:entries 0 :yield] #{0}))))))

(defn- lift
  "SituatedSmallState.lift. Supply the original likelihood with constant
   bit functions. Only the last square's adequacy is read."
  [state]
  (let [i (get-in state [:partial :last])]
    (assoc state :hidden {i false} :adequacy {i (:adequacy state)})))

(defn- with-draw
  "SituatedSmallState.withDraw. Expand each visible destination using its
   new partial build. Keep the two likelihood rows separate for ambiguity."
  [closure moves draw-law]
  (let [visible (situated/visible-states closure)
        expand (fn [[target mass]]
                 (for [[bit probability] (draw-law (:partial target))]
                   [(assoc target :adequacy bit) (* mass probability)]))]
    (if (= :refused (:status visible))
      visible
      (let [states (vec (mapcat #(map first (expand [% 1])) visible))]
        {:states states :rows (mapv #(#'choice/emissions choice/reader (lift %)) states)
         :D (mapv #(if (= observation/partial-start (:partial %)) 1 0) states)
         :B (situated/transitions states moves (:end-prediction closure) (:facts closure) expand)}))))

(defn- old-small [closure moves _]
  (with-draw closure moves #'choice/draw))

(defn- control-model [v s horizon builder & [allowed-only? review-law]]
  ;; Build the comparison with the same catalogue, forecast and constructor.
  (let [entries (#'choice/mission-entries v s (click/actions v s))
        q (choice/forecast v s entries)
        args {:text (:text v) :catalogue entries :mission (:mission s)
              :trail (click/judgments (:trail s)) :wanted (choice/wanted s)
              :reader choice/reader :prior choice/uniform :review-law review-law}]
    (#'choice/build-model args :kept horizon (constantly {:prediction q}) builder allowed-only?)))

(def equal-then
  {:mission (assoc fixture/mission :want-of {"initial" #{2}})
   :trail (mapv fitted-note [fixture/pattern fixture/alt])})

(deftest no-requests
  ;; trialCases, agrees, sameTies and sameChoice. The request-only case
  ;; exercises the expanded branch. Compare the entire winning set.
  (is (= #{} (choice/requests view saved)))
  (doseq [[v s expected] [[fit-view (assoc mixed-menu :mission fixture/mission) [:add-square 0]]
                           [view equal-then #{[:add-square 0] [:add-square 1]}]
                           [view (assoc mixed-menu :trail []) #{[:add-square 0] [:add-square 1]}]
                           [view fresh-request [:add-square 0]]
                           [view (mixed 9/10) [:hand-over]]]]
    (let [full (control-model v s 3 #'choice/full-state)
          small (choice/mission-model v s 3)
          old (#'choice/decide full)
          result (choice/choose-mission v s 3)]
      (compare-models full small)
      (compare-support (control-model v s 3 old-small) small)
      (is (= expected (:selected old) (:selected result)))
      (is (= :valid (get-in old [:certificate :run]) (get-in result [:certificate :run])))
      (is (choice/check v s 3 result)))))

(deftest run-three
  ;; Example.runThree and counts. The Lean counts a separate graph. These
  ;; counts are taken from the states closed by each actual constructor.
  (let [full (control-model view equal-then 3 #'choice/full-state)
        small (choice/mission-model view equal-then 3)]
    (is (= [304 15 3] (mapv count [(:states full) (:states small) (:plans small)])))
    (is (= #{2} (choice/wanted equal-then)))
    (is (= [#{2} #{2}] (mapv :yield (:entries (choice/choose-mission view equal-then 3)))))
    (is (= 13 (count (set (map #(dissoc % :adequacy) (:states small))))))
    (is (= 2 (count (filter :adequacy (:states small)))))))

(deftest differs
  ;; wrong, firstReading and differs. Only the test supplies another draw.
  (let [law (fn [partial] (if (:last partial) [[false 1/10] [true 9/10]] [[false 1]]))
        wrong (control-model view equal-then 3
                             (fn [closure moves _] (with-draw closure moves law)))
        full (control-model view equal-then 3 #'choice/full-state)
        small (choice/mission-model view equal-then 3)
        adequate (fn [m]
                   (let [outcomes (belief/predicted-outcomes m [0 0 0] 1)]
                     (reduce + (for [[[_ verdict] p] (map vector (:observations m) outcomes)
                                     :when (= :adequate verdict)] p))))]
    (is (= 1/2 (adequate full) (adequate small)))
    (is (= 41/50 (adequate wrong)))
    (is (= 19/30 (choice/adequate 2/3)))))

;; OmissionExample.startTwo and narrowTyping. A later fit has its own key.
(def request-start (assoc-in ex/fresh [:mission :want-of "initial"] #{true false}))
(def request-pattern
  (assoc ex/p :square {:if #{} :however #{true} :because #{} :then #{true}}
         :cite {true {:start-byte 0 :end-byte 14}}))
(def request-fit [:fit [[request-pattern "proposal" click/fit-yes]]])
(def request-fitted (:saved (click/click ex/view request-start request-fit)))
(defn- declined [omitted]
  (click/apply ex/view request-fitted ex/typing
               [:typing request-pattern "proposal" "receipt" :inadequate omitted ""]))

(deftest request-chances
  ;; freshRequestChance, freshPrediction and requestBounds. The other
  ;; row's latest judgment and the fill scalar cannot move this request.
  (let [refused (declined #{false})
        change-belief #(assoc-in refused [:trail 1 1 :posterior-adequate] %)
        other-entry (assoc-in (peek (:trail refused)) [1 :before :id] "other")
        other (assoc request-start :trail [other-entry])
        other-last (update refused :trail conj other-entry)
        just-handed (assoc handed :squares #{0})]
    (doseq [s [request-start other (assoc-in request-start [:mission :rows 0 :belief] 1/10)]]
      (is (= 1/4 (choice/request-chance s "initial")))
      (let [predict (choice/forecast ex/view s)]
        (doseq [start [#{} #{true} #{false} #{true false}]
                partial [observation/partial-start handed just-handed]]
          (is (= (if (= partial just-handed)
                   (merge-with + {start 3/4} {#{true false} 1/4})
                   {start 1})
                 (predict partial start))))))
    (is (= 1/20 (choice/request-chance (change-belief -1) "initial")))
    (is (= 9/20 (choice/request-chance (change-belief 2) "initial")))
    ;; SituatedSplitRow.Example.nextRequest.
    (doseq [s [refused (declined #{}) other-last]]
      (is (= 1/10 (click/typing-belief s "initial")))
      (is (= 9/100 (choice/request-chance s "initial")))
      (is (= {#{} 91/100 #{true false} 9/100}
             (choice/predict ex/view s just-handed #{}))))))

(deftest fit-after-refusal
  ;; SituatedHandOver.single. The second fit reads the first refusal
  ;; even when the menu has no requests.
  (let [alt (assoc-in (assoc request-pattern :pattern (:pattern ex/alt)) [:square :then] #{true false})
        s (:saved (click/click ex/enlarged (declined #{false}) [:fit [[alt "proposal" click/fit-yes]]]))]
    (is (= 9/100 (choice/request-chance s "initial")))
    (is (= #{} (choice/requests ex/enlarged s)))
    (is (= 9/100 (choice/chance-of s alt)))
    (doseq [start [#{} #{false}]]
      (is (= {start 91/100 #{true false} 9/100}
             (choice/predict ex/enlarged s (assoc handed :squares #{0}) start))))))

(deftest indexed-chances
  ;; chanceOf, freshPrediction and order. The first fit is on the
  ;; refused row, even when that row comes last in the mission.
  (let [other (assoc-in (get-in request-start [:mission :rows 0]) [:hole :id] "other")
        initial (-> request-start
                    (update-in [:mission :rows] conj other)
                    (assoc-in [:mission :want-of "initial"] #{true})
                    (assoc-in [:mission :want-of "other"] #{false}))
        first-fit (assoc request-pattern :pattern (:pattern ex/alt))
        second-fit (-> request-pattern
                       (assoc :row-id "other" :pattern ["other" "other-v1"])
                       (assoc :square {:if #{} :however #{false} :because #{} :then #{false}}
                              :cite {false {:start-byte 0 :end-byte 14}}))
        v (update ex/enlarged :library conj (ex/listing (:pattern second-fit)))
        fitted (click/apply v initial ex/fitting request-fit)
        refused (click/apply v fitted ex/typing [:typing request-pattern "proposal" "receipt" :inadequate #{} ""])
        mixed (click/apply v refused ex/fitting [:fit [[first-fit "proposal" click/fit-yes]]])
        both (click/apply v mixed [:fit-row "other"] [:fit [[second-fit "other" click/fit-yes]]])
        reversed (update-in both [:mission :rows] #(vec (reverse %)))
        build (assoc handed :squares #{0 1})]
    (is (= #{"other"} (choice/requests v mixed)))
    (is (= #{} (choice/requests v both)))
    (is (= (:trail both) (:trail reversed)))
    (doseq [s [mixed both reversed]]
      (let [entries (choice/mission-entries v s (click/actions v s))
            units (choice/units v s build)]
        (is (= ["initial" "other"] (mapv choice/owner entries)))
        (is (= [9/100 1/4] (mapv #(choice/chance-of s %) entries)))
        (is (= [9/100 1/4] (mapv #(get-in units [[:square %] :rate]) [0 1])))
        (is (= {#{} 273/400 #{true} 27/400 #{false} 91/400 #{true false} 9/400}
               (choice/predict v s build #{})))))
    (is (= (choice/mission-model v both 3) (choice/mission-model v reversed 3)))
    ;; Check the actual transition for each singleton independently of
    ;; forecast, then compare the full and small first decisions.
    (let [small (choice/mission-model v mixed 3)
          ;; Keep the same policy columns so only the state space differs.
          full (control-model v mixed 3 #'choice/full-state true)
          states (:states small)
          hand (peek (:B small))]
      (doseq [[i fact rate] [[0 true 9/100] [1 false 1/4]]
              :let [partial (observation/step [:add-square i] observation/partial-start)
                    source (.indexOf states {:start #{} :finish #{} :partial partial :adequacy false})]]
        (is (= {#{} (- 1 rate) #{fact} rate}
               (into {} (for [[state mass] (map vector states (hand source)) :when (pos? mass)]
                          [(:finish state) mass])))))
      (compare-models full small)
      (let [old (#'choice/decide full)
            result (choice/choose-mission v mixed 3)]
        (is (= :valid (get-in old [:certificate :run]) (get-in result [:certificate :run])))
        (is (= (:selected old) (:selected result)))
        ;; The two certified posterior enclosures have different endpoints.
        ;; Match each plan and both G intervals exactly, and check that
        ;; its two mass intervals intersect.
        (doseq [[a b] (map vector (:plans old) (:plans result))]
          (is (= (select-keys a [:plan :allowable?]) (select-keys b [:plan :allowable?])))
          (is (overlaps? (:full-g a) (:full-g b)))
          (is (<= (max (get-in a [:mass :lo]) (get-in b [:mass :lo]))
                  (min (get-in a [:mass :hi]) (get-in b [:mass :hi])))))))))

(deftest request-gap
  ;; P-L23-31a calculated these differences, not a Lean theorem.
  ;; The same price normalizer cancels from both G values. The difference
  ;; is log 2 - H(.1) + 2(H(q) + q log 9), with q = .25 or .09.
  (doseq [[s gap] [[request-start 2.591347] [(declined #{false}) 1.368640]]]
    (let [result (choice/choose-mission ex/view s 4)
          plans (by-plan result)
          hand (:full-g (plans (plan-at 4)))
          request (:full-g (plans (plan-at 4 0)))]
      (is (= :valid (get-in result [:certificate :run])))
      (is (close-to? (real/add-interval hand (real/negate-interval request)) gap))))
  (let [s (declined #{false})
        full (control-model ex/view s 4 #'choice/full-state)
        small (choice/mission-model ex/view s 4)]
    (compare-models full small)
    (is (= (:selected (#'choice/decide full)) (:selected (choice/choose-mission ex/view s 4))))))

(deftest five-checked
  ;; SituatedAllowedRecord.Example.fiveChecked, fourRefused, missing,
  ;; repeated, forbidden. The two orders reach one set of squares.
  (let [v fit-view s mixed-menu
        model (choice/mission-model v s 3)
        result (choice/choose-mission v s 3)
        five [hand3 (add3 0) (add3 1)
              [[:add-square 0] [:add-square 1] [:hand-over]]
              [[:add-square 1] [:add-square 0] [:hand-over]]]
        plans (:plans result)
        record-step [:record :step 0]]
    (is (= (set five) (set (map :plan plans))))
    (is (= :allowed-plans-only (:coverage result)))
    (is (= 22 (:left-out result)))
    (is (choice/check-list model result))
    (is (choice/bound-to model result))
    (is (choice/check v s 3 result))
    (doseq [bad [(assoc result :plans (pop plans) :left-out 23)
                 (assoc result :plans (conj plans (first plans)) :left-out 21)
                 (assoc-in result [:plans 4 :plan] [[:add-square 1] [:add-square 0] [:add-square 0]])
                 (assoc result :left-out 23)]]
      (is (false? (choice/check-list model bad)))
      (is (false? (choice/check v s 3 bad))))
    (let [reordered (assoc model :plans five
                           :E (#'choice/short-habit (:actions model) 3 five))
          replay (choice/choose-trial s {:model reordered :entries (:entries result)})]
      (is (= five (mapv :plan (:plans replay))))
      (is (choice/check-list model replay))
      (is (false? (choice/check-list model (assoc replay :plans (pop (:plans replay)) :left-out 23))))
      (is (choice/bound-to model replay))
      (is (choice/check v s 3 replay)))
    ;; boundTo rejects a policy or E mismatch independently of checkList.
    (doseq [bad [(update-in result (conj record-step :policy) #(assoc % 0 (% 1) 1 (% 0)))
                 (assoc-in result (conj record-step :E 0 :value) 2)
                 (assoc-in result [:record :step 1] (assoc-in (get-in result record-step) [:E 1 :value] 0))]]
      (is (choice/check-list model bad))
      (is (false? (choice/bound-to model bad)))
      (is (false? (choice/check v s 3 bad))))))

(defn- named-initial-mass [held {:keys [start finish partial adequacy]}]
  ;; SituatedSmallState.withDraw, q₀ at the held set.
  (if (and (= held start finish) (= observation/partial-start partial))
    (get (into {} (#'choice/draw partial)) adequacy 0)
    0))

(defn- named-likelihood [state [outcome verdict]]
  ;; SituatedTypingChoice.likelihood on the lifted state. The provisional
  ;; reader always says fits when a fit or review is due.
  (let [readers {:fit (constantly {:fits 1}) :review (constantly {:fits 1})}]
    (* (observation/situated-open-a readers state outcome)
       (get (choice/adequacy (lift state)) verdict 0))))

(deftest indexed-names
  (let [two (-> mixed-menu (assoc :trail []) (update-in [:mission :rows] (comp vec reverse)))]
    (doseq [[v s] [[ex/view ex/fresh] [view two] [view (assoc-in two [:mission :stated] #{0})]]]
      (let [model (choice/mission-model v s 3)
            result (choice/choose-mission v s 3)
            {:keys [state-names observation-names]} result
            step (get-in result [:record :step 0])
            held (click/finish s)
            prices (first (:C step))
            received (get observation-names (:obs step))]
        (is (= (:states result) (count state-names)))
        (is (= (:outcomes result) (count observation-names)))
        (is (= (:states model) state-names))
        (is (= (:observations model) observation-names))
        (is (= [{:start held :finish held :partial observation/partial-start :adequacy false}]
               (keep-indexed (fn [i state] (when (= 1 (get (:D step) i)) state)) state-names)))
        (is (= (choice/initial s) received (first observation-names)))
        (is (= (:D model) (:D step) (mapv (partial named-initial-mass held) state-names)))
        (is (= (:A model) (:A step)
               (mapv (fn [state] (mapv (partial named-likelihood state) observation-names)) state-names)))
        (is (= (first (:C model)) prices))
        ;; At T = 3 a two-square hand-over can reach a finish without
        ;; showing that finish yet. Maximize among the kept snapshots.
        (let [visible (fn [[outcome _]]
                        (count (filter (first (:snapshot outcome)) (choice/wanted s))))
              best (apply max (map visible observation-names))]
          (doseq [[price o] (map vector prices observation-names)]
            (is (= (= price (apply max prices)) (= best (visible o))))))
        (is (every? #(contains? (:entries result) %)
                    (mapcat #(get-in % [:partial :squares]) state-names)))
        (is (= result (edn/read-string (pr-str result))))
        (is (choice/check v s 3 (edn/read-string (pr-str result)))))))
  (doseq [result [(choice/choose single) (choice/choose-two single)]]
    (is (not-any? #(contains? result %) [:state-names :observation-names]))))

(deftest replay-names
  (let [result (choice/choose-mission ex/view ex/fresh 2)
        model (choice/mission-model ex/view ex/fresh 2)]
    (doseq [bad [(dissoc result :state-names) (dissoc result :observation-names)
                 (update result :state-names (comp vec reverse))
                 (update result :observation-names (comp vec reverse))
                 (update-in result [:state-names 0 :adequacy] not)
                 (assoc result :state-names (:observation-names result)
                               :observation-names (:state-names result))]]
      ;; checkList is only about plans, even when the names are forged.
      (is (choice/check-list model bad))
      (is (false? (choice/check ex/view ex/fresh 2 bad))))))

(deftest restarted-request
  ;; SituatedFitRow.restartedRequest. A caller's view cannot change
  ;; the belief until resume changes the untyped row's own place.
  (let [old (declined #{false})
        resumed (:saved (click/resume ex/revised-input nil old))
        new-view (assoc ex/view :text-hash "hash-2")
        build (assoc handed :squares #{0})
        request {:kind :request :row-id "initial"}]
    (is (= 9/100 (choice/chance-of old request)))
    (is (= 1/4 (choice/chance-of resumed request)))
    (is (= {#{} 91/100 #{true false} 9/100} (choice/predict new-view old build #{})))
    (is (= {#{} 3/4 #{true false} 1/4} (choice/predict new-view resumed build #{})))
    (is (= 9/100 (choice/chance-of old request-pattern)))
    (is (= 1/4 (choice/chance-of resumed request-pattern)))
    (is (= (click/prior old ex/fill) (click/prior resumed ex/fill)))))


(deftest credit-for-complete-typing
  (let [saved (assoc-in ex/fresh [:mission :want-of "initial"] #{:unit :extra})
        full (assoc-in ex/p [:square :then] #{:unit :extra})
        other (assoc ex/p :row-id "other")
        two (assoc-in saved [:mission :want-of "other"] #{:unit :other})]
    (is (= #{} (choice/credit saved ex/p)))
    (is (= #{:unit :extra} (choice/credit saved full)))
    (is (= #{:unit} (choice/credit (assoc-in saved [:mission :stated] #{:extra}) ex/p)))
    (is (not (choice/good? two [ex/p other] [{} {}] #{0 1} #{})))
    (is (choice/good? two [full other] [{} {}] #{0 1} #{}))))

(defn- many-fits [n yields]
  (let [patterns (mapv (fn [i]
                         (-> fixture/pattern
                             (assoc :pattern [(str "press-" i) "v1"])
                             (assoc-in [:square :then] (yields i))))
                       (range n))
        v (assoc view :library (mapv (comp ex/listing :pattern) patterns))
        s {:mission fixture/mission :trail (mapv fitted-note patterns)}]
    [v s]))

(defn- trial-with-credits [credits]
  ;; The old oneCover menu is unreachable after C62. Use the same
  ;; singleton orders and the independent forecast at the trial boundary.
  (let [entries (mapv (fn [goal] {:kind :request :row-id "initial" :square {:then goal}})
                      credits)
        predict (fn [partial start]
                  (if (and (= :just-handed (:phase partial)) (seq (:squares partial)))
                    (choice/mix (choice/added) start (get credits (first (:squares partial))))
                    {start 1}))]
    (:model (choice/trial-for view fresh-request 4
                              (fn [_ _] {:entries entries :prediction predict
                                         :allowed (fn [_ _ indices _] (<= (count indices) 1))})))))

(deftest prefix-counts
  ;; SituatedReachableStates.exactCount, sevenKept, eight and oneCover.
  ;; The 38 and 8 counts are V-LEAN-127's calculation from the rows.
  (doseq [n (range 1 8) yields [(constantly #{2}) (fn [i] #{2 (+ 3 i)})]]
    (let [[v s] (many-fits n yields)
          model (choice/mission-model v s 4)]
      (is (= n (count (choice/mission-entries v s (click/actions v s)))))
      (is (= (inc n) (count (:plans model))))
      (is (= (+ 3 (* 6 n)) (count (:states model))))
      (is (= (+ 3 (* 5 n)) (count (:observations model))))))
  (let [disjoint (trial-with-credits (mapv hash-set (range 7)))
        cover (trial-with-credits (into [#{2}] (repeat 6 #{})))]
    (is (= [45 38 8] (mapv count ((juxt :states :observations :plans) disjoint))))
    (is (= [33 8] (mapv count ((juxt :states :plans) cover))))
    ;; The reference 3,212 is V-LEAN-127's old closure count.
    (is (= 3212 (+ 1 (* 7 128) 128 2187))))
  (let [[v s] (many-fits 1 (constantly #{2}))
        model (choice/mission-model v s 4)
        two (choice/mission-model v s 2)]
    (is (= [9 8] (mapv count ((juxt :states :observations) model))))
    ;; The singleton first hands over at T=2, with two distinct finishes.
    (is (= 7 (count (:states two))))
    (is (= [#{} #{2}] (mapv :finish (filter #(and (= :just-handed (get-in % [:partial :phase]))
                                                  (= #{0} (get-in % [:partial :squares])))
                                            (:states two)))))))

(defn- separate-rows [n typed?]
  {:mission (assoc fixture/mission
                   :rows (mapv #(assoc-in (if typed? fixture/typed-row fixture/row)
                                          [:hole :id] (str "row-" %)) (range n))
                   :want-of (into {} (map (fn [i] [(str "row-" i) #{i}]) (range n))))
   :trail []})

(deftest separate-and-attempts
  ;; V-LEAN-120 §9, calculated counts at T = 4. Three additions
  ;; leave time to hand over but no further step to reach :done.
  (doseq [[n expected] [[4 155] [6 499]]]
    (let [model (choice/mission-model view (separate-rows n false) 4)]
      (is (= expected (count (:states model))))
      (is (not-any? #(and (= :done (get-in % [:partial :phase]))
                          (= 3 (count (get-in % [:partial :squares]))))
                    (:states model)))
      (is (= (+ 1 n (* n (dec n)) (* n (dec n) (- n 2))) (count (:plans model))))))
  (doseq [[n expected] [[2 9] [5 65] [10 2049]]]
    (let [s (separate-rows n true)
          model (choice/mission-model view s 4)]
      (is (= n (count (choice/attempts view s))))
      (is (= 1 (count (:plans model))))
      (is (= expected (count (:states model)))))))

(deftest used-pairs
  ;; SituatedReachableStates.Rows. Here an add on the just-handed state
  ;; is unused even though that state is reached by the all-hand plan.
  (let [model (choice/mission-model view equal-then 4)
        states (:states model)
        id (first (keep-indexed (fn [i s]
                                  (when (and (= :just-handed (get-in s [:partial :phase]))
                                             (empty? (get-in s [:partial :squares]))) i)) states))
        stay (assoc (vec (repeat (count states) 0)) id 1)
        other (assoc (vec (repeat (count states) 0)) 0 1)
        alternate (assoc-in model [:B 0 id] other)
        a (#'choice/decide model)
        b (#'choice/decide alternate)]
    (is (= stay (get-in model [:B 0 id])))
    (is (not= stay (get-in model [:B 2 id])))
    (is (= (:plans a) (:plans b)))
    (is (= (:selected a) (:selected b)))
    (is (= (named-readings model) (named-readings alternate)))))

(deftest original-premises
  ;; SituatedReachableOutcomes.silent, prices and constant apply before
  ;; the reduction. One bad entry outside the first row is sufficient.
  (let [trial (fn [options]
                (choice/trial-for view saved 3
                                  (fn [_ entries] (merge {:entries entries :prediction unchanged}
                                                         options))))]
    (is (= {:refusal :nonzero-novelty} (trial {:novelty [[0 0] [0 1/100]]})))
    (is (= {:refusal :varying-preference} (trial {:C [[1/2 1/2] [1/2 1/2] [1/3 2/3]]})))
    (is (= {:refusal :nonpositive-preference} (trial {:C [[0 1] [0 1]]})))
    (is (= {:refusal :invalid-horizon} (choice/reduction-refusal {:horizon 1})))
    (is (nil? (choice/reduction-refusal {:horizon 2 :novelty [[0 0]] :C [[1/2 1/2] [1/2 1/2]]})))))

(deftest signed-shift
  ;; V-LEAN-127 §2: a certain reading with preference 1/2 at both
  ;; steps. Full risk is twice log 2, the cut has no risk or ambiguity.
  (let [base {:horizon 2 :states [:s] :actions [[:hand-over]] :B [[[1]]] :D [1]
              :plans [hand] :E {:weights [1] :policies [[0 0]] :left-out 0}
              :preference-extension :repeat-last :beta-prior 1 :delta-beta 1
              :record-options {:fuel 12 :n 256}}
        full (assoc base :observations [:x :y] :A [[1 0]] :retained-mass 1
                    :C (vec (repeat 3 [1/2 1/2])))
        cut (assoc base :observations [:x] :A [[1]] :retained-mass 1/2
                   :C (vec (repeat 3 [1])))
        before (#'choice/decide full)
        after (#'choice/decide cut)
        a (first (:plans before))
        b (first (:plans after))]
    (is (= :valid (get-in before [:certificate :run]) (get-in after [:certificate :run])))
    (is (= {:lo 0 :hi 0} (:kept-g b)))
    (is (= (real/scale-interval 2 (real/ln-interval 12 2)) (:full-g b)))
    (is (encloses? (:full-g a) (* 2 (Math/log 2))))
    (is (overlaps? (:full-g a) (:full-g b)))
    (is (= (:mass a) (:mass b) {:lo 1 :hi 1}))))

(defn- without-state [model]
  (let [row (fn [xs] (assoc (pop xs) 0 (+ (first xs) (peek xs))))]
    (-> model
        (update :states pop)
        (update :D pop)
        (update :A pop)
        (update :B (fn [matrices] (mapv #(mapv row (pop %)) matrices))))))

(defn- without-outcome [model]
  (let [renormalize (fn [xs]
                      (let [row (vec (concat (take 1 xs) (drop 2 xs)))]
                        (mapv #(/ % (reduce + row)) row)))]
    (-> model
        (update :retained-mass * (- 1 (get-in model [:C 0 1])))
        (update :observations #(vec (concat (take 1 %) (drop 2 %))))
        (update :A #(mapv renormalize %))
        (update :C #(mapv renormalize %)))))

(deftest coverage-rebuilt
  ;; SituatedReachableStates.lost and SituatedReachableOutcomes.fromRows.
  ;; Even a separately certified record of a smaller model cannot bind
  ;; the omitted state or outcome to this mission.
  (let [trial (#'choice/mission-trial fit-view fresh-request 4 :forecast)
        model (:model trial)]
    (doseq [cut [without-state without-outcome]]
      (let [forged (choice/choose-trial fresh-request (assoc trial :model (cut model)))]
        (is (= :valid (get-in forged [:certificate :run])))
        (is (= :valid (:run (engine/check-record (:record forged)))))
        (is (choice/check-list model forged))
        (is (choice/bound-to model forged))
        (is (false? (choice/check fit-view fresh-request 4 forged)))))))

(deftest actual-shift
  ;; Compare with the pre-cut one-bit model on the same supported columns.
  (let [old (control-model view equal-then 4 old-small true)
        model (choice/mission-model view equal-then 4)
        result (choice/choose-mission view equal-then 4)
        before (#'choice/decide old)
        Z (:retained-mass model)
        price (zipmap (:observations old)
                      (map #(* (:retained-mass old) %) (first (:C old))))
        shift (real/scale-interval 4 (real/ln-interval 12 (/ 1 Z)))]
    (is (< Z (:retained-mass old)))
    (is (= Z (reduce + (map price (:observations model)))))
    (is (= (:selected before) (:selected result)))
    (is (= (named-readings old) (named-readings model)))
    (is (= (get-in before [:record :step 0 :F]) (get-in result [:record :step 0 :F])))
    (doseq [[a b] (map vector (:plans before) (:plans result))]
      (is (= (:plan a) (:plan b)))
      (is (= (real/add-interval (:kept-g b) shift) (:full-g b)))
      (is (overlaps? (:full-g a) (:full-g b)))
      (is (overlaps? (:mass a) (:mass b))))))

;; SituatedHandOver.result and massBy. The exact masses here are
;; calculations, not Lean theorems about this fixture. V-LEAN-137 §3
;; gives the overlap; the other cases enumerate one half or quarter draw.
(defn- need-row [id needs kind]
  (-> fixture/typed-row
      (assoc-in [:hole :id] id)
      (assoc-in [:hole :typing :kind] kind)
      (assoc :needs needs)))

(def overlap
  {:mission (assoc fixture/mission
                   :rows [(need-row "A" [] :typed)
                          (need-row "B" ["A"] :typed)
                          (need-row "C" [] :typed)]
                   :want-of {"A" #{0} "B" #{1} "C" #{0 2}})
   :trail [] :splits []})

(defn- check-law [expected law start]
  ;; massByTotal and massByPreserves are general theorems.
  (is (= expected law))
  (is (= 1 (reduce + (vals law))))
  (is (every? #(and (set/subset? start %) (not (neg? (law %)))) (keys law))))

(deftest overlapping-needs
  (let [start #{}
        ids (choice/attempts view overlap)]
    (is (= #{"A" "B" "C"} ids))
    (is (not (choice/free? overlap)))
    (is (= #{0 2} (choice/result overlap #{"C"} {} start)))
    ;; C supplies all of A's goal even when A misses.
    (is (= #{0 1 2} (choice/result overlap #{"B" "C"} {} start)))
    (is (= #{} (choice/result overlap #{"B"} {} start)))
    (check-law {#{} 1/4 #{0} 1/8 #{0 1} 1/8 #{0 2} 1/4 #{0 1 2} 1/4}
               (choice/predict view overlap handed start) start)
    (check-law {#{9} 1/4 #{0 9} 1/8 #{0 1 9} 1/8 #{0 2 9} 1/4 #{0 1 2 9} 1/4}
               (choice/predict view overlap handed #{9}) #{9})))

(defn- waiting-on [first-row goal]
  {:mission (assoc fixture/mission
                   :rows [first-row (need-row "B" ["initial"] :filled)]
                   :want-of {"initial" goal "B" #{1}})
   :trail [] :splits []})

(deftest release-and-free
  (let [waiting (waiting-on fixture/typed-row #{0})
        filled (assoc-in waiting [:mission :rows 0 :hole :typing :kind] :filled)
        chained (assoc-in filled [:mission :rows 0 :needs] ["absent"])
        nested (-> chained
                   (update-in [:mission :rows] #(into [(need-row "P" [] :filled)] %))
                   (assoc-in [:mission :rows 1 :needs] ["P"])
                   (assoc-in [:mission :want-of "P"] #{2}))
        missing (assoc-in waiting [:mission :rows 1 :needs] ["absent"])
        stated (assoc-in waiting [:mission :stated] #{7})]
    (is (not (choice/free? waiting)))
    (is (choice/free? filled))
    (is (not (choice/free? chained)))
    ;; P really is filled and self-contained. Its dependent is filled
    ;; too, but cannot itself witness free for the last row.
    (is (= #{0 1 2} (click/finish nested)))
    (is (not (choice/free? nested)))
    (is (not (choice/free? missing)))
    (is (not (choice/free? (assoc-in filled [:mission :rows 0 :scope] :set-aside))))
    (is (choice/free? (assoc-in filled [:mission :rows 0 :needs] nil)))
    (check-law {#{} 1/2 #{0 1} 1/2} (choice/predict view waiting handed #{}) #{})
    (check-law {#{} 1/2 #{0} 1/2} (choice/predict view missing handed #{}) #{})
    (check-law {#{} 1} (choice/predict view chained handed #{}) #{})
    ;; The supplied start can differ from the save's finish.
    (check-law {#{8} 1/2 #{0 1 8} 1/2} (choice/predict view stated handed #{8}) #{8})
    (is (= #{8} (choice/result stated #{} {} #{8})))
    (is (= #{0 1 8} (choice/result stated #{"initial"} {} #{8})))
    (is (= #{7} (click/finish stated)))))

(deftest future-typing-releases-work
  (let [waiting (waiting-on fixture/row #{0})
        grant {"initial" #{0 2}}
        marked (choice/written waiting #{} grant)
        entry {:row-id "initial" :square {:then #{0 2}}}
        selected (assoc handed :squares #{0})
        q (choice/forecast view waiting [entry])
        blocked (assoc-in waiting [:mission :rows 0 :needs] ["absent"])]
    (is (= grant (select-keys (get-in marked [:mission :want-of]) ["initial"])))
    (is (= :filled (get-in marked [:mission :rows 0 :hole :typing :kind])))
    (is (= (dissoc waiting :mission) (dissoc marked :mission)))
    (is (= (mapv :belief (get-in waiting [:mission :rows]))
           (mapv :belief (get-in marked [:mission :rows]))))
    (is (= #{0 1 2} (click/finish marked)))
    (is (= #{0} (get-in waiting [:mission :want-of "initial"])))
    (check-law {#{} 3/4 #{0 1 2} 1/4} (q selected #{}) #{})
    (check-law {#{8} 1} ((choice/forecast view blocked [entry]) selected #{8}) #{8})
    (check-law {#{8} 1} (q (assoc selected :phase :done) #{8}) #{8})))

(deftest released-outcome-and-replay
  ;; The request yields only 0. A positive hand-over edge releases 1,
  ;; and the following step puts that finish into the visible start.
  (let [waiting (waiting-on fixture/row #{0})
        without (assoc-in waiting [:mission :rows 1 :needs] [])
        trial (choice/choose-mission view waiting 4)
        control (choice/choose-mission view without 4)]
    (is (= [#{0}] (mapv :yield (:entries trial))))
    (is (some #(= #{0 1} (:finish %)) (:state-names trial)))
    (is (some #(= #{0 1} (get-in % [0 :snapshot 0])) (:observation-names trial)))
    (is (choice/check view waiting 4 trial))
    (is (choice/check view without 4 control))
    (is (not (choice/check view waiting 4 (assoc control :saved waiting))))))

(deftest free-forecast-controls
  ;; The unconditional union is the old path. Compare the whole trial
  ;; against that forecast on the mixed, fresh and separate-row fixtures.
  (doseq [[v s] [[view (mixed 9/10)] [view fresh-request] [view (separate-rows 3 true)]]]
    (let [menu (click/actions v s)
          entries (choice/mission-entries v s menu)
          ids (choice/attempts v s)
          old (fn [partial start]
                (if (= :just-handed (:phase partial))
                  (choice/mass (choice/units entries s partial ids) start)
                  {start 1}))
          base (choice/trial-for v s 4 (fn [_ entries] {:entries entries :prediction old}))
          current (choice/choose-mission v s 4)]
      (is (choice/free? s))
      (is (= (old handed #{}) (choice/predict v s handed #{})))
      (is (= (choice/choose-trial s base) current))
      (is (choice/check v s 4 current)))))

(deftest review-law-full-and-small
  ;; ReviewLaw.channel, likelihood and total for an asymmetric law.
  (let [s (assoc mixed-menu :mission fixture/mission)
        v fit-view
        today (choice/today s (choice/mission-entries v s (click/actions v s)))
        law {true 7/10 false 1/10}
        small (:model (choice/prepare v s 3 (assoc today :review law)))
        full (control-model v s 3 #'choice/full-state true law)]
    (compare-models full small)
    (let [old (#'choice/decide full)
          new (#'choice/decide small)
          old-f (get-in old [:record :step 0 :F])
          new-f (get-in new [:record :step 0 :F])]
      (is (= :valid (get-in old [:certificate :run]) (get-in new [:certificate :run])))
      (is (= (:selected old) (:selected new)))
      (is (= (:plans full) (:plans small)))
      (doseq [i (range (count (:plans small)))]
        (is (overlaps? (get-in old [:plans i :full-g]) (get-in new [:plans i :full-g])))
        (is (overlaps? (get-in old [:plans i :mass]) (get-in new [:plans i :mass])))
        (is (= 0 (get-in old-f [i :value]) (get-in new-f [i :value])))
        (is (overlaps? (get-in old-f [i :engine-interval]) (get-in new-f [i :engine-interval])))))
    (doseq [model [small full]
            [state row] (map vector (:states model) (:A model))]
      (let [last-added (get-in state [:partial :last])
            bit (if (map? (:adequacy state))
                  (get (:adequacy state) last-added)
                  (:adequacy state))
            mass (fn [verdict]
                   (reduce + (for [[[_ label] p] (map vector (:observations model) row)
                                   :when (= verdict label)] p)))]
        (is (= 1 (reduce + row)))
        (if (nil? last-added)
          (is (= 1 (mass nil)))
          (do
            (is (= (law bit) (mass :adequate)))
            (is (= (- 1 (law bit)) (mass :inadequate)))))))))

(deftest deterministic-review-alphabet
  (let [s (assoc mixed-menu :mission fixture/mission)
        today (choice/today s (choice/mission-entries fit-view s (click/actions fit-view s)))
        built (fn [law] (:model (choice/prepare fit-view s 3 (assoc today :review law))))
        deterministic (built {true 1 false 1})
        mixed (built {true 1 false 0})]
    (is (not-any? #{:inadequate} (map second (:observations deterministic))))
    (is (some #{:inadequate} (map second (:observations mixed))))
    (doseq [[state row] (map vector (:states mixed) (:A mixed))
            :when (and (:adequacy state) (some? (get-in state [:partial :last])))]
      (is (every? zero? (for [[[_ verdict] p] (map vector (:observations mixed) row)
                              :when (= :inadequate verdict)] p))))))

(deftest asymmetric-review-verdicts
  (let [state {:partial {:last 0} :adequacy {0 true}}
        law {true 7/10 false 1/10}]
    (is (= {:adequate 7/10 :inadequate 3/10} (choice/adequacy state law)))
    (is (= {:adequate 1/10 :inadequate 9/10}
           (choice/adequacy (assoc-in state [:adequacy 0] false) law)))
    (is (= {nil 1} (choice/adequacy (assoc state :partial observation/partial-start) law)))))
