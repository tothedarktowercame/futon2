"""Axolotl ppq spec tests; no queue database.

The real-checkout tests are marked skipif and opt in with
AXOLOTL_REAL_GATES=1 python3 -m pytest -s -q scripts/axolotl_ppq_spec_test.py -k real_axolotl
because the full examples gate takes minutes. They own their test worktree.
"""

import csv
from datetime import datetime, timedelta
import json
import os
import shlex
import sqlite3
from pathlib import Path
import subprocess
import time

import pytest

import axolotl_ppq_spec as spec


HEADER = ("file", "line", "ns", "name", "status", "gap", "gaps", "detail", "stage")
REVISION = "a21d229bc-32b8f16"


def row(name, gap, *, status="refused", detail="", ns="fixture.wm", line=12, gaps=None):
    return ("src/fixture.clj", line, ns, name, status, gap,
            gap if gaps is None else gaps, detail, "emit")


def write_census(directory, rows, *, label="wm-kinds", revision=REVISION):
    path = directory / f"{label}-{revision}.tsv"
    with path.open("w", encoding="utf-8", newline="") as target:
        writer = csv.writer(target, delimiter="\t")
        writer.writerow(HEADER)
        writer.writerows(rows)
    return path


@pytest.fixture
def census(tmp_path, monkeypatch, mini_repo):
    monkeypatch.setattr(spec, "CENSUS", tmp_path)
    monkeypatch.setattr(spec, "_integration_head", lambda directory: "32b8f16" + "0" * 33)
    return tmp_path


def seed(items=(), *, work_root=None):
    added = []

    def add(form, kind, rank, selector, parent=None):
        item = dict(form=form, gap_kind=kind, rank=rank, selector=selector, state="ready")
        if parent is not None:
            item["parent"] = parent
        added.append(item)
        return len(added)

    spec.seed(add, items, work_root=work_root)
    return added


def test_rank_first_gaps_and_seed_defects_first(census):
    write_census(census, [
        row("minor", ":gap/other"),
        row("a", ":gap/big", gaps=":gap/big :gap/other", line=31),
        row("b", ":gap/big", line=32),
        row("c", ":gap/big", line=33),
        row("d", ":gap/big", line=34),
        row("defective", ":defect/agreement", detail="AnTT rejects agreement", line=40),
        row("ok", "", status="checked"),
    ])
    defect, major, minor = seed()
    assert (defect["gap_kind"], defect["rank"], defect["form"], defect["selector"]) == (
        "defect", 0, "defect fixture.wm/defective", "src/fixture.clj:40 AnTT rejects agreement")
    assert (major["gap_kind"], major["rank"], major["form"]) == ("step1", 1, "gap :gap/big")
    assert major["selector"] == (
        "4 rows; examples: src/fixture.clj:31 fixture.wm/a; src/fixture.clj:32 fixture.wm/b; "
        "src/fixture.clj:33 fixture.wm/c")
    assert (minor["gap_kind"], minor["rank"], minor["form"]) == ("step1", 2, "gap :gap/other")
    assert minor["selector"] == "1 row; examples: src/fixture.clj:12 fixture.wm/minor"


def test_same_census_only_deduplicates_open_forms(census):
    write_census(census, [row("ordinary", ":gap/arity"), row("wrong", ":defect/jvm")])
    previous = seed()
    assert len(previous) == 2
    assert seed(previous) == []
    closed = [dict(previous[0], state="done"), dict(previous[1], state="cancelled")]
    assert seed(closed) == previous  # Still in the census, so still needs an item.


def test_calls_refused_follows_two_hops_using_only_the_first_named_callee(census):
    write_census(census, [
        row("blocked", spec.CALLS_REFUSED, detail="calls refused: fixture.dep/target?, fixture.dep/other"),
        row("also-blocked", spec.CALLS_REFUSED, detail="calls refused: fixture.dep/target?"),
    ])
    write_census(census, [
        row("target?", spec.CALLS_REFUSED, ns="fixture.dep", detail="calls refused: fixture.dep/leaf!"),
        row("leaf!", ":gap/seqs", ns="fixture.dep", gaps=":gap/seqs :gap/maps"),
        row("other", ":gap/maps", ns="fixture.dep"),
    ], label="futon2-all")
    resolved, = seed()
    assert resolved["form"] == "gap :gap/seqs"
    assert resolved["selector"].startswith("2 rows; examples: ")
    assert "fixture.wm/blocked -> fixture.dep/target? -> fixture.dep/leaf! (:gap/seqs)" in resolved["selector"]
    assert "other" not in resolved["selector"]


def test_calls_refused_does_not_borrow_callees_from_another_revision(census):
    write_census(census, [row("lost", spec.CALLS_REFUSED, detail="calls refused: fixture.dep/missing!")])
    write_census(census, [], label="futon2-all")
    write_census(census, [row("missing!", ":gap/floats", ns="fixture.dep")],
                 label="futon2-all", revision="a21d229bc-2283af2")
    unresolved, = seed()
    assert unresolved["form"] == "gap :gap/calls-refused"
    assert unresolved["selector"].startswith("1 row; examples: ")
    assert "fixture.wm/lost -> fixture.dep/missing!" in unresolved["selector"]
    assert "missing: no refused first gap in same-revision futon2-all" in unresolved["selector"]


def test_calls_refused_groups_self_cycle_by_function_and_ranks_it_with_gaps(census):
    write_census(census, [row("caller1", spec.CALLS_REFUSED, detail="calls refused: fixture.dep/a"),
                          row("caller2", spec.CALLS_REFUSED, detail="calls refused: fixture.dep/a"),
                          row("unrelated", ":gap/arity")])
    gaps = "#{:gap/calls-refused :gap/closures :gap/vectors}"
    write_census(census, [row("a", spec.CALLS_REFUSED, ns="fixture.dep", gaps=gaps,
                              detail="calls refused: fixture.dep/a")], label="futon2-all")
    cycle, other = seed()
    assert (cycle["form"], cycle["gap_kind"], cycle["rank"]) == ("fn fixture.dep/a", "step1", 1)
    assert cycle["selector"].startswith(f"2 rows; gaps: {gaps}; examples: ")
    assert "fixture.wm/caller1 -> fixture.dep/a -> fixture.dep/a (cycle)" in cycle["selector"]
    assert (other["form"], other["rank"]) == ("gap :gap/arity", 2)
    assert seed([cycle, other]) == []


def test_calls_refused_groups_two_node_cycle_at_the_repeated_function(census):
    a = row("a", spec.CALLS_REFUSED, detail="calls refused: fixture.dep/b")
    write_census(census, [a])
    all_a = row("a", spec.CALLS_REFUSED, detail="calls refused: fixture.dep/b",
                gaps="#{:gap/calls-refused :gap/seqs}")
    write_census(census, [all_a, row("b", spec.CALLS_REFUSED, ns="fixture.dep",
                                     detail="calls refused: fixture.wm/a")], label="futon2-all")
    cycle, = seed()
    assert cycle["form"] == "fn fixture.wm/a"
    assert cycle["selector"].startswith("1 row; gaps: #{:gap/calls-refused :gap/seqs}; examples: ")
    assert "fixture.wm/a -> fixture.dep/b -> fixture.wm/a (cycle)" in cycle["selector"]


def test_calls_refused_checks_tenth_hop_but_not_eleventh(census):
    write_census(census, [
        row("at-limit", spec.CALLS_REFUSED, detail="calls refused: fixture.dep/hop2"),
        row("over-limit", spec.CALLS_REFUSED, detail="calls refused: fixture.dep/hop1"),
    ])
    chain = [row(f"hop{i}", spec.CALLS_REFUSED, ns="fixture.dep",
                 detail=f"calls refused: fixture.dep/hop{i + 1}") for i in range(1, 11)]
    write_census(census, chain + [row("hop11", ":gap/maps", ns="fixture.dep")], label="futon2-all")
    blocked, resolved = seed()
    assert blocked["form"] == "gap :gap/calls-refused"
    assert "fixture.dep/hop10 (:gap/calls-refused; depth: stopped after 10 hops)" in blocked["selector"]
    assert "hop11" not in blocked["selector"]
    assert resolved["form"] == "gap :gap/maps"
    assert "fixture.dep/hop11 (:gap/maps)" in resolved["selector"]


def test_core_only_when_step1_is_neither_added_nor_open(census):
    write_census(census, [row("a", ":gap/arity")])
    item, = seed()
    assert item["gap_kind"] == "step1"
    assert seed([dict(item, state="held")]) == []
    write_census(census, [row("a", "", status="checked")])
    assert seed([dict(item, state="held")]) == []
    core, = seed([dict(item, state="done")])
    assert (core["form"], core["gap_kind"], core["selector"]) == (
        "core next", "core", "notes/core-survey.md order")
    assert seed([core]) == []


def test_split_form_is_reseeded_only_after_its_own_children_close(census):
    write_census(census, [row("a", ":gap/maps")])
    expected, = seed()
    parent = dict(expected, id="parent-id", state="split", parent=None)
    child = dict(id="child-id", parent=parent["id"], form="fix maps", gap_kind="step2", state="done")
    assert seed([parent, child]) == [expected]
    assert seed([parent, dict(child, state="cancelled")]) == [expected]
    assert seed([parent, child, dict(child, id="sibling-id", state="held")]) == []
    assert seed([parent, dict(child, parent="some-other-parent", state="ready")]) == [expected]


def test_ppq_declines_add_when_form_is_already_live(census):
    write_census(census, [row("a", ":gap/maps")])
    requests = []

    def decline(form, kind, rank, selector):
        requests.append((form, kind))
        return None

    spec.seed(decline, [])
    assert requests == [("gap :gap/maps", "step1")]


def test_census_prefers_integration_head_and_falls_back_to_mtime(census, monkeypatch):
    at_head = write_census(census, [row("a", ":gap/at-head")])
    recent = write_census(census, [row("b", ":gap/recent")], revision="a21d229bc-0000001")
    old = write_census(census, [row("c", ":gap/old")], revision="a21d229bc-fffffff")
    for path, when in ((at_head, 100), (recent, 300), (old, 200)):
        os.utime(path, (when, when))
    assert seed()[0]["form"] == "gap :gap/at-head"
    monkeypatch.setattr(spec, "_integration_head", lambda directory: "0123456" + "0" * 33)
    assert seed()[0]["form"] == "gap :gap/recent"

def git(repo, *args):
    return subprocess.check_output(["git", "-C", str(repo), *args], text=True).strip()


def commit(repo, message, *paths):
    git(repo, "add", "--", *paths)
    git(repo, "-c", "user.name=Axolotl fixture", "-c", "user.email=fixture@example.invalid",
        "commit", "-m", message, "--", *paths)
    return git(repo, "rev-parse", "HEAD")


@pytest.fixture
def mini_repo(tmp_path, monkeypatch):
    repo = tmp_path / "repo"
    repo.mkdir()
    git(repo, "init", "-b", "master")
    (repo / "README").write_text("fixture\n")
    base = commit(repo, "base", "README")
    git(repo, "branch", "sa-merge", base)
    monkeypatch.setattr(spec, "AXOLOTL", repo)
    return repo, base


@pytest.fixture
def integration_census(census, mini_repo):
    repo, master = mini_repo
    write_census(census, [row("a", ":gap/maps")])
    git(repo, "switch", "-c", "seat")
    (repo / "README").write_text("accepted seat change\n")
    fix = commit(repo, "fix", "README")
    receipt = dict(id="accepted", form="fix maps", gap_kind="step2", state="done", outcome="fix",
                   commit_sha=fix)
    return repo, master, receipt


def _integrates(items):
    return [item for item in seed(items) if item["gap_kind"] == "integrate"]


def test_seed_integration_for_unmerged_accepted_fix(integration_census):
    _, master, receipt = integration_census
    ignored = [dict(receipt, id="running", state="running"),
               dict(receipt, id="not-a-fix", outcome="false-positive"),
               dict(receipt, id="not-step2", gap_kind="step1"),
               dict(receipt, id="merged", commit_sha=master)]
    item, = _integrates([*ignored, receipt])
    assert item["rank"] == 0 and item["form"] == "integrate sa-merge into master"
    assert item["selector"] == (f"master {master}; sa-merge {master}; "
                                f"accepted fixes waiting to merge: accepted {receipt['commit_sha'][:12]}")


def test_seed_does_not_duplicate_live_integration(integration_census):
    _, _, receipt = integration_census
    item, = _integrates([receipt])
    for state in ("ready", "running", "held"):
        assert _integrates([receipt, dict(item, state=state)]) == []


def test_seed_no_integration_when_all_fixes_merged_and_tips_equal(integration_census):
    repo, _, receipt = integration_census
    git(repo, "branch", "-f", "master", receipt["commit_sha"])
    git(repo, "branch", "-f", "sa-merge", receipt["commit_sha"])
    assert _integrates([receipt]) == []


def test_seed_next_integration_generation_after_done(integration_census):
    repo, master, new = integration_census
    old = dict(new, id="previous-fix", commit_sha=master)
    completed = dict(form="integrate sa-merge into master", gap_kind="integrate", state="done")
    assert _integrates([old, completed]) == []
    item, = _integrates([old, completed, new])
    assert item["form"] == completed["form"]
    assert f"accepted {new['commit_sha'][:12]}" in item["selector"]
    assert "previous-fix" not in item["selector"]
    assert git(repo, "rev-parse", "master", "sa-merge").splitlines() == [master, master]


def test_seed_first_integration_for_strictly_ahead_sa_merge_without_receipts(integration_census):
    repo, master, receipt = integration_census
    ahead = receipt["commit_sha"]
    git(repo, "branch", "-f", "sa-merge", ahead)
    item, = _integrates([])
    assert item["selector"].startswith(f"Item 0: master catch-up; also merge pending fixes if present. "
                                       f"master {master}; sa-merge {ahead}; ")
    assert item["selector"].endswith("accepted fixes waiting to merge: (none)")
    assert _integrates([dict(item, state="running")]) == []
    # If master advances independently, neither equal nor divergent tips qualify.
    git(repo, "switch", "master")
    (repo / "README").write_text("independent master change\n")
    commit(repo, "diverge", "README")
    assert _integrates([]) == []


@pytest.fixture
def sampled_fix(integration_census, tmp_path):
    _, base, receipt = integration_census
    root = tmp_path / "non-default-queue" / "items"
    root.mkdir(parents=True)
    fix = dict(receipt, review=1, attempts=2, branch="seat", rank=3, parent="discovery",
               selector=str(root / "discovery" / "step2.md"))
    sha = fix["commit_sha"]
    (root.parent / "bases.tsv").write_text(
        f"accepted\t1\t{sha}\tutc\naccepted\t2\t{sha}\tutc\n"
        f"accepted\t2\t{base}\tutc\naccepted\t3\t{sha}\tutc\n")
    return root, base, fix


def test_sample_flag_seeds_one_review_using_accepted_attempt(sampled_fix):
    root, base, fix = sampled_fix
    added = seed([fix], work_root=root)
    review, = [item for item in added if item["gap_kind"] == "review"]
    assert review["parent"] == fix["id"] and review["form"] == "review accepted" and review["rank"] == 0
    assert json.loads(review["selector"]) == dict(branch="seat", commit=fix["commit_sha"], base=base,
                                                 gates=str(root / "accepted" / "gates.md"))
    assert not any(item["gap_kind"] == "integrate" for item in added)
    assert not any(item["gap_kind"] == "review" for item in seed([dict(fix, review=0)], work_root=root))


def test_existing_review_is_not_reseeded(sampled_fix):
    root, _, fix = sampled_fix
    review = dict(id="review-id", gap_kind="review", form="review accepted", parent=fix["id"], state="ready")
    for state in ("ready", "running", "held", "done", "cancelled"):
        assert not any(item["gap_kind"] == "review"
                       for item in seed([fix, dict(review, state=state)], work_root=root))


def test_refused_review_seeds_one_new_generation_with_findings(sampled_fix):
    root, _, fix = sampled_fix
    findings = "Test never sees the refusal message.\nPin the full message."
    review = dict(id="review-id", gap_kind="review", form="review accepted", parent=fix["id"],
                  state="done", outcome="refused", evidence=findings)
    discovery = dict(id="discovery", form="gap :gap/maps", gap_kind="step1", state="split")
    items = [fix, review, discovery]
    replacement_items = seed(items, work_root=root)
    assert not any(item["form"] == discovery["form"] for item in replacement_items)
    retry, = (item for item in replacement_items if item["gap_kind"] == "step2")
    assert retry["form"] == fix["form"] and retry["parent"] == fix["parent"] and retry["rank"] == fix["rank"]
    assert spec._retry_selector_parts(retry["selector"]) == (review["id"], findings, fix["selector"])
    step2_prompt = spec._implementation_prompt(retry["selector"], "seat2", fix["commit_sha"], root / "retry")
    assert findings in step2_prompt and f"read the parent plan at {fix['selector']}" in step2_prompt
    for state in ("ready", "done"):
        assert not any(item["gap_kind"] == "step2" for item in
                       seed([*items, dict(retry, id="replacement", state=state)], work_root=root))


@pytest.mark.parametrize("verdict,eligible", [(None, False), ("refused", False), ("approved", True)])
def test_integration_seed_and_prompt_query_agree_on_review_verdict(sampled_fix, verdict, eligible):
    root, _, fix = sampled_fix
    review = dict(id="review-id", gap_kind="review", form="review accepted", parent=fix["id"],
                  state="done" if verdict else "running", outcome=verdict, evidence="findings")
    items = [fix, review]
    integrations = [item for item in seed(items, work_root=root) if item["gap_kind"] == "integrate"]
    assert len(integrations) == int(eligible)
    if eligible:
        assert f"accepted {fix['commit_sha'][:12]}" in integrations[0]["selector"]
    prompt = spec._integration_prompt(fix["commit_sha"], root / "integration")
    sql = prompt.split("SELECT fix.id", 1)[1].split(";", 1)[0]
    fields = "id branch commit_sha gap_kind state outcome review parent".split()
    with sqlite3.connect(":memory:") as db:
        db.execute("CREATE TABLE items (id, branch, commit_sha, gap_kind, state, outcome, review, parent)")
        db.executemany("INSERT INTO items VALUES (?,?,?,?,?,?,?,?)", [[item.get(k) for k in fields] for item in items])
        expected = [(fix["id"], fix["branch"], fix["commit_sha"])] if eligible else []
        assert db.execute("SELECT fix.id" + sql).fetchall() == expected


def _gate_workdir(tmp_path):
    workdir = tmp_path / "q" / "items" / "item"
    workdir.mkdir(parents=True)
    (workdir / "gates.md").write_text(
        "cmp /tmp/before /tmp/restored\nprobe 1 src/a.clj:31\n"
        "probe 2 src/b.clj:32\nprobe 3 src/c.cljc:33\n")
    return workdir


@pytest.fixture
def prompt_repo(mini_repo, tmp_path, monkeypatch):
    repo, _ = mini_repo
    git(repo, "switch", "sa-merge")
    rules = "Fixture rules start\n\nEvery line must survive.\nFinal line.\n"
    path = repo / spec.RULES_PATH
    path.parent.mkdir(parents=True)
    path.write_text(rules)
    base = commit(repo, "rules at dispatch", spec.RULES_PATH)
    git(repo, "switch", "master")
    monkeypatch.setattr(spec, "CENSUS", tmp_path / "master-ro" / "census")
    queue = tmp_path / "queue with spaces"
    queue.mkdir()  # ppq has set up the queue, but has not created the item dir
    return repo, base, rules, queue / "items" / "item"


def _prompt_results(text):
    return [json.loads(line.removeprefix("PPQ_RESULT: ")) for line in text.splitlines()
            if line.startswith("PPQ_RESULT: ")]


@pytest.mark.parametrize("kind,task", [
    ("step1", "common cause"), ("defect", "single-file fixture"), ("core", "notes/core-survey.md"),
])
def test_discovery_prompt_returns_exact_child_for_all_discovery_kinds(prompt_repo, kind, task):
    _, _, rules, workdir = prompt_repo
    item = dict(id="item", form="gap :gap/maps", gap_kind=kind, selector="3 live rows")
    text = spec.prompt(item, 1, 2, None, workdir)
    assert text.splitlines()[0] == "Requisition: M-axolotl — item: gap :gap/maps"
    assert task in text and "3 live rows" in text and text.endswith(rules)
    assert {result["outcome"] for result in _prompt_results(text)} == {"split", "false-positive", "held"}
    split = next(result for result in _prompt_results(text) if result["outcome"] == "split")
    assert split["children"] == [dict(form="implement gap :gap/maps", kind="step2",
                                      selector=str(workdir / "step2.md"))]
    workdir.mkdir(parents=True)
    (workdir / "step2.md").write_text("Live rows and plan\n")
    assert spec.accept(item, split, workdir) == []


def test_step2_prompt_pins_base_for_worktree_result_and_latest_attempt_row(prompt_repo):
    repo, base, rules, workdir = prompt_repo
    item = dict(id="item", form="fix maps", gap_kind="step2", attempts=1,
                selector=str(workdir.parent / "parent" / "step2.md"))
    other_before = "other\t2\t" + base + "\t2000-01-01T00:00:00+00:00\n"
    ledger = workdir.parent.parent / "bases.tsv"
    ledger.write_text(other_before)
    text = spec.prompt(item, 2, 2, "gate 5:\nfile.clj:42", workdir)
    assert text.splitlines()[0] == "Requisition: M-axolotl — item: fix maps"
    assert item["selector"] in text and "gate 5:\nfile.clj:42" in text and text.endswith(rules)
    assert str(workdir / "gates.md") in text and "cmp SAVED RESTORED" in text
    assert "three separate `probe … FILE.clj:LINE` rows" in text
    assert not workdir.exists()
    assert spec._recorded_base(item, workdir) == base

    git(repo, "switch", "sa-merge")
    (repo / "README").write_text("advanced sa-merge\n")
    newer = commit(repo, "advance sa-merge", "README")
    git(repo, "switch", "master")
    retry = spec.prompt(item, 2, 2, None, workdir)
    start = next(line for line in retry.splitlines() if line.startswith("git -C "))
    args = shlex.split(start)
    fix = next(result for result in _prompt_results(retry) if result["outcome"] == "fix")
    assert args == ["git", "-C", str(repo), "worktree", "add", "-b", fix["branch"],
                    str(spec.CENSUS.parent.parent / fix["branch"]), newer]
    assert fix == {"outcome": "fix", "branch": f"ppq-axolotl-item-a2-{newer[:12]}",
                   "commit": "<full fix SHA>", "base": newer}
    assert spec._recorded_base(item, workdir) == newer
    old, first, second = ledger.read_text().splitlines()
    assert old + "\n" == other_before
    for line, expected in ((first, base), (second, newer)):
        item_id, attempt, sha, utc = line.split("\t")
        assert (item_id, attempt, sha) == ("item", "2", expected)
        assert datetime.fromisoformat(utc).utcoffset() == timedelta(0)


def test_integration_prompt_names_live_batch_source_and_baseline_gates(prompt_repo):
    _, base, rules, workdir = prompt_repo
    item = dict(id="item", form="Item 0: integrate sa-merge into master", gap_kind="integrate")
    text = spec.prompt(item, 1, 2, None, workdir)
    assert text.splitlines()[0] == f"Requisition: M-axolotl — item: {item['form']}"
    assert str(spec.CENSUS.parent) in text and base in text and text.endswith(rules)
    assert "worktree add" not in text
    assert "gaps-census-classifies-definitions" in text and "--ff-only sa-merge" in text
    assert str(workdir.parent.parent / "queue.sqlite") in text and "mode=ro" in text
    assert "bb gaps --label futon2-all" in text and "bb gaps --label wm-kinds" in text
    assert "checked → refused" in text and "no new :defect" in text
    fix = next(result for result in _prompt_results(text) if result["outcome"] == "fix")
    assert fix["commit"] == "<full new master SHA>" and "branch" not in fix
    assert spec._recorded_base(dict(item, attempts=0), workdir) == base


def test_review_prompt_checks_judgement_only_and_verdict_requires_evidence(prompt_repo):
    _, base, rules, workdir = prompt_repo
    accepted = {"branch": "seat", "commit": "a" * 40, "base": base,
                "gates": str(workdir.parent / "fix" / "gates.md")}
    item = dict(id="item", form="review fix", gap_kind="review", selector=json.dumps(accepted))
    text = spec.prompt(item, 1, 2, None, workdir)
    assert text.splitlines()[0] == "Requisition: M-axolotl — item: review fix"
    assert text.endswith(rules) and all(value in text for value in accepted.values())
    assert "plant actually break" in text and "exact refusal message" in text and "at the cited revision" in text
    assert "Do not rerun the mechanical acceptance gates" in text and "Commit nothing" in text
    results = _prompt_results(text)
    assert {result["outcome"] for result in results} == {"approved", "refused"}
    for result in results:
        assert spec.accept(item, result, workdir) == []
        for evidence in (None, "   ", 1):
            assert spec.accept(item, dict(result, evidence=evidence), workdir)
    for outcome in ("fix", "held", "false-positive", "reviewed"):
        assert spec.accept(item, {"outcome": outcome, "evidence": "text"}, workdir)


def test_prompt_cannot_record_dispatch_without_rules_at_pinned_base(mini_repo, tmp_path):
    workdir = tmp_path / "items" / "item"
    with pytest.raises(ValueError, match="read packet rules"):
        spec.prompt(dict(id="item", form="core next", gap_kind="core"), 1, 2, None, workdir)
    assert not (tmp_path / "bases.tsv").exists()


def test_accept_shapes(tmp_path):
    item = {"gap_kind": "step1"}
    for outcome in ("held", "false-positive"):
        assert spec.accept(item, {"outcome": outcome}, tmp_path)
        assert not spec.accept(item, {"outcome": outcome, "evidence": "reason"}, tmp_path)
    assert spec.accept(item, {"outcome": "fix"}, tmp_path) == ["unexpected outcome fix for kind step1"]
    child = {"form": "fix gap", "kind": "step2", "selector": str(tmp_path / "step2.md")}
    for children in ([], [child, child], [dict(child, kind="step1")], [dict(child, selector="elsewhere")]):
        assert spec.accept(item, {"outcome": "split", "children": children}, tmp_path)
    split = {"outcome": "split", "children": [child]}
    assert spec.accept(item, split, tmp_path)
    (tmp_path / "step2.md").write_text(" \n")
    assert spec.accept(item, split, tmp_path)
    (tmp_path / "step2.md").write_text("Plan\n")
    for kind in ("step1", "defect", "core"):
        assert not spec.accept({"gap_kind": kind}, split, tmp_path)


def test_dispatch_reserves_integration_without_blocking_discovery():
    a, b = ({"id": f"integrate-{i}", "gap_kind": "integrate"} for i in (1, 2))
    step1, step2, core = ({"gap_kind": k} for k in ("step1", "step2", "core"))
    assert spec.dispatchable([step2, core, step1], []) == [step2, core, step1]
    assert spec.dispatchable([step2, core, a, step1, b], []) == [a, core, step1]
    assert spec.dispatchable([step2, core, a, step1, b], [step2]) == [core, step1]
    assert spec.dispatchable([step2, core, a, step1, b], [a]) == [core, step1]


def test_gate_a_checks_independent_attempt_base_and_divergence(mini_repo, tmp_path):
    repo, base = mini_repo
    workdir = _gate_workdir(tmp_path)
    git(repo, "switch", "-c", "seat")
    (repo / "README").write_text("seat\n")
    seat = commit(repo, "seat", "README")
    item = {"id": "item", "attempts": 1, "gap_kind": "step2"}
    result = dict(outcome="fix", branch="seat", commit=seat, base=base)
    assert "recorded base missing" in spec.accept(item, result, workdir)[0]
    ledger = workdir.parent.parent / "bases.tsv"
    ledger.write_text(f"item\t2\t{seat}\tutc\nitem\t1\t{base}\tutc\n")
    assert f"recorded base {seat}" in spec.accept(item, result, workdir)[0]
    with ledger.open("a") as f:
        f.write(f"item\t2\t{base}\tutc\n")
    assert spec._provenance(item, result, workdir) is None
    git(repo, "switch", "sa-merge")
    (repo / "README").write_text("integration\n")
    newer = commit(repo, "new integration tip", "README")
    assert spec._provenance(item, result, workdir) is None
    with ledger.open("a") as f:
        f.write(f"item\t2\t{newer}\tutc\n")
    reason, = spec.accept(item, dict(result, base=newer), workdir)
    assert "git merge-base" in reason and "--is-ancestor" not in reason
    assert f"expected {newer}; got {base}" in reason
    print(reason)


def test_gate_5_refuses_added_literals_from_the_census(mini_repo, census):
    repo, _ = mini_repo
    ns = "futon2.aif.action-identity"
    rows = [row("canonical", ":gap/seqs", ns=ns), row("result", ":gap/maps")]
    write_census(census, rows)
    write_census(census, rows, label="futon2-all")
    (repo / "src").mkdir()
    vocab = "src/vocab.clj"
    (repo / vocab).write_text(f'(def words ["result" \'{ns}/canonical])\n;; not a literal: \'canonical\n')
    base = commit(repo, "pre-existing vocabulary", vocab)
    path = "src/rule.clj"
    (repo / path).write_text(f'(def rule ({ns}/canonical "result"))\n')
    good = commit(repo, "call and reuse existing bare word", path)
    assert spec._check_names(repo, base, good) is None
    with (repo / path).open("a") as f:
        f.write(f";; \"canonical\" is mentioned in a comment\n(def bad {ns}/canonical)\n"
                f"(def planted ['{ns}/canonical 'canonical (quote canonical)])\n")
    bad = commit(repo, "plant literals", path)
    # The worktree already has the new bare literal; only the base can exempt it.
    reason = spec._check_names(repo, base, bad)
    assert reason.count("src/rule.clj:4") == 3 and "src/rule.clj:3" not in reason
    for literal in (f"'{ns}/canonical", "'canonical", "(quote canonical)"):
        assert f"src/rule.clj:4 {literal}" in reason
    assert '"result"' not in reason
    print(reason)


def test_gate_f_requires_added_or_modified_test(mini_repo):
    repo, base = mini_repo
    (repo / "README").write_text("no test\n")
    bad = commit(repo, "no tests", "README")
    reason = spec._check_test_diff(repo, base, bad)
    assert "no added or modified test file" in reason
    print(reason)
    (repo / "test").mkdir()
    (repo / "test/unit.clj").write_text("fixture")
    good = commit(repo, "test", "test/unit.clj")
    assert spec._check_test_diff(repo, base, good) is None


def test_gate_g_requires_plant_and_distinct_probe_rows(tmp_path):
    workdir = _gate_workdir(tmp_path)
    assert spec._check_evidence(workdir) is None
    (workdir / "gates.md").write_text("cmp a b\nprobe src/a.clj:1\n" * 3)
    reason = spec._check_evidence(workdir)
    assert "found 1 probes" in reason
    print(reason)


def test_integration_checks_current_master_and_both_censuses(mini_repo):
    repo, base = mini_repo
    census = repo / "census"
    census.mkdir()
    previous = [row("kept", "", status="checked"), row("otherwise", ":gap/maps")]
    old = [write_census(census, previous, label=label) for label in ("wm-kinds", "futon2-all")]
    commit(repo, "first census", *(str(p.relative_to(repo)) for p in old))
    revision = "a21d229bc-fac3427"
    new = [write_census(census, previous, label=label, revision=revision)
           for label in ("wm-kinds", "futon2-all")]
    head = commit(repo, "latest census", *(str(p.relative_to(repo)) for p in new))
    item = {"gap_kind": "integrate"}
    assert spec.accept(item, {"outcome": "fix", "commit": base}, repo)
    assert not spec.accept(item, {"outcome": "fix", "commit": head}, repo)
    write_census(census, [row("kept", ":gap/maps")], revision=revision)
    write_census(census, [row("otherwise", ":defect/jvm")], label="futon2-all", revision=revision)
    bad = commit(repo, "plant census regressions", *(str(p.relative_to(repo)) for p in new))
    errors = spec.accept(item, {"outcome": "fix", "commit": bad}, repo)
    assert len(errors) == 2 and "checked -> refused" in errors[0] and "new defect" in errors[1]


REAL_AXOLOTL = pytest.mark.skipif(
    os.environ.get("AXOLOTL_REAL_GATES") != "1" or not spec.AXOLOTL.is_dir(),
    reason="opt in with AXOLOTL_REAL_GATES=1 and a real Axolotl checkout",
)


def _require_load_headroom():
    if os.getloadavg()[0] > 26:
        pytest.skip("load above 26; wait before running real Axolotl gates")


@pytest.fixture(scope="module")
def real_fixture(tmp_path_factory):
    _require_load_headroom()
    from uuid import uuid4

    root = tmp_path_factory.mktemp("o24-axolotl-real")
    tree = root / "seat"
    prefix = f"o24-gate-{uuid4().hex[:8]}"
    base = git(spec.AXOLOTL, "rev-parse", "refs/heads/sa-merge")
    names = []
    git(spec.AXOLOTL, "worktree", "add", "--detach", str(tree), base)
    try:
        def branch(suffix, start):
            name = f"{prefix}-{suffix}"
            git(tree, "switch", "-c", name, start)
            names.append(name)
            return name

        good_branch = branch("good", base)
        example = "examples/o24-gate-example.axl"
        (tree / example).write_bytes((tree / "examples/distinct.axl").read_bytes())
        expected = tree / "examples/EXPECTED.tsv"
        with expected.open("a", encoding="utf-8") as f:
            rows = expected.read_text(encoding="utf-8").splitlines()
            f.writelines("o24-gate-example\t" + row.split("\t", 1)[1] + "\n"
                         for row in rows if row.startswith("distinct\t"))
        test = "test/axolotl/o24_gate_fixture_test.clj"
        (tree / test).write_text("(ns axolotl.o24-gate-fixture-test\n"
                                 "  (:require [clojure.test :refer [deftest is]]))\n"
                                 "(deftest copied-example-distinct\n"
                                 "  (is (= [1 2 3] (distinct [1 2 1 3 2]))))\n")
        good = commit(tree, "copy a passing example and its expected rows", example,
                      "examples/EXPECTED.tsv", test)

        branch("open", good)
        proofs = "examples/o24-gate-example.antt-proofs.edn"
        with (tree / example).open("a") as f:
            f.write("\n(defn o24-open [x] {:pre [(int? x)] :post [(= % x)]} x)\n")
        (tree / proofs).write_text('{"o24-open.post.1" :hole}\n')
        opened = commit(tree, "plant an open example obligation", example, proofs)

        branch("removed", good)
        # Removing the example and its expectations together fools `bb examples`,
        # so the base-set comparison is the only part of gate 6 that catches it.
        (tree / "examples/distinct.axl").unlink()
        expected.write_text("".join(row for row in expected.read_text().splitlines(keepends=True)
                                    if not row.startswith("distinct\t")))
        removed = commit(tree, "plant lost baseline EXPECTED rows", "examples/distinct.axl",
                         "examples/EXPECTED.tsv")

        branch("whitespace", good)
        with (tree / test).open("a") as f:
            f.write(";; planted trailing space \n")
        whitespace = commit(tree, "plant whitespace", test)
        yield dict(tree=tree, example=example, base=base, good=good, good_branch=good_branch,
                   opened=opened, removed=removed, whitespace=whitespace)
    finally:
        git(spec.AXOLOTL, "worktree", "remove", "--force", str(tree))
        for branch_name in names:
            git(spec.AXOLOTL, "branch", "-D", branch_name)


@REAL_AXOLOTL
def test_real_axolotl_good_step2_accepts(real_fixture, tmp_path):
    _require_load_headroom()
    workdir = _gate_workdir(tmp_path)
    item = {"id": "item", "attempts": 0, "gap_kind": "step2"}
    base = real_fixture["base"]
    (workdir.parent.parent / "bases.tsv").write_text(f"item\t1\t{base}\tutc\n")
    start = time.monotonic()
    errors = spec.accept(item, dict(outcome="fix", base=base, commit=real_fixture["good"],
                                   branch=real_fixture["good_branch"]), workdir)
    print(f"good step2 accept wall: {time.monotonic() - start:.2f}s")
    assert errors == []


@REAL_AXOLOTL
def test_real_axolotl_gate_1_detects_open_obligation(real_fixture):
    _require_load_headroom()
    tree = real_fixture["tree"]
    git(tree, "switch", "--detach", real_fixture["opened"])
    reason = spec._check_examples(tree, [real_fixture["example"]])
    assert reason and "o24-open.post.1" in reason
    assert any(int(report[1]) > 0 for report in spec.EXAMPLE_REPORT.findall(reason))
    print(reason)


@REAL_AXOLOTL
def test_real_axolotl_gate_6_detects_lost_rows_even_when_examples_pass(real_fixture):
    _require_load_headroom()
    tree = real_fixture["tree"]
    git(tree, "switch", "--detach", real_fixture["removed"])
    reason = spec._check_expected(tree, real_fixture["base"], real_fixture["removed"])
    assert reason and "0 differences" in reason and "removed EXPECTED: distinct\t" in reason
    print(reason)


@REAL_AXOLOTL
def test_real_axolotl_gate_8_detects_whitespace(real_fixture):
    _require_load_headroom()
    tree = real_fixture["tree"]
    git(tree, "switch", "--detach", real_fixture["whitespace"])
    reason = spec._check_lint_and_diff(tree, real_fixture["base"], real_fixture["whitespace"])
    assert reason and "trailing whitespace" in reason
    assert "bb lint" not in reason  # lint alone admits the fixture
    print(reason)
