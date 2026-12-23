# Discovery: free energy when nothing is received (2026-12-22)

## Verdict

**(c) The literature does not explicitly settle the representation of a
missing outcome.** It defines variational free energy over outcomes actually
observed and expected free energy over future outcomes, but none of the five
sources defines a `Received.nothing` constructor. Conditional on the semantics
already proved in `Received.lean`—missingness has state-independent likelihood
one and therefore leaves the posterior equal to the transition prior—the
proposed line is the unique ordinary VFE result and is exactly zero:

```text
stepFreeEnergy(nothing)
  = variationalFreeEnergy (fun _ => 1) prior prior
  = KL[prior || prior] - E_prior[log 1]
  = 0 - 0 = 0.
```

This is not a substitution of expected free energy for variational free energy.
`G` scores unobserved future consequences; `F` scores evidence from outcomes
received so far. Calling the Lean addition “the theory's explicit missing-data
rule” would overstate the sources; calling it the consequence of an explicit
missing-at-random/no-observation convention is accurate.

## What the sources state

| Source | Evidence | Consequence |
|---|---|---|
| Friston et al. 2017 | p. 9, eq. 2.4 defines `F = KL[Q(x)||P(x)] − E_Q ln P(õ|x)`, where `õ=(o₁,…,o_t)` is “observed outcomes up until the current time” (`refs/friston2017.txt:435-470`). p. 10, eq. 2.5 separately defines `G(π,τ)` over future outcomes (`:475-505`). | F contains observed evidence only. A future/not-yet-observed step belongs to G, not to an invented F observation term. |
| Da Costa et al. 2020 | p. 9, eqs. 2–3 condition on `o₁:t` and decompose F into complexity and accuracy (`refs/dacosta2020.txt:385-388,444-481`). In eqs. 5–6 the state/transition terms run over `1:T`, while likelihood terms run only over observed `1:t` (`:536-568`). | An unobserved time has no accuracy summand. Its predicted state remains available to later inference; the paper does not assign a per-step missing F. |
| Parr, Pezzulo & Friston 2022 | p. 28, eq. 2.5 gives `F[Q,y]=KL[Q||P]−E_Q ln P(y|x)` (`refs/parr2022.txt:1453-1502`) and describes complexity as movement from prior to posterior (`:1525-1558`). | With no likelihood information, any posterior movement still costs `KL[Q||P]`; zero follows only when the update also leaves `Q=P`. |
| Friston et al. 2016 | p. 867 says `õ=(o₁,…,o_t)` denotes observations up to the current time and distinguishes posterior F from future expected free energy (`refs/friston2016.txt:286-328`); pp. 867–868 describe future G as risk/ambiguity (`:343-379`). | Missing/current evidence is not replaced by G. Policy consequences remain represented prospectively in G. |
| Smith et al. 2022 | Table 2 uses `π=σ(ln E−F−γG)` after an observation and describes F as evidence supplied by new observations (`refs/smith2022.txt:224-240`). Its “null” feedback is an explicit outcome category at non-feedback times (`:754`), not missing data. | A modeled null outcome has its A-row and generally nonzero F; it must not be conflated with `Received.nothing`. The tutorial gives no missing-outcome rule. |

No searched source says “set a missing likelihood to uniform.” Uniform over
outcomes would generally be a normalized observation distribution and can add
a constant accuracy term. The correct likelihood for the *event that no
observation was received*, under state-independent missingness, is the function
one over states: `P(no receipt | s)=1`. Omitting that factor and multiplying the
joint by one are equivalent. They are equivalent for F only when inference
does not otherwise move `q` away from the prior.

## Derivation and the competing reading

For a step prior `p(s)`, likelihood `ℓ(s)`, and approximate posterior `q(s)`,

```text
F_step(q) = Σ_s q(s)[log q(s) − log(ℓ(s)p(s))]
          = KL[q || p] − E_q[log ℓ(s)].
```

Under `nothing`, take `ℓ(s)=1`. Accuracy is
`E_q log 1 = 0`, leaving `F_step=KL[q||p]`. Thus merely declaring an
uninformative likelihood does **not** make arbitrary q cost-free. If the
observation update is Bayesian with that likelihood, however,
`q(s) ∝ 1·p(s)=p(s)`, so complexity is also zero. This proves the proposed
line. A nonzero value would mean that some other message (for example a later
outcome in smoothing) changed q; that would be a different local factorization
from the proposed filtering-step `stepFreeEnergy`, and should be stated rather
than smuggled into `nothing`.

## Consistency with Lean and Clojure

`Received.softLikelihood_nothing` proves likelihood one in every state
(`DarkTower/AIF/Received.lean:141-144`), and `softUpdate_nothing` proves that a
normalized prior is returned unchanged (`:152-159`). The file already notes
that the step's evidence is one but its F term is unstated (`:45-58`). The
proposed theorem therefore closes exactly that gap. It should retain the
existing `⊤` case when the policy has no belief: `Trial.stepFreeEnergy` does so
for observed steps (`DarkTower/AIF/Turn.lean:386-404`), and Clojure checks belief
absence before returning its declared zero (`generic/src/futon2/aif/generic/free_energy.clj:130-170`).

The Clojure implementation's `:declared-reduction` marker is honest pending the
Lean theorem (`free_energy.clj:1-12,38-59`). Once Lean states the branch, the
mathematical reduction can be aligned; the interval implementation and record
projection still need their usual correspondence checks.

## Does zero make the model inactive?

No, provided the trial carries the predicted belief forward. At a nothing
step, action `u_t` still selects `B(u_t)` and produces the policy-specific
prior `p_{t+1}`. Zero F says only that *no evidence at this step discriminated
policies*. Rival policies can differ immediately in G, which evaluates their
future predicted outcomes, and later in F when a received outcome is evaluated
against their different propagated priors. `Received.lean` explicitly says the
step counts, its belief is the transition prediction, and transition/initial
state learning may still use smoothed beliefs (`Received.lean:45-50`).

If all remaining steps are `nothing`, F correctly adds no policy evidence;
policy choice may still differ through E and G. Assigning expected free energy
to the missing F slot would double-count prospective consequences and blur the
observed (`F`) versus expected (`G`) distinction. Conversely, returning zero
without applying B would violate I-AIF by erasing policy differences. The
proposed line does not do that: B determines the prior argument even though
`variationalFreeEnergy 1 prior prior` algebraically reduces to zero.

## Recommended Lean statement

Add the `Received`-aware branch (or a theorem used by it): when the current
received value is `.nothing` and the predicted prior is normalized,
`beliefUnderReceived` returns that prior and `stepFreeEnergyReceived = 0`; if
the predecessor belief is absent, it remains `⊤`. Name the convention in the
docstring: a nothing receipt is a state-independent missing observation, not an
outcome named “null,” and future policy value remains in G.
