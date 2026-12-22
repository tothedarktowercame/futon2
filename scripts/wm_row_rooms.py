#!/usr/bin/env python3
"""Generate one evidence-reading Hazel room for each checklist row lacking one."""

from __future__ import annotations

import argparse
import ast
import json
import os
from pathlib import Path
import re
import subprocess
import sys


DEFAULT_JSON = Path.home() / "storage/cascade-live/wm-r-checklist.json"
# The WM rooms live in futon2 (Joe, 2026-12-22); ~/hazel is the engine only.
DEFAULT_OUTPUT = Path("/home/joe/code/futon2/holes/types/wm")
SCRIPT_RE = re.compile(r"wm_alignment_[A-Za-z0-9_-]+\.clj")
AGREE_RE = re.compile(r":agree\?\s+(true|false)\b")


def value_checks(map_path: Path) -> dict[str, str]:
    tree = ast.parse(map_path.read_text(encoding="utf-8"), filename=str(map_path))
    for form in tree.body:
        if isinstance(form, ast.Assign) and any(
            isinstance(target, ast.Name) and target.id == "VALUE_CHECK"
            for target in form.targets
        ):
            descriptions = ast.literal_eval(form.value)
            out = {}
            for row_id, description in descriptions.items():
                match = SCRIPT_RE.search(description)
                if match:
                    out[row_id] = match.group(0)
            return out
    raise ValueError(f"VALUE_CHECK not found in {map_path}")


def run_check(repo: Path, script: str) -> dict:
    script_path = Path(script)
    argument = str(script_path) if script_path.is_absolute() else f"scripts/{script}"
    try:
        result = subprocess.run(
            ["clojure", "-M", argument, "--edn"], cwd=repo,
            capture_output=True, text=True, timeout=180,
        )
    except (OSError, subprocess.TimeoutExpired) as exc:
        return {"compared": 0, "agreeing": 0, "ok": False, "failure": str(exc)}
    matches = AGREE_RE.findall(result.stdout)
    compared = len(matches)
    agreeing = matches.count("true")
    ok = result.returncode == 0 and compared > 0 and agreeing == compared
    failure = ""
    if not ok:
        detail = result.stderr.strip() or result.stdout.strip() or "no comparison rows emitted"
        failure = f"exit {result.returncode}: {detail}"[:500].replace("\n", " ")
    return {"compared": compared, "agreeing": agreeing, "ok": ok, "failure": failure}


def room_name(row_id: str) -> str:
    return f"wm-{row_id.lower()}-row-room.hz"


def hz(value) -> str:
    if isinstance(value, bool):
        return "true" if value else "false"
    if isinstance(value, int):
        return str(value)
    return json.dumps(str(value), ensure_ascii=False)


def reading_counts(row: dict) -> dict[str, int]:
    counts = {key: 0 for key in ("matches", "differs", "no-counterpart", "old-path")}
    for pointer in row["ends"]["lean"].get("pointers", []):
        reading = pointer.get("reading")
        if reading in counts:
            counts[reading] += 1
    return counts


def render_room(row: dict, check: dict | None, commit: str, mtime: int,
                source_json: Path) -> str:
    counts = reading_counts(row)
    ends = row["ends"]
    catalogue_present = ends["catalogue"].get("state") == "present"
    clojure_reached = any(
        p.get("reach") in {"reached", "conditional"}
        for p in ends["clojure"].get("pointers", [])
    )
    arxana_record_present = ends["arxana"].get("state") == "present"
    certificate_line_present = bool(
        row.get("certificate") or row.get("certificate-line")
        or row.get("certificate_line")
    )
    registered = check is not None
    compared = check["compared"] if check else 0
    agreeing = check["agreeing"] if check else 0
    value_ok = check["ok"] if check else False
    failure = check["failure"] if check else ""
    missing = []
    if counts["matches"] == 0:
        missing.append("Lean match")
    if not clojure_reached:
        missing.append("reached Clojure")
    if not catalogue_present:
        missing.append("catalogue paragraph")
    if not registered:
        missing.append("registered value check")
    elif not value_ok:
        missing.append("agreeing value check")
    if not arxana_record_present:
        missing.append("Arxana record")
    if not certificate_line_present:
        missing.append("certificate line")
    missing_text = "; ".join(missing) or "none"
    join = f"wm_row_rooms.py futon2 {commit} checker-json-mtime {mtime} source {source_json}"
    bindings = [
        ("lean_matches", counts["matches"]),
        ("lean_differs", counts["differs"]),
        ("lean_no_counterpart", counts["no-counterpart"]),
        ("lean_old_path", counts["old-path"]),
        ("clojure_reached_from_click", clojure_reached),
        ("catalogue_paragraph_present", catalogue_present),
        ("value_check_registered", registered),
        ("value_check_cases", compared),
        ("value_check_agreeing", agreeing),
        ("value_check_succeeded", value_ok),
        ("value_check_failure", failure),
        ("arxana_record_present", arxana_record_present),
        ("certificate_line_present", certificate_line_present),
    ]
    lines = [f"let {name} = {hz(value)} in" for name, value in bindings]
    lines += [
        "let lean_matches_click = lean_matches > 0 in",
        "let value_check_agrees = value_check_registered && value_check_succeeded && value_check_cases > 0 && value_check_cases == value_check_agreeing in",
        "let row_complete = lean_matches_click && clojure_reached_from_click && catalogue_paragraph_present && value_check_agrees && arxana_record_present && certificate_line_present in",
        f"let still_missing = if row_complete then \"none\" else {hz(missing_text)} in",
        f"let join_state = {hz(join)} in",
        "(lean_matches, lean_differs, lean_no_counterpart, lean_old_path, lean_matches_click, clojure_reached_from_click, catalogue_paragraph_present, value_check_registered, value_check_cases, value_check_agreeing, value_check_succeeded, value_check_failure, arxana_record_present, certificate_line_present, still_missing, row_complete, join_state)",
    ]
    return "\n".join(lines) + "\n"


def parse_override(values: list[str]) -> dict[str, str]:
    out = {}
    for value in values:
        if "=" not in value:
            raise ValueError("--value-check must be ROW=SCRIPT")
        row_id, script = value.split("=", 1)
        out[row_id] = script
    return out


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--json", type=Path, default=DEFAULT_JSON)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT)
    parser.add_argument("--repo", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--map", dest="map_path", type=Path)
    parser.add_argument("--value-check", action="append", default=[], metavar="ROW=SCRIPT")
    args = parser.parse_args()
    repo = args.repo.resolve()
    map_path = args.map_path or repo / "scripts/wm_map.py"
    checks = value_checks(map_path)
    checks.update(parse_override(args.value_check))
    data = json.loads(args.json.read_text(encoding="utf-8"))
    commit = subprocess.run(
        ["git", "-C", str(repo), "rev-parse", "HEAD"], check=True,
        capture_output=True, text=True,
    ).stdout.strip()
    mtime = int(args.json.stat().st_mtime)
    args.output.mkdir(parents=True, exist_ok=True)
    written = []
    check_cache = {}
    for row in data["rows"]:
        # Skip only rows whose rooms are hand-written. A row whose one room is the generated
        # one must be written again, or its room would never be refreshed once it is in the checklist.
        own = room_name(row["id"])[:-len(".hz")]
        if any(p.get("name") != own for p in row["ends"]["hazel"].get("pointers") or []):
            continue
        script = checks.get(row["id"])
        result = None
        if script:
            cache_key = str(script)
            if cache_key not in check_cache:
                check_cache[cache_key] = run_check(repo, script)
            result = check_cache[cache_key]
        path = args.output / room_name(row["id"])
        path.write_text(render_room(row, result, commit, mtime, args.json.resolve()), encoding="utf-8")
        written.append(path)
        print(path)
    print(f"rooms: {len(written)}", file=sys.stderr)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
