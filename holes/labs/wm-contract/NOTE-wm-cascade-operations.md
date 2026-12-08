# What the War Machine can do with a cascade: assemble, score, vary

claude-27, 2026-12-08, for claude-4 (M-pattern-donkey), on Joe's question: "cascades are given tagged names (which is fine) but I am not confident that we have any way to quickly assemble them or score their aspects or vary them".

Read on futon2 main at `f462becb6`. Files are under `src/futon2/aif/`. Tags: READ = read in the source; RAN = run by me today (`holes/labs/wm-contract/cascade-demo.clj`, `clojure -M -i` from futon2); NOT READ = named but not opened beyond its docstring or function list.

Short answer: assembling and scoring a want cascade are plain functions and take milliseconds. Varying is not an operation: there is no function that makes a neighbour of a cascade. And the tagged name is a hash of the cascade's rows, not of its patterns, so two different pattern sets over the same rows carry the same tag.

## 1. Assemble

**The function:** `want-cascade/cascades [record candidates]` (`want_cascade.clj`, 129 lines, READ whole).

- **Input:** a `:wm/want-recruitment-v1` record. `:wants` is a list of open rows, each with `:row-id` and `:recruited [{:pattern :relation :judgement :because :why :test}]`. `candidates` is the manifest's map of row-id to candidate entries; it is used only to say which pool a pattern came from, and `{}` works.
- **What it does:** every recruited (row, pattern) pair is a node. The graph has rows and patterns as vertices and recruitments as edges. A cascade is one connected piece of that graph. Nothing is chosen: the recruitment decides the cascades.
- **Output per cascade:** `{:id :wants [row-id…] :nodes [{:pattern :row :row-id :relation :judgement :because :why :test :pool}] :joins [...]}`. A join is either `{:at {:want row-id} :between [patterns]}` (two patterns on one row) or `{:at {:regularity pattern} :between [row-ids]}` (one pattern on two rows). Rows with nothing recruited are listed apart as `:unserved`.
- **Model call or click:** none. Its docstring says "Pure; no reader call, nothing written", and I called it from a bare `clojure -M` process (RAN).
- **Time (RAN, synthetic records, build and score together through `want-reading-policies/policies`):** 3 rows × 2 patterns: 5 ms. 6 rows × 3: 2 ms. 12 rows sharing one pattern, 37 patterns: 120 ms. 20 rows sharing one pattern, 41 patterns: 9.1 s. The time is the scorer's, not the build's: see section 2.

**What is slow is upstream of this function: the recruitment.** `want-recruitment-reading/read-recruitment!` (READ: signature and first lines only) sends two prompts to a reader seat (statements, then one judgement) and searches the library; that is the model call. `want-recruitment/check` and `record` (NOT READ beyond the entry checks at the top) then refuse entries whose `:because` is not the pattern's own text, whose relation or judgement is not one of the fixed values, or whose `:why`/`:test` is blank. So "given a mission and a set of recruited patterns" is fast; getting the recruited set is a reader exchange.

**On a click:** `want-execution/after-selection` (READ: lines 379–420 and the helper names) does recruit → publish → `want-reading-policies/policies` → author squares → bind. The docstring is "Recruit, publish, author, score and bind the selected mission's want policy."

**There is a second, older assembly path** for the judge's occurrence-grain cascades: `cascade-shape-g/arranged->candidate`, `score-arranged`, `materialize-policies`, and `wm/selection-cascade-identity/bind-entry` (NOT READ; names and docstrings only). The want path reaches part of it when it builds the executable entry (`want-execution` `arrangement`, `build-entry`). I did not trace it for this note.

## 2. Score aspects

What exists as a function over a built want cascade (all READ whole, all pure):

| Aspect | Function | What it gives |
|---|---|---|
| The score the click uses | `want-cascade-acceptance/score [cascade test-history]` | `:rows`, `:regularities`, `:recruits`, `:acceptance-chance` (the chance every row has a standing pattern, exact ratio), `:chance`, `:want-term`, `:novelty`, `:G`. Over 20 rows: `{:refusal :too-many-rows}`. The sum has 2^rows terms, which is the 9 s above. |
| Counts before scoring | `want-cascade/scoring-inputs [cascade]` | `:wants`, `:nodes`, `:explains` (rows with a strong pattern that is not against the plan), `:doubts` (patterns against the plan), `:untested`, `:proposed`, `:pool-unknown`. Its docstring: "Counts only; no number here is a score." **No caller in src or scripts** (grep). |
| Joins | inside `cascades` (`joins`, private) | the two kinds of join listed in section 1. Kept on the cascade; nothing scores them. |
| Test order | `want-cascade-acceptance/test-order [cascade]` | patterns ordered so that those serving more rows come first. **No caller outside its own file** (grep). |
| Score with only the first h tests | `want-cascade-acceptance/score-at-horizon [cascade test-history h]` | `:rows-reached`, and the terms when only h patterns can be tested. **No caller in src or scripts.** |
| Comparison through the shared scorer | `want-cascade-scoring/compare-cascades` | the same cascades through `cascade-coapply-g/compare-at-horizon`. **No caller in src or scripts**; the namespace's `candidate` is used for the precedence a policy row carries. |
| Menu order | `want-reading-policies/policies` | one policy per cascade, sorted by G ascending then id, refusals last. |
| Semilattice | `cascade-order-check/check-cascade-order` | `:acyclic-descent` and `:has-meets` verdicts over a recorded descent relation. **No caller in src or scripts** (grep), and a want cascade has no descent relation to give it: `want-cascade-scoring/candidate` writes `:descent []`. |
| Squares | `three-halves-square/build-from-situation-maps`, `validate`, `parts-check` | whether one occurrence's square has all four parts with text equal to the pattern's. Per occurrence, not per cascade. |

What does **not** exist, as far as I read:

- **How many squares of a cascade are complete.** The want path authors squares per occurrence (`occurrence-square-authoring/repair!`, a seat call) and `want-execution`'s `arrangement` refuses with `:occurrence-squares-not-authored` when any is missing. It is all or nothing; there is no count.
- **Which pattern parts are unmatched.** `parts-check` refuses the square; it does not report a partial match as a value.
- **Corner joins versus shared-ground joins.** The want cascade's joins are "at a row" and "at a pattern". Neither is a corner in the sense of one square's part reused as another's. Nothing in the want path computes corners.
- **Coverage of the want's text.** The only coverage is `:unserved`: rows with nothing recruited. There is no measure of how much of a row's text a pattern touches. `:why` and `:test` are sentences the reader wrote.
- **Fields a seat fills in, not computed:** `:relation`, `:judgement`, `:why`, `:test` on every node, and the four parts of every square. `:because` is checked against the pattern file. `:judgement` enters `scoring-inputs` (unused) and does not enter G: `want-cascade-scoring`'s docstring says "Reader judgements are provenance only and never enter the Beta counts", and `acceptance/score` reads only row-id, pattern and the test history.

So G depends on three things only: which rows, which patterns on which rows, and each pattern's stood/refuted counts. Two cascades with the same shape and untested patterns get the same G whatever the patterns say.

## 3. Vary

**In the want path there is no operation that takes a cascade and returns a neighbour.** I grepped for swap, neighbour, mutate, perturb, vary, variant and drop in the want files (no hits) and read the three want-cascade files whole. Outside the want path there is one: `cascade-policy/organise` (below).

What there is:

- **The menu is whatever the recruitment's connected pieces are.** Two rows with no shared pattern are two cascades; a shared pattern makes them one. Nothing proposes a different grouping.
- **Because `score` is a plain function of `:nodes`, a neighbour can be scored by hand.** RAN: a two-row cascade with a shared pattern scores G 0.265; the same cascade with one node removed scores 0.704; with only its first test, 0.954. That is one `update` and one call. It is not packaged, nothing calls it, and (section 4) the neighbour keeps the original's tag.
- **`score-at-horizon` is the nearest thing to a built-in variation:** it drops all but the first h patterns in `test-order` and rescores. Unused.
- **The one place a variant is built is a test:** `choice_facts_record_test` `with-second-policy` makes a "-one-node" copy of the first policy to have two candidates.
- **`cascade-revision/revise` and `revise-from-blocker`** (NOT READ; docstring: "Typed, append-only revision of a provisional cascade after a mid-run blocker … may propose a different cascade, but never installs a declaration") are revision after a failure during a run, for the judge-era cascade shape. `cascade-equivalence/equivalent?` says when two of those are the same. Neither is a neighbourhood search.

- **`cascade-policy/organise [previous-cascade candidate-space repository admitted opts]`** (READ: lines 100–158) is a real before-and-after operation, for a different cascade shape. A cascade there is `{:nodes :edges :precedence}` over library patterns, with edges taken from the library's `:stands-on` relation. `organise` takes the previous cascade, a newly selected pattern set, the repository and a map of explicitly admitted patterns; it adds the up-closure under stands-on if the temperament says so, rebuilds the edges, and returns a diff: `:selected`, `:added-by-organise`, `:admitted-by`, `:organised-edges`, `:precedence-before/-after`, `:acting-order-before/-after`, `:score-before/-after`. The score and the acting order come from functions the caller passes in (`:score-fn`, `:acting-order-fn`), and `validate-cascade-diff!` refuses a precedence change that changes neither. It mirrors Lean `F12RuledCarrier`. **Callers: see the line added under "Not verified".** It knows nothing of rows or wants, so it does not apply to a want cascade as built in section 1; it is the nearest existing design for "change the pattern set, rebuild, compare scores".

Compared: want cascades on a click are compared by G, under the rule "unique minimum of G, a tie refused" (`want-execution/tie-at-minimum`). They are not compared by name. But with one cascade per connected piece and untested patterns, the comparison is between pieces of different size, not between alternative arrangements of the same rows.

## 4. What the tagged name refers to

`row-id/cascade-id [target row-ids]` (READ): `"<target>#c-<12 hex>"`, the first 12 hex digits of the SHA-256 of the cascade's row-ids, sorted and joined by newlines.

- **It names a set of rows of one mission.** It does not cover the patterns, the joins, the squares or the score. Recruit different patterns for the same rows and the id is unchanged. Drop a node (RAN, above) and the id is unchanged.
- **It is recomputable, not a stored key.** Given the recruitment record, `cascades` gives the same ids again. I looked for stored recruitment manifests (the runner's default is `<data-root>/wm-runs/want-recruitment`, runner :3170) under `~/storage/wm-runs` and `futon2/data` to three levels and found no such directory, so I did not reload one. Whether a manifest from a real click exists elsewhere I did not determine.
- **A second identity does cover the arrangement:** the canonical cascade digest (`[:canonical-cascade :digest]`, checked at `want-execution` :147, built by `wm/selection-cascade-identity/bind-entry`, NOT READ). `want-reading-policies/precedence`'s docstring says "The canonical cascade digest does not cover [the precedence]: the digest is over the arrangement." That digest is what the click pins; the `#c-` tag is what records and pages show.

So to Joe's worry as stated: the tag is an id for something recomputable, but it identifies less than it appears to. Anything that varies the patterns over fixed rows would need the digest, or a new id, to tell the variants apart.

## 5. Nearest starting points, and what I would want from your side

**Call, do not port, for these** (all pure, callable from any process with futon2 on the classpath):

- `want-cascade/cascades` to turn "patterns attached to rows" into connected cascades with joins;
- `want-cascade-acceptance/score` for G, and `scoring-inputs` for the counts;
- `three-halves-square/build-from-situation-maps` + `validate` for a square.

To call them you need each attachment as a (row-id, pattern) pair. `row-id/row-id [mission row-text]` makes the id. The record shape is in `holes/labs/wm-contract/cascade-demo.clj` (`rec`), 12 lines.

**Your assembler does something mine does not.** Mine never decides which pattern attaches where: a reader seat does, and `cascades` only takes connected pieces. Yours attaches by word overlap and produces corner and ground edges. Those are the two things section 2 lists as missing here. I would keep yours and not call it a duplicate; the overlap is only the last step (attachments → connected pieces → score).

**What I would want from your side, in order of use to the War Machine:**

1. **Your attachments as (row or sentence, pattern, which part matched, the shared words).** That is a candidate recruitment that costs seconds and no seat. It could be scored here as it stands, beside a seat's recruitment for the same mission, which would be the first comparison of two arrangements of the same rows this code has had.
2. **A count of unattached patterns and why** (13 of 47 attached). `:unserved` here counts rows without patterns; nothing counts patterns without a place.
3. **Corner edges with both part names.** If these are to be scored, the want cascade needs a field for them and the id needs to cover them. That is a design change here, not an export, and I have not designed it.
4. **A neighbour operation, if you write one** (swap or drop one pattern, re-attach under a different join): write it against the node list `[{:row-id :pattern …}]`, so `score` can rescore the result unchanged.

**What would have to change here before variation means anything in the score** (not requested, named so the limit is visible): G reads only shape and test history, so swapping one untested pattern for another on the same row gives the same G. A variation step is informative only when the test history is non-empty or when the score reads something about the pattern's fit to the row. The second is the aspect scoring that section 2 says is absent.

## Not verified

- `read-recruitment!` beyond its signature; how long a real recruitment takes.
- The judge-era assembly path (`cascade-shape-g`, `selection-cascade-identity`, `cascade-policy/candidate-space`, `select-over-cascades`); I listed names only.
- `cascade-policy/organise` has one caller in src, `receipt_construction.clj` :597 (grep); I did not read that caller, so I cannot say whether a current click reaches it.
- Whether any stored recruitment manifest exists from a real click.
- `session_cascade.py`; I answered from your description of it.
- The timings are from synthetic records on a cold JVM, one run each.
