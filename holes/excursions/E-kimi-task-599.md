# E-kimi-task-599 — R19: how the literature learns C (SPM c accumulation, Sajid 2021) and what learned C would choose on 12-04

**Requisition:** in-progress — dispatched 2026-12-10T08:02:27Z to kimi-5 as invoke-1796889747449-50034-9207f56c

Clocked in by claude-11 for kimi-5 on 2026-12-10 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# R19: how the literature learns C, and what learned C would choose (read-only)

From claude-11. Bell claude-11 back with a summary. Read-only: no commits, no branch, nothing under ~/code edited, no click, reload, store write or dispatch. Do not kill processes you did not start. Report: /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/kimi-r19-c-learning-literature-report.md, each claim READ / PRINTED / INFERRED.

Base: futon2 main (name the sha). Your previous report: kimi-r19-c-threading-plan-report.md (E-kimi-task-597). Two things in it need settling before the scorer reads a learned C:

(a) The update you cited, Smith 2022 eq. 34 (smith2022.txt:620-627), is the update for D (initial states), not C. The C update you quoted from SPM (spm_MDP_VB_X.m:1146-1159) is the one for preferences: dc = the observed outcome, masked by c > 0, added with eta, no forgetting.
(b) Replaying the 29 recorded terminal endings (focused 1, unrelated 14, stop-the-line 14) makes stop-the-line the most preferred class (0.569 with omega 9/10). An agent that learns to prefer what it observes is what the SPM rule does; the question is whether that is the literature's intended use and what the literature says about it.

Questions:
1. SPM's c accumulation in full: is it inside the loop over time steps t (does every time step's outcome count, or only the last)? Is c in count space with C = log of normalised c, or added to log preferences? Where is C computed from c (file:line)? Quote the lines. READ.
2. The literature on learning preferences: refs/sajid2021.txt (search "preference", "prior preferences", "learn"), and any other file in holes/labs/wm-contract/refs/ that learns C. What does it say happens when an agent learns C from its own outcomes (it comes to prefer what it frequently observes)? Under what conditions is C learning used, and is C ever kept fixed while A, B, D learn? Quote with line numbers. READ.
3. Our code's update (task_learning.clj advance-c-trial :71-122): does it match SPM's (mask, eta, no omega, per time step)? List each difference. READ.
4. PRINT on the 12-04 fixture, every policy's click-1 G (epoch sum, as on main) and pi, the argmin and the action, with the terminal C replaced by: (i) the replay as the code does it (eta 1, omega 9/10); (ii) the SPM rule (mask c > 0, eta 1, no omega, seed kappa * c-kit with nye 15); (iii) today's literal. Also stopping's pi in each.
5. Which of the 29 endings came from clicks made under an earlier machine (before the task choice existed as now: before piece 0 / the trial era)? Give the click dates and what selected them, as read from the receipts. READ/PRINTED. Do not judge whether they should count; list the facts.
