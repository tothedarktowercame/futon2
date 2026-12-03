#!/usr/bin/env python3
"""Search the BECAUSE part alone of every complete library pattern.

Used by the War Machine's recruiting step (E-interpret-at-the-click, Stop 3):
a statement about why a want is open, or why it should close, is matched
against each pattern's regularity, not against its whole text.

Run with the pattern-search service's Python (it has sentence-transformers):
    ~/code/futon3a/.venv/bin/python3 scripts/because_search.py \
        --library ~/code/futon3/library --cache ~/storage/wm-because-index < request.json
request:  {"queries": ["…", …], "top": 14, "per-pool": true}   (per-pool: `top` from each pool)
response: {"library-sha256": …, "patterns": N, "pools": {…},
           "results": [[{"pattern","score","because","pool"}, …], …]}

With --proposals DIR (象's turn records, ~/.emacs-graph/session-turn-analysis)
a second pool is searched too: patterns 象 proposed while marking up operator
turns that are not in the library. They are tagged "pool": "proposed".

A pattern is indexed only if it has all four parts and none is a scaffold
placeholder (the admission rule of the watcher's ingest). Embeddings are cached
under --cache, keyed by the sha256 of the indexed (id, BECAUSE) pairs, so a
library change rebuilds them and an unchanged library costs one model load.
"""
import argparse, hashlib, json, os, re, sys

PART = re.compile(r'(?ims)^[ \t]*\+[ \t]+(IF|HOWEVER|THEN|BECAUSE):[ \t]*(.*?)(?=^[ \t]*\+[ \t]+[A-Za-z][A-Za-z -]*:|\Z)')
HAS_SUB = re.compile(r'(?ims)^([ \t]*)\+[ \t]+(IF|HOWEVER|THEN|BECAUSE):[^\n]*\n(?:[ \t]*\n)*\1[ \t]+\+[ \t]')
PLACEHOLDERS = {
    "The structural tension above manifests in the following concrete shapes (see substructure)",
    "The applicability scope of the pattern (see substructure)",
}
NON_PATTERN_STYLES = {"specification", "argument"}
norm = lambda s: re.sub(r"\s+", " ", s).strip()

def parts(text):
    out = {}
    for m in PART.finditer(text):
        out.setdefault(m.group(1).upper(), norm(m.group(2)))
    return out

def index(library):
    rows = []
    for d, _, fs in os.walk(library):
        for f in sorted(fs):
            if not f.endswith(".flexiarg"):
                continue
            path = os.path.join(d, f)
            text = open(path, encoding="utf-8").read()
            style = re.search(r"(?m)^@style[ \t]+(\S+)", text)
            if style and style.group(1) in NON_PATTERN_STYLES:
                continue
            p = parts(text)
            # a header followed only by nested sub-blocks is a stated part
            stated = {k for k in ("IF", "HOWEVER", "THEN", "BECAUSE")
                      if p.get(k) and p[k].rstrip(".") not in PLACEHOLDERS}
            for m in HAS_SUB.finditer(text):
                if not p.get(m.group(2).upper()):
                    stated.add(m.group(2).upper())
            if stated != {"IF", "HOWEVER", "THEN", "BECAUSE"} or not p.get("BECAUSE"):
                continue
            rows.append((os.path.relpath(path, library)[: -len(".flexiarg")], p["BECAUSE"]))
    rows.sort()
    return rows

def proposals(turn_dir, library):
    """象's per-turn pattern proposals that are not in the library: the most
    recent complete wording per id, with how many turn records proposed it.
    Same reading of the files as futon3c/scripts/onboard_proposed_patterns.py."""
    import glob
    by = {}
    for path in glob.glob(os.path.join(turn_dir, "turn-*.candidates.json")):
        try:
            data = json.load(open(path, encoding="utf-8"))
        except (OSError, ValueError):
            continue
        items = data if isinstance(data, list) else data.get("candidates", [])
        for q in items if isinstance(items, list) else []:
            if not (isinstance(q, dict) and isinstance(q.get("id"), str)):
                continue
            if not all((q.get(k) or "").strip() for k in ("if", "however", "then", "because")):
                continue
            if os.path.exists(os.path.join(library, q["id"] + ".flexiarg")):
                continue
            e = by.setdefault(q["id"], {"records": set(), "mtime": 0, "because": ""})
            e["records"].add(os.path.basename(path)); m = os.path.getmtime(path)
            if m >= e["mtime"]:
                e["mtime"] = m; e["because"] = norm(q["because"])
    return sorted((i, e["because"], len(e["records"])) for i, e in by.items())

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--library", required=True)
    ap.add_argument("--cache", required=True)
    ap.add_argument("--proposals", help="directory of 象 turn records; adds a second pool, 'proposed'")
    ap.add_argument("--model", default="sentence-transformers/all-MiniLM-L6-v2")
    a = ap.parse_args()
    req = json.load(sys.stdin)
    library = os.path.expanduser(a.library)
    rows = [(i, b, "library", None) for i, b in index(library)]
    if a.proposals:
        rows += [(i, b, "proposed", n) for i, b, n in proposals(os.path.expanduser(a.proposals), library)]
    sha = hashlib.sha256(json.dumps(rows, ensure_ascii=False).encode()).hexdigest()
    import numpy as np
    from sentence_transformers import SentenceTransformer
    model = SentenceTransformer(a.model)
    cache = os.path.expanduser(a.cache); os.makedirs(cache, exist_ok=True)
    f = os.path.join(cache, sha + ".npy")
    if os.path.exists(f):
        E = np.load(f)
    else:
        E = model.encode([r[1] for r in rows], normalize_embeddings=True, batch_size=64, show_progress_bar=False)
        np.save(f, E)
    top = int(req.get("top", 14)); results = []
    for q in req["queries"]:
        s = E @ model.encode([q], normalize_embeddings=True)[0]
        order = np.argsort(-s)
        if req.get("per-pool"):
            # the proposed pool is four times the library's size and would
            # crowd it out of one shared list: take `top` from each pool
            picked = []
            for pool in ("library", "proposed"):
                picked += [i for i in order if rows[i][2] == pool][:top]
            picked.sort(key=lambda i: -s[i])
        else:
            picked = order[:top]
        results.append([dict({"pattern": rows[i][0], "score": round(float(s[i]), 4), "because": rows[i][1],
                              "pool": rows[i][2]}, **({"proposed-in-turns": rows[i][3]} if rows[i][3] else {}))
                        for i in picked])
    json.dump({"library-sha256": sha, "patterns": len(rows),
               "pools": {"library": sum(1 for r in rows if r[2] == "library"),
                         "proposed": sum(1 for r in rows if r[2] == "proposed")}, "model": a.model, "results": results},
              sys.stdout, ensure_ascii=False)

if __name__ == "__main__":
    main()
