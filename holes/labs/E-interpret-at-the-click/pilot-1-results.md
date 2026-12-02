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

## Mint round (same three readers, separately; checked after all three jobs closed)

Files `~/storage/cascade-live/concern-graphs/mint-round/` (sha256, first 16):
zai-1 `802769047cc22f42`, zai-21 `bcdad1c47d11fdf7`, zai-22 `95121b9992a4ceba`.
Material: nine mints, anonymised and shuffled (`mints.json`). Rules added from
the snatch library (`futon3/library/snatch/`): a "same" verdict needs the
reader's own cite and quote; abstaining is allowed.

- **Mechanical check:** 56 quotes and link targets, none failed.
- **Pair verdicts:** ten pairs, thirty verdicts, all unanimous. Seven pairs
  "different", three groups "same": the memory write tool (three mints), the
  `dev-laptop-env` launcher (two), the `scirepro` run store (two). No reader
  abstained and none withdrew a mint in favour of an existing token.
- **Result:** nine mints become five things, the same five I had merged by hand.
  Statement agreement with the settled mints is therefore the hand-merged
  figure, 0.50 (from 0.42).
- **Links, settled when two of three give the same type and target:**

| Thing | Settled | Not settled |
|---|---|---|
| memory write tool | needs substrate-2; part-of futon1b; needs the evidence store (each given by two) | |
| dev-laptop-env | needs webarxana; part-of `thing:m-the-futon-stack` | needs stack-hud (one reader) |
| scirepro run store | needs MMCA; part-of `mission:M-sci-reproduction` | open lab notebooks: one reader says part-of, one says needs |
| scirepro lab engine | needs MMCA (all three); part-of `mission:M-sci-reproduction` | |
| metameso runner | needs Agency (all three) | |

- **A defect in the vocabulary file:** the futon stack is in it twice, as
  `mission:M-the-futon-stack` and as `thing:m-the-futon-stack`. Two readers
  linked to one and one to the other for the same relation.

### What this round did and did not test

It shows readers who found the same gap can agree that it is one thing, agree a
name within a few words, and agree most of its links. It was an easy case: the
merged mints already had nearly the same names, every reader could recognise its
own, and all three are the same model family. Nobody abstained, so the abstain
rule was not exercised. Link *type* is where they differ (part-of against needs
for one target).

## Reading 2: seven more missions, tightened shape (checked after all three jobs closed)

Shape: at most six statements; one `serves`; at most two `about`, defined as
things whose state the mission would change; at most two `lacks`; one `wants`.
Vocabulary `pack-v1.json` (sha256 `a8bc9de2db873c72…`; one duplicate merged).
Reader files `readers-v1/` (sha256, first 16): zai-1 `8e28f1f6a24effed`,
zai-21 `321a35b6cf25b340`, zai-22 `390e4885a759c63b`.

- **Mechanical check:** 95 statements, none dropped.
- **Serves:**

| Mission | zai-1 | zai-21 | zai-22 | Held-out |
|---|---|---|---|---|
| M-shared-memory-control-build-test | K4 | K10 | K10 | K5 |
| M-run-produces-its-own-brief | K9 | K9 | K9 | K9 |
| M-composition-aware-reward | K6 | K10 | K10 | K6 |
| M-aif-policy-conditioned-eig | K6 | K6 | K6 | K6 |
| M-signal-roll-up | B08 | G2 | G2 | B08 |
| M-latex-wysiwyg | none given | K9 | K9 | B08 |
| M-arxana-together | B12 | B12 | B12 | B12 |

  Unanimous on three of seven, and those three match the held-out link. Two of
  three on the other four; the majority differs from the held-out link on all
  four. With the pilot: over ten missions the readers' majority equals the
  held-out link on five. Both memory missions get K10 from the readers and K5
  from the earlier link. For M-signal-roll-up the two answers are related: the
  B08 card lists G2 among what it is missing.
- **Statement agreement between readers:** 0.25 as checked; 0.40 counting only
  statements whose object is an existing token. Not comparable with the pilot's
  0.42: the shape changed, and 26 mints were made (the pilot had 9), nearly all
  of them for `lacks`, each counted as a different token until reconciled.
- **Mints by eye:** in six of seven missions all three readers' `lacks` mint
  names the same missing thing (canary click; occasion record; two-editor
  session; signal roll-up; browser WYSIWYG surface; fold labels in two of three).
- **Different existing tokens:** M-composition-aware-reward `about` (three
  readers, three different answers); M-latex-wysiwyg `about`.
- **Wants:** readers often chose adjacent checklist rows (279/280, 8/9, 182/183,
  8/11, 10/13).
- **Left out with a reason:** zai-1 gave no `serves` for M-latex-wysiwyg ("names
  no beneficiary"); zai-22 gave no `about` for M-signal-roll-up ("a view, not a
  store").

Mint round 2 dispatched on the 26 mints (37 pairs).

## Mint round 2 (2026-12-02, checked after all three jobs closed)

Readers zai-1, zai-21, zai-22 judged 37 pairs among the 26 mints of reading 2.
Files `~/storage/cascade-live/concern-graphs/mint-round-2/<seat>.json`, sha256
prefixes ff8797ca510594f7, 882561c2608ee3a3, af2958798f560814. Script:
`mint_round_2_check.py` in this directory.

- 111 verdicts, all 37 pairs covered by all three readers. No abstentions, no
  withdrawals. Every quote is found on its cited lines; 13 of zai-21's cites
  are two separate line numbers rather than a range, and pass when read so.
  All 64 link targets on the merged things are tokens of pack-v1, and their
  quotes are found.
- 32 of 37 pairs unanimous. The five split pairs are all in M-latex-wysiwyg:
  frontend (m3) versus whole surface (m1, m2) is "same" for two readers and
  "part of" for one; the essay-edit channel (m4) is "part of" for two readers
  and "different" for one.
- "Part of", unanimous: wireability prior is part of reward_v1
  (M-composition-aware-reward m3 in m2/m5).
- With a merge standing on two "same" verdicts of three, 26 mints become 12
  things (10 if "part of" also merged).

Agreement on reading 2 (mean pairwise Jaccard on (type, object), seven
missions), recomputed by the script:

| mints treated as | agreement |
|---|---|
| keyed by their links (before the round; the checker printed 0.25) | 0.28 |
| left out (existing tokens only) | 0.40 |
| merged by this round | 0.45 |
| merged, "part of" also merged | 0.46 |

By statement type after the merge: lacks 0.81 (same thing named by all three
on five of seven missions), serves 0.62, wants 0.52, about 0.35. The mint
round removes the naming difference in "lacks"; what remains is mostly which
existing things a mission is "about", and which benefit it serves.

## Serves round and cross-family reread (2026-12-02, checked after all five jobs closed)

Files under `~/storage/cascade-live/concern-graphs/`: `serves-round/choices.json`
(8f38721e56df270f), `serves-round/zai-{1,21,22}.json` (c0136b83b4ba22dd,
9de5788f33508430, 891d6893a2a0c96f), `readers-x/codex-29.json`
(5c07561bc9f468d1), `readers-x/kimi-12.json` (12b1b6112593398b). Script:
`serves_round_check.py`.

### Serves round

Each Zai reader revisited the four missions on which reading 2 gave different
`serves` tokens: keep, move (only with a new quote of its own), or abstain.
Plain rule on two missions; challenge rule (write the strongest objection to
your own choice first) on two. All twelve decisions cite a pack token, every
quote and every objection quote is found on its cited lines, and each of the
three moves carries a quote not among those offered.

| Mission | Rule | zai-1 | zai-21 | zai-22 | held-out |
|---|---|---|---|---|---|
| M-latex-wysiwyg | challenge | none -> K9 | K9 | K9 | B08 |
| M-composition-aware-reward | challenge | K6 | K10 -> K6 | K10 | K6 |
| M-shared-memory-control-build-test | plain | K4 | K10 | K10 | K5 |
| M-signal-roll-up | plain | B08 | G2 | G2 -> K9 | B08 |

Nine keeps, three moves, no abstentions. Challenge: two moves, both to a token
another reader held; one mission became unanimous, on the other the majority
changed and now equals the held-out link. Plain: one move, to a token nobody
held. Two missions per rule, and the missions differ, so the difference
between rules is a hint only.

### Reread by another model family

codex-29 and kimi-12 read three missions with the reading-2 packet. codex-29
keyed its graphs `mission:M-…`; with that prefix removed the checker keeps all
29 statements (15 and 14), none dropped.

| Mission | zai-1 | zai-21 | zai-22 | codex-29 | kimi-12 | held-out |
|---|---|---|---|---|---|---|
| M-aif-policy-conditioned-eig | K6 | K6 | K6 | K6 | K6 | K6 |
| M-signal-roll-up | B08 | G2 | G2 | G2 | B08 | B08 |
| M-shared-memory-control-build-test | K4 | K10 | K10 | K6 | K7 | K5 |

Mean pairwise agreement on these three missions, existing tokens only: within
the Zai readers 0.38; Zai reader with other-family reader 0.38; codex-29 with
kimi-12 0.16. The mission that was unanimous stays unanimous across families;
the one that split two ways splits the same two ways; the memory mission has
five readers, four answers, and none equals the held-out link. All five name
the War Machine as a thing the memory mission changes.

## Reading 3 (2026-12-02): primary and secondary serves, objection step, fresh readers

Changes (Joe: "Please do these changes and rerun"): `pack-v2.json`
(129d7cf111b6f2c0; tokens as v1, adds `also-serves`, at most two); each reader
writes an objection to its first `serves` choice before settling; for scoring a
benefit and a gap card it lists as `missing` count as one answer. Readers
zai-2, zai-3, zai-17, none of whom took part before; all ten missions. Files
`readers-v2/zai-{2,3,17}.json` (44b420bef348410d, e4a32d7e2fe5949b,
c78da820158e946e). Script `reading_3_check.py`. Checked after all three closed.

Checker: 165 statements kept (59, 50, 56), none dropped. All 30 objection
quotes found on their cited lines. zai-3 declared that in earlier Stop 1 work
it had opened `design-stop-1-concern-record.md` and the sealed concern for
M-typed-memories; its reading of that one mission is not independent.

| Mission | zai-2 | zai-3 | zai-17 | held-out |
|---|---|---|---|---|
| M-typed-memories | K10 +K7 | K10 +K7 | K10 +K3a,K7 | K5 (seal K10) |
| M-single-entry-point | K1b +K9 | K1b | K1b +K9 | K1b |
| M-lab-standard | B13 +B16,K4 | B10 +B16 | B13 +B16 | B16 |
| M-shared-memory-control-build-test | K3b +K10,K4 | K10 +K7 | K6 +K10,K5 | K5 |
| M-run-produces-its-own-brief | K9 +K5 | K9 | K9 +K12,K5 | K9 |
| M-composition-aware-reward | K6 +K4 | K10 | K6 | K6 |
| M-aif-policy-conditioned-eig | K6 +K4 | K6 | K6 | K6 |
| M-signal-roll-up | G2 +K9 | G2 | G2 +K9 | B08 (lists G2) |
| M-latex-wysiwyg | K9 +K1a | B09 | K9 | B08 |
| M-arxana-together | B12 +B09 | B12 | B12 | B12 |

- Primary unanimous on 6 of 10 (earlier readings: 5 of 10). Two of three agree
  on 9 of 10; the exception is M-shared-memory-control-build-test.
- One token in all three readers' serves sets (primary or secondary) on 8 of
  10, including K10 for the shared-memory mission and B16 for the lab standard.
  The two without are M-composition-aware-reward (K6, K6, K10) and
  M-latex-wysiwyg (K9, K9, B09).
- The readers' majority primary equals or is related to the held-out link on 6
  of 10; the held-out token is in every reader's set on 6 of 10 and in at least
  one on 8 of 10 (not M-typed-memories, not M-latex-wysiwyg).
- Objections: 30 written, 30 kept. The step changed no choice in this reading.
- Agreement, existing tokens only: serves (primary) 0.70, wants 0.67, about
  0.24; overall 0.46 without `also-serves`, 0.42 with it as its own type.
  Every `lacks` object is a mint, so `lacks` cannot be scored without a mint
  round; none was run for this reading.
