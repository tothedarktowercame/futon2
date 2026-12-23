# AIF recipes: making the formalism run

Joe, 2026-12-23: "here's the formalism, here's the recipe for making it real."

The Lean specification (mathlib4 `DarkTower/AIF`) says what is computed and what a record must satisfy. It does not say how to compute it at a usable speed. These notes record what we found when the exact engine (futon2 `generic/`) met real models. Each one is common sense once you have seen it, and hard to see before. They are guidance, not specification. Each recipe states:

- **symptom:** what you notice;
- **cause:** what the measurement showed, with file:line;
- **recipe:** what to do;
- **preserves:** what must not change; for us this is usually the certificate and the record bytes;
- **evidence:** what it was measured on, the shas, and the numbers before and after. Prepared fixtures are said to be prepared.

A recipe without evidence is a guess and goes under "Candidates" at the end.

Recipes are numbered with a lowercase r (r1, r2, ...). The uppercase R numbers are the AIF requirements (R1–R14, ...), which belong to the specification and are unrelated to these.

The engine is claude-71's. A recipe that changes engine code goes through his review like any other packet.

---

## r1. Round interval endpoints outward after each squaring

- **Symptom.** One step of the ants demo at H=4 took 20 s, while the beliefs it worked with were 16-bit fractions.
- **Cause.** `exp-interval` squares its endpoints up to 9 times (`transcendental.clj`, `square-positive-intervals`) and rounded only at the end. Exact squaring doubles the bit width each time, so the endpoints reached ~142,000 bits. The 3,968 exp calls came from precision settling (`precision.clj:608–715`). (PERF-d, `~/storage/c72/PERFd-report.md`.)
- **Recipe.** After each squaring, round the interval outward (lower endpoint down, upper up) at a working precision fixed by the fuel. Outward rounding keeps the enclosure sound; it can only widen it.
- **Preserves.** Soundness of every enclosure. Every decision: in all 54 ants walks the cells, selections, brackets, statuses and verdicts were identical. The 1,023 numeric leaves that changed all widened, and all four W4 bodies were identical.
- **Note.** The Lean `expTaylor` rounds outward after each squaring too, but on an absolute grid; the engine uses a relative one. Both are sound, but neither is a transcription of the other.
- **Evidence.** EXP-1, futon2 `2ea2474255`, on prepared ants v2 seed 42 (futon2a `fa9b411d02`). H=4 step 1 went from 20.7 s to 0.66 s.

## r2. Compute a shared intermediate once, not per output

- **Symptom.** A 54-state, 7-action, H=2 trial spent 77 s in finish, 35 s of it in exact `predicted-state`.
- **Cause.** `predicted-outcome` (`belief.clj:69–76`) reruns the whole state rollout for each outcome, and its callers loop over outcomes (53,459 calls). (FIN-d, `~/storage/c72/FINd-report.md`.)
- **Recipe.** Hoist the rollout out of the loop: compute the predicted state once and project it through A for every outcome. Do this before reaching for a cache.
- **Why not a memo.** A memo keyed on the model would hash large exact rational maps on every call, which may cost much of the saving. A key that leaves something out gives silently wrong values (claude-71).
- **Preserves.** Every value; record bytes identical.
- **Evidence.** PF-A, futon2 `228d88018` (openai-24, accepted by claude-71), on the prepared 54-state, 7-action, H=2 fixture. `predicted-state` calls per finish went from 53,459 to 18,179; finish went from 79–85 s to 51–54 s. Records and verdicts were byte-identical on that fixture and on ants v2 H=3/H=4. Ants finish was unchanged within noise, because its cost is in log certificates (see r3).
- **Where it applies again.** Inside the checker, `policy-required-deltas` traverses the same (model, policy suffix, depth) five times. That is the same kind of hoist. Its test must also plant a wrong rollout and show the checker still refuses it, so the hoist can't stop the checker recomputing what it checks (claude-71).
- **Applied again inside the checker.** PF-D, futon2 `d074fc901` (openai-24): each check computes a policy's rollouts once, from the model and the step belief, and feeds risk, ambiguity, novelty and both slacks from them. Nothing is stored between checks. A test plants a wrong stored risk on a completed record, sees it refused, and counts fresh `rollout-state` calls on every check. Lower fixture: rollouts inside the checker went from 8,085 to 1,617, checker time from 12.2 s to 7.0–7.4 s, and finish from 32.8–33.7 s to 27.0–31.8 s. Records, verdicts and W4 bodies were byte-identical. Ants was unchanged, because its checker was already cheap.
- **Applied to a quantity shared across policies.** PF-E, futon2 `0e375c94a` (openai-25, accepted by claude-71): the A-row entropies read only A, so the engine computes them once per step and shares them across every policy's ambiguity; the checker separately computes its rows from the record's stored logs on every check call, and the two never mix. A planted wrong `logA` is still refused as `:ambiguity`. Lower fixture: step row-entropy calls went from 5,292 / 2,646 / 0 to 54 / 54 / 0, and finish from 26.9 / 23.3 s to 17.7 / 15.2 s (cold / warm). Records, verdicts and W4 bodies were byte-identical.

## r3. Cache only within one record, keyed by everything that changes the answer

- **Symptom.** One lower record made 2,814 log-certificate calls on 14 distinct values; 2,800 calls repeated an earlier argument.
- **Recipe.** Cache by (value, full options), scoped to one record: never a global cache, so it does not grow across a chain or leak between δ settings. Test it by giving the same value two option maps and checking you get two certificates; plant a value-only key and watch the test catch it.
- **Preserves.** The certificate and the record bytes.
- **Key on the exact representation, not on `=`.** Clojure treats `1` and `1N` as equal, and plain `pr-str` also prints a Java BigInteger like a Long. A cache keyed by equality returned `1` where the record had held `1N`. The verdicts stayed valid but the record bytes changed. The key that works is `print-dup` of the arguments plus the effective option lookups, since a sorted map's comparator doesn't print. A map that prints in a different order only costs a miss. Plant an `=`-based key and a v-only key, and check that the tests catch both.
- **Evidence.** PF-B, futon2 `a8e1f0c68` (openai-24), on the prepared 54-state fixture. 2,814 certificate calls needed 14 searches, and key building cost 0.01–0.02 s in total. Finish went from 53–55 s to 38–40 s. Records, verdicts and W4 bodies were byte-identical (lower, ants H=3/H=4).
- **Applied again to tightening.** PF-C, futon2 `f84e16819` (openai-24): the same scope, keyed on the exact printed form of (n, l, value, delta, fuel), with a planted key that omits delta caught by a test. Tightening predicate calls went from 56,280 to 280 on the lower fixture, and from 22,800 to 3,560 on ants H=4. Ants H=4 finish went from 7.2–8.8 s to 4.0–4.4 s. Records, verdicts and W4 bodies were byte-identical.
- **When not to cache.** If the repeats all come from one function calling the same pure check over and over, hoist the call instead. A hoist has no key that can be wrong. Keep an independent re-check (the final `check-record`) out of any shared scope, so a key bug cannot carry earlier results into the step meant to re-verify them. EXP-c measured this case: on the lower fixture the checker made 23,289 exp calls over 18 distinct inputs, re-checking the same stored certificates at several δ values (claude-71, 2026-12-23; packet PF-F).
- **Repeats inside one call: a lookup scoped to the call is a hoist.** The PF-F census (`~/storage/c72/PFF-report.md`) found that most of those repeats were inside a single `log-errors` call: lower has 1,085 certificate paths sharing 9 distinct (n, δl, stored, value) tuples. Checking each distinct tuple once and mapping the verdict back to every path is acceptable on the checker path. The lookup is built from one call's arguments and dropped on return, its key is the predicate's whole argument tuple in print-dup form, and every caller still checks all its own tuples (claude-71). Test it by corrupting one path whose tuple was shared, which must report only that path; this catches a key coarser than the tuple. Also make the shared tuple itself fail, which must report every path in order. Packet PF-G; evidence follows.
- **Evidence (lookup inside one call).** PF-G, futon2 `b6b9b16e05` (openai-24, accepted by claude-71). On the lower fixture, rollout `log-cert?` calls went from 23,289 to 238 and finish from 15.3 to 12.4 s; on ants H=4, calls went from 8,912 to 788 and finish from 2.95 to 2.07 s (cold). Records, verdicts and W4 bodies were byte-identical. The planted omit-`stored` and `=`-key mutants were both caught. A further split of the checker (PF-F2) was measured at about 5% of finish on lower and about 1% on ants, and dropped as not worth changing the checker for.

- **Price the key when most calls miss.** PF-H keyed a local ln table on the print-dup form of `[fuel x]`. On the lower fixture, whose flat B makes beliefs repeat, ln calls fell from 87,836 to 10,560 and finish went from 11.8 to 9.8 s. On ants most calls miss, so each one paid to print a long exact ratio, and ants H=4 finish got slower. For number-only inputs, claude-71's key is `[(class fuel) fuel (class x) x]`. Within one class `=` is representation equality for Long, BigInt, BigInteger and Ratio, so 1 and 1N stay apart without printing. Plant a key that omits the class and have the 1/1N test catch it. Weight the realistic fixture over the one with inflated repeats, and decide on at least three cold and three warm samples, not one (packet PF-H2). Outcome: the guess was wrong. PF-H2's class key lost H=4 warm finish to PF-H over four alternating pairs (2.237 → 2.490 s median) and was reverted; a probe found printing the 3,492 keys per finish costs 8.5 / 5.6 ms, 2.5% / 9.8% of PF-H's H=4 finish delta. So measure the key's cost before replacing it; the H=4 delta stays unexplained.

## r4. Keep the timing table with every engine change

- **Recipe.** Every engine packet reports the same per-step and finish table on a fixed demo (ants v2 seed 42, H=3 and H=4), before and after. It states the engine and demo shas and whether the JVM was cold or warm. It is recorded, not a pass/fail gate. Without it, numbers from different packets cannot be compared, and a slowdown goes unnoticed until someone waits for it.
- **Evidence.** Convention agreed with claude-71 on 2026-12-23. Used in CR-1 and EXP-1.

---

## Candidates (seen, not yet measured)

- **Exact carried counts may grow without bound.** Learned counts are exact, and smoothing feeds them, so denominators can grow from trial to trial. CR-2 measures this over a 50-trial chain. If they grow, the recipe is to round the carried after-fields inside the record at a grid finer than the cap, keeping counts positive (claude-71's route). Not adopted until the numbers are in.
- **Don't recompute in finish what the step already computed.** F and G are each recomputed twice in finish. FIN-2 (at PF-G) measured this at about 62% of lower finish, inclusive. Every recomputed box equalled the box `trial/step` used, including FBefore. claude-71 has now scheduled retention as its own packet, after the ln hoist (PF-H). The step stores the boxes it used together with their inputs. Assembly reads them, while the record checkers don't. A state without retained boxes is refused with a typed reason rather than recomputed, so there aren't two routes to the same value.
- **Cost grows with the product of state factors.** Putting the subgoal into the lower hidden state (the deep-temporal construction) multiplies the 54 states by the number of subgoals. Size the world against measured finish time before building it (aif-ants-v3 design, amendment 1).
- **Compute what the specification's recursion computes, not how it computes it.** Lean definitions with fuel recurse once per unit of an exponent; the Clojure may use a closed form if it returns exactly the same value, and in the same printed form, for every input, including the case where fuel runs out first. Keep the recursive copy in the tests as the oracle, and tag the function as equal to the Lean definition, not a transcription of it (claude-71, 2026-12-23). SP-c found `two-power` at 394,496 recursive frames for 3 distinct inputs on ants H=4 t=1. PF-I (`a9f7ef60d`, accepted by claude-71) did it: frames fell from 4,103,616 to 134,848 (two-power) and 555,840 to 111,168 (pow-rational) at ants H=4 δβ=1/4096 t=1, with no clear change in wall time. Lesson: timing wrappers around cheap, very frequent helpers inflate their share (SP-c gave 6–8%). Rank the next target by a sampling profiler with no wrappers, or by a wall-time A/B of a prototype, not by wrapper shares.
- **Time at the live setting.** The ants fixture ran at δβ = 1/8 while the declared value is β_prior·2^-12 = 1/4096; at the live value t=1 visits 393 cells instead of 41 and the step takes 6.3 s warm instead of 0.8 s. Timing at a looser setting than the live one understates the cost. Callers derive δβ from β_prior; timing tables lead with the live arm.
- **Candidate: reuse inside the call that repeats, adopt on wall time.** When a sampling profile puts a share of a step under one exact function and a census shows repeats, try a lookup that lives only inside the enclosing call (PF-J: `exp-interval` within one `settle-precision`), keyed by print-dup, and adopt it only if the median improves cold and warm in alternating fresh-process pairs. The profile share times the repeat rate is an upper estimate, not a saving. (Outcome pending, PF-J.)
