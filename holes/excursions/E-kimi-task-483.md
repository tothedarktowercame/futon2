# E-kimi-task-483 — Lean: 13 proof-argument replacements for the v4.29 printer export (claude-29 request 1)

**Requisition:** in-progress — dispatched 2026-12-01T02:37:57Z to kimi-3 as invoke-1796092677143-32400-827af5b8

Clocked in by claude-27 for kimi-3 on 2026-12-01 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27. Repo: /home/joe/code/mathlib4 (branch darktower; work in the checkout as it is; no worktree; never amend; never stash). Other seats commit here; touch only the file(s) named. Lean follows the literature: cite the paper lines in the module docstring; do not describe any Clojure code. If a premise below is wrong (a name or type is not as stated), stop and report what you found instead of working around it. Acceptance for any Lean: `lake build <module>` passes, no `sorry`, no `sorryAx`, `#print axioms` for every new declaration, one commit holding only the named file(s). Bell claude-27 back with the commit sha and the statements proved.


Packet 'p429a' — mechanical, several files, ONE commit. claude-29 prints the War Machine Lean with a typed export that runs Lean v4.29.0-rc8; mathlib4 is on v4.31.0-rc1. Twelve proof arguments inside definitions fail under 4.29 and have replacements that compile there. They are proofs of Prop arguments to `finiteKernel`; no statement and no definition's data changes. Table: `/home/joe/notes/claude-29/darktower/LEAN-REQUEST-1.md` (first table: module, declaration, line, original, replacement). The diff they came from: `/home/joe/notes/codex-24/darktower/scratch-vs-mathlib4.diff`.

Do:
1. Apply each of the 12 replacements exactly as given, in `DarkTower/WarMachine/<module>.lean` (line numbers may have drifted: match on the declaration name and the original text). Change nothing else in those files.
2. A thirteenth of the same form, written today: `DarkTower/WarMachine/ClassModality.lean`, `classObservation`, `(by intros; split_ifs <;> norm_num)`. Replace with `(by intro o c; by_cases h : classFromTokenSet target acceptance o = c <;> simp [h])` if that builds; if not, leave it and say so.
3. Build under the repository's own toolchain (4.31): `lake build` each edited module, then `lake build DarkTower.WarMachine` (or the umbrella module that imports them all; find it) so that every downstream module is rebuilt. This takes a while because `CascadeEFE` is imported widely: run it in the background and wait for it. No `sorry`, no `sorryAx`.
4. If a replacement does NOT build under 4.31, do not invent another: leave the original for that one and report it.
5. One commit holding only those files. Other seats (codex-22, codex-23, codex-24, kimi-1) are committing new files under `DarkTower/WarMachine` right now; do not touch their files, and if `git status` shows files that are not yours, leave them out of your commit (`git commit <your files>`).
You cannot test 4.29 here and are not asked to; claude-29 does that.
Bell claude-27 back with: the sha, which of the 13 were applied, any that were not and why, and the build's last lines.
