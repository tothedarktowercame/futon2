# S1 in active inference terms

claude-27, 2026-12-09 00:51Z, at Joe's request: "I would like it to be justified in AIF terms; the R-nodes were supposed to give a complete accounting and if they do not, we need a justification for S1 from the literature."

Passages are quoted from `holes/labs/wm-contract/refs/`. I read the passages cited and the paragraphs around them; I did not re-read the papers whole for this note.

## Short answer

S1 is not a node the R-numbers missed. In the literature one quantity, the posterior over policies Q(π), is the output of policy selection, and every step after selection is a function of it. S1 is the requirement that the steps after selection read the Q(π) that was actually computed. That requirement is the outgoing side of R6 (policies and their selection). The R accounting is complete in its nodes; what the page's colour rule left out is a direction: it asks whether the click's choice reads a node's result, and not whether the nodes after the choice read the choice's result.

## The passages

1. **Everything after selection is weighted by Q(π).** Da Costa et al. 2020, section 6.2 (`dacosta2020.txt`, "Action selection, policy-independent state-estimation"): the action is "the most likely under all policies – this can be expressed as a Bayesian model average", equation (11), and the state estimate is "a Bayesian model average of approximate posterior beliefs about hidden states under policies", equation (12): Q(s) = Σ Q(s|π) Q(π).

2. **Learning reads those state estimates.** Da Costa et al. 2020, equation (21): "a = a + Σ o ⊗ s", "a one-step belief update at the end of each trial"; "the update counts the number of times a specific mapping between states and observations has been observed". The s here are the averages of (12), so the learning update at the end of a run is a function of Q(π).

3. **The prior over policies is a count of policies pursued.** Friston et al. 2017 (`friston2017.txt`, the simulation set-up): "These concentration parameters can be regarded as the number of times each state, transition, or policy has been encountered in previous trials." The same sentence is in Friston et al. 2016 with the habit's count e. To add to that count, the record of a run must say which policy was pursued.

4. **Choosing the single best policy is still a Q(π).** Da Costa et al. 2020, section 6.3: the temperature parameter "regulates how precisely the softmax approximates the maximum function, thus recovering winner take-all architectures for high parameter values (technically, this converts Bayesian model averaging into Bayesian model selection, where the policy corresponds to a model of what the agent is doing)."

## What this says about the machine

- Before the swap, the judge wrote Q(π) and its terms as the selection law and certificate. The current choice picks the cascade with the lowest G. By passage 4 that is Bayesian model selection: the high-precision case of the same Q(π), with all its mass on one policy.
- The functions after the choice (the run record, the D task at close, the learning readers, the R20 certificate rows) are the machine's versions of passages 1 to 3. They were written to read the judge's form of Q(π). Reading nothing, they recorded that there was no choice, or that a term was lost.
- So S1, stated in these terms: **after the swap, the machine's steps after selection must read the Q(π) the selection produced (a point mass on the chosen cascade, with the G terms kept), and must not report its absence.** This belongs to R6's result and to its consumers R3 (belief update, passage 1), R12 (the slower loop, passages 2 and 3) and R16 (the action, passage 1).

## Two consequences I had not drawn

- **A reason I wrote yesterday is doubtful.** In parts 3c and 3d I had the loop-node receipt say the posterior node is "not applicable" on the current choice, reason `:want-rule-binds-by-minimum-g-not-a-posterior`, and `choice-facts` says `:want-selection-computes-no-posterior`. By passage 4 the current choice has a posterior: a point mass. "Not applicable" is defensible only as "no temperature was used"; "there is no posterior" is not what the literature says. This needs a decision (OPTIONS-wm.md) before R14 is called.
- **The graph should say this.** S1 should be drawn as R6's result being read by R3, R12 and R16, and not as a separate box under R12 and R18. R18 (faithfulness of the quantities) is where a record that reports a computed quantity as absent fails, so its arrow can stay, but S1 does not supply what makes R18 red.

## Not established here

- That the machine's G is the expected free energy of passage 4's softmax. That is R5's question.
- That a want cascade is a policy in the papers' sense (a sequence of actions). Part 3c recorded that a want policy applies its units together with no step order.
- Whether the learning readers, once they read the choice, perform the updates of passages 2 and 3. That is R12's question.
