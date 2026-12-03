#!/usr/bin/env python3
"""Search the BECAUSE part alone of every complete library pattern.

Used by the War Machine's recruiting step (E-interpret-at-the-click, Stop 3):
a statement about why a want is open, or why it should close, is matched
against each pattern's regularity, not against its whole text.

Run with the pattern-search service's Python (it has sentence-transformers):
    ~/code/futon3a/.venv/bin/python3 scripts/because_search.py \
        --library ~/code/futon3/library --cache ~/storage/wm-because-index < request.json
request:  {"queries": ["…", …], "top": 14}
response: {"library-sha256": …, "patterns": N, "results": [[{"pattern","score","because"}, …], …]}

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

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--library", required=True)
    ap.add_argument("--cache", required=True)
    ap.add_argument("--model", default="sentence-transformers/all-MiniLM-L6-v2")
    a = ap.parse_args()
    req = json.load(sys.stdin)
    rows = index(os.path.expanduser(a.library))
    sha = hashlib.sha256(json.dumps(rows, ensure_ascii=False).encode()).hexdigest()
    import numpy as np
    from sentence_transformers import SentenceTransformer
    model = SentenceTransformer(a.model)
    cache = os.path.expanduser(a.cache); os.makedirs(cache, exist_ok=True)
    f = os.path.join(cache, sha + ".npy")
    if os.path.exists(f):
        E = np.load(f)
    else:
        E = model.encode([b for _, b in rows], normalize_embeddings=True, batch_size=64, show_progress_bar=False)
        np.save(f, E)
    top = int(req.get("top", 14)); results = []
    for q in req["queries"]:
        s = E @ model.encode([q], normalize_embeddings=True)[0]
        results.append([{"pattern": rows[i][0], "score": round(float(s[i]), 4), "because": rows[i][1]}
                        for i in np.argsort(-s)[:top]])
    json.dump({"library-sha256": sha, "patterns": len(rows), "model": a.model, "results": results},
              sys.stdout, ensure_ascii=False)

if __name__ == "__main__":
    main()
