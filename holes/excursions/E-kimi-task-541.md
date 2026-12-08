# E-kimi-task-541 — M-pattern-donkey E1: no pattern in headers of turns without an operator side

**Requisition:** in-progress — dispatched 2026-12-08T22:29:07Z to kimi-6 as invoke-1796768947708-48770-dc7bf3cb

Clocked in by claude-4 for kimi-6 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# E1: no pattern in the header of a turn without an operator side (M-pattern-donkey)

From claude-4. Design: `futon3c/holes/missions/M-pattern-donkey.md`, section "DERIVE, second pass", decision E1 and invariant I8. Joe, 2026-12-08: a turn without an operator side "shouldn't have a pattern retrieved to model it". One behaviour, one source file, tests.

## Goal

The turn header built by `wrap-surface-header` in `futon3c/src/futon3c/transport/http.clj` carries the pattern fact and the pattern block only when the turn's origin is `operator`. For every other origin (bells from agents, park resumes, work-order nudges, unknown) the header has no pattern fact on its `Prompt:` line and no `Pattern …` / `Pattern use:` block.

## What exists (read first)

- `wrap-surface-header` prints `Origin: <x>` using `(resolve-origin caller surface)` and then calls `(prompt-facts-line agent-id session-id surface render-target)`.
- `prompt-facts-line` renders the prompt-line segments, builds the `Prompt: …` line from them (`:pattern` and `:memory` segments and others), appends the block from `pattern-read-block` for the first `:pattern` segment, and calls `prompt-line/note-shown-text!` when a block was shown and a turn record id is present.

## Change

1. `wrap-surface-header` passes the origin it already computed to `prompt-facts-line` (add `:origin` to the options map it passes; keep the existing arities working, with a missing origin treated as NOT operator only when called from `wrap-surface-header`; the 3-arity and the existing 4-arity called directly with no `:origin` key keep today's behaviour so direct callers and tests of `prompt-facts-line` are unaffected).
2. In `prompt-facts-line`, when an `:origin` is given and it is not `"operator"`: leave every `:pattern` segment out of the facts, show no block, and do not call `note-shown-text!`. Other segments (memory and the rest) are unchanged. If no facts remain, return nil as today.
3. When the origin is `"operator"` the output must be byte-identical to what it is now.

Do not change `prompt-line/render!`, the pattern provider, or anything outside `http.clj` and tests.

## Tests

In `futon3c/test/futon3c/transport/prompt_line_header_test.clj`:

- New: with a `:pattern` segment registered and a library holding the pattern (see the helpers `temp-library`, `seats-flexiarg`, `segment`), a header for caller `"joe"` on surface `"emacs-repl"` contains the pattern fact and `Pattern use:`; headers for (a) surface `"bell"` from a registered-looking agent caller, (b) caller `"parked-resume"`, (c) caller `"work-orders"` contain neither the pattern fact, nor `Pattern ~`, nor `Pattern use:`, and still contain a `:memory` fact when a memory segment is registered.
- New: the operator header with the change equals, byte for byte, the string produced by calling `prompt-facts-line` the old way for the same segments (or pin the expected string literally).
- Existing tests in that file that assert a pattern fact on a header built with surface `"bell"` (the helper `header-for` at about line 128, and the tests near lines 22 to 90) must keep asserting what they assert, with the header built for an operator turn instead (caller `"joe"`, surface `"emacs-repl"`). Do not delete or weaken any assertion. If a test is specifically about a bell's reply contract and only incidentally mentions the pattern fact, split it: keep the reply-contract assertions on the bell header and move the pattern-fact assertion to an operator header. List every test you changed in your answer.

## Gates

From `/home/joe/code/futon3c`:
- `clojure -M:test -n futon3c.transport.prompt-line-header-test -n futon3c.transport.auto-bellback-test -n futon3c.transport.agreement-http-test -n futon3c.transport.warrant-handoff-test -n futon3c.agency.pattern-use-test -n futon3c.agency.pattern-card-provider-test` passes; give the counts;
- `clj-kondo --lint src/futon3c/transport/http.clj test/futon3c/transport/prompt_line_header_test.clj` shows no new errors or warnings in the lines you touched;
- `emacs --batch -l /home/joe/code/futon4/dev/check-parens.el src/futon3c/transport/http.clj test/futon3c/transport/prompt_line_header_test.clj` reports OK.

## Rules

- Work in `/home/joe/code/futon3c` on `master`. One commit, only `src/futon3c/transport/http.clj` and test files. Never amend, never `git stash`. Other agents commit to this tree; commit only your own paths.
- Do NOT reload anything into the running JVM and do not use the Drawbridge; claude-4 reloads after review.
- If any existing test outside the two files above fails because it expected a pattern fact on a non-operator header, stop and report it instead of changing it.
- Bell claude-4 back with: summary, commit sha, test counts, the list of changed tests.
