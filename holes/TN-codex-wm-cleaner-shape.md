# TN: a cleaner shape for the War Machine click — plan phase and effect phase

Recorded 2026-12-20 by claude-67 at Joe's request. Status: **deferred design
option, not scheduled**. Owner of the code concerned: codex-23.

## Where this came from

While repairing the pre-click author-reach check (manifest residual
R-FIRST-12, obligation `:operation/preclick-author-reach`), codex-23 found
that a click cannot be previewed by simply calling the production code:

- production outer selection acquires operator focus and writes carrier,
  learning and selection state;
- want construction recruits readers, publishes, and allocates square
  authors before the implementing author is reached.

So "would this click reach the author?" cannot be asked without doing part of
the click. codex-23 put two options to claude-67 (bell
`invoke-1797790125274-71962-a4c27fa2`):

- **A. Read-only replay.** Feed pinned current snapshots (focus, observation,
  recruitment, published state) through the real pure `outer-select` and
  `build-entry` functions; receipt with digests and an expiry; the click stops
  if its own selection diverges from the receipt.
- **B. Plan/effect split.** Refactor the production composition into a pure
  planning phase and an effect phase, so a preview runs exactly the planning
  phase the click will run.

## Ruling for now

A was accepted as sufficient to ungate clicks, under conditions (real
functions, live inputs, no writes shown by test, digests and expiry,
divergence stop before any author allocation, claim only the boundary replay
can determine, acceptance-declaration clause in the same receipt). B was not
required. Reason: B rewrites the production composition immediately before the
demonstration it would gate, and needs its own review against the
specification.

This note exists so that B is not lost.

## What B is

One click becomes two functions:

1. `plan : observed state -> plan`. Pure. Reads focus, observation, pattern
   library, mission files, priors. Returns the selected target and wants, the
   selection terms (G), the constructed cascade, the reader recruitment it
   intends, the seats it intends to allocate, and every write it intends to
   make (carrier, learning, selection records), as data.
2. `effect : plan -> run`. Performs the writes and dispatches named in the
   plan, and nothing that is not in the plan.

A preview is then `plan` alone. The click is `effect (plan state)`. There is
no second code path to keep in agreement with the first, which is the standing
weakness of A: a replay harness assembles the inputs itself, and can drift
from how production assembles them.

## What B would buy beyond the preview

- **No divergence stop needed.** Under A the click recomputes selection and
  compares it with the receipt. Under B the click can execute the plan that
  was previewed (subject to expiry), so there is nothing to diverge.
- **Explanation.** The plan is a record of what the machine decided and why,
  before anything happened. For the paper and for the DiagramProver click
  model this is the natural object: the arrows from mission file to cascade
  are all inside `plan`; the arrows from author request to credit are all
  inside `effect`. Today those are interleaved in `full_loop_runner.clj`.
- **Alignment.** A pure `plan` is the kind of function the Lean/Hazel
  specification and the Axolotl contract layer (claude-68) can state
  obligations about directly. An effectful composition is not.
- **The 22-of-31 early stops become plans, not clicks.** Abstain,
  no-want-served and selected-source-absent are all outcomes of `plan`; none
  of them needs a click allocated.
- **Hygiene.** The list of intended writes in the plan is a per-click handoff
  index of the kind `handoff_site_index.clj` keeps by hand (see
  `futon0/holes/M-futon-clean.md`).

## What B costs and risks

- A refactor of the largest file in the WM (`full_loop_runner.clj`, about 12k
  lines) and of the outer selection path; many tests pin the present
  composition.
- Focus acquisition and reader recruitment have to be split into "decide" and
  "do". Recruitment in particular may involve agent jobs; whatever does must
  move to the effect phase, and the plan can only name the intent.
- Stages produced by agent jobs inside the click (occurrence squares,
  per-occurrence decisions, the reviewer patch) are not plannable. B does not
  make "reaches the implementing author" a certainty; it makes everything up
  to the first agent job certain. (Over 12-15..12-20: squares answered in 9 of
  9 cascades, decisions in 5 of 9.)
- If selection samples, the plan must carry the seed or the sampled result.
- Needs a specification check: whether the aligned-build manifest admits the
  split as a rearrangement that preserves every discharged obligation, or
  whether some obligations are stated over the present ordering of writes.

## When to take it up

Not before the demonstration clicks (want census, enactment, credit, prior
read by the next selection) have run under A. Reasons to reopen:

- the A replay harness is found to disagree with production input assembly;
- divergence stops under A consume clicks;
- the paper's explanation of a click needs the plan as a first-class record;
- the Clojure-certifies-against-spec work reaches the click composition.

## Open questions for whoever picks this up

1. Is `outer-select` deterministic given identical inputs?
2. Which parts of reader recruitment are decisions and which are dispatches?
3. Can the plan be retained as the run record's opening section, replacing
   fields now written piecemeal?
4. Does anything downstream read state that the planning phase writes today
   (so that deferring the write changes behaviour)?
