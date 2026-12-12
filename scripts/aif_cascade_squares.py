#!/usr/bin/env python3
"""Draw the active-inference model as a cascade of squares meeting at corners.

  aif_cascade_squares.py [OUT.html]     default: the zone wip page
  aif_cascade_squares.py --check        run the checks, write nothing

Joe, 2026-12-12: "we really need to draw this up in the way that we've been discussing
as a proper design pattern cascade."  One turn of the model; the same drawing serves the
outer loop (select a task) and the inner loop (carry it out), which differ only in where
they look in the pattern library.

Input: holes/labs/wm-contract/aif-harness-wires-2026-10-04.json, the 53 quantity wires of
the harness figure on hyperreal.enterprises/about.html (drawn from p4ng aif-lean-dag.edn).
Everything else is in the three tables below, kept by hand and all claude-15's first
reading, for Joe to correct:
  SPLIT    two boxes of the figure are two squares each
  NEXT     wires that carry something to the next turn (the cascade repeating)
  CORNER   the corner of the receiving square each quantity lands on

A square's corners: IF and HOWEVER are its two inputs, BECAUSE its ground, THEN its blend.
A meeting is the THEN of one square used as a different corner of another.

Checks (the script refuses to write the page if one fails):
  - every wire is either NEXT or has a CORNER entry;
  - the within-turn meetings have no cycle;
  - no CORNER entry names a wire that does not exist.
"""
import collections, html, json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WIRES = os.path.join(ROOT, "holes/labs/wm-contract/aif-harness-wires-2026-10-04.json")
OUT = "/var/www/zone.hyperreal.enterprises/wip/aif-cascade-squares.html"
DUMP = os.path.join(ROOT, "holes/labs/wm-contract/aif-cascade-squares-v1.json")

NAME = {"R1": "Belief state", "R2": "Structured observation", "R3": "Belief update",
        "R3a": "Prediction error", "R4.model": "Forward model: the model",
        "R4.rollout": "Forward model: the rollout", "R5": "Expected free energy G",
        "R6.candidates": "Selection: the candidates", "R6.posterior": "Selection: the posterior",
        "R7": "Channel precision", "R8": "Free energy F", "R13": "Horizon", "R14": "Commitment temperature",
        "R16": "Enactment", "R17": "Structure learning", "R19": "Preferences",
        "SCAN": "Scan observation model", "CTAU-TOKEN": "Token C-tau", "CTAU-CLASS": "Class C-tau"}
FREE = {"R9": "No self-certification", "R10": "Scheduled entrypoint", "R11": "Shared budget",
        "R12": "Two-layer calibration", "R15": "Hierarchy and timescale", "R18": "Faithful quantities",
        "R20": "Tripwires"}


def split(a, b, q):
    """SPLIT: the forward model is a model and a rollout; selection is candidates and a posterior."""
    if a == "R4": a = "R4.model" if q in ("A", "B") else "R4.rollout"
    if b == "R4": b = "R4.model" if q == "rates" else "R4.rollout"
    if a == "R6": a = "R6.posterior" if (q == "Q-π" or b in ("R16", "R17")) else "R6.candidates"
    if b == "R6": b = "R6.candidates" if q == "interp" else "R6.posterior"
    return a, b, q


# NEXT: (from, to, quantity) -> which way round it goes.
NEXT = {("R16", "R1", "u"): "state", ("R16", "R2", "u"): "state", ("R16", "R2", "world"): "state",
        ("R3", "R1", "s-next"): "state",
        ("R17", "R6.posterior", "E"): "learning", ("R17", "SCAN", "a-conc"): "learning",
        ("R7", "R17", "wc"): "learning", ("R7", "R4.model", "rates"): "learning"}

# CORNER: receiving square -> {quantity: corner}.  if / however / because.
CORNER = {
    "R1": {"o": "if", "A": "because", "B": "because"},
    "R2": {"A": "because", "B": "because"},
    "R3": {"o": "if", "ε": "if", "μ": "however", "Π": "however", "F-π": "however", "A": "because", "B": "because"},
    "R3a": {"o": "if", "μ": "however", "A": "because", "B": "because"},
    "R4.rollout": {"μ": "if", "π": "if", "r": "if", "interp": "if", "T": "because"},
    "R5": {"Q-o-π": "if", "C": "however", "U-t": "however", "C-τ": "however", "A": "because"},
    "R6.candidates": {"interp": "if"},
    "R6.posterior": {"G": "if", "F-π": "however", "τ": "because"},
    "R7": {"o": "if", "ref-label": "if", "ε": "however", "A": "because"},
    "R8": {"o": "if", "π": "if", "A": "because"},
    "R16": {"Q-π": "if", "π": "if"},
    "R17": {"o": "if", "π": "if", "μ": "however"},
    "SCAN": {"o": "if"},
    "CTAU-TOKEN": {"T": "if"}, "CTAU-CLASS": {"T": "if"},
}
# Why, for the corners that are not just "the thing it works on".
WHY = {
    ("R3", "μ"): "the belief already held, which the update must not simply discard",
    ("R3", "Π"): "how far the channel is trusted limits how far to move",
    ("R3", "F-π"): "placed with the limits on the update; not argued",
    ("R3a", "μ"): "an error is what was expected set against what was observed",
    ("R5", "C"): "risk is what is predicted set against what is wanted",
    ("R5", "U-t"): "as C", ("R5", "C-τ"): "as C",
    ("R6.posterior", "F-π"): "what outcomes favour, set against what the scores favour (G)",
    ("R6.posterior", "τ"): "how firmly to commit is a standing setting the comparison rests on",
    ("R7", "ε"): "the errors a channel makes limit the trust it is given",
    ("R17", "μ"): "the structure already believed, set against the counts",
    ("R4.rollout", "T"): "the horizon is a standing setting, not something that arrives",
}


# SITUATION: the tension a square answers when no wire carries it.  Joe, 2026-12-12: "none of
# the variables are simple feed-through wires, they all do something."  Each entry is the
# glossary's own account (p4ng/sec-glossary.tex) of what the quantity is for, shortened; the
# opposing force is a fact of the situation the machine is in, not a quantity another square
# yields.  (glossary entry, the tension in its words)
SITUATION = {
    "R1": ("Belief state", "the whole history cannot be reread every time, so a compact estimate is kept"),
    "R2": ("Observation vector", "'tests failed', 'operator objected' and 'diff got larger' cannot be compared unless normalised into named channels"),
    "R8": ("Variational free energy F", "how badly the current belief explains the current observation; the glossary's formula uses the precision and the error, which the figure does not wire into F"),
    "R6.candidates": ("Policy", "it is tempting to read a composition as one thing after another; a cascade also composes side by side"),
    "R4.rollout": ("Temporal horizon T", "one step ahead is the greedy score; the best first step may be a poor step taken alone"),
    "R16": ("Actuation witness", "a record the model writes about its own construction is not evidence that an act changed something"),
    "R17": ("Bayesian Model Reduction; Policy prior E and habit", "a simpler model may explain the evidence well enough; and repeated selection raises a habit without establishing that the policy is good"),
    "R4.model": ("Observation model A", "the agent needs a theory of its own sensors: what each state would show"),
    "R19": ("Preference distribution C", "with nothing stated as wanted there is nothing for predicted outcomes to be compared against"),
    "R14": ("Policy precision", "confidence in one's own ranking: commit too firmly or keep the field open too long"),
    "R13": ("Temporal horizon T", "how far ahead to look is a choice with a cost"),
}


def load():
    raw = json.load(open(WIRES))
    wires = [split(a, b, q) + (st,) for a, b, q, st in raw]
    return wires


def check(wires):
    errs = []
    keys = {(a, b, q) for a, b, q, _ in wires}
    for k in NEXT:
        if k not in keys: errs.append(f"NEXT names a wire that does not exist: {k}")
    for sq, m in CORNER.items():
        for q in m:
            if not any(b == sq and qq == q and (a, b, qq) not in NEXT for a, b, qq, _ in wires):
                errs.append(f"CORNER names a wire that does not exist: {q} into {sq}")
    within = [(a, b, q, st) for a, b, q, st in wires if (a, b, q) not in NEXT]
    for a, b, q, _ in within:
        if q not in CORNER.get(b, {}): errs.append(f"no corner for {q} from {a} into {b}")
    g = collections.defaultdict(set); indeg = collections.Counter(); nodes = set()
    for a, b, _, _ in within:
        nodes |= {a, b}
        if b not in g[a]: g[a].add(b); indeg[b] += 1
    depth = {n: 0 for n in nodes if indeg[n] == 0}; queue = sorted(depth); seen = []
    while queue:
        n = queue.pop(0); seen.append(n)
        for m in sorted(g[n]):
            depth[m] = max(depth.get(m, 0), depth[n] + 1); indeg[m] -= 1
            if indeg[m] == 0: queue.append(m)
    if len(seen) != len(nodes): errs.append(f"the within-turn meetings have a cycle among {sorted(nodes - set(seen))}")
    return errs, within, depth, seen


def model(wires):
    errs, within, depth, order = check(wires)
    if errs: sys.exit("refusing to draw:\n  " + "\n  ".join(errs))
    sq = {}
    for n in order:
        sq[n] = {"id": n, "name": NAME[n], "depth": depth[n], "if": [], "however": [], "because": [], "then": [], "next_out": [], "next_in": []}
    for a, b, q, st in within:
        c = CORNER[b][q]
        sq[b][c].append({"q": q, "from": a, "lean": st, "why": WHY.get((b, q))})
        if q not in sq[a]["then"]: sq[a]["then"].append(q)
    for (a, b, q), way in NEXT.items():
        sq[a]["next_out"].append({"q": q, "to": b, "way": way}); sq[b]["next_in"].append({"q": q, "from": a, "way": way})
        if q not in sq[a]["then"]: sq[a]["then"].append(q)
    for s in sq.values():
        s["situation"] = SITUATION.get(s["id"])
        s["shape"] = ("pattern" if s["however"] else "situation" if s["situation"] else "unstated")
        s["starts"] = not (s["if"] or s["however"] or s["because"])
    return sq, within, order


E = lambda x: html.escape(str(x))
COL = {"if": "#1a1a1a", "however": "#8a3a2a", "because": "#2a5a8a"}
S, GX, GY = 150, 235, 215


def draw(sq, within, order):
    cols = collections.defaultdict(list)
    for n in order: cols[sq[n]["depth"]].append(n)
    pos = {}
    for d, ns in cols.items():
        for i, n in enumerate(ns): pos[n] = (30 + d * GX, 40 + i * GY)
    W = 60 + (max(cols) + 1) * GX; H = 70 + max(len(v) for v in cols.values()) * GY
    corner_xy = {"if": (16, 16), "however": (S - 16, S - 16), "because": (16, S - 16)}
    b = ['<defs>' + "".join(f'<marker id="m{k}" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="6" markerHeight="6" orient="auto"><path d="M0,0 L10,5 L0,10 z" fill="{c}"/></marker>' for k, c in COL.items()) + '</defs>']
    for a, bb, q, st in within:
        c = CORNER[bb][q]; ax, ay = pos[a]; bx, by = pos[bb]; dx, dy = corner_xy[c]
        x1, y1, x2, y2 = ax + S - 16, ay + 16, bx + dx, by + dy
        mx = (x1 + x2) / 2
        b.append(f'<path d="M{x1},{y1} C{mx},{y1} {mx},{y2} {x2},{y2}" fill="none" stroke="{COL[c]}" stroke-width="1" opacity=".55" marker-end="url(#m{c})"><title>{E(q)}: THEN of {E(NAME[a])} → {c.upper()} of {E(NAME[bb])}</title></path>')
    for n in order:
        s = sq[n]; x, y = pos[n]
        fill = {"pattern": "#fff8e8", "situation": "#eef6ee", "unstated": "#ffffff"}[s["shape"]]
        b.append(f'<rect x="{x}" y="{y}" width="{S}" height="{S}" rx="5" fill="{fill}" stroke="#1a1a1a"/>')
        lab = lambda k: ", ".join(dict.fromkeys(w["q"] for w in s[k])) or ("the situation" if k == "however" and s["situation"] else "—")
        b.append(f'<text x="{x+8}" y="{y+16}" font-size="10" fill="{COL["if"]}">IF {E(lab("if"))}</text>')
        b.append(f'<text x="{x+S-8}" y="{y+S-22}" font-size="10" text-anchor="end" fill="{COL["however"]}">HOWEVER {E(lab("however"))}</text>')
        b.append(f'<text x="{x+8}" y="{y+S-8}" font-size="10" fill="{COL["because"]}">BECAUSE {E(lab("because"))}</text>')
        b.append(f'<text x="{x+S-8}" y="{y+30}" font-size="10.5" text-anchor="end" font-weight="700" fill="#8a3a2a">THEN {E(", ".join(s["then"]) or "—")}</text>')
        b.append(f'<text x="{x+S/2}" y="{y+S/2+2}" font-size="11" text-anchor="middle" font-weight="600">{E(n.split(".")[0])}</text>')
        b.append(f'<text x="{x+S/2}" y="{y+S/2+16}" font-size="9.5" text-anchor="middle" fill="#444">{E(s["name"].split(": ")[-1])}</text>')
        if s["next_out"]:
            b.append(f'<text x="{x+S/2}" y="{y+S+13}" font-size="9" text-anchor="middle" fill="#666">to the next turn: {E(", ".join(w["q"] for w in s["next_out"]))}</text>')
        if n == "R16":
            b.append(f'<rect x="{x+48}" y="{y+92}" width="54" height="34" rx="3" fill="none" stroke="#666" stroke-dasharray="3 3"/>')
            b.append(f'<text x="{x+75}" y="{y+113}" font-size="8" text-anchor="middle" fill="#666">this drawing</text>')
    return f'<svg viewBox="0 0 {W} {H}" width="{W}" xmlns="http://www.w3.org/2000/svg" style="font-family:Helvetica,Arial,sans-serif">{"".join(b)}</svg>'


def read_back(sq, order):
    out = []
    for n in order:
        s = sq[n]
        part = lambda k: ", ".join(f'{w["q"]} (from {NAME[w["from"]]})' for w in s[k])
        if s["starts"]:
            line = f'<b>{E(s["name"])}</b> starts the turn: nothing made in this turn reaches it. It yields {E(", ".join(s["then"]))}.'
        else:
            bits = [f'over the ground {E(part("because"))}' if s["because"] else "with no ground wired",
                    f'starting from {E(part("if"))}' if s["if"] else "with nothing wired to start from",
                    f'against {E(part("however"))}' if s["however"] else "with no quantity wired against it"]
            line = f'<b>{E(s["name"])}</b>: {", ".join(bits)}, it yields {E(", ".join(s["then"]) or "nothing a wire carries")}.'
        if s["next_in"]: line += f' From the turn before it receives {E(", ".join(w["q"] + " (" + w["way"] + ")" for w in s["next_in"]))}.'
        whys = [f'{w["q"]}: {w["why"]}' for k in ("however", "because") for w in s[k] if w["why"]]
        if whys: line += " <span class=why>" + E("; ".join(whys)) + ".</span>"
        if s["situation"]: line += f' <span class=sit>Tension from the situation (glossary, {E(s["situation"][0])}): {E(s["situation"][1])}.</span>'
        out.append(f'<li class="{s["shape"]}">{line}</li>')
    return "<ol>" + "".join(out) + "</ol>"


def page(sq, within, order):
    shapes = collections.Counter(s["shape"] for s in sq.values())
    types = collections.Counter(CORNER[b][q] for a, b, q, _ in within)
    comp = [s["name"] for s in sq.values() if s["shape"] == "unstated"]
    return f"""<!doctype html><html lang="en"><head><meta charset="utf-8"><title>Active inference as a cascade of squares</title>
<style>body{{max-width:70rem;margin:2rem auto;padding:0 1rem;font-family:Georgia,serif;line-height:1.5;color:#222}}
h1,h2{{font-family:Helvetica,Arial,sans-serif}} .fig{{overflow-x:auto;border:1px solid #ccc;background:#fff;padding:.5rem}}
table{{border-collapse:collapse;font-size:.92rem}}td,th{{border:1px solid #bbb;padding:.25rem .6rem;text-align:left}}
li{{margin:.35rem 0}} .why{{color:#666;font-size:.9em}} .sit{{color:#2e6b3a;font-size:.9em}} .k{{font-family:Helvetica,Arial,sans-serif;font-size:.85rem}}</style></head><body>
<h1>Active inference as a cascade of squares</h1>
<p><b>Draft, 12 December 2026, for Joe to correct.</b> One turn of the model. Each square is one component with four corners: IF and HOWEVER are its two inputs, BECAUSE is its ground, THEN is what it yields. A line runs from one square's THEN to the corner of another square where that quantity is used. The same drawing serves the outer loop, which selects a task, and the inner loop, which carries one out: the inner loop is this drawing again inside the Enactment square. They differ only in which patterns they look up.</p>
<p class=k>Lines: <span style="color:{COL['if']}">black lands on IF</span> · <span style="color:{COL['however']}">red lands on HOWEVER</span> · <span style="color:{COL['because']}">blue lands on BECAUSE</span>. Squares: cream has its tension wired in, as a quantity another square yields; green has its tension from the situation the machine is in, as the glossary states it; white has no tension stated yet. Rest the pointer on a line to see what it carries.</p>
<div class=fig>{draw(sq, within, order)}</div>
<h2>Counts</h2>
<table><tr><th>squares</th><td>{len(sq)}: {shapes['pattern']} with the tension wired in, {shapes['situation']} with the tension from the situation, {shapes['unstated']} with none stated yet</td></tr>
<tr><th>meetings inside the turn</th><td>{len(within)}: {types['if']} on an IF, {types['however']} on a HOWEVER, {types['because']} on a BECAUSE</td></tr>
<tr><th>carried to the next turn</th><td>{len(NEXT)}: {sum(1 for v in NEXT.values() if v=='state')} of state, {sum(1 for v in NEXT.values() if v=='learning')} of learning</td></tr>
<tr><th>not in the drawing</th><td>{E(', '.join(f'{k} {v}' for k, v in FREE.items()))}: the source figure gives them no wires</td></tr></table>
<h2>Read back</h2>
<p>Generated from the same data as the drawing, in the order the turn runs.</p>
{read_back(sq, order)}
<h2>What is whose</h2>
<ul><li>The wires and the quantities on them are the harness figure's (hyperreal.enterprises/about.html, drawn 4 October 2026 from the Lean dependency data). It may be out of date.</li>
<li>Three things are claude-15's first reading and nothing more: which corner each quantity lands on; that the forward model and selection are two squares each; and which {len(NEXT)} wires carry something to the next turn. They are three small tables at the top of <code>futon2/scripts/aif_cascade_squares.py</code>.</li>
<li>Every quantity does something (Joe, 12 December). Where no wire carries a square's tension, the tension is with the situation, and the green squares quote the paper's glossary for it. Still with no tension stated: {E('; '.join(comp)) or 'none'}.</li></ul>
</body></html>"""


def main():
    wires = load()
    sq, within, order = model(wires)
    if "--check" in sys.argv:
        print(f"ok: {len(sq)} squares, {len(within)} meetings inside the turn, {len(NEXT)} to the next turn, no cycle"); return
    out = next((a for a in sys.argv[1:] if not a.startswith("--")), OUT)
    open(out, "w").write(page(sq, within, order))
    json.dump({"order": order, "squares": sq}, open(DUMP, "w"), ensure_ascii=False, indent=1)
    c = collections.Counter(s["shape"] for s in sq.values())
    print(f"wrote {out}: {len(sq)} squares ({dict(c)}), {len(within)} meetings, {len(NEXT)} to the next turn")


if __name__ == "__main__":
    main()
