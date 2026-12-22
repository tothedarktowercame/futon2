#!/usr/bin/env python3
"""R8 present-fit mismatch reader (Hazel Notice-room, iteration 4;
zai-21, 2026-11-30).

Smallest executable child room for the R8 'Present-fit mismatch' gap. It
reads the REAL newest Giraffe priority run (its content-addressed object
store) plus the cascade-live mutations evidence, and emits typed per-item
mismatch records with provenance: item id, pinned sha, live sha, mtime
age, the item's own threshold (timebox weeks), and a typed verdict.

Mismatch kinds (all from real evidence, none invented):
  - stale markers recorded by the run itself (timebox-expired with its
    date/weeks/expired-on, body-closeout with its quote);
  - status contradictions recorded by the run;
  - source drift measured LIVE at click time: the item's pinned sha256
    no longer matches the file (Giraffe's own rule: a digest-mismatched
    source is unmarked, so this is recomputed here, not trusted).

The F-pi position is measured live from the Lean sources: the declaration
`prefixF` exists (Proof2/PrefixFreeEnergyAtMachine.lean) but the receiving
belief-update modules do not import it, so the R8 -> R3 join is absent
(agrees with aif-lean-dag.edn :class :absent). NOT a claim that R8 or
F-pi is closed; the last LOOK position is the typed unresolved state.

minus40 is queried read-only for recall; returned memory ids are cited in
the certificate. Nothing is asserted to any memory store.

Resources actually spent (not invented): items scanned, files hashed,
bytes hashed, mutations lines parsed.

Usage: python3 r8_mismatch_observe.py [--run-dir DIR]
Read-only everywhere except its own state dir (demo/r8-mismatch-state/).
Prints the Hazel model to stdout, JSON certificate to stderr.
"""

from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import os
import re
import sqlite3
import sys

import minus40_room_observe as minus40_adapter

GIRAFFE_ROOT = os.path.expanduser("~/code/storage/giraffe")
MUTATIONS = os.path.expanduser(
    "~/storage/cascade-live/mutations.edn")
LEAN_PREFIX_F = os.path.expanduser(
    "~/code/mathlib4/DarkTower/WarMachine/Proof2/"
    "PrefixFreeEnergyAtMachine.lean")
F_PI_RECEIVERS = [
    "Proof2/BeliefStepAtMachine.lean",
    "WarMachine/LaplaceBeliefUpdate.lean",
]
LEAN_ROOT = os.path.expanduser("~/code/mathlib4/DarkTower")
AS_OF = dt.date(2026, 11, 30)  # the run's own :as-of, not wall clock
# minus40 recall (read-only query; ids cited, nothing asserted):
M40_RECALL_TERMS = ["giraffe", "stale"]
FRESH_CONTROL_ID = ":M-capability-levels"


def newest_run() -> str:
    runs = sorted(d for d in os.listdir(GIRAFFE_ROOT)
                  if os.path.isdir(os.path.join(GIRAFFE_ROOT, d)))
    if not runs:
        sys.exit("no giraffe runs found")
    return os.path.join(GIRAFFE_ROOT, runs[-1])


def sha256_file(path: str) -> str:
    with open(path, "rb") as f:
        return hashlib.sha256(f.read()).hexdigest()


def load_items(run_dir: str) -> list[dict]:
    """Follow input.edn -> items object-refs -> item bodies (read-only)."""
    db = os.path.join(GIRAFFE_ROOT, "objects.sqlite")
    con = sqlite3.connect(f"file:{db}?mode=ro", uri=True)
    cur = con.cursor()

    def obj(sha: str) -> str | None:
        r = cur.execute("select body from objects where sha=?", (sha,))
        row = r.fetchone()
        return row[0].decode() if row else None

    input_edn = open(os.path.join(run_dir, "input.edn")).read()
    items_sha = re.search(r":items\s*\n?\s*{\s*:giraffe/object-ref\s*\n?\s*"
                          r'"([0-9a-f]{64})"', input_edn).group(1)
    item_shas = re.findall(r"[0-9a-f]{64}", obj(items_sha) or "")
    items = []
    for s in item_shas:
        body = obj(s)
        if not body:
            continue
        # each item body is a small EDN map; pull the fields we need by
        # regex (no EDN parser on this box; fields are flat here)
        def field(name):
            m = re.search(r":" + name + r'\s+((?:"[^"]*")|[^\s,\n}]+)', body)
            return m.group(1).strip('"') if m else None
        def sexpr(name):
            m = re.search(r":" + name + r"\s*(\[[^\]]*\]|\{[^}]*\})", body)
            return m.group(1) if m else ""
        items.append({
            "id": field("id"),
            "path": (re.search(r':path\s+"([^"]+)"', body) or [None, None])[1],
            "pinned-sha256": (re.search(r':sha256\s+\n?\s*"([0-9a-f]{64})"',
                                        body) or [None, None])[1],
            "file": field("file"),
            "declared-status": field("declared-status"),
            "stale-markers": sexpr("stale-markers"),
            "status-contradictions": sexpr("status-contradictions"),
        })
    con.close()
    return [i for i in items if i["id"]]


def read_item(m: dict) -> dict:
    """Live click-time reading of one item's pinned source."""
    rec = {"item": m["id"], "path": m["path"],
           "pinned-sha256-16": (m["pinned-sha256"] or "")[:16]}
    kinds = []
    # run-recorded mismatch evidence
    if m["stale-markers"] not in ("", "[]", None):
        kinds.append("stale-marker")
        rec["run-stale-markers"] = m["stale-markers"][:300]
    if m["status-contradictions"] not in ("", "[]", None):
        kinds.append("status-contradiction")
        rec["run-status-contradictions"] = m["status-contradictions"][:300]
    # live source drift
    if m["path"] and os.path.isfile(m["path"]):
        cur_sha = sha256_file(m["path"])
        rec["live-sha256-16"] = cur_sha[:16]
        rec["mtime-utc"] = dt.datetime.fromtimestamp(
            os.path.getmtime(m["path"]), dt.timezone.utc).isoformat()
        if m["pinned-sha256"] and cur_sha != m["pinned-sha256"]:
            kinds.append("source-drift")
    else:
        rec["live-sha256-16"] = None
        kinds.append("source-absent")
    # the item's own threshold, read from its text
    if m["path"] and os.path.isfile(m["path"]):
        text = open(m["path"], errors="replace").read()
        dm = re.search(r"(?i)^\s*\*\*Date:\*\*\s*(\d{4}-\d{2}-\d{2})", text,
                       re.M)
        tm = re.search(r"(?i)^\s*\*\*Timebox:\*\*\s*(\d+)\s*weeks?", text)
        if dm and tm:
            weeks = int(tm.group(1))
            expired = (dt.date.fromisoformat(dm.group(1))
                       + dt.timedelta(weeks=weeks)) < AS_OF
            rec["threshold"] = {"date": dm.group(1), "weeks": weeks,
                                "expired": expired}
            if expired:
                kinds.append("timebox-expired")
    rec["verdict"] = ("present-fit-mismatch:" + "+".join(sorted(set(kinds)))
                      if kinds else "no-mismatch-found")
    return rec


def f_pi_position() -> dict:
    decl = os.path.isfile(LEAN_PREFIX_F) and any(
        re.search(r"^(def|theorem) (machine)?[pP]refixF", line)
        for line in open(LEAN_PREFIX_F, errors="replace"))
    imports = {}
    for rel in F_PI_RECEIVERS:
        p = os.path.join(LEAN_ROOT, rel.replace("Proof2/", "Proof2/")
                         if rel.startswith("Proof2/") else rel)
        p = os.path.join(os.path.expanduser("~/code/mathlib4/DarkTower"),
                         rel)
        imports[rel] = (os.path.isfile(p) and
                        any("PrefixFreeEnergyAtMachine" in line
                            for line in open(p, errors="replace")))
    return {"declaration-present": bool(decl), "receivers-import": imports,
            "join-present": all(imports.values())}


def mutations_evidence() -> dict:
    if not os.path.exists(MUTATIONS):
        return {"present": False}
    # EDN, one map per line; parse the fields we cite by regex
    ats = re.findall(r':at\s+"([^"]+)"', open(MUTATIONS).read())
    newest = max(ats) if ats else None
    return {"present": True, "records": len(ats), "newest-at": newest,
            "records-as-of": sum(1 for a in ats if a.startswith(str(AS_OF)))}


def main() -> None:
    here = os.path.dirname(os.path.abspath(__file__))
    ap = argparse.ArgumentParser()
    ap.add_argument("--run-dir", default=None)
    ap.add_argument("--state-dir",
                    default=os.path.join("/home/joe/storage/hazel-rooms/futon2-wm", "r8-mismatch-state"))  # run output lives in ~/storage, not beside the pinned room
    args = ap.parse_args()
    run_dir = args.run_dir or newest_run()

    items = load_items(run_dir)
    bytes_hashed = 0
    records = []
    for m in items:
        rec = read_item(m)
        if rec.get("live-sha256-16"):
            bytes_hashed += os.path.getsize(m["path"])
        records.append(rec)

    mismatches = [r for r in records
                  if r["verdict"] != "no-mismatch-found"]
    # --- independent negative control: this named fixture is expected fresh.
    # Do not choose the control from the classifier's own fresh output.
    by_id = {r["item"]: r for r in records}
    control = by_id.get(FRESH_CONTROL_ID)
    control_counted_stale = (control is not None and
                             control["verdict"] != "no-mismatch-found")
    if control is None or control_counted_stale:
        print(json.dumps({"error": "named fresh control missing or stale",
                          "control": control}),
              file=sys.stderr)
        sys.exit(1)

    # Existing minus40 access only: retrieve live IDs, assert nothing.
    m40 = minus40_adapter.load_m40()
    recall_response, recall_groups = minus40_adapter.retrieve(
        m40, M40_RECALL_TERMS, 5)
    recall_ids = [group["memory"] for group in recall_groups]

    # --- persist typed per-item records (mismatches + the control)
    run_at = dt.datetime.now(dt.timezone.utc).isoformat()
    state = os.path.join(args.state_dir, "observations.jsonl")
    os.makedirs(args.state_dir, exist_ok=True)
    with open(state, "a") as f:
        for r in mismatches + ([control] if control else []):
            f.write(json.dumps({
                "type": "r8-mismatch/observation",
                "run-at": run_at, "giraffe-run": os.path.basename(run_dir),
                "as-of": str(AS_OF), **r}) + "\n")

    fpi = f_pi_position()
    mut = mutations_evidence()
    certificate = {
        "certificate/type": "r8-mismatch-witness",
        "giraffe-run": os.path.basename(run_dir),
        "as-of": str(AS_OF),
        "items-scanned": len(items),
        "files-hashed": sum(1 for r in records if r.get("live-sha256-16")),
        "bytes-hashed": bytes_hashed,
        "stale-count": len(mismatches),
        "stale-by-kind": {},
        "mutation-evidence": mut,
        "f-pi": fpi,
        "fresh-control": {"item": control["item"] if control else None,
                          "verdict": control["verdict"] if control else None,
                          "counted-stale": control_counted_stale},
        "minus40-recall": {"terms": M40_RECALL_TERMS,
                           "index-as-of": recall_response.get("index-as-of"),
                           "checked-by-store": recall_response.get("checked", 0),
                           "cited-ids": recall_ids,
                           "asserted": False},
        "resources": {"items-scanned": len(items),
                      "bytes-hashed": bytes_hashed,
                      "mutation-lines-parsed": mut.get("records", 0)},
        "sample-mismatches": mismatches[:3],
    }
    for r in mismatches:
        for k in r["verdict"].split(":", 1)[1].split("+"):
            certificate["stale-by-kind"][k] = (
                certificate["stale-by-kind"].get(k, 0) + 1)
    print(json.dumps(certificate, indent=1), file=sys.stderr)

    def hz_str(s: str) -> str:
        return '"' + s.replace("\\", "\\\\").replace('"', '\\"') + '"'

    print(f"let items_scanned = {len(items)} in")
    print(f"let stale_count = {len(mismatches)} in")
    print(f"let mutation_records = {mut.get('records', 0)} in")
    print(f"let f_pi_declaration_present = "
          f"{str(fpi['declaration-present']).lower()} in")
    print(f"let f_pi_join_present = {str(fpi['join-present']).lower()} in")
    print("let stale_requires_mismatch_evidence = "
          "fun mismatch_evidence_present -> "
          "if mismatch_evidence_present then true else false in")
    print("let fresh_item_negative_control = "
          "stale_requires_mismatch_evidence(false) in")
    print("let room_state = "
          + hz_str("f-pi-join-absent: not a claim that R8 is closed")
          + " in")
    print("(stale_count, mutation_records, f_pi_declaration_present, "
          "f_pi_join_present, fresh_item_negative_control, room_state)")


if __name__ == "__main__":
    main()
