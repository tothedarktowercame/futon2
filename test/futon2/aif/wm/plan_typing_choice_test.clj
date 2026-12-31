(ns futon2.aif.wm.plan-typing-choice-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.belief :as belief]
            [futon2.aif.generic.efe :as efe]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-first-fit-test :as fixture]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.plan-observation :as observation]
            [futon2.aif.wm.plan-preference :as preference]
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
    (is (choice/check single result))
    (is (= :valid (:run (engine/check-record record))))
    (doseq [edited [(update-in record [:step 0 :G 1] inc)
                    (assoc-in record [:step 0 :C 0 0] 1)]]
      (is (not= :valid (:run (engine/check-record edited))))
      (is (false? (choice/check single (assoc result :record edited)))))
    ;; Malformed stored records differ from the recomputed one, so check
    ;; refuses them before the engine's checker reads their fields.
    (doseq [malformed [nil {} {:delta 0 :delta-l 0} {:delta 0 :delta-l 0 :stop 0 :step []}
                       (dissoc record :stop)]]
      (is (false? (choice/check single (assoc result :record malformed)))))))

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
        predict #(choice/forecast squares {0 1/4 1 1/4} % #{2})]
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
(def view {:text fixture/text :catalogue (:catalogue forecast-input)})
(def saved {:mission fixture/two :trail []})
(def prediction (partial choice/forecast (zipmap [0 1] (:catalogue view)) {0 1/4 1 1/4}))

(deftest uncertain
  ;; Forecast.uncertain. Use the same alphabet and grade 9, varying only Q.
  ;; G(1) - G(9/10) = H(9/10) - log 9 / 10 = log (10/9).
  (let [entry (first (:catalogue view))
        score (fn [q]
                (let [prediction (partial choice/forecast {0 entry} {0 q})
                      result (choice/choose-mission (assoc view :catalogue [entry]) saved prediction 3)]
                  (:full-g ((by-plan result) (add3 0)))))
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

(deftest saved-trial-agrees
  ;; Example.agrees and Provisional.independent. Compare the entire
  ;; retained trial, including the policy weights and hidden assignments.
  (let [model (choice/mission-model view saved prediction 3)
        example (choice/model (assoc forecast-input :prior choice/uniform))
        starting (filter #(pos? (second %)) (map vector (:states model) (:D model)))]
    (is (= #{0 1} (choice/wanted saved)))
    (is (= [272 19 27] (mapv count [(:states model) (:observations model) (:plans model)])))
    (doseq [k [:states :observations :actions :A :B :C :D :E :horizon :beta-prior]]
      (is (= (k example) (k model)) (str k)))
    (is (= 1 (:beta-prior model)))
    (is (= {0 24 1 3} (frequencies (get-in model [:E :weights]))))
    (is (= #{hand3 (add3 0) (add3 1)} (set (supported model))))
    (is (= 16 (count starting)))
    (is (= #{1/16} (set (map second starting))))
    (is (= 16 (count (set (map #(select-keys (first %) [:hidden :adequacy]) starting)))))
    (is (= 1 (reduce + (:D model))))
    (is (every? #(= 1 (reduce + %)) (concat (:A model) (mapcat identity (:B model)) (:C model))))))

(deftest partial-start
  ;; Example.partialStart, startsAt, firstReading and turnZero.
  (let [partial (assoc-in saved [:mission :stated] #{1})
        one {:text fixture/text :catalogue [fixture/alt]}
        model (choice/mission-model one partial unchanged 3)
        result (choice/choose-mission one partial unchanged 3)]
    (is (= #{0 1} (choice/wanted partial)))
    (is (= [{:snapshot [#{1} {:squares #{} :joinings #{} :phase :building :last nil}]
             :fit nil :review nil} nil]
           (choice/initial partial) (first (:observations model))))
    (is (= [{:row fixture/row :failed #{}}] (:eligibility model)))
    (is (= 1 (reduce + (map * (:D model) (map first (:A model))))))
    (is (= [0 0 0 0 0 0 0 0] (mapv :value (get-in result [:record :step 0 :F]))))
    (is (= :valid (get-in result [:certificate :run])))
    (is (choice/check one partial unchanged 3 result))
    (is (false? (choice/check one partial unchanged 3 (assoc result :selected [:hand-over]))))
    (is (false? (choice/check one partial unchanged 3 (assoc-in result [:record :step 0 :F 0 :value] 1))))
    (is (false? (choice/check one partial (fn [_ _] {#{0 1} 1}) 3 result)))))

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
        model (choice/mission-model {:text "" :catalogue []} state q 2)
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
  ;; supported, square and handAllowed. Two open rows can each add one
  ;; square, in either order. The third entry names a typed row.
  (let [typed (assoc-in fixture/typed-row [:hole :id] "typed")
        state (-> saved (update-in [:mission :rows] conj typed)
                  (assoc-in [:mission :want-of "typed"] #{3}))
        entries [fixture/pattern (assoc-in fixture/second-pattern [:square :then] #{0 1})
                 (assoc fixture/alt :row-id "typed")]
        model (choice/mission-model {:text fixture/text :catalogue entries} state unchanged 3)
        allowed (supported model)]
    (is (= 64 (count (:plans model))))
    (is (= #{hand3 (add3 0) (add3 1)
             [[:add-square 0] [:add-square 1] [:hand-over]]
             [[:add-square 1] [:add-square 0] [:hand-over]]}
           (set allowed)))
    (is (= {1 5 0 59} (frequencies (get-in model [:E :weights]))))
    (is (= [{:row fixture/row :failed #{}} {:row fixture/other :failed #{}}]
           (subvec (:eligibility model) 0 2)))
    (is (= #{:untyped :work} (get-in model [:eligibility 2 :failed])))
    (doseq [plan allowed [move i] plan :when (= :add-square move)]
      (let [{:keys [row failed]} (get-in model [:eligibility i])]
        (is (empty? failed))
        (is (= [row] (filter #(= (:row-id (entries i)) (get-in % [:hole :id]))
                             (get-in state [:mission :rows]))))))))

(deftest only-hand-over
  ;; handOnly, emptyCatalogue, noOpenRow and firstReading. A rejected
  ;; click is not a typing judgment. The refusal remains the latest one.
  (let [one {:text fixture/text :catalogue [fixture/pattern]}
        rejected [:rejected [:type-hole "initial"] (fixture/verdict :adequate)]]
    (doseq [[v s] [[{:text "" :catalogue []} saved]
                   [one (assoc saved :trail [[:typing fixture/refused] rejected])]
                   [one {:mission (assoc fixture/typed-two :stated #{1}) :trail []}]
                   [one (assoc-in saved [:mission :stated] #{0 1})]]]
      (let [result (choice/choose-mission v s unchanged 3)]
        (is (= [:hand-over] (:selected result)))
        (is (= [hand3] (mapv :plan (filter :allowable? (:plans result)))))
        (is (= {:lo 1 :hi 1} (:mass ((by-plan result) hand3))))
        (is (= :valid (get-in result [:certificate :run])))
        (is (every? zero? (map :value (get-in result [:record :step 0 :F]))))
        (is (choice/check v s unchanged 3 result))))))

(deftest mission-refusals
  ;; The caller must supply Q and the horizon witness ht. A malformed
  ;; entry is an input error, not an empty catalogue.
  (is (= {:refusal :missing-prediction} (choice/mission-model view saved nil 3)))
  (is (= {:refusal :invalid-horizon} (choice/mission-model view saved prediction 1)))
  (is (= {:error :malformed-entry :fields #{[:pattern]}}
         (choice/choose-mission (update-in view [:catalogue 0] dissoc :pattern)
                                saved prediction 3)))
  ;; EndPrediction is a law on the mission's facts for every build and start.
  (let [one {:text fixture/text :catalogue [fixture/pattern]}]
    (doseq [q [(fn [_ _] {#{:elsewhere} 1}) (fn [_ start] {start 1/2})
               (fn [_ start] {start 2 #{0 1} -1}) (constantly nil) (constantly {}) :no-law]]
      (let [result (choice/choose-mission one saved q 3)]
        (is (= [:model :invalid-q] (:refusal result)))
        (is (false? (choice/check one saved q 3 result)))))))
