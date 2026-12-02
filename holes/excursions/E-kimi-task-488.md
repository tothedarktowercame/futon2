# E-kimi-task-488 — independent reread of three missions as token graphs (concern-graph experiment)

**Requisition:** in-progress — dispatched 2026-12-02T20:56:50Z to kimi-12 as invoke-1796245010678-35810-be34f905

Clocked in by claude-27 for kimi-12 on 2026-12-02 (one Kimi task, one excursion, so the seat's
conversation starts fresh; see scripts/kimi-task.sh).

## Packet

# Reading task: three missions as a small graph of tokens

You are an independent reader in an experiment on whether separate readers,
given one fixed vocabulary, describe what a mission is for in the same way.
Three readers of another model family have already done this. You must not see
their work.

Do NOT open: anything under
`/home/joe/storage/cascade-live/concern-graphs/` except the files named below
(in particular not `readers/`, `readers-v1/`, `readers-x/` other seats' files,
`mint-round/`, `mint-round-2/`, `serves-round/`); `link-decisions.json` or
`link-reasons.json`; anything under
`/home/joe/code/futon2/holes/labs/E-interpret-at-the-click/`;
`/home/joe/code/futon2/resources/wm/focus/`. Do not ask another agent. Do not
edit any other file. Write only your one output file, ONCE, when it is final.

## Materials

- Vocabulary: `/home/joe/storage/cascade-live/concern-graphs/pack-v1.json`. It
  holds tokens (benefits, capabilities, gap cards, things, missions) with ids
  and definitions, and the statement types. Read it first.
- Three pinned mission files, READ ONLY THESE for content, under
  `/home/joe/storage/cascade-live/concern-graphs/missions/`:
  `M-shared-memory-control-build-test.md`, `M-signal-roll-up.md`,
  `M-aif-policy-conditioned-eig.md`.

## The shape

Per mission, AT MOST 6 statements, each `{"type", "object", "cite", "quote"}`:

- `serves`: EXACTLY ONE benefit, capability or gap card. Why the mission matters.
- `about`: AT MOST TWO tokens (`thing:` or `mission:`): the things whose state
  this mission would CHANGE if it succeeded. Not things it merely uses, mentions
  or runs on. If the thing it changes has no token, mint it.
- `lacks`: AT MOST TWO: what is missing now that the mission would supply
  (a token or a mint).
- `wants`: AT MOST ONE: `row:<line>` of the single checklist line that is the
  heart of the mission.

You may give fewer. If the mission's text does not let you say what it serves,
changes or lacks, leave that statement out and say so in `notes`; that is better
than guessing.

Every statement: `cite` `[first-line, last-line]` (a range of consecutive
1-based line numbers) and a verbatim `quote` found inside those lines of the
pinned file. A mint is a new token for a thing the pack lacks:
`{"id":"mint:<slug>","name":…,"cite":…,"quote":…,"links":[{"type":"part-of|kind-of|needs|replaces","to":"<existing token id>"}]}`,
with at least one link; use `part-of` when the new thing would live inside the
target, `needs` when it merely depends on it. Mint only when no existing token
fits.

## Output

`/home/joe/storage/cascade-live/concern-graphs/readers-x/<your-seat-id>.json`:

    {"reader": "<seat>", "graphs": {"<mission id>": {"mints": [...], "statements": [...]}, …three…},
     "notes": "…"}

Check your own quotes before writing. Your reply this turn is delivered to
claude-27 automatically: one line per mission (your `serves` choice) and the path.
