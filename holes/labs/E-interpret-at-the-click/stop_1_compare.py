#!/usr/bin/env python3
"""Stop 1: set a reader's concern graph for one mission against the sealed one.

usage: stop_1_compare.py SEAL.json MISSION READER.json...

Fields and rules (shape of reading 3: serves, also-serves, lacks, wants):
  serves  MUST AGREE   reader's primary equals the seal's serves token.
  wants   MUST AGREE   reader's one row is among the seal's rows.
  lacks   MUST AGREE   some reader `lacks` object is the seal's: the same token,
                       or, for mints, cited lines that overlap the seal mint's.
  also-serves, about   MAY DIFFER; printed, never a failure.
Mints carry no shared id, so overlap of cited lines is the stand-in for "the
same thing" here; a mint round (three verdicts) is the fuller test.
"""
import json, sys
def graph(path, mission):
    d = json.load(open(path)); g = d["graphs"]
    return d.get("reader", path), g.get(mission) or g.get("mission:" + mission)
def objs(g, t): return [s for s in g["statements"] if s["type"] == t]
def span(g, s):
    if s["object"].startswith("mint:"):
        m = [m for m in g.get("mints", []) if m["id"] == s["object"]]
        if m: return m[0]["cite"]
    return s["cite"]
def overlap(a, b): return a[0] <= b[1] and b[0] <= a[1]
def main():
    seal_path, mission, readers = sys.argv[1], sys.argv[2], sys.argv[3:]
    _, seal = graph(seal_path, mission)
    s_serves = objs(seal, "serves")[0]["object"]
    s_rows = {s["object"] for s in objs(seal, "wants")}
    s_lacks = objs(seal, "lacks")
    ok_all = True
    for p in readers:
        who, g = graph(p, mission)
        prim = [s["object"] for s in objs(g, "serves")]
        row = [s["object"] for s in objs(g, "wants")]
        a = prim == [s_serves]
        b = bool(row) and all(r in s_rows for r in row)
        c = any((l["object"] == sl["object"] and not l["object"].startswith("mint:"))
                or overlap(span(g, l), span(seal, sl))
                for l in objs(g, "lacks") for sl in s_lacks)
        ok = a and b and c; ok_all &= ok
        print(f"{who}: {'AGREES' if ok else 'DIFFERS'}")
        print(f"   serves  {'ok  ' if a else 'DIFF'} reader {prim} seal {s_serves}")
        print(f"   wants   {'ok  ' if b else 'DIFF'} reader {row} seal {sorted(s_rows)}")
        print(f"   lacks   {'ok  ' if c else 'DIFF'} reader {[(l['object'], span(g, l)) for l in objs(g, 'lacks')]} seal {[(l['object'], span(seal, l)) for l in s_lacks]}")
        print(f"   may differ: also-serves {[s['object'] for s in objs(g, 'also-serves')]}; about {[s['object'] for s in objs(g, 'about')]} (seal about {[s['object'] for s in objs(seal, 'about')]})")
    sys.exit(0 if ok_all else 1)
main()
