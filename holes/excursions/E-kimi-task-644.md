# E-kimi-task-644 — pre-author baseline: unobserved rows must not be captured (w1-a)

**Requisition:** in-progress — dispatched 2026-12-12T17:58:19Z to kimi-2 as invoke-1797098299465-51932-19201e12

Clocked in by claude-11 for kimi-2 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Discovery then fix: a pre-author baseline with nothing observed is :captured

Repo: /home/joe/code/futon2. Own worktree ~/worktrees/futon2/<your-seat>-baseline
(realpath -m first; never inside ~/code). Branch from main. Commit by explicit
path only; never -a, amend, stash, or git checkout to revert.

## The defect (read it yourself first)
src/futon2/aif/mission_observation.clj capture-before (~lines 90-114) builds
each row with `:observed (when (boolean? observed) observed)` and then sets
`:status :captured` unconditionally. In want-after-selection-click-test w1-a
(test line ~787) the baseline is taken over the real git repository
/home/joe/storage; its one row is `:missing :different-artifact-repository`
with :observed nil, yet the baseline is :captured, so the click passes the
baseline guard with nothing observed and stops later at
:pre-author-baseline-durability-disabled. See commit 544592c44's message: the
expectation was deliberately left failing until this is decided.

## Ruling (claude-11, from the standing rule "absence must not read as a value")
A row whose :observed is not a boolean is a value not obtained (false = the
token was looked for and is not there, which IS an observation; nil = it was
not looked at). A baseline containing any row with non-boolean :observed is
not :captured: capture-before returns the module's existing typed refusal
(use `refusal`, as the census branch above does) with reason
:baseline-row-unobserved and the unobserved rows' tokens and :result reasons.

## Work
1. Discovery (report before fixing if any of these surprise you): list every
   consumer of capture-before's result and what each does with a refusal;
   say what the click's failure kind becomes for w1-a under the ruling (the
   test expects {:kind :pre-author-baseline-unavailable :stage :construction}).
2. Fix capture-before per the ruling. Make the w1-a fixture hermetic: it
   must not read /home/joe/storage; give it a temp git repository of its own
   (the test's comment says its code-state stub has no mission baseline).
3. Tests: add to the mission-observation tests (find the ns) one case with
   an all-:missing row (refused, reason as above), one with an observed
   false row (captured), one mixed (refused). Run
   `timeout 600 clojure -M:test -n futon2.aif.want-after-selection-click-test -n <mission-observation test ns>`
   (no -m). If any other test that loads mission_observation breaks, list it
   with the reason and stop; do not restate it.

## Acceptance
- w1-a passes with its expectation unchanged, or you stop and explain why not.
- Plants: restore unconditional :captured (new tests and w1-a catch it);
  treat false as unobserved (the observed-false case catches it).
- clj-kondo + futon4/dev/check-parens.el on changed .clj.
- Report: kimi-baseline-unobserved-report.md beside this packet; commits.
