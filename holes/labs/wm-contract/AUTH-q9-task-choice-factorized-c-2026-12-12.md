# AUTH — Q9 at the task choice: two factored, learned C modalities seeded from the 11-01 kernel (Joe, 2026-12-12)

Joe, 2026-12-12 ~17:10Z, replying to claude-11's status of that day, which listed as decisions for him
(1) Q9, recommending "two factored, learned C modalities, seeded from the authorised kernel", (2) a ruled-out
policy recorded with no F and probability exactly 0, and (3) ticket preparation:

> "The list of items for me, I am happy with your suggestions.  Regarding ticket preparation, I would like
> to have tickets included so let's add the producer to the workflow."

Recorded by claude-11. This extends AUTH-q9-factorized-preference-2026-11-01.md, whose scope was "the inner
(cascade) class preference ... The outer selector's preference law is separate ... and is not authorized by
this record". The recommendation approved (record: holes/excursions/E-final-plop-before-next-click.md,
2026-12-10 10:02Z entry):

- The task choice's C is factorised as two SPM outcome modalities (spm_MDP_VB_X.m C{g}): completion
  (completed, stopped, not-yet-evaluated) and relevance given completion (focused, related, unrelated).
- Each modality's C is learned by the SPM rule already on main (R19, e256ccc8f: counts above 0 only, no
  forgetting, the scorer reads softmax(psi(c + 1/32))).
- The seed is the 11-01 authorised kernel: relevance costs focused 0, related 1, unrelated 2, law
  "completion, then conditional relevance", implementation :futon2/completion-first-softmax-v1 version 1,
  authority Joe (3001). Its scope now includes the task choice.
- Q9 certifies the seed's authorisation and that the C the choice scored with is the learned C from that seed
  (digest and replay). This is also R19 piece 3's carrier.

Not decided here, and back to Joe if it needs a number not already authorised: where the not-yet-evaluated
(null) outcome's starting preference (makeup, 15/100) sits in the completion modality. The design reports it.

(2) is in mathlib4 6b06cdbca4 (policyF : List (Id x Option Q)). (3): a producer of ticket-preparation actions
on the want path, so the ticket-preparation increment (full_loop_runner.clj ~3925, ~11385) is reachable again;
discovery first.
