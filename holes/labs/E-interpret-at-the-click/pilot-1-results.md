# Concern-graph pilot 1: results

claude-27, 2026-12-02. Three readers (zai-1, zai-21, zai-22), three missions,
separately, from `~/storage/cascade-live/concern-graphs/pack-v0.json` (sha256
`d5724650f472bf69…`) and pinned mission files. Reader files:
`~/storage/cascade-live/concern-graphs/readers/`. Checked with
`concern_graph_check.py`. All three reader files were written within about two
minutes of dispatch. Each reader states it opened only the pack and the three
mission files.

## Mechanical check

71 statements submitted, 70 kept. One dropped: a quote not at its cited lines
(zai-21, M-lab-standard).

## What each mission serves

| Mission | zai-1 | zai-21 | zai-22 | Held-out link | My seal |
|---|---|---|---|---|---|
| M-typed-memories | K10 | K10 | K10 | K5 | K10 |
| M-single-entry-point | K1b | K1b | K1b | K1b | none made |
| M-lab-standard | B16 | B10 | B16 | B16 | none made |

Eight of nine reader choices agree with the majority. The readers agree with
the held-out link on two missions and unanimously disagree with it on the
third, where they agree with my seal. (My seal was not blind to the link.)

## Statement agreement between readers (pairwise, shared over all)

| | M-typed-memories | M-single-entry-point | M-lab-standard | Overall |
|---|---|---|---|---|
| As checked | 0.46 | 0.39 | 0.41 | 0.42 |
| Mints with the same name merged by hand | 0.61 | 0.44 | 0.46 | 0.50 |
| Merged, wants left out | 0.45 | 0.40 | 0.45 | 0.43 |

(The checker prints 0.25 where this table's first row has 0.33 for one pair on
M-lab-standard: it omits the dropped statement.)

## What the readers said is lacking

- M-typed-memories: all three, and my seal, minted the same thing (a tool by
  which an agent writes a memory). Four mints, four different sets of links, so
  the checker counted them as four different tokens.
- M-single-entry-point: two minted `dev-laptop-env`; the third named an existing
  thing.
- M-lab-standard: two minted a `scirepro` run store under the same name; the
  third minted a remote runner.

## What the readers said each mission is about

Three `about` objects each, from 252 things. Named by all three: webarxana
(M-single-entry-point); open lab notebooks and MMCA (M-lab-standard); nothing
for M-typed-memories (substrate-2, PSR/PUR/PAR and the War Machine by two each).

## Reading of the result

- The shape works at all: nearly everything passes the mechanical check, and
  what a mission serves is close to unanimous.
- Agreement on what is lacking is high in meaning and zero in tokens, because
  each reader mints its own. Mints are where a round of reconciliation has
  something definite to do.
- `about` is the weakest type: three picks from 252 is wide, and readers picked
  different true things.
- `wants` inflates agreement when a mission has three open rows and readers may
  pick three.
- Against the thresholds set beforehand: 0.42 as checked is between one quarter
  and one half; 0.50 after merging same-named mints by hand.

## Not yet done

The game round; the other seven missions; the reread by fresh seats.

## Correction (same day): no statement was dropped

I ran the checker when the first reader's bell arrived, while the other two jobs
were still running. zai-21 corrected three cite ranges after that and before
finishing (its file's time is 20:25:14, eighteen seconds after my run). On the
final files all 71 statements are kept and none is dropped; the agreement
figures above are unchanged. Final reader files (sha256, first 16):
zai-1 `da60355740d42f9e`, zai-21 `db072b2257641b12`, zai-22 `fc29c769a455f4f3`.
For later runs: check only after every job has closed, and record the hashes
checked.
