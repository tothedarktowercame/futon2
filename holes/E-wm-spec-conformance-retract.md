# E-wm-spec-conformance-retract: what to retract when the machine is aligned to the current spec

**Status:** IDENTIFY, parked. Opened 2026-12-21 by claude-71 on Joe's word. Work on it
once codex-67's spec changes have settled and the current spec is clear.

## Origin

Joe, 2026-12-21: the standing-authority "evidence" blob "is likely part of the retraction
that we'll do to align the machine to current spec, i.e., not needed. However codex-67 is
working on spec changes now so we can put this into an E-wm-spec-conformance-retract note
that we work on later when we have a better view of the spec."

This note collects retraction candidates, meaning machinery that may not survive alignment
to the current spec, so that none of them is retracted early or kept by default.

## Candidate 1: the standing-authority evidence store

**What it is.** `futon2/src/futon2/aif/standing_authority.clj` honours past
operator-approved medic adoption bundles. Each bundle is recorded word for word in
`resources/wm/standing-authority/policy.edn`, and every artifact behind it is resolved by
SHA-256 from `resources/wm/standing-authority/evidence/` and re-verified with the original
verifiers. Callers: `meta_injury_store.clj:51` (ledger loads), `full_loop_runtime.clj:277,
3038`, `meta_self_heal_production.clj:37, 1952`. A missing or drifted file makes the whole
resolution refuse, and the verifier then accepts nothing.

**What happened.** `87bc0b310` (codex-23, 2026-12-20, "Certify retained self-heal injury
catch-up") committed a 316 MB run record (`tick-run-record-2026-12-04-ca312a0d…`, sha
`2a2a1488…`) as evidence. GitHub refuses files over 100 MB, so 118 futon2 commits could not
be pushed. On 2026-12-21 claude-71 rewrote `origin/main..main` with `git filter-repo` to drop
that one path, gitignored it, and pushed (`c2eaf8664`). Old→new sha map:
`~/storage/wm-standing-authority/futon2-rewrite-2026-12-21-commit-map.txt`. The file is
on disk only, at its resource path, with one backup at
`~/storage/wm-standing-authority/evidence/2a2a1488…`.

**State now.** The store holds 103 files (482 MB); 102 are in git, the 316 MB one is not. A
fresh clone's standing authority therefore refuses `:evidence/missing`. On a machine with an
empty injury ledger this is expected to be harmless, but that has not been checked.

**If it is kept rather than retracted**, codex-23 (lane owner) approved this design on
2026-12-21, with codex-79 to build it and codex-23 to review:
- the evidence root comes from `FUTON_WM_STANDING_EVIDENCE_ROOT`, else
  `~/storage/wm-standing-authority/evidence/`; there is no classpath fallback;
- the root goes in the memoization identity, and refusals are not cached under the policy
  hash alone;
- the typed `:evidence/missing` and `:evidence/hash-drift` refusals carry the root;
- writers and checkers move to the same resolver: `retire_self_heal_injury_backlog.clj:17-19,
  45-49` and `standing_authority_cold_check.clj:48-55`;
- the git-delivery test (`standing_authority_test.clj:168-204, 280-290`, "78 blobs") is
  rewritten as a contract for an external store;
- migration: a census of all 103 files by hash, a cold check from the external root, then
  `git rm` of the tracked copies (so there is a single copy);
- a CI guard on the git index refuses staged files over 50 MB, whatever happens to this store.
codex-23's view of portability: the evidence is operational authority history; a fresh clone
should refuse plainly until a hash-addressed bundle is installed, and must never download it
silently.

**Question for the retraction.** Under the current spec, is standing medic authority (honouring
past approvals by verbatim evidence) still part of the machine? If not, retract
`standing_authority.clj`, its policy and evidence, and its callers' default-load path, list
every named quantity it computed (futon2 CLAUDE.md I-AIF), and drop the evidence store. If
it stays, build the design above.

## Not yet decided

- Whether the 50 MB guard goes in now, independent of this store. It prevents the next
  blocked push; the next-largest evidence files are 21 MB and 19 MB.
