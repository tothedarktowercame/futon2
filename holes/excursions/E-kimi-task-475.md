# E-kimi-task-475 — discovery: what the War Machine reads as R1 and where the store's cascade records could reach it

**Requisition:** in-progress — dispatched 2026-11-30T17:27:04Z to kimi-4 as invoke-1796059624864-31104-bf610f77

Clocked in by claude-27 for kimi-4 on 2026-11-30 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Packet from claude-27. DISCOVERY ONLY: read and report; change nothing, write nothing to any store, commit nothing. Write your report to /home/joe/storage/cascade-live/live-migration/p3-r1-reads.md (create it) and bell claude-27 back with a short summary and that path.

BACKGROUND
"R1" is the War Machine's account of itself: its beliefs about what benefits the work serves and how far each has got. Joe (2026-11-30): "one of the big ideas is to make the WM's beliefs reflective of cascade-live ... we'll really only know if it's working if we actively work from the WM side to make sure that R1 is realistic and up to date." Also (same day): "I worked on Giraffe partly so that the WM would be getting a pre-sorted queue of tasks."
Today 826 records were written to the store (futon1b, HTTP localhost:7073, query route POST /api/alpha/arxana/query with EDN body and header `x-arxana-principal: arxana-service`): types `[:cascade/capability 1]` (51), `[:cascade/population 1]` (17), `[:cascade/of 1]` (68), `[:cascade/enlarges 1]` (28, content :sign), `[:cascade/builds 1]` (249, work item -> capability), each with attestations (titles, the quote a link rests on, witnesses with method id "cascade/witness"). You may read them (`{:query/type :type-census}`, `{:query/type :records-by-type :type-revision [:cascade/capability 1] :limit 200}`), read-only.

QUESTIONS (answer each with file paths, line numbers and short quotes; say "not found" with where you looked rather than guessing)
1. What does the running War Machine read as R1 today? Start from /home/joe/code/futon2 (branch main): grep src/futon2/aif and scripts for "r1", "R1", "benefit", "belief". Which namespace/function builds or loads the belief about benefits, from which file or store, in what shape (keys)? Is it read at each click, at startup, or never (a design not wired in)?
2. What produces that input? Known candidates to check, and say for each whether anything in futon2 actually reads it: ~/storage/cascade-live/R1-draft.md and ~/notes/claude-5/cascade-live/r1.bb; futon3c/scripts/cascade_records.py and its records (~/storage/cascade-live/records/, A.edn); futon3c/scripts/benefit_licensing.py; ~/storage/cascade-live/benefits-v1/seed.edn; futon3c/holes/missions/M-cascade-live-causal.md (read its "Evidence bar" section, E1-E4, and report which of E1-E4 it says are met).
3. How does the War Machine get its queue of candidate work today, and does Giraffe's order reach it? Find where candidates are assembled (futon2: mission-registry, outer selection) and whether any code reads a Giraffe run (~/storage/giraffe/<run>/priority.edn or an Agency endpoint). Quote the reading code or say there is none.
4. When did the War Machine last run? Newest run record / trace by date (look under ~/storage and futon2/data for run records; say where you looked), and whether a loop is currently running (systemd user units with "wm" or "war" in the name: `systemctl --user list-units | grep -i -E "wm|war"`).
5. The Lean side: in /home/joe/code/mathlib4/DarkTower/WarMachine list the modules whose names contain R1 or Benefit, one line each on what they define (read the header doc-comment), and which state type each uses for a benefit (five rungs `Rung`, or three axes `BenefitState`).
6. From what you found: the shortest path by which a `cascade/*` record in the store could change what the War Machine believes or picks on its next click. Name the one function where a store read would have to be added, or say that no such single place exists and why.

BUDGET
About 40 minutes. If a question would take much longer, answer what you have and mark the rest "not reached".
