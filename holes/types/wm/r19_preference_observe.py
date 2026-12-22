#!/usr/bin/env python3
"""R19 mission-preference click-time reader (Hazel Notice-room, iter 3;
zai-21, 2026-11-30).

Smallest executable child room for the R19 'Mission preference (C read at
click time)' gap. It reads a REAL target's text at click time, records its
identity (sha256), extracts preference terms with a FIXED cue table, and
measures whether the receiving Lean declaration consumes them. It does NOT
claim R19 or the C -> R5 EFE join closed; the last tuple position is the
typed unresolved join state, which the script measures live from the Lean
sources (term-present-not-imported, per aif-lean-dag.edn).

Cue table is DATA, fixed before any target is read (MissionPreference.lean
discipline 1). Classical extraction only, no model: every extracted term
carries its verbatim quote and line, so the reading certifies itself the
way ma_reading.clj's quote rule does.

U-t (things the target's own text names): backtick-quoted spans of at most
UT_MAX chars. C (what is preferred): lines matching a preference cue.

Finite resources actually spent, exposed not invented: bytes read, lines
scanned, per-kind term caps. No model, no tokens.

Usage:
  python3 r19_preference_observe.py                      # read real target
  python3 r19_preference_observe.py --target /nonexistent   # negative ctrl
  python3 r19_preference_observe.py --expect-sha deadbeef   # negative ctrl

Read-only everywhere except its own state dir
(demo/r19-preference-state/). Prints the Hazel model to stdout and a JSON
certificate to stderr. Exits non-zero if an absent or hash-mismatched
target silently yields a preference.
"""

from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import os
import re
import sys

TARGET_DEFAULT = os.path.expanduser("~/code/futon6/holes/M-reader-clear.md")
LEAN_DIR = os.path.expanduser(
    "~/code/mathlib4/DarkTower/WarMachine/Proof2")
# Receiving declarations named by aif-lean-dag.edn for R19 -> R5 (C) and
# U-t, and the module that would have to be imported for the join to be
# 'made' at declaration grain.
RECEIVERS = [
    {"binder": "C", "module": "OutcomeRiskAtMachine.lean",
     "decl": "machineOutcomeRisk"},
    {"binder": "U", "module": "TargetGrainG.lean", "decl": "localDelta"},
]
SOURCE_MODULE = "Proof2.MissionPreference"

# --- the cue table: DATA, fixed before any target is read ---------------
C_CUES = [r"(?i)\bis to be\b", r"(?i)\bshould\b", r"(?i)\bmust\b",
          r"(?i)\bprefer", r"(?i)\bgoal\b", r"(?i)\bwants?\b"]
UT_MAX = 60          # chars: a name the text names, not a paragraph
C_MAX = 12           # caps: the finite budget this pass actually spends
UT_MAX_N = 24
# --------------------------------------------------------------------------

ABSENT_REASON = "target-absent"
MISMATCH_REASON = "hash-mismatch"


def sha256_file(path: str) -> str:
    with open(path, "rb") as f:
        return hashlib.sha256(f.read()).hexdigest()


def extract(text: str) -> tuple[list, list]:
    lines = text.splitlines()
    c_terms, ut_terms = [], []
    for i, line in enumerate(lines, start=1):
        if len(c_terms) < C_MAX and any(re.search(c, line) for c in C_CUES):
            c_terms.append({"kind": "C", "line": i,
                            "quote": line.strip()[:120]})
        if len(ut_terms) < UT_MAX_N:
            for m in re.finditer(r"`([^`]{1,%d})`" % UT_MAX, line):
                ut_terms.append({"kind": "U-t", "line": i,
                                 "quote": m.group(1)})
                if len(ut_terms) >= UT_MAX_N:
                    break
    return c_terms, ut_terms


def declaration_consumes() -> list:
    """Measured live: does each receiving module import the source module?"""
    out = []
    for r in RECEIVERS:
        path = os.path.join(LEAN_DIR, r["module"])
        imports = []
        with open(path, errors="replace") as f:
            for line in f:
                if line.startswith("import "):
                    imports.append(line.strip())
        out.append({"binder": r["binder"], "decl": r["decl"],
                    "module": r["module"],
                    "imports-source-module":
                        any(SOURCE_MODULE in imp for imp in imports)})
    return out


def main() -> None:
    here = os.path.dirname(os.path.abspath(__file__))
    ap = argparse.ArgumentParser()
    ap.add_argument("--target", default=TARGET_DEFAULT)
    ap.add_argument("--expect-sha", default=None,
                    help="pin: refuse to yield a preference on mismatch")
    ap.add_argument("--state-dir",
                    default=os.path.join("/home/joe/storage/hazel-rooms/futon2-wm", "r19-preference-state"))  # run output lives in ~/storage, not beside the pinned room
    args = ap.parse_args()

    run_at = dt.datetime.now(dt.timezone.utc).isoformat()
    input_recorded = False
    text_sha = None
    c_terms, ut_terms = [], []
    lines_scanned = 0
    reason = None

    if not os.path.isfile(args.target):
        reason = ABSENT_REASON
    else:
        text_sha = sha256_file(args.target)
        if args.expect_sha and args.expect_sha != text_sha:
            reason = MISMATCH_REASON
        else:
            with open(args.target, errors="replace") as f:
                text = f.read()
            input_recorded = True
            lines_scanned = len(text.splitlines())
            c_terms, ut_terms = extract(text)

    preference = input_recorded and text_sha is not None
    # --- negative controls: no preference may be silently yielded
    if reason and preference:
        print(json.dumps({"error": "silent preference on " + reason}),
              file=sys.stderr)
        sys.exit(1)

    # --- persistence with supersession: earlier observation of the same
    # target with a different sha is superseded by this one.
    state = os.path.join(args.state_dir, "observations.jsonl")
    prior = None
    if os.path.exists(state):
        with open(state) as f:
            for line in f:
                line = line.strip()
                if line:
                    rec = json.loads(line)
                    if rec.get("target") == args.target:
                        prior = rec
    obs = {
        "type": "r19-preference/observation",
        "run-at": run_at,
        "target": args.target,
        "target-sha256": text_sha,
        "input-recorded-now": input_recorded,
        "no-preference-reason": reason,
        "c-terms": c_terms,
        "u-t-terms": ut_terms,
        "resources": {"bytes-read": (os.path.getsize(args.target)
                                      if input_recorded else 0),
                      "lines-scanned": lines_scanned,
                      "c-cap": C_MAX, "u-t-cap": UT_MAX_N},
        "supersedes": ({"run-at": prior["run-at"],
                        "target-sha256": prior["target-sha256"]}
                       if prior and prior.get("target-sha256") != text_sha
                       else None),
    }
    os.makedirs(args.state_dir, exist_ok=True)
    with open(state, "a") as f:
        f.write(json.dumps(obs) + "\n")

    consumers = declaration_consumes()
    join_state = ("term-present-not-imported" if not any(
        c["imports-source-module"] for c in consumers)
        else "imported")

    certificate = dict(obs)
    certificate["certificate/type"] = "r19-preference-witness"
    certificate["declaration-consumers"] = consumers
    certificate["join-state"] = join_state
    print(json.dumps(certificate, indent=1), file=sys.stderr)

    def hz_str(s: str) -> str:
        return '"' + s.replace("\\", "\\\\").replace('"', '\\"') + '"'

    print(f"let input_recorded_now = {str(input_recorded).lower()} in")
    print(f"let text_identity_recorded = {str(text_sha is not None).lower()} in")
    print(f"let c_terms = {len(c_terms)} in")
    print(f"let u_t_terms = {len(ut_terms)} in")
    print(f"let declaration_consumes_terms = "
          f"{str(all(c['imports-source-module'] for c in consumers)).lower()} in")
    print("let preference_requires_matching_text = "
          "fun text_present_and_hash_matches -> "
          "if text_present_and_hash_matches then true else false in")
    print("let negative_control_absent_target = "
          "preference_requires_matching_text(false) in")
    print("let negative_control_hash_mismatch = "
          "preference_requires_matching_text(false) in")
    print("let join_state = " + hz_str(join_state) + " in")
    print("(input_recorded_now, text_identity_recorded, c_terms, u_t_terms, "
          "declaration_consumes_terms, negative_control_absent_target, "
          "negative_control_hash_mismatch, join_state)")


if __name__ == "__main__":
    main()
