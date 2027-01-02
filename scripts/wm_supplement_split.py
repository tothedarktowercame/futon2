#!/usr/bin/env python3
"""Split the built supplement page into the main page and a history page.

Joe, 2027-01-02: the old pinned Lean (the R1 to R20 rows and the earlier plans) moves out of the
main document, and a build list says what is being built now. Nothing is deleted: every section
not kept on the main page goes, in its order, to the history page.

usage: wm_supplement_split.py PAGE.html HISTORY.html PROGRESS.json
Rewrites PAGE.html in place and writes HISTORY.html beside it.
"""
import html
import json
import os
import re
import sys

KEEP = ("lean-pattern-cascade", "wm-variables")
TITLE = "The War Machine in Lean: what is being built"
HISTORY_TITLE = "The War Machine in Lean: earlier material"
WHAT = (
    "<section id=\"what-is-built\"><h2>What is being built</h2>"
    "<p>An active inference agent with three layers, all on one engine: layer 1 chooses a mission, "
    "layer 2 plans within it, layer 3 chooses a piece of work. The specification is the Lean in "
    "<code>mathlib4</code> (branch <code>darktower</code>, <code>DarkTower/AIF</code> and "
    "<code>DarkTower/WarMachine</code>). The Clojure is written from those statements and each layer "
    "ends in a certificate that checks the run's record against the Lean.</p></section>")
DIAGRAM_NOTE = (
    "<p><em>The drawing dates from 2026-12-15. It does not yet show every variable in the table "
    "below; it is to be redrawn.</em></p>")


def chunks(body):
    """Cut the flat body at each top-level <section id=...> and each <h2 id=...> outside a section."""
    cuts, depth = [], 0
    for m in re.finditer(r'<section\b[^>]*>|</section>|<h2 id="([^"]+)"', body):
        tok = m.group(0)
        if tok.startswith("</section"):
            depth -= 1
        elif tok.startswith("<section"):
            if depth == 0:
                ident = re.search(r'id="([^"]+)"', tok)
                cuts.append((m.start(), ident.group(1) if ident else "section-%d" % m.start()))
            depth += 1
        elif depth == 0:
            cuts.append((m.start(), m.group(1)))
    if depth != 0:
        raise SystemExit("unbalanced <section> tags: depth %d" % depth)
    out = []
    for i, (start, ident) in enumerate(cuts):
        end = cuts[i + 1][0] if i + 1 < len(cuts) else len(body)
        out.append((ident, body[start:end]))
    return body[:cuts[0][0]], out


def ids_in(text):
    return set(re.findall(r'\bid="([^"]+)"', text))


def build_list(p):
    e = html.escape
    rows = ["<section id=\"build-now\"><h2>The build now</h2>",
            "<p>Updated %s. %s</p>" % (e(p["updated"]), e(p["live_click"]["today"]))]
    stages = p["live_click"]["stages"]
    done = sum(1 for s in stages if s["reached"])
    rows.append("<h3>What a live click reaches: %d of %d</h3>" % (done, len(stages)))
    rows.append("<p><progress max=\"%d\" value=\"%d\"></progress></p><ol>" % (len(stages), done))
    for s in stages:
        rows.append("<li>%s: <strong>%s</strong></li>" % (e(s["name"]), "reached" if s["reached"] else "not yet"))
    rows.append("</ol>")
    items = p["lean"]["items"]
    ver = sum(1 for i in items if i["state"] == "verified")
    rows.append("<h3>The Lean: %d of %d items verified</h3><p>%s</p>" % (ver, len(items), e(p["lean"]["note"])))
    rows.append("<p><progress max=\"%d\" value=\"%d\"></progress></p>" % (len(items), ver))
    rows.append("<table><thead><tr><th>Item</th><th>What it states</th><th>State</th></tr></thead><tbody>")
    for i in items:
        rows.append("<tr><td>%d</td><td>%s</td><td>%s</td></tr>" % (i["n"], e(i["name"]), e(i["state"])))
    rows.append("</tbody></table>")
    rows.append("<h3>The Clojure: units still to merge</h3><p>%s</p>" % e(p["clojure"]["note"]))
    rows.append("<table><thead><tr><th>Part</th><th>Left</th></tr></thead><tbody>")
    for part in p["clojure"]["parts"]:
        rows.append("<tr><td>%s</td><td>%s</td></tr>" % (e(part["part"]), e(part["left"])))
    rows.append("</tbody></table><p>%s</p></section>" % e(p["completion"]))
    return "".join(rows)


def main():
    page, history, progress = sys.argv[1:4]
    s = open(page).read()
    b0 = s.index("<body>") + len("<body>")
    b1 = s.rindex("</body>")
    head, body, tail = s[:b0], s[b0:b1], s[b1:]
    styles = re.findall(r"<style\b.*?</style>", body, re.S)
    body = re.sub(r"<style\b.*?</style>", "", body, flags=re.S)
    head = head.replace("</head>", "".join(styles) + "</head>", 1)
    lead, parts = chunks(body)
    ids = [i for i, _ in parts]
    missing = [k for k in KEEP if k not in ids]
    if missing:
        raise SystemExit("sections to keep are missing from the page: %s" % missing)
    kept = dict((i, t) for i, t in parts if i in KEEP)
    moved = [(i, t) for i, t in parts if i not in KEEP]
    hist_name = os.path.basename(history)
    main_name = os.path.basename(page).replace(".tmp", "")
    moved_ids = set()
    for _, t in moved:
        moved_ids |= ids_in(t)
    kept_ids = set()
    for t in kept.values():
        kept_ids |= ids_in(t)

    def relink(text, targets, other):
        def fix(m):
            return 'href="%s#%s"' % (other, m.group(1)) if m.group(1) in targets else m.group(0)
        return re.sub(r'href="#([^"]+)"', fix, text)

    lead_main = re.sub(r'<h1 class="title">.*?</h1>', '<h1 class="title">%s</h1>' % TITLE, lead, flags=re.S)
    lead_hist = re.sub(r'<h1 class="title">.*?</h1>', '<h1 class="title">%s</h1>' % HISTORY_TITLE, lead, flags=re.S)
    diagram = kept["lean-pattern-cascade"].replace("</h2>", "</h2>" + DIAGRAM_NOTE, 1)
    link = ("<section id=\"earlier-material\"><h2>Earlier material</h2><p>The rows R1 to R20, the earlier "
            "build plans, the log of changes since an older pin, and the appendix on Hazel and "
            "DiagramProver are on <a href=\"%s\">the history page</a>. They describe the Lean at "
            "earlier commits and have not been read against the present one.</p></section>" % hist_name)
    main_body = (lead_main + WHAT + build_list(json.load(open(progress))) + diagram
                 + kept["wm-variables"] + link)
    main_body = relink(main_body, moved_ids - kept_ids, hist_name)
    banner = ("<aside style=\"border:3px solid #7d2525;background:#fde8e8;padding:.6rem 1rem;margin:1rem 0\">"
              "<strong>History.</strong> These sections were moved from <a href=\"%s\">the main page</a> "
              "on 2027-01-02. Each describes the Lean at the commit it names, which is well behind the "
              "present one, and several describe plans that were later set aside.</aside>" % main_name)
    hist_body = lead_hist + banner + "".join(t for _, t in moved)
    hist_body = relink(hist_body, kept_ids - moved_ids, main_name)
    title_re = re.compile(r"<title>.*?</title>", re.S)
    open(page, "w").write(title_re.sub("<title>%s</title>" % TITLE, head, 1) + main_body + tail)
    open(history, "w").write(title_re.sub("<title>%s</title>" % HISTORY_TITLE, head, 1) + hist_body + tail)
    print("main: %d sections kept; history: %d sections moved" % (len(kept), len(moved)))


if __name__ == "__main__":
    main()
