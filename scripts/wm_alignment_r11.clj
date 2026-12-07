;; Same inputs, same result: the shared-budget arbiter of R11, in Lean and in Clojure.
;;
;;   clojure -M scripts/wm_alignment_r11.clj          prints the table, exit 0 only if every row agrees
;;   clojure -M scripts/wm_alignment_r11.clj --edn    the same as data
;;
;; Lean: DarkTower.WarMachine.EngineeringBudgetArbiter (mathlib4 darktower). Every expected value below is a
;; named theorem there: root_nine_two_agent_result and the nine refuses_* theorems. Nothing is worked by hand.
;; The module is an engineering invariant: no literature passage states the allocation rule.
;; Clojure: futon2.aif.hierarchical-budget/arbitrate, called directly (pure).
;; What this does NOT show:
;;  - that a click calls the arbiter. It does not (RD-R11).
;;  - the tie rule. Lean picks max utility, then min cost, then lexical ids over ALL feasible portfolios; the
;;    Clojure prunes a cost/utility frontier at each node and breaks ties there. No instance has a tie.
;;  - nested hierarchies (only root + two leaves), utilities closer than the Clojure's 1e-9 threshold.
;;  - the correspondence of the Lean's flattened input with the Clojure tree, beyond these ten cases. Each
;;    refusal case below is the tree mutation codex-5's report gives for the theorem.
(require '[clojure.pprint :as pp] '[clojure.string :as str] '[futon2.aif.hierarchical-budget :as hb])
(def root-nine
  {:id :root :budget 9
   :children [{:id :agent-a :budget 6
               :proposals [{:id :a-expensive :cost 6 :utility 10} {:id :a-compact :cost 3 :utility 7}]}
              {:id :agent-b :budget 6
               :proposals [{:id :b-expensive :cost 6 :utility 9} {:id :b-compact :cost 3 :utility 6}]}]})
(defn refusal-kind [msg]
  (cond (str/includes? msg "node needs an :id") :missing-node-id
        (str/includes? msg ":budget") :invalid-budget
        (str/includes? msg "exactly one of") :invalid-node-shape
        (str/includes? msg ":selection-limit") :invalid-selection-limit
        (str/includes? msg "proposal needs an :id") :missing-proposal-id
        (str/includes? msg ":cost") :invalid-proposal-cost
        (str/includes? msg ":utility") :invalid-proposal-utility
        (str/includes? msg "Duplicate node") :duplicate-node-id
        (str/includes? msg "Duplicate proposal") :duplicate-proposal-id
        :else [:unrecognised msg]))
(defn run [h]
  (try (let [r (hb/arbitrate h)]
         {:selected (:selected-ids r) :cost (rationalize (:total-cost r)) :utility (rationalize (:total-utility r))
          :usage (update-vals (:node-usage r) rationalize)})
       (catch clojure.lang.ExceptionInfo e
         (if (= :invalid-budget-hierarchy (:failure-kind (ex-data e))) (refusal-kind (ex-message e)) [:other (ex-data e)]))))
(def cases
  [{:lean "root_nine_two_agent_result" :input root-nine
    :expect {:selected #{:a-compact :b-expensive} :cost 9 :utility 16 :usage {:root 9 :agent-a 3 :agent-b 6}}}
   {:lean "refuses_missing_node_id" :input (dissoc root-nine :id) :expect :missing-node-id}
   {:lean "refuses_invalid_budget" :input (assoc root-nine :budget -1) :expect :invalid-budget}
   {:lean "refuses_invalid_node_shape" :input (assoc root-nine :proposals []) :expect :invalid-node-shape}
   {:lean "refuses_invalid_selection_limit" :input (assoc-in root-nine [:children 0 :selection-limit] 2) :expect :invalid-selection-limit}
   {:lean "refuses_missing_proposal_id" :input (update-in root-nine [:children 0 :proposals 1] dissoc :id) :expect :missing-proposal-id}
   {:lean "refuses_invalid_proposal_cost" :input (assoc-in root-nine [:children 0 :proposals 1 :cost] -1) :expect :invalid-proposal-cost}
   {:lean "refuses_invalid_proposal_utility" :input (update-in root-nine [:children 0 :proposals 1] dissoc :utility) :expect :invalid-proposal-utility}
   {:lean "refuses_duplicate_node_id" :input (assoc-in root-nine [:children 0 :id] :root) :expect :duplicate-node-id}
   {:lean "refuses_duplicate_proposal_id" :input (assoc-in root-nine [:children 1 :proposals 0 :id] :a-compact) :expect :duplicate-proposal-id}])
(def checked (mapv #(let [c (run (:input %))] (assoc (dissoc % :input) :clojure c :agree? (= c (:expect %)))) cases))
(def result {:quantity "R11: shared-budget arbitration, one accepted hierarchy and nine refusals"
             :lean "DarkTower.WarMachine.EngineeringBudgetArbiter: root_nine_two_agent_result, refuses_*"
             :clojure "futon2.aif.hierarchical-budget/arbitrate"
             :rows checked :all-agree? (every? :agree? checked)})
(if (some #{"--edn"} *command-line-args*)
  (pp/pprint result)
  (do (doseq [{:keys [lean expect clojure agree?]} checked]
        (println (format "%-34s Lean %s\n%-34s Clojure %s  %s" lean (pr-str expect) "" (pr-str clojure) (if agree? "agree" "DIFFER"))))
      (println (if (:all-agree? result) "all agree" "DISAGREEMENT"))))
(shutdown-agents)
(System/exit (if (:all-agree? result) 0 1))
