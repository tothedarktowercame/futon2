# Discovery: is the precision-temperature root unique?

Date: 2026-12-22
Scope: read-only comparison of the generic AIF precision contract with the
literature, plus a finite-policy counterexample.

## Verdict

The question is well posed. The stationarity equation can have more than one
positive root, even for two policies with positive rational habits and
non-negative rational `F` and `G`. The example in section 4 has three roots.

The equation in Lean has the same signs and the same prior/posterior policy
distributions as the explicit modern presentation in Smith et al. 2022. The
problem is not the equation. It is that `PrecisionSettled` retains only the
stationarity condition and forgets the inference procedure that the literature
uses: initialize the posterior rate at its prior and iterate a gradient/update
equation. That procedure selects an attracting root in the initial value's
basin (and a finite implementation returns its iterate, not an arbitrary exact
root). Lean proves only existence and permits every root. The Clojure solver
brackets globally and can select a different root; its record then chooses a
midpoint of that bracket.

Thus the closest requested verdict is **(b), with a qualification**: roots are
not unique; an initialized iteration selects an attractor, but the literature
does not provide a root-independent choice. As a relation alone the theory
does not settle which root, so **(d)** also applies if the dynamics and their
initial condition are omitted from the contract.

## 1. What the literature defines and computes

### Friston et al. 2017

The paper treats precision `gamma` as a random variable with a gamma prior and
posterior; `beta` is the rate/temperature and `gamma = 1/beta`. Its variational
solution (printed p. 14, eq. 2.7) is

```text
pi   = sigma(-F - gamma G)
beta = beta_prior + (pi - pi_0) . G
gamma = 1 / beta
pi_0 = sigma(-gamma G)
```

The extracted equation and definitions are at
`holes/labs/wm-contract/refs/friston2017.txt:650-685`. The appendix derives

```text
dF/dgamma = (beta_prior - beta) + (pi - pi_0) . G
```

(printed pp. 38-39; `friston2017.txt:1577-1657`). Setting this derivative to
zero gives eq. 2.7.

The paper does not merely say “choose a root.” It says the equalities are
usually iterated to convergence and offers generalized-coordinate descent as
the process theory (`friston2017.txt:683-710`). Appendix B writes the practical
discrete update

```text
beta(t + dt) ~= beta(t) + dt * epsilon_gamma
epsilon_gamma = (beta_prior - beta) + (pi - pi_0) . G
```

and reports `dt = 1/4`, 16 iterations per 250 ms
(`friston2017.txt:1703-1723`, printed p. 40). The main-text continuous form
includes the positive factor `gamma^2` in `beta_dot = gamma^2 epsilon_gamma`
(`friston2017.txt:689-707`). This factor changes speed, not stationary points
or the direction of flow.

### Parr, Pezzulo, and Friston 2022

Appendix B.2.4 defines

```text
P(pi | gamma) = Cat(pi_0)
pi_0 = sigma(-gamma G)
P(gamma) proportional to beta_gamma exp(-beta_gamma gamma)
gamma = 1 / beta_gamma
```

(book p. 248, eqs. B.13-B.15;
`holes/labs/wm-contract/refs/parr2022.txt:12720-12750`). It explicitly omits
the habit vector `E` in this derivation (`parr2022.txt:12732-12733`). The
stationary update is eq. B.19 and the biologically plausible descent is eq.
B.20:

```text
beta_posterior = (pi - pi_0) . G + beta_prior
beta_posterior_dot = (pi - pi_0) . G + beta_prior - beta_posterior
```

(`parr2022.txt:12799-12831`, book p. 249). This is the same zero as Lean in
the no-habit presentation.

### Smith et al. 2022

This tutorial gives the clearest algorithm with habits. Table 2 defines

```text
pi_0 = sigma(ln E - gamma G)
pi   = sigma(ln E - F - gamma G)
```

(`holes/labs/wm-contract/refs/smith2022.txt:224-227`). Its precision row says
“Iterated to convergence” and gives exactly

```text
G_error     <- (pi - pi_0) . (-G)
beta_update <- beta - beta_0 + G_error
beta        <- beta - beta_update / psi
gamma       <- 1 / beta
```

(`smith2022.txt:238-240`). Algebraically the beta increment is

```text
(beta_0 - beta + (pi - pi_0) . G) / psi.
```

The text identifies `psi` as the step-size denominator promoting convergence
(`smith2022.txt:240`). Figure 9 describes 16 iterations per observation, as in
the standard routines (`smith2022.txt:246-248`). This is the exact
habit-bearing policy pair and precision error used by Lean.

### Hesp et al. 2021

The affective-inference presentation uses opposite names for the policy prior
and posterior but the same substance. Table 4 states

```text
beta_posterior = beta_prior - AC
AC = (pi_prior - pi_posterior) . G
pi_prior     = sigma(-E - gamma G)
pi_posterior = sigma(-E - gamma G - F)
```

(`holes/labs/wm-contract/refs/hesp2021.txt:166-174`). Therefore
`beta_posterior = beta_prior + (pi_posterior-pi_prior).G`, the Lean sign.
Here `-E` is the paper's log-cost notation for the fixed-form policy prior;
Smith's `ln E` is the probability-weight notation used in Lean.

Equation 3.1 names `AC = -Delta beta` (`hesp2021.txt:172-179`). Equations
3.2-3.3 give the within-step flow and its analytical solution when AC is held
fixed:

```text
beta_posterior_dot(t) = beta_prior - AC - beta_posterior(t)
beta_posterior(t) = beta_prior - AC (1 - exp(-t)).
```

(`hesp2021.txt:185-195`). When policy beliefs are recomputed as beta changes,
AC is not fixed and this closed form is not a closed-form solution of the
self-consistent equation; it is a process description/linearized update.

### Da Costa et al. 2020

This paper introduces the optional inverse temperature only as an extension
`sigma(-gamma G)` and refers elsewhere for its belief-update scheme
(`holes/labs/wm-contract/refs/dacosta2020.txt:1262-1271`). It does not choose a
beta root. Its later `beta` in the steady-state lemma parameterizes the
relative precision of final outcomes (`dacosta2020.txt:1318-1330`, eqs.
34-36); that is not the gamma-distribution rate update under discussion.

## 2. Comparison with Lean and Clojure

Lean defines

```text
pi(beta)   = sigma(ln E - F - G/beta)
pi_0(beta) = sigma(ln E - G/beta)
error(beta) = betaPrior - beta + sum_i (pi_i - pi0_i) G_i.
```

The policy definitions are at
`mathlib4/DarkTower/AIF/Turn.lean:449-460`; the error and settled relation are
at `Turn.lean:462-472`. This agrees term-for-term with Smith 2022:

* `gamma = 1/beta`;
* `F` occurs in `pi`, not `pi_0`;
* `G` occurs in both distributions;
* `E` occurs in both distributions;
* zero error is `beta = betaPrior + (pi-pi_0).G`.

There is no sign mismatch. Friston 2017 and Parr 2022 omit `E` in their
displayed derivations; Smith 2022 supplies precisely Lean's habit-bearing
extension. `PrecisionExists.lean` also rewrites Lean's equation as the
difference between two exponentially tilted means
(`mathlib4/DarkTower/AIF/PrecisionExists.lean:4-22,167-223`).

What differs is operational semantics. `PrecisionSettled` is any zero.
`PrecisionExists.exists_root` proves existence by the intermediate value
theorem and explicitly disclaims uniqueness
(`PrecisionExists.lean:24-44`). Clojure mirrors that existence bracket and
bisection (`generic/src/futon2/aif/generic/precision.clj:1-10,87-106,137-200`). Once
it has a bracket, the record takes its midpoint floored to a `2^-24` grid
(`generic/src/futon2/aif/generic/rollout_record.clj:445-469`). Neither operation
models the literature's initialized precision dynamics.

## 3. Why monotonicity does not prove uniqueness

For weights `w_i`, define the tilted mean

```text
m_w(beta) = Sum_i w_i exp(-G_i/beta) G_i /
            Sum_i w_i exp(-G_i/beta).
```

Direct differentiation gives

```text
m_w'(beta) = Var_w,beta(G) / beta^2.
```

Writing `u_i = E_i exp(-F_i)` and `v_i = E_i`, Lean's error is

```text
e(beta) = betaPrior - beta + m_u(beta) - m_v(beta),
e'(beta) = -1 + (Var_u,beta(G) - Var_v,beta(G)) / beta^2.
```

The variance difference has no fixed sign and can exceed `beta^2`. Hence the
error need not be decreasing. This identifies exactly why the existence proof
cannot be upgraded to uniqueness without additional hypotheses.

## 4. Two-policy counterexample: three positive roots

Take two policies with exact rational data

```text
E = [1, 1]
F = [3, 0]
G = [0, 2]
betaPrior = 1/5.
```

All habit weights are positive and `F,G` are non-negative. If
`s(x)=1/(1+exp(-x))`, the probability of policy 2 is

```text
pi_2(beta)  = s(3 - 2/beta)
pi0_2(beta) = s(-2/beta),
```

so the exact error function is

```text
e(beta) = 1/5 - beta + 2(s(3 - 2/beta) - s(-2/beta)).
```

High-precision evaluation gives robust alternating signs:

| beta | e(beta) |
|---:|---:|
| 1/5 | +0.001731306651396422 |
| 21/100 | -0.007214343208037176 |
| 19/50 | -0.001863444334768927 |
| 39/100 | +0.010986480927916348 |
| 29/20 | +0.017540870988034474 |
| 147/100 | -0.003381989724950519 |

Continuity therefore gives one root in each of `(1/5,21/100)`,
`(19/50,39/100)`, and `(29/20,147/100)`. Numerical locations are

```text
0.2019021679995432
0.3815127464857474
1.4667740441698833.
```

This is already a counterexample to uniqueness with the smallest interesting
policy set.

## 5. Which root does the procedure select?

For the Friston discrete procedure with `dt=1/4`, initialized at
`beta=betaPrior=1/5`, 16 iterations of

```text
beta <- beta + (1/4) e(beta)
```

give `beta = 0.2018712086166567`, with residual
`2.807488630095765e-5`: it approaches the first root. The middle root is a
basin boundary/unstable fixed point for this update; starts above it approach
the third root (subject to the chosen step size). Thus the operational answer
is deterministic only after fixing the initial beta, update rule, step size,
and iteration/stopping rule.

The current Lean/Clojure route does something else on this example. Its
existence bracket is approximately `[1/30, 11/5]`; its midpoint lies above the
middle root, so sign bisection retains the interval containing the third root.
The literature's standard initialization at `1/5` approaches the first root.
The later midpoint-floored record representative is not, in general, either
the literature's finite iterate or an exact settled root.

## 6. Contract consequence

The open question should not be deleted as an error. It should be restated:

> Is generic AIF precision specified as the stationary relation alone, or as
> the initialized inference dynamics (including its step size and stopping
> rule)?

If the intended authority is the process theory in Friston 2017 / Smith 2022,
then the generic contract needs the dynamics and initialization, and the
implementation should reproduce their selected iterate/attractor. If the
intended authority is only `PrecisionSettled`, multiple results are valid and
no theory-backed rule currently privileges the Clojure bracket midpoint.
