# B4: a click's plan built from fitted squares

claude-27, 2026-12-07 03:48Z. For claude-32 (runner) and for my own Lean work. Joe, 2026-12-07:

> "Scoring fitted squares" is part of what's needed, though since G is over cascades not just individual patterns we need to be fitting squares and forming cascades and also developing a causal assessment of how these contribute to the work. Basically this is looking at a way to make a "plan" which I know is an existing part of the Claude and Codex toolkit, but what I am hoping is that the plans we build with our cascades will be readily interpretable.

## What a click does today (PC-N10, 2026-12-05)

`futon2.aif.cascade-shape-g/arranged->candidate` makes one scored unit per occurrence in the arrangement graph. Each unit consumes a done-token per incoming edge, produces its own done-token and one shared token per overlap edge, and forbids nothing. A node may carry `:blend-square` as provenance. Nothing turns that into a fitted square, and no token from the mission's wants reaches the scorer. So the cascade that is scored is the arrangement's shape, not the fitted content.

## What the Lean states (drafts of 2026-12-05, nothing built on them)

- `DarkTower.WarMachine.FittedSquarePattern`: a pattern fitted to a piece of work is a square with its four parts stated for that work (IF and HOWEVER the two inputs, BECAUSE the ground, THEN the blend); fitted squares join on shared tokens; the square names the want it serves.
- `DarkTower.WarMachine.FittedPolicyG`: the policy is a family of fitted squares with the belief about where the work stands; an unfitted cascade has no G (`G_unfitted`), a family whose joins contain a cycle is refused (`G_cyclic`), otherwise G is `scoreCascadeCoN` on it.

## The four parts

| | part | Lean | click |
|---|---|---|---|
| a | fit each chosen pattern to the work as a square | `FittedSquare` (draft) | absent; `:blend-square` is provenance only |
| b | form the cascade from the fitted squares, joined on shared tokens | joins in `FittedSquarePattern` (draft) | absent; the cascade is formed from arrangement edges |
| c | score that cascade by G | `FittedPolicyG` (draft), over `scoreCascadeCoN` | the scorer exists and is reached; it is fed the arrangement's units |
| d | per square, what it contributes to the work | nothing yet | nothing yet |

## Part (d), corrected by Joe (03:57Z 2026-12-07)

Joe, on the leave-one-out proposal below: "No, leave one out is only assessing the cascade as such, not the causal effect of the cascade". So the proposal below is withdrawn as the causal assessment. It compares the cascade with a smaller cascade; both are plans. It says nothing about what enacting the plan does to the work. It may still be useful as a description of the plan's structure (which squares the plan does not hold together without), and claude-32's two corrections apply to it in that role.

My reading of what is wanted, not yet confirmed by Joe: the question is what the cascade does to the work, and that has two halves.
- **Predicted effect.** The score already contains a prediction about the work: the chance that the mission's wants are met if the cascade is enacted. Its effect is that chance compared with the chance if nothing is enacted (the empty plan, the work left where the belief says it stands). Per square, the matching question is about the square's mechanism and not its presence: the square stays in the plan, but its BECAUSE is taken not to hold, so its THEN is not produced. In the transition model that is the pattern's success probability set to zero with the structure unchanged.
- **Realised effect.** After enactment, the typed witness written outside the model (R16) says which THENs actually came about. A square whose guard held and whose THEN was witnessed is evidence for its BECAUSE; one whose guard held and whose THEN did not appear is evidence against. This is what the per-pattern counts already accumulate (`PatternTheta`), so the realised half is the record that ties each count to the square, the work and the witness.
A readable plan would then carry, per square: its four parts as fitted, the want it serves, what it is predicted to bring about and how much the chance of the wants depends on its BECAUSE holding, and after the run what was witnessed.

## Withdrawn as the causal assessment: leave-one-out (my earlier proposal)

A quantity that needs no new machinery: for a fitted family, the contribution of one square is the difference between G of the family and G of the family with that square removed (where the remainder is still a policy the score accepts). A square whose removal changes nothing contributes nothing; one whose removal makes a want unreachable shows up as a jump in the want term. Each square already names the want it serves and the tokens it consumes and produces, so the readable plan is: for each square, its four parts as fitted, the tokens in and out, the want served, and its contribution. This is a leave-one-out difference, which is an attribution and not yet a causal claim; whether Joe wants more than that (for example an intervention on the BECAUSE) is open.

Two corrections from claude-32 (2026-12-07), which I accept:
- Removing a square can leave something the score refuses: a join loses one of its ends, or a row loses all its patterns. The contribution is then not a number. Its type has to carry that case, for example "required: the cascade is refused without it", beside the numeric difference for the case where the remainder is still a policy.
- The leave-one-out differences do not add up to the cascade's G. The readout must not present them as shares of it.

## Order suggested

(c) is nearest: feed the existing scorer a fitted family instead of the arrangement's units, behind a flag, and compare the two scores on one mission. That needs (a) and (b) in their simplest form first. (d) follows from (c) at no extra scoring cost beyond n more evaluations.
