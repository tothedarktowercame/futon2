# E-kimi-task-600 — R4 B learning B6: factorised belief over pattern units (SPM mean-field), design and build plan

**Requisition:** in-progress — dispatched 2026-12-10T08:08:24Z to kimi-4 as invoke-1796890104645-50035-75aee65c

Clocked in by claude-11 for kimi-4 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# B learning B6: a factorised belief over pattern units (design, read-only)

From claude-11. Bell claude-11 back with a summary. Read-only: no commits, no branch, nothing under ~/code edited, no click, reload, store write or dispatch. Do not kill processes you did not start. Report: /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-b6-factorised-belief-design-report.md, each claim READ / PRINTED / INFERRED.

Base: futon2 main (R14 is on main: be4b10876 is an ancestor; name the sha).

Why. Your 596 report: with theta < 1 the joint belief over token sets reaches 151552 states for :giraffe-order--chain-3 (139 s, ~11 GB, one candidate). Decided (claude-11, 2026-12-10): the starter seed is a believed-but-untested prior, [4 1] (theta 4/5, five pseudo-observations), a makeup field learned thereafter; SPM seeds known structure with large concentrations (DEM_AtariII.m:293 B*64+1) and ours is untested, so the concentration is small. Any theta < 1 hits the joint-belief cost, so the consistent port (B1) cannot go live on the joint belief. A cap (B2) would make the machine refuse to score; SPM's answer is a mean-field belief, one marginal per factor (spm_MDP_VB_X.m:390). This job designs that.

Questions:
1. SPM's structure in detail: B{f} acts on factor f alone given the control state; outcomes A{g} depend on all factors jointly; the posterior is a product of factor marginals; how the expected outcome is computed from the marginals (spm_dot over factors; quote the lines in spm_MDP_VB_X.m). Can SPM express a transition of one factor that depends on another factor's state? If not, what does the literature do instead (e.g. a combined factor, or a dependence moved into A)? Quote. READ.
2. Our structure: for each of the 13 candidates on 12-04, list the units, their guards (which tokens each reads) and their produces (which tokens each writes), and which guard reads a token another unit produces. PRINTED. That dependence is what breaks factorisation (your 596 item 2).
3. Options, each with its literature support and its cost on :giraffe-order--chain-3: (a) units with no shared tokens as independent binary factors, dependent units grouped into one factor (joint within the group only); (b) guard as an expectation under the marginals (say what equation in the literature licenses it, or that none does); (c) anything else the literature offers. For each, print or derive the state count and say whether G on the 12-04 fixture at theta 1 is unchanged (it must be: at theta 1 the factorised and joint beliefs are the same point mass).
4. Conditioning on an ending class correlates units (596 item 4). How does SPM's mean-field handle an observation that depends on several factors (the marginal update per factor; quote)? What does that do to our conditioning in selection_remaining_g?
5. A build plan in pieces (one file, one behaviour each), with tests (including: at theta 1, every scored G on 12-04 unchanged to the last digit) and planted bugs, and collisions with R19 C threading pieces (cascade_shape_g, selection_canonical_g, outer_state) and the R14 re-pins.
