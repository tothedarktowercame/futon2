# E-wm-aif-completion: what each active inference variable is for in the War Machine

Opened 20:23 UTC 2027-01-01 by claude-67 at Joe's word. ACTIVE, not parked: it runs beside the
Clojure build and the Axolotl work, on cores and seats that are free.

## Joe's words

About 20:10 UTC 2027-01-01:

> I'm more concerned right now about the quite large number of "absent" "zero" and "fixed"
> indicators in the WM columns of the Variables table from the wm-lean-supplement. [...] if
> some large percent like 20% or 30% of the "AIF" model isn't actually implemented in the WM,
> then I can only make rather weak claims about it relative to the theory. Whereas we have
> tried to be guided by the theory in the design and development of the system.

About 20:17 UTC:

> aside from "used" or "not used" I think the point we should be looking at is "useful for
> what?". The theory exists for a reason. So, yes, it can be viewed as a tickbox or bingo card
> exercise, however that's not actually the point. This is more of an issue at the design
> level, i.e., why *would* we want these variables to be included isn't just completionist,
> it's understanding what value they (may) add.

About 20:22 UTC:

> I think we should box these as an E-wm-aif-completion.md because pretty clearly these
> variables *can* all serve a useful purpose (and maybe more than just the ones you've listed
> but those are a start). I reckon with some 31 or 47 omissions we will be here for a while;
> however, since they can be largely done in parallel it may be less of a while than it might
> seem. And we can continue to build Clojure and do Axolotl stuff all the while. Indeed,
> relative to the paper, understanding the purposes served by the various variables seems
> really useful to me, whether it is in a 2-page table or if we instead decide to devote most
> of the paper to walking through those purposes. In any case while we have usage & cores
> available we should be pushing forward with this.

Earlier the same day (about 17:05 UTC), on b and ζ: "these features should be built into the
engine so that we can say that it is a complete (as far as we know) model of AIF [...] if we
don't have them then we presumably won't think about *how* they can be useful."

## The count this starts from

`holes/wm-aif-variables.json` at `6c36a6a7f` (written 05:14 UTC 2027-01-01 against an earlier
Lean): 39 variables by three layers, 117 cells. 26 say absent, 7 zero, 14 fixed: 47.
claude-67's grouping, not yet checked against the current Lean:

| Group | Cells | Which |
|---|---:|---|
| Not applicable | 2 | X and D.down at layer 1 (no layer above) |
| Settings the theory also fixes | 10 | β0 at all three; T at L1, L3; η at L1, L3; ω at L1, L3; evidence at L2 |
| Constant because of the layer's model | 4 | F at L1, L3; G.ambiguity at L1; ξ at L1 |
| Omissions | 31 | β x3; π0 x3; G.novelty and W at L2, L3; a at L1, L2; b x3; c at L2; d x3; e x3; η, ω at L2; Q(s).smoothed at L1, L3; ξ at L2, L3; ζ x3 |

Many cells give the same reason in the table's own words ("the one-step comparison", "the
direct comparison", "supplied temperature", "the separate table"): the layers use the engine
in a cut-down way. Whether one change (each layer's choice stated as a full trial of the
engine, counts carried from click to click) covers most of the 31 is a question for the
study below, not a finding.

## The question asked of each variable

Not "is it present" but:

1. **The job.** What the theory has the variable do for an agent.
2. **The situation.** A concrete moment in a click, at a named layer, where that job arises.
3. **What does the job today.** Nothing; a rule of ours outside the model; or a specialised
   form of the variable under another name (learned costs, learned C, a result per pattern
   used, the feasibility chance at layer 1).
4. **The difference.** What the machine would do differently in that situation with the
   variable present and read by the choice.

A cell is closed when the Lean states the variable at that layer, the layer's choice reads
it, a worked example shows the difference in (4), and the unit is verified by another seat.
A statement in the library that no choice reads does not close a cell.

## A first reading of the jobs (claude-67, from the theory; to be replaced by the study)

| Variable | Its job | Where the War Machine has that job |
|---|---|---|
| β settled, with π0 | How far to trust its own scores; less decisive when what happened disagrees with what it expected | A mission whose fills keep failing is chosen by the same margin each time; settled β would flatten the choice |
| a, and novelty W from it | Learn how reliable each reading is; prefer actions whose results are still uncertain | A judge later overturned; a pattern never yet tried |
| b | Learn what actions do | How often a typing on a kind of hole ends accepted; the plan forecasts from experience |
| d | Learn where things start | A new mission begins from what new missions have usually been like |
| e | Habit | Routes that have worked become defaults; the risk is getting set in its ways |
| η, ω | How fast to learn and to forget | The library and the missions change |
| Q(s) smoothed | Revise earlier beliefs on later evidence | A fit found wrong only at review; b and d need it to credit the right step |
| ξ | Take an uncertain reading as uncertain | A judge or the operator answering "probably" |
| ζ | Trust in a whole channel | A judging seat that has become unreliable across the board |

Joe: "maybe more than just the ones you've listed but those are a start."

## "Impossible" entries (Joe, about 20:30 UTC 2027-01-01)

Joe: "If the "impossible" entries are blockers, yes, we can restate them as "very unlikely",
however it would be good to have examples of these so I know what I am agreeing to". After
examples of the two kinds below: "Got it. A related but not identical example that I came up
with was that a reviewer may be incorrect (this is maybe related to ζ in case the reviewer
becomes totally untrustworthy/compromised?), even if they are usually correct."

claude-67's reading of that as agreement, open to his objection:

- **Assumed certainties** (a mission's ending is read exactly; a probe never gets it wrong; a
  fit's or a review's verdict taken as given) may be restated as very unlikely, with the
  starting value provisional and in one place. These are what a and ζ learn.
- **Impossible by construction** (choosing mission A changes mission B; a step from "nothing
  typed" to "reviewed"; a review verdict read where nothing was typed) stay zero. The Lean is
  to state learning on the allowed entries only; today its rule needs every count positive.
  This unit comes first.
- **The reviewer who may be wrong** is the leading case: a learns how a given reviewer errs
  (say, too lenient); ζ is trust in that reviewer's channel as a whole and can fall fast if the
  reviewer becomes unreliable. Either needs a second source to learn from: what happened to
  the work later, another reviewer, or the operator's verdict. Relates to `E-wm-roles.md`.

## Parcels: the outline's intents, and how far the scheduled work carries each (20:52 UTC 2027-01-01)

Joe: "presumably the six overclaims, understood as intents, could become a nice way to parcel
up the circa 31 changes that we are scheduling; if they are still overclaims relative to the
work we have planned, that's more serious".

claude-67's mapping of the 31 omitted cells onto the outline items the paper audit marked
(`~/storage/claude-2/PAPER-AIF-AUDIT-1/REPORT.md`), with the coverage study's judgment
(`~/storage/codex-33/D-AIF-COVER-1/REPORT.md`, section 6) and what is scheduled at 20:52:

| Parcel (outline item, as intent) | Cells | Scheduled | Not scheduled | Still an overclaim after the schedule? |
|---|---:|---|---|---|
| **Learning** (8.2: every parameter that can be learned is learned) | 17: a L1, L2; b x3; c L2; d x3; e x3; η, ω L2; ζ x3 | 5: A (b, η, ω at L2), B (d at L3), C (a at L2) | 12: a L1, b L1, d L2, ζ x3 ("cannot tell"); b L3, d L1, c L2, e x3 ("no job today") | Yes as worded. Less so if "can be learned" means "where something is uncertain": b at L3 and d at L1 are fixed by construction. Habit e, c at L2 and ζ remain. |
| **One rule, three times** (2.4: infer, score by G, act on the posterior) | 6: β x3, π0 x3 (and, by the stricter count, Q(π) and Q(u) at L3) | 0 units; one design study (carry a comparison through a click) | all 6 | Yes. Layer 3 takes a direct minimum. Either a unit states layer 3's choice as the engine's rule, or theorems show the direct minimum and the fixed β are that rule's first-move case. |
| **Acting to find out** (1.5.1) | 4: W and G.novelty at L2, L3 | 2: D (L3); L2 is planned after C | 0 | No, once D and its layer-2 follow-up land. |
| **Learning between layers** (8.2.1, 7.3) | 2: Q(s).smoothed at L1, L3 (and, by the stricter count, X and smoothing at L2, X at L3) | 0 units; the same design study | 2 | Yes. The two-level ant shows it on the engine; the War Machine's click does not do it. |
| **Graded readings** (no outline item of its own) | 2: ξ at L2, L3 | 0 | 2 ("no such job found in the current inputs") | Not claimed in the outline. Joe's reviewer or operator answering "probably" would be its job. |
| **Complete** | wording | engine: b and ζ in hand | War Machine: the above | True of the engine when b and ζ land; not of the War Machine. |

So three intents are still ahead of the schedule: learning as worded (habit, layer-2
preferences, ζ, and the six "cannot tell" cells), one rule three times, and learning between
layers. What would close them is not yet planned in units:

1. **The carry-through design study** (allowed 20:3x, item 105 point 6) is the route for the
   second and fourth parcels and for habit; it should be asked to answer per parcel.
2. **First-move theorems** (that the fixed β is the settled one at the first move; that layer
   3's direct minimum is the engine's choice in that case): ruled out at 20:3x as closing no
   cell. Reconsidered here: they are what makes "one rule, used three times" a true sentence in
   its special case, so they are allowed as units for that parcel. They still close no cell.
3. **ζ after C:** C learns how a judge errs from later verdicts; the same evidence is what ζ
   needs at layer 2. A unit for ζ at layer 2 follows C.
4. **Habit e, c at layer 2, and the "cannot tell" cells:** each needs its situation named
   before a unit; the study found none in the click as built. Joe: these variables "*can* all
   serve a useful purpose".

## For the design talk with Joe (opened 21:06 UTC 2027-01-01)

Joe: ""learn what can be learned" and the "learning between layers" are not things that we
should set aside or leave out of the paper but things that, if the design work needs doing, we
need to talk through as a matter of priority. That said, it will be easier to talk through when
we are confident in the capabilities that are implied by the circa-31 gaps being filled".

The talk happens when the first wave is verified and the carry-through study is in. This
section is filled as units land; nothing here is designed ahead of him.

**What we will be able to say the machine does** (one entry per verified unit: the capability
in plain words, the situation, the worked example's numbers, the Lean declaration):

- S, learning on the allowed entries: *pending*
- A, b at layer 2 (requests that keep bringing partial fits): *pending*
- B, d at layer 3 (a fresh row's starting chance): *pending; not joined until its "stops
  trying" number and guard are seen*
- C, a at layer 2 (the reviewer who may be wrong): *pending; claude-77's caution: nearly all
  evidence starts from "adequate", so the learned reviewer may drift to one whose word means
  nothing; the unit shows it in numbers and proposes a repair*
- D, novelty at layer 3: *pending*
- First-move theorems (P-FM-1): *pending*

**From the carry-through study** (`~/storage/codex-22/D-CARRY-1/REPORT.md`, in at 21:08 UTC
2027-01-01; claude-77 recomputed its table and checked three Lean claims; claude-67 has read
the summary, not the report):

- Carrying one comparison through a click gives β and π0 nothing to do. Once a move is made,
  every plan still possible has made that move and expected the same of it, so what it brought
  back favours none of them. They get a job only if two plans that start with the same move
  expect different results from it. Nothing in the click is like that today.
- Learning between layers: the row itself already has its update; the use is for other rows
  and later judgments, which is what B's and C's second units read.
- Habit: no job found. It would reward repeating a failed attempt or crowd out new work. The
  situation that would change this: tasks that recur, with an advantage from familiarity.
- Layer 3: at the starting tables the live choice is one engine trial. Once costs are learned,
  attempting and stopping each read their own cost column, and the Lean has no single trial
  holding both. So "one rule, used three times" stands for the first move only.

These are the study's answers for the click as built. Whether the click should be built so
that these variables have work is the subject of the talk.

**Questions for "learn what can be learned"**

1. What counts as "can be learned": every table with something uncertain in it, leaving out
   what is fixed by construction (b at layer 3, d at layer 1)?
2. Habit e at each layer: what is the habit of, when the menu of missions, plans and rows
   changes from click to click? (The study: carry across a changed menu needs stable keys and
   a rule for new entries.)
3. Preferences c at layer 2: the plan's goal is given by the mission; what would it learn,
   and what guards it (as learned C is guarded at layers 1 and 3)?
4. ζ: which second source tells the machine a channel has become unreliable?
5. The six "cannot tell" cells (a and b at layer 1, d at layer 2, ζ x3): what evidence would
   decide each.
6. Rates and forgetting: one setting per table, and who may change it.

**Questions for "learning between layers"**

1. What goes up: the study says nothing is handed up at layers 2 and 3 as the theory's X (a
   smoothed estimate of where the lower run began). What does a finished hole attempt tell the
   plan, and a finished plan tell the mission choice, beyond the one observation each sends
   back today?
2. What comes down: is the plan's forecast for a row a prior handed to the hole level, in the
   theory's sense, or saved state read afresh?
3. Clocks: the three layers step at different rates and replan; what is "one trial" at each,
   so that smoothing has later observations to work from?
4. The two-level ant does this on the engine (X up, D down, stop); which parts of that carry
   over to a click and which do not.
5. Joe's words of about 15:11 UTC 2026-12-31 on learning between layers within a click (after
   the harvest; outline item 8.2.1) are to be pulled into this section from the record.

## The design talk, as it happens

### 21:24 UTC 2027-01-01, Joe (spoken; the transcription's wording kept)

On what "can be learned" means:

> Many of the parameters from active inference already include some idea that we could update
> them so preferences are an example so Does the machine simply have my preferences from the
> outset, or can it learn its own preferences? [...] if it's something that simply cannot be
> updated because that doesn't make sense, then yes, it's fixed by construction but if we have
> something like preferences, which have a known way to update in the active inference
> literature then it's not really fixed by construction so the first thing is to make a
> catalog, I think, of the things which could be updated from Experience in principle

On what a habit is a habit of:

> maybe it's worth going back to look all the way at what we were doing with design patterns
> because the whole reason for talking about design patterns is that design patterns allow us
> to have a kind of Bayesian learning approach with or without any active inference machine
> you know, you write down what works in a given situation you apply it, you check if it still
> works, if it needs some adaptation or maybe needs to be changed or used in some other
> circumstance instead you make notes about that, and then you come back to the next problem
> [...] the keyword habit has some meaning in my conception of benefits [...] It's about
> adding capabilities and a witnessed capability is one thing a capability that can be
> exercised over and over again is a habit [...] that's not the same as Friston's language for
> AIF But The question is really what capabilities are we showing here?

What claude-67 takes from it (to be corrected by him):

1. "Fixed by construction" is narrowed to entries that cannot be otherwise (a step that does
   not exist, one mission's choice moving another). Anything the literature gives an update
   for is learnable in principle, whether or not the click uses it today. The study's "no job
   in today's click" is not a reason to call a parameter fixed.
2. A catalogue comes first: everything that could be updated from experience in principle, per
   layer, with the literature's update, what the Lean states, and what is keyed by what.
3. Habit is keyed by design patterns, not by missions, plans or rows. Patterns are the things
   that persist while the menu changes, which answers the study's objection about changing
   menus. "A result per pattern used" (item 8 of the eleven, verified; `PatternUse`) already
   saves the evidence.
4. His "habit" (a capability that can be exercised over and over) and the theory's habit E
   (what the agent usually does, counted whether or not it worked) are different things. His
   is closer to two of the theory's tables together: what a pattern does in a situation (b,
   learned) and what the machine reaches for (e). Open: which of these the paper calls habit.

### 21:30 UTC 2027-01-01, Joe (spoken), on habit and on the capability being shown

> I think it needs to occur Over a period of time, the habit can fall out of habit but it's
> not just doing it twice, it's doing it you know, successively over a period of time [...] as
> needed or when it's needed so if it's only needed twice, it's hard to call it a habit, but
> if it's needed, ten times and you do it each time or you do it eight of the ten times it's
> easy to call it a habit

> that's the real question is can the machine Progress missions Routinely And if it can,
> that's the developing capability that we're interested in so that's the habit of looking at
> a mission seeing what's needed Doing something about it [...] all of the different aspects
> of the Of the mission life cycle that we've talked about are things that the machine is
> developing capabilities to do? It can do them you know, scaffolded by me, helped by me in
> interactive sessions the question is, does it have an independent capability to do those
> things So that's exactly what it means when the menu of missions, plans, and rows changes
> can it do the things it's being asked to do.

What claude-67 takes from it (to be corrected by him):

1. A habit is a rate over a period: of the occasions when a capability was needed, how often
   it was exercised, with old occasions fading so a habit can lapse. "Eight of ten" is a
   habit; "two of two" is not yet. Fading is the job of the retention setting ω, which the
   study found no use for.
2. The thing that persists while missions, plans and rows change is the kind of step, not the
   item: the steps of the mission lifecycle (look at a mission, see what is needed, do
   something about it; and each named step of the lifecycle). Patterns are one such persistent
   kind; lifecycle steps are the other. Counts keyed by kind of step survive a changed menu.
3. The capability the paper is about is progressing missions routinely and independently.
   "Independently" means without Joe's scaffolding in an interactive session, so the record
   has to say, for each occasion, whether the step was done by the machine alone.
4. This is also a measure: per kind of lifecycle step, occasions needed, occasions done
   alone, over a period. Today the count is zero for a live click, which refuses at layer 1.
5. Relation to the theory's habit E: E is a prior over policies, which are sequences of kinds
   of move, so E over kinds of move is the closest table. It counts what was chosen, not
   whether it was needed or worked; Joe's habit needs the occasion and the outcome too. The
   paper should use his word in his sense and say where it differs from Friston's.

### 21:32 UTC 2027-01-01, Joe (spoken), on what layer 2 would learn about preferences

> That's almost a trick question, actually, because As we know Layer 2 is about constructing a
> plan and the mission does give it a goal, but we've spent a lot of time making it so that it
> doesn't give that goal in the form of a tick box list it gives that goal informally so
> preferences would be like, well, did you actually create a plan that was Possible to realize
> relative to this informally stated goal and was that plan something that anyone could read
> and understand and make sense of when they looked at the design patterns? Separately and did
> it actually complete the goal so there's loads of things layer two could learn about
> preferences that don't have anything to do with the goal per se that goal is a variable in
> this statement [...] layer one selects this mission is worth working on, and then layer two
> has to learn preferences about how to Develop that working strategy for achieving what needs
> to be done efficiently and effectively as well.

What claude-67 takes from it (to be corrected by him):

1. Layer 2's preferences are about qualities of a plan, with the mission's goal as a
   parameter: the plan could be carried out against the informally stated goal; a reader
   could understand it from its patterns; it completed the goal; it did so efficiently and
   effectively. None of these depends on which goal it was.
2. For layer 2 to prefer or learn any of these, each has to reach it as an observation.
   Completion and cost are observed today in some form. "Could be carried out" would come
   from what the hole level managed. "A reader could understand it" needs a reader: the
   operator's verdict on a briefing (item 9 of the eleven) is the nearest thing in the Lean.
3. Two different learnings are in his sentence and should be kept apart in the design: which
   plan qualities to value (the theory's C, learned with guards as at layers 1 and 3), and
   which ways of building a plan achieve them (the theory's b, and habit in his sense).
4. The study's caution applies: an unguarded update of C rewards whatever is seen often.

### 21:36 UTC 2027-01-01, Joe (spoken), on preferring what is seen often, and C τ

> I just think that this theory is flawed if the agent prefers whatever it sees often that is
> incorrect it should be getting signals of value so, and it should have preferences which
> basically, and I've said this for a whole long time I think we called it C tau at one time,
> how things go about it so it's kind of like back propagation, so that if you find that you
> make a bunch of plans that don't work no, you can't prefer that that's dumb there's nothing
> to propagate that's not something to prefer you just get frustrated you say, I'm so
> frustrated my plans keep not working how could I learn to get my plans to work? Whereas if
> you make plans that do work, And you say, hey, my plans work sometimes when I go about it
> this way or that way, my plans work then you come to prefer that [...] your preferences about
> observations don't all just kind of come at the end the observations have to be related to
> how you went about Doing it the machine needs to have that level of self-awareness that's one
> of the reasons we have these three layers but I think on some level it shows up even within
> the layers [...] maybe that's what the layers can push back to the previous layers [...] you
> made this plan was it capable of being affected? If it was capable of being affected, did it
> meet the goal? If it met the goal, then you might prefer the way in which you went about
> creating that plan so I think this theory Either needs a slight upgrade or it just needs more
> attention to this C tau

What claude-67 takes from it, as a design statement for him to correct:

1. **Preferences are learned from a signal of value, never from frequency alone.** A run of
   plans that did not work adds nothing to what layer 2 prefers.
2. **Preferences attach to how the work was gone about, at each step, not only to the end.**
   The theory already indexes C by time within a run (C at each step τ); the observations at
   those steps would have to include the way of working (kinds of move, patterns used), which
   they do not today.
3. **Credit runs backwards.** When a run ends well, the ways of working along it gain
   preference. The theory's backward pass (smoothed beliefs) is the instrument that says which
   earlier steps a good end belongs to, which gives smoothing a job.
4. **The value signal comes from the level above, in a chain:** was the plan capable of being
   carried out (the hole level's results), did it meet the goal (the mission's verdict); only
   then is the way the plan was made preferred. This is content for "learning between layers":
   what a layer pushes back to the one that handed it work.
5. **Failure produces frustration, not preference.** claude-67's suggestion: in the theory that
   is a fall in confidence in one's own plans (precision β, carried from run to run), which
   flattens the choice and raises the value of trying something else (novelty). That would
   give β and novelty their job across clicks, where the carry-through study found none
   within a click.
6. **Relation to what exists.** The Lean's learned C at layers 1 and 3 is already guarded
   (failure and "no result" are not learned as preferred; item 7 of the eleven). Joe's
   statement is stronger: success-gated, along the whole run, across layers. The learned-C
   literature shows the flaw he names (agents "acquiring a preference for observing grey
   walls", Sajid et al. 2021, cited in `~/storage/claude-2/LIT-LEARNED-C-1/REPORT.md`). The
   paper can state this as a named upgrade to the theory's preference learning.

### 21:39 UTC 2027-01-01, Joe (spoken), on failure losing preference, and self-observation

> I think a way of working that keeps failing Would Lose preference according to my C tau
> back propagation way of thinking about it because you're not Actually, achieving the desired
> outcome so you're not perceiving what you thought you were going to perceive, you perceive
> something else and you find that frustrating, and then hopefully you'll disprefer what you
> observe yourself doing so you are also observing Not just these outcomes, but you should
> also be observing And that's the nature of this explainable AI stuff you should also be
> observing and basically having an explainable theory of what you did and why And why that
> isn't achieving the outcomes you thought you wanted to achieve so I guess maybe that's
> what's missing from the theory is this self-observation layer but of course, the machine can
> observe its own operations the same way it can observe the outcomes of those operations
> [...] that's why we're creating compilation histories and traces and runtime certificates
> All of that's available for inspection design pattern cascades Records of holes that are
> filled, and of course breadcrumbs are by definition there for the machine to observe.

What claude-67 takes from it (to be corrected by him):

1. Point 5 of the C τ statement is corrected: a way of working that keeps failing loses
   preference. Frustration is the signal; the loss of preference is what it does.
2. The machine's observations include its own operations, alongside their outcomes: what it
   did, in what order, with which patterns, and the reasons it recorded. The sources exist:
   compilation histories, traces, runtime certificates, pattern cascades, records of filled
   holes, breadcrumbs. What does not exist is any of these entering a layer's model as an
   outcome it can hold preferences about.
3. "An explainable theory of what you did and why, and why that isn't achieving the outcomes"
   is a belief about one's own way of working, updated from those self-observations and the
   outcomes together. In the theory's terms it is a state the machine infers about itself.
4. Open: whether self-observation is a layer of its own or a kind of observation in each
   layer. Joe says "self-observation layer" here and, earlier, "on some level it shows up even
   within the layers".
5. A guard is needed: if every way of working loses preference, doing nothing must not become
   the preferred way (his "dark room").
6. Literature, checked by claude-2 against the texts (21:47 UTC 2027-01-01;
   `~/storage/claude-2/LIT-SELF-OBS-1/REPORT.md`, 16 citations; claude-67 has read its
   summary):
   - *Preferring what is seen often.* The standard rule counts every observed outcome (Parr,
     Pezzulo, Friston 2022, eq. B.12). Sajid et al. 2021 (arXiv 2106.04316, p. 2) name the
     consequence and present it as self-evidencing: "preferences – and habits – that may be at
     odds with objective goals, e.g., kleptomania". No source found counts a preference only
     when a value signal says the run was good.
   - *C τ.* Step-dependent preferences are standard. Closest extension: Shin, Kim and Hwang
     (arXiv 2101.08937v3, p. 6) learn them from trajectories that reached the goal, but the
     trajectories are an expert's, the observations are world states, and no credit is passed
     back. The book's habits (p. 210, observing "what I do") count repetition, not success.
     Credit passed back to ways of working, gated by the level above: not found.
   - *Frustration.* Hesp et al. 2021 (Neural Computation 33:398–446, eq. 3.1): repeated
     failure lowers the agent's confidence in its own action model, read by a higher level as
     negative valence, after which their simulated agent returns to exploring. It is one
     confidence over the whole action model; it does not lower preference for the particular
     way that failed. Page numbers are from the uncorrected proof.
   - *Self-observation and explanation.* Parr and Pezzulo 2021 (Front. Syst. Neurosci.
     15:772641): a higher-level model infers which reasons explain the policies pursued.
     Sandved-Smith et al. 2021 and Hesp et al. each add a level observing one internal state.
     Albarracin et al. 2023 (arXiv 2306.04025) propose an architecture, no simulation found.
     No source explains failure, and none takes the agent's own records as outcomes it can
     hold preferences about. The literature has self-observation both as a level of its own
     and within one level.

### 21:41 UTC 2027-01-01, Joe (spoken): no fourth layer

> I don't think we have to have a fourth layer for self-observation what I'm trying to say is
> that I think the act of inference theory Includes Observation it includes Interoception it
> includes You know, in the Markov blanket, it includes a model of internal states so I don't
> think in my naive understanding of active inference that we need a fourth layer but we need
> to use what the tools give us well at each layer

What claude-67 takes from it (to be corrected by him):

1. Self-observation is a kind of observation at each of the three layers, not a layer.
2. In the theory's terms it is interoception: the machine's saved record of its own
   operations (traces, certificates, cascades, filled holes, breadcrumbs) is part of what it
   senses, as a body's state is sensed. Once written, the record is outside the inference and
   can be read like any other observation.
3. The Lean already has the tool: outcomes divided into kinds, each kind with its own
   likelihood table and its own precision ζ (`RationalCheckKinds`; landed for ζ's hand-over
   today, not yet used by a layer). A layer would have one kind for outcomes in the world and
   one for observations of its own way of working. That also gives ζ a job per kind: how far
   to trust its reading of itself.

### 21:46 UTC 2027-01-01, Joe (spoken), on what tells the machine a channel is unreliable

> I guess that depends on what's meant by channel [...] A mission [...] return sometimes
> things to me if it finds them unclear it says, well, I couldn't figure out what benefit this
> mission would have can you please clarify? [...] I might say something like, well, here's
> the clarification or I might say, well, look, it's actually really obvious what was meant
> [...] if I'm repeatedly asked questions for clarification and I say, oh, wow, those are
> really good questions, then it turns out the missions aren't very well stated if I'm
> repeatedly asked questions and I say, but it's very obvious Then it turns out the agents
> aren't reading the missions very carefully for example And I hope I'm not going to be found
> to be unreliable, but the machine could even find me unreliable on the same basis, I guess
> Joe keeps telling me this stuff and saying it's obvious, but I can't make heads or tails of
> it.

What claude-67 takes from it (to be corrected by him):

1. A channel here is a reading: an agent reading a mission's text. Three things can be at
   fault when the reading fails: the text, the reader, and the operator's judgment of the
   question. Each is something the machine can hold a belief about.
2. The second source is the answer to a returned question, and in particular its kind: "a
   good question" is evidence the text was unclear; "it was obvious" is evidence the reader
   was careless.
3. One source cannot tell the reader's fault from the operator's. They come apart only by
   agreement across several: if several readers find the same text unclear and the answer is
   "obvious", the evidence moves against the text or the answerer, not the readers. So the
   trust in a channel (ζ for that kind of reading) is learned from how well its readings agree
   with what the other channels, taken together, lead the machine to believe.
4. The operator is one channel among others on the same footing, and is never a required
   step: an answer is an observation when it comes.
5. What the catalogue found missing for this (`~/storage/codex-40/D-AIF-CATALOGUE-1/REPORT.md`,
   in at 21:44, read through claude-77's summary): the saved records hold uses and results of
   patterns, but not the occasions when something was needed and not done, nor times, nor any
   evidence that a step was done without help.

### 21:50 UTC 2027-01-01, Joe (spoken): the marks already exist

> those marks I think are already largely part of every Reply, I include, or they could be
> because the marks that we use procedurally all the time include a clarify and include an
> explain and in terms of obvious I think it includes a disagree, so I could say I disagree
> that there's even a question there [...] if I'm too lazy to supply them by hand, we have an
> agent that reads every single turn I submit and marks them up if the question is put to be
> in a way where it elicits Feedback on those dimensions, I'm very willing to give those kinds
> of marks or to produce a signal that has them [...] if someone comes to me and says, I don't
> think this is very clear, and I say I disagree, it's clear here's why that kind of combines
> a disagree and explain intent

What claude-67 takes from it (to be corrected by him):

1. No new marks are needed. The operator's answer to a returned question already carries, or
   can carry, the standing intents: clarify (the text was unclear), disagree (there was no
   real question), explain (here is why). A disagree with an explain is the "it was obvious"
   case.
2. The marks come from him by hand or from the agent that tags every operator turn. That
   agent is itself a reader, so its marks are a channel with its own trust, not a fact.
3. How the question is put matters: a returned question should be worded so that the answer
   naturally carries one of these intents.
4. For the model: the answer to a return is an observation with a kind (clarify, disagree,
   explain, or none), read when it comes and never required.

### 21:54 UTC 2027-01-01, Joe (spoken), on what a finished attempt tells the layer above

> That's exactly where this kind of thing has to be thought about You know, this is how you
> get MVPs in baseball or basketball it's not just a matter of putting in the baskets or the
> home runs, that's important you also do it with a certain panache you do it reliably you do
> it crossing over between different roles [...] in this machine, There's going to be a lot
> more than just tick boxes there's how you went about it there were token counts we were
> looking at efficiency in that regard [...] all of the different things that we have
> available to observe not just outcomes this is where that interoception layer is important
> you know, the agents need to be conscientious about doing that work and showing that
> bookkeeping and this is what avoids facades by the way where you say oh well look i'm done
> because i ticked the box therefore we send it back well no you're done because you ticked
> the box and you did all the work along the way and the work is good work So it's not just a
> matter of ticking the box as an outcome the work itself has to have its own merits Even a
> whole attempt that fails could have merits if it was an intelligent failure and we learn
> something from it

What claude-67 takes from it (to be corrected by him):

1. What goes up from a finished run is several kinds of observation, not one tick: the
   outcome; what it cost (tokens, time); how it was gone about; whether the bookkeeping along
   the way is there and sound; how reliably this kind of step gets done; what was learned.
2. "Done" means the box is ticked and the work along the way was done and is good. A tick
   with no work behind it is a façade. So the layer above must be able to see the work, not
   only the tick.
3. Candidates that already exist for those kinds (to be checked against the Lean, not
   asserted): the certificate that closes each layer's run is an observation of whether the
   bookkeeping holds; measured cost is saved at layer 3; the saved `PatternUse` records say
   which patterns were used and what came of each.
4. "An intelligent failure" has a measure in the theory: how much the run changed what the
   machine believes (the information actually gained, the counterpart of the expected
   information the score already uses). A failed attempt that settled an uncertainty sends
   that up; a failed attempt that taught nothing sends nothing.
5. From the C τ study's follow-on (item 110, claude-77's summary): lower confidence after
   failure can change a choice only where several plans share a first move, so at layer 2,
   not in layer 3's direct comparison; and no file states that failures make the next click
   start less confident.

### 21:56 UTC 2027-01-01, Joe (spoken): learning from failure is a separate signal

> I think they don't offset they're kept as separate signals you know, I enjoy learning that
> something that I do doesn't work Not because I enjoy repeating the same mistake, but because
> it saves me suffering in the future you know, so you can learn From Dispreferred outcomes As
> long as you're paying attention to how you got there you know, in Go, there's an adage that
> says you should be learning optimally, when you are losing Approximately 50% of your games
> now, of course, that doesn't apply to the utmost extreme top players, but it applies to
> normal players.

What claude-67 takes from it (to be corrected by him):

1. Outcome and learning are two signals and are never netted against each other. A way of
   working can be "failed, and taught us something".
2. Learning from a dispreferred outcome needs attention to how one got there, which is the
   self-observation again.
3. The Go adage has a counterpart in the theory: the information a move is expected to yield
   is greatest where its outcome is most uncertain, near an even chance. A machine that values
   what it learns will be drawn to work it has about an even chance of completing, and away
   from both the sure thing and the hopeless one.

### The design statement so far (21:56 UTC 2027-01-01; claude-67's summary of the talk, for Joe to confirm or correct; nothing here is built)

1. **What can be learned.** Anything the literature gives an update for is learnable. "Fixed
   by construction" means only what cannot be otherwise.
2. **Value, not frequency.** Preferences change on a signal of value. Seeing something often
   is not a reason to prefer it.
3. **C τ.** Preferences attach to how the work was gone about at each step of a run. A good
   end credits the ways along the run; a bad end debits them. The backward pass says which
   steps an end belongs to.
4. **The signal comes from the level above, in a chain.** Could the plan be carried out; did
   it meet the goal; then the way the plan was made is credited.
5. **Self-observation is a kind of observation in each layer,** not a fourth layer: the
   machine reads its own saved record (traces, certificates, cascades, filled holes,
   breadcrumbs) as it reads outcomes, with its own trust setting.
6. **Frustration.** Failure lowers confidence in one's own plans, which acts where plans share
   a first move (layer 2), and a failing way of working loses preference. Doing nothing must
   not gain by this.
7. **Habit, in Joe's sense.** A capability exercised when needed, most times, over a period;
   it can lapse. Counted per kind of lifecycle step and per pattern, which persist while
   missions, plans and rows change. It differs from the theory's habit, which counts what was
   chosen.
8. **Layer 2's preferences are qualities of a plan,** with the goal a parameter: it could be
   carried out, a reader could understand it, it met the goal, efficiently and effectively.
9. **Trust in a channel** is learned from agreement across channels. The operator's answers
   (clarify, explain, disagree) are one channel among others and never a required step.
10. **What goes up from a finished run** is several kinds of observation: outcome, cost, how
    it was gone about, whether the bookkeeping holds, what was learned. Done means the box is
    ticked and the work behind it was done and is good.
11. **Learning from failure is its own signal,** not an offset to the outcome.
12. **The capability on show** is progressing missions routinely and without the operator's
    help; the measure is, per kind of lifecycle step, occasions needed and occasions done
    alone, over a period.

What the record lacks for these today (from the catalogue and the C τ study): occasions when a
step was needed and not done; times; evidence that a step was done without help; any layer
reading a second kind of observation; any statement that failure changes the next click's
starting confidence; any credit or debit to a way of working.

### 22:01 UTC 2027-01-01, Joe (spoken): the statement so far is right; a prior handed down, applied to saved state

> Yeah, it's a good summary of what we've covered so far [...] I think it has to be a prior
> handed down and applied to the saved state so this is akin to our Um double squares [...]
> what we definitely have is an informal statement in the Mission of what needs to be done So
> that's Saved state You know, supposing we are completed with map and it's time to move on to
> derive that's a saved state but the prior Is coming in either numerically or through the
> design patterns and saying something like, okay looks like you've completed map Well, the
> prior is something like Maybe we can use some of that material in our Derivation, or maybe
> there's some things we've learned from mapping the problem which we should avoid [...] So the
> plan's forecast is is kind of the combination of the prior And the data there was something
> in our cheat sheet of variables talking about if you run a policy over and over again, you
> see what the expected futures of that policy are that's interesting but what we talk about
> with policies in this enriched setting are rather enriched policies where you say, well,
> this design pattern tells you what to expect in general and we fit it to this data because
> it seems to apply so that's telling us what to expect in this particular setting so you
> don't need to run it over and over again you just apply it concretely.

What claude-67 takes from it (to be corrected by him):

13. **Both, in the theory's order.** The level above hands down a prior; the saved state of
    the mission (its informal statement, which phase is complete, what was recorded) is the
    data the prior is applied to. The forecast for a row is the two combined. This is the
    theory's D handed down followed by the first observation, and it is the double square: a
    general pattern on one side, this situation on the other, and the fit between them.
14. **A design pattern is the model of what to expect.** In general form it says what doing a
    thing in a kind of situation leads to; fitted to this data it says what to expect here. In
    the theory's terms a pattern supplies part of the transition model (and of what readings
    to expect), and fitting it is instantiating that model for this state. The expected
    future under a policy is then computed by applying the model once per step, not by
    repeated runs. (The engine also computes expected futures exactly, without sampling; if
    the variables sheet says "run a policy over and over", its wording should be corrected.)
15. **Where the prior's numbers come from:** the pattern's text for a pattern never used, and
    its saved record of uses and results once it has one, which is the learning of what a
    pattern does (point 7 and the catalogue's key by pattern).

### 22:04 UTC 2027-01-01, Joe (spoken): end of his walk-through for now

> those questions have a little bit of a different character those are technical questions
> that I think you might be better placed to answer than me, or at least present me some
> Candidate answers [...] I think this pretty much gives us a complete walkthrough from my
> side of what I'm able to answer right now we can go ahead with what we've got to a
> reasonable extent keeping in mind that this is indeed a whole other level on top of the 31
> gaps we found before some of which overlap this, not all of which do, so there's plenty to
> be getting on with in the meantime.

What follows from it (claude-67):

- The two remaining questions (what counts as one trial at each layer; which parts of what the
  two-level ant does carry over to a click) are answered by candidate answers put to him, not
  by asking him again.
- The hold on designing habit, layer-2 preferences, ζ's second source and messages between
  layers is lifted to this extent: studies and units in new files with worked examples may go
  ahead from the 15 points. Anything joined to a choice still comes to claude-67 first, and
  the statement's departures from the standard theory are named as such.
- The 31 gaps and this statement are two lists. Each unit says which it serves: a gap cell, a
  point of the statement, or both.

### Found during the talk: earlier Lean that states two of these ideas

claude-77, 21:43 UTC (statements read by it, not rebuilt; from September, before the present
layers, headed a proposal):

- `R20Interoception`: the machine prefers its own readings to stay in range, as an ordinary
  preference, citing Parr 2022 pp. 215-216. No fourth layer.
- `InteroceptivePolicyPrecision` with `PrecisionFromObservation`: a lower starting precision
  after bad readings (the frustration idea). A proved caution: this need not lower the
  settled precision, but does when the starting temperature is above 3/2 of the spread of the
  scores.

Whether these count for the present layers is not decided; codex-23 reads them next
(D-CTAU-1c). The C τ study itself (`~/storage/codex-23/D-CTAU-1/REPORT.md`): learned
preference today still goes by how often a thing was seen, within the guards; no way of
working is preferred, no good ending is credited back, layer 2 learns none. On losing
preference it proposes lowering the count of the method a failure is put down to, towards a
floor, and notes that doing nothing then gains without being touched, so the guard has to
test work against stopping before lowering. Neither is in the Lean.

## Work

- **D-AIF-COVER-1** (read-only study; packet `~/storage/c67/packets/D-AIF-COVER-1.md`):
  codex-33 via claude-77, job `invoke-1798834269682-85082-5dbd407f`, due 22:41 UTC, pinned at
  mathlib4 `8f2c0f97a6`. Recount of the 47 cells with three states (read by the choice; in the
  library but unread; absent); the smallest Lean change per omission; the one-change
  question; which omissions the book allows as a degenerate case; the job, situation, present
  mechanism and difference for each variable; sizes; an order by the difference made.
- **Lean units** follow the study, through claude-77's queue, written by one Codex seat and
  verified by another, several side by side where they touch different files. They do not go
  ahead of the verification of items 4, 5, 7 and 10 of the eleven.
- **Engine:** b and ζ are already in hand (Lean `0c8720c5e2`, `6e27e7a27b`, `b4884109e0`,
  unverified; builds after P-EN-2b-3). A known obstacle: b's learning needs every transition
  count positive and ζ's check needs every likelihood entry positive, and the layers' tables
  have impossible entries. Answered: see the section on "impossible" entries above.
- **Ants as the place to see a variable work.** The two-level ant (futon2a `src/ants/a1/`,
  live at /wip/ants/a1) shows X, D.down, ξ, stop and G.information with values; its plots and
  the settings study (D-ANT-A1-SET-1) are meant to show what a variable does when it moves.
- **The table's data** (`holes/wm-aif-variables.json`) changes status only from verified
  Lean; a "what it is for in the War Machine" field is to be added per variable from the
  study. claude-4 renders it.
- **The paper** (`p4ng/plop-2026-budget.md`, item 7.0 and part 12): the purposes may be a
  two-page table or most of the paper; Joe has not chosen. Paper text comes from his words.

## Rules that apply

The Lean is the specification; closed-set code may not do what the Lean does not state. No
design makes the operator a required step. Nothing in the War Machine is picked by list order
or by a draw. Starting values are provisional and in one place. Progress is reported as what
a live click does; a cell count is not progress on its own.

## Log

- 20:13 UTC 2027-01-01: D-AIF-COVER-1 dispatched.
- 20:17: question 6 (the job) added by note to claude-77.
- 20:23: this note opened.
- 20:30: Joe on "impossible" entries and the reviewer who may be wrong; split recorded.
- 20:52: parcels by outline intent; three intents still ahead of the schedule.
- 21:06: Joe: the two intents are priority design talks; section opened for it.
- 21:15: carry-through study in (item 106); its findings recorded for the talk.
- 21:24: design talk begun (Joe, spoken): the catalogue of what can be learned; habit keyed by patterns.
- 21:30: Joe on habit as a rate over occasions needed, and on progressing missions routinely and independently.
- 21:32: Joe on layer 2 preferences: qualities of a plan, the goal a parameter.
- 21:36: Joe on C τ: preferences from signals of value, attached to how the work was done, credited backwards and across layers.
- 21:39: Joe: a failing way of working loses preference; the machine observes its own operations (self-observation).
- 21:41: Joe: no fourth layer; self-observation is interoception, a kind of observation at each layer.
- 21:46: Joe on unreliable channels (returned questions and his answers); the C τ study, the catalogue and two September Lean files noted.
- 21:47: literature check in (claude-2); the two leads verified and the block corrected.
- 21:50: Joe: the answer marks (clarify, explain, disagree) already exist, by hand or from the turn-tagging agent.
- 21:54: Joe on what goes up between layers: more than a tick; the work has its own merits; an intelligent failure has merit.
- 21:56: Joe: outcome and learning are separate signals; the Go adage. Design statement so far written (12 points).
- 22:01: Joe confirms the 12-point summary; adds: a prior handed down and applied to saved state; a pattern is the model of what to expect (points 13 to 15).
- 22:04: Joe ends his walk-through; candidate answers to be prepared for the two technical questions; work may go ahead from the statement.

- 2027-01-02, about 00:47 UTC, Joe on trust in a reviewer: "wm-reviewer would get a system prompt,
  so stopping the machine if they prove to be unreliable doesn't mean that we give up and throw in
  the towel, it means that we acknowledge a fault in the system prompt, more likely. 6/10 is
  probably good enough for that." Ruling on item 108 changed: the guard has a limit, below which the
  machine ends with a named fault in the reviewer's instructions (QUEUE.md). And, for later: "build
  some synthetic situations that prove that these kinds of alarms really can fire." Each joining
  unit's acceptance gets one constructed history on which its alarm fires and one on which it does
  not, labelled as constructed.

## Debrief of the interview of 2027-01-02 (02:38 to about 03:55 UTC; written 03:57 UTC)

Joe's answers are in `~/storage/c67/paper/aif-in-joes-words-2027-01-02.md` (A1 to A15); the page
assembled from his sentences is `p4ng/walkthrough/why-active-inference-2027-01-02.md`. His own
conclusion: "my main takeaway from this dialogue is that we're missing structure learning and
that's a major liability above and beyond the other 30 things"; and "if we just say a list of 30
features here or 47 features there it lacks coherence whereas I hope that the dialogue form ...
builds a degree of coherence".

Tasks that follow, each tied to what he said:

| # | Task | From | State |
|---|---|---|---|
| 1 | Structure learning, first unit: the comparison of a plan with a newly written pattern against the plan without it, shown and saved, refusing nothing | A6, A7, A8; item 119 | ruled; drafted after Lean item 5; to me before sending |
| 2 | The record of a pattern's use gains the click, the move and which patterns were offered and judged | A6 (a learning loop that changes nothing), A8 | ruled yes; beside task 1 |
| 3 | Which pattern to expect next, given the situation and the pattern just used (all staying on offer) | A8 ("higher order patterns that guide us to find the right patterns") | accepted as the second unit; not sent |
| 4 | Retirement and merging of patterns between clicks, by the winged serpent on the machine's record | A7, A8 | with claude-1 once the record's shape is final |
| 5 | What kinds of item layer 1 ranges over (mission, excursion, ticket, algorithm) and whether a ticket's symptom is read | A14 | reading asked of claude-77 |
| 6 | Blueprint patterns against the Lean for splitting, sufficiency first | A10, A11 | IN (04:00): ~/storage/codex-3/D-BLUEPRINT-LEAN-1/REPORT.md. The parts cover the parent's listed facts and settle it (proved); that the part statements give the parent's claim rests on a judge's yes or no on the assembly text; confidence in sufficiency is not a quantity. Eight of ten patterns partly stated; absent: try to break the statement first, say what you doubt. No unit opened |
| 7 | The three façade counts as things the machine reads about itself (input, processing, output) | A6; D-STRUCT-1 part 3 | not started; after task 5 |
| 8 | Beliefs over named candidate causes, not one chance per piece of work | A12, A13 | design finding for after the first live click |
| 9 | Self-repair as a scored option, chosen when the machine observes it is off course | A15 | future-work paragraph; needs tasks 5 and self-observation |
| 10 | The explainer rebuilt around his account (war room and nomads; synthesis, dispatch, prediction; causality), and the drawing redrawn to show the table's variables | A2, A3, A12 | to agree with claude-4 |
| 11 | The 31 omissions and the eleven regrouped under the purposes this dialogue names, for the paper's table | his closing words | mine, next |
| 12 | Structure learning on interactive turns first (Joe, about 04:02): a "redirected-to" edge from a rejected pattern to the one applied instead, read by the ranking of the next offer; nothing removed | A8; Joe 04:02 | claude-1 puts it to Joe as the winged serpent's next job; I supplied the record's shape and the ruling that Joe's next-turn reading is one independent channel. 1,013 turns since 2026-12-16 carry candidates, a pick and the agent's line |
| 13 | Lessons from the July 2026 slush experiments and the model-reduction test built from Neacsu's thesis | Joe about 04:05: "learn from whatever it was that we did at that time and think about why it didn't work" | IN: ~/storage/codex-3/D-SLUSH-LESSONS-1/REPORT.md. Prepared targets, a score learned without being useful, text overlap rewarded, too few labels; the reduction test never fired on real data. Five lessons sent to claude-1 |
| 14 | The pilot: structure learning over pattern families from 843 live ratings, after Neacsu chapter 4; calibration before any backfill of about 5,700 older turns | Joe about 04:35: "get this moving with Claude 1 ... I'd like to make a decision on the pilot pretty soon" | STARTED 05:11 at Joe's word (futon3c 70ce63a7b, M-winged-serpent): P1 ratings table with kimi-1 due about 06:30, then calibration and the test, full result about midday UTC; design: ~/storage/claude-1/pilot-structure-learning-2027-01-02.md; my statement of the test, checked against `Forgetting.lean`: ~/storage/c67/pilot/EVIDENCE-COMPARISON.md |
