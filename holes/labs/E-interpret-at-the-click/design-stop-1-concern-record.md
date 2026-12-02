# Design: the concern record at Stop 1

claude-27, 2026-12-02, for Joe. First rebuild of E-interpret-at-the-click. The
acceptance test is the sealed concern for M-typed-memories
(`stop-1a-concern-M-typed-memories.edn`, sha256 `e6a47973…b458e`). Nothing here
is dispatched.

## What Stop 1 must produce

One record at the click, for the selected target, holding three parts that
exist today only apart or not at all:

| Part | Sealed concern has | Machine has today | Where |
|---|---|---|---|
| what it rests on | the operator-focus entry that put the mission first, and Joe's instruction | its own seat vote, pinned as a manifest at the click; the Giraffe run it found | `full_loop_runtime.clj` ~1818-1834 (`find-giraffe-run`, `area-focus/acquire-focus!`, reader seat "猴-1") |
| the statement | Joe's sentence, lines 93-94, with commit and hash | nothing | no reader of a mission's HEAD exists; 26 of 136 futon3c mission files have a `## HEAD` heading |
| the wants | six criteria verbatim with checkbox states | the three unticked boxes as tokens with a "box is ticked" check | `mission_hole_wants.clj` `current-checkboxes` (unticked only), `mission-source`; attached in `wm/family_selection.clj:73,255` |

## The record

    {:schema :wm/concern-v1 :mode :record-only
     :target "M-…"
     :rests-on [{:kind :operator-focus-vote
                 :manifest {:path … :sha256 …} :as-of …
                 :ranked [{:area … :votes … :share …}]
                 :total-votes … :possible-votes …        ; so a thin vote reads as thin
                 :abstentions {:text-half n :clock-half n :reasons {…}}
                 :target-area {:area … :cite … } :relation :focus|:associated|:useful-elsewhere|:unknown}
                {:kind :giraffe-priority
                 :run … :priority-sha256 … :entry {…} :focus-version {…}}]
     :statement {:status :present :text … :sha256 … :speaker … :dated …
                 :source {:repo … :commit … :path … :lines [a b]}
                 :read-by {:kind :reading :seat … :job … :request …}}
                | {:status :absent :reason …}
     :wants [{:id … :line … :stated :ticked|:open :criterion … :line-sha256 …
              :token … :locator …}]              ; token and locator only for the open ones
     :source {:repo … :path … :sha256 …}}

Record-only: attached beside the focus receipt in the selection certificate
and carried into the run record. It changes no score and no selection. The rule
that the focus receipt "never supplies scoring C" is not touched at Stop 1; it
comes up at the scoring stop.

Only for the selected target. Parts "rests on" and "wants" already exist per
candidate (classification, source contract) and stay as they are for selection;
the statement costs a reading, so it is made only for a target in play.

## Three producers, one behaviour each

1. **Wants with their states.** A pure function beside `current-checkboxes`
   that returns every checkbox line (ticked and unticked) with id, line, state,
   wording and line hash. The existing unticked-only function and everything
   that consumes it are unchanged.
   *Pins it:* the mission file at the sealed hash gives six rows whose ids,
   wording and states equal the seal's. Bad case: a ticked line must not become
   a want token.
2. **The statement, by a reading at the click.** Through the existing ask
   channel (`want_interpretation.clj`, as `mission_reading.clj` does for
   criteria): the request gives the mission text; the reply names the lines
   that state the concern in the owner's words; validation requires the quoted
   text to be the file's text at those lines at HEAD, else the reply is refused
   whole. Memoised by the file's hash, so an unchanged mission is read once.
   No statement found is `:status :absent` with the reason, not a refusal of the
   target.
   *Pins it:* a reply quoting text that is not at its cited lines is refused; a
   reply for a stale file hash is refused.
3. **The join.** Assemble the record from the focus pin, the Giraffe run, the
   target's area row, the statement and the wants; attach it. Any missing part
   is a typed absence in its slot.
   *Pins it:* a decision fixture with no focus pin yields a record whose
   rests-on slot says so; a reader that built the record from parts can rebuild
   it identically (as `focus-receipt/valid?` does).

Then a comparison script: machine record against the seal, by the seal's own
rule (must agree / may differ if recorded / must be present).

## What the measurements already say about each part

- *Rests on.* The last vote (2026-11-25) was one half-vote of a possible ten,
  and the record did not say so in its result; `:total-votes` with
  `:possible-votes` fixes that in the concern. The clock half reads seat clocks,
  which on 2026-12-02 were stuck on a finished Kimi task for three seats
  (discovery out to zai-2). 猴's report (now merged with two repairs) reads the
  same turns by other rules; this record carries both readings side by side and
  does not reconcile them.
- *Wants.* The only check is that a box has been ticked. That is kept as it is
  at Stop 1 and is the subject of Stop 2.
- *Statement.* No mechanical rule will find it across missions; it is a reading.
  This is the first place the excursion's own claim is exercised: an
  interpretation formed at the click, by judgement, whose product is checkable
  (verbatim at cited lines) and has a receipt.

## Open, for Joe

1. The seal requires the machine's statement to have the same hash as lines
   93-94. A reader could reasonably cite the numbered points under that
   sentence as well, or instead. Keep the comparison strict and see what
   happens, or say now that overlapping lines within the HEAD section agree?
   (The seal is not edited either way; a relaxed rule would be a new file.)
2. A mission whose file states no concern in anyone's words: `:absent` and
   carry on, as drafted, or is that a defect of the mission to be surfaced?
3. Should the record's "rests on" also carry the operator's instruction when
   one exists (as the seal does with yours of today), and if so from where:
   the turn that started the click?

## Order

Producer 1, then 3 with the statement slot absent, then 2. After 1 and 3 a
click could already be compared with the seal on two of three parts.
