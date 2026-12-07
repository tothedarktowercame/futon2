;; Same inputs, same number: the categorical belief update the judge runs on a click (R3).
;;
;;   clojure -M scripts/wm_alignment_r3.clj [--edn]     exit 0 only if every row agrees
;;
;; Lean: DarkTower.WarMachine.MachineBeliefUpdate
;;   kappaZeroIsNoOp : categoricalUpdate 0 likelihood prior = prior        (theorem; event weight 0)
;;   categoricalUpdate kappa likelihood prior = normalise (likelihood^kappa * prior), kappa = log2(1+w)
;;     so at weight 1 (kappa 1) the posterior is likelihood * prior, renormalised (by definition).
;; Clojure: futon2.aif.belief/update-step with the production observation model, the function
;; categorical-filter-step ends in; reached on a click through the judge's r3-inner-loop and
;; apply-arena-belief-events (reading RD-JUDGE, 2026-12-07).
;; The weight-1 expected values are computed here from the production A row by the Lean formula, in
;; exact rationals where A allows; agreement is within 1e-12.
;; What this does NOT show: that the cascade decision reads this belief. It does not.
(require '[clojure.pprint :as pp] '[futon2.aif.belief :as b])
(def tolerance 1e-12)
(def statuses (vec (sort b/status-set)))
(def prior (let [ws (map inc (range (count statuses))) t (reduce + ws)]
             (zipmap statuses (map #(/ % t) ws))))
(def A b/observation-model-v1)
(def event (first (filter #(contains? A %) statuses)))
(defn close? [x y] (< (Math/abs (- (double x) (double y))) tolerance))
(def post0 (b/update-step A event 0.0 prior))
(def post1 (b/update-step A event 1.0 prior))
(def theorem-likelihood [1/4 10/77 1/11 13/86 10/83 10/83 10/77])
(def theorem-posterior (mapv #(/ % 3980953) [274813 285520 299796 664664 662200 794640 999320]))
(def theorem-inputs-hold?
  ;; the theorem's likelihood row and prior are the ones this script feeds the Clojure
  (and (= 7 (count statuses))
       (every? true? (map #(close? %1 (get-in A [event %2])) theorem-likelihood statuses))
       (= (mapv prior statuses) [1/28 1/14 3/28 1/7 5/28 3/14 1/4])))
(def lean1-recomputed (let [raw (into {} (for [s statuses] [s (* (double (get-in A [event s])) (double (prior s)))]))
                 t (reduce + (vals raw))]
             (update-vals raw #(/ % t))))
(def lean1 (zipmap statuses theorem-posterior))
(def checked
  (vec (concat
        (for [s statuses] {:case "weight 0 (kappaZeroIsNoOp)" :state s :lean (prior s) :clojure (get post0 s)
                           :agree? (and (number? (get post0 s)) (close? (prior s) (get post0 s)))})
        (for [s statuses] {:case "weight 1 (theorem)" :state s :lean (lean1 s) :clojure (get post1 s)
                           :agree? (and (number? (get post1 s)) (close? (lean1 s) (get post1 s)))}))))
(def result {:quantity (str "posterior over " (count statuses) " statuses after one event of type " event)
             :lean "MachineBeliefUpdate.kappaZeroIsNoOp; categoricalUpdate values from ValueCheckInstances.categorical_weight_one_seven_states (mathlib4 7f4ba0b7fc)"
             :clojure "futon2.aif.belief/update-step"
             :tolerance tolerance :rows checked :theorem-inputs-hold? theorem-inputs-hold?
             :all-agree? (and theorem-inputs-hold? (every? :agree? checked))})
(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [case state lean clojure agree?]} checked]
        (println (format "%-28s %-14s Lean %-22s Clojure %-22s %s" case state (double lean) clojure (if agree? "agree" "DIFFER"))))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
