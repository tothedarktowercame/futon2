#!/usr/bin/env python3
"""Round out the supplement's HTML page: a dependency graph at the top, and each pattern as a margin note.

Run by wm_supplement_html.sh on the page pandoc wrote. Two additions, both computed:
  1. Beside each section R1..R20 (and the two rows with no R-number), the row's pattern in flexiarg
     form: the fields of its file in futon3/library/aif (the one whose @holds-at names the row), or
     the paper's catalogue paragraph split the same way when no file names it. Implementation notes
     and lines naming a person or seat are left out.
  2. At the top, a graph read downward from "the machine is working" to what that needs. Each node
     links to its section. Node colour is computed from the checklist, as the badges are. The EDGES
     table below is written by hand: it is one reading of what needs what, each edge with its reason,
     printed under the graph so that it can be corrected.

usage: wm_supplement_page.py page.html
"""
import html, json, os, re, subprocess, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import wm_map  # noqa: E402
import wm_supplement as sup  # noqa: E402
import wm_paper_outline as outline  # noqa: E402

TOP = "W"
TOP_LABEL = "The machine is working"
TOP_TEXT = ("Left alone, a click chooses a want of a mission, has it built and checked, records what "
            "happened, and the next click's choice is different because of it; the run record shows "
            "that each step did what its Lean statement says.")
# A dependency that has no section on this page yet.
EXTRA = {"S": ("What follows the choice reads the choice's record",
               "Everything after selection (construction, close, learning, the trace) reads the record "
               "the selection leaves. That record changed shape on 2026-12-07; the list of its readers "
               "is being made. No section yet.")}
# (needs, needed, reason). Hand-written; see the module docstring.
EDGES = [
    (TOP, "R16", "a click's result has to come back as an observation, or nothing is closed"),
    (TOP, "R12", "the next choice has to differ because of the result"),
    (TOP, "R10", "it has to run without an operator"),
    (TOP, "R9", "the work has to be checked by someone other than its author"),
    (TOP, "R18", "the recorded quantities have to be the ones the Lean states"),
    (TOP, "S", "the steps after the choice have to act on the choice that was made"),
    (TOP, "R15", "a click works on one task handed down from a longer-running level"),
    ("R16", "R6", "there has to be a choice to enact"),
    ("R16", "R2", "the result is read back through the observation"),
    ("R16", "S", "enacting reads the selected action and target"),
    ("R12", "R3", "what is learned enters through the belief update"),
    ("R12", "R17", "the model's structure is revised on the slower loop"),
    ("R12", "R8", "the slower loop reads the per-click trace"),
    ("R12", "S", "learning keys what it learns by the selected action"),
    ("R18", "R8", "the comparison is made on what the trace recorded"),
    ("R18", "S", "the comparison names the selection it is about"),
    ("R10", "R20", "unattended running needs the machine to notice its own faults"),
    ("R10", "R11", "several agents share one budget"),
    ("R6", "R5", "policies are compared by expected free energy"),
    ("R6", "R14", "precision over policies sets how sharply the comparison decides"),
    ("R6", "cascade-scoring", "the policies compared are cascades, scored as cascades"),
    ("R5", "R4", "the score is over outcomes the forward model predicts"),
    ("R5", "R19", "risk is measured against the prior preferences"),
    ("R5", "R13", "the score is summed over the policy's steps"),
    ("R5", "R1", "the prediction starts from the current belief"),
    ("R5", "novelty", "the score's information term"),
    ("R1", "R3", "the belief is whatever the last update left"),
    ("R3", "R2", "the update is driven by the observation"),
    ("R3", "R7", "each observation channel is weighted by its precision"),
    ("R8", "R3", "free energy is computed from the belief and the observation"),
]


def status(rows):
    """{rid: (has Artifact Exists, read-by-selection word, open-item count)} from the checklist."""
    out = {}
    for row in rows:
        _, has, read = outline.margin(row, [0])
        todo = [t for t in row.get("todo") or [] if not t.startswith("add Hazel")]
        out[row["id"]] = (has, read, len(todo))
    return out


def graph_svg(st, anchors):
    def node(rid):
        if rid == TOP:
            return f'"{rid}" [label="{TOP_LABEL}", shape=box, style="filled,bold", fillcolor="#222222", fontcolor=white];'
        if rid in EXTRA:
            return f'"{rid}" [label="{EXTRA[rid][0]}\\nno section yet", shape=box, style="filled,dashed", fillcolor="#fde8e8", color="#a00000", href="#graph-notes"];'
        has, read, n = st[rid]
        title = wm_map.TITLE.get(rid, "")
        name = title if not rid.startswith("R") else f"{rid} {title}"
        if not has: fill, word = "#fde8e8", "no Artifact Exists"
        elif read == "yes": fill, word = "#dff0d8", "Lean matches; the click's choice reads it"
        elif read == "partly": fill, word = "#fcf3cf", "Lean matches; the choice reads part"
        else: fill, word = "#fcf3cf", "Lean matches; the choice does not read it"
        style = "filled,dashed" if rid in wm_map.GREY else "filled"
        where = "" if rid not in wm_map.GREY else "\\nnot on a click"
        return (f'"{rid}" [label="{name}\\n{word}\\n{n} open{where}", shape=box, style="{style}", '
                f'fillcolor="{fill}", href="#{anchors[rid]}"];')
    ids = [TOP] + sorted({b for _, b, _ in EDGES} | {a for a, _, _ in EDGES} - {TOP})
    dot = ['digraph g { rankdir=TB; nodesep=0.25; ranksep=0.5; bgcolor="transparent";',
           'node [fontname="Helvetica", fontsize=10, margin="0.08,0.05"]; edge [color="#555555", arrowsize=0.7];']
    dot += [node(i) for i in ids] + [f'"{a}" -> "{b}";' for a, b, _ in EDGES] + ["}"]
    svg = subprocess.run(["dot", "-Tsvg"], input="\n".join(dot), text=True, capture_output=True, check=True).stdout
    svg = svg[svg.index("<svg"):]
    return re.sub(r'<svg width="[^"]*" height="[^"]*"', '<svg style="max-width:100%;height:auto"', svg, count=1)


def graph_block(st, anchors):
    def name(i):
        if i == TOP: return TOP_LABEL
        if i in EXTRA: return EXTRA[i][0]
        return f'<a href="#{anchors[i]}">{html.escape(i if i.startswith("R") else wm_map.TITLE.get(i, i))}</a>'
    rows = "".join(f"<tr><td>{name(a)}</td><td>{name(b)}</td><td>{html.escape(r)}</td></tr>" for a, b, r in EDGES)
    missing = sorted(set(st) - {x for e in EDGES for x in e[:2]})
    return (
        '<section id="graph"><h2>From a working machine back to what it needs</h2>'
        f"<p><strong>{TOP_LABEL}.</strong> {html.escape(TOP_TEXT)}</p>"
        "<p>Read downward: an arrow from A to B says A needs B. Each box links to its section. "
        "Green: a Lean statement matches code a click reaches, and the click's choice reads that code's result. "
        "Yellow: the Lean matches, but the choice does not read the result (or reads part). "
        "Red: no Lean statement matches code a click reaches. Dashed: not part of a click. "
        "\"Open\" counts the row's items not covered. No box is Evaluated: no click has produced a run certificate.</p>"
        f'<div class="graph">{graph_svg(st, anchors)}</div>'
        '<details id="graph-notes" open><summary>Why each arrow is there (written by hand; a draft to correct)</summary>'
        f"<p>{html.escape(EXTRA['S'][0])}: {html.escape(EXTRA['S'][1])}</p>"
        f"<table><tr><th>needs</th><th>needed</th><th>because</th></tr>{rows}</table>"
        + (f"<p>Rows with no arrow yet: {', '.join(missing)}.</p>" if missing else "")
        + "</details></section>")


def pattern_aside(d, dropped):
    if not d: return ""
    lines = []
    if d.get("id"): lines.append(f"@flexiarg {d['id']}")
    if d.get("title"): lines.append(f"@title {d['title']}")
    if d.get("conclusion"): lines += ["", f"! conclusion: {d['conclusion']}"]
    for name in ["context"] + outline.PARTS:
        if d.get(name): lines += ["", f"+ {name}:", f"  {d[name]}"]
    keep = [l for l in lines if not outline.PRIVATE.search(l)]
    dropped[0] += len(lines) - len(keep)
    src = d["file"] if d.get("id") else f"{d['file']} (catalogue paragraph; no pattern file names this row)"
    return (f'<aside class="pattern"><div class="src">Pattern: <code>{html.escape(src)}</code></div>'
            f'<pre>{html.escape(chr(10).join(keep))}</pre></aside>')


CSS = """<style>
body{max-width:none;width:56%;margin:2rem 0 4rem 4%;padding:0}
aside.pattern{float:right;clear:right;width:62%;margin-right:-68%;margin-top:-2.6rem;font-size:.8rem;line-height:1.35;
 border-left:3px solid #a00;padding-left:.7rem;background:#fffdf5}
aside.pattern pre{white-space:pre-wrap;background:none;border:0;padding:0;margin:.3rem 0;font-size:.78rem;
 font-family:Consolas,"DejaVu Sans Mono",monospace;overflow:visible}
aside.pattern .src{font-family:Helvetica,Arial,sans-serif;color:#555}
#graph{width:170%}#graph .graph{overflow-x:auto;border:1px solid #ccc;padding:.5rem;background:#fff}
#graph table{font-size:.85rem}
@media (max-width:1100px){body{width:92%}#graph{width:100%}
 aside.pattern{float:none;width:auto;margin:1rem 0}}
</style>"""


def main():
    page = sys.argv[1]
    text = open(page).read()
    chk = json.load(open(sup.CHECK)); rows = chk["rows"]; fx = outline.flexiargs()
    anchors = {}
    for m in re.finditer(r'<h2[^>]*\bid="([^"]+)"', text):
        rid = m.group(1).split(".-")[0]
        for row in rows:
            if row["id"].lower() == rid: anchors[row["id"]] = m.group(1)
    lost = [r["id"] for r in rows if r["id"] not in anchors]
    if lost: sys.exit(f"no section heading found for {lost}")
    dropped = [0]; n = 0
    for row in rows:
        d = fx.get(row["id"]) or outline.catalogue(row)
        aside = pattern_aside(d, dropped)
        if not aside: continue
        pat = re.compile(r'(<h2[^>]*\bid="' + re.escape(anchors[row["id"]]) + r'"[^>]*>.*?</h2>)', re.S)
        text, k = pat.subn(lambda m: m.group(1) + aside, text, count=1); n += k
    st = status(rows)
    # the graph goes above the table of contents, directly under the title block
    text, k = re.subn(r'(<nav id="TOC")', lambda m: graph_block(st, anchors) + m.group(1), text, count=1)
    if not k: sys.exit("no table of contents to put the graph above")
    text = text.replace("</head>", CSS + "</head>", 1)
    open(page, "w").write(text)
    print(f"graph: {len(EDGES)} arrows; patterns beside {n} of {len(rows)} sections; {dropped[0]} pattern lines left out for names")


if __name__ == "__main__":
    main()
