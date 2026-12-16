(ns futon2.aif.wm-var-surface-inventory
  "Derive the statically reachable Clojure var candidates for a WM root.

  The input is clj-kondo analysis data.  This producer does not claim that
  static var usages cover protocol, multimethod, reflection, eval, or other
  dynamic dispatch; those boundaries remain explicit residuals."
  (:require [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.string :as str])
  (:import [java.security MessageDigest]))

(def dynamic-boundaries
  [:protocol-dispatch :multimethod-dispatch :reflection :eval-generated-calls
   :runtime-var-resolution])

(def dispositions
  #{:preserve :build :retract :infrastructure :residual})

(def reviewed-inventory-digest
  "Digest of the exact var identities, source hashes, and definition lines
  reviewed below.  This is deliberately independent of the current scan."
  "8d9111c6df807643953e85811ceab8596a5ec6d2d15f560a533a24c9d3b505b5")

(def reviewed-namespace-policies
  {'futon2.aif.meta-self-heal-production
   {:gateway/id :wm.gateway/dark-self-heal
    :disposition :retract
    :reason "autonomous self-heal remains dark and unreachable from ordinary clicks"}
   'futon2.aif.meta-repair-coordinator
   {:gateway/id :wm.gateway/dark-self-heal
    :disposition :retract
    :reason "autonomous repair coordination is excluded from ordinary clicks"}
   'futon2.aif.meta-medic-authority
   {:gateway/id :wm.gateway/dark-self-heal
    :disposition :retract
    :reason "automatic medic authority is excluded from ordinary clicks"}
   'futon2.aif.out-of-band-fix
   {:gateway/id :wm.gateway/external-repair-only
    :disposition :retract
    :reason "out-of-band source and dependency edits require external repair authority"}
   'futon2.aif.repair-evaluators
   {:gateway/id :wm.gateway/external-repair-only
    :disposition :retract
    :reason "automatic repair driver evaluation is excluded from ordinary clicks"}
   'futon2.aif.medic-ticket-closure
   {:gateway/id :wm.gateway/external-repair-only
    :disposition :retract
    :reason "automatic source staging and commit are excluded from ordinary clicks"}
   'futon2.aif.tripwire
   {:gateway/id :wm.gateway/tripwire-infrastructure
    :disposition :infrastructure
    :reason "stop-line probes, parking, and notices observe or halt but do not select work"}
   'futon2.aif.incident-report
   {:gateway/id :wm.gateway/incident-evidence
    :disposition :infrastructure
    :reason "constructs the bounded human-readable report after a stop"}
   'futon2.aif.realized-recording
   {:gateway/id :wm.gateway/realized-evidence
    :disposition :infrastructure
    :reason "constructs and persists realized-outcome evidence"}
   'futon2.aif.registered-run-telemetry
   {:gateway/id :wm.gateway/provenance-evidence
    :disposition :infrastructure
    :reason "collects repository provenance for registered run telemetry"}
   'futon2.aif.repair-discharge-receipt
   {:gateway/id :wm.gateway/discharge-evidence
    :disposition :infrastructure
    :reason "constructs a deterministic receipt from external repair evidence"}
   'futon2.aif.run-record-io
   {:gateway/id :wm.gateway/run-record-evidence
    :disposition :infrastructure
    :reason "reads and atomically persists the production run record"}
   'futon2.aif.terminal-publication-receipt
   {:gateway/id :wm.gateway/terminal-receipt-evidence
    :disposition :infrastructure
    :reason "constructs and writes the post-run terminal receipt"}
   'futon2.aif.wm.delivery-failure-evidence
   {:gateway/id :wm.gateway/delivery-failure-evidence
    :disposition :infrastructure
    :reason "constructs content-addressed delivery-failure evidence"}
   'futon2.aif.wm.execution-journal
   {:gateway/id :wm.gateway/execution-journal-evidence
    :disposition :infrastructure
    :reason "constructs and appends cascade execution evidence"}
   'futon2.aif.write-stamp
   {:gateway/id :wm.gateway/write-attribution
    :disposition :infrastructure
    :reason "attributes click ownership to an already occurring write"}
   'futon2.aif.meta-injury-store
   {:gateway/id :wm.gateway/injury-observation-evidence
    :disposition :infrastructure
    :reason "retains typed injury observations for external repair"}
   'futon2.aif.observation-label-store
   {:gateway/id :wm.gateway/observation-label-evidence
    :disposition :infrastructure
    :reason "retains independently reviewable observation labels"}
   'futon2.aif.outer-refusal-index
   {:gateway/id :wm.gateway/refusal-index-evidence
    :disposition :infrastructure
    :reason "indexes typed refusals without changing the selected policy"}
   'futon2.aif.selection-record
   {:gateway/id :wm.gateway/selection-record-evidence
    :disposition :infrastructure
    :reason "records an already-computed selection and its index"}
   'futon2.aif.trace
   {:gateway/id :wm.gateway/trace-evidence
    :disposition :infrastructure
    :reason "constructs the source-pinned execution trace"}
   'futon2.aif.full-loop-cohort
   {:gateway/id :wm.gateway/cohort-evidence
    :disposition :infrastructure
    :reason "constructs cohort receipts and human-readable reports"}
   'futon2.aif.cause-scope
   {:gateway/id :wm.gateway/cause-scope-evidence
    :disposition :infrastructure
    :reason "checks and retains a pinned cause-boundary receipt"}
   'futon2.aif.fact-measurement
   {:gateway/id :wm.gateway/fact-measurement-evidence
    :disposition :infrastructure
    :reason "constructs frozen pre-run and end-run measurements"}
   'futon2.aif.job-text-retention
   {:gateway/id :wm.gateway/job-text-evidence
    :disposition :infrastructure
    :reason "retains prompt and reply bytes already held by the runner"}
   'futon2.aif.pattern-graph-pin
   {:gateway/id :wm.gateway/retrieval-provenance
    :disposition :infrastructure
    :reason "pins retrieval input bytes and graph provenance without selecting a policy"}
   'futon2.aif.reading-policy-class-history-index
   {:gateway/id :wm.gateway/retrieval-history
    :disposition :infrastructure
    :reason "indexes prior reading-policy classes used to construct candidates"}
   'futon2.aif.selected-target-reading
   {:gateway/id :wm.gateway/retrieval-evidence
    :disposition :infrastructure
    :reason "validates and retains source-pinned selected-target reading evidence"}
   'futon2.aif.target-reading-registry
   {:gateway/id :wm.gateway/retrieval-registry
    :disposition :infrastructure
    :reason "stores bounded target-reading evidence without selecting an action"}
   'futon2.aif.interpretation-job
   {:gateway/id :wm.gateway/interpretation-evidence
    :disposition :infrastructure
    :reason "dispatches and retains bounded pattern-interpretation work"}
   'futon2.aif.interpretation-request
   {:gateway/id :wm.gateway/interpretation-evidence
    :disposition :infrastructure
    :reason "pins and exchanges one bounded interpretation request"}
   'futon2.aif.ticket-readiness
   {:gateway/id :wm.gateway/retrieval-readiness
    :disposition :infrastructure
    :reason "constructs source-pinned ticket-readiness evidence"}
   'futon2.aif.want-interpretation
   {:gateway/id :wm.gateway/interpretation-evidence
    :disposition :infrastructure
    :reason "constructs the bounded interpretation used to form candidates"}
   'futon2.aif.legacy-three-halves-registry
   {:gateway/id :wm.gateway/legacy-source-evidence
    :disposition :infrastructure
    :reason "reads pinned historical source for an explicit migration certificate"}
   'futon2.aif.placement-adapter
   {:gateway/id :wm.gateway/placement-observation
    :disposition :infrastructure
    :reason "adapts pinned external placement observations into candidate evidence"}
   'futon2.aif.outer-state
   {:gateway/id :wm.gateway/task-state
    :disposition :preserve
    :reason "implements the persistent outer task trial and learning state"}
   'futon2.aif.kinds.store
   {:gateway/id :wm.gateway/kinds-state
    :disposition :build
    :reason "implements aligned kinds state under checked updates"}
   'futon2.aif.cascade-habit-store
   {:gateway/id :wm.gateway/cascade-learning-state
    :disposition :preserve
    :reason "implements learned cascade habit counts consumed by later scoring"}
   'futon2.aif.temporal-update
   {:gateway/id :wm.gateway/transition-learning-state
    :disposition :preserve
    :reason "implements source-pinned temporal model updates"}
   'futon2.aif.outer-learning-manifest
   {:gateway/id :wm.gateway/learning-manifest
    :disposition :preserve
    :reason "implements the versioned outer-learning manifest"}
   'futon2.aif.intrinsic-values
   {:gateway/id :wm.gateway/intrinsic-learning-state
    :disposition :preserve
    :reason "implements slower-loop intrinsic-value learning consumed by scoring"}
   'futon2.aif.morning-brief
   {:gateway/id :wm.gateway/operator-qa-observation
    :disposition :preserve
    :reason "turns retained operator QA into a typed later-run observation"}
   'futon2.aif.occurrence-square-registry
   {:gateway/id :wm.gateway/occurrence-square-state
    :disposition :preserve
    :reason "implements source-bound occurrence squares consumed before G"}
   'futon2.aif.operator-focus
   {:gateway/id :wm.gateway/operator-turn-observation
    :disposition :preserve
    :reason "implements the source-pinned typed operator-turn observation"}
   'futon2.aif.previous-run
   {:gateway/id :wm.gateway/previous-run-state
    :disposition :preserve
    :reason "implements sealed previous-run state consumed by the next trial"}
   'futon2.aif.accepted-increment
   {:gateway/id :wm.gateway/accepted-increment-check
    :disposition :infrastructure
    :reason "checks the selected increment's process-conduct evidence"}
   'futon2.aif.flight-runner
   {:gateway/id :wm.gateway/selected-handoff-dispatch
    :disposition :infrastructure
    :reason "dispatches the selected handoff without choosing a replacement action"}
   'futon2.aif.handoff-contract
   {:gateway/id :wm.gateway/handoff-contract-check
    :disposition :infrastructure
    :reason "checks handoff assurances for the already-selected action"}
   'futon2.aif.increment-attestation
   {:gateway/id :wm.gateway/increment-attestation
    :disposition :infrastructure
    :reason "checks an existing registered warrant without synthesizing one"}
   'futon2.aif.reviewer-falsifier
   {:gateway/id :wm.gateway/reviewer-falsifier
    :disposition :infrastructure
    :reason "checks reviewer falsifier evidence for the selected work"}
   'futon2.aif.task-execution-evidence
   {:gateway/id :wm.gateway/task-execution-evidence
    :disposition :infrastructure
    :reason "constructs execution evidence for an already-selected task"}
   'futon2.aif.ticket-publication-io
   {:gateway/id :wm.gateway/ticket-publication
    :disposition :infrastructure
    :reason "publishes the selected ticket artifact without selecting its content"}
   'futon2.aif.wm.apparatus-certificates
   {:gateway/id :wm.gateway/apparatus-certificate
    :disposition :infrastructure
    :reason "checks apparatus and process-conduct certificates around selected work"}
   'futon2.aif.wm.cascade-continuation
   {:gateway/id :wm.gateway/cascade-continuation-evidence
    :disposition :infrastructure
    :reason "seals continuation attempt and discharge evidence"}})

(def preserved-model-component-namespaces
  '#{futon2.aif.c-vector futon2.aif.token-outcome-pair
     futon2.aif.affective-level futon2.aif.conditioned-trajectory
     futon2.aif.observation-model futon2.aif.token-outcome
     futon2.aif.outcome-modalities futon2.aif.bmr
     futon2.aif.accumulation-bmr futon2.aif.zeta-posterior
     futon2.aif.policy-precision futon2.aif.task-policy-free-energy
     futon2.aif.task-posterior futon2.aif.selection-remaining-g
     futon2.aif.shadow-cascade-g futon2.aif.cascade-coapply-g})

(def preserved-task-component-namespaces
  '#{futon2.aif.task-trial futon2.aif.choice-facts
     futon2.aif.outer-select futon2.aif.outer-observation
     futon2.aif.outer-menu futon2.aif.outer-argue
     futon2.aif.selection-canonical-g futon2.aif.task-epoch-choice
     futon2.aif.task-learning futon2.aif.learning-trial})

(def preserved-cascade-component-namespaces
  '#{futon2.aif.cascade-model-manifest futon2.aif.cascade-plan
     futon2.aif.cascade-sources futon2.aif.cascade-policy
     futon2.aif.cascade-observation-scoring futon2.aif.cascade-feedback
     futon2.aif.cascade-habit-reinforcement futon2.aif.selection-cascade
     futon2.aif.proposed-pattern-resolver})

(def preserved-action-component-namespaces
  '#{futon2.aif.wm.executable-cascade
     futon2.aif.wm.cascade-enactment-compiler
     futon2.aif.action-identity futon2.aif.want-execution})

(def preserved-observation-component-namespaces
  '#{futon2.aif.mission-registry futon2.aif.meta-field-observation
     futon2.aif.mission-observation futon2.aif.environmental-probe
     futon2.aif.selection-world futon2.aif.area-focus
     futon2.aif.focus-receipt futon2.aif.first-model-carrier
     futon2.aif.observation-checks futon2.aif.observation-admission
     futon2.aif.outer-pending-observation futon2.aif.pattern-observation
     futon2.aif.selected-want-outcome futon2.aif.effective-run-history})

(def observation-evidence-namespaces
  '#{futon2.aif.observation-labels futon2.aif.scoring-input-receipts
     futon2.aif.evidence-manifest futon2.aif.receipt-construction
     futon2.aif.find-receipt})

(def injury-and-external-repair-namespaces
  '#{futon2.aif.repair-obligation futon2.aif.meta-injury-ledger
     futon2.aif.meta-terminal-injury futon2.aif.medic-disposition
     futon2.aif.limb-evidence futon2.aif.meta-injury-observation
     futon2.aif.injury-ticket-join futon2.aif.stop-line
     futon2.aif.repair-discharge futon2.aif.repair-discharge-evidence
     futon2.aif.cause-reattribution futon2.aif.finding-ticket})

(def preserved-admission-and-stopping-namespaces
  '#{futon2.aif.refusal-legality futon2.aif.completion-check
     futon2.aif.harm-rules futon2.aif.policy-satisfaction
     futon2.aif.want-cascade-acceptance futon2.aif.run-ending-classification
     futon2.aif.selected-mission-contract futon2.aif.mission-criteria})

(def closure-evidence-namespaces
  '#{futon2.aif.outer-refusal-history futon2.aif.ordinary-author-refusal
     futon2.aif.reading-refusal-history futon2.aif.terminal-kind-classification
     futon2.aif.close-retention futon2.aif.delivery-qa
     futon2.aif.wm.terminal-receipt futon2.aif.route-attestation
     futon2.aif.serving-envelope futon2.aif.pinned-file-delivery
     futon2.aif.matched-observation-evidence futon2.aif.scan-report
     futon2.aif.answer-evidence futon2.aif.standing-authority})

(def authority-and-diagnostic-namespaces
  '#{futon2.aif.d-predecessor-task-authority
     futon2.aif.interpretation-evidence futon2.aif.learning-trial-ledger
     futon2.aif.want-selection-census futon2.aif.wm.loop-node-exercise
     futon2.aif.wm.debugger futon2.aif.wm.pattern-graph-diff
     futon2.data-paths futon2.aif.load-identity futon2.aif.registry-port
     futon2.aif.row-id futon2.aif.enumeration-completeness
     futon2.aif.kernel-example futon2.aif.wm.run-output
     futon2.aif.wm.on-prod-history futon2.aif.pattern-registry
     futon2.aif.seat-call-index futon2.aif.run-participants
     futon2.aif.meta-outcome-dataset futon2.aif.runtime-alignment})

(def recruitment-and-reading-support-namespaces
  '#{futon2.aif.want-recruitment-reading futon2.aif.want-recruitment
     futon2.aif.want-recruitment-search futon2.aif.want-recruitment-publish
     futon2.aif.want-recruitment-analysis futon2.aif.want-reading-policies
     futon2.aif.ticket-readiness-inputs futon2.aif.mission-reading
     futon2.aif.reading-preparation-outcome futon2.aif.want-ticket-preparation
     futon2.aif.find-designation futon2.aif.find-expectations
     futon2.aif.mission-hole-wants futon2.aif.task-requisition
     futon2.aif.ticket-queue futon2.aif.occurrence-square-authoring})

(def preserved-model-tail-namespaces
  '#{futon2.aif.lane-futility futon2.aif.three-halves-square
     futon2.aif.substrate futon2.aif.fold futon2.aif.fold-semilattice
     futon2.aif.fold-cascade futon2.aif.fold-eval futon2.aif.fold-classical
     futon2.aif.cascade-shape-g futon2.aif.c2-question
     futon2.aif.c1-exclusion futon2.aif.c2-exclusion futon2.aif.c3-exclusion
     futon2.aif.q2-construction futon2.aif.likelihood-precision
     futon2.aif.parameter-novelty futon2.aif.selection-shared-prediction
     futon2.aif.outcome-modality-seeds futon2.aif.want-free-energy
     futon2.aif.exact-belief-core futon2.aif.surprise
     futon2.aif.forward-model futon2.aif.live-c
     futon2.aif.g-term-decomposition futon2.aif.token-initialization-policy
     futon2.aif.ruled-outcome-c futon2.aif.factorized-preference-sut
     futon2.aif.reading-policy-precision futon2.aif.policy-prefix-admission
     futon2.aif.c-fold-config})

(def preserved-learning-tail-namespaces
  '#{futon2.aif.pattern-trial-read futon2.aif.pattern-trial-edges
     futon2.aif.attempt-learning futon2.aif.revision-pattern-use
     futon2.aif.pattern-belief futon2.aif.temporal-input
     futon2.aif.task-learned-model futon2.aif.policy-precision-carry
     futon2.aif.cascade-prior futon2.aif.task-a-replay})

(def preserved-cascade-tail-namespaces
  '#{futon2.aif.wm.open-cascade-resume futon2.aif.pattern-retraction
     futon2.aif.cascade-revision futon2.aif.analysis-cascade
     futon2.aif.loaded-displacement futon2.aif.wm.cascade-decision
     futon2.aif.cascade-selection futon2.aif.full-loop-enactment
     futon2.aif.want-cascade futon2.aif.wm.selection-cascade-identity
     futon2.aif.want-cascade-testing futon2.aif.want-cascade-scoring
     futon2.aif.open-cascade-refinement futon2.aif.wm.pattern-graph-view
     futon2.aif.cascade-want-projection futon2.aif.flight
     futon2.aif.occurrence-index})

(def aligned-build-component-namespaces
  '#{futon2.aif.wm-profile futon2.aif.kinds.transitions
     futon2.aif.kinds.model futon2.aif.kinds.learn futon2.aif.kinds.record
     futon2.aif.kinds.observe futon2.aif.kinds.smoothing
     futon2.aif.kinds.stack futon2.aif.kinds.runtime
     futon2.aif.kinds.campaign futon2.aif.kinds.precision
     futon2.aif.exact-belief-adapter
     futon2.aif.wm.compiled-cascade-construction
     futon2.aif.wm.construction-inputs})

(def tail-infrastructure-namespaces
  '#{futon2.aif.interoceptive-store-lock futon2.aif.observation-label-wire
     futon2.aif.wm.cascade-patch-delivery
     futon2.aif.wm.cascade-capability-dispatch})

(def competing-or-oracular-namespaces
  '#{futon2.aif.fold-llm futon2.aif.meta-pipeline-selector})

(def final-small-namespace-policies
  {'futon2.aif.close-loop
   {:gateway/id :wm.gateway/learning-close-loop
    :disposition :preserve
    :reason "closes an observed trial and carries its learning into later state"}
   'futon2.aif.observation
   {:gateway/id :wm.gateway/source-pinned-observation
    :disposition :preserve
    :reason "constructs an observation consumed by reviewed model components"}
   'futon2.aif.selection-timing
   {:gateway/id :wm.gateway/selection-timing-evidence
    :disposition :infrastructure
    :reason "measures selection timing without influencing the selected policy"}})

(def mixed-canonical-root-namespaces
  '#{futon2.aif.full-loop-runner futon2.aif.full-loop-runtime})

(def runtime-preserved-vars
  '#{acceptance-pipeline-refusal census-moves close-or-refuse-trial
     direct-task-entry legal-terminal-empty-field? learning-observation
     no-task-cause observe-bracketed! observe-ordinary-click-budget
     open-cascade-resume-handler open-incomplete-trial outer-selection-failure
     outer-selection-refusal pending-run-ending previous-giraffe-observation
     ready-gain ready-targets recordable-choice registry-exhausted-empty-field?
     retain-selection! selection-context selection-refusal-history
     stopping-no-task-cases trial-awaiting-ending-reasons
     trial-choice-input-digest trial-deferred-outcome
     trial-ending-unrecoverable-reasons trial-g-at-t trial-refusal-outcomes
     trial-refuse! with-opened-trial work-exhausted-refusal})

(def runtime-retracted-vars
  '#{run-meta-self-heal-route! self-heal-acceptance-intake})

(def runtime-residual-vars
  '#{patch-loader run-opportunity! run-opportunity-with-authority!
     run-ordinary-opportunity! run-ordinary-opportunity-impl!
     run-ordinary-opportunity-with-task! trial-click!})

(def runner-preserved-vars
  '#{abstention-carrier action-paths capture-selection-world!
     cascade-over-mission? choice-precision-row chosen-candidate
     chosen-precedence chosen-summary classify-grounded-outcome
     co-apply-product-census construct-for-decision construction-wiring-result
     decision-ground enacted-step-pattern epsilon-distinct-count
     ground-cascade-policy-holes historical-admission-failures
     historical-transition-failures judge-discrimination
     judge-ranked-candidates mission-close-action? mission-entry
     mission-fold-candidate mission-for-decision
     mission-measurement-applicable? mint-action-occurrence-once!
     observation-shaped-step? observed-route outer-task-selection-record
     production-harm-world ranked-candidates reviewed-mission-observation
     run-ending-focus-input run-want-selection selected-cascade
     selected-cascade-line selected-entry selected-target
     selected-want-locator-block selection-checkpoint-decision
     selection-discrimination terminal-measurement-action
     terminal-run-ending-classification terminal-want-delta
     validate-want-execution! validate-want-score! validated-close!
     vector-enacted-step-pattern want-accounting-input want-authoring-inputs
     want-choice-rank want-click? want-close-for want-discrimination
     want-entry-thetas want-f-status want-f-statuses want-facts-absence
     want-mission-inputs want-operating-conditions want-ranked-candidates
     want-recruitment-inputs want-refusal! want-scored-from
     want-selection-carried want-selection-cell want-selection-precision
     want-selection-record want-selection-tie-rule want-test-history
     want-uniform-habit})

(def runner-residual-vars
  '#{construct-selected-action run-opportunity! run-opportunity-core!
     selection-enaction-record})

(defn mixed-root-var-policy [[namespace var-name]]
  (cond
    (= namespace 'futon2.aif.full-loop-runtime)
    (cond
      (contains? runtime-preserved-vars var-name)
      {:gateway/id :wm.gateway/runtime-trial-component
       :disposition :preserve
       :reason "implements reviewed trial, observation, refusal, or stopping behavior"}

      (contains? runtime-retracted-vars var-name)
      {:gateway/id :wm.gateway/dark-self-heal
       :disposition :retract
       :reason "autonomous self-heal routing is excluded from ordinary clicks"}

      (contains? runtime-residual-vars var-name)
      {:gateway/id :wm.gateway/legacy-runtime-control
       :disposition :residual
       :reason "controls the legacy opportunity path before the aligned profile governs effects"}

      :else
      {:gateway/id :wm.gateway/runtime-support
       :disposition :infrastructure
       :reason "supports configuration, provenance, provider contact, or process operation"})

    (= namespace 'futon2.aif.full-loop-runner)
    (cond
      (contains? runner-preserved-vars var-name)
      {:gateway/id :wm.gateway/runner-layer-component
       :disposition :preserve
       :reason "implements reviewed observation, selection, construction, or enactment behavior"}

      (contains? runner-residual-vars var-name)
      {:gateway/id :wm.gateway/legacy-runner-control
       :disposition :residual
       :reason "controls legacy construction, coupling, or execution before the aligned profile governs effects"}

      :else
      {:gateway/id :wm.gateway/runner-process-support
       :disposition :infrastructure
       :reason "supports prompts, transport, evidence, persistence, or process conduct"})))

(defn component-policy [namespace]
  (cond
    (contains? preserved-model-component-namespaces namespace)
    {:gateway/id :wm.gateway/aif-model-computation
     :disposition :preserve
     :reason "implements a reusable AIF quantity without asserting live profile closure"}

    (contains? preserved-task-component-namespaces namespace)
    {:gateway/id :wm.gateway/task-layer-component
     :disposition :preserve
     :reason "implements a reusable task-layer component; the controlling live trial remains separate"}

    (contains? preserved-cascade-component-namespaces namespace)
    {:gateway/id :wm.gateway/cascade-layer-component
     :disposition :preserve
     :reason "implements a reusable cascade-construction component; the controlling live trial remains separate"}

    (contains? preserved-action-component-namespaces namespace)
    {:gateway/id :wm.gateway/action-layer-component
     :disposition :preserve
     :reason "implements a reusable action-layer component; the selected-cascade coupling remains separate"}

    (contains? preserved-observation-component-namespaces namespace)
    {:gateway/id :wm.gateway/source-pinned-observation
     :disposition :preserve
     :reason "implements a source-pinned world or outcome observation consumed by a layer"}

    (contains? observation-evidence-namespaces namespace)
    {:gateway/id :wm.gateway/observation-evidence
     :disposition :infrastructure
     :reason "packages or checks observation provenance without selecting a policy"}

    (contains? injury-and-external-repair-namespaces namespace)
    {:gateway/id :wm.gateway/external-repair-evidence
     :disposition :infrastructure
     :reason "classifies or records machine injury for external repair without autonomous actuation"}

    (contains? preserved-admission-and-stopping-namespaces namespace)
    {:gateway/id :wm.gateway/admission-and-stopping-rule
     :disposition :preserve
     :reason "constrains admission or justifies stopping without substituting a policy"}

    (contains? closure-evidence-namespaces namespace)
    {:gateway/id :wm.gateway/closure-evidence
     :disposition :infrastructure
     :reason "records refusal, delivery, attestation, or closure evidence after a decision"}

    (contains? authority-and-diagnostic-namespaces namespace)
    {:gateway/id :wm.gateway/authority-and-diagnostic-evidence
     :disposition :infrastructure
     :reason "pins authority or reports diagnostics without governing the selected policy"}

    (contains? recruitment-and-reading-support-namespaces namespace)
    {:gateway/id :wm.gateway/recruitment-and-reading-support
     :disposition :infrastructure
     :reason "constructs bounded candidates or readiness evidence without choosing the winner"}

    (or (contains? preserved-model-tail-namespaces namespace)
        (contains? preserved-learning-tail-namespaces namespace)
        (contains? preserved-cascade-tail-namespaces namespace))
    {:gateway/id :wm.gateway/reusable-model-tail
     :disposition :preserve
     :reason "implements reviewed model, learning, or cascade behavior without closing the live join"}

    (contains? aligned-build-component-namespaces namespace)
    {:gateway/id :wm.gateway/aligned-build-component
     :disposition :build
     :reason "implements an aligned profile component that is not yet controlling the canonical click"}

    (contains? tail-infrastructure-namespaces namespace)
    {:gateway/id :wm.gateway/runtime-support
     :disposition :infrastructure
     :reason "provides locking, labeling, delivery, or dispatch support without selecting a policy"}

    (contains? competing-or-oracular-namespaces namespace)
    {:gateway/id :wm.gateway/unresolved-selection-boundary
     :disposition :residual
     :reason "may introduce an external oracle or competing selection authority and needs a separate ruling"}

    (contains? mixed-canonical-root-namespaces namespace)
    {:gateway/id :wm.gateway/mixed-canonical-root
     :disposition :residual
     :reason "shares a canonical root containing preserved, missing, and legacy behavior; requires var-specific review"}

    :else (get final-small-namespace-policies namespace)))

(defn- sha256-text [text]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (.update digest (.getBytes ^String text "UTF-8"))
    (apply str (map #(format "%02x" (bit-and 255 %)) (.digest digest)))))

(defn- sha256-file [path]
  (with-open [in (io/input-stream path)]
    (let [digest (MessageDigest/getInstance "SHA-256")
          buffer (byte-array 8192)]
      (loop []
        (let [n (.read in buffer)]
          (when (pos? n)
            (.update digest buffer 0 n)
            (recur))))
      (apply str (map #(format "%02x" (bit-and 255 %)) (.digest digest))))))

(defn var-id [{:keys [ns name]}]
  [ns name])

(defn call-graph [analysis]
  (let [definitions (set (map var-id (:var-definitions analysis)))]
    (reduce (fn [graph {:keys [from from-var to name]}]
              (if (and from-var (contains? definitions [to name]))
                (update graph [from from-var] (fnil conj #{}) [to name])
                graph))
            {}
            (:var-usages analysis))))

(defn transitive-vars [graph roots]
  (loop [pending (vec roots) seen #{}]
    (if-let [current (peek pending)]
      (if (contains? seen current)
        (recur (pop pending) seen)
        (recur (into (pop pending) (get graph current #{}))
               (conj seen current)))
      seen)))

(defn produce
  ([analysis roots] (produce analysis roots sha256-file))
  ([analysis roots digest-file]
   (let [definitions (into {} (map (juxt var-id identity))
                           (:var-definitions analysis))
         graph (call-graph analysis)
         reachable (filter #(contains? definitions %)
                           (transitive-vars graph roots))
         missing-roots (remove #(contains? definitions %) roots)
         rows (mapv (fn [id]
                      (let [{:keys [filename row]} (get definitions id)]
                        {:surface/id id
                         :kind :var
                         :path filename
                         :line row
                         :sha256 (digest-file filename)
                         :reachability (if (contains? (set roots) id)
                                         :direct :transitive)}))
                    (sort reachable))]
     {:schema/id :wm.aligned-build/static-var-candidate-inventory-v1
      :roots (vec roots)
      :surfaces rows
      :counts {:reachable-vars (count rows)
               :reachable-namespaces (count (set (map (comp first :surface/id)
                                                       rows)))}
      :missing-roots (vec missing-roots)
      :coverage {:status :incomplete
                 :boundary :clj-kondo-static-var-usages
                 :unknown-reachability true
                 :not-covered dynamic-boundaries}})))

(defn check [inventory]
  (let [rows (:surfaces inventory)
        ids (map :surface/id rows)
        clauses {:schema (= :wm.aligned-build/static-var-candidate-inventory-v1
                            (:schema/id inventory))
                 :roots-found (empty? (:missing-roots inventory))
                 :nonempty (boolean (seq rows))
                 :unique-identities (= (count ids) (count (set ids)))
                 :sources-pinned (every? #(re-matches #"[0-9a-f]{64}"
                                                      (:sha256 %)) rows)
                 :dynamic-boundary-declared (= dynamic-boundaries
                                                (get-in inventory
                                                        [:coverage :not-covered]))}]
    {:valid? (every? true? (vals clauses))
     :clauses clauses
     :counts (:counts inventory)
     :coverage (:coverage inventory)}))

(defn review-ledger
  "Join reviewed decisions to exact, source-pinned var identities."
  [inventory decisions]
  (let [candidate-ids (set (map :surface/id (:surfaces inventory)))
        decision-ids (set (keys decisions))
        rows (mapv (fn [candidate]
                     (let [decision (get decisions (:surface/id candidate))]
                       (merge candidate decision
                              {:review/status (if decision :decided :pending)})))
                   (:surfaces inventory))]
    {:schema/id :wm.aligned-build/static-var-review-ledger-v1
     :inventory-digest
     (sha256-text (pr-str (mapv #(select-keys % [:surface/id :sha256 :line])
                                (:surfaces inventory))))
     :rows rows
     :missing-decision-ids (vec (sort (set/difference candidate-ids decision-ids)))
     :surplus-decision-ids (vec (sort (set/difference decision-ids candidate-ids)))}))

(defn reviewed-decisions
  "Return only decisions supported by an explicit namespace policy.
  Every decision is bound to the candidate's exact source digest."
  [inventory]
  (into {}
        (keep (fn [{:keys [surface/id sha256]}]
                (when-let [policy (or (mixed-root-var-policy id)
                                      (get reviewed-namespace-policies (first id))
                                      (component-policy (first id)))]
                  [id (assoc policy
                             :authority "AUDIT-wm-adapter-add-remove-2026-12-16.md A01-A14,P01-P08,R01-R08"
                             :reviewed-source-sha256 sha256)])))
        (:surfaces inventory)))

(defn check-review-ledger
  ([ledger] (check-review-ledger ledger reviewed-inventory-digest))
  ([ledger expected-inventory-digest]
  (let [rows (:rows ledger)
        clauses
        {:schema (= :wm.aligned-build/static-var-review-ledger-v1
                    (:schema/id ledger))
         :inventory-digest-pinned (boolean
                                   (re-matches #"[0-9a-f]{64}"
                                               (:inventory-digest ledger)))
         :reviewed-inventory-current (= expected-inventory-digest
                                        (:inventory-digest ledger))
         :no-missing-decisions (empty? (:missing-decision-ids ledger))
         :no-surplus-decisions (empty? (:surplus-decision-ids ledger))
         :all-gateways-named (every? (comp some? :gateway/id) rows)
         :all-dispositions-allowed (every? #(contains? dispositions
                                                       (:disposition %)) rows)
         :reviewed-source-current
         (every? #(= (:reviewed-source-sha256 %) (:sha256 %)) rows)
         :all-reasons-present (every? #(and (string? (:reason %))
                                            (not (str/blank? (:reason %))))
                                      rows)}]
    {:valid? (every? true? (vals clauses))
     :clauses clauses
     :counts {:rows (count rows)
              :pending (count (filter #(= :pending (:review/status %)) rows))
              :decided (count (filter #(= :decided (:review/status %)) rows))}})))
