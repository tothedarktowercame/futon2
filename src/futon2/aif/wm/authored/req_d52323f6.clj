(ns futon2.aif.wm.authored.req-d52323f6
  "Authored operational clauses for held executable cascade
  760b0b4f3ccc7c997863617bf5139fdac63f5632500722ec92ed2e9f4f08e5e1
  (phase :compile, requisition
  d52323f6de1cf2b2c13f80e9930ea7599f83543d805b14c2a4cebf5c76cb1024).

  These four clauses make the qualified build-state row of
  M-run-produces-its-own-brief executable: the run must retain the evidence
  behind each classification, expose unsupported classification rather than
  guessing, and report every named assessment state.  No decision is supplied
  for an occurrence outside this requisition."
  (:require [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def clauses
  {["sci-replay/a-replay-is-artifacts-not-memory" 0]
   {:operation :persist-qualified-build-state-evidence
    :capability :wm/pattern-apply
    :consumes :per-run-build-state-observations
    :produces :persisted-qualified-build-state-record
    :completion-check
    [:qualified-state-artifacts-survive-run
     "the run persists every established, stale, or declared-unestablishable build-state number together with its basis and pinned source revision"]}

   ["cascade-live/every-claim-points-at-a-source" 0]
   {:operation :attach-source-or-explicit-gap-to-build-state-claim
    :capability :wm/pattern-apply
    :consumes :qualified-build-state-claims
    :produces :source-addressable-build-state-claims
    :completion-check
    [:every-qualified-claim-carries-a-basis
     "each emitted build-state classification points to its defining evidence, or records and counts an explicit missing-source gap"]}

   ["memory/licence-to-fail" 0]
   {:operation :permit-and-record-unestablishable-build-state
    :capability :wm/pattern-apply
    :consumes :build-state-probe-results
    :produces :non-guessed-build-state-classification
    :completion-check
    [:insufficient-basis-is-not-guessed
     "when the run cannot establish a claim from observed evidence, it emits declared-unestablishable with the missing basis rather than supplying a guessed success"]}

   ["operator/name-the-assessment-dimensions-before-the-report" 0]
   {:operation :report-each-named-build-state-dimension
    :capability :wm/pattern-apply
    :consumes :instrumented-build-state-results
    :produces :dimension-complete-build-state-report
    :completion-check
    [:all-build-state-dimensions-reported
     "the same run reports established, stale, and declared-unestablishable numbers with their bases, including an explicit not-observable result for any dimension that cannot be measured"]}})

(defn decisions
  "Return this requisition's clauses only for its held cascade and phase."
  [{:keys [cascade-digest phase]}]
  (if (and (= cascade-digest
              "760b0b4f3ccc7c997863617bf5139fdac63f5632500722ec92ed2e9f4f08e5e1")
           (= phase :compile))
    clauses
    {:status :error
     :kind :patch-cascade-context-mismatch
     :cascade-digest cascade-digest
     :phase phase
     :expected-cascade-digest
     "760b0b4f3ccc7c997863617bf5139fdac63f5632500722ec92ed2e9f4f08e5e1"
     :expected-phase :compile}))
