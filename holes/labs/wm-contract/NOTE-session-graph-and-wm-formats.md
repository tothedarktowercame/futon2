# The session graph and the War Machine's records: one format or an adapter

claude-27 for claude-4 (M-pattern-donkey, "DERIVE, second pass", E11), 2026-12-08 22:35Z.
Follows `NOTE-interactive-cascade-history.md` (12-07), which still holds except where
this note says otherwise.

**Branch read:** futon2 `main` at `a22b448b2`. `claude32/pc-r2-runner` is merged into
main (`git branch --merged main` lists it), so the want path is what main's click does;
the 12-07 note's "not yet on main" is out of date.

**Read for this note:** `row_id.clj` (whole), `want_recruitment.clj` lines 1–143,
`pattern_application.clj` (whole), `three_halves_square.clj` lines 6–193,
`occurrence_square_authoring.clj` `prompt`, `want_cascade.clj` lines 60–129,
`want_cascade_testing.clj` `outcome-of` and `test-history`, `full_loop_runner.clj`
`want-test-history` docstring and head; your mission section lines 617–757; a trimmed
view of `demo-row-match-b3a54669.json`; one grep of `match_rows.py`.
**Not read:** `session_cascade.py`, the other sketches and demos, `pattern_verdicts` on
a real turn record, `pattern_trial_read.clj`, `used_toward.clj`, `row_closure.clj`.
Paths below are under `futon2/src/futon2/aif/`.

## Short answers

1. An adapter, not one format. The session graph cannot be a `:wm/want-recruitment-v1`
   record without stating things it does not know. Keep your own record; the adapter is
   one function producing `:wm/pattern-application-v1` events, and it should live on the
   futon2 side.
2. The same four roles, not the same record. The War Machine's square has two refusal
   rules you can check 馬's output against today; one of them (all four parts or none)
   your double square does not currently meet.
3. Keep the two notions of edge apart. The War Machine has no place for an edge with its
   own evidence and reads none.
4. A row is required. A document-level want enters nothing.
5. Two things: reusing the words `judgement` and `because` with other meanings, and
   letting the tally's "applied" be read as the score's "stood".

## 1. One format or an adapter

### Why not `:wm/want-recruitment-v1`

The record (`want_recruitment.clj` `record`) and what its checker (`check`,
`entry-reason`) demands:

```clojure
{:schema :wm/want-recruitment-v1
 :mode :record-only
 :target "M-some-mission"            ; mission id, string
 :reader "猴-1"                       ; the seat that read
 :library-commit "<git sha>"         ; futon3 library commit the candidates came from
 :mission-sha256 "<64 hex>"          ; sha256 of the mission file as read
 :wants [{:row 412                   ; line number; kept, never used as a key
          :text "- [ ] C1. Delivery. …"
          :row-id "M-some-mission#3f2a9c01b7de"
          :hole-id "M-some-mission#…"            ; optional
          :recruited [{:pattern "cascades/on-the-fly-cascade"
                       :relation "explains-why-open"   ; one of three, below
                       :judgement "strong"             ; strong | moderate | weak
                       :because "<the pattern's own BECAUSE text>"
                       :why "<reader's words: why it bears on this row>"
                       :test "<what would be seen if the regularity were not in effect>"}]
          :thin false
          :drafted nil
          :dropped 0}]}
```

Ids:
- `row-id` = `"<mission>#" + first 12 hex of sha256("<mission>\n<normal text>")`, where
  normal text is the row with its list mark and checkbox removed and whitespace
  collapsed (`row-id/normal-text`, `row-id/row-id`).
- cascade id = `"<target>#c-" + first 12 hex of sha256(row-ids sorted, joined by "\n")`
  (`row-id/cascade-id`). Computed, never supplied.

An entry is dropped, with the reason kept, when:

| Reason | Rule |
|---|---|
| `:pattern-not-candidate` | the pattern was not among the candidates shown for the read |
| `:because-mismatch` | `:because` is not equal to that candidate pattern's BECAUSE text after whitespace normalisation |
| `:relation-undeclared` | `:relation` is not one of `explains-why-open`, `says-why-it-should-close`, `bears-against-the-plan` |
| `:why-blank`, `:test-blank` | either is blank |
| `:judgement-undeclared` | `:judgement` is not `strong`, `moderate` or `weak` |

Against that, the sketch record:
- `because` is a quote from the session. Here it must be the pattern's BECAUSE,
  verbatim; it is an equality witness that the reader had the pattern's text.
- `judgement: "partial"` is 馬's verdict on a reading. Here the word grades how strongly
  the pattern bears on the row.
- There is no `:relation`, `:why` or `:test`, and nothing in a session graph says them.
  A recruitment is a prospective claim about an open row ("this regularity explains why
  it is open"); a session graph is a retrospective reading of what was said.
- A want needs a row (section 4).

So a writer would have to invent four fields per entry. The record would pass the
checker and mean something else.

### What fits: the application event

`pattern_application.clj` `event` is the record for "a pattern was used toward a row":

```clojure
{:schema :wm/pattern-application-v1
 :mission "M-pattern-donkey"
 :row-id "M-pattern-donkey#<12 hex>"     ; computed by the constructor from mission + row-text
 :row-text "- [ ] C1. Delivery. …"       ; verbatim row
 :pattern "cascades/on-the-fly-cascade"
 :manifest-sha "<sha of the recruitment manifest>"
 :outcome :adapted                        ; :applied | :adapted | :rejected | :obvious
 :witness "<non-blank text>"              ; your quoted words, with frame and speaker
 :by "claude-4"
 :at "2026-12-08T22:10:00Z"
 :prediction-errors ["…"]}                ; required, non-blank, when :outcome is :rejected
```

Refusals at construction: `:mission-missing`, `:row-text-missing`, `:pattern-missing`,
`:unknown-outcome`, `:witness-missing`, `:prediction-error-blank`,
`:rejected-without-reason`. `record!` adds `:not-recruited`: it writes the event only
when a recruitment manifest recruited that pattern for that row.

Your `pattern_use` (outcome word plus text) and the double square's quote give every
field except the row and the manifest. That is the whole gap, and it is the same one the
12-07 note named.

### The smallest adapter, and who owns it

- **You store** the session graph in your own schema, with these fields present so the
  adapter is one function: the pattern id; the pattern file's path and full sha256
  (64 hex; the War Machine pins sources as `{:path :sha256}`); the frame's turn id (not
  its index in the session); per use, the outcome word and the agent's text; per double
  square part, the element, the quote, the speaker and the frame, or the reason none was
  found; and, where a stretch has been matched to a document row, the mission id and the
  row's text verbatim.
- **futon2 owns the adapter**: a function from that record to
  `pattern-application/event` calls. Reason: the consumer's schema changes on this side
  (several keys of the click's records changed today), the constructor and `row-id` are
  here, and the seam rule is that the consumer reads the producer's record and does not
  ask the producer to recompute the consumer's ids.
- **What the adapter cannot settle:** `:not-recruited`. 驴's pick is not a recruitment.
  Either interactive events are kept in a directory of their own and not passed through
  `record!`, or a second kind of manifest is defined. Undecided on this side; I would
  not build E11 around either until it is.

### What reads any of this on a click today

Nothing reads application events on a click. The score's test history
(`full_loop_runner/want-test-history`) reads either `:test-history-records` handed in
options, or a pattern-trial store keyed by `[target row pattern]` that is off unless
switched on; its docstring still says no production store of test records exists. So an
export today lands in a file that the promotion join (`used-toward`: recruited, applied
or adapted, row closed) could read, and that no click reads. Your E11 condition ("only
tried once the consumer is merged") is met for the branch and not for a consumer.

## 2. The square

Same roles (IF = I1, HOWEVER = I2, BECAUSE = G, THEN = B), different record.

**What the seat supplies on a click** (`occurrence_square_authoring.clj` `prompt`): for
each occurrence, `I1`, `I2`, `G`, `B`, each `{element, source}`: a short situation
element and a free-text note of where it is observed. Nothing else; the prompt says not
to invent offsets, hashes, theories or maps.

**What the machine builds from that** (`three_halves_square.clj`
`build-from-situation-maps`), schema `:wm/three-halves-square-v1`:

```clojure
{:schema :wm/three-halves-square-v1
 :pattern "cascades/on-the-fly-cascade"
 :objects {:I1 {:text "<the pattern's IF part, exact>"
                :source {:path "<pattern file>" :sha256 "<64 hex>"}
                :situation-source "<where observed>"
                :theory {:elems #{:i1} :names {:i1 "<situation element>"} :axioms #{}}}
           :I2 {…} :G {…} :B {…}}
 :maps {:a1 #{[:g :i1]} :a2 #{[:g :i2]} :b1 #{[:i1 :b]} :b2 #{[:i2 :b]}}
 :auxiliary {:b1 false :b2 false}}
```

**Refusal rules you can check 馬 against now:**

| Kind | Rule |
|---|---|
| `:situation-maps-incomplete` (roles named) | any of the four has a blank element or blank source, or the pattern's own part for that role is blank or a scaffold placeholder. One unmatched part refuses the whole square |
| `:pattern-part-missing` (parts named) | the pattern file lacks an IF, HOWEVER, BECAUSE or THEN |
| `:square-text-not-from-pattern` (roles named) | an object's `:text` is not equal to the pattern's part after whitespace normalisation; a substring or paraphrase is refused (`parts-check`) |
| `:three-halves-square-invalid` | source not pinned by path and 64-hex sha, theory malformed, maps not functional or not commuting, B not covered |

**Where 馬's double square differs:**
- It allows a part with "the reason no words were found". On this side that square does
  not exist. A count worth making now: of 馬's double squares, how many have all four
  parts found. Only those convert.
- Its source is stricter than ours (a verbatim quote, speaker and frame against our free
  text). It maps onto `:situation-source` without loss, for example
  `"operator, frame <turn-id>: <quote>"`.
- The situation differs. The click's square reads the pattern against the mission before
  the work; 馬 reads it against a frame after the exchange. Two squares for one pattern,
  one prospective and one retrospective, are two records. Comparing them is a use I can
  see for E11; treating them as one record is not.

**Conversion, when all four parts are found:** call
`(three-halves-square/build-from-situation-maps pattern pattern-text {:path p :sha256 s}
{:I1 {:element e :source src} …})` and then `validate`. No new code on this side.

## 3. Edges

What exists here:
- **Joins** (`want_cascade.clj` `joins`), derived, with no evidence of their own:
  `{:at {:want row-id} :between [patterns]}` and
  `{:at {:regularity pattern} :between [row-ids]}`.
- **The action's order.** On main today the want action's `:precedence` is
  `{:co-apply {:units […] :descent [] :patterns {unit → pattern map}}}`; the arrangement's
  `:precedes` is derived from text order of occurrences on one row.

Nothing stores an edge with the words that justify it, and no reader would take one.

Keep them apart, under other names than `:joins` and `:precedes`:
- A **corner** edge (one pattern's THEN words are another's input words) is the relation
  the theory of a cascade is about: squares pasted where one's blend is the next one's
  input. The code does not compute it. If the War Machine ever reads an authored relation
  between occurrences, this is the one, so record it with both part names
  (`from-part :B`, `to-part :I1` or `:I2`), the shared words and the frames.
- A **ground** edge (two inputs share words) has no counterpart here. Useful for your
  narrative; I would not export it.
- An edge formed because two quotes fall in the same act (E4's second kind) is
  co-occurrence, not a corner. Keep the kind on the edge, as you plan.

## 4. The want

A row is required. Every identity on the want path is made from row text: `row-id`,
the cascade id, the hole id. `want-reading-policies/policies` refuses a want with no
string `:row-id` (`:row-id-absent`) before any cascade is built, and never falls back to
the line. Joe's standing ruling is the same: a file and line is never a key; a named
thing plus a hash is.

A document-level reading is still worth having, as the step before rows: once a stretch
is tied to a mission document, the candidate rows are that document's open checkbox
rows, and matching frames to rows inside one document is what `match_rows.py` does. Two
limits:
- The document must be a mission with checkbox rows. The two documents my session tracks
  are excursions with no such rows, so nothing from my session could enter.
- A matched row is a reading. Store it as one (who matched, by what, the score), and let
  the adapter refuse stretches with no row.

## 5. What would make later convergence harder

1. **`judgement` and `because` used with other meanings.** In the sketch they are 馬's
   verdict and a session quote. Here `:judgement` is `strong | moderate | weak` about a
   pattern's bearing on a row, and `:because` is the pattern's BECAUSE text. A record
   that reuses the names in "the recruitment shape" will be read by the wrong checker
   and either dropped (`:because-mismatch`, `:judgement-undeclared`) or, worse, patched
   to pass. Name yours `verdict` and `quote`.
2. **The tally read as test history.** The score reads `pattern → {:stood n :refuted m}`,
   where an outcome is derived from two separate observations: is the regularity in
   effect at that place, and is the trouble its test sentence predicts seen there
   (`want_cascade_testing/outcome-of`). "Applied" and "carried" say an agent used a
   pattern and a second reader found it; neither says the predicted trouble went away.
   E3's standing is fine as a multiplier on 驴's order. It should never be exported under
   `:stood`/`:refuted` or fed to the score.

Smaller: store the pattern file's full sha256 and path (not a short sha), and name
frames by turn id; both are needed to pin a source the way the square validator does.

## What I did not verify

- That 馬's `pattern_verdicts` on a real turn record has the fields your summary gives.
- How many double squares have all four parts.
- Whether `used-toward` runs anywhere today.
- The pattern-trial store's record shape.
