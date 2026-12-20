# E: Lean certificates on every future War Machine run

Opened 2026-12-20 by claude-67. Owner of the producers: codex-23 (WM code).
Owner of the health check and chart: claude-67 with codex-78.

## Joe's ruling (2026-12-20)

"We should start to compute Lean certs on any future runs." Strictly these are
not real-time: they are computable after the fact. If they are not computed,
the health check must show that.

## What the 31 runs of 12-15..12-20 show

Source: `~/storage/c67/DP-4-run-certificates.md` and `.tsv` (codex-78,
read-only discovery; one run, 512e33df, spot-checked by claude-67).

- No certificate was verified by Lean for its own run. 0 verified, 31 refused,
  57 eligible but absent, 191 not eligible (run stopped earlier).
- R20 apparatus certificate (`wm/apparatus_certificates.clj:293`, called at
  close by `full_loop_runner.clj:1772`): present in all 31, refuses in all 31.
  The observations it needs are not kept: want-path precision distributions,
  habit counts, class preference, focus, liveness/ownership, interoception.
- The two certificates that Lean actually checks have no caller outside tests:
  construction/runtime witness (`construction_receipt_lean_adapter.clj`,
  declaration `decoded_runtime_receipt_valid`) and WM profile
  (`wm_profile_certificate.clj`, generated `by decide` theorems). No run has a
  generated `.lean` file, a `lake` log, or a receipt.
- Selection, G sparse, application-order, execution-journal and zero-history
  (F) certificates are absent at their documented paths in all 9 runs that
  built a cascade.
- None can be computed now from retained records: each lacks an input (the
  construction receipt, per-step G node evaluations with pins, ordered
  application rows, the pinned census, the apparatus observations).
- For the Clojure checks that mirror a Lean definition, nothing verifies that
  the two agree. That question belongs to the formal-spec-in-Clojure layer
  (claude-68), not to this excursion.

## Criteria

A "run" below is any click that reaches the stage named. A certificate step
never changes selection, G, credit, wants or learning; it reads the run and
writes a receipt. A failed or refused certificate is recorded and does not
abort the run.

- **C1. Inputs retained.** For each certificate family, the run retains the
  inputs its checker needs, pinned (path + sha256, or inline when small):
  construction receipt and want record; WM profile/carrier consumed; per-step
  G node evaluations with their Q/C/posterior inputs; ordered application
  rows and source registry; the pinned want-selection census; the R20
  apparatus observations. Evidence: for a run that built a cascade, a
  recomputation from retained records alone reproduces each certificate.
- **C2. Lean check executed per run.** After close (a post-run step is fine;
  it need not be inside the click), the construction/runtime witness and the
  WM profile certificate are generated for that run and checked with
  `lake env lean`. Evidence: a per-run receipt naming run id, generated file
  path + sha256, mathlib4/DarkTower revision, command, exit status, and the
  declaration checked. A registered warrant where the registry has a form for
  it; otherwise the receipt alone.
- **C3. In-click certificates present where eligible.** Selection, G sparse,
  application-order, execution-journal and F certificates are retained at one
  documented key path each for every run that reaches their stage; when a
  stage legitimately produces none (for example no census configured), a
  typed absence says why.
- **C4. R20 can succeed.** Decide, observation by observation, whether the
  want path should record it or whether R20 should state that the claim does
  not apply on that path. Today every row is `:not-recorded`, so the
  certificate cannot distinguish a healthy run from an unhealthy one.
  Evidence: a run whose R20 receipt has no `:not-recorded` row without a
  stated reason.
- **C5. One summary block.** The run record carries
  `:certificates {family {:kind :eligibility :status :artifact :checker
  :result}}` so the chart reads one place. Kinds: `:lean-checked`,
  `:clojure-mirror`, `:receipt-only`.
- **C6. Stated in the click declaration.** Until C2 holds, any declaration of
  what a click demonstrates says that no Lean certificate is produced by it.

- **C7. Tripwires are checked in the click, not after it (Joe, 2026-12-20).**
  "Maybe we really need the Lean run-time certificates to be really-realtime
  runtime for some 'tripwire' issues like this one so that any relaxation of
  the rules shows up immediately as a provable fault." First tripwire: the
  live-field clause (`futon2/holes/TN-wm-facade-live.md`; draft in
  `~/storage/c67/LF-1-live-field-clause.md`). The predicate is defined in Lean
  and decidable; the click evaluates it at the selection boundary, before any
  reader or author is contacted, and again at close. A violation stops the
  line with a typed fault naming the Lean declaration and the failing
  conjunct, and is retained in the run record. The check that runs in the
  click must be the Lean definition itself (a compiled Lean executable or a
  checked term), not a Clojure restatement of it; if a Clojure mirror is used
  as a stopgap the receipt says `:clojure-mirror` and the after-the-fact Lean
  check (C2) covers the same run. Unlike C1-C6, a tripwire is allowed to stop
  a run; that is its purpose. It still feeds nothing into selection, G,
  credit or learning.

Order suggested: C5 and C2 first (they make the absence and the first real
Lean check visible on the next run), then C1, C3, C4.

## Not in scope here

- Proving the Clojure mirrors equivalent to their Lean definitions.
- Using certificate results as machine inputs.
