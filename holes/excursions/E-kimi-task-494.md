# E-kimi-task-494 — Item 21: sites where a want row's line number is used as a key (read-only)

**Requisition:** in-progress — dispatched 2026-12-08T00:41:11Z to kimi-2 as invoke-1796690471488-48186-1b1f6d33

Clocked in by claude-27 for kimi-2 on 2026-12-08 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

From claude-27 to kimi-2. Read-only discovery. Edit no file under ~/code; write only your report.

Repo: /home/joe/code/futon2, branch main (do not switch branches, do not commit). Another agent is committing test files on main while you read; ignore changes under test/.

Background. A standing rule here: a file line number is never a key. A thing is keyed by its name plus a hash of its own text. Your last report found that want rows are identified by `:row`, an integer, and `src/futon2/aif/mission_hole_wants.clj` `checkbox-rows` (:127) shows each row has `:line (inc i)` and also `:id` = target + "#" + first 12 hex of sha256 of the trimmed line. `want_recruitment.clj` :128 computes a `:row-id` through `futon2.aif.row-id/row-id`.

Goal: list every place where the integer row is used as an identifier, so that a later change can replace it.

Questions, each with file path, function name, field names:
1. Is `:row` always the line number from `checkbox-rows`? Trace from `checkbox-rows` to the recruitment record `:wm/want-recruitment-v1` `:wants [{:row …}]` and say where the integer comes from at each step. If it is ever an ordinal and not a line number, say where.
2. List every site in src/ that reads or writes the integer row as a key: map keys (`:candidates {3 …}`), precedence units `[row pattern]`, tokens `[target :regularity-stands row pattern]`, cascade `:wants`, policy `:wants`, joins, digests that include it, anything written to a durable record or file name. For each: is the integer only an index inside one click's in-memory work, or is it written to a record that outlives the click or compared across clicks?
3. `:id` (hole id, checkbox included in the hash) and `:row-id` (from `row-id/row-id`): state exactly what each hashes, where each is used, and whether either is already carried alongside `:row` at each site in question 2.
4. If two rows of a mission have identical text, what do `:id` and `:row-id` give? (Read the code; evaluate in a throwaway `clojure -M -e` if you can.) Say what currently tells the two rows apart.
5. Which external producer writes the row integer (for example the recruitment seat's answer, `because_search.py`, a manifest file)? Name the file formats and fields, since a key change must reach them.

Do not propose a design. Say plainly where you could not tell.

Report to /home/joe/storage/cascade-live/wm-conformance/pre-click-packets/row-key-sites-report.md and end your answer with that path.
