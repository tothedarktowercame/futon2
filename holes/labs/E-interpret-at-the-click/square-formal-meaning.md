# What a pushout square formally is

Source: `mathlib4/DarkTower/WarMachine/ThreeHalvesBlend.lean` (definitions at
lines 18-66, 229-256, 405-427, 583-608, 654-711). The parts and properties are that file read out. The reading of the parts
(ground as engine, inputs as conditions, the double square) is Joe's,
2026-12-02, accepted by him the same evening ("That sounds about right to me").
An earlier draft put the warrant outside the square; that is withdrawn.

## The parts

- **Theory.** A finite set of elements and a finite set of axioms, each axiom
  a triple of elements (`Theory`, line 18). Read: the things a description
  mentions, and the relations it asserts among them.
- **Partial map.** A finite relation between the elements of two theories that
  is functional and stays inside them (`PMap`, `wellFormed`, line 26-40). It
  may leave elements unmapped. Maps are ordered by inclusion (`le`): one map is
  below another when it says less.
- **Span.** A ground `G`, two inputs `I₁` and `I₂`, and maps `a₁ : G → I₁`,
  `a₂ : G → I₂` (line 229). The ground is what the two inputs are both about:
  each ground element is sent to its counterpart in each input.
- **Cone over a span.** A blend `B` with maps `b₁ : I₁ → B`, `b₂ : I₂ → B`
  (line 237).
- **Square.** A span together with a cone over it: four theories, four maps
  (line 660). IF and HOWEVER are `I₁` and `I₂`; THEN is `B`; the ground is `G`.

## The three properties

1. **Consistent** (line 254). Going from the ground to the blend by way of
   `I₁` and by way of `I₂` never sends one ground element to two different
   blend elements. Read: the two inputs' accounts of the shared things do not
   contradict each other inside the blend.
2. **Pushout, in the 3/2 sense** (line 413). The cone is consistent, and for
   every other consistent cone `C` over the same span there is a largest map
   `B → C` that agrees with it. Read: the blend commits to nothing beyond what
   the inputs and the ground force; any other way of combining them can be
   reached from it.
   Proved equivalent (line 427) to a checkable condition, **coverage** (line
   405): consistent, and every element of `B` is the image of something in
   `I₁` or `I₂`. Read: nothing in THEN comes from nowhere.
3. **Quality order between two cones over one span** (line 602). Fewer
   identifications (distinct things merged) first; at equal counts, more axioms
   carried and more of each input mapped. A partial order, so two blends may be
   incomparable.

Squares paste: if a second square takes the first's `I₁` as its ground, pasting
two pushouts gives a pushout (Proposition 8, line 711). This is how one step's
result becomes part of the next step's ground or input.

## The reading: the ground is the engine

Joe, 2026-12-02:

> I think the "written BECAUSE" is something of a red herring in my view. I'm
> suggesting that the common ground is the causal engine that produces the
> THEN. To make the whole system work in reality we maybe need a "double
> square" to fit the pattern-form to the reality-data. So what you are calling
> "written BECAUSE" may be just the written representation of causal
> information that is already in effect in reality that the design pattern then
> assimilates. Let's consider that IF and HOWEVER only trace a *tension* whereas
> the BECAUSE gives a way to resolve it. Possibly it's useful to think of Aaron
> Sloman's take on "information" as that which gives form.

- **Ground = regularities.** A theory has axioms as well as elements. The
  ground's axioms are relations among the shared things that hold whatever the
  inputs say. That is the engine. The written BECAUSE is those axioms in words.
- **Inputs = conditions.** IF places a demand on the engine. HOWEVER closes
  off one way the engine could meet it. Neither says what to do; together they
  trace a tension.
- **Blend = what the engine yields under those conditions.** THEN is the
  ground's regularity, carried into the blend along both routes, at the
  arguments the inputs leave open. The only new thing in THEN is the choice of
  instance.
- **Information as what gives form** (Sloman 2010, as cited in
  `futon3/library/equity/confident-adaptation.flexiarg`): the ground supplies
  the form of the outcome; the inputs supply none, they select where the form
  applies. Hence a pattern can be wrong: if THEN does not come about, either
  the regularity is not in effect here or the conditions were misread.

## The double square: fitting, then acting

The pattern's square is over roles (a person, a need, a usual means, another
means). The situation is over particulars.

- **First square (fit).** Inputs: the pattern-form and the reality-data.
  Ground: the reading, which says which particular fills which role. Blend:
  the pattern as it stands here.
- **Second square (act).** The tension and its resolution, pasted on the first.

`pastedDiamond` and `prop8` (lines 689-711) are this construction: the second
square takes the first's `I₁` as its ground, and two pasted pushouts are a
pushout.

## Still outside the square

- **The situation as observed.** Which particulars exist and what holds of them
  is the data input of the fit square; that they were observed, when, and by
  what check is a record beside it.
- **The choice.** Among several consistent, covering cones over one span, which
  to act on. The quality order compares them in structure only.

## Not in the Lean carrier today

Axioms in `ThreeHalvesBlend` are triples with no direction, so "produces" is
not expressed. For the ground to be a *causal* engine formally it must be an
open causal model (mechanisms with inputs and outputs): IF a required output,
HOWEVER a mechanism switched off, THEN what the remaining mechanisms give.

## The lunch example

- Ground (roles): a person, food, a time, a place that serves food. Axiom: a
  person gets food at a place that serves food.
- IF: hungry. A demand: me, food, now.
- HOWEVER: no food at home. The place "home" does not serve food now.
- Fit square: data supplies me, lunch, 13:15, my fridge, the restaurant down
  the road; the reading sends me to "a person", the restaurant to "a place
  that serves food", home to the place closed off.
- THEN: go out for lunch: the ground's axiom at (me, food, the restaurant, now).
- As a single square the restaurant is in the blend and the image of nothing in
  IF or HOWEVER, so coverage fails. In the double square it enters from the
  data side of the fit. This is the formal trace of "the nearness of the
  restaurant is then assimilated to the picture".

## What this asks of the machine (step 4 of the excursion)

1. An interpretation at a click is the fit square: the reader says which
   recruited token fills which role of the pattern, with a quote for each.
2. What is scored comes from the ground: "this regularity, under these
   conditions, gives this". The check afterwards asks whether it did.
3. A pattern whose BECAUSE names no regularity that could fail to hold here
   cannot be interpreted.
