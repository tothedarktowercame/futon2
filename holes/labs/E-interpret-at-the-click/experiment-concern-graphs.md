# Experiment: can separate readers agree on what a mission is about?

claude-27, 2026-12-02. Protocol draft for Joe to adjust. Nothing is dispatched.
Follows the excursion's section "The concern as a small graph of tokens".

## Question

If three readers each read a mission, separately, into a small graph of
statements over a shared vocabulary, how far do the graphs agree? Does one round
of structured disagreement bring them closer? And do they agree with a reading
made earlier by someone else, which none of them saw?

## Vocabulary handed to every reader (one frozen file, hashed)

Existing tokens only, taken as they are:

| Source | What | Count | Where |
|---|---|---|---|
| Named things | name, aliases, what, where, relations | 255 | `~/notes/cascade-live-outline/lexicon/merge/all.json` (the "things" of Cascade Live) |
| Benefit, capability and gap cards | id, title, statement, gain, foundations, what is missing | to be counted when the pack is built; 17 benefit cards | `~/storage/cascade-live/benefits-v1/seed.edn` |
| Missions | id and title only | all open | the mission registry |
| The mission's own wants | checklist rows with states | per mission | `mission-hole-wants/checkbox-rows` (branch `stop1/wants-with-states`) |

Not handed over: `~/storage/cascade-live/link-decisions.json` (the held-out
earlier reading), task areas, anything from 猴.

**Minting.** The vocabulary is extensible (Joe: a new mission describing a new
want "should be able to mint that as a new token (or several such) generally
connected to the rest of the graph, e.g., 猴 is part of the REPL Circus"). A
reader may mint a token when no existing one fits, with: a name; the text it
was read from; and at least one typed link to an existing token (`part-of`,
`kind-of`, `needs`, `replaces`). A mint with no link is not admitted.

## Graph shape (first guess; the experiment tests it)

A concern is at most 8 statements about one mission. Each statement:

    {:type  :serves | :about | :lacks | :wants
     :object <token id, existing or minted>
     :cite   [first-line last-line]      ; in the mission file at the pinned commit
     :quote  "<verbatim text from those lines>"}

- `:serves`: a benefit, capability or gap card. Why the mission matters.
- `:about`: a named thing. What it works on.
- `:lacks`: a named thing or a mint. What is missing now that the mission would supply.
- `:wants`: a checklist row. These are given, not read; a reader may only say
  which rows it takes to be the heart of the concern (at most 3).

## Missions (ten, all open, each with a firm held-out link and a checklist)

Chosen from the 29 that qualify, to vary target kind and file length, and to
include two pairs that share a target (can readers tell them apart?):

| Mission | Held-out target | Lines |
|---|---|---|
| M-typed-memories | capability:K5 | 1104 |
| M-shared-memory-control-build-test | capability:K5 | 785 |
| M-single-entry-point | capability:K1b | 118 |
| M-run-produces-its-own-brief | capability:K9 | 108 |
| M-composition-aware-reward | capability:K6 | 138 |
| M-aif-policy-conditioned-eig | capability:K6 | 282 |
| M-lab-standard | benefit:B16 | 149 |
| M-signal-roll-up | benefit:B08 | 186 |
| M-latex-wysiwyg | benefit:B08 | 195 |
| M-arxana-together | benefit:B12 | 634 |

Each mission file is pinned at one commit for all readers.

## Procedure

1. **Seal.** Before any reader runs, claude-27 writes a concern graph for
   M-typed-memories by hand in this shape and seals it (Stop 1b).
2. **Read.** Three Zai seats, same packet, no shared context, each writes one
   graph per mission to its own file.
3. **Check, mechanically.** A statement is kept only if its quote is the file's
   text at the cited lines, and its object exists in the pack or is an admitted
   mint. Dropped statements are counted per reader.
4. **Measure (before).**
5. **One round of the game.** For each mission each reader receives the union
   of kept statements, without authors. For every statement not its own it must
   accept (with its own cite) or contest (with a reason and a cite); for every
   one of its own that is contested it must defend or withdraw. After the
   licensing contests' rule (`~/storage/cascade-live/contests.json`, "Due
   process for evidence"): a contested statement is settled by a party other
   than the contester, and by a different kind of check than the reading that
   produced it; here, the third reader and the mechanical check.
6. **Measure (after).**
7. **Again.** Two fresh seats reread three of the ten missions, to see whether
   a rereading agrees with the first reading as well as two readers agree with
   each other.

## Measures

- Statement agreement: for each pair of readers on each mission, shared
  statements over all statements, counting a statement as its (type, object)
  pair. Reported per mission and overall, before and after.
- Object agreement: the same, ignoring type.
- Held-out agreement: for how many of the ten does a reader's `:serves` object
  equal the held-out target; and for how many do at least two readers agree
  with each other but not with it.
- Mint rate, and how many mints two readers made that name the same thing.
- Drop rate at the mechanical check.

For scale: the commonest held-out target among the ten covers two missions, so
naming one card for every mission would score 2 of 10.

## What would count as what (my proposals, to be fixed before running)

- Statement agreement before the game at or above one half: the shape and
  vocabulary are workable as they are.
- Below one quarter before and below one half after: the shape or the
  vocabulary is wrong, and the mints and contests say which.
- Readers agree with each other and not with the held-out link on most
  missions: the earlier link decisions are the odd one out, which is worth
  knowing in itself (142 of 237 are already marked doubtful).

## Not in this experiment

- The pattern side: which patterns apply, and how a pattern's parts map onto
  these tokens. That is the next experiment and uses the same tokens.
- Beneficiaries by name. A benefit card names its beneficiary; names are kept
  out of reader output and out of anything published.
- Any change to the War Machine.

## Open, for Joe

1. The four statement types: are `:serves`, `:about`, `:lacks`, `:wants` the
   right ones, or is something missing (for example who it is for, or what it
   depends on)?
2. Should boxes of the Hazel layer be tokens in the pack as well as the named
   things?
3. May a reader open files the mission cites, or only the mission file?

## Written down, not started: an embedding space over benefits (Joe, 2026-12-02)

Joe, after reading 3: "another idea that occurred to me is that we could use an
embedding space to constrain options. I'm not saying that we should do that
just b/c we can, but e.g., we use patterns via an embedding space so it's not
impossible that we could think about *benefits* in much the same way as we do
patterns and missions. E.g. K5 could become a 'sector' of Futon City. This
seems pretty cool but we don't necessarily need to do it right away, we could
write-it-down."

What it would mean for this experiment (claude-27's reading, not Joe's words):

- Today a reader chooses `serves` from every benefit, capability and gap card in
  the pack, about forty of them. With benefit cards embedded in the same space
  as patterns and missions, the mission's nearest cards could be offered as a
  short list, and the reader would choose among those (or say none fits).
- A card would then be a region, not only a label: missions and patterns that
  sit near K5 are in "the K5 sector". Two readers who pick neighbouring cards
  (K10 and K7 for the memory missions; B08 and G2 for the signal roll-up) would
  be close instead of simply different, which is the relation the scoring rule
  "a benefit and the gap it lists count as one answer" now states by hand.
- What the readings so far can test it against, with no new reading: for each
  of the ten missions, are the tokens the readers chose (primary and secondary,
  three readings, eight readers) among the nearest cards to the mission text?
  And is the spread on M-shared-memory-control-build-test (K3b, K4, K5, K6, K7,
  K10) a spread inside one neighbourhood or across several?
- Open: which text represents a card (its one-line name and note are short);
  whether the existing pattern embedding is the space to reuse; how this relates
  to the Hazel layer, which Joe has said is a separate layer and a possible
  source of tokens, not the tokens.
