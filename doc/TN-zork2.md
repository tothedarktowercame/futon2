claude: The game comparison helps, and I think it shows which part of the risk is solved and which is not.

**What games solve, and how**

In Zork the score is kept by the game. The player cannot award itself points or declare a room visited. Skipping the check is not a problem there because the player never does the checking.

So the lesson that transfers is not a technique for scoring. It is that the judge sits outside the player. A mission has no game engine behind it, so that part has to be built: the instruments, the independent judges, and the rule that a step without its observation scored nothing.

Your alleycat image already says this. The rider does not stamp their own card; each checkpoint does. Read that way, each phase exit is a checkpoint, and a breadcrumb counts when the checkpoint stamps it.

**What I'd expect to transfer from playing text adventures**

I don't know the details of Rob's work, so these are guesses about where it would bear:

- **Keeping a map and notes.** A player that re-derives the world each turn loops. That is the breadcrumb argument from a different direction.
- **Knowing which moves are legal here.** In our terms, which steps make sense in the current phase.
- **Noticing a loop and leaving it.** That is the fuel question.
- **Long gaps between an action and its payoff.** MAP work pays off at INSTANTIATE, many steps later. How credit gets back to the early step is unsolved in our design too.

The last one is where I'd most want his experience. It would be worth asking Rob directly what has and has not worked.

**The several values at once**

Cheap, a demo that impresses you, and every checkpoint stamped do not need to be collapsed into one invented score. In the active-inference reading they are separate kinds of observation with separate preferences: cost observed from the token ledger, stamps from the checkpoints, demo quality from you.

Two consequences:

- **Their relative weight is still a choice.** It is a declared parameter with your authority, like fuel.
- **Your attention is the most reliable instrument and the most expensive one.** A good machine would ask for it rarely and at the points where it decides the most.

**Engine and chassis**

| Part                                                                 | State today                                                     |
|----------------------------------------------------------------------+-----------------------------------------------------------------|
| Engine: double-square cascades choose how to act on a stated problem | Built                                                           |
| The live field of missions                                           | Built                                                           |
| A reading of the mission pinned to its text                          | Built in pilot (prose-to-hole)                                  |
| Mission state: phase and residuals                                   | Not built                                                       |
| Checkpoints that stamp independently                                 | Partly: reviewers exist, but the close looks only at checkboxes |
| Fuel tied to measured token cost                                     | Cost is measured; nothing spends against a budget               |
| Typed return to you                                                  | Residuals carry "operator"; no outcome uses it                  |
| Credit from late results back to early steps                         | Not designed                                                    |

Laid out this way, the engine has been running without most of the chassis, which matches what the essay click showed.
