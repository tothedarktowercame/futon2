# kimi-writer-piece2-discovery-report.md — E-kimi-task-609

Discovery only; no file under ~/code changed, nothing committed, nothing run
except read-only greps/seds. Claim tags: READ (read the source), PRINTED
(read off a stored record), INFERRED (conclusion from those).

Paths: futon2 = ~/code/futon2 (main @ 9318030ee), mathlib4 = ~/code/mathlib4
(@ d9290cd55c, which is later than the packet's 6f6c897ba0 floor).

Note on the packet: `src/futon2/aif/wm_run_facts.clj` does not exist; the
exporter is `futon2/scripts/wm_run_facts.clj`. All line numbers below are
against main @ 9318030ee.

## 1. What Q12 compares at click 1, and at click t

READ (mathlib4 DarkTower/WarMachine/Requirements.lean:715-721): Q12 is

    ∀ a ∈ r.cascadeComposition, ∀ b ∈ r.cascadeComposition,
      a.pick = b.pick → a.fired ≠ b.fired → a.g ≠ b.g

over `cascadeComposition : List CascadeComposition`, each row
`{cascade, pick, fired : Finset Id, g : ℚ}` (Requirements.lean:196-203).
Work runs and empty-field selections pass trivially.

READ (Requirements.lean:712-714, doc): "At click t of a trial (R14) a
cascade's `fired` is the patterns it fires over the remaining epochs t..T.
Policies that have already stopped share their remaining future, so equal G
among them is correct; their pasts differ, and F carries that difference."

So at click 1 the exporter emits one row per constructed cascade with
pick = the cascade's pick, fired = whole-horizon fired pattern names, g = G.
At click t the same Lean clause is meant to be fed rows where `fired` is
restricted to epochs t..T and `g` is G at t. INFERRED: the Lean clause does
not restate `pick` for click t, so `pick` stays the policy's identity-level
pick (first remaining action); two stopped policies then share pick and
share the empty remaining-fired set, and the clause is vacuous on them —
consistent with the doc's "equal G among them is correct".

Click-1 export today: READ (scripts/wm_run_facts.clj:1228-1236, inside
`constructed-menu-facts`, reached only when the section has :construction —
line ~1531): `cascadeComposition` is built from `(:cascades selection)`,
each row needing `:fired-patterns` and an exact `:G`, else
not-recomputable "selection cascades lack recorded fired patterns
(pick-only scoring)".

Click-t export today: READ (scripts/wm_run_facts.clj:1123-1167,
`trial-click-preferences` / `trial-click-facts`, dispatched at line
~1526-1529 on `(:trial-click selection)`): only the preference fields and
`comparedPolicies` are produced. `cascadeComposition` is not in
`run-fact-fields` (lines 26-45) and is not emitted by the trial-click
branch at all. READ (mathlib4 RequirementsReader.lean:30): with the key
absent, Q12 is `.nr "cascadeComposition not projected"` → outcome
`.unverifiable`, not a violation. So today Q12 at click t is silently
unverifiable, which is exactly the hole this piece fills.

## 2. Where fired patterns per epoch live at click t

State: READ (futon2 src/futon2/aif/task_trial.clj:234-272, `open-trial`):
at click 1 each trial policy pins, in `[:outer/trial :policies i]`:
- `:scoring-entry` — `{:id :patterns :pick [:picks :relation-classes]}`
  (task_trial.clj:222-229), the full cascade pattern list and pick chain;
- `:row` — the click-1 cascade row (pinned-row-keys, task_trial.clj:60-63);
- `:actions` — the epoch-indexed action plan padded with :stop;
- plus `:scoring-inputs` (facts + per-benefit R1) added by
  `with-opened-trial` (full_loop_runtime.clj:1728-1740).

These pins survive to click t in the outer state: the trial is only
advanced (`record-choice`) and removed when complete
(outer_state.clj:267-274). So per-policy patterns and picks ARE available
at click t — but as whole-cascade data, not per-epoch firing.

Per-epoch firing semantics: READ (selection_canonical_g.clj):
- `epoch-step` (:362-) returns each epoch's applied `:units`;
- for a chain, epoch k fires pick k's units alone (`epoch-candidate`,
  :132-147);
- for a single-pick policy, epoch 1 fires the whole candidate's units and
  epochs 2..T are held stop epochs whose units "never re-fire"
  (epoch-step doc, :366-389, citing spm_MDP_VB_X.m:520-523);
- the stopping policy fires nothing (:344-347).

Recomputed at click t but dropped: READ (full_loop_runtime.clj:1753-1792,
`trial-g-at-t`) rebuilds each policy's scoring context from the pinned
`:scoring-entry`/`:scoring-inputs` and calls
`selection-remaining-g/remaining-g`, whose per-epoch loop
(selection_remaining_g.clj:99-115) runs `epoch-step` for every epoch 1..T —
but the recorded epoch row keeps only `{:epoch :action :q :G :terms
:conditioning}`. `:units` (and hence the fired pattern names) is computed
and discarded at selection_remaining_g.clj:107-113. INFERRED: this is the
cheapest computation point to harvest remaining fired patterns — the
writer already pays for the full epoch simulation at every click t.

Stopped policies: their pins stay in `:policies`; their remaining actions
are :stop, so their remaining fired set is empty by the epoch-step rule
above. They are not special-cased anywhere in remaining-g.

## 3. Smallest addition to the click-t record

Proposed shape (INFERRED, mirroring the packet's sketch):

    [:outer/selection :trial-g <policy-id> :fired-by-epoch {t [pattern-name ...], ...}]

or a sibling key `:trial-fired {policy-id {epoch [pattern-name ...]}}`
next to `:trial-g` in the section `trial-click!` builds
(full_loop_runtime.clj:1980-2001). Epochs restricted to t..T. Values are
pattern names (strings, as click-1's `:fired-patterns`), sorted; one row
per policy in `(:policies trial)`, stopping included (empty map).

Producer: extend `policy-remaining-g`'s epoch row to keep the fired names
of `(:units step)` — `(vec (sort (distinct (map (comp str first) units))))`,
the same projection `fired-patterns` uses
(selection_canonical_g.clj:164-168) — and have `trial-click!` write
epochs t..T. This is computed from pinned trial state + makeup
interpretations at click t; the writer has live state by design, the
exporter does not.

Exporter side (for the later seat): the trial-click branch of
`selection-facts-for-record` emits `cascadeComposition` rows
`{cascade: policy-id, pick: epoch-t action, fired: union of t..T names,
g: G at t from :trial-g}`.

Duplication question: the opening click-1 record stores per-cascade
`:fired-patterns` (outer_select.clj:947) — whole-horizon distinct names.
PRINTED (rehearsal click-1 record): e.g. `["only-what-can-start-now"
"the-operator-asked"]` on one cascade. That is NOT the remaining set: a
2-pick chain's click-1 fired includes epoch 1's patterns, which must be
absent at t=2; a single-pick policy's remaining fired at t≥2 is empty
while its click-1 fired is not. The click-1 record carries no per-epoch
split, so reading it cannot produce Q12's click-t facts without
re-simulation. Two honest options:
- (a) the click-t writer stores remaining fired per click (the packet's
  piece-2 plan; recomputed each click, stored each click);
- (b) one stored copy: the click-1 record gains `:fired-by-epoch` per
  cascade (all epochs are future at click 1), and every later click's
  exporter derives remaining = union of epochs ≥ t through the
  trial-opening-record path it already reads
  (scripts/wm_run_facts.clj:1091-1121). The plan is pinned at open and
  firing is deterministic (theta 1, co-application transition;
  selection_canonical_g.clj:151-162), so the per-epoch split cannot
  change between clicks.
INFERRED recommendation: (b) is the true single stored copy and matches
the exporter's existing opening-record read; (a) is simpler to build
(writer has the values in hand at click t) but stores T-1 redundant
copies. Either way, do not reuse click-1's flat `:fired-patterns` — it is
the wrong grain.

## 4. The rehearsal click-2 record

PRINTED (~/storage/cascade-live/wm-conformance/rehearsal-records-2026-12-10/
selection-record-2026-12-10-rehearsal-click-2-ready.edn):
- `:trial-click {:trial-id "2026-12-10-421b1f8d-…", :epoch 2}` present.
- `:trial-g` present, per policy, with `:summed-epochs [2 3]` and per-epoch
  rows `{:epoch :action :q :G :terms :conditioning}` — no pattern/unit
  information anywhere (`:fired-patterns` count in the file: 0).
- `:trial-choice` present with `:terms` per policy `{:G :F :ln-E :pi :pi-0
  :epoch-action}` (e.g. serves-a-way--for-R-K7 has `:F :infinite`,
  `:epoch-action :stop`) and `:eq11` action masses.
- Absent: any per-policy or per-epoch fired-pattern carrier. Q12's
  `cascadeComposition` therefore cannot be projected from this record and
  is `.unverifiable` today (§1).
- The matching click-1 record does carry per-cascade `:fired-patterns`
  (3 cascades printed; one empty, `[]` — likely the abstention/stopping
  row, which outer_select.clj:1001 writes with `:fired-patterns []`).

## 5. Pinning test and planted bug

Harness: reuse trial-click-t-test's two-click fixture, exactly as
trial_click_record_test.clj does (it runs a real click 1 then click 2
through `trial-click!`, hermetic).

Hand values on a small fixture: give the fixture one 2-pick chain policy
(picks [T-10, T-08], one named pattern per pick — the fixture constructor
already controls patterns) and one single-pick policy also headed by
T-10. Expect, on the click-2 (t=2, T=3 or 2) section:
- chain policy: `:fired-by-epoch {2 [<epoch-2 pattern>]}`, and NOT
  containing epoch 1's pattern;
- single-pick policy: `:fired-by-epoch {}` (epoch 1 already fired
  everything; epochs ≥2 are held);
- stopping policy: `:fired-by-epoch {}`.
Exporter half (same test or a wm_run_facts test on a synthetic click-t
record): `cascadeComposition` rows carry the union of epochs t..T, g = G
at t, and Q12 reads them — i.e. no longer `.unverifiable`.

Planted bug it must catch: the writer (or exporter) copying click-1's
whole-horizon `:fired-patterns` onto the click-t rows. With the fixture
above, that bug lists the chain's epoch-1 pattern at click 2 and lists
the single-pick policy's pattern at click 2 where the correct value is
empty — both caught by the exact hand values. Second plant worth one
line: stopping policy handed a non-empty fired set (caught by the third
expectation). A third: fired-by-epoch keyed off by one (epoch k holding
pick k-1's pattern), caught by the chain expectation.

## Pointers (all READ)

- Q12 + click-t doc: mathlib4 DarkTower/WarMachine/Requirements.lean:704-721;
  CascadeComposition :196-203; witnesses :1836-1858.
- Q12 unverifiable-when-absent: RequirementsReader.lean:30,34-43.
- Exporter click-1 cascadeComposition: futon2 scripts/wm_run_facts.clj:1228-1236.
- Exporter click-t branch: scripts/wm_run_facts.clj:1123-1167, dispatch ~1526.
- Writer click-t section: src/futon2/aif/full_loop_runtime.clj:1940-2001.
- G at t / remaining-g: full_loop_runtime.clj:1753-1792;
  selection_remaining_g.clj:86-117 (units dropped at :107-113).
- Per-epoch firing: selection_canonical_g.clj:132-147 (epoch-candidate),
  :362-420 (epoch-step; held epochs don't re-fire), :151-168
  (fired-units/fired-patterns projection).
- Trial pins: task_trial.clj:222-229 (scoring-entry), :234-272
  (open-trial); with-opened-trial full_loop_runtime.clj:1728-1740.
- Click-1 fired-patterns written: outer_select.clj:947 (task policies),
  :1001 (abstention, []).
