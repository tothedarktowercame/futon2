#!/usr/bin/env python3
"""proof_compare.py OUT.html — a second proof (a92J06) read the same way as the first
(a97J06), and what recurs between them. Reads the two runs' raw2.txt / raw2b.txt.
The pairing of drafts across the proofs (MATCHES) was made by hand and is shown as such."""
import html, json, re, sys, os
e = html.escape
S = os.path.expanduser("~/storage/cascade-live/proof-example/")
W1, W2 = os.environ.get("W1", "/tmp/c27/proof"), os.environ.get("W2", "/tmp/c27/proof2")
def load(work, target):
    def obj(n):
        t = open(f"{work}/{target}/{n}").read(); return json.loads(t[t.index("{"):t.rindex("}") + 1])
    lines = open(S + target + ".md").read().split("\n")
    rows = [(i + 1, l[6:]) for i, l in enumerate(lines) if l.startswith("- [ ] ")]
    A, B = [{w["row"]: w for w in obj(f)["wants"]} for f in ("raw2.txt", "raw2b.txt")]
    out = {}
    for n, t in rows:
        lab = re.match(r"(O\d+)\.", t).group(1)
        ra, rb = [{r["pattern"] for r in (w.get(n) or {}).get("recruited", [])} for w in (A, B)]
        out[lab] = {"text": re.sub(r"^O\d+\. ", "", t), "a": ra, "b": rb,
                    "drafts": [d for d in (draft(A.get(n)), draft(B.get(n))) if d]}
    return out
def draft(w):
    d = (w or {}).get("drafted")
    if not (isinstance(d, dict) and d.get("id") and d.get("text")): return None
    t = d["text"]; g = lambda k: (re.search(r"(?m)^[+!] %s: (.*)$" % k, t) or [None, ""])[1]
    return {"id": d["id"], "title": (re.search(r"(?m)^@title (.*)$", t) or [None, d["id"]])[1],
            "conclusion": g("conclusion"), "if": g("IF"), "however": g("HOWEVER"), "then": g("THEN"), "because": g("BECAUSE")}
def table(head, body):
    return "<table><tr>%s</tr>%s</table>" % ("".join("<th>%s</th>" % h for h in head),
        "".join("<tr>%s</tr>" % "".join("<td>%s</td>" % x for x in r) for r in body))
def card(proof, lab, d):
    return ("<div class='card'><b>%s %s. %s</b><br><code>%s</code><p>%s</p><p><b>If</b> %s<br><b>However</b> %s<br>"
            "<b>Then</b> %s<br><b>Because</b> %s</p></div>") % tuple(e(x) for x in (proof, lab, d["title"], d["id"], d["conclusion"], d["if"], d["however"], d["then"], d["because"]))
P1, P2 = load(W1, "P-a97J06"), load(W2, "P-a92J06")
def used(P):
    d = {}
    for o, v in P.items():
        for p in v["a"] | v["b"]: d.setdefault(p, []).append((o, p in v["a"] & v["b"]))
    return d
u1, u2 = used(P1), used(P2)
def where(u): return ", ".join("%s%s" % (o, " (both readers)" if both else "") for o, both in u)
def counts(P): return (sum(len(v["a"] | v["b"]) for v in P.values()), sum(len(v["a"] & v["b"]) for v in P.values()),
                       sum(len(v["drafts"]) for v in P.values()))
main = []
for lab, v in P2.items():
    cell = ["<code>%s</code> <span class='%s'>%s</span>" % (e(p), "both" if p in v["a"] & v["b"] else "one",
            "both readers" if p in v["a"] & v["b"] else "first reader" if p in v["a"] else "second reader") for p in sorted(v["a"] | v["b"])]
    main.append(["<b>%s</b>" % lab, e(v["text"]), "<br>".join(cell) or "none", "<br>".join("<i>%s</i>" % e(d["title"]) for d in v["drafts"]) or "none"])
recur = sorted(set(u1) & set(u2))
# hand pairing: (obligation in a97J06, obligation in a92J06, the move both drafts are about)
MATCHES = [("O1", "O1", "The thing being computed has to be shown to exist before any method is applied to it."),
           ("O4", "O2", "Rewriting the integral in another form is a step with its own proof."),
           ("O5", "O6", "Which singularities lie inside the contour is settled by an argument, not read off a picture."),
           ("O7", "O7", "Knowing where the pole is does not give its residue; that is computed separately.")]
pairs = ""
for o1, o2, move in MATCHES:
    d1, d2 = P1[o1]["drafts"], P2[o2]["drafts"]
    if d1 and d2:
        pairs += "<p><b>%s</b></p><div class='pair'>%s%s</div>" % (e(move), card("a97J06", o1, d1[0]), card("a92J06", o2, d2[0]))
c1, c2 = counts(P1), counts(P2)
page = """<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>A second proof read for its patterns</title>
<style>body{font:16px/1.5 Georgia,serif;max-width:56rem;margin:2rem auto;padding:0 1rem;color:#222}
h1{font-size:1.6rem}h2{font-size:1.2rem;margin-top:2rem;border-bottom:1px solid #ccc}
table{border-collapse:collapse;margin:.8rem 0;font-size:.88rem}td,th{border:1px solid #bbb;padding:.3rem .5rem;vertical-align:top;text-align:left}
th{background:#f0f0f0}code{font-size:.85em}.both{color:#0a6b2a;font-size:.8em}.one{color:#777;font-size:.8em}
.card{border:1px solid #bbb;border-left:4px solid #557;padding:.5rem .8rem;margin:.6rem 0;font-size:.92rem}
.pair{display:grid;grid-template-columns:1fr 1fr;gap:.8rem}.open{background:#fff6dd;border-left:4px solid #d9a400;padding:.5rem .8rem}</style>
<h1>A second proof read for its patterns</h1>
<p>The <a href="proof-pattern-example.html">first page</a> read one proof, problem a97J06, for the informal regularities its
argument is built around. One proof cannot show that a regularity is more than a description of that proof. This page reads a
second one the same way and asks what recurs.</p>
<p>Problem a92J06 asks for the integral of 1/(2 + cos &theta;) over &theta; from 0 to 2&pi;. The answer is 2&pi;/&radic;3. Both
proofs use the residue theorem, but the arguments differ. The first closes a contour with a large semicircle and has to show the
arc contributes nothing in the limit. The second substitutes z = e<sup>i&theta;</sup>, lands on the unit circle, and has no
limit to take. The second proof was chosen for that difference: a problem with the same argument as the first would only show
that the readers repeat themselves.</p>

<h2>1. The nine obligations of the second proof, and what was recruited</h2>
%(main)s
%(counts)s

<h2>2. Library patterns recruited in both proofs</h2>
%(recur)s
<p>%(nrecur)d of the %(n2)d library patterns recruited for the second proof were also recruited for the first. Each proof drew
15 distinct patterns, so most of what the library supplied was particular to one argument. The pattern both readers recruited in
both proofs for the independent check, <code>mission-coherence/planted-bugs-prove-the-model-has-teeth</code>, was written for
software work.</p>

<h2>3. Drafted patterns that say the same thing in both proofs</h2>
<p>Where the library was thin, the readers drafted the pattern they found missing. The readers of the second proof were not
shown the drafts from the first. The pairing below was made by hand after both runs; each pair is printed in full so the
match can be judged.</p>
%(pairs)s

<h2>4. What this shows and what it does not</h2>
<ul>
<li><b>By name, little recurs.</b> Three library patterns out of fifteen.</li>
<li><b>By content, the drafts recur.</b> For four moves of the argument, a reader of each proof independently wrote a pattern for
the same move, under a different name and in the terms of its own proof.</li>
<li><b>So the regularities appear to be there, and the names are not yet shared.</b> A draft from the first proof was not
available to be recruited for the second. Until drafts enter the pool that readers are shown, each proof will draft its own
copy.</li></ul>
<div class="open"><ul>
<li>Two proofs from one area, two readers, one reading each.</li>
<li>The four pairs were matched by one person reading both sets of drafts. No second reader was asked whether each pair is the
same pattern, and no test has been run on any draft.</li>
<li>The obligations of both proofs were written by hand, by the same author, which favours parallel wording.</li></ul></div>
<p style="font-size:.8rem;color:#666">Generator: <code>futon2/holes/labs/E-interpret-at-the-click/general-run/proof_compare.py</code>.
Target files and records: <code>storage/cascade-live/proof-example/</code>.</p></html>"""
open(sys.argv[1], "w").write(page % dict(
    main=table(["", "obligation", "library patterns recruited", "patterns drafted because the library was thin"], main),
    counts=table(["", "recruitments by either reader", "by both readers", "distinct patterns", "drafts"],
                 [["a97J06 (first proof)", c1[0], c1[1], len(u1), c1[2]], ["a92J06 (second proof)", c2[0], c2[1], len(u2), c2[2]]]),
    recur=table(["pattern", "first proof", "second proof"], [["<code>%s</code>" % e(p), where(u1[p]), where(u2[p])] for p in recur]),
    nrecur=len(recur), n2=len(u2), pairs=pairs))
print(sys.argv[1], "recur", recur, "pairs", pairs.count("class='pair'"))
