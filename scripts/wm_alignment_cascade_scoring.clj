;; The want schedule used below has want value 0 for some outcomes. Lean's WantFreeEnergy.WantEffect
;; admits values in [0,1] since mathlib4 7f5e33b692 and states this schedule as clickWantSchedule;
;; click_terminal_chance proves the 7/40 computed here.
;; Refusals (mathlib4 c76b89a01f), run below through the same compare-at-horizon:
;;   cyclicCandidate_refuses                 Lean cyclicContainment      Clojure :cyclic-containment      same reason
;;   missingInterpretationCandidate_refuses  Lean missingInterpretation  Clojure :invalid-co-application  both refuse; the Clojure
;;       rejects the candidate's shape before scoring, so the reason names differ
;;   alignmentCandidate_zeroWant_refuses     Lean inadmissibleRisk       Clojure :invalid-class-preference both refuse; the Clojure
;;       rejects an all-zero preference when the model is validated, so compare-at-horizon cannot reach the scorer's
;;       zero-chance branch with this input. zeroWantSchedule is not a schedule a click produces.
;; The script fails if any of the three is scored, or if the Clojure reason changes from the one written here.
;; Same accepted input, same whole score:
;; WantFreeEnergyIndexed.scoreCascadeCoNIndexed' versus production compare-at-horizon.
;; (Until 2026-12-07 this header named WantFreeEnergy.scoreCascadeCoN', which takes one observation kernel
;; and cannot take the two per-step kernels a_1, a_2 below. The indexed scorer can.)
;; Each compared value is a theorem in DarkTower.WarMachine.WantFreeEnergyIndexed (mathlib4 375a2da4d4):
;;   want-term       alignment_last_stepG (last step) and clickObservationFamily_step_before_last (step 1 is 0)
;;   ambiguity       alignment_last_ambiguity (last step); step 1 is 0 by the same before-last theorem
;;   novelty         alignmentCandidate_totalNovelty = 11/24
;;   want-law-total  alignmentCandidate_score = .ok (log(40/7) - 11/24), with the two-step state law derived
;;                   from coKernel (alignment_prediction_two_mass)
;; The risk-law total printed at the end is not a compared row and has no theorem.
;; The G sum equals the fixed-kernel totalG' with one likelihood on a clocked state
;; (WantFreeEnergyClocked.totalG_clocked_eq_indexed, mathlib4 6d903ec3d9). Not proved: the same for the outer
;; scorer with its refusals.
;;
;; Candidate (H=2), starting q0 = point {}:
;;   p: needs {}, produces {x}, theta=1/2, counts (1,1)
;;   q: needs {x}, produces {y}, theta=1/2, counts (2,1), descent p -> q.
;; Production tokens carry their target: x=["T" :x], y=["T" :y].
;; Therefore q1 = {{} 1/2, {x} 1/2} and
;;           q2 = {{} 1/4, {x} 1/2, {x,y} 1/4}.
;;
;; Production A is cascade-shape-g/class-emission-model with target "T",
;; universe {x,y}, acceptance {y}, H=2 and target class :focused.  Written as
;; the Lean observation kernels a_tau : State -> EndingClass:
;;   a_1(s) = point(:ending/not-yet-evaluated) for every s;
;;   a_2(s) = point(:focused) if y in s, else point(:stop-the-line).
;; Both kernels are deterministic, so each row entropy is 0 and
;; CascadeEFE.ambiguity is exactly 0 at both steps.
;;
;; Production reads class-emission-model's time-indexed class-preference as
;; the Lean WantEffect w_tau:
;;   w_1(not-yet-evaluated)=1;
;;   w_2(focused)=11/20, w_2(related)=7/20,
;;       w_2(unrelated)=1/20, w_2(stop-the-line)=1/20.
;; Thus Q1=point(not-yet), chance1=1 and wantTerm1=0.
;; Q2={focused 1/4, stop-the-line 3/4}, so
;;   chance2 = 1/4*11/20 + 3/4*1/20 = 7/40
;;   total want = -log(7/40) = log(40/7).
;;
;; PatternThetaNovelty.novelty_eq gives novelty(a,b)=1/(2(a+b)).
;; At tau=0 only p is enabled: 1/4.  At tau=1 p is enabled with mass 1/2
;; and q with mass 1/2: 1/2*1/4 + 1/2*1/6 = 5/24.
;; totalNovelty=11/24. Therefore
;;   scoreCascadeCoNIndexed' = log(40/7) + 0 - 11/24
;;                    = 1.2846359717252898...
;;
;; Risk-law contrast under the same time-indexed normalized C:
;;   risk1=0
;;   risk2=1/4*log(5/11) + 3/4*log(15)
;;   scoreCascadeCoN = risk2 + 0 - 11/24
;;                   = 1.3755899774022566...
;; The want-law values are the theorems listed at the top; the risk-law contrast is worked by hand.
;;
;; This check DOES NOT exercise nonzero ambiguity. Production accepts only
;; deterministic :class-emission for this whole-score boundary; the separate
;; C3 stochastic fixture established that a stochastic A is refused with
;; :class-observation-required.

(require '[clojure.pprint :as pp]
         '[futon2.aif.cascade-coapply-g :as co]
         '[futon2.aif.cascade-shape-g :as shape])

(def tolerance 1.0e-12)
(def target "T")
(def x [target :x])
(def y [target :y])

(defn pattern [id present produces theta]
  {:id id :theta theta :produces produces
   :guard {:status :interpreted :operator :and
           :clauses [{:present present :absent #{}}]}
   :transition {:status :interpreted :operator :union :produces produces}})

(def candidate
  {:kind :cascade-candidate :id :two-step :target target
   :precedence {:co-apply
                {:units [:p :q] :descent [[:p :q]]
                 :patterns {:p (pattern :p #{} #{x} 1/2)
                            :q (pattern :q #{x} #{y} 1/2)}}}})

(def model
  (shape/class-emission-model
   target #{x y} #{y} 2 :focused
   {:status :synthetic :source "C3 score accepted fixture"}))

(def options
  {:horizon-steps 2
   :pattern-counts {:two-step {:p [1 1] :q [2 1]}}
   :observation-model model
   :prediction-context {:occurrence-id "C3-score-b" :tau 2}
   :cascade-spec {:want #{y} :evidence #{} :zeroed #{}}})

(def production-result
  (co/compare-at-horizon {:cascade-belief {#{} 1}} [candidate] options))

(when-not (and (vector? production-result)
               (= :scored (:status (first production-result))))
  (binding [*out* *err*]
    (println "Production scorer refused:" (pr-str production-result)))
  (shutdown-agents)
  (System/exit 1))

(def entry (first production-result))
(def steps (get-in entry [:certificate :steps]))

(def expected-want (Math/log (double 40/7)))
(def expected-ambiguity 0.0)
(def expected-novelty 11/24)
(def expected-total (- expected-want expected-novelty))
(def expected-risk
  (+ (* 1/4 (Math/log (double 5/11)))
     (* 3/4 (Math/log 15.0))))
(def expected-risk-total (- expected-risk expected-novelty))

(def actual-want (reduce + 0.0 (map :want-term steps)))
(def actual-ambiguity (get-in entry [:certificate :g-terms :ambiguity]))
(def actual-novelty (get-in entry [:certificate :g-terms :expected-information-gain]))
(def actual-total (:G-efe entry))

(defn close? [a b]
  (< (Math/abs (- (double a) (double b))) tolerance))

(def rows
  (mapv (fn [[term expected actual]]
          {:term term :lean expected :clojure actual
           :difference (Math/abs (- (double expected) (double actual)))
           :agree? (close? expected actual)})
        [[:want-term expected-want actual-want]
         [:ambiguity expected-ambiguity actual-ambiguity]
         [:novelty expected-novelty actual-novelty]
         [:want-law-total expected-total actual-total]]))

(defn refusal-of [cand opts]
  (let [r (co/compare-at-horizon {:cascade-belief {#{} 1}} [cand] opts)]
    (if (map? r)
      (let [refusal (:refusal (first (:candidates r)))]
        (or (:reason refusal) (:kind refusal)))
      :scored)))

(def t0 [target 0])
(def t1 [target 1])

(def refusal-rows
  (mapv (fn [[theorem lean expected-clojure actual]]
          {:theorem theorem :lean lean :clojure actual
           :same-reason? (= (name lean) (name actual))
           :agree? (= expected-clojure actual)})
        [['cyclicCandidate_refuses :cyclic-containment :cyclic-containment
          (refusal-of
           {:kind :cascade-candidate :id :two-cycle :target target
            :precedence {:co-apply
                         {:units [:up :down] :descent [[:up :down] [:down :up]]
                          :patterns {:up (pattern :up #{t0} #{t1} 1)
                                     :down (pattern :down #{t1} #{t0} 1)}}}}
           (assoc options
                  :pattern-counts {:two-cycle {:up [1 1] :down [1 1]}}
                  :observation-model
                  (shape/class-emission-model
                   target #{t0 t1} #{t0} 2 :focused
                   {:status :synthetic :source "R5 cyclic refusal fixture"})))]
         ['missingInterpretationCandidate_refuses :missing-interpretation :invalid-co-application
          (refusal-of (update-in candidate [:precedence :co-apply] dissoc :patterns) options)]
         ['alignmentCandidate_zeroWant_refuses :inadmissible-risk :invalid-class-preference
          (refusal-of candidate
                      (assoc options :observation-model
                             (update model :class-preference
                                     (fn [by-step]
                                       (into {} (map (fn [[k m]] [k (zipmap (keys m) (repeat 0))]) by-step))))))]]))

;; Second accepted candidate (mathlib4 secondCandidate_score): one pattern, H=1, theta 3/4, counts (3,1).
;; Lean theorems: secondCandidate_chance = 17/40, secondCandidate_ambiguity = 0,
;; secondCandidate_totalNovelty = 1/8, secondCandidate_score = .ok (log(40/17) - 1/8).
(def second-result
  (co/compare-at-horizon
   {:cascade-belief {#{} 1}}
   [{:kind :cascade-candidate :id :one-step-three-quarters :target target
     :precedence {:co-apply {:units [:p] :descent []
                             :patterns {:p (pattern :p #{} #{y} 3/4)}}}}]
   {:horizon-steps 1
    :pattern-counts {:one-step-three-quarters {:p [3 1]}}
    :observation-model (shape/class-emission-model
                        target #{x y} #{y} 1 :focused
                        {:status :synthetic :source "C-R5-second fixture"})
    :prediction-context {:occurrence-id "C-R5-second" :tau 1}
    :cascade-spec {:want #{y} :evidence #{} :zeroed #{}}}))

(def second-rows
  (if (and (vector? second-result) (= :scored (:status (first second-result))))
    (let [e (first second-result)]
      (mapv (fn [[term expected actual]]
              {:term term :lean expected :clojure actual
               :difference (Math/abs (- (double expected) (double actual)))
               :agree? (close? expected actual)})
            [[:second/want-term (Math/log (double 40/17))
              (reduce + 0.0 (map :want-term (get-in e [:certificate :steps])))]
             [:second/ambiguity 0.0 (get-in e [:certificate :g-terms :ambiguity])]
             [:second/novelty 1/8 (get-in e [:certificate :g-terms :expected-information-gain])]
             [:second/total (- (Math/log (double 40/17)) 1/8) (:G-efe e)]]))
    [{:term :second/total :lean :scored :clojure second-result :agree? false}]))

(def result
  {:candidate :two-step :horizon 2 :tolerance tolerance
   :rows rows :second-rows second-rows :refusals refusal-rows :risk-law-total expected-risk-total
   :class-predictions (mapv :prediction steps)
   :all-agree? (and (every? :agree? rows) (every? :agree? second-rows) (every? :agree? refusal-rows))})

(defn print-row [{:keys [term lean clojure agree?]}]
  (println (format "%-16s Lean %-22s Clojure %-22s %s"
                   (name term) (pr-str lean) (pr-str clojure)
                   (if agree? "agree" "DISAGREEMENT"))))

(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do
    (doseq [row rows] (print-row row))
    (doseq [row second-rows] (print-row row))
    (doseq [{:keys [theorem lean clojure same-reason? agree?]} refusal-rows]
      (println (format "%-40s Lean %-24s Clojure %-26s %s"
                       (str theorem) (pr-str lean) (pr-str clojure)
                       (cond (not agree?) "DISAGREEMENT"
                             same-reason? "both refuse, same reason"
                             :else "both refuse, reasons differ"))))
    (println (format "want-law total: %.16f" (double expected-total)))
    (println (format "risk-law total: %.16f" (double expected-risk-total)))
    (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))

(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
