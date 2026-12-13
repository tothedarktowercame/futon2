# Kinds of outcome available to the War Machine: an inventory

Started 2026-12-13 (claude-15) at Joe's direction: "It is worth looking into what 'kinds' are
available. The previous 4-way split featuring stop-the-line and 3 others was no doubt a
preliminary take, and only one dimension of 'preferences'. So the details here are not
'formal' but have to do with particulars of a Deleuzian War Machine."

The formal side is settled in `mathlib4 DarkTower/AIF/Modalities.lean`: an observation is one
value in each of several kinds, each kind has its own likelihood and its own preference, and
G splits by kind (diagram queue DQ1). This note is about which kinds there are to put in.
It is an inventory with sources. Nothing here is decided. Sections 1 to 3 are read from code
and records; section 4 is my reading of Joe's texts and is marked as such.

## 1. Kinds the code already has (two), and one read off a record

| kind | levels | source |
|---|---|---|
| completion | completed, stopped, not yet evaluated | `src/futon2/aif/outcome_modalities.clj` (`completion-levels`) |
| relevance to the operator's focus | focused, related, unrelated, not observed | same file (`relevance-levels`); observed only when completed |
| unblocking | none, one, several | the 2026-11-07 run record, `:outer/selection :prediction :outcomes`: 15 pairs, five endings by three counts (`data-flow-sketch.md` section 1) |

Unblocking is an outcome only in that record. In the code `:unblocks` is a feature used when
selecting a task, not an outcome with levels (claude-11's reading, whistle r14; I did not
check the two call sites it named).

The four-way split (focused, related, unrelated, stop-the-line) is the first two of these
flattened into one list. The code's list of endings has a fifth, "not yet evaluated", and
both it and stop-the-line leave relevance not observed; `Q9-FACTOR-C-DESIGN-2026-10-10.md` is where they were separated.
"Stop-the-line" has a second meaning in the April vocabulary (section 3): there it is not an
outcome but a halt that overrides the mode ("Andon-cord semantics").

## 2. What a click records that is not treated as a kind of outcome

From the 2026-11-07 record (`data-flow-sketch.md` sections 3 and 4). Each is produced by a
finished click and could be observed; at present none enters G as an outcome.

| candidate kind | what the record holds | possible levels |
|---|---|---|
| wants | of the wants selected: reached, progressed, blocked | per want, or none / some / all |
| review | reviewer's verdict, `:matches-intent?`, want coverage ("1/5") | accepted, accepted after repair, refused |
| grounding | whether a commit landed (`:grounded-commit`) | landed, not landed |
| pattern use | which selected patterns were applied, and their fit | as selected, partly, not |
| cost | tokens per job, time per phase | bands |
| the operator's next turn | not in the run record; 象 tags operator turns | accepts, corrects, redirects, silent |

In that record the run made progress and the first four of these did not move
(`data-flow-sketch.md` section 4), so they are recorded but were not yet working as feedback.

## 3. The April vocabulary: twelve channels, six modes and one override

`futon5a/data/war-machine-strategic-vocabulary.edn` (2026-04-12), carried into
`src/futon2/aif/preferences.clj` as preferred ranges. The code has thirteen: it adds
`:annotation-health`. Its docstring names `war-machine-terminal-vocabulary.edn`; no file of
that name is in `futon5a/data`, and the strategic vocabulary's own header calls itself the
"War Machine Terminal Vocabulary". These are observations of the whole
stack, each a number in [0,1] with a preferred range, not outcomes of one click.

| group | channels |
|---|---|
| the improvement loop | loop-health, support-coverage, attack-coverage |
| missions | mission-health |
| balance between workstreams | stack-pct, consulting-pct, portfolio-pct, mathematics-pct |
| inhabitation | active-repo-ratio, coupling-density |
| open holes | sorry-count-norm |
| tripwires | ticks-firing-ratio |

The tripwire channel is inconsistent in the code: its preferred range is [0, 0] and its
avoided range [0.5, 1], so a high value is bad; its health sign is +1 with the comment
"high = more ticks passing", so a high value is good (`preferences.clj` lines 23, 31, 94).
This has to be settled before a kind is built on it.

The hidden state there is a strategic mode: multiplied, depositing, foraging-trapped, hermit,
stagnant, dark; and stop-the-line as an override that pre-empts them. Two of these name a failure of exteriority: "hermit" is "stack work feeding
stack work, no external sorrys closing", and "foraging-trapped" is high stack share with low
consulting share.

These change over days, not per click. In a model with two levels they would be kinds
observed by the level that chooses tasks, while sections 1 and 2 are kinds observed by the
level that carries a task out. That placement is my suggestion.

## 4. A reading of what a Deleuzian War Machine would add (claude-15; for Joe to correct)

`holes/M-points-de-fuite.md` distinguishes **winding** (a turn wound onto a mission: gathering,
concentrating) from **flight** (the work "gives rise to new directions"), and **capture after
the fact** (structure recovered by a later pass, "the State apparatus") from **minting at the
point of creation**. Every kind in section 1 measures closing: whether the task finished, how
near the focus, what it unblocked. None measures what the work opened. Read against that
text, the candidates are:

| candidate kind | what it would observe | nearest existing data |
|---|---|---|
| opening | did the click mint new goals, holes or missions, and were any later taken up | minted sorries and goals (M-points-de-fuite records); none in the run record |
| exteriority | did the result close something outside the stack, or feed the stack itself | workstream of the commit; the hermit and foraging-trapped modes |
| declared or recovered | was the structure declared as it was made, or reconstructed afterwards | observation labels written / skipped / dropped in the run record |
| sovereignty | did the click proceed without taking a decision from the operator | stop-the-line; needs-Joe rows |

"Opening" is the one with no counterpart anywhere in the current preference: a machine scored
only on sections 1 and 2 prefers finishing to starting, and would rate a click that closed
its task and opened nothing above one that closed less and opened a line of work.

## 5. What each kind needs before it can enter the model

1. Its levels, including a level for "could not say" that the likelihood models (DQ5,
   criterion 4), kept apart from "not observed".
2. Which level of the model observes it (task choice or carrying out), and at which step.
3. A producer: where in a run the value is read, and by whom (a count, a reviewer, the
   operator).
4. A preference over its levels. Per `Modalities`, preferences per kind multiply.
5. Whether the choice among policies can change it at all. A kind no policy affects adds the
   same to every policy's G and changes nothing.

## Not done

- Nothing in section 4 has been checked against a run. Sections 1 to 3 are read from one
  record and three files.
- The Deleuze and Guattari texts themselves were not consulted; section 4 rests on Joe's own
  mission text.
- Joe, 2026-12-13: "Those candidate kinds are good; NB on 'opening', kinds themselves could
  be extensible later too". So the four candidates of section 4 are taken up, and the set of
  kinds is itself open: a new kind can be added later, and minting one is an instance of
  opening. Whether the candidates of section 2 and the channels of section 3 are also taken
  up was not said.
