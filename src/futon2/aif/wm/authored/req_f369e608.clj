(ns futon2.aif.wm.authored.req-f369e608
  "Operational clauses for the six compile holes in held cascade
  56fe6afaf200f7b37b616e44c3124145b92da9cb1ca95020a287c95cb041c804.

  The clauses enact the two open acceptance rows in
  futon7/holes/M-descriptive-essay-of-the-stack.md: the complete War Machine
  inventory and the essay-to-executable-simulation correspondence."
  (:require [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def clauses
  {["war-machine/inhabitation-threshold" 1]
   {:operation :exercise-complete-war-machine-surface
    :capability :wm/pattern-apply
    :consumes :declared-war-machine-component-inventory
    :produces :inhabited-war-machine-evidence
    :completion-check
    [:ordinary-work-traverses-the-complete-surface
     "an ordinary mission traverses belief, kernel, forward model, EFE, trace, regression harness, and figure pipeline, and the completeness contract retains evidence from every stage"]}

   ["war-room/wr-18-war-machine-is-demonstrated-not-hypothesised" 1]
   {:operation :demonstrate-complete-war-machine-lifecycle
    :capability :wm/pattern-apply
    :consumes :inhabited-war-machine-evidence
    :produces :ranked-mission-lifecycle-demonstration
    :completion-check
    [:war-machine-drives-real-work
     "a real queue is cleared across turns under the War Machine's own ranking, with discharges, decompositions, partials, and earned closure retained rather than inferred from a component inventory"]}

   ["war-room/second-backlog-for-continuous-exploration" 1]
   {:operation :run-completeness-backlog-continuously
    :capability :wm/pattern-apply
    :consumes :open-war-machine-completeness-obligations
    :produces :continuously-explored-completeness-record
    :completion-check
    [:standing-backlog-is-machine-worked
     "Giraffe and the War Machine rank the open completeness obligations, ask and answer cross-component questions, and retain either satisfying evidence or an honest refusal for every obligation"]}

   ["futon-theory/curry-howard-operational" 2]
   {:operation :verify-simulation-claims-by-execution
    :capability :wm/pattern-apply
    :consumes :essay-simulation-contract-and-implementation
    :produces :verified-simulation-correspondence
    :completion-check
    [:simulation-contract-executably-witnessed
     "each essay claim names its simulation invariant and output, and execution verifies the implementation and retained result before the claim enters the essay"]}

   ["war-room/wr-18-war-machine-is-demonstrated-not-hypothesised" 2]
   {:operation :ground-essay-in-demonstrated-simulation-lifecycle
    :capability :wm/pattern-apply
    :consumes :verified-simulation-correspondence
    :produces :demonstrated-essay-simulation-account
    :completion-check
    [:essay-reports-observed-war-machine-behavior
     "the essay's simulation account is derived from retained lifecycle traces and outputs of a real ranked outing, rather than expected behavior or illustrative data"]}

   ["writing-coherence/render-what-you-describe" 2]
   {:operation :render-executable-simulation-outputs
    :capability :wm/pattern-apply
    :consumes :demonstrated-essay-simulation-account
    :produces :inspectable-simulation-output-rendering
    :completion-check
    [:described-simulation-is-rendered
     "the essay renders the relevant executable outputs beside the claims they support, with enough trace context to compare each rendering to observed simulation behavior"]}})

(defn decisions
  "Return this requisition's hole decisions only for its held cascade phase."
  [{:keys [cascade-digest phase]}]
  (if (and (= cascade-digest
              "56fe6afaf200f7b37b616e44c3124145b92da9cb1ca95020a287c95cb041c804")
           (= phase :compile))
    clauses
    {:status :error
     :kind :patch-cascade-context-mismatch
     :cascade-digest cascade-digest
     :phase phase}))
