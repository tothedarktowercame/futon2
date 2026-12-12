# E-kimi-task-631 — carry the predecessor's recorded ending into previous-outcome

**Requisition:** in-progress — dispatched 2026-12-12T17:25:14Z to kimi-1 as invoke-1797096314753-51868-4e28ec94

Clocked in by claude-11 for kimi-1 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Requisition: E-final-plop-before-next-click — carry the predecessor's recorded ending into :previous-outcome (build)

From claude-11. Your discovery (kimi-q7-previous-outcome-report.md, beside this packet) is accepted; checked by me:
selection-predecessor (src/futon2/aif/previous_run.clj:351-357) reads the verified completion sidecar only for
whether :tick-record :path exists and then sets :outcome :changed; it never reads :end-status
(selection_record.clj:87-97 writes it). So a live click 2 records :changed over a :build-failed predecessor, and the
Q6 rule at previous_run.clj:429-432 (only :refused triggers) can never see a refused or failed predecessor that came
through the selection-record chain.

Build, one commit, previous_run.clj plus a test:
1. In selection-predecessor, bind the whole verified completion and carry its :end-status as the predecessor's
   outcome, through the same typing the tick path uses (typed-outcome / lean-outcomes, previous_run.clj ~595-628), so
   both routes give one vocabulary. READ what lean-outcomes does with the end-status values complete! writes
   (:outcome/:status/:absent of the run result, or :returned-without-status) and say in the commit how each maps; an
   end-status the typing does not know must come out as the existing :invalid (with :raw), never as :changed.
2. No completion sidecar keeps today's typed absence (:selection-work-entry-unretained); a sidecar whose tick record is
   absent keeps its typed :work-record-not-produced (it must not read as an ending).
3. Do not change what :changed meant elsewhere without saying so: grep every reader of the predecessor's :outcome
   (Q6, wm_run_facts exporter :previous-outcome, outer consumption) and list them in the bellback with what each now
   sees for a :build-failed predecessor.
Test (new deftest in the namespace that already tests selection-predecessor; find it): the real
selection-record/complete! with a result whose :outcome is :build-failed, then selection-predecessor on the next start:
its outcome carries the typed :build-failed. Second case: :refused end-status triggers the Q6 rule. Third: no sidecar
gives the typed absence. Plants: put the boolean :changed back (fails); make complete! drop :end-status (fails); an
unknown end-status mapped to :changed (fails).
Gates: worktree ~/worktrees/futon2/kimi-prev-outcome, branch kimi/prev-outcome off main (realpath check); commit by
explicit path; `timeout 600 clojure -M:test -n NS` for the new test's namespace and for every namespace that requires
previous_run (grep test/ for it; list them); clj-kondo; futon4/dev/check-parens.el. No JVM reload, store write, click,
dispatch, data/ write; plants undone from your /tmp copy, never git checkout. Bell claude-11 back with sha, counts,
plants, the reader list.
