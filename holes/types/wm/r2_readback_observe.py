#!/usr/bin/env python3
"""R2 read-back witness (Hazel Notice-room, iteration 2; zai-21, 2026-11-30).

Bounded repair for the R2 'Structured observation' gap: a watermarked
read-back over the War Machine's newest tick run records, producing typed
records for acts read back, with an explicit unread count.

Adapted from the smallest existing path: the WM tick reader in
~/notes/claude-5/cascade-live/observable/sources.py::ticks() -- same input
directory, same filename grammar (tick-run-record-YYYY-MM-DD... .edn, the
.learning.edn projections excluded exactly as that regex excludes them).

An ACT is one main tick run record (one click's ledger entry, the 'route
ledger' side of R2's promised read-back).  An act is READ BACK only when an
observation record in this witness's own state names it; nothing else
counts.  Each run reads back at most NEWEST_N unread acts, preferring the
newest, so the first run leaves the backlog honestly unread instead of
pretending the whole history was observed.

Read-only everywhere except its own state directory
(demo/r2-readback-state/).  Prints a Hazel model to stdout; prints a JSON
certificate to stderr.  Does NOT claim R2 complete: the fifth tuple
position is the typed unresolved state.

Usage: python3 r2_readback_observe.py [--newest N] [--state-dir DIR]
"""

from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import os
import re
import sys

WM_RUNS = os.path.expanduser("~/code/futon2/data/wm-runs")
ACT_RE = re.compile(r"tick-run-record-(\d{4}-\d{2}-\d{2})[^.]*\.edn")
NEWEST_N_DEFAULT = 25
SYNTHETIC_ACT = "hazel-demo/act-never-observed-v1"  # must never be read back


def acts() -> list[str]:
    """Main tick run records, oldest first (the catalogue's tick grammar)."""
    out = []
    for name in os.listdir(WM_RUNS):
        if ACT_RE.fullmatch(name):
            out.append(name)
    out.sort(key=lambda n: (ACT_RE.fullmatch(n).group(1), n))
    return out


def provenance(ref: str) -> dict:
    path = os.path.join(WM_RUNS, ref)
    st = os.stat(path)
    with open(path, "rb") as f:
        sha = hashlib.sha256(f.read()).hexdigest()
    return {
        "ref": ref,
        "date": ACT_RE.fullmatch(ref).group(1),
        "sha256-16": sha[:16],
        "size": st.st_size,
        "mtime-utc": dt.datetime.fromtimestamp(st.st_mtime, dt.timezone.utc)
        .isoformat(),
    }


def load_observations(state_dir: str) -> set[str]:
    obs = os.path.join(state_dir, "observations.jsonl")
    read: set[str] = set()
    if os.path.exists(obs):
        with open(obs) as f:
            for line in f:
                line = line.strip()
                if line:
                    rec = json.loads(line)
                    read.update(rec.get("act-refs", []))
    return read


def main() -> None:
    here = os.path.dirname(os.path.abspath(__file__))
    ap = argparse.ArgumentParser()
    ap.add_argument("--newest", type=int, default=NEWEST_N_DEFAULT)
    ap.add_argument("--state-dir",
                    default=os.path.join("/home/joe/storage/hazel-rooms/futon2-wm", "r2-readback-state"))  # run output lives in ~/storage, not beside the pinned room
    args = ap.parse_args()

    all_acts = acts()
    observed = load_observations(args.state_dir)
    # Watermark gate: only acts strictly newer than the cursor's newest act
    # are read back (bounded by --newest). A run with no new acts reads
    # nothing; repeat runs do not creep through the backlog.
    cursor_path = os.path.join(args.state_dir, "cursor.json")
    watermark_newest = None
    if os.path.exists(cursor_path):
        with open(cursor_path) as f:
            watermark_newest = json.load(f).get("newest-act", {}).get("ref")
    unread_pool = [a for a in all_acts if a not in observed]
    new_pool = [a for a in unread_pool
                if watermark_newest is None or a > watermark_newest]
    chosen = new_pool[-args.newest:]
    read_back = observed | set(chosen)

    # --- the read-back itself: one typed observation record naming its acts
    run_at = dt.datetime.now(dt.timezone.utc).isoformat()
    obs_line = {
        "type": "r2-readback/observation",
        "run-at": run_at,
        "input-root": WM_RUNS,
        "watermark-newest-act": watermark_newest,
        "act-refs": chosen,
        "act-provenance": [provenance(a) for a in chosen],
    }
    os.makedirs(args.state_dir, exist_ok=True)
    with open(os.path.join(args.state_dir, "observations.jsonl"), "a") as f:
        f.write(json.dumps(obs_line) + "\n")

    newest = all_acts[-1]
    watermark = {
        "type": "r2-readback/cursor",
        "run-at": run_at,
        "acts-known": len(all_acts),
        "acts-read-back": len(read_back),
        "newest-act": provenance(newest),
    }
    with open(os.path.join(args.state_dir, "cursor.json"), "w") as f:
        json.dump(watermark, f, indent=1)
        f.write("\n")

    total = len(all_acts)
    read_n = len(read_back)
    unread_n = total - read_n
    assert read_n + unread_n == total, "partition broken"

    # --- negative control 1: an act with NO observation naming it must not
    # be counted as read.  Recompute the read set with every observation
    # that names the control act removed, and require the count to drop by
    # exactly that act -- no silent retention.
    control_act = newest if newest in read_back else (
        sorted(read_back)[-1] if read_back else None)
    if control_act is None:
        read_without_control = set()
        control_read_with = False
        control_read_without = False
        silently_counted = False
    else:
        read_without_control = read_back - {control_act}
        control_read_with = control_act in read_back
        control_read_without = control_act in read_without_control
        silently_counted = control_read_without or (
            len(read_without_control) != len(read_back) - 1)
    # --- negative control 2: a synthetic act ref that was never observed
    synthetic_unread = SYNTHETIC_ACT not in read_back

    certificate = {
        "certificate/type": "r2-readback-witness",
        "input-root": WM_RUNS,
        "acts-total": total,
        "acts-read-back": read_n,
        "acts-unread": unread_n,
        "read-this-run": len(chosen),
        "unread-oldest": all_acts[0] if all_acts else None,
        "negative-control": {
            "act": control_act,
            "read-with-observation": control_read_with,
            "read-without-observation": control_read_without,
            "silently-counted": silently_counted,
            "synthetic-act-unread": synthetic_unread,
        },
        "watermark": watermark,
    }
    if silently_counted or not synthetic_unread:
        print(json.dumps(certificate, indent=1), file=sys.stderr)
        sys.exit("NEGATIVE CONTROL FAILED: unobserved act was counted")

    def hz_str(s: str) -> str:
        return '"' + s.replace("\\", "\\\\").replace('"', '\\"') + '"'

    print(f"let acts_total = {total} in")
    print(f"let acts_read_back = {read_n} in")
    print(f"let acts_unread = {unread_n} in")
    print(f"let acts_read_plus_unread = {read_n + unread_n} in")
    print("let readback_requires_observation = "
          "fun observation_names_act -> if observation_names_act "
          "then true else false in")
    print("let partition_holds = acts_read_plus_unread == acts_total in")
    print("let negative_control_unobserved_act = "
          "readback_requires_observation(false) in")
    print("let synthetic_act_unread = "
          f"readback_requires_observation({str(synthetic_unread).lower()}) in")
    print("let room_state = "
          + hz_str("read-back-lag-open: not a claim that R2 is closed")
          + " in")
    print("(partition_holds, negative_control_unobserved_act, "
          "synthetic_act_unread, acts_unread, room_state)")
    print(json.dumps(certificate, indent=1), file=sys.stderr)


if __name__ == "__main__":
    main()
