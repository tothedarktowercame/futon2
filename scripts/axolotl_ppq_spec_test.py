"""Tests for the Axolotl queue's census-to-item seeder; no queue database."""

import csv
import os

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
def census(tmp_path, monkeypatch):
    monkeypatch.setattr(spec, "CENSUS", tmp_path)
    monkeypatch.setattr(spec, "_integration_head", lambda directory: "32b8f16" + "0" * 33)
    return tmp_path


def seed(items=()):
    added = []

    def add(form, kind, rank, selector):
        added.append(dict(form=form, gap_kind=kind, rank=rank, selector=selector, state="ready"))
        return len(added)

    spec.seed(add, items)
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