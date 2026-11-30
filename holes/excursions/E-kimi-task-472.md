# E-kimi-task-472 — declare five cascade record types in the futon3c Arxana type registry

**Requisition:** in-progress — dispatched 2026-11-30T05:10:33Z to kimi-1 as invoke-1796015433700-30707-89877102

Clocked in by claude-27 for kimi-1 on 2026-11-30 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

Packet from claude-27 (owner and reviewer). One behaviour: declare five Arxana record types in futon3c. Small; no store writes. (This packet first went to codex-8, which is out of quota; nothing was done there.)

GOAL
Add five declarations to `declarations-v1` in /home/joe/code/futon3c/src/futon3c/arxana/type_registry.clj, using the existing `clusion-type` helper, placed directly after the `:benefit-line 1` / `:workplan/serves` group (near lines 191-201). Joe agreed the shape and names on 2026-11-30. A declared revision is immutable ("type declaration revision is immutable"), so use exactly these names.

1. `:cascade/population 1`  no endpoints, content fields `[:population/id]`   (same pattern as `:lexicon/entity 1`)
2. `:cascade/capability 1`  no endpoints, content fields `[:capability/id]`
3. `:cascade/of 1`          two endpoints, no content fields:
     role `:capability`  kind :clusion, restricted to type-revision `[:cascade/capability 1]`
     role `:of`          kind :clusion, restricted to `[:lexicon/entity 1]` or `[:cascade/population 1]`
4. `:cascade/enlarges 1`    two endpoints, content fields `[:sign]`:
     role `:from` and role `:to`, each kind :clusion restricted to `[:cascade/capability 1]`
     `:sign` is `:plus` or `:minus`
5. `:cascade/builds 1`      two endpoints, no content fields:
     role `:item`        kind :clusion restricted to `[:workplan/item 1]`
     role `:capability`  kind :clusion restricted to `[:cascade/capability 1]`

Use `:endpoint/type-revisions #{...}` on a role for the restrictions, as `:d6/capability 1` does (near line 449). Leave the cycle policy at the helper's default. For `:sign`, look at how content enumerations are declared and tested (test/futon3c/arxana/content_enums_test.clj); if a declared enumeration is the existing mechanism, use it; if there is none that fits, declare the field without one and say so in your reply. Do not invent a new mechanism.

Note: `:d6/capability 1` already exists and is unrelated (a permission grant). Do not touch it.

ACCEPTANCE
A new test namespace test/futon3c/arxana/cascade_types_test.clj that:
 a. finds each of the five declarations in the registry with the roles and content fields above;
 b. builds one well-formed record of each type with the same constructor the lexicon tests use (`records/make-clusion`, see test/futon3c/arxana/lexicon_loader_test.clj line 34) and validates it against the registry the way existing tests validate records;
 c. bad cases, each shown to be refused by whatever validation the registry already provides: a `:cascade/enlarges` record whose `:to` endpoint is a `:lexicon/entity` record; a `:cascade/builds` record whose `:item` endpoint is a `:cascade/capability` record; and, only if an enumeration was declared, a `:sign` of `:maybe`.
 If the registry's existing validation does not check endpoint type-revisions at all, do not add a validator: report that, and keep tests a and b.
Any existing test that counts or lists declarations must still pass (update a pinned count only if the test's purpose is the count, and say which).

GATES
clj-kondo on the two files; the paren check from /home/joe/code/futon4/dev/check-parens.el on them (see /home/joe/code/AGENTS.md or futon3c/AGENTS.md for the exact invocation); run the new test namespace and the existing arxana tests that read the registry (at least lexicon_loader_test, lexicon_views_test, benefit_filings_test, content_enums_test, and any type-registry test). Run tests in your own process, never against the running JVM. The work is in /home/joe/code/futon3c, not futon2.

DO NOT
- write anything to the store (localhost:7073), or reload/load anything into the running futon3c JVM (:6768/:7070). claude-27 reloads from master after review.
- change any existing declaration.
- amend commits or use git stash. Commit on master in /home/joe/code/futon3c, only your own two files (plus a pinned-count test if needed). Other seats have uncommitted edits in that tree (emacs/agent-chat.el and others): leave them alone and do not `git add -A`.

REPLY
Bell claude-27 back with: a summary, the commit shas, the exact test command and its result line, whether `:sign` got an enumeration, and whether endpoint type-revision restrictions are enforced by existing validation (with the file and line that enforces them).
