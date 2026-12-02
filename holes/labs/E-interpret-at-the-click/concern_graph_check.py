#!/usr/bin/env python3
"""Mechanical check and agreement measures for concern graphs.

Usage: concern_graph_check.py PACK MISSIONS_DIR READER.json [READER.json ...]

A reader file is {"reader": "...", "graphs": {"M-x": {"mints": [...], "statements": [...]}}}.
A statement is kept only if its type is declared, its object is a pack token or an
admitted mint, its cited lines exist, and its quote is the file's text at those lines
(whitespace-normalised). A mint is admitted only with a name, a cite, a quote that
checks, and at least one typed link to a pack token. Prints per-reader drops and
pairwise agreement on kept statements. Reads only; writes nothing.
"""
import itertools, json, re, sys

def norm(s): return re.sub(r"\s+", " ", s).strip()

def quote_ok(lines, cite, quote):
    if not (isinstance(cite, list) and len(cite) == 2 and all(isinstance(n, int) for n in cite)): return "cite-shape"
    a, b = cite
    if not (1 <= a <= b <= len(lines)): return "cite-range"
    if not isinstance(quote, str) or not norm(quote): return "quote-empty"
    return None if norm(quote) in norm("\n".join(lines[a-1:b])) else "quote-not-at-lines"

def check(pack, missions_dir, reader):
    ids = {t["id"] for t in pack["tokens"]}
    kept, drops = {}, []
    for mid, g in reader.get("graphs", {}).items():
        try: lines = open(f"{missions_dir}/{mid}.md").read().split("\n")
        except OSError: drops.append((mid, None, "mission-not-pinned")); continue
        mints = {}
        for m in g.get("mints", []):
            why = quote_ok(lines, m.get("cite"), m.get("quote"))
            links = [l for l in m.get("links", []) if l.get("type") in pack["mint-link-types"] and l.get("to") in ids]
            if not m.get("name"): why = why or "mint-unnamed"
            if not links: why = why or "mint-unlinked"
            if why: drops.append((mid, m.get("id"), why))
            else: mints[m.get("id")] = sorted((l["type"], l["to"]) for l in links)
        out = []
        for s in g.get("statements", [])[:8]:
            why = None
            if s.get("type") not in pack["statement-types"]: why = "type-undeclared"
            elif s.get("type") == "wants":
                # a want's object is one of the mission's own checklist rows: row:<line>
                m = re.fullmatch(r"row:(\d+)", str(s.get("object")))
                n = int(m.group(1)) if m else 0
                if not (m and 1 <= n <= len(lines) and re.match(r"^[-*]\s+\[[ xX]\]\s+\S", lines[n-1])): why = "not-a-checklist-row"
                else: why = quote_ok(lines, s.get("cite"), s.get("quote"))
            elif s.get("object") not in ids and s.get("object") not in mints: why = "object-unknown"
            else: why = quote_ok(lines, s.get("cite"), s.get("quote"))
            if why: drops.append((mid, s.get("object"), why))
            else:
                obj = s["object"]
                # two readers' mints are the same thing when they link the same way
                key = obj if (obj in ids or s["type"] == "wants") else "mint:" + json.dumps(mints[obj])
                out.append((s["type"], key))
        for s in g.get("statements", [])[8:]: drops.append((mid, s.get("object"), "over-eight"))
        kept[mid] = set(out)
    return kept, drops

def jaccard(a, b): return (len(a & b) / len(a | b)) if (a | b) else None

def main(argv):
    pack = json.load(open(argv[1])); missions_dir = argv[2]
    readers = {}
    for path in argv[3:]:
        r = json.load(open(path)); kept, drops = check(pack, missions_dir, r)
        readers[r.get("reader", path)] = kept
        n = sum(len(v) for v in kept.values())
        print(f"{r.get('reader', path)}: kept {n}, dropped {len(drops)}")
        for d in drops: print("   drop", d)
    names = sorted(readers)
    missions = sorted({m for k in readers.values() for m in k})
    for mid in missions:
        print(mid)
        for a, b in itertools.combinations(names, 2):
            sa, sb = readers[a].get(mid, set()), readers[b].get(mid, set())
            js = jaccard(sa, sb); jo = jaccard({o for _, o in sa}, {o for _, o in sb})
            f = lambda x: "n/a" if x is None else f"{x:.2f}"
            print(f"   {a} ~ {b}: statements {f(js)}  objects {f(jo)}  shared {sorted(sa & sb)}")
        serves = {n: sorted(o for t, o in readers[n].get(mid, set()) if t == "serves") for n in names}
        print("   serves:", serves)

if __name__ == "__main__": main(sys.argv)
