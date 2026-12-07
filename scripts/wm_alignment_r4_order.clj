;; R4, co-application order: Lean `Proof2.CoApplicationAtMachine` states the
;; one-step transition with the declared order as an input
;; (`machineCoApplyKernelWithOrder`). Two theorems give exact masses on a
;; two-pattern fixture (both enabled at the empty state, theta 4/5 each):
;;   machineKernelWithOrder_empty_both     no order      -> mass at {a,b} = 16/25
;;   machineKernelWithOrder_pAboveQ_both   p above q     -> mass at {a,b} = 0
;; Orientation: the Clojure edge is [above below] and the unit with an enabled
;; ancestor is removed; Lean's relation `pAboveQ` removes p. The Clojure edge
;; that selects the same frontier {q} is [:q :p]. This script also runs [:p :q]
;; so the orientation is visible in the output.
;;
;;   clojure -M scripts/wm_alignment_r4_order.clj
(require '[futon2.aif.cascade-model-manifest :as model])

(def patterns
  {:p {:id :p :theta 4/5
       :guard {:status :interpreted :clauses [{:present #{} :absent #{:b}}]}
       :produces #{:a}
       :transition {:status :interpreted :produces #{:a}}}
   :q {:id :q :theta 4/5
       :guard {:status :interpreted :clauses [{:present #{} :absent #{:a}}]}
       :produces #{:b}
       :transition {:status :interpreted :produces #{:b}}}})

(defn- kernel [descent]
  (try (model/co-apply-kernel [:p :q] descent patterns #{})
       (catch Exception e {:threw (ex-message e) :data (ex-data e)})))

(let [cases [{:lean "machineKernelWithOrder_empty_both" :descent [] :at #{:a :b} :expected 16/25}
             {:lean "machineKernelWithOrder_pAboveQ_both" :descent [[:q :p]] :at #{:a :b} :expected 0}
             {:lean "frontier_pAboveQ (only q fires)" :descent [[:q :p]] :at #{:b} :expected 4/5}]
      results (for [{:keys [descent at expected] :as c} cases
                    :let [k (kernel descent) got (get k at 0)]]
                (assoc c :clojure got :agree? (and (number? got) (== expected got))))]
  (doseq [r results] (prn r))
  (println "for orientation, descent [[:p :q]] gives" (pr-str (kernel [[:p :q]])))
  (println "full kernels:" (pr-str (kernel [])) (pr-str (kernel [[:q :p]])))
  (println "cases:" (count results) "agree:" (count (filter :agree? results)))
  (shutdown-agents)
  (System/exit (if (every? :agree? results) 0 1)))
