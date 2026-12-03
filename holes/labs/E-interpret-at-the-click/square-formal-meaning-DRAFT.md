# What a pushout square formally is (draft for Joe, 2026-12-02)

Source: `mathlib4/DarkTower/WarMachine/ThreeHalvesBlend.lean` (definitions at
lines 18-66, 229-256, 405-427, 583-608, 654-711). Nothing below is new
mathematics; it is that file read out, with the lunch example beside it.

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

## What the square does not contain

- **The situation.** Which facts hold now. That is a model of `G` (an
  assignment of the ground's elements to things observed), not `G` itself.
- **The warrant.** The written BECAUSE: why this blend is the one to act on in
  this situation.
- **The choice.** Among several consistent, covering cones over one span, which
  to act on. The square says which are admissible and how they compare in
  structure; it does not rank them by expected outcome.

## The same thing on the lunch example

- `G`: {me, food, a place to eat, the time of day}.
- `I₁` (IF): hungry: {me, food, the time}; axiom: me needs food at this time.
- `I₂` (HOWEVER): no food at home: {food, home}; axiom: food is absent from home.
- `a₁`, `a₂`: me ↦ me, food ↦ food, time ↦ time; place ↦ home.
- `B` (THEN): go out for lunch: {me, food, the restaurant, the time}; axiom:
  me gets food at the restaurant at this time.
- `b₁`: me, food, time carried across. `b₂`: food carried; home is NOT mapped
  to the restaurant (a partial map: the blend drops home).
- Consistent: food reaches the same blend element by both routes. Covering:
  the restaurant is in `B` and is the image of nothing in `I₁` or `I₂`, so this
  cone is NOT a pushout as written. Either the restaurant enters through the
  ground (a place to eat ↦ the restaurant, with home as one such place and the
  restaurant another), or it is an element a third input supplies ("there is a
  restaurant nearby"). That is the formal trace of "the nearness of the
  restaurant is then assimilated to the picture".

## What this asks of the machine (step 4 of the excursion)

An interpretation of a pattern at a click is a square whose elements are
recruited tokens: `G`, `I₁`, `I₂`, `B` are sets of tokens from the concern
graph and the target's read statements; the four maps say which token is which
across them. The machine checks consistent and covering
(`src/futon2/aif/three_halves_square.clj` does this already). The transition it
scores is read off the same square: what must hold before is `I₁ ∪ I₂`; what
should hold after is `B`. The situation, the warrant and the choice are three
further fields beside the square, not inside it.

## Joe's correction (2026-12-02, evening): the ground is the engine

> I think the "written BECAUSE" is something of a red herring in my view. I'm
> suggesting that the common ground is the causal engine that produces the
> THEN. To make the whole system work in reality we maybe need a "double
> square" to fit the pattern-form to the reality-data. So what you are calling
> "written BECAUSE" may be just the written representation of causal
> information that is already in effect in reality that the design pattern then
> assimilates. Let's consider that IF and HOWEVER only trace a *tension* whereas
> the BECAUSE gives a way to resolve it. Possibly it's useful to think of Aaron
> Sloman's take on "information" as that which gives form.

This withdraws the section "What the square does not contain" as far as the
warrant goes: the causal content is inside the square, as the ground's axioms.
claude-27's reconstruction, offered to Joe and not yet accepted:

- **Ground = regularities.** In the Lean carrier a theory has axioms as well as
  elements. The ground's axioms are relations among the shared things that hold
  whatever the inputs say: "a person gets food at a place that serves food".
  That is the engine. The written BECAUSE is that axiom in words.
- **Inputs = conditions.** IF fixes a demand on the engine (me, food, now).
  HOWEVER removes one way the engine could meet it (the place "home" has no
  food). Neither says what to do. Together they are a tension: a demand, and
  the default way of meeting it closed off.
- **Blend = what the engine yields under those conditions.** The THEN is the
  ground's axiom, carried into the blend along both routes, at the arguments
  the inputs leave open. Nothing in THEN is new except the choice of instance.
- **Double square.** The pattern's square is over roles (a person, a need, a
  usual means, another means). The situation's square is over particulars (me,
  lunch, my fridge, the restaurant down the road). Fitting is a first square
  whose inputs are the pattern-form and the reality-data and whose ground is
  the reading (which particular fills which role); its blend is the pattern as
  it stands here. The restaurant enters there, from the data side, filling the
  role "another means". Acting is the second square, pasted on the first.
  `pastedDiamond` and `prop8` (lines 689-711) are this construction: two pasted
  pushouts are a pushout.
- **Not in the carrier today.** Axioms in `ThreeHalvesBlend` are triples with
  no direction; "produces" is not expressed. To say the ground is a *causal*
  engine formally, the ground must be an open causal model (mechanisms with
  inputs and outputs), with IF as a required output, HOWEVER as a mechanism
  switched off, and THEN as what the remaining mechanisms give.
