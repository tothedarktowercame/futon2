(require '[futon3c.diagramprover.causal.open-theory :as ot]
         '[futon3c.diagramprover.causal.scm :as scm]
         '[clojure.pprint :as pp]
         '[clojure.set :as set])

(def squares
  [{:id :evidence-anchors :pattern "agent/evidence-over-assertion"
    :because "Evidence transforms agent output from trust me to check this."
    :mechanisms {"reading-grounded" "reading-step-stated and mission-anchors-present"
                 "runtime-alignment-witnessed" "runtime-checks-installed and mission-anchors-present"}
    :inputs ["reading-step-stated" "mission-anchors-present" "runtime-checks-installed"]
    :interface [:reading-grounded :runtime-alignment-witnessed]}
   {:id :state-grain :pattern "cascade-construction/choose-the-grain-where-state-lives"
    :because "The cascade has to be scored and enacted; the gate has to enforce the per-item rule anyway."
    :mechanisms {"blend-run-joined" "blend-content-defined and run-grain-chosen"}
    :inputs ["blend-content-defined" "run-grain-chosen"] :interface [:blend-run-joined]}
   {:id :runtime-falsifier :pattern "contracts/every-entry-has-a-falsifier"
    :because "The certificate's worth is the set of wrong implementations it rules out."
    :mechanisms {"alignment-falsifiable" "runtime-alignment-witnessed and mismatch-fixtures-pass"}
    :inputs ["mismatch-fixtures-pass"]
    :interface [:runtime-alignment-witnessed :alignment-falsifiable]}
   {:id :one-score-levels :pattern "aif/hierarchical-and-temporal-depth"
    :because "Each level has its own quantities; no quantity does duty at two levels at once."
    :mechanisms {"one-cascade-score" "october-score-kept and september-chain-adapter-only"}
    :inputs ["october-score-kept" "september-chain-adapter-only"] :interface [:one-cascade-score]}
   {:id :inhabit-reading :pattern "war-machine/inhabitation-threshold"
    :because "The war machine exists only when it is inhabited."
    :mechanisms {"reading-on-click" "reading-grounded and click-path-reading-installed"}
    :inputs ["click-path-reading-installed"] :interface [:reading-grounded :reading-on-click]}
   {:id :one-choice-owner :pattern "proof-coherence/one-owner-per-displayed-chain"
    :because "A chain is read as a continuous transformation of one expression."
    :mechanisms {"one-authoritative-route" "reading-on-click and old-choice-path-deleted"}
    :inputs ["old-choice-path-deleted"] :interface [:reading-on-click :one-authoritative-route]}
   {:id :benefit-currency :pattern "aif/currency-before-merge"
    :because "A merged score with no exchange rate optimizes an accident of scale, not a judgment."
    :mechanisms {"multi-benefit-rule-justified" "multi-benefit-statement-written and joint-model-assumptions-stated"}
    :inputs ["multi-benefit-statement-written" "joint-model-assumptions-stated"]
    :interface [:multi-benefit-rule-justified]}
   {:id :admission-boundary :pattern "pattern-coherence/scope-boundaries"
    :because "Clear boundaries prevent category errors."
    :mechanisms {"admission-rule-bounded" "open-unlinked-admitted and closed-items-excluded"}
    :inputs ["open-unlinked-admitted" "closed-items-excluded"] :interface [:admission-rule-bounded]}
   {:id :bounded-retry :pattern "self-heal/retry-only-the-repaired-phase"
    :because "A retry of an unchanged boundary repeats the failure and costs a click."
    :mechanisms {"retry-policy-safe" "one-retry-implemented and transient-failure-evidence"}
    :inputs ["one-retry-implemented" "transient-failure-evidence"] :interface [:retry-policy-safe]}
   {:id :pause-fixture :pattern "musn/pause-backtrace"
    :because "A pause is a debugger breakpoint; backtrace makes it debuggable."
    :mechanisms {"selection-breakpoint-verified" "breakpoint-fixture-run and zero-dispatch-observed"}
    :inputs ["breakpoint-fixture-run" "zero-dispatch-observed"] :interface [:selection-breakpoint-verified]}])

(def wants
  [{:id :want-1 :mechanisms {"want-1-closed" "reading-grounded"} :interface [:reading-grounded]}
   {:id :want-2 :mechanisms {"want-2-closed" "blend-run-joined"} :interface [:blend-run-joined]}
   {:id :want-3 :mechanisms {"want-3-closed" "one-cascade-score"} :interface [:one-cascade-score]}
   {:id :want-4 :mechanisms {"want-4-closed" "reading-on-click"} :interface [:reading-on-click]}
   {:id :want-5 :mechanisms {"want-5-closed" "one-authoritative-route"} :interface [:one-authoritative-route]}
   {:id :want-6 :mechanisms {"want-6-closed" "alignment-falsifiable"} :interface [:alignment-falsifiable]}
   {:id :want-7 :mechanisms {"want-7-closed" "multi-benefit-rule-justified"} :interface [:multi-benefit-rule-justified]}
   {:id :want-8 :mechanisms {"want-8-closed" "admission-rule-bounded"} :interface [:admission-rule-bounded]}
   {:id :want-9 :mechanisms {"want-9-closed" "retry-policy-safe"} :interface [:retry-policy-safe]}
   {:id :want-10 :mechanisms {"want-10-closed" "selection-breakpoint-verified"} :interface [:selection-breakpoint-verified]}])

(defn theory [{:keys [id mechanisms inputs interface]}]
  (ot/theory id mechanisms :inputs inputs :interface interface))
(def theories (mapv theory (concat squares wants)))
(def glued (ot/glue theories))
(assert (:glued? glued) (pr-str glued))
(def model (scm/validate (:dag glued)))
(def owners (:owners glued))

(def applied
  (vec (for [t (mapv theory squares)
             :let [makes (set (keys (:mechanisms t))) reads (set (map :from (:arrows t)))]]
         {:square (:id t) :needs (into (sorted-set) (set/difference reads makes))
          :makes (into (sorted-set) makes)})))
(def order-edges
  (vec (distinct (for [a applied n (:needs a) :let [from (owners n)]
                       :when (and from (not= from (:square a)))]
                   {:from from :to (:square a) :on n}))))
(def defaults (zipmap (:exogenous model) (repeat false)))
(defn world [m] (scm/evaluate model (merge defaults m)))
(def plan-as-written
  {:reading-step-stated true :mission-anchors-present true :runtime-checks-installed true
   :blend-content-defined true :run-grain-chosen true :mismatch-fixtures-pass true
   :october-score-kept true :september-chain-adapter-only true :click-path-reading-installed true
   :old-choice-path-deleted true :multi-benefit-statement-written true
   :joint-model-assumptions-stated false :open-unlinked-admitted true :closed-items-excluded true
   :one-retry-implemented true :transient-failure-evidence false
   :breakpoint-fixture-run true :zero-dispatch-observed true})
(def plan-adjusted (assoc plan-as-written
                          :joint-model-assumptions-stated true
                          :transient-failure-evidence true))
(defn parents [v] (sort (map :from (filter #(= v (:to %)) (get-in glued [:dag :arrows])))))
(defn trace [v]
  (if-let [o (owners v)]
    {:var v :by o :from (mapv trace (parents v))}
    {:var v :done-or-must-turn-out-so true}))
(def want-vars (mapv #(keyword (str "want-" % "-closed")) (range 1 11)))
(def traces (into (sorted-map) (map (fn [v] [v (trace v)]) want-vars)))
(def but-for-action
  (into (sorted-map) (for [a (keys plan-adjusted)]
                       [a (select-keys (world (update plan-adjusted a not)) want-vars)])))
(def but-for-square
  (into (sorted-map)
        (for [s squares :let [off (zipmap (map keyword (keys (:mechanisms s))) (repeat false))]]
          [(:id s) (select-keys (scm/evaluate model (merge defaults plan-adjusted) off) want-vars)])))
(def refused
  {:during-construction []
   :deliberate-probes
   {:two-makers (select-keys (ot/glue (conj theories (ot/theory :rival {"reading-on-click" "rival-input"}
                                                               :interface [:reading-on-click])))
                             [:glued? :reason :details])
    :undeclared (select-keys (ot/glue (conj theories (ot/theory :eager {"announcement" "reading-on-click"})))
                             [:glued? :reason :details])
    :cycle (select-keys (ot/glue (conj theories
                                      (ot/theory :cycle-a {"cycle-x" "cycle-y"}
                                                 :interface [:cycle-x :cycle-y])
                                      (ot/theory :cycle-b {"cycle-y" "cycle-x"}
                                                 :interface [:cycle-x :cycle-y])))
                        [:glued? :reason :details])}})
(def out
  {:schema :wm/glued-squares-example-v0 :stop "5b" :by "codex-1" :target "E-final-plop-before-next-click"
   :squares (mapv #(select-keys % [:id :pattern :because :mechanisms]) squares)
   :glued {:owners owners :inputs (:inputs glued)} :applied applied :order-edges order-edges
   :worlds {:plan-as-written (select-keys (world plan-as-written) want-vars)
            :plan-adjusted (select-keys (world plan-adjusted) want-vars)}
   :traces traces :but-for-action but-for-action :but-for-square but-for-square :refused-joins refused})
(spit (first *command-line-args*) (with-out-str (pp/pprint out)))
(pp/pprint (dissoc out :traces :but-for-action :but-for-square :squares))
