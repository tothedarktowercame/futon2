;; Same inputs, same number: the habit prior E over a menu of policies (R15, habit part only).
;;
;;   clojure -M scripts/wm_alignment_r15.clj [--edn]     exit 0 only if every row agrees
;;
;; Lean: DarkTower.WarMachine.R15HabitPrior.policyHabitPrior state menu policy
;;         = policyAlpha state policy / totalAlpha state menu          (duplicate-free menu)
;;       Lean alpha of a policy corresponds to (runtime enactment count + default alpha 1).
;;       No Lean theorem states a number for this input; the expected values below are the
;;       definition worked by hand: alphas (3, 2) give 3/5 and 2/5; alphas (1, 1, 4) give 1/6, 1/6, 2/3.
;; Clojure: futon2.aif.cascade-prior/habit-masses, reached on a click through
;;       select-action-cascades -> prepare-selection-inputs -> cascade-habit-store/attach-state
;;       (reading RD-R15, 2026-12-07).
;; What this does NOT show: anything else R15 asks for (nested slow loop, focus distance, temporal
;; discount: none is reached on a click), or that E changes the enacted cascade (strict minimum G).
(require '[clojure.pprint :as pp] '[futon2.aif.cascade-prior :as cp])
(def tolerance 1e-12)
(defn cascade [id] {:mission "m" :shown [id] :semilattice []})
(defn masses [counts-by-id menu-ids]
  (let [cs (mapv cascade menu-ids)
        counts (into {} (for [[id n] counts-by-id :when (pos? n)] [(cp/policy-key (cascade id)) n]))
        state (assoc (cp/initial-state) :counts counts :samples (reduce + 0 (vals counts)))]
    (cp/habit-masses state cs)))
(def cases
  [{:name "counts 2,1"          :counts {"p1" 2 "p2" 1}        :menu ["p1" "p2"]      :lean [3/5 2/5]}
   {:name "counts 2,1 reversed" :counts {"p1" 2 "p2" 1}        :menu ["p2" "p1"]      :lean [2/5 3/5]}
   {:name "counts 0,0,3"        :counts {"p1" 0 "p2" 0 "p3" 3} :menu ["p1" "p2" "p3"] :lean [1/6 1/6 2/3]}])
(def checked
  (vec (for [{:keys [counts menu lean] :as c} cases
             :let [clj (masses counts menu)]]
         (assoc c :clojure clj
                :agree? (and (= (count clj) (count lean))
                             (every? true? (map #(< (Math/abs (- (double %1) (double %2))) tolerance) lean clj)))))))
(def result {:quantity "habit prior E over a duplicate-free menu, default alpha 1"
             :lean "R15HabitPrior.policyHabitPrior; theorems DarkTower.WarMachine.ValueCheckInstances.habit_counts_two_one, _two_one_reversed, _zero_zero_three (alpha = 1 + count is set in the theorem inputs), mathlib4 94544d32a3"
             :clojure "futon2.aif.cascade-prior/habit-masses"
             :tolerance tolerance :rows checked :all-agree? (every? :agree? checked)})
(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [name lean clojure agree?]} checked]
        (println (format "%-20s Lean %-16s Clojure %s  %s" name (pr-str lean) (pr-str clojure) (if agree? "agree (1e-12)" "DIFFER"))))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
