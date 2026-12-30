(ns futon2.aif.wm-var-surface-inventory-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm-var-surface-inventory :as vars]))

(def pin (apply str (repeat 64 "a")))

(def analysis
  {:var-definitions [{:ns 'wm.entry :name 'run! :filename "entry.clj" :row 1}
                     {:ns 'wm.a :name 'choose :filename "a.clj" :row 2}
                     {:ns 'wm.b :name 'act :filename "b.clj" :row 3}
                     {:ns 'wm.unused :name 'other :filename "unused.clj" :row 4}]
   :var-usages [{:from 'wm.entry :from-var 'run! :to 'wm.a :name 'choose}
                {:from 'wm.a :from-var 'choose :to 'wm.b :name 'act}
                {:from 'wm.unused :from-var 'other :to 'wm.b :name 'act}]})

(deftest derives-only-the-static-transitive-var-surface
  (let [inventory (vars/produce analysis [['wm.entry 'run!]] (constantly pin))
        ids (set (map :surface/id (:surfaces inventory)))]
    (is (= #{['wm.entry 'run!] ['wm.a 'choose] ['wm.b 'act]} ids))
    (is (= {:reachable-vars 3 :reachable-namespaces 3}
           (:counts inventory)))
    (is (:valid? (vars/check inventory)))
    (is (= :incomplete (get-in inventory [:coverage :status])))
    (is (true? (get-in inventory [:coverage :unknown-reachability])))))

(deftest missing-root-refuses-the-candidate-inventory
  (let [inventory (vars/produce analysis [['wm.missing 'run!]] (constantly pin))
        result (vars/check inventory)]
    (is (false? (:valid? result)))
    (is (false? (get-in result [:clauses :roots-found])))
    (is (false? (get-in result [:clauses :nonempty])))))

(deftest planted-dynamic-call-is-not-misreported-as-static-closure
  (let [with-dynamic (update analysis :var-usages conj
                             {:from 'wm.entry :from-var 'run!
                              :to 'wm.dynamic :name 'chosen-at-runtime})
        inventory (vars/produce with-dynamic [['wm.entry 'run!]]
                                (constantly pin))]
    (is (not (contains? (set (map :surface/id (:surfaces inventory)))
                        ['wm.dynamic 'chosen-at-runtime])))
    (is (some #{:runtime-var-resolution}
              (get-in inventory [:coverage :not-covered])))))

(deftest var-review-ledger-is-an-exact-source-bound-join
  (let [inventory (vars/produce analysis [['wm.entry 'run!]] (constantly pin))
        id ['wm.entry 'run!]
        decision {:gateway/id :wm.gateway/task-selection
                  :disposition :preserve
                  :reason "computes the selected task"
                  :reviewed-source-sha256 pin}
        complete-decisions
        (into {} (map (fn [{:keys [surface/id sha256]}]
                        [id (assoc decision :reviewed-source-sha256 sha256)]))
              (:surfaces inventory))
        good (vars/review-ledger inventory complete-decisions)
        missing (vars/review-ledger inventory (dissoc complete-decisions id))
        surplus (vars/review-ledger inventory
                                    (assoc complete-decisions
                                           ['wm.unseen 'surplus] decision))
        stale (vars/review-ledger inventory
                                  (assoc-in complete-decisions
                                            [id :reviewed-source-sha256]
                                            (apply str (repeat 64 "b"))))]
    (is (:valid? (vars/check-review-ledger good (:inventory-digest good))))
    (is (= {:rows 3 :pending 0 :decided 3}
           (:counts (vars/check-review-ledger good (:inventory-digest good)))))
    (is (false? (get-in (vars/check-review-ledger missing
                                                   (:inventory-digest good))
                        [:clauses :no-missing-decisions])))
    (is (false? (get-in (vars/check-review-ledger surplus
                                                   (:inventory-digest good))
                        [:clauses :no-surplus-decisions])))
    (is (false? (get-in (vars/check-review-ledger stale
                                                   (:inventory-digest good))
                        [:clauses :reviewed-source-current])))))

(deftest dark-repair-vars-are-retracted-without-classifying-neighbours
  (let [repair {:surface/id ['futon2.aif.meta-self-heal-production 'run!]
                :sha256 pin}
        external {:surface/id ['futon2.aif.out-of-band-fix 'apply!]
                  :sha256 pin}
        injury {:surface/id ['futon2.aif.meta-injury-store 'observe!]
                :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [repair external injury]})]
    (is (= :retract
           (get-in decisions [(:surface/id repair) :disposition])))
    (is (= :wm.gateway/external-repair-only
           (get-in decisions [(:surface/id external) :gateway/id])))
    (is (= pin
           (get-in decisions [(:surface/id repair)
                              :reviewed-source-sha256])))
    (is (= :infrastructure
           (get-in decisions [(:surface/id injury) :disposition])))))

(deftest evidence-only-vars-are-infrastructure-not-decision-authorities
  (let [tripwire {:surface/id ['futon2.aif.tripwire 'observe!]
                  :sha256 pin}
        trace {:surface/id ['futon2.aif.trace 'trace-record]
               :sha256 pin}
        decision {:surface/id ['futon2.aif.outer-select 'select]
                  :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [tripwire trace decision]})]
    (is (= :infrastructure
           (get-in decisions [(:surface/id tripwire) :disposition])))
    (is (= :wm.gateway/trace-evidence
           (get-in decisions [(:surface/id trace) :gateway/id])))
    (is (= :preserve
           (get-in decisions [(:surface/id decision) :disposition])))))

(deftest retrieval-support-forms-candidates-without-becoming-a-selector
  (let [reading {:surface/id ['futon2.aif.selected-target-reading 'read!]
                 :sha256 pin}
        interpretation {:surface/id ['futon2.aif.interpretation-request 'request!]
                        :sha256 pin}
        selector {:surface/id ['futon2.aif.outer-select 'select]
                  :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [reading interpretation selector]})]
    (is (= :infrastructure
           (get-in decisions [(:surface/id reading) :disposition])))
    (is (= :wm.gateway/interpretation-evidence
           (get-in decisions [(:surface/id interpretation) :gateway/id])))
    (is (= :preserve
           (get-in decisions [(:surface/id selector) :disposition])))))

(deftest learning-and-observation-state-retains-its-audited-disposition
  (let [task-state {:surface/id ['futon2.aif.outer-state 'save!]
                    :sha256 pin}
        kinds-state {:surface/id ['futon2.aif.kinds.store 'update!]
                     :sha256 pin}
        operator-turn {:surface/id ['futon2.aif.operator-focus 'observe]
                       :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [task-state kinds-state operator-turn]})]
    (is (= :preserve
           (get-in decisions [(:surface/id task-state) :disposition])))
    (is (= :build
           (get-in decisions [(:surface/id kinds-state) :disposition])))
    (is (= :wm.gateway/operator-turn-observation
           (get-in decisions [(:surface/id operator-turn) :gateway/id])))))

(deftest process-conduct-checks-cannot-substitute-an-action
  (let [handoff {:surface/id ['futon2.aif.handoff-contract 'check]
                 :sha256 pin}
        dispatch {:surface/id ['futon2.aif.flight-runner 'run-flight!]
                  :sha256 pin}
        action {:surface/id ['futon2.aif.want-execution 'execute!]
                :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [handoff dispatch action]})]
    (is (= :infrastructure
           (get-in decisions [(:surface/id handoff) :disposition])))
    (is (= :wm.gateway/selected-handoff-dispatch
           (get-in decisions [(:surface/id dispatch) :gateway/id])))
    (is (= :preserve
           (get-in decisions [(:surface/id action) :disposition])))))

(deftest three-layer-components-are-preserved-without-claiming-the-live-join
  (let [task {:surface/id ['futon2.aif.task-trial 'open]
              :sha256 pin}
        cascade {:surface/id ['futon2.aif.cascade-plan 'construct]
                 :sha256 pin}
        action {:surface/id ['futon2.aif.want-execution 'execute!]
                :sha256 pin}
        root {:surface/id ['futon2.aif.full-loop-runtime 'run-opportunity!]
              :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [task cascade action root]})]
    (is (= :wm.gateway/task-layer-component
           (get-in decisions [(:surface/id task) :gateway/id])))
    (is (= :wm.gateway/cascade-layer-component
           (get-in decisions [(:surface/id cascade) :gateway/id])))
    (is (= :wm.gateway/action-layer-component
           (get-in decisions [(:surface/id action) :gateway/id])))
    (is (= :residual
           (get-in decisions [(:surface/id root) :disposition])))))

(deftest observations-are-preserved-and-their-packaging-is-infrastructure
  (let [world {:surface/id ['futon2.aif.meta-field-observation 'observe]
               :sha256 pin}
        outcome {:surface/id ['futon2.aif.selected-want-outcome 'observe]
                 :sha256 pin}
        receipt {:surface/id ['futon2.aif.scoring-input-receipts 'seal]
                 :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [world outcome receipt]})]
    (is (= :preserve
           (get-in decisions [(:surface/id world) :disposition])))
    (is (= :wm.gateway/source-pinned-observation
           (get-in decisions [(:surface/id outcome) :gateway/id])))
    (is (= :infrastructure
           (get-in decisions [(:surface/id receipt) :disposition])))))

(deftest injury-state-routes-to-external-repair-without-actuation
  (let [injury {:surface/id ['futon2.aif.meta-injury-ledger 'record!]
                :sha256 pin}
        discharge {:surface/id ['futon2.aif.repair-discharge 'check]
                   :sha256 pin}
        actuator {:surface/id ['futon2.aif.meta-self-heal-production 'run!]
                  :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [injury discharge actuator]})]
    (is (= :infrastructure
           (get-in decisions [(:surface/id injury) :disposition])))
    (is (= :wm.gateway/external-repair-evidence
           (get-in decisions [(:surface/id discharge) :gateway/id])))
    (is (= :retract
           (get-in decisions [(:surface/id actuator) :disposition])))))

(deftest stopping-rules-are-preserved-while-closure-receipts-are-infrastructure
  (let [stop-test {:surface/id ['futon2.aif.completion-check 'complete?]
                   :sha256 pin}
        legality {:surface/id ['futon2.aif.refusal-legality 'legal?]
                  :sha256 pin}
        receipt {:surface/id ['futon2.aif.wm.terminal-receipt 'emit]
                 :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [stop-test legality receipt]})]
    (is (= :preserve
           (get-in decisions [(:surface/id stop-test) :disposition])))
    (is (= :wm.gateway/admission-and-stopping-rule
           (get-in decisions [(:surface/id legality) :gateway/id])))
    (is (= :infrastructure
           (get-in decisions [(:surface/id receipt) :disposition])))))

(deftest post-hoc-alignment-report-is-evidence-not-a-governing-check
  (let [reporter {:surface/id ['futon2.aif.runtime-alignment 'assess]
                  :sha256 pin}
        authority {:surface/id ['futon2.aif.d-predecessor-task-authority 'check]
                   :sha256 pin}
        runtime-root {:surface/id ['futon2.aif.full-loop-runtime 'run-opportunity!]
                      :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [reporter authority runtime-root]})]
    (is (= :infrastructure
           (get-in decisions [(:surface/id reporter) :disposition])))
    (is (= :wm.gateway/authority-and-diagnostic-evidence
           (get-in decisions [(:surface/id authority) :gateway/id])))
    (is (= :residual
           (get-in decisions [(:surface/id runtime-root) :disposition])))))

(deftest recruitment-support-populates-the-roster-without-selecting-the-winner
  (let [search {:surface/id ['futon2.aif.want-recruitment-search 'search]
                :sha256 pin}
        readiness {:surface/id ['futon2.aif.ticket-readiness-inputs 'read]
                   :sha256 pin}
        selector {:surface/id ['futon2.aif.outer-select 'select]
                  :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [search readiness selector]})]
    (is (= :infrastructure
           (get-in decisions [(:surface/id search) :disposition])))
    (is (= :wm.gateway/recruitment-and-reading-support
           (get-in decisions [(:surface/id readiness) :gateway/id])))
    (is (= :preserve
           (get-in decisions [(:surface/id selector) :disposition])))))

(deftest tail-components-distinguish-preserve-build-and-infrastructure
  (let [model {:surface/id ['futon2.aif.exact-belief-core 'update]
               :sha256 pin}
        aligned {:surface/id ['futon2.aif.kinds.runtime 'process-shadow]
                 :sha256 pin}
        support {:surface/id ['futon2.aif.interoceptive-store-lock 'with-lock]
                 :sha256 pin}
        injected-fold {:surface/id ['futon2.aif.fold-llm 'llm-fold]
                       :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [model aligned support injected-fold]})]
    (is (= :preserve
           (get-in decisions [(:surface/id model) :disposition])))
    (is (= :build
           (get-in decisions [(:surface/id aligned) :disposition])))
    (is (= :infrastructure
           (get-in decisions [(:surface/id support) :disposition])))
    (is (= :preserve
           (get-in decisions [(:surface/id injected-fold) :disposition])))))

(deftest dormant-meta-selector-helpers-are-not-a-second-selection-authority
  (let [helper {:surface/id ['futon2.aif.meta-pipeline-selector
                             'pipeline-membership]
                :sha256 pin}
        decisions (vars/reviewed-decisions {:surfaces [helper]})]
    (is (= :infrastructure
           (get-in decisions [(:surface/id helper) :disposition])))
    (is (= :wm.gateway/runtime-support
           (get-in decisions [(:surface/id helper) :gateway/id])))))

(deftest small-tail-closes-without-classifying-the-mixed-runtime-roots
  (let [close {:surface/id ['futon2.aif.close-loop 'close]
               :sha256 pin}
        timing {:surface/id ['futon2.aif.selection-timing 'measure]
                :sha256 pin}
        root {:surface/id ['futon2.aif.full-loop-runner 'run]
              :sha256 pin}
        decisions (vars/reviewed-decisions {:surfaces [close timing root]})]
    (is (= :preserve
           (get-in decisions [(:surface/id close) :disposition])))
    (is (= :infrastructure
           (get-in decisions [(:surface/id timing) :disposition])))
    (is (= :infrastructure
           (get-in decisions [(:surface/id root) :disposition])))))

(deftest mixed-canonical-roots-are-classified-without-being-cleared
  (let [runner {:surface/id ['futon2.aif.full-loop-runner 'construct-selected-action]
                :sha256 pin}
        runtime {:surface/id ['futon2.aif.full-loop-runtime 'run-opportunity!]
                 :sha256 pin}
        inventory {:surfaces [runner runtime]}
        decisions (vars/reviewed-decisions inventory)
        ledger (vars/review-ledger inventory decisions)
        result (vars/check-review-ledger ledger (:inventory-digest ledger))]
    (is (= #{:residual} (set (map :disposition (vals decisions)))))
    (is (:valid? result))
    (is (= {:rows 2 :pending 0 :decided 2} (:counts result)))))

(deftest a-current-looking-source-hash-cannot-refresh-the-reviewed-inventory
  (let [row {:surface/id ['wm.entry 'run!]
             :sha256 pin :line 1}
        decision {:gateway/id :wm.gateway/task-selection
                  :disposition :preserve
                  :reason "reviewed fixture"
                  :reviewed-source-sha256 pin}
        ledger (vars/review-ledger {:surfaces [row]}
                                   {(:surface/id row) decision})
        result (vars/check-review-ledger ledger)]
    (is (re-matches #"[0-9a-f]{64}" (:inventory-digest ledger)))
    (is (false? (:valid? result)))
    (is (false? (get-in result [:clauses :reviewed-inventory-current])))))

(deftest runtime-root-review-keeps-legacy-control-red
  (let [trial {:surface/id ['futon2.aif.full-loop-runtime 'trial-g-at-t]
               :sha256 pin}
        legacy {:surface/id ['futon2.aif.full-loop-runtime 'run-opportunity!]
                :sha256 pin}
        self-heal {:surface/id ['futon2.aif.full-loop-runtime
                                'run-meta-self-heal-route!]
                   :sha256 pin}
        support {:surface/id ['futon2.aif.full-loop-runtime 'file-sha256]
                 :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [trial legacy self-heal support]})]
    (is (= :preserve
           (get-in decisions [(:surface/id trial) :disposition])))
    (is (= :residual
           (get-in decisions [(:surface/id legacy) :disposition])))
    (is (= :retract
           (get-in decisions [(:surface/id self-heal) :disposition])))
    (is (= :infrastructure
           (get-in decisions [(:surface/id support) :disposition])))))

(deftest runner-review-preserves-layer-helpers-but-keeps-coupling-red
  (let [selection {:surface/id ['futon2.aif.full-loop-runner
                                'outer-task-selection-record]
                   :sha256 pin}
        coupling {:surface/id ['futon2.aif.full-loop-runner
                               'selection-enaction-record]
                  :sha256 pin}
        conduct {:surface/id ['futon2.aif.full-loop-runner 'reviewer-prompt]
                 :sha256 pin}
        decisions (vars/reviewed-decisions
                   {:surfaces [selection coupling conduct]})]
    (is (= :preserve
           (get-in decisions [(:surface/id selection) :disposition])))
    (is (= :residual
           (get-in decisions [(:surface/id coupling) :disposition])))
    (is (= :infrastructure
           (get-in decisions [(:surface/id conduct) :disposition])))))
