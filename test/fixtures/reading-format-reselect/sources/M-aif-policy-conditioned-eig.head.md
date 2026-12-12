# Mission: Policy-conditioned expected information gain (M-aif-policy-conditioned-eig)

**Date:** 2026-07-13
**Status:** OPEN — **IDENTIFY agreed in principle; pure kernel instantiated; generative contract open**
**Owner:** Joe + unassigned implementation owner
**Primary repo:** futon2
**Related missions:** `M-aif-faithfulness`,
`M-aif-a-matrix-faithfulness`, `M-evaluate-policies`

## 1. IDENTIFY

### Motivation — the gap

The live `model-uncertainty-bonus` is posterior spread. It can identify a model
region whose parameters are uncertain, but it does not answer the policy
question: *if this policy is selected, which observations might occur, how
would each observation update the model, and how much uncertainty would that
update remove in expectation?*

The canonical target is policy-conditioned expected information gain:

```text
EIG(π) = Σ_o Q(o | π) KL[Q(θ | o, π) || Q(θ | π)]
```

where `θ` is the uncertain model object. For the current structure-learning
lane, `θ` should initially be the A4a Dirichlet reliability/constellation
parameters, not the already observed controller score and not an undifferenced
scalar standard deviation.

