#!/usr/bin/env python3
"""worked_example.py CASCADES.json CASCADE-ID OUT.html — one real want cascade worked through
by hand: counts, the 1/4 of novelty, the chance of acceptance, the score, and a horizon.
Exact arithmetic (fractions); the page states which readings are ruled and which are open."""
import html, itertools, json, math, sys
from fractions import Fraction as F

src, cid, out = sys.argv[1:4]
data = json.load(open(src))
C_FOCUSED, C_STOP = F(55, 100), F(5, 100)

def pats(c):
    seen = []
    for n in c["nodes"]:
        if n["pattern"] not in seen: seen.append(n["pattern"])
    return seen
def rows_of(c): return {r["row"]: {n["pattern"] for n in c["nodes"] if n["row"] == r["row"]} for r in c["rows"]}
def accept(c, tested, theta=F(1, 2)):
    """Chance every row has a tested regularity that stands."""
    tested = list(tested); rows = rows_of(c); q = F(0)
    for bits in itertools.product([0, 1], repeat=len(tested)):
        standing = {p for p, b in zip(tested, bits) if b}
        if all(ps & standing for ps in rows.values()):
            q += theta ** sum(bits) * (1 - theta) ** (len(bits) - sum(bits))
    return q
def chance(q): return q * C_FOCUSED + (1 - q) * C_STOP
def want(q): return -math.log(float(chance(q)))
def nov(n): return F(n, 4)
def fr(x): return "%d/%d" % (x.numerator, x.denominator) if x.denominator != 1 else str(x.numerator)
e = html.escape
c = next(x for x in data["cascades"] if x["id"] == cid)
P = pats(c); letter = {p: "ABCDEFGH"[i] for i, p in enumerate(P)}
rows = rows_of(c)

def table(head, body):
    return "<table><tr>%s</tr>%s</table>" % ("".join("<th>%s</th>" % h for h in head),
        "".join("<tr>%s</tr>" % "".join("<td>%s</td>" % x for x in r) for r in body))

reg_rows = []
for p in P:
    ns = [n for n in c["nodes"] if n["pattern"] == p]
    reg_rows.append(["<b>%s</b>" % letter[p], "<code>%s</code>" % e(p), ", ".join(str(n["row"]) for n in ns),
                     "<br>".join("row %d: %s, judged %s" % (n["row"], e(n["relation"].replace("-", " ")), e(n["judgement"])) for n in ns),
                     e(ns[0]["test"])])
q_any = 1 - F(1, 2) ** len(c["nodes"]); q_row = accept(c, P)
def G(q, n): return want(q) - float(nov(n))
recorded = P
def shared_first(x):
    """Regularities serving the most rows first, then one more per row, then the rest."""
    px = pats(x); rx = rows_of(x)
    order = sorted([p for p in px if sum(p in ps for ps in rx.values()) > 1],
                   key=lambda p: -sum(p in ps for ps in rx.values()))
    for r in x["rows"]:
        for n in x["nodes"]:
            if n["row"] == r["row"] and n["pattern"] not in order: order.append(n["pattern"]); break
    return order + [p for p in px if p not in order]
by_row = shared_first(c)
def horizon_rows(order):
    return [[H, " ".join(letter[p] for p in order[:H]), fr(accept(c, order[:H])), "%.3f" % float(chance(accept(c, order[:H]))),
             "%.3f" % want(accept(c, order[:H])), fr(nov(min(H, len(order)))), "%.3f" % G(accept(c, order[:H]), min(H, len(order)))]
            for H in range(1, len(order) + 1)]
others = []
for x in data["cascades"]:
    px = shared_first(x); cells = [e(x["id"].split("#")[-1]), len(x["rows"]), len(px)]
    for H in (1, 2, 3, len(px)):
        h = min(H, len(px)); cells.append("%.3f" % G(accept(x, px[:h]), h))
    others.append(cells)
no_shared = want(F(0)) - 0.25

page = """<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>One cascade, worked through</title>
<style>body{font:16px/1.5 Georgia,serif;max-width:54rem;margin:2rem auto;padding:0 1rem;color:#222}
h1{font-size:1.6rem}h2{font-size:1.2rem;margin-top:2rem;border-bottom:1px solid #ccc}
table{border-collapse:collapse;margin:.8rem 0;font-size:.9rem}td,th{border:1px solid #bbb;padding:.3rem .5rem;vertical-align:top;text-align:left}
th{background:#f0f0f0}code{font-size:.85em}.open{background:#fff6dd;border-left:4px solid #d9a400;padding:.5rem .8rem}
.calc{background:#f6f6f6;padding:.5rem .8rem;font-family:monospace;font-size:.85rem;white-space:pre-wrap}</style>
<h1>One cascade, worked through</h1>
<p>A real cascade from the run over 171 missions: <code>%(cid)s</code>, read on %(asof)s. It serves two open rows of the mission
<code>%(mission)s</code> with four regularities from the pattern library, one of which was recruited for both rows.
Every number below is computed from this cascade by the generator beside the run; lower scores are better.</p>

<h2>1. The rows and the regularities</h2>
%(rows)s
%(regs)s
<p>A regularity is recruited for a row either because it explains why the row is still open or because it says why the row should
close. The last column is the test the reader wrote for it: what would be seen if the regularity were not in effect.</p>

<h2>2. What is believed about one regularity</h2>
<p>For each regularity the machine keeps two counts: tests in which it stood, plus one, and tests in which it was refuted, plus one.
None of these four has been tested, so each is at <b>[1, 1]</b>. The chance it stands at its next test is the first count over the
total: 1/2.</p>

<h2>3. Where the 1/4 comes from</h2>
<p>The score gives credit for what a test would teach. For a regularity with counts [a, b] that credit is 1 / (2 (a + b)). It depends
only on how many tests there have been, not on how they came out.</p>
%(novt)s
<p>So 1/4 is not a fixed worth of a regularity. It is the worth of the <em>first</em> test of one that has never been tested, and
it shrinks with each test. Every regularity in the 171-mission run is untested, which is why each one contributes exactly 1/4 there.
The unit is the same as the want term below (natural-log units): 1/4 is what the score would gain if the chance of acceptance
rose by a factor of about 1.28.</p>

<h2>4. The chance the cascade is accepted</h2>
<p><b>Reading in the shared scorer: any one stands.</b> The five recruitments are five chances, and one success is enough.</p>
<div class="calc">1 - (1/2)^5 = %(qany)s</div>
<p><b>Reading ruled on 2026-12-04: every row is served.</b> A row is served when any one of its regularities stands, and a regularity
recruited for two rows stands or fails once for both.</p>
<div class="calc">%(work)s</div>
<p>The chance is then turned into the chance of a preferred ending: 0.55 if accepted, 0.05 if not. The want term is minus the
logarithm of that.</p>
%(cmp)s
<p>Under "any one stands" a sixth recruitment would raise the chance again. Under "every row is served" a third row with its own
regularities would lower it.</p>

<h2>5. A horizon: only so many tests can be run</h2>
<p>Both readings above assume all four regularities are tested at once. If one step is one test, and the comparison looks
<i>H</i> steps ahead, only <i>H</i> of them can be tested. Novelty is then at most <i>H</i>/4, and a row none of whose regularities
is among those tested cannot be served.</p>
<p>Tests taken in the order recorded (%(ord1)s):</p>
%(h1)s
<p>Tests taken with the regularity that serves both rows first, then one more for each row (%(ord2)s):</p>
%(h2)s
<p>With <i>H</i> = 1 this cascade can be accepted only if the one test is of %(shared)s, which serves both rows. Testing any other
regularity first leaves one row unserved: the chance of acceptance is 0, the want term %(w0).3f and the score %(g0).3f. Two rows
with no regularity in common would be in that position whatever was tested. That is the sense in which a cascade serving more rows
than the horizon is too big.</p>

<h2>6. The mission's six cascades side by side</h2>
<p>Every row served, tests in the second order above, at three horizons and with no limit:</p>
%(others)s
<p>At <i>H</i> = 1 and in this order all six tie: each tests one regularity, and in the two-row cascades that one serves both rows.
At <i>H</i> = 2 the one-row cascades score better: a second test completes all they hold, while the two-row cascades have
spent it without raising their chance. From <i>H</i> = 3 the two-row cascades score better.</p>

<h2>7. What is not decided</h2>
<div class="open"><ul>
<li><b>The order of tests inside the horizon.</b> The two tables in section 5 differ at <i>H</i> = 1 and <i>H</i> = 3. Nothing in the
record says which regularity is tested first, and the score depends on it.</li>
<li><b>One test per step.</b> This is what makes the horizon bite. It has been proposed, not ruled.</li>
<li><b>The starting counts.</b> [1, 1] for every regularity, whether the reader judged it strong or moderate. Two readers given the
same row agree on that judgement for about three recruits in four of those they both make.</li>
<li><b>What can lower a count.</b> Tests read the repository, and in a pilot of 357 observations 4 were evidence against a
regularity. A record of a regularity being applied, and of the row then closing, is being built.</li>
<li><b>What the rows are for.</b> Every cascade is treated as serving the focus of the work. Weighting by what a row serves is
not in these numbers.</li></ul></div>
<p style="font-size:.8rem;color:#666">Source record: recruitment manifest <code>%(manifest)s</code>. Generator:
<code>futon2/holes/labs/E-interpret-at-the-click/general-run/worked_example.py</code>.</p></html>"""

S = [p for p in P if sum(p in ps for ps in rows.values()) > 1]
work = []
if S and len(rows) == 2:
    (r1, p1), (r2, p2) = rows.items(); s = S[0]; a = sorted(letter[p] for p in p1 - {s}); b = sorted(letter[p] for p in p2 - {s})
    qa, qb = 1 - F(1, 2) ** len(a), 1 - F(1, 2) ** len(b)
    work = ["accepted when %s stands, or when %s fails and (%s) and (%s) stand" % (letter[s], letter[s], " or ".join(a), " or ".join(b)),
            "= 1/2 + 1/2 x %s x %s = %s" % (fr(qa), fr(qb), fr(q_row))]
    assert F(1, 2) + F(1, 2) * qa * qb == q_row
else: work = ["by enumeration over which regularities stand: %s" % fr(q_row)]
open(out, "w").write(page % dict(
    cid=e(cid), asof=e(data["as-of"][:10]), mission=e(data["mission"]), manifest=e(data["manifest"][:16]),
    rows=table(["row", "text"], [[r["row"], e(r["text"].replace("- [ ] ", "").replace("**", ""))] for r in c["rows"]]),
    regs=table(["", "regularity", "rows", "recruited as", "its test"], reg_rows),
    novt=table(["tests so far", "counts add to", "credit for one more test"],
               [[n, n + 2, fr(F(1, 2 * (n + 2)))] for n in (0, 1, 2, 5, 10, 50)]),
    qany=fr(q_any), work=e("\n".join(work)),
    cmp=table(["reading", "chance accepted", "chance of a preferred ending", "want term", "novelty", "score"],
              [["any one stands", fr(q_any), "%.3f" % float(chance(q_any)), "%.3f" % want(q_any), "5 x 1/4 = " + fr(nov(5)), "%.3f" % G(q_any, 5)],
               ["every row is served", fr(q_row), "%.3f" % float(chance(q_row)), "%.3f" % want(q_row), "4 x 1/4 = " + fr(nov(4)), "%.3f" % G(q_row, 4)]]),
    ord1=" ".join(letter[p] for p in recorded), ord2=" ".join(letter[p] for p in by_row),
    h1=table(["H", "tested", "chance accepted", "preferred ending", "want term", "novelty", "score"], horizon_rows(recorded)),
    h2=table(["H", "tested", "chance accepted", "preferred ending", "want term", "novelty", "score"], horizon_rows(by_row)),
    shared=("regularity " + letter[S[0]]) if S else "one regularity", w0=want(F(0)), g0=no_shared,
    others=table(["rows", "number of rows", "regularities", "H = 1", "H = 2", "H = 3", "no limit"], others)))
print(out, fr(q_any), fr(q_row), "%.4f" % G(q_row, 4))
