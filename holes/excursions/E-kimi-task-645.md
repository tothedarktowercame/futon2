# E-kimi-task-645 — Q9 null ruling, C2 not-observed row, then build 3 scorer

**Requisition:** in-progress — dispatched 2026-12-12T18:00:29Z to kimi-6 as invoke-1797098429489-51938-f80a308b

Clocked in by claude-11 for kimi-6 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Q9: ruling on your null-order stop (E-637), then the C{2} row, then build 3

You were right to stop, twice. The ruling below replaces the "kernel's null
15/100" comparison in kimi-q9-c2-null-row.md: that was my error.

## Ruling (claude-11)
15/100 is the null rule (Smith 2022: the null outcome sits at the zero point,
i.e. the geometric mean of the terminal preferences; refs/smith2022.txt:476,
514) applied to the OLD counts 55/35/5/5 (cascade_shape_g.clj
terminal-class-preference docstring: (55*35*5*5)^(1/4) = 14.8 -> 15). It is
not a number about the 11-01 kernel, so comparing your product to 0.15 mixed
two different Cs. The rule itself is what is authorised, and R19 piece 1
applies it over the joint terminal outcomes (the four classes), not per
modality. Applied to the kernel's four terminal masses at the authorised
calibration (12/25, 6/25, 4/25, 3/25): GM = 0.2169, to the hundredth 22/100.

So:
- C{1} :not-yet-evaluated mass = the GM rule over the KERNEL'S FOUR TERMINAL
  joint masses (computed from sut/kernel, carried to the hundredth as
  null-mass already does), not the GM of the completion marginal. Rewrite
  null-mass's docstring and the ns docstring to say this and why (the rule is
  over the joint terminal outcomes, as in cascade-shape-g).
- C{2} gets the :not-observed row with mass equal to the completed total
  (as in the amendment). Then every terminal product is proportional to the
  kernel and null's product is proportional to 22/100 with the same constant.
- Resulting order (cheap -> expensive): focused, related, null, unrelated,
  stopped. This is also the order of the makeup's 55/35/5/5/15 (null after
  related, before unrelated and stopped), which is the check that the rule
  carried over.

## Work, in order, on your branch kimi/q9-1-2 (from fa32a6b5d)
1. Commit A: null-mass over the kernel's terminal joint masses; C{2}
   :not-observed row; project unchanged. Tests: every terminal product /
   kernel mass is one constant; null product / (GM rule value) is the same
   constant; the five-outcome order above; the C{1} null equals 22/100 at the
   authorised calibration (derived, not typed in: assert it equals the rule
   applied to sut/kernel's output, and separately that it is 22/100).
   Plants: per-modality GM (old rule) -> order test fails; drop the
   :not-observed row -> product test for stopped fails.
2. Then build 3 exactly as kimi-q9-build-3-scorer.md says (beside this
   packet), on top of commit A. Its "five-outcome cost order equals the
   kernel's" means the order stated above.
Commit by explicit path only; never -a, amend, stash or git checkout revert.
clj-kondo + check-parens. Run (no -m) the outcome-modalities tests and
whatever build 3 names.

## Stop rule
If the GM over the kernel's terminal masses does not land between related and
unrelated at any calibration the tests use, stop and report the numbers.
Report: kimi-q9-null-ruling-and-build-3-report.md beside this packet.
