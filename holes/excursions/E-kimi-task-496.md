# E-kimi-task-496 — Item 23: does a want click re-check pinned pattern sources at dispatch (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T01:02:32Z to kimi-2 as invoke-1796691752283-48196-c5b293bb

Clocked in by claude-27 for kimi-2 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27 to kimi-2. Read-only discovery. Edit no file under ~/code; write only your report.

Slice 1 of item 21 is accepted and on futon2 main as 0aae3a880. Thank you for the open+ticked observation; it is recorded as undecided.

Repo: /home/joe/code/futon2, branch main (do not switch branches, do not commit; another agent is committing test files there).

Background. Before the selection change, a selected action declared "interpretation sources" (pattern files from the library, each pinned by a hash). At dispatch the click re-read those files and refused if a hash no longer matched: the message is "cascade-sources: interpretation-source-hash-mismatch". The test `close-refuses-when-owned-pin-bytes-drift` in test/futon2/aif/full_loop_runner_test.clj (near :7780) pins that. On the new path the click selects a "want entry" (src/futon2/aif/want_execution.clj `build-entry`), and that test no longer meets the gate. The open question: does a want click check its pinned pattern sources at dispatch at all?

Questions, each with file path, function name and field names:
1. Where is the check that produces `interpretation-source-hash-mismatch`? What does it read from the selected action or entry (which keys), and what does it do when those keys are absent: pass, refuse, or record an absence?
2. Does a want entry's action carry those keys? Trace `build-entry` and whatever binds the entry in the runner. List the pins a want entry does carry (your earlier report mentions `:source-sha256`, `:excerpt-digest`, `:analysis-digest`, a canonical cascade digest, library commit) and say for each: which file or text it is a hash of, where it is computed, and where, if anywhere, it is re-checked later in the same click (at execution, dispatch, build, close).
3. On the want path, what stops a click from dispatching an author when a pattern file changed between selection and dispatch? Name the check, or say that nothing does. The want path refuses `:library-tree-dirty` somewhere: say when in the click that is checked and whether it covers this case.
4. If you can, show it in a throwaway `clojure -M -e` process: call the hash-mismatch check on a want-shaped action and paste the result. Do not run a click.

Say plainly where you could not tell; "I could not determine this from the code" is a better answer than a guess. Do not propose a design.

Report to /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/item23-pin-gate-report.md and end your answer with that path.
