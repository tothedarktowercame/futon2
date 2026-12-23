# Note: how we build the War Machine mirrors what it does

Status: notes made a priori on 2026-12-23 at Joe's request, without reading the
Git log. Nothing here has been checked against the code or the history. To be
taken up again at a suitable point, probably for the paper. Companion to
`RELEASE-NOTES-wm-spec.md`.

## Joe's statement (2026-12-23, dictated)

The machine deals with a specification, which it does by double squares; then
with a build plan, which it keeps up to date with action semantics; then it
delivers working code, which it demos. That mirrors the Lean, Hazel, Clojure,
clicks progression we follow when working on the machine. The DiagramProver
diagnostic layer at the end puts all of it on a footing of continuous learning
and improvement relative to a model. In future the machine should learn on its
own; the diagnostic layer lets us scaffold that. This gives a structural way of
talking about what we are doing, and about what is inside the system, at a
coarser grain than the R numbers of the old supplement.

## The four stages, side by side

| Stage | Inside the machine | In how we build it |
|---|---|---|
| Specify | a specification, made with double squares | Lean: statements of what must hold |
| Plan | a build plan, kept current by action semantics | Hazel: the typed build plan and its breadcrumbs |
| Deliver | working code, demonstrated | Clojure, then a click on the live field |
| Learn | (future) the machine's own learning across runs | DiagramProver diagnostics over every run record, read by us |

The fourth row is the one that is not yet symmetric: on our side the learning
is done by people and agents reading diagnostics; on the machine's side it is
partly built (the tables A, B, C, D, E learn within the model) and partly a
plan (the machine absorbing the diagnostic layer; `E-wm-further-paths.md`).

## A finer mapping, at the level of one click (claude-67)

| In the machine | In the development work |
|---|---|
| a claim held as a belief | "the spec is right on point X" |
| attempt, then observe | a discovery packet or a reading of the literature |
| an observation with a reliability | a seat's report, reviewed by someone other than its author |
| residual | the gap a packet finds |
| return to operator, not blocking | a question to Joe while other work continues |
| the operator's answer, at any later step | a ruling |
| inference within a trial | fixing a clause in the current spec |
| learning at the end of a trial | changing the spec's structure |
| upper level chooses the work | scope rulings and dispatch |
| fuel | the bound on how many items may be open |
| run record, checked | release notes and the supplement page |

## What would have to be shown before this is more than an analogy

- That each stage inside the machine has a named artefact in a run record, as
  each stage of the development has a repository. Not checked.
- Where the two differ: the machine's updates follow a stated rule and leave a
  checked record; ours have been judgment, recorded only in the Git log until
  the release notes began (they cover 2026-12-13 onward).
- The loose "one click passes through the stages the spec passed through
  historically" reading: the order is not exact, and some historical changes
  were corrections, not stages.

## To do when this is taken up

- Extend the release notes back to September from the logs and dated rulings
  (not dispatched; Joe 2026-12-23: not now).
- Use the four stages as the top-level structure of the supplement page, with
  the R numbers beneath them.
