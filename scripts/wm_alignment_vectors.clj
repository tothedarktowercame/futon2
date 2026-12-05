(ns wm-alignment-vectors
  "Executable same-input vectors from the War Machine Lean witnesses.
  This is a report, not a production adapter; rows marked cannot-be-given are
  retained because changing either side would conceal an alignment gap."
  (:require [clojure.pprint :as pp]
            [clojure.string :as str]
            [futon2.aif.cascade-coapply-g :as co]
            [futon2.aif.cascade-model-manifest :as manifest]
            [futon2.aif.cascade-shape-g :as shape]
            [futon2.aif.observation-model :as om]))

(defn want-chance [prediction preference]
  (#'om/want-chance prediction preference))

(def rung-want {:none 1/10 :available 1/5 :used 2/5 :witnessed 7/10 :realised 1})
(def uniform-rung (zipmap (keys rung-want) (repeat 1/5)))
(defn climb-push [q]
  (let [next-rung {:none :available :available :used :used :witnessed
                   :witnessed :realised :realised :realised}]
    (reduce-kv (fn [m rung p]
                 (if (= rung :realised)
                   (update m rung (fnil + 0) p)
                   (-> m
                       (update rung (fnil + 0) (* p 1/2))
                       (update (next-rung rung) (fnil + 0) (* p 1/2)))))
               {} q)))

(defn pattern [id present absent produces]
  {:id id :theta 1 :produces produces
   :guard {:status :interpreted :operator :and
           :clauses [{:present present :absent absent}]}
   :transition {:status :interpreted :operator :union :produces produces}})

(def p1 (pattern :p1 #{} #{} #{0 1}))
(def p2 (pattern :p2 #{0 1} #{} #{2}))
(def p3 (pattern :p3 #{} #{2} #{0}))
(def chain {:kind :cascade-candidate :id :chain :target "Lean fixture"
            :precedence {:co-apply {:units [:p1 :p2]
                                    :descent [[:p1 :p2]]
                                    :patterns {:p1 p1 :p2 p2}}}})
(def cyclic-candidate (assoc-in chain [:precedence :co-apply :descent]
                                [[:p1 :p2] [:p2 :p1]]))

(defn rollout [candidate belief n]
  (let [{:keys [units descent patterns]} (get-in candidate [:precedence :co-apply])]
    (nth (iterate (fn [q]
                    (reduce-kv
                     (fn [acc state mass]
                       (reduce-kv #(update %1 %2 (fnil + 0) (* mass %3))
                                  acc (manifest/co-apply-kernel units descent patterns state)))
                     {} q)) belief) n)))

(def one-pattern {:kind :cascade-candidate :id :one :target "Lean fixture"
                  :precedence {:co-apply {:units [:p] :descent []
                                          :patterns {:p (pattern :p #{} #{} #{:x})}}}})

(defn row [quantity lean inputs lean-value clj-var clj-value]
  {:quantity quantity :lean-declaration lean :inputs inputs :lean-value lean-value
   :clojure-var clj-var :clojure-value clj-value
   :agree? (if (= lean-value clj-value) :exact :differ)})
(defn cannot [quantity lean inputs lean-value clj-var reason]
  {:quantity quantity :lean-declaration lean :inputs inputs :lean-value lean-value
   :clojure-var clj-var :clojure-value :cannot-be-given
   :agree? :cannot-be-given :reason reason})

(def rows
  [(row "want chance" "WantFreeEnergyWitness.chance_nine_in_ten"
        "q={true 9/10,false 1/10}; want={true 9/10,false 1/10}" 41/50
        "futon2.aif.observation-model/want-chance"
        (want-chance {true 9/10 false 1/10} {true 9/10 false 1/10}))
   (row "want chance" "WantFreeEnergyWitness.chance_certain"
        "q=point true; same want" 9/10 "futon2.aif.observation-model/want-chance"
        (want-chance {true 1 false 0} {true 9/10 false 1/10}))
   (row "want chance" "WantFreeEnergyWitness.chance_mix_half"
        "q={realised 1/2,none 1/2}; rungWant" 11/20 "futon2.aif.observation-model/want-chance"
        (want-chance {:realised 1/2 :none 1/2} rung-want))
   (row "want chance" "WantFreeEnergyWitness.chance_uniform"
        "uniform five rungs; rungWant" 12/25 "futon2.aif.observation-model/want-chance"
        (want-chance uniform-rung rung-want))
   (row "want chance after transition" "WantFreeEnergyWitness.chance_uniform_climb"
        "uniform five rungs pushed through climb theta=1/2; rungWant" 57/100
        "futon2.aif.observation-model/want-chance"
        (want-chance (climb-push uniform-rung) rung-want))
   (cannot "Bayesian posterior" "WantFreeEnergyWitness.b17_noTrace_realised"
           "prior 1/4; likelihood 1/5 versus 4/5; observed realised" 3/34
           "futon2.aif.observation-model/want-chance"
           "The click var accepts a prediction and preference distribution, not a prior/likelihood observation update.")
   (row "beta novelty" "PatternThetaNovelty.balanced_fires_example (history [true,false])"
        "Beta(1,1) plus one fire and one non-fire" 1/8
        "futon2.aif.cascade-coapply-g/beta-novelty" (co/beta-novelty [2 2]))
   (row "beta novelty" "PatternThetaNovelty.balanced_fires_example (empty history)"
        "Beta(1,1), no observations" 1/4 "futon2.aif.cascade-coapply-g/beta-novelty"
        (co/beta-novelty [1 1]))
   (row "total novelty" "CascadeCoApplyGNovelty.onePattern_totalNovelty_less"
        "one enabled pattern; counts [1,1]; point empty; H=1" 1/4
        "futon2.aif.cascade-coapply-g/expected-novelty"
        (co/expected-novelty one-pattern {:p [1 1]} {#{} 1}))
   (row "total novelty" "CascadeCoApplyGNovelty.onePattern_totalNovelty_more"
        "one enabled pattern; counts [2,1]; point empty; H=1" 1/6
        "futon2.aif.cascade-coapply-g/expected-novelty"
        (co/expected-novelty one-pattern {:p [2 1]} {#{} 1}))
   (row "guard" "CascadeTransition.fixture_p3_enabled_at_empty (theta=1)"
        "p3 requires nothing, forbids token 2; state empty" true
        "futon2.aif.cascade-model-manifest/guard-holds?" (boolean (manifest/guard-holds? p3 #{})))
   (row "guard" "CascadeTransition.fixture_p3_not_enabled_at_two (theta=1)"
        "same p3; state {2}" false "futon2.aif.cascade-model-manifest/guard-holds?"
        (boolean (manifest/guard-holds? p3 #{2})))
   (row "co-application transition" "CascadeTransition.fixture_rollout_two_one"
        "p1 produces {0,1}; p2 needs {0,1} and produces {2}; two steps" 1
        "futon2.aif.cascade-model-manifest/co-apply-kernel"
        (get (rollout chain {#{} 1} 2) #{0 1 2} 0))
   (row "co-application transition" "CascadeTransition.fixture_same_precedence_chain"
        "same precedence chain and point empty; two steps" 1
        "futon2.aif.cascade-model-manifest/co-apply-kernel"
        (get (rollout chain {#{} 1} 2) #{0 1 2} 0))
   (row "containment cycle refusal" "Proof2.ContainmentOrder.twoPatternCycleIsNotAcyclic"
        "descent p1->p2 and p2->p1" :cyclic-containment
        "futon2.aif.cascade-coapply-g/compare-at-horizon"
        (let [opts {:horizon-steps 1 :pattern-counts {:chain {:p1 [1 1] :p2 [1 1]}}
                    :observation-model (shape/class-emission-model
                                        "Lean fixture" #{0 1 2} #{2} 1 :focused
                                        {:status :synthetic :source "Lean containment fixture"})
                    :prediction-context {:occurrence-id "alignment-vector" :tau 1}
                    :cascade-spec {:want #{2} :evidence #{} :zeroed #{}}}
              r (co/compare-at-horizon {:cascade-belief {#{} 1}} [cyclic-candidate] opts)]
          (or (get-in r [:candidates 0 :refusal :reason]) (:reason r))))
   (row "ambiguity" "AmbiguityWitness.pointMassAmbiguity"
        "point mass observation distribution" 0.0 "futon2.aif.observation-model/entropy"
        (double (om/entropy {:seen 1})))
   (cannot "whole click score" "no concrete scoreCascadeCo'/scoreCascadeCoN'/compareAtHorizon theorem"
           "missing Lean worked example" :missing-test-vector
           "futon2.aif.cascade-coapply-g/compare-at-horizon"
           "No scoped Lean theorem supplies a concrete whole-score expected value.")])

(def columns [:quantity :lean-declaration :inputs :lean-value :clojure-var :clojure-value :agree?])
(defn cell [x] (-> (pr-str x) (str/replace "|" "\\|")))
(defn markdown [rs]
  (str "| " (str/join " | " (map name columns)) " |\n"
       "|" (str/join "|" (repeat (count columns) "---")) "|\n"
       (apply str (for [r rs]
                    (str "| " (str/join " | " (map #(cell (get r %)) columns)) " |\n")))))

(defn -main [& args]
  (let [m (apply hash-map args)]
    (print (markdown rows))
    (when-let [p (get m "--edn")]
      (spit p (with-out-str (pp/pprint rows))))
    (when-let [p (get m "--table")]
      (spit p (markdown rows)))
    (flush)
    (shutdown-agents)
    (System/exit (if (some #(= :differ (:agree? %)) rows) 1 0))))

(apply -main *command-line-args*)
