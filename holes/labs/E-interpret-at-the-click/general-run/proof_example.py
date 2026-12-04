#!/usr/bin/env python3
"""proof_example.py WORKDIR TARGET TARGET-FILE OUT.html — a proof read as a target by two
readers: which library patterns each recruited for each obligation, and the patterns each
drafted where the library was thin. Reads raw1.txt (statements) and raw2.txt / raw2b.txt
(judgements) from WORKDIR/TARGET."""
import html, json, re, sys
work, target, tfile, out = sys.argv[1:5]
e = html.escape
def obj(name):
    t = open(f"{work}/{target}/{name}").read()
    return json.loads(t[t.index("{"):t.rindex("}") + 1])
lines = open(tfile).read().split("\n")
rows = [(i + 1, l[6:]) for i, l in enumerate(lines) if l.startswith("- [ ] ")]
label = {n: re.match(r"(O\d+)\.", t).group(1) for n, t in rows}
A, B = obj("raw2.txt"), obj("raw2b.txt")
S = {w["row"]: w for w in obj("raw1.txt")["wants"]}
def by_row(d): return {w["row"]: w for w in d["wants"]}
a, b = by_row(A), by_row(B)
def draft(w):
    d = (w or {}).get("drafted")
    if not (isinstance(d, dict) and d.get("id") and d.get("text")): return None
    t = d["text"]; g = lambda k: (re.search(r"(?m)^[+!] %s: (.*)$" % k, t) or [None, ""])[1]
    return {"id": d["id"], "title": (re.search(r"(?m)^@title (.*)$", t) or [None, d["id"]])[1],
            "conclusion": g("conclusion"), "if": g("IF"), "however": g("HOWEVER"), "then": g("THEN"), "because": g("BECAUSE")}
def recs(w): return {r["pattern"]: r for r in (w or {}).get("recruited", [])}
def fam(p): return p.split("/")[0]
def table(head, body):
    return "<table><tr>%s</tr>%s</table>" % ("".join("<th>%s</th>" % h for h in head),
        "".join("<tr>%s</tr>" % "".join("<td>%s</td>" % x for x in r) for r in body))
main = []; both_n = either_n = 0; fams = {}
for n, text in rows:
    ra, rb = recs(a.get(n)), recs(b.get(n)); cell = []
    for p in sorted(set(ra) | set(rb)):
        who = "both readers" if p in ra and p in rb else "first reader" if p in ra else "second reader"
        either_n += 1; both_n += p in ra and p in rb; fams[fam(p)] = fams.get(fam(p), 0) + 1
        cell.append("<code>%s</code> <span class='%s'>%s</span>" % (e(p), "both" if who == "both readers" else "one", who))
    da, db = draft(a.get(n)), draft(b.get(n))
    dcell = "<br>".join("<i>%s</i> (%s reader)" % (e(d["title"]), w) for d, w in ((da, "first"), (db, "second")) if d)
    main.append(["<b>%s</b>" % label[n], e(re.sub(r"^O\d+\. ", "", text)), "<br>".join(cell) or "none", dcell or "none: the library was judged enough"])
pairs = [(label[n], draft(a.get(n)), draft(b.get(n))) for n, _ in rows if draft(a.get(n)) and draft(b.get(n))]
singles = [(label[n], d) for n, _ in rows for d in (draft(a.get(n)), draft(b.get(n))) if d]
shared = {}
for n, _ in rows:
    for p in set(recs(a.get(n))) | set(recs(b.get(n))): shared.setdefault(p, []).append(label[n])
shared = {p: r for p, r in shared.items() if len(r) > 1}
def card(lab, d):
    return ("<div class='card'><b>%s. %s</b><br><code>%s</code><p>%s</p><p><b>If</b> %s<br><b>However</b> %s<br>"
            "<b>Then</b> %s<br><b>Because</b> %s</p></div>") % tuple(e(x) for x in (lab, d["title"], d["id"], d["conclusion"], d["if"], d["however"], d["then"], d["because"]))
themes = table(["", "what the first reader said stands in the way, stated generally"],
               [["<b>%s</b>" % label[n], e(S[n]["why-open"]["general"])] for n, _ in rows if n in S and "why-open" in S[n]])
page = """<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>A proof read for its patterns</title>
<style>body{font:16px/1.5 Georgia,serif;max-width:56rem;margin:2rem auto;padding:0 1rem;color:#222}
h1{font-size:1.6rem}h2{font-size:1.2rem;margin-top:2rem;border-bottom:1px solid #ccc}
table{border-collapse:collapse;margin:.8rem 0;font-size:.88rem}td,th{border:1px solid #bbb;padding:.3rem .5rem;vertical-align:top;text-align:left}
th{background:#f0f0f0}code{font-size:.85em}.both{color:#0a6b2a;font-size:.8em}.one{color:#777;font-size:.8em}
.card{border:1px solid #bbb;border-left:4px solid #557;padding:.5rem .8rem;margin:.6rem 0;font-size:.92rem}
.pair{display:grid;grid-template-columns:1fr 1fr;gap:.8rem}.open{background:#fff6dd;border-left:4px solid #d9a400;padding:.5rem .8rem}</style>
<h1>A proof read for its patterns</h1>
<p>Problem a97J06 asks for the integral of cos(tx)/(x&sup2;+4) over x from 0 to infinity, for every real t. The answer is
(&pi;/4)&thinsp;e<sup>&minus;2|t|</sup>, by a contour integral. The <a href="apm-grammar-markup-preview/">grammar markup</a> of this
problem shows the formal skeleton of its proof. This page asks a different question of the same proof: what informal
regularities is the argument built around? Logic has inference rules; the claim being tried here is that informal reasoning has
design patterns, and that they can be read off a proof the same way they are read off a software mission.</p>
<p>The proof was set out as nine obligations and given to the reading used for missions, unchanged. Two readers worked
independently. For each obligation each reader said why it is there and what discharging it gives, was shown candidate patterns
from the library, kept those that bear on the obligation, and, where the library was thin, drafted the pattern it found missing.</p>

<h2>1. The nine obligations, and what was recruited</h2>
%(main)s
<p>Of %(either)d recruitments made by either reader, %(both)d were made by both. By family: %(fams)s.</p>

<h2>2. What stands in the way of each obligation</h2>
<p>Before seeing any pattern, the first reader wrote, for each obligation, the general fact that makes it an obligation:</p>
%(themes)s

<h2>3. Where both readers drafted the same missing pattern</h2>
<p>For %(npairs)d obligations both readers judged the library thin, and each drafted a pattern without seeing the other's. Side by
side:</p>
%(pairs)s

<h2>4. Every drafted pattern</h2>
%(singles)s

<h2>5. Patterns that serve more than one obligation</h2>
%(shared)s
<p>In the scoring used for missions, a regularity that serves several rows is the one tested first, because testing it can serve
all of them at once.</p>

<h2>6. Set beside the coding work</h2>
<ul>
<li><b>The library is thinner here.</b> The first reader found %(thin_a)d of 9 obligations thin and the second %(thin_b)d of 9.
Across 171 software missions, one reader found 217 of 1,085 rows thin.</li>
<li><b>What the library did supply was mostly about formalising.</b> The <code>math-formalization</code> patterns say how to
get a step through a proof assistant. Of the patterns recruited, only the <code>math-informal</code> ones name a move of the
argument itself: <code>exploit-symmetry</code> for both readers, and one more for one reader.</li>
<li><b>The drafts name moves of the argument.</b> Each says what the step is for and, in its last clause, the circumstance in
which the regularity would not hold. That clause is what a test of the pattern would look for.</li>
<li><b>The checking obligation drew patterns from the coding side.</b> For O9 both readers recruited
<code>mission-coherence/planted-bugs-prove-the-model-has-teeth</code> and <code>social/derive-the-contract</code>, written for
software work. No pattern from the mathematics sets was recruited for the check.</li></ul>

<h2>7. Limits</h2>
<div class="open"><ul>
<li>One proof, two readers, one reading each. Agreement between two readers on software missions was a little over a third of
recruitments.</li>
<li>The nine obligations were written by hand from the proof's own sections. A different division would recruit differently.</li>
<li>No drafted pattern has been tested, or compared with a second proof in which it should recur.</li>
<li>The drafts are kept apart from the pattern library and from the pool used for missions.</li></ul></div>
<p style="font-size:.8rem;color:#666">Generator: <code>futon2/holes/labs/E-interpret-at-the-click/general-run/proof_example.py</code>.
Target file and records: <code>storage/cascade-live/proof-example/</code>.</p></html>"""
open(out, "w").write(page % dict(
    main=table(["", "obligation", "library patterns recruited", "pattern drafted because the library was thin"], main),
    either=either_n, both=both_n, fams=", ".join("%s %d" % (e(k), v) for k, v in sorted(fams.items(), key=lambda kv: -kv[1])),
    themes=themes, npairs=len(pairs),
    pairs="".join("<div class='pair'>%s%s</div>" % (card(l, x), card(l, y)) for l, x, y in pairs),
    singles="".join(card(l, d) for l, d in singles),
    shared=table(["pattern", "obligations"], [["<code>%s</code>" % e(p), ", ".join(r)] for p, r in sorted(shared.items())]) if shared else "<p>None.</p>",
    thin_a=sum(1 for w in A["wants"] if w.get("thin")), thin_b=sum(1 for w in B["wants"] if w.get("thin"))))
print(out, "recruitments", either_n, "both", both_n, "pairs", len(pairs), "drafts", len(singles), "shared", shared)
