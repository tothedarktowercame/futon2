"""Axolotl's ppq rules. Seed from the current integrated census, not a work list."""

import csv
import json
import os
import re
import shlex
import tempfile
from collections import Counter, defaultdict
from datetime import datetime, timezone
from pathlib import Path
import subprocess


AXOLOTL = Path.home() / "storage" / "axolotl"
CENSUS = Path.home() / "worktrees" / "axolotl" / "master-ro" / "census"
WM_PREFIX = "wm-kinds-"
CALLS_REFUSED = ":gap/calls-refused"
MAX_CALLEE_HOPS = 10
CLOSED_STATES = {"done", "cancelled"}
INTEGRATE_FORM = "integrate sa-merge into master"
REVIEW_OUTCOMES = {"approved", "refused"}
REVIEW_RETRY = "Refused review "
PLAN_LABEL = "\n\nParent plan: "
INTEGRATION_RECEIPTS_SQL = """SELECT fix.id, fix.branch, fix.commit_sha
FROM items AS fix
WHERE fix.gap_kind = 'step2' AND fix.state = 'done' AND fix.outcome = 'fix'
  AND NOT EXISTS (
    SELECT 1 FROM items AS r WHERE r.parent = fix.id AND r.gap_kind = 'review'
      AND r.state = 'done' AND r.outcome = 'refused'
  )
  AND (COALESCE(fix.review, 0) != 1 OR EXISTS (
    SELECT 1 FROM items AS r WHERE r.parent = fix.id AND r.gap_kind = 'review'
      AND r.state = 'done' AND r.outcome = 'approved'
  ))
ORDER BY fix.id;"""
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


def _is_ancestor(commit, tip):
    proc = _git(AXOLOTL, "merge-base", "--is-ancestor", commit, tip)
    if proc.returncode not in (0, 1):
        raise ValueError(_failure("integration seed ancestry", proc.args, proc.stdout))
    return proc.returncode == 0


def _accepted_fixes(items):
    return [item for item in items if (item["gap_kind"], item["state"], item.get("outcome"))
            == ("step2", "done", "fix")]


def _review_children(items):
    children = defaultdict(list)
    for item in items:
        if item["gap_kind"] == "review":
            children[item.get("parent")].append(item)
    return children


def _review_decision(children):
    outcomes = {item.get("outcome") for item in children if item["state"] == "done"}
    if "refused" in outcomes:
        return "refused"
    return "approved" if "approved" in outcomes else None


def _retry_selector_parts(selector):
    if selector and selector.startswith(REVIEW_RETRY):
        header, _, text = selector.partition("\n")
        findings, label, plan = text.rpartition(PLAN_LABEL)
        if label:
            return header.removeprefix(REVIEW_RETRY), findings, plan
    return None, None, selector


def _seed_reviews(add, items, work_root):
    children = _review_children(items)
    retried = {_retry_selector_parts(item.get("selector"))[0]
               for item in items if item["gap_kind"] == "step2"}
    reopening = set()
    for fix in _accepted_fixes(items):
        if fix.get("review") != 1:
            continue
        fix_id = fix["id"]
        reviews = children[fix_id]
        if _review_decision(reviews) is None:
            reopening.add(fix.get("parent"))
        if not reviews:
            if work_root is None:
                raise ValueError("sampled-review seeding requires the ppq item directory root")
            workdir = Path(work_root) / fix_id
            # ppq has incremented attempts on acceptance; this is the accepted run's row.
            base = _recorded_base(dict(fix, attempts=fix["attempts"] - 1), workdir)
            if base is None:
                raise ValueError(f"missing accepted dispatch base for sampled fix {fix_id}")
            selector = json.dumps({"branch": fix["branch"], "commit": fix["commit_sha"],
                                   "base": base, "gates": str(workdir / "gates.md")})
            # ppq cannot yet require a reviewer seat different from the author's.
            add(f"review {fix_id}", "review", 0, selector, parent=fix_id)
        for review in reviews:
            if (review["state"], review.get("outcome")) != ("done", "refused") or review["id"] in retried:
                continue
            _, _, plan = _retry_selector_parts(fix.get("selector"))
            if not _nonblank(plan) or not _nonblank(review.get("evidence")):
                raise ValueError(f"refused review {review['id']} needs findings and an original step2 plan")
            selector = f"{REVIEW_RETRY}{review['id']}\n{review['evidence']}{PLAN_LABEL}{plan}"
            add(fix["form"], "step2", fix["rank"], selector, parent=fix.get("parent"))
            retried.add(review["id"])
            reopening.add(fix.get("parent"))
    return reopening


def _integration_selector(items):
    tips = _git(AXOLOTL, "rev-parse", "--verify", "refs/heads/master^{commit}")
    merge = _git(AXOLOTL, "rev-parse", "--verify", "refs/heads/sa-merge^{commit}")
    for proc in (tips, merge):
        if proc.returncode or not SHA.fullmatch(proc.stdout.strip()):
            raise ValueError(_failure("integration seed tip", proc.args, proc.stdout))
    master, sa_merge = tips.stdout.strip(), merge.stdout.strip()
    ahead = master != sa_merge and _is_ancestor(master, sa_merge)
    pending = []
    children = _review_children(items)
    for item in _accepted_fixes(items):
        decision = _review_decision(children[item["id"]])
        if decision == "refused" or (item.get("review") == 1 and decision != "approved"):
            continue
        commit = item.get("commit_sha")
        if not isinstance(commit, str) or not SHA.fullmatch(commit):
            raise ValueError(f"accepted step2 {item['id']} has invalid commit_sha: {commit!r}")
        if not _is_ancestor(commit, master):
            pending.append(f"{item['id']} {commit[:12]}")
    if ahead or pending:
        purpose = ""
        if ahead and not any(item["gap_kind"] == "integrate" and item["state"] == "done" for item in items):
            purpose = "Item 0: master catch-up; also merge pending fixes if present. "
        return (f"{purpose}master {master}; sa-merge {sa_merge}; "
                f"accepted fixes waiting to merge: {', '.join(sorted(pending)) or '(none)'}")
    return None


def seed(add, items, *, work_root=None):
    # A sampled fix is not settled until reviewed; keep its discovery chain open
    # while the review or a newly seeded replacement is still outstanding.
    open_parents = _seed_reviews(add, items, work_root)
    unfinished = [item for item in items if item["state"] not in CLOSED_STATES]
    open_parents.update(item["parent"] for item in unfinished if item.get("parent") is not None)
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

    if INTEGRATE_FORM not in open_forms:
        selector = _integration_selector(items)
        if selector is not None:
            add_once(INTEGRATE_FORM, "integrate", 0, selector)

    wm_path = _latest_census(CENSUS)
    rows = list(_rows(wm_path))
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


RULES_PATH = "notes/fixtures-2026-12-22/rules-v2.md"
MISSION_PATH = Path(__file__).resolve().parents[1] / "holes" / "M-axolotl.md"
HELD = 'PPQ_RESULT: {"outcome":"held","evidence":"<exact error and evidence>"}'


def _discovery_prompt(kind, form, workdir):
    task = {
        "step1": "Trace this first gap through the live census and checker. Find the common cause and count the live rows that share it.",
        "defect": "Reproduce this accepted-then-failed census row as a single-file fixture. Record the exact failing checker/AnTT/JVM result and where it arises.",
        "core": "Read notes/core-survey.md and the status note; take the next unfinished item in survey order, then the status backlog. Verify it against the live clojure.core source and JVM; do not repeat work already merged.",
    }[kind]
    split = json.dumps({"outcome": "split", "children": [
        {"form": f"implement {form}", "kind": "step2", "selector": str(workdir / "step2.md")}
    ]}, ensure_ascii=False)
    return f"""Step 1 only; do not implement the fix. {task}
Trace the cause to file:line in src/axolotl/ and cite the affected definitions and futon2 revision. If semantics are involved, measure a JVM table (nil, empty, negative, overflow, mixed numeric types, non-BMP strings as applicable). Use single-file probes where needed; never run the whole census.
Write a non-empty {workdir / 'step2.md'} with the cause, reproducer, live rows, JVM table where relevant, exact tests, and acceptance criteria for one change. Then return exactly one child:
PPQ_RESULT: {split}
If the finding is a false positive, return:
PPQ_RESULT: {{"outcome":"false-positive","evidence":"<why, with live evidence>"}}"""


def _implementation_prompt(selector, branch, base, workdir):
    fix = json.dumps({"outcome": "fix", "branch": branch, "commit": "<full fix SHA>", "base": base})
    review_id, findings, plan = _retry_selector_parts(selector)
    retry = f"\nAddress refused review {review_id} before returning a new fix:\n{findings}\n" if review_id else ""
    return f"""Step 2 only: read the parent plan at {plan} before implementing it. If absent or invalid, hold with evidence. Implement only the plan's one aspect; key rules on type, operator, encoding or shape, not function names. Never turn an admitted row into a refusal to get a green result. An intentional refusal must match the exact shape, with an exact message test and the number of live rows it refuses.
{retry}

Run the item gates before committing (AnTT -j 2, nice -n 19; time-box heavy gates at 900 seconds):
1. `nice -n 19 timeout 900 bb check --antt examples/<item>.axl` on each added/changed example: proofs and twin agreement, 0 open/failed/unchecked/extra-axioms. Copy at least one live futon2 definition verbatim where available; cite its revision and file:line.
2. Add or modify a file under test/. Run only targeted `clojure -M:test` selectors. Pin each new rule and exact refusal message.
3. Plant the bug in your own temporary copy, demonstrate the new test fails, restore and `cmp` the restored file with the saved original.
4. If antt-lib/ changed: `nice -n 19 timeout 900 ~/storage/rattle/rattle/build/cargo/release/antt check -j 2 antt-lib` with 0 rejected; add a JVM differential test per evaluator case. No `grind` on eval2, axioms or holes.
5. Inspect added src/ lines in `git diff {base} -- src/`. No qualified futon2 census names as literals; no bare census names unless already literals in src/ at that base. The latter exception is for existing vocabulary, not permission for name-based rules.
6. `nice -n 19 timeout 900 bb examples`: 0 differences. Compare `examples/EXPECTED.tsv` as sets with `git show {base}:examples/EXPECTED.tsv` (`comm -23` after `sort -u`, same locale): no removals or changes.
7. Probe three distinct live futon2 definitions (before/after gap sets, no new :defect), with `nice -n 19 timeout 900 bb gaps --label probe FILE`; delete only the probe TSV you generated.
8. `bb lint` 0/0; run `emacs -Q --batch -l ~/code/futon4/dev/check-parens.el --eval '(arxana-check-parens-cli)' -- --strategy check-parens FILE...` on the changed Clojure files; run `git diff --check {base}`. Commit explicit paths only; verify `git diff --check {base}..HEAD` after commit.

Write {workdir / 'gates.md'} with base and commit, each gate's command and last two lines, and the live rows that changed. Include the actual `cmp SAVED RESTORED` command and three separate `probe … FILE.clj:LINE` rows (distinct file:line, with before/after gaps).
Return the full SHA of the fix on your branch, with the pinned base unchanged:
PPQ_RESULT: {fix}"""


def _review_prompt(selector):
    receipt = json.loads(selector)
    branch, commit, base, gates = (receipt[key] for key in ("branch", "commit", "base", "gates"))
    repo = shlex.quote(str(AXOLOTL))
    return f"""Sampled judgement review only. Read {gates} and inspect the accepted fix on branch {branch}, commit {commit}, against its recorded dispatch base {base}. Inspect `git -C {repo} diff {base} {commit}`. If running targeted tests, create your own temporary detached worktree at {commit}, not the mutable branch tip or your dispatch tip. Remove only your temporary worktree afterwards. Commit nothing; do not edit the author's worktree or change the queue.

Judge these three points, with exact file:line evidence:
1. Does the plant actually break the rule this fix implements, and does the targeted new test detect that bug? Inspect the plant and replay only the targeted test if needed.
2. Do tests pin the exact refusal message for every new refusal (or does the diff introduce none)? A generic assertion that some refusal occurs is not enough.
3. Are all three probes real futon2 definitions at the cited revision and file:line? Inspect those definitions at that revision, and check that the reported before/after gaps concern the fix.

Do not rerun the mechanical acceptance gates: examples/AnTT checks, forbidden-literal scan, EXPECTED comparison, lint/diff checks and test/evidence presence were already judged. The packet rules below are context; use only the targeted judgement checks above. Return one of these, with concrete findings for all three points when approving, or the exact failed point(s) when refusing:
PPQ_RESULT: {{"outcome":"approved","evidence":"<findings on plant, exact tests and live probes>"}}
PPQ_RESULT: {{"outcome":"refused","evidence":"<exact objection and evidence for the replacement fix>"}}"""


def _integration_prompt(base, workdir):
    integration = CENSUS.parent
    repo = shlex.quote(str(AXOLOTL))
    return f"""Integration only. Use {integration} on sa-merge, not a new worktree. Confirm it is on sa-merge at the dispatch tip {base} before starting. Do not overwrite another seat's work or remove their untracked artifacts.
- For Item 0 (the one-time master catch-up named in the requisition/selector), confirm and correct the four stale assertions in axolotl.core-test/gaps-census-classifies-definitions: uses-map, many, map-keyword, returns-vector. Read each row's detail before changing its expectation; run that targeted test and the lint/parens/diff gates. Do not address unrelated failures.
- For a batch, read accepted receipts from {workdir.parent.parent / 'queue.sqlite'} in SQLite read-only mode (`mode=ro`). Use this query; a sampled fix is ineligible until approved, and a refused fix is never eligible:
{INTEGRATION_RECEIPTS_SQL}
  Skip commits already reachable from the dispatch tip. Verify each branch still resolves to its recorded commit, then merge with `git merge --no-edit <commit_sha>`. On src/axolotl/antt/* conflicts keep both rules and rerun the affected examples and targeted tests. Never take a seat's latest branch tip in place of its accepted commit.
- In the integration worktree, run `nice -n 19 timeout 900 bb examples` (0 differences); compare EXPECTED.tsv as sets against {base} (additions only).
- As the integration reviewer (the exception to the worker census rule below), run both live censuses against the same futon2 revision:
  `nice -n 19 timeout 590 bb gaps --label futon2-all /home/joe/code/futon2/src`
  `nice -n 19 timeout 590 bb gaps --label wm-kinds /home/joe/code/futon2/src/futon2/aif/kinds`
  Compare the matching pair to the previous committed census pair: no checked → refused rows and no new :defect rows in either file. If a defect or regression appears, stop before moving master and report exact rows (file:line, gap, detail) for the next discovery item. Do not overwrite an artifact that you did not produce.
- Commit the paired census TSVs with counts, and update notes/status-2026-12-22.md (or a new dated status note) with merged items, counts and open defects. Commit explicit paths only. Check that the shared checkout is on master, `git -C {repo} status --short` is empty, and master is an ancestor of sa-merge. Only then run `git -C {repo} merge --ff-only sa-merge`. If any precondition fails, hold; never reset, stash, or force.
- Report the new master SHA with the gate commands, counts, and latest paired census filenames as evidence for re-seeding. Do not enqueue items or modify the queue database yourself.
PPQ_RESULT: {{"outcome":"fix","commit":"<full new master SHA>","evidence":"<integration gates and census counts>"}}"""


def prompt(item, attempt, cores, last_error, workdir):
    kind, item_id, form = (item[key] for key in ("gap_kind", "id", "form"))
    if kind not in STEP1_KINDS | {"step2", "integrate", "review"}:
        raise ValueError(f"unknown Axolotl item kind: {kind}")
    if not re.fullmatch(r"[A-Za-z0-9_-]+", item_id) or attempt < 1:
        raise ValueError(f"invalid Axolotl item id or attempt: {item_id!r}, {attempt}")
    workdir = Path(workdir)
    proc = _git(AXOLOTL, "rev-parse", "--verify", "refs/heads/sa-merge^{commit}")
    base = proc.stdout.strip()
    if proc.returncode or not SHA.fullmatch(base):
        raise ValueError(_failure("pin dispatch base", proc.args, proc.stdout))
    rules = _git(AXOLOTL, "show", f"{base}:{RULES_PATH}")
    if rules.returncode or not rules.stdout.strip():
        raise ValueError(_failure("read packet rules", rules.args, rules.stdout))

    purpose = " ".join(form.splitlines()).strip()
    selector = item.get("selector") or "(none)"
    sections = [f"Requisition: M-axolotl — {item_id}: {purpose}",
                f"Kind: {kind}; attempt: {attempt}; allocated cores: {cores}; dispatch base: {base}\n"
                f"Item directory: {workdir}\nSelector: {selector}\n"
                f"Read {MISSION_PATH} and notes/status-2026-12-22.md. Use the live census in {CENSUS}; cite its revision.\n"
                "Run AnTT with -j 2 under nice -n 19. If the 1-minute load exceeds 26, wait."]
    if last_error:
        sections.append(f"Previous gate refusal; address it before returning a result:\n{last_error}")
    if kind == "integrate":
        sections.append(_integration_prompt(base, workdir))
    elif kind == "review":
        sections.append(_review_prompt(selector))
    else:
        branch = f"ppq-axolotl-{item_id}-a{attempt}-{base[:12]}"
        tree = CENSUS.parent.parent / branch
        start = shlex.join(["git", "-C", str(AXOLOTL), "worktree", "add", "-b", branch, str(tree), base])
        sections.append(f"Start your own worktree at the pinned base:\n{start}\n"
                        "Never work in the shared checkout or another seat's worktree. If resuming this same attempt, verify the existing worktree and branch are yours and based on the pinned SHA; do not reset them.")
        sections.append(_implementation_prompt(selector, branch, base, workdir) if kind == "step2"
                        else _discovery_prompt(kind, purpose, workdir))
    result_rule = "End with one unindented PPQ_RESULT line (valid JSON, no code fence)."
    if kind != "review":
        result_rule += " If you must stop, give exact evidence:\n" + HELD
    sections.extend([result_rule, f"Full packet rules ({RULES_PATH} at {base}):\n{rules.stdout}"])
    text = "\n\n".join(sections)
    ledger = workdir.parent.parent / "bases.tsv"
    # ppq calls prompt only on real dispatch, before it creates the item dir.
    # Multiple dispatches of an unspent attempt append; acceptance takes the last.
    with ledger.open("a", encoding="utf-8") as log:
        log.write(f"{item_id}\t{attempt}\t{base}\t{datetime.now(timezone.utc).isoformat()}\n")
    return text


STEP1_KINDS = {"step1", "defect", "core"}
SHA = re.compile(r"(?:[0-9a-f]{40}|[0-9a-f]{64})\Z")
EXAMPLE_REPORT = re.compile(
    r"(?m)^\d+ obligations: (\d+) proved, (\d+) open, (\d+) failed, (\d+) unchecked, (\d+) extra-axioms$")
LITERAL = re.compile(
    r';[^\n]*|"((?:[^"\\]|\\.)*)"|[\'`]([^\s()\[\]{}",;]+)|'
    r'\(quote\s+([^\s()\[\]{}",;]+)\s*\)')


def dispatchable(ready, running):
    """An integration takes priority and cannot overlap a step2."""
    active = {item["gap_kind"] for item in running}
    waiting = next((item for item in ready if item["gap_kind"] == "integrate"), None)
    if "integrate" in active:
        return [item for item in ready if item["gap_kind"] not in {"integrate", "step2"}]
    if waiting is not None:
        other = [item for item in ready if item["gap_kind"] not in {"integrate", "step2"}]
        return other if "step2" in active else [waiting, *other]
    return list(ready)


def _nonblank(value):
    return isinstance(value, str) and bool(value.strip())


def _run(argv, cwd):
    """Use a detached checkout's evaluator, not a caller's library override."""
    env = {k: v for k, v in os.environ.items() if not k.startswith("AXOLOTL_")}
    try:
        return subprocess.run(argv, cwd=cwd, env=env, stdout=subprocess.PIPE,
                              stderr=subprocess.STDOUT, text=True, errors="replace", timeout=920)
    except (OSError, subprocess.TimeoutExpired) as exc:
        return subprocess.CompletedProcess(argv, 1, str(exc))


def _failure(gate, argv, details):
    return f"{gate}: {shlex.join(map(str, argv))}\n" + "\n".join(details.splitlines()[-20:])


def _git(cwd, *args):
    return _run(["git", *args], cwd)


def _bb(cwd, *args):
    # Axolotl's checker invokes AnTT with -j 2 itself. The system timeout
    # also reaches the checker subprocesses when a gate runs out of time.
    return _run(["nice", "-n", "19", "timeout", "--kill-after=10", "900", "bb", *args], cwd)


def _recorded_base(item, workdir):
    """Packet 3 appends id, 1-based attempt, base and UTC (tab-separated)."""
    attempt = str(item["attempts"] + 1)
    ledger = workdir.parent.parent / "bases.tsv"
    if not ledger.is_file():
        return None
    matched = None
    for line in ledger.read_text(encoding="utf-8").splitlines():
        parts = line.split("\t")
        if parts[:2] == [item["id"], attempt]:
            if len(parts) != 4 or not SHA.fullmatch(parts[2]) or not parts[3].strip():
                raise ValueError(f"invalid bases.tsv row for {item['id']} attempt {attempt}")
            matched = parts[2]
    return matched


def _provenance(item, result, workdir):
    gate = "gate a (dispatch base and commit)"
    commit, base, branch = (result.get(key) for key in ("commit", "base", "branch"))
    ledger = workdir.parent.parent / "bases.tsv"
    if not all(isinstance(sha, str) and SHA.fullmatch(sha) for sha in (commit, base)) or not _nonblank(branch):
        return _failure(gate, ["read", ledger], "fix must report branch and full commit and base SHAs")
    try:
        recorded = _recorded_base(item, workdir)
    except (OSError, KeyError, TypeError, ValueError) as exc:
        return _failure(gate, ["read", ledger], str(exc))
    if recorded != base:
        return _failure(gate, ["read", ledger], f"reported base {base}; recorded base {recorded or 'missing'}")
    checks = [
        (("rev-parse", "--verify", "--end-of-options", f"refs/heads/{branch}^{{commit}}"), commit),
        (("merge-base", "--is-ancestor", base, "refs/heads/sa-merge"), None),
        (("merge-base", base, commit), base),
    ]
    for args, expected in checks:
        proc = _git(AXOLOTL, *args)
        if proc.returncode or (expected is not None and proc.stdout.strip() != expected):
            detail = proc.stdout if proc.returncode else f"expected {expected}; got {proc.stdout.strip()}"
            return _failure(gate, proc.args, detail or f"exit {proc.returncode}")
    return None


def _check_examples(worktree, paths):
    if not paths:
        return None
    proc = _bb(worktree, "check", "--antt", *paths)
    reports = EXAMPLE_REPORT.findall(proc.stdout)
    if (proc.returncode or len(reports) != len(paths)
            or any(int(proved) == 0 or any(map(int, other)) for proved, *other in reports)
            or re.search(r"(?m)^\s*(?:DEF ERROR\b|\S+\s+refused\s+:gap/)", proc.stdout)):
        return _failure("gate 1 (example proofs)", proc.args,
                        proc.stdout or "missing clean proved-example summary")
    return None


def _literals(line):
    for match in LITERAL.finditer(line):
        if match[1] is not None:
            try:
                literal = json.loads(match[0])
            except ValueError:
                literal = match[1]
        else:
            literal = match[2] or match[3]
        if literal is not None:
            yield literal, match[0]


def _name_literals(diff, names):
    path = "src/"
    line_no = None
    for line in diff.splitlines():
        if line.startswith("diff --git "):
            line_no = None
        elif line_no is None and line.startswith("+++ "):
            path = line[4:].removeprefix("b/")
        elif match := re.match(r"@@ .* \+(\d+)(?:,\d+)? @@", line):
            line_no = int(match[1]) - 1
        elif line_no is not None and line.startswith(("+", " ")):
            line_no += 1
            if not line.startswith("+"):
                continue
            for literal, spelling in _literals(line[1:]):
                if literal in names:
                    yield f"{path}:{line_no} {spelling}"


def _new_name_literals(worktree, base, diff, qualified, bare):
    # Read the committed base tree, never the seat's mutable checkout.
    src = _git(worktree, "grep", "--no-color", "-h", "-I", "-e", ".", base, "--", "src/")
    if src.returncode != 0 and (src.returncode != 1 or src.stdout):
        raise ValueError(_failure("read dispatch-base src", src.args, src.stdout))
    vocabulary = {literal for line in src.stdout.splitlines() for literal, _ in _literals(line)}
    return list(_name_literals(diff, qualified | (bare - vocabulary)))


def _check_names(worktree, base, commit):
    args = ("diff", "--no-ext-diff", "--unified=0", base, commit, "--", "src/")
    proc = _git(worktree, *args)
    gate = "gate 5 (futon2 name literals)"
    if proc.returncode:
        return _failure(gate, proc.args, proc.stdout)
    old_hunks = re.search(r"(?m)^@@", proc.stdout)
    if not old_hunks:
        return None
    try:
        wm = _latest_census(CENSUS)
        path = wm.with_name("futon2-all-" + wm.name.removeprefix(WM_PREFIX))
        rows = list(_rows(path))
        if not rows:
            raise ValueError(f"empty names census {path}")
        hits = _new_name_literals(worktree, base, proc.stdout,
                                  {_symbol(row) for row in rows},
                                  {row["name"] for row in rows if row["name"]})
    except (OSError, ValueError, subprocess.CalledProcessError) as exc:
        return _failure(gate, proc.args, f"cannot check live futon2 names: {exc}")
    if hits:
        # Retain every hit in the gate's bounded number of output lines.
        width = (len(hits) + 19) // 20
        return _failure(gate, proc.args, "\n".join(
            "; ".join(hits[i:i + width]) for i in range(0, len(hits), width)))
    return None


def _check_expected(worktree, base, commit):
    proc = _bb(worktree, "examples")
    path = "examples/EXPECTED.tsv"
    old, new = (_git(worktree, "show", f"{sha}:{path}") for sha in (base, commit))
    if old.returncode or new.returncode:
        failed = old if old.returncode else new
        return _failure("gate 6 (EXPECTED additions only)", failed.args, failed.stdout)
    removed = sorted(set(old.stdout.splitlines()) - set(new.stdout.splitlines()))
    if proc.returncode or removed or not re.search(r"(?m)^\d+ files, \d+ rows, 0 differences$", proc.stdout):
        detail = proc.stdout if not removed else "\n".join([proc.stdout.rstrip(), *[f"removed EXPECTED: {row}" for row in removed]])
        return _failure("gate 6 (examples and EXPECTED additions only)", proc.args, detail)
    return None


def _check_lint_and_diff(worktree, base, commit):
    lint = _bb(worktree, "lint")
    diff = _git(worktree, "diff", "--check", f"{base}..{commit}")
    failures = []
    if lint.returncode or not re.search(r"(?m)^linting took .*errors: 0, warnings: 0\s*$", lint.stdout):
        failures.append(f"{shlex.join(lint.args)}\n" + "\n".join(lint.stdout.splitlines()[-8:]))
    if diff.returncode or diff.stdout.strip():
        failures.append(f"{shlex.join(diff.args)}\n" + "\n".join(diff.stdout.splitlines()[-8:]))
    return "gate 8 (lint and diff --check):\n" + "\n".join(failures) if failures else None


def _check_test_diff(worktree, base, commit):
    proc = _git(worktree, "diff", "--no-renames", "--name-only", "--diff-filter=AM", base, commit, "--", "test/")
    if proc.returncode or not proc.stdout.strip():
        return _failure("gate f (test change)", proc.args, proc.stdout or "no added or modified test file")
    return None


def _check_evidence(workdir):
    path = workdir / "gates.md"
    text = path.read_text(encoding="utf-8") if path.is_file() else ""
    # Packet 3 asks for a cmp command line and three distinct `probe ...
    # FILE.clj:LINE` rows. We check presence here, not the probe's truth.
    probe_rows = set(re.findall(r"(?im)^.*\bprobe\b[^\n]*?([^\s`|]+\.clj[cs]?:\d+)\b", text))
    if not re.search(r"(?m)^.*\bcmp\s+\S+\s+\S+", text) or len(probe_rows) < 3:
        return _failure("gate g (reported plant and probes)", ["read", path],
                        f"need plant cmp command and three distinct probe file:line rows; found {len(probe_rows)} probes")
    return None


def _check_step2(item, result, workdir):
    if error := _provenance(item, result, workdir):
        return [error]
    base, commit = result["base"], result["commit"]
    errors = []
    with tempfile.TemporaryDirectory(prefix="axolotl-gates-") as root:
        tree = Path(root) / "check"
        added = _git(AXOLOTL, "worktree", "add", "--detach", str(tree), commit)
        if added.returncode:
            return [_failure("gate a (detached worktree)", added.args, added.stdout)]
        try:
            paths = _git(tree, "diff", "--no-renames", "--name-only", "-z", "--diff-filter=AM",
                         base, commit, "--", "examples/*.axl")
            errors = [error for error in (
                _failure("gate 1 (changed examples)", paths.args, paths.stdout) if paths.returncode
                else _check_examples(tree, [p for p in paths.stdout.split("\0") if p]),
                _check_names(tree, base, commit),
                _check_expected(tree, base, commit),
                _check_lint_and_diff(tree, base, commit),
                _check_test_diff(tree, base, commit),
                _check_evidence(workdir),
            ) if error]
        finally:
            removed = _git(AXOLOTL, "worktree", "remove", "--force", str(tree))
            if removed.returncode:
                errors.append(_failure("gate a (remove detached worktree)", removed.args, removed.stdout))
    return errors


def _census_history(commit, label):
    proc = _git(AXOLOTL, "log", "--first-parent", "--diff-filter=A", "--format=", "--name-only",
                commit, "--", f"census/{label}-*.tsv")
    paths = list(dict.fromkeys(filter(None, proc.stdout.splitlines())))
    if proc.returncode or len(paths) < 2:
        raise ValueError(_failure("integration census history", proc.args,
                                  proc.stdout or f"need current and previous {label} census"))
    return paths[:2]


def _committed_census(commit, path):
    proc = _git(AXOLOTL, "show", f"{commit}:{path}")
    if proc.returncode:
        raise ValueError(_failure("integration census", proc.args, proc.stdout))
    reader = csv.DictReader(proc.stdout.splitlines(keepends=True), delimiter="\t")
    if not COLUMNS.issubset(reader.fieldnames or ()):
        raise ValueError(f"integration census: git show {commit}:{path}: invalid TSV header")
    rows = list(reader)
    if not rows:
        raise ValueError(f"integration census: git show {commit}:{path}: empty census")
    return rows


def _check_integration(result):
    tip = _git(AXOLOTL, "rev-parse", "--verify", "refs/heads/master^{commit}")
    commit = result.get("commit")
    if tip.returncode or tip.stdout.strip() != commit:
        return [_failure("integration master tip", tip.args,
                         f"reported {commit!r}; master: {tip.stdout.strip()}")]
    try:
        latest_wm, previous_wm = _census_history(commit, "wm-kinds")
        latest_all, previous_all = _census_history(commit, "futon2-all")
        for wm, all_path in ((latest_wm, latest_all), (previous_wm, previous_all)):
            if wm.removeprefix("census/wm-kinds-") != all_path.removeprefix("census/futon2-all-"):
                return [f"integration census: revisions do not pair: {wm} and {all_path}"]
        errors = []
        for latest, previous in ((latest_wm, previous_wm), (latest_all, previous_all)):
            old, new = (_committed_census(commit, path) for path in (previous, latest))
            checked = {_symbol(row) for row in old if row["status"] == "checked"}
            defects = {(_symbol(row), row["gap"]) for row in old if row["gap"].startswith(":defect")}
            regressions = []
            for row in new:
                name, gap = _symbol(row), row["gap"]
                if row["status"] == "refused" and name in checked:
                    regressions.append(f"checked -> refused: {name} {gap} ({_location(row)})")
                if gap.startswith(":defect") and (name, gap) not in defects:
                    regressions.append(f"new defect: {name} {gap} ({_location(row)})")
            if regressions:
                errors.append(_failure("integration census regressions",
                                       ["git", "show", f"{commit}:{latest}", f"{commit}:{previous}"],
                                       "\n".join(regressions)))
        return errors
    except (OSError, ValueError) as exc:
        return [str(exc)]


def accept(item, result, workdir):
    kind, outcome = item["gap_kind"], result.get("outcome")
    workdir = Path(workdir)
    if kind == "review":
        if outcome not in REVIEW_OUTCOMES:
            return [f"unexpected outcome {outcome} for kind review"]
        return [] if _nonblank(result.get("evidence")) else [f"{outcome} requires non-empty evidence"]
    if outcome in ("held", "false-positive"):
        return [] if _nonblank(result.get("evidence")) else [f"{outcome} requires non-empty evidence"]
    if kind in STEP1_KINDS and outcome == "split":
        children = result.get("children")
        if (not isinstance(children, list) or len(children) != 1 or not isinstance(children[0], dict)
                or children[0].get("kind") != "step2" or not _nonblank(children[0].get("form"))):
            return ["split requires exactly one step2 child with a non-empty form"]
        path = workdir / "step2.md"
        selector = children[0].get("selector")
        if not isinstance(selector, str) or Path(selector) != path or path.is_symlink():
            return [f"step2 selector must name {path}"]
        if not path.is_file() or not path.read_text(encoding="utf-8").strip():
            return [f"step2 selector must name an existing non-empty file: {path}"]
        return []
    if kind == "step2" and outcome == "fix":
        return _check_step2(item, result, workdir)
    if kind == "integrate" and outcome == "fix":
        return _check_integration(result)
    return [f"unexpected outcome {outcome} for kind {kind}"]
