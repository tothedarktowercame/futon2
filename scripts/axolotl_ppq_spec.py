"""Axolotl's ppq rules. Seed from the current integrated census, not a work list."""

import csv
from collections import Counter, defaultdict
from pathlib import Path
import subprocess


CENSUS = Path.home() / "worktrees" / "axolotl" / "master-ro" / "census"
WM_PREFIX = "wm-kinds-"
CALLS_REFUSED = ":gap/calls-refused"
MAX_CALLEE_HOPS = 10
CLOSED_STATES = {"done", "cancelled"}
COLUMNS = {"file", "line", "ns", "name", "status", "gap", "gaps", "detail", "stage"}


def _integration_head(directory):
    return subprocess.check_output(
        ["git", "-C", str(directory.parent), "rev-parse", "refs/heads/sa-merge"],
        text=True,
    ).strip()


def _latest_census(directory):
    candidates = list(directory.glob(f"{WM_PREFIX}*.tsv"))
    if not candidates:
        raise FileNotFoundError(f"no wm-kinds census in {directory}")
    head = _integration_head(directory)
    # Names are <label>-<futon2 SHA>-<Axolotl SHA>.tsv. Census-only
    # commits can advance sa-merge without producing a new filename stamp.
    at_head = [path for path in candidates
               if head.startswith(path.stem.rsplit("-", 1)[-1])]
    return max(at_head or candidates, key=lambda path: (path.stat().st_mtime_ns, path.name))


def _rows(path):
    with path.open(encoding="utf-8", newline="") as source:
        reader = csv.DictReader(source, delimiter="\t")
        if not COLUMNS.issubset(reader.fieldnames or ()):
            raise ValueError(f"{path}: not an Axolotl census TSV")
        yield from reader


def _symbol(row):
    return f"{row['ns']}/{row['name']}"


def _location(row):
    return f"{row['file']}:{row['line']}"


def _callee_gap(row, refused_by_name):
    """Count one WM row at the end of its first-callee chain, or report why not."""
    chain = [_symbol(row)]
    visited = set(chain)
    fallback = f"gap {CALLS_REFUSED}"
    prefix = "calls refused:"
    for _ in range(MAX_CALLEE_HOPS):
        detail = row["detail"]
        callee = detail[len(prefix):].split(",", 1)[0].strip() if detail.startswith(prefix) else ""
        if not callee:
            return fallback, chain, "missing: no callee named"
        chain.append(callee)
        row = refused_by_name.get(callee)
        if row is None or not row["gap"]:
            return fallback, chain, "missing: no refused first gap in same-revision futon2-all"
        if callee in visited:
            return f"fn {callee}", chain, None
        visited.add(callee)
        if row["gap"] != CALLS_REFUSED:
            return f"gap {row['gap']}", chain, None
    return fallback, chain, f"depth: stopped after {MAX_CALLEE_HOPS} hops"


def seed(add, items):
    wm_path = _latest_census(CENSUS)
    rows = list(_rows(wm_path))
    unfinished = [item for item in items if item["state"] not in CLOSED_STATES]
    open_parents = {item["parent"] for item in unfinished if item.get("parent") is not None}
    open_items = [item for item in unfinished
                  if item["state"] != "split" or item["id"] in open_parents]
    open_forms = {item["form"] for item in open_items}
    step1_open = any(item["gap_kind"] == "step1" for item in open_items)

    def add_once(form, kind, rank, selector):
        nonlocal step1_open
        if form in open_forms:
            return False
        item_id = add(form, kind, rank, selector)
        open_forms.add(form)
        if item_id is None and kind == "step1":
            # ppq declined because the form has a live generation. Do not
            # count it as added or fall through to the core track.
            step1_open = True
        return item_id is not None

    refused_by_name = {}
    if any(row["status"] == "refused" and row["gap"] == CALLS_REFUSED for row in rows):
        all_path = wm_path.with_name("futon2-all-" + wm_path.name.removeprefix(WM_PREFIX))
        if all_path.is_file():
            refused_by_name = {_symbol(row): row for row in _rows(all_path)
                               if row["status"] == "refused"}

    groups = defaultdict(list)
    unresolved = Counter()
    for row in rows:
        gap = row["gap"]
        if gap.startswith(":defect"):
            add_once(f"defect {_symbol(row)}", "defect", 0, f"{_location(row)} {row['detail']}")
        elif row["status"] == "refused":
            if not gap:
                raise ValueError(f"{wm_path}: refused row {_symbol(row)} has no first gap")
            form = f"gap {gap}"
            example = f"{_location(row)} {_symbol(row)}"
            if gap == CALLS_REFUSED:
                form, chain, failure = _callee_gap(row, refused_by_name)
                endpoint = "cycle" if form.startswith("fn ") else form.removeprefix("gap ")
                example = f"{_location(row)} {' -> '.join(chain)} ({endpoint}"
                if failure is not None:
                    unresolved[failure.split(":", 1)[0]] += 1
                    example += f"; {failure}"
                example += ")"
            groups[form].append(example)

    step1_added = False
    for rank, (form, members) in enumerate(sorted(groups.items(), key=lambda pair: (-len(pair[1]), pair[0])), 1):
        count = len(members)
        selector = f"{count} {'row' if count == 1 else 'rows'}"
        if form.startswith("fn "):
            cycle_node = refused_by_name[form.removeprefix("fn ")]
            selector += f"; gaps: {cycle_node['gaps']}"
        selector += "; examples: " + "; ".join(members[:3])
        if form == f"gap {CALLS_REFUSED}" and unresolved:
            selector += "; unresolved chains: " + ", ".join(
                f"{reason}={count}" for reason, count in sorted(unresolved.items()))
        if add_once(form, "step1", rank, selector):
            step1_added = True
    if not step1_added and not step1_open:
        add_once("core next", "core", 1, "notes/core-survey.md order")


def prompt(item, attempt, cores, last_error, workdir):
    raise NotImplementedError("prompt: packet 3")
