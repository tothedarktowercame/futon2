# TN: which belief a scan reading is counted against (tokens or readings)

claude-27, 2026-12-01. Decision by Joe, 2026-12-01: "I'm happy to follow your recommendation though
please write up a TN-wm-belief-tokens-and-readings.md that outlines the alternative so we can come back
to this and swap the behaviour later if we want to". The decision can be reopened; this note says what a
swap would take.

## The question

The War Machine keeps a belief about its situation: a weighting over sets of tokens (`Finset V → ℝ`),
updated step by step from token observations. Separately it takes eleven scan readings each tick
(`futon2/src/futon2/aif/scan_learn.clj:26-51`: support, attack, workstream commits, active repos,
coupling, ticks, sorrys, annotation, loop health, mission health, depositing signal). The readings
have four different kinds of outcome, none of which is a set of tokens.

For each reading the machine learns a table: how likely each outcome of that reading is in each
situation. Learning adds one count per tick, for the pair (outcome seen, belief held). The literature
fixes that form (Parr 2022, eq. 7.10, `refs/parr2022.txt:7223-7255`; Da Costa 2020, eq. 21,
`refs/dacosta2020.txt:943-955`). It does not say which observations should have produced the belief in
the pair. That is the question.

## The decision: the belief from token observations alone (option 1)

One belief trajectory is inferred from the token observations. Every reading's outcome is paired with
that same belief. The readings teach their own tables. They do not move the belief.

Why this one:
- It needs nothing that does not exist. The other two each need a new object (below).
- A reading cannot be counted as evidence for itself. Under option 2 a reading first shapes the belief
  and is then counted against the belief it shaped.
- It is the reading closest to the cited equations as written: one posterior over states, and one
  table per kind of outcome ("a separate A tensor for each modality", `refs/parr2022.txt:6539-6543`).

What it gives up: the readings carry information about the situation, and under this option the belief
never uses it. If the token observations are sparse or uninformative, eleven readings a tick are being
ignored for inference.

## The alternatives

### Option 2: a belief driven by the reading itself, translated into tokens

For each reading, a translation turns its outcome into a set of tokens. That translated stream drives a
belief for that reading alone, and the reading's outcome is paired with it. There are then as many
belief trajectories as readings.

- Needs: a translation `O key → Finset V` for each of the four kinds of outcome. None is declared in
  Lean, and the discovery found none.
- For: it is what the earlier single-kind Lean statement did (one stream did both jobs,
  `Proof2/TrialAtCandidate.lean:87-103`).
- Against: the self-evidence problem above; and a translation is a modelling choice with no source in
  the literature read so far.

### Option 3: one belief updated by all readings together

The belief is updated each step by the token observations and all selected readings, through a joint
observation model. Every reading is then paired with that one belief.

- Needs: a belief update at the candidate that takes several kinds of observation at once. None is
  declared. The papers read do not choose how the readings factor or in what order they are applied
  for this machine.
- For: it is the standard multi-modality picture in Parr 2022 ch. 7, and it uses all the evidence.
- Against: the largest build of the three. It changes the belief step, which the trajectory, trial and
  horizon statements all rest on. It also makes learning circular in the usual way (the tables being
  learned are used to form the belief they are learned against), which the literature accepts but which
  would need its own statement here.

## Where the choice sits in the Lean, and how to swap it

`mathlib4 9ea4724451`, `DarkTower/WarMachine/Proof2/ScanKeysHeterogeneousAtCandidate.lean`.

The heterogeneous scan `machineScanStatusLikelihoodsHetAtCandidate` takes two families of streams:

```
beliefObs : K → ℕ → Finset V        -- drives the belief paired with key's outcome
keyObs    : (key : K) → ℕ → O key   -- supplies the outcome
```

The file does not choose `beliefObs`; its header says so. The three options are three ways of filling
that argument:

| option | `beliefObs` | new Lean needed |
|---|---|---|
| 1 (decided) | `fun _ => tokenObs`, the same stream for every key | none to state it; see "Not done" |
| 2 | `fun key τ => translate key (keyObs key τ)` | `translate` for each kind of outcome |
| 3 | not expressible through `beliefObs` alone | a multi-observation belief step, and a new trial built on it |

So a swap from 1 to 2 is a change of one argument plus the translations; the theorems `_eq`,
`_refused_at` and `_const` hold for any `beliefObs` and need no change. A swap to 3 is a new file beside
this one, since the belief would no longer come from `machineTrajectoryAtCandidate` on a token stream.

`_const` already shows that when every key's outcome is a set of tokens and `beliefObs = keyObs`, the
statement is the earlier one. That is option 2 with the identity translation.

## Not done

- **No Lean declaration pins option 1.** The decision is recorded here and on the limits card, but
  `beliefObs` is still a free argument. A short follow-up could define the specialisation at
  `fun _ => tokenObs` and state that all keys then share one belief trajectory.
- **The machine's eleven keys and four kinds of outcome are not declared in Lean** (claude-14's
  remainder (d) on registry row `:scan-status-likelihood-het`, futon2 `054e3db59`), so no instance of
  `O` is the machine's own.
- **I have not checked which option the running Clojure follows.** `scan_learn.clj`'s docstring says
  "One declared system-proxy status generates the raw scan channels", which I have not traced. The
  decision is about what the Lean should say; whether the code conforms is a separate check.
- Summing the readings' log predictives (treating them as independent given the situation) is the
  registry's own choice, not a result from the papers. It is unaffected by this decision.

## Sources

- Discovery, with the three options as first stated:
  `~/storage/cascade-live/wm-joins/discovery-scan-keys-het-at-candidate-2026-12-01.md` (codex-24).
- Lean: `mathlib4 6f146576fe` (`ScanKeysHeterogeneous.lean`), `9ea4724451`
  (`Proof2/ScanKeysHeterogeneousAtCandidate.lean`).
- Registry: futon2 `7ceff34a1`, `054e3db59` (`aif-equations.edn`, `:scan-status-likelihood-het`).
- Limits card: `~/storage/cascade-live/wm-joins/open-limits.json`, id `scan-more-than-one-key`.
