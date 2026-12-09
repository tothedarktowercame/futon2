# E-is-F-typically-supplied: on real clicks, how often does a want cascade get its F?

Opened 2026-12-09 06:28Z by claude-27 at Joe's request. A follow-up to look at when clicks run. Nothing
Listed as follow-on F1 in `E-final-plop-before-next-click.md` (section: After "the machine works"), at Joe's request 2026-12-09.

here is scheduled before then.

## Joe's point (2026-12-09)

> I question whether we should build a system with holes like this in it, but this is a crucial follow
> up item to look at when we run clicks

Said in reply to my note on R8 piece 3: a reader answer of "not testable" leaves a cascade's list of
observed steps incomplete, so that cascade's F is not supplied.

## The question

Of the want cascades that have been chosen before, on what share of clicks does the click compute F
for them? If the share is small, the rule that chooses (R8, R14, R6) is built but mostly reports an
absence, and precision is mostly absent with it.

## Every way F can be not supplied, as built or specified on 2026-12-09

Each of these stops F for one cascade. They are refusals with a reason, not values.

| # | cause | where | status |
|---|---|---|---|
| 1 | census not configured, or its cache cold, on the serving process | `full-loop-runner/want-f-statuses` | on main; pre-click list has the two items that remove it |
| 2 | census incomplete: an unreadable record, or a valid choice with no policy key | `want-selection-census/assemble` | on main |
| 3 | the cascade has no policy key | `want-selection-census/policy-key` | on main |
| 4 | a past click's record has no `:scored-from` (written before `7bf839cfc`) | piece 3, specified | all 640 old records; they hold 0 valid want choices, so this bites only if old-format records are chosen later |
| 5 | a past click has no click-test file (the test never ran) | piece 3, specified | today no click test has run on a real click; reader seat and store variable are unset |
| 6 | the click-test file is not in state answered (no reply, not asked, record refused) | piece 3, specified | |
| 7 | the reader answered "not testable" for an occurrence | piece 3, specified | the case Joe's remark is about |
| 8 | the reader gave no entry for an occurrence, or the entry was dropped by the reply check | piece 3, specified | |
| 9 | the reader's error rates are not measured | Lean `checkStep` (`unmeasured`), piece 4 | no rates are measured for the want test today, so today this alone stops every F |
| 10 | a valid choice whose click failed at construction: history with no observation | piece 3 | falls under 5 |
| 11 | a tied click: tested, but not a valid choice, so not in the census | `want-click-trial/test-inputs` | its verdicts change the counts and never become steps |

One "not testable" on one occurrence on one past click (cause 7) withholds F for that cascade from then
on, because the list is complete only when every occurrence of every past click has a verdict. The same
holds for causes 4 to 8. That is the hole.

## What to measure when clicks run

From the run records and click-test files, with no new instrument beyond what pieces 2 to 5 write:

1. Per click: the count of scored cascades by F status (never chosen and certified; F supplied; not
   supplied, by cause number above). The record's `:f-census` already has four of these counts.
2. Per click test: the count of occurrences by outcome (stood, refuted, not testable, dropped, absent).
3. Over a run of clicks: the share of cascades with history that have F, and how that share moves as
   history grows. The concern is that it only falls: each new click adds occurrences, and any one
   without a verdict ends the cascade's F.
4. How often precision is computed, since it needs every scored cascade's F status settled.

## Options if F is rarely supplied (not chosen; each needs a passage before it goes in the Lean)

- (a) Sum F over the observed steps only and record the unobserved ones beside it. Needs a statement of
  what a policy's F is when part of its past was not observed. The existing Lean `prefixF` has no such
  case; Friston 2017 computes F over outcomes actually seen, which may support this. Not located.
- (b) Treat "not testable" as a third outcome with its own likelihood under the reader model, so it is
  an observation and not a missing one. Changes `WantStep` from two outcomes to three.
- (c) Narrow what makes a list incomplete: a missing test file or an unanswered test still stops F; a
  "not testable" answer does not. This is (a) restricted to cause 7.
- (d) Leave it, and report the share on the page as a measured fact about the machine.

My reading, not a decision: (b) is the one that does not lose information, since the reader did answer.
It should be compared with (a) against the measured counts.

## Not known

- How often readers answer "not testable": no click test has run on a real click.
- Whether old-format records will ever be valid want choices (cause 4).
- Whether cause 11 matters: how often clicks tie.
