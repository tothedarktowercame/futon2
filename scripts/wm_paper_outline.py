#!/usr/bin/env python3
"""Write the one-page outline: each requirement's pattern beside its Lean status.

Main column: the pattern for R1..R20, taken verbatim from its flexiarg in futon3/library/aif (the file
whose @holds-at names the requirement), or from the catalogue paragraph when no such file exists.
Margin: what the supplement says for the same row (badges, matching Lean, what is not covered), from
the same checklist output the supplement reads. Nothing here is written per row by hand.

usage: wm_paper_outline.py [out.html]
"""
import glob, html, json, os, re, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import wm_map  # noqa: E402
import wm_supplement as sup  # noqa: E402

LIB = os.path.expanduser("~/code/futon3/library/aif")
OUT = "/var/www/zone.hyperreal.enterprises/wip/wm-paper-outline.html"
SUPP = "wm-lean-supplement.html"
PARTS = ["IF", "HOWEVER", "THEN", "BECAUSE"]
# names that must not appear on a public page; a line containing one is left out and counted
PRIVATE = re.compile(r"\b(claude-\d+|codex-\d+|kimi-\d+|zai-\d+|Joe|Rob|Murch)\b")

CSS = """
html{font-size:15px}
body{background:#fffff8;color:#111;font-family:"ET Book",Palatino,"Palatino Linotype","Book Antiqua",Georgia,serif;
 margin:0 auto;padding:2rem 0 4rem 8%;width:87.5%;max-width:1400px;line-height:1.5;counter-reset:sn}
h1{font-weight:400;font-size:2.6rem;margin:2rem 0 .5rem;width:55%}
h2{font-weight:400;font-style:italic;font-size:1.8rem;margin:3rem 0 .6rem;width:55%;clear:both}
p,dl,ul.toc,table{width:55%;font-size:1.25rem}
p.sub{font-style:italic;font-size:1.4rem}
section{position:relative;clear:both}
dl{margin:.6rem 0}dt{font-variant:small-caps;letter-spacing:.05em;margin-top:.7rem}dd{margin:0}
.req{border-left:3px solid #a00;padding-left:.8rem}
aside{float:right;clear:right;width:33%;margin-right:-42%;margin-top:.3rem;font-size:.95rem;line-height:1.35;
 position:relative}
section>aside{margin-right:0;width:38%}
section>.main{width:55%}section>.main p,section>.main dl{width:100%}
aside ul{padding-left:1.1rem;margin:.3rem 0}aside code{font-size:.8rem;word-break:break-all}
aside h3{font-size:.95rem;font-variant:small-caps;font-weight:400;letter-spacing:.05em;margin:.8rem 0 .2rem}
.badge{display:inline-block;border:1px solid;border-radius:3px;padding:0 .35rem;font-family:sans-serif;font-size:.72rem;
 white-space:nowrap}
.exists{color:#075;border-color:#075;background:#eaf6f0}.evaluated{color:#04a;border-color:#04a;background:#e8f0fb}
.none{color:#777;border-color:#aaa}.warn{color:#850}
table{border-collapse:collapse;font-size:1rem}td,th{padding:.15rem .6rem .15rem 0;text-align:left;
 border-bottom:1px solid #ddd;vertical-align:top}
a{color:inherit}code{font-family:Consolas,"DejaVu Sans Mono",monospace;font-size:.9em}
@media (max-width:900px){body{width:92%;padding-left:4%}h1,h2,p,dl,table,section>.main{width:100%}
 section>aside{float:none;width:auto;margin:1rem 0;padding:.6rem .8rem;border-left:3px solid #ccc;background:#f7f7ee}}
"""


def esc(s): return html.escape(s or "", quote=False)


def flexiargs():
    """{R-id: parsed flexiarg} for the library/aif files that carry @holds-at."""
    out = {}
    for f in sorted(glob.glob(os.path.join(LIB, "*.flexiarg"))):
        text = open(f).read()
        m = re.search(r"^@holds-at\s+([^;\n]+)", text, re.M)
        if not m: continue
        d = {"file": os.path.relpath(f, os.path.expanduser("~/code")),
             "id": (re.search(r"^@flexiarg\s+(\S+)", text, re.M) or [None, ""])[1],
             "title": (re.search(r"^@title\s+(.+)$", text, re.M) or [None, ""])[1].strip()}
        c = re.search(r"^!\s*conclusion:\s*(.+)$", text, re.M)
        d["conclusion"] = c.group(1).strip() if c else None
        for name in ["context"] + PARTS:
            mm = re.search(r"^\s*\+\s*" + name + r":[ \t]*(.*?)(?=^\s*\+\s*[A-Za-z-]+:|\Z)", text, re.M | re.S)
            d[name] = re.sub(r"\s+", " ", mm.group(1)).strip() if mm else None
        for rid in m.group(1).split():
            out.setdefault(rid, d)
    return out


def catalogue(row):
    """The catalogue paragraph split into the same parts, for a row with no flexiarg."""
    for p in row["ends"]["catalogue"]["pointers"]:
        t = re.sub(r"\\worknote\{.*", "", p.get("text") or "", flags=re.S)
        d = {"file": "p4ng/sec-catalog.tex", "id": None, "title": p.get("name"), "conclusion": None, "context": None}
        marks = [("IF", r"\\textbf\{If\}"), ("HOWEVER", r"\\textbf\{However\}"), ("THEN", r"\\textbf\{Then\}"),
                 ("BECAUSE", r"\\textbf\{Because\}")]
        for i, (name, pat) in enumerate(marks):
            nxt = marks[i + 1][1] if i + 1 < len(marks) else r"\Z"
            mm = re.search(pat + r"\s*(.*?)\s*(?=" + nxt + ")", t, re.S)
            d[name] = re.sub(r"\s+", " ", mm.group(1)).replace("~", " ").strip() if mm else None
        return d
    return None


def anchor(rid, title):
    """The id pandoc gives the supplement's section heading '## R2. Observation vector'."""
    s = f"{rid}. {title}".lower()
    s = re.sub(r"[^a-z0-9 ._-]", "", s)
    return re.sub(r"\s+", "-", s.strip())


def margin(row, dropped):
    rid = row["id"]; lp = row["ends"]["lean"]["pointers"]
    matches = [p for p in lp if p.get("status") == "ok" and p.get("reading") == "matches"]
    reached = [p for p in matches if sup.reach_of(p.get("reading-against"))[0]]
    unread = [p for p in reached if sup.reach_of(p.get("reading-against"))[1] != "a click reaches it"]
    o = ["<aside>"]
    o.append('<span class="badge exists">Artifact Exists</span> ' if reached else '<span class="badge none">no Artifact Exists</span> ')
    o.append('<span class="badge none">not yet Evaluated</span>')
    o.append(f"<p style='width:auto;font-size:inherit;margin:.4rem 0'>Lean items: {len(reached)} with the badge, "
             f"{len(matches)} read as matching, {len(lp)} named.")
    if reached and len(unread) == len(reached):
        o.append(' <span class="warn">The code runs on a click and is recorded; the selection does not read its result.</span>')
    elif unread:
        o.append(' <span class="warn">Part of the code runs on a click without the selection reading its result.</span>')
    o.append("</p>")
    if matches:
        o.append("<h3>Lean that matches the click</h3><ul>")
        for p in matches:
            ok, txt = sup.reach_of(p.get("reading-against"))
            o.append(f"<li><code>{esc(p['name'].split('DarkTower.')[-1])}</code><br>against "
                     f"<code>{esc((p.get('reading-against') or '').replace('futon2.aif.', ''))}</code>: {esc(txt)}</li>")
        o.append("</ul>")
    if rid in wm_map.VALUE_CHECK:
        o.append("<h3>Same-value check</h3><p style='width:auto;font-size:inherit;margin:.2rem 0'>Script agrees on named inputs.</p>")
    todo = [t for t in row.get("todo") or [] if not t.startswith("add Hazel")]
    keep = [t for t in todo if not PRIVATE.search(t)]
    dropped[0] += len(todo) - len(keep)
    if keep:
        o.append("<h3>Not covered</h3><ul>" + "".join(f"<li>{esc(t)}</li>" for t in keep) + "</ul>")
    title = wm_map.TITLE.get(rid, row.get("title") or "")
    o.append(f'<p style="width:auto;font-size:inherit"><a href="{SUPP}#{anchor(rid, title)}">Lean source and reading notes in the supplement</a></p>')
    o.append("</aside>")
    return "".join(o), bool(reached), ("no" if reached and len(unread) == len(reached) else "partly" if unread else "yes" if reached else "")


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else OUT
    chk = json.load(open(sup.CHECK)); fx = flexiargs()
    rows = [r for r in chk["rows"] if r["id"].startswith("R")]
    dropped = [0]; body = []; toc = []; n_fx = 0
    for row in rows:
        rid = row["id"]; d = fx.get(rid)
        if d: n_fx += 1
        else: d = catalogue(row)
        side, has, read = margin(row, dropped)
        req = sup.requirement(row)
        toc.append((rid, d["title"] if d else "", has, read))
        o = [f'<section id="{rid}"><h2>{rid}. {esc(d["title"] if d else wm_map.TITLE.get(rid, ""))}</h2>', side, '<div class="main">']
        if req: o.append(f'<p class="req"><em>Requirement.</em> {esc(req)}</p>')
        if d:
            if d.get("conclusion"): o.append(f"<p>{esc(d['conclusion'])}</p>")
            o.append("<dl>")
            if d.get("context"): o.append(f"<dt>Context</dt><dd>{esc(d['context'])}</dd>")
            for name in PARTS:
                o.append(f"<dt>{name.capitalize()}</dt><dd>{esc(d.get(name)) if d.get(name) else '<em>not stated in the source</em>'}</dd>")
            o.append("</dl>")
            src = f"<code>{esc(d['id'])}</code>, <code>{esc(d['file'])}</code>" if d.get("id") else f"catalogue paragraph, <code>{esc(d['file'])}</code> (no pattern file names this requirement)"
            o.append(f'<p style="font-size:1rem;color:#555">Source: {src}</p>')
        o.append("</div></section>")
        body.append("".join(o))
    head = [
        "<h1>The War Machine patterns, with their Lean status</h1>",
        '<p class="sub">An outline for the paper: one pattern per requirement R1 to R20, each beside what the Lean supplement says about it.</p>',
        f"<p>Generated by <code>scripts/wm_paper_outline.py</code> (checker run {esc(str(chk.get('checked-at')))}). "
        f"The pattern text in the main column is copied unchanged from the pattern library ({n_fx} of {len(rows)} rows) "
        "or, where no pattern file names the requirement, from the paper's catalogue paragraph. Each pattern file's "
        "implementation notes are left out. The margin is computed from the requirement checklist, as the "
        f'<a href="{SUPP}">supplement</a> is; the badges are explained there. No click has yet produced a run certificate, '
        "so no row is Evaluated.</p>",
        "<table><tr><th></th><th>pattern</th><th>Artifact Exists</th><th>read by the selection</th></tr>"
        + "".join(f'<tr><td><a href="#{rid}">{rid}</a></td><td>{esc(t)}</td><td>{"yes" if h else "no"}</td><td>{r}</td></tr>'
                  for rid, t, h, r in toc) + "</table>",
    ]
    page = ("<!DOCTYPE html><html lang='en'><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>"
            "<title>War Machine patterns with their Lean status</title><style>" + CSS + "</style></head><body>"
            + "".join(head) + "".join(body) + "</body></html>")
    open(out, "w").write(page)
    print(f"wrote {out}: {len(rows)} rows, {n_fx} from pattern files, {dropped[0]} margin lines left out for names")


if __name__ == "__main__":
    main()
