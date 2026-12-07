# Options noted for later discussion (not decisions, not blockers)

Joe, 2026-12-07: decisions about how exactly to define an R-number are to be worked through against a
working, coherent system, not in advance. Where a reading finds the requirement sentence and the click
apart, and more than one answer is consistent with active inference, the options are listed here and
the gap table carries the row as it is on the click. These become endnotes of the validated writeup.
Nothing here holds up gap closing.

| row | what the reading found | options |
|---|---|---|
| R1 | The click reads a categorical 15-state per-benefit belief; no explicit mean and precision. | (a) state R1 for a categorical belief with its marginals; (b) add a mean/precision carrier to the click. |
| R2 | Four observation shapes on a click; predictions for 8 of 14 strategic channels. | (a) one typed carrier for all; (b) state R2 per observation grain. |
| R3 | The judge runs a categorical belief update over strategic entities each click (Lean matches); the cascade decision does not read that belief. | (a) state R3 for the judge's belief and say where it is read; (b) make the cascade decision read it; (c) also update the per-benefit belief from the click's own observation. |
| R6(b), R14 | Posterior and its precision are computed and recorded; the enacted cascade is the strict minimum of G (ruling 2026-11-01). | (a) state both as recorded posterior + strict-minimum choice; (b) let the precision reach the choice. |
| R7 | Per-channel precision is updated from error history in the judge, for 8 of 14 channels (Lean matches, values agree); the per-benefit belief uses a declared reliability per reading. | (a) state R7 for the judge's channels; (b) extend to all 14; (c) learn the reading reliability the same way. |
| R8 | The cascade path's F is the sum of past-step free energies, taken as handed; no single replay record. | (a) state R8(a) for the past-step F and make the click recompute each step; (b) put a present-fit F on the cascade path. |
| R13 | The click sums G over a common horizon for fixed cascades; no witness that multi-step beats greedy. | (a) state R13 for fixed cascades repeated over H and add the witness to the click; (b) expand free action sequences as the Lean does. |
| R16 | The outside witness enters the next pattern success rates (and so G), not the per-benefit state belief. | (a) state R16 as closure through the learned transition parameters; (b) also feed the witness into the state belief (ties to R3). |
| R19 | C is a distribution over ending classes; risk against it is computed and recorded; the want term is what is ranked. | (a) state R19 as it is: risk recorded, want term ranked; (b) rank risk. Separately: one authoritative C source (the refreshed C vector is not what the scorer reads). |
| R17 | Parameter counting on the click; structural change and model reduction only offline; graph proposals written but not applied. | (a) B4: fitted squares, cascade formed from them, causal assessment, as the structural step; (b) put the offline reduction on the click. |
| R20 | Every emitted phase boundary is checked by wires T1–T13; a witness is written durably and the run continues by default. No coverage measure, no map of blind spots, no Lean statement of T1–T13 (the R20* Lean modules certify model rows and run carry, which the tripwire path does not compute). | (a) state R20 as record-and-continue, and add coverage and a blind-spot list to the click's report; (b) restore stop-on-trip as the default. Separately: a Lean statement of the wires, or a row that names the model-certificate modules for what they are. |
| cascade scoring | The click scores arrangement-built candidates by want term + ambiguity − novelty (`WantFreeEnergy.scoreCascadeCoN'`). No fitted squares are built. The row has no requirement sentence. | (a) write the requirement for what runs and narrow the row's Lean to the transition, containment and want-law declarations; (b) B4: fit squares before scoring (ties to R17). |
