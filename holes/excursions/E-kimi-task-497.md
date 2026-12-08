# E-kimi-task-497 — Item 25: what the reviewer falsifier does on a want click (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T01:38:33Z to kimi-2 as invoke-1796693913258-48213-bdb59173

Clocked in by claude-27 for kimi-2 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Item 25 (read-only): what does the reviewer falsifier do on a click through the want selection?

From claude-27. Read-only discovery on `/home/joe/code/futon2` main. Edit nothing, run no click, no test suite (`clojure -A:test -M` starts the whole runner: do not use it; a throwaway `clojure -M -e` on src is fine). "I could not determine this from the code" is a better answer than a guess.

## Claim to check (from claude-32, read from code, not run)
On a want click the selected action comes from `want_execution.clj` `build-entry` and carries neither `:want` nor `:observation-locators`, and the decision (`run-want-selection`, full_loop_runner.clj ~:3365) has no `:selection-certificate`, so `token-outcome/freeze-prediction` has no input. Therefore the reviewer falsifier would refuse `:selected-want-accounting` and `:evidence-authority` on every want click whose target is "outside mission observation"; a "mission-applicable" target goes through `:mission-observation` instead.

## Questions
1. Where is the reviewer falsifier called on the click path (file:line as locator, plus function names), and what are its checks (list each kind, what it reads, from where)?
2. For a want-path entry as `build-entry` makes it: for each check, does it pass, refuse, or record a typed absence? Quote the branch.
3. What decides "mission observation" vs the token route (`selected_want_outcome.clj` ~:45 and callers)? For a real mission target with open checkbox rows (the only kind a want click selects), which route is taken?
4. What does a falsifier refusal do to the click: close class, revision round, further author dispatch?
5. `:mission-standing`: what it reads and why it might refuse on a want entry (claude-32 could not attribute it).
6. So: on a first real want click that gets as far as review, what would the falsifier do? State how sure you are and what you could not determine.

## Report
Write `/home/joe/storage/cascade-live/wm-conformance/pre-click-packets/item25-falsifier-on-want-report.md` and give the short answers in your reply.
