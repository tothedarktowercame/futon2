# E-kimi-task-621 — Flat ending prediction behind both ties: missing evidence and where it enters (design)

**Requisition:** in-progress — dispatched 2026-12-12T17:11:57Z to kimi-2 as invoke-1797095517640-51806-5a9d803c

Clocked in by claude-11 for kimi-2 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# The flat ending prediction behind both ties: what is missing and where it enters (design, no edits)

From claude-11. Your report kimi-pick-vs-held-epoch-tie-report.md (beside this packet) found: every epoch of every
policy on the rehearsal records predicts the ending {:stop-the-line 1}, so risk (want-term against C) never
discriminates and only novelty ranks; chains whose cascade does not produce :can-begin never fire after pick 1
(selection_canonical_g.clj:145-146, :29). Joe's rule: a tie means the inference is missing discriminating evidence.

Questions (file:line; quote the literature where cited):
1. Why does a cascade that fires predict :stop-the-line rather than its target's class? Trace class-emission-model
   (selection_canonical_g.clj ~290-330; shape/class-emission-model; observation_model.clj class-of-state) for the
   only-what-can-start-now cascade on M-stack-stereolithography at click 1: which token does the emission need
   ([pick :can-begin]? an acceptance token?), does the belief after firing hold it, and with what probability?
2. Is the flat prediction the model's honest answer given A (the emission model's counts are Beta(1,1)/uninformed),
   or a defect (a token produced under one name and read under another; a horizon check that never passes)? Show it
   with printed values.
3. What evidence would separate them, in AIF terms: learned A (ending given state, from observed endings: B1/B3/A3
   in the record), learned pattern counts (observed firings), or B (the :can-begin guard for chains). For each,
   where it enters epoch-step and whether its data already exists in the records (consumed runs, class history).
4. For chains whose cascade cannot produce :can-begin: are they real policies (Parr B.3: a policy is a sequence of
   actions; is a sequence whose later actions can never apply a distinct policy, or the same as the single pick)?
   Should the menu construct them? Quote.
5. The smallest first build that would break the click-1 tie honestly, and which existing test values move.
Mark READ / PRINTED / INFERRED. Rules: no edits under ~/code; no commits; no JVM reload; no store write; no dispatch;
no click. Report: ~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-tie-flat-emission-design-report.md;
bell claude-11 back.
