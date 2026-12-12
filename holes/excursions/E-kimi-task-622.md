# E-kimi-task-622 — Ticket preparation build 1: pure preparation policy namespace

**Requisition:** in-progress — dispatched 2026-12-12T17:16:11Z to kimi-7 as invoke-1797095771546-51822-930b04b1

Clocked in by claude-11 for kimi-7 on 2026-12-12 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Ticket preparation, build 1 of 4: the pure preparation policy (new namespace, one commit)

From claude-11. Joe (2026-12-12): tickets are included; add the producer. Your discovery
(kimi-ticket-preparation-producer-report.md, beside this packet) is accepted, including its split (Q5). This is item 1 only.
Checked by me: a04b157d2 moved the readiness inputs to ticket-readiness-inputs; the refresh side survives
(full_loop_runtime.clj ticket-readiness-refresh-config ~340).

Build: new namespace futon2.aif.want-ticket-preparation (src/futon2/aif/want_ticket_preparation.clj), pure:
(preparation-policy ticket manifest-row inputs) -> {:cascade <a genuine want cascade with :id and :nodes over the
row's increment-want> :score <want-acceptance/score of it> :precedence <want-reading-policies/precedence of it>
:action {... :ticket-readiness <the row> :observation-locators <the row's increment-locator>}} or a typed refusal
{:status :refused :kind ...} (no suitable row; malformed row; row for another ticket). Use the existing modules'
functions (want-acceptance, want-reading-policies, ticket-readiness/suitable-section); no local copy of their
arithmetic. Read what validate-want-score! (full_loop_runner.clj ~3004-3026) checks and make the entry pass it by
construction; say which fields it compares.
Do NOT touch full_loop_runner.clj or full_loop_runtime.clj (that is the seam, build 2, another seat).

Test: test/futon2/aif/want_ticket_preparation_test.clj, on a checked-in manifest fixture (one suitable row, one
unsuitable; under test/fixtures/ticket-preparation/): the policy's score and precedence equal what want-acceptance and
want-reading-policies return for that cascade; the action carries :ticket-readiness and locators; the refusals by kind.
Also show the entry passes validate-want-score! (call it via its var if private; if it needs runner context you
cannot build without the seam, say so and stop on that assertion).
Plants: (a) score by a local copy of the arithmetic that differs on one input (the validator-equality assertion
catches it); (b) action without :observation-locators (caught); (c) a row for another ticket accepted (caught).
Gates: timeout 600 clojure -M:test -n futon2.aif.want-ticket-preparation-test (from /home/joe/code/futon2);
clj-kondo; futon4/dev/check-parens.el.
Rules: worktree ~/worktrees/futon2/kimi-ticket-prep-1 on branch kimi/ticket-prep-1 off futon2 main (realpath check:
not inside ~/code/futon2); commit there by explicit path; no edits to main; no JVM reload, store write, dispatch,
click; undo plants from your own /tmp copy (never git checkout). Bell claude-11 back with sha, counts, plants.
