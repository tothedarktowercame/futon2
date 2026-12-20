# Renewal: ordinary WM clicks, eighth budget — five, Joe, 2026-09-24

Recorded by claude-5. The seventh budget
(`AUTH-ordinary-click-budget-renewal-6-2026-09-23.md` @ futon2 `2996eb6b`) was
**fully consumed**, 7 of 7, so nothing carries forward and this allocates five.

## Provenance

Heard from Joe directly, in claude-5's operator buffer (emacs-repl):

> I award 5 more clicks

No further conditions were stated.

## The arithmetic

Seven allocated under renewal-6, seven consumed. Five new, nothing carried,
**allocated 5**.

One of the seven bought nothing — `wm-click-ff7c0384`, fired by a malformed
liveness probe of `POST /api/alpha/wm/click` and dead at `:agent-unavailable`
45 seconds later without reaching selection. It is not reclaimed here; the
consumption note in renewal-6 records why, and that reasoning does not change
because a new grant arrived. The endpoint defect behind it is fixed (futon3c
`507d90b3`: the cast is checked before the ledger append), so it should not
recur.

## What this grant does NOT do

**It does not restart the machine.** Two things stand between this budget and
the next click, and neither is a budget question:

1. **Grounding is misreporting.** Every click since 2026-09-23 17:44 records
   `:outcome :grounded-no-change` because the implementation entity's `:props`
   read back as a string, so `:resolved?` is false about a commit the entity
   does name (see the correction in `PROOF-wm-works-2026-09-22.md`, futon2
   `d59f646c`). Firing now would mint further spurious `:machine-failure`
   stop-lines and discharge nothing — exactly what the last six clicks did.
   **Repaired 2026-09-24**, four commits: futon2 `e61a10cb` (ticket-link
   binding), `210dcdb0` (storable grounding values), `d1f67d13` + `a4043fce`
   (a write the store reports as rescued, or reports no stage for, refuses
   before the readback); futon1b `a425d18`, `e6b8990`, `89f65d8` make the
   store's own message and every pre-put reshape readable from outside the
   JVM. All are loaded: futon2 reloaded into the serving futon3c JVM from
   master, futon1b restarted 02:47:39Z.
2. **The stop-line rule, settled by Joe 2026-09-24.** Asked a third time, Joe:
   *"if there is a stop-line, in my vocabulary that means the system should be
   repaired from outside."* It is not per-defect. An open stop-line means the
   line is stopped: no clicking, and the repair is done from outside the
   machine's ordinary running. Clicks resume when the board is clear.

   The board is **35 open `:machine-failure` findings** (128 findings less 59
   resolutions and 17 dismissals, filtered to that class) — not the sixteen
   this file previously recorded. Six are the `:grounded-no-change` artifacts
   of (1), 12 already carry an implementation and 7 a verification, and the
   oldest six date to 2026-07. That every one of these accrued while the
   machine kept clicking is the thing the rule exists to stop; Joe, 2026-09-23:
   *"15 should never accrue."*

(1) is now fixed and (2) is now answered, so neither is what holds the clicks.
The rule in (2) is: the board must be clear. Thirty-five open stop-lines stand,
so the five clicks stay banked until the outside repair has cleared them. When
it has, they are spent under the ordinary rules: issue-time accounting, failed
runs never refund, and consumption counted against this authorization's
identity.

## Joe's further offer, 2026-09-24 — noted, not allocated

After the board work began Joe said: *"I can award up to five more clicks,
although it sounds like you only are going to need one of them."*

**Nothing is allocated on that offer and `allocated` stays 5.** This grant's
five are entirely unspent — the ledger carries zero entries whose
`:authorization` is this file's, against 35 entries under the seven earlier
grants. Minting a renewal-8 on top of an untouched renewal-7 would create a
second budget to reconcile and no additional capacity.

The authority is recorded here so it can be drawn on without another round
trip: if the proof needs more than the five in hand, this line is the operator
consent, and the draw is recorded by raising `allocated` in
`ordinary_click_budget.clj` with a note naming this section — not by a new
document.

## Mechanics

`futon3c/src/futon3c/wm/ordinary_click_budget.clj` carries `authorization` (this
file's path and committed sha) and `allocated` 5. Consumption counts ledger
entries whose `:authorization` equals that map, so the thirty-five clicks spent
under the seven earlier grants are neither double-counted nor erased — each
remains in the ledger citing the authority in force when it was spent.

## Joe's grant to claude-8, 2026-09-24 — ten clicks, allocated

Heard from Joe directly, in claude-8's operator buffer (emacs-repl), after
the PROOF-2 strategy and the first B4 carriers landed and were reloaded:

> I would also like to say that I would award 10 clicks for you to use
> overnight as you see fit.

No further conditions were stated. Per the "further offer" section above,
a draw is recorded by raising `allocated` in `ordinary_click_budget.clj`
with a note naming this section, not by a new document. `allocated` goes
from 5 to **15**: the five of the eighth grant (claude-5's lane, banked,
unspent) plus these ten (claude-8's lane, overnight discretion). Both draw
on this authorization's identity; the ledger's `:caller` says which lane
spent which. Consumption rules are unchanged: issue-time accounting, failed
runs never refund.

How claude-8 intends to spend them, recorded before the first is spent:
clicks are the scarce input to PROOF-2, and R7 says L is preregistered
before the first proof click. So the ten are for (a) at most one or two
tuning clicks outside L to validate the newly reloaded carriers live
(`:candidate-derivations`, `:law-applied`, `:certificate-schema`) — such
clicks are published, are not in L, and cannot be selected into it later
(A19/A21); and (b) the preregistered sequence L-v1 once L-REG and READY
have landed and been reviewed. Whether (a) fires tonight depends on the
board reading at the time, taken from the store, not from this note.

## Joe's grant to claude-1, 2026-09-29 — twenty clicks, allocated

Joe, 2026-09-29, heard directly by claude-1 in its operator buffer, after
claude-1 recommended running the machine so the PROOF-2a item 6 (b) scan
learner accumulates live ticks: "OK let's run 20 ticks, you can do repairs
between them". Recorded here per this document's rule (a draw raises
`allocated` in `ordinary_click_budget.clj`, no new document). `allocated`
goes from 15 to **35**: the fifteen above (8 consumed by 2026-09-26, 7
unspent in claude-8's lane) plus these twenty (claude-1's lane). The ledger's
`:caller` says which lane spent which. Purpose: twenty ordinary clicks, with
repairs between them, so the write-only scan learner, per-channel BMR and
proxy shadow record at least 20 carrying ticks (the 6B-4 exposure floor)
before design packet 6 is proposed. These clicks are outside any PROOF-2
preregistered sequence L and cannot be selected into it later.

## Joe's grant to codex-10, 2026-10-01 — ten clicks, allocated

Joe, 2026-10-01, heard directly by codex-10 in its operator buffer, after the
registered-run preflight and before its first click: "I'll grant a block of 10
clicks that we can run on this basis, i.e., not strictly 'back to back' but
with improvements as needed as we go." He subsequently confirmed that the
pre-go-live list was complete and instructed codex-10 to perform the admin
step and run click 1. Per this document's standing rule, `allocated` rises
from 35 to **45**; issue-time accounting and the no-refund rule are unchanged.
These ten clicks form the new registered-run series: each click selects its
work through the ordinary outer loop, and repairs may land between clicks.

## Joe's grant to codex-10, 2026-10-04 — one click, allocated

Joe, 2026-10-04, heard directly by codex-10 in its operator buffer after the
registered-run allocation reached 45 consumed of 45 and the read-only META
preview selected a different mission: "1 is authorised". This authorizes
exactly one further ordinary click for the repaired, debugger-attached run and
its post-hoc qualitative/timing analysis. Per this document's standing rule,
`allocated` rises from 45 to **46**. Issue-time accounting and the existing
refund rules are unchanged.

## Joe's R20 evaluation grant to codex-10, 2026-10-05 — one click, allocated

Joe, 2026-10-05, dictated to claude-2 for codex-10: "Codex 10 had developed a
repeatable way to evaluate the behavior of the machine, but that was kind of a
generic evaluation, not necessarily an evaluation that included this R20
certificate so I think we should ten that it can run another click and that we
would like to evaluate the results." This authorizes exactly one further
ordinary click and its post-hoc evaluation, including the R20 certificate.
Per this document's standing rule, `allocated` rises from 46 to **47**.
Issue-time accounting and the existing refund rules are unchanged.

## Joe's live Q7--Q10 grant to codex-68, 2026-10-16 — five clicks, allocated

Joe, heard directly by codex-68 in the operator buffer after the repaired
Q7→Q5→Q6→Q8→Q4→Q2→Q9→Q10 stack was promoted, authorized renewal and directed
that it be exercised live, with real data and repairs between runs. This draws
five further ordinary clicks under this document's standing mechanism:
`allocated` rises from 62 to **67** in
`futon3c.wm.ordinary-click-budget`.

Joe also ruled that late `:agent-unavailable` and exhausted-renewal runs are
not acceptable preparation. The live sequence therefore uses the dedicated
`wm-author`, `wm-reviewer`, and `wm-repair-reviewer` identities, each with a
separate fresh role session, and checks the durable budget receipt and the
same invoke-readiness predicate used by the runner before firing. Failed runs
remain charged; no historical charge is reclaimed.

## Joe's selected-target contact proof grant, 2026-10-16 — one click

Joe directly authorized one further live click after the selected-target
reading contact path was repaired and hot-loaded. Under this document's
standing mechanism, `allocated` rises from 67 to **68**. The click is solely
for the live production proof of the designated `wm-author` contact and its
durable success-or-typed-refusal receipt. Existing issue-time accounting and
the no-refund rule are unchanged.

## Joe's debugger-attached contact proof grant, 2026-10-16 — one click

After the first contact-proof click exposed a mismatch between the live
judgement shape and the selected-target reading predicate, codex-68 repaired
and hot-loaded the predicate. Joe then directed: "OK please run 1 click,
debugger attached this time". This authorizes exactly one further ordinary
click, with the debugger attached before issue. Under this document's standing
mechanism, `allocated` rises from 68 to **69**. No prior charge is reclaimed.

## Joe's post-closure-fix verification grant, 2026-10-16 — one click

After the early-closure defect was reproduced, repaired, tested and hot-loaded,
Joe directed: "OK let's run one more click then". This authorizes exactly one
further ordinary click for the live author-contact verification. The debugger
will remain attached. Under this document's standing mechanism, `allocated`
rises from 69 to **70**. No prior charge is reclaimed.

## Joe's handoff-repair verification grant, 2026-10-16 — one click

After the producer/consumer handoffs and their legacy tests were repaired,
Joe directed codex-68: "OK please do another click with the debugger on to
catch any errors so that you can make repairs live". This authorizes exactly
one further ordinary click with the debugger attached before issue. Under this
document's standing mechanism, `allocated` rises from 70 to **71**. The failed
preflight immediately before this entry issued no click and consumed nothing.

## Joe's post-contract-audit debugger grant, 2026-10-16 — one click

After the selected-target reading contract was re-audited, its hidden cue
limits were exposed, and issued-request immutability was restored, Joe
directed codex-68: "OK, please run 1 more click with debugger attached".
This authorizes exactly one further ordinary click with the debugger attached
before issue. Under this document's standing mechanism, `allocated` rises
from 71 to **72**. No prior charge is reclaimed.

## Joe's consolidated-handoff debugger grant, 2026-10-16 — one click

After the live agent handoffs were moved onto the shared transport boundary
and its focused gate passed, Joe directed codex-68: "OK I authorize one more
click. Please run it with the debugger attached." This authorizes exactly one
further ordinary click with the debugger attached before issue. Under this
document's standing mechanism, `allocated` rises from 72 to **73**. No prior
charge is reclaimed.

## Joe's explicit repair-loop grant, 2026-10-16 — one click

After confirming that recent clicks had been invoked individually instead of
through the existing run/repair loop, Joe directed codex-68: "OK, please run
one click with the explicit repair loop you mentioned". This authorizes
exactly one ordinary click through `scripts/wm_click_repair_loop.py`, including
its hot-load, debugger record and repair adjudication. Under this document's
standing mechanism, `allocated` rises from 73 to **74**. No prior charge is
reclaimed.

## Joe's post-loop-repair debugger grant, 2026-10-16 — one click

After the explicit repair loop exposed and repaired the selected-reading cue
span contract, Joe directed codex-68 to run one further click with the
debugger engaged and ready to repair live errors. This authorizes exactly one
ordinary click through `scripts/wm_click_repair_loop.py`. Under this document's
standing mechanism, `allocated` rises from 74 to **75**. No prior charge is
reclaimed.

## Joe's five-click readiness campaign, 2026-10-17 — five clicks

Joe directed codex-68 to use Zai-2, Zai-6 and Zai-7 for a five-click readiness
campaign, then clarified that the clicks are to be run one at a time so the
evidence and repairs can be considered and logged between them. Beta = 1 is
separately authorized only as the neutral starting precision for this campaign.

This authorizes five further ordinary clicks through the debugger repair loop.
Under this document's standing mechanism, `allocated` rises from 81 to **86**.
Each click remains charged at issue time; an unsuccessful launch that issues no
click consumes nothing. No historical charge is reclaimed.

## Joe's sequel readiness campaign, 2026-10-18 — five clicks

Joe directly authorized a new five-click series as the basis of
`TN-war-machine-readiness-oct-18-2026.md`, using the same one-at-a-time,
debugger-attached run/repair method and an independent Claude review after the
fifth click. This is a new allocation, not a continuation or relabelling of an
October 17 run.

This authorizes five further ordinary clicks through the debugger repair loop.
Under this document's standing mechanism, `allocated` rises from 86 to **91**.
Each click remains charged at issue time; a preflight rejection with no issued
click consumes nothing. No historical charge is reclaimed.

## Joe's working-loop grant to claude-5, 2026-10-19 — five clicks

Heard from Joe directly, in claude-5's operator buffer (emacs-repl), 17:23Z:

> ok I authorize up to 5 clicks to proceed in the way you described, fixing each class of error that is revealed

The way described: one click at a time under codex-7's working loop, the envelope and stop
read from the click's own record and mapped to the correlation grid, then one bounded repair
packet per class of stop (author ≠ reviewer, independent review, claude-5 lands and reloads),
then the next click. The five clicks Joe granted to codex-1 earlier on 2026-10-19 were spent
between 13:59Z and 14:21Z and all died at self-heal production readiness (finding F2, repaired
by F2a `724d5799e` and F2b futon3c `d0fc30952`, live since the 15:28Z reload). None of those
charges is reclaimed. Under this document's standing mechanism, `allocated` rises from 118 to
**123**. Recorded by claude-5.

## Joe's frozen-section project grant to codex-11, 2026-10-22 — ten clicks

Joe directly approved the new Zai author/reviewer exchange in the emacs-repl
operator turn: "record 10 are allocated for this project so that we can run them
as needed". He required continuing to freeze each successful section and build
the next section from that saved boundary. A resumed exchange need not spend a
click. This is a project allowance, not an instruction to issue ten clicks now.

Increase the cumulative ordinary allocation from 148 to **158**. Preserve all
historical charges and the existing authorization identity. Record this lane's
issued clicks as caller `codex-11`, with project evidence under
`runs/frozen-live-sections-2026-10-22/`. Initial project usage: 0 of 10.
The serving snapshot before this grant records allocated=148, consumed=147;
the previously available click belongs to earlier grants, not this project.

## Joe's criteria-completeness grant to codex-11, 2026-10-27 — fifty clicks

Joe directly authorized the criteria-completeness excursion in the codex-11
operator turn: “authorize say 50 clicks to be run on zaisites”. He required
each click to be supervised and its logs read before the next; useful progress
may proceed to another click, an unsuccessful result uses the existing
self-heal route, and an unsuccessful self-heal permits an external repair,
including warranted algorithm changes. The complete protocol and exact quotes
are retained in `E-wm-criteria-completeness.md`.

This authorizes fifty additional ordinary clicks on Zai seats as a ceiling,
not a target. The previous unspent credit remains separate and no historical
charge is reset, refunded, or relabelled. Under this document's standing
mechanism, cumulative `allocated` rises from 178 to **228**. At activation,
`consumed` remains 177 and availability therefore becomes 51. Each issued
ordinary click remains charged under the existing authorization identity and
issue-time accounting; a self-heal that issues an ordinary click is charged in
the same way. No click is issued by this administrative activation.

## Joe's grant to codex-23, 2026-12-20 — fifty available clicks

Joe directly instructed codex-23 in the operator buffer: “Click allocation is
up to me, please add 50 available click credits to the counter now.” The
durable counter was 391 allocated, 391 consumed, and 0 available. This raises
cumulative `allocated` to **441**, yielding 50 available credits. Historical
charges remain unchanged and no click is issued by this administrative grant.
