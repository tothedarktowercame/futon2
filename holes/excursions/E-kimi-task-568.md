# E-kimi-task-568 — WM drift audit (rows b): requirement texts vs literature under I-AIF

**Requisition:** in-progress — dispatched 2026-12-09T15:04:00Z to kimi-4 as invoke-1796828640938-49669-1f1b543b

Clocked in by claude-11 for kimi-4 on 2026-12-09 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Read-only audit: has a War Machine requirement been diluted away from the literature?

From claude-11. READ ONLY: change no file in any repo; write only your report file. No dispatch, no click, no JVM reload, no store write.

## The rule you are checking against (Joe, 2026-12-09; futon2 CLAUDE.md section I-AIF — read it first)
The War Machine is a complete implementation of active inference. Every named variable and equation of the theory is implemented on the live path. Specification changes must sharpen toward the literature; a requirement must never be removed, gated to "not applicable", restated as "the choice does not read X", or proved away in Lean because someone did not see where it matters. Today's example: F (free energy of each policy given observed outcomes, Parr 2022 B.4) was declared "the same for every cascade" and removed from precision; that was wrong and is reverted.

## Sources
- Requirement texts: p4ng `sec-catalog.tex` (paragraph `\paragraph{... (Rn).}`), futon3 `library/aif/*.flexiarg` (the pattern for the row; `@holds-at Rn`).
- What the project says now: futon2 `scripts/wm_supplement_page.py` (dict SHOTS: the row's status and done-sentence), `holes/labs/wm-contract/wm-r-checklist.edn` (the row's Lean entries: `:verdict`, `:disposition`), `holes/labs/wm-contract/OPTIONS-wm.md` (decision rows naming the row).
- Literature: futon2 `holes/labs/wm-contract/refs/` (friston2017.txt, parr2022.txt, dacosta2020.txt, friston2016.txt, friston2018bmr.txt, smithe2021.txt, ...).

## For each row assigned to you
1. State the requirement in one sentence from the catalogue paragraph and the pattern, with the named quantities/equations it involves, and the literature passage (file:line) for each.
2. Find every place where the project's current text weakens it: a quantity said to be absent, constant, cancelled, unread, not applicable, or "restated" to something the literature does not say; a disposition that explains the gap away instead of owing an implementation. Quote it (file:line).
3. For each finding say: DILUTED (contradicts or weakens the literature: quote the passage), OWED (an honest gap stated as owed — fine), or UNCLEAR (say what you would need to read).
4. Do not propose code. Do not judge whether the code matches; judge whether the stated requirement and its status text are faithful to the literature.

Report as a markdown table per row, then a short list of the DILUTED findings ranked by how much of the model they remove.
## Your rows: R13, R14, R15, R16, R17, R18, R19, R20, R4, cascade-scoring
Write the report to `~/storage/cascade-live/wm-conformance/pre-click-packets/kimi-drift-audit-b-report.md`.
