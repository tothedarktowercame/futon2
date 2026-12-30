#!/usr/bin/env python3
"""Write SUPPLEMENT-wm.md: the War Machine Lean, row by row against the R-numbers.

Generated from the same checklist output the map reads
(~/storage/cascade-live/wm-r-checklist.json, written by check_wm_r_checklist.clj), so the supplement
cannot say something the checklist does not. Nothing here is hand-written per row except the
same-value-check notes (wm_map.VALUE_CHECK) and the reachability table below.

usage: wm_supplement.py [out.md]
"""
import json, os, re, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import wm_map  # noqa: E402  (TITLE, VALUE_CHECK, ON_CLICK, AROUND, place)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CHECK = os.path.expanduser("~/storage/cascade-live/wm-r-checklist.json")

# Whether a click reaches each function a matching Lean statement was read against, and how:
#   (reached, None)        a click reaches it and the selection reads its result
#   (reached, "unread")    a click runs it (R16: after selection, for the run record's
#                          :want-entry-thetas) and records the result; the selection does not read it
#   (reached, "discarded") reached only inside the judge's own choice, which the click discards
#                          (no entry has this since S6 piece 1, futon2 d940f8b7c: a click no longer
#                          calls the judge; the label stays for the record below)
# From claude-32's static call graph on futon2 76df8939a (merged to main as e8c237186, 2026-12-07;
# ~/notes/claude-32/b1-reach-r16-76df8939a.tsv): clj-kondo over src + scripts, from
# full-loop-runtime/run-opportunity!, with defmethod bodies, production-default ports and
# requiring-resolve edges. A static graph counts a branch never taken as reached. Keyed by the
# function's name; a function not listed here is shown as "not checked".
REACH = {
    "futon3c.cascade.live-r1/item-r1": (True, None),
    # S6p1 "futon2.aif.observation/observation-envelope": (True, "unread"),
    # S6p1 "futon2.report.war-machine/apply-arena-belief-events": (True, "unread"),
    "futon2.aif.observation-model/class-of-state": (True, None),
    "futon2.aif.observation-model/query": (True, None),
    "futon2.aif.cascade-model-manifest/co-apply-kernel": (True, None),
    "futon2.aif.cascade-shape-g/class-emission-model": (True, None),
    "futon2.aif.cascade-coapply-g/compare-at-horizon": (True, None),
    # S6p1 "futon2.aif.cascade-selection/selection-posterior": (True, "discarded"),  # corrected 2026-12-09: judge only (kimi-5 re-check; callers grepped by claude-27)
    # S6p1 "futon2.aif.cascade-shape-g/arranged->candidate": (True, "discarded"),
    # S6p1 "futon2.aif.wm.family-selection/families-for-field": (True, "discarded"),
    # S6p1 "futon2.aif.target-policy-family/policy-family": (True, "discarded"),
    # S6p1 "futon2.aif.precision/update-precision-state": (True, "unread"),
    # S6p1 "futon2.aif.observation-label-reader/read-rates-inputs": (True, "discarded"),  # corrected 2026-12-09: judge only, and not among the recorded readings
    # S6p1 "futon2.aif.free-energy/channel-prediction-error": (True, "unread"),
    # S6p1 "futon2.aif.free-energy/compute-prediction-error": (True, "unread"),
    "futon2.aif.r9-checker/check-independence": (False, None),
    "futon2.aif.wm.run-output/receipt": (True, None),
    "futon2.aif.hierarchical-budget/arbitrate": (False, None),
    # S6p1 "futon2.aif.calibration-cycle/check-apparatus": (True, "unread"),
    # S6p1 "futon2.aif.calibration-cycle/apparatus-return": (True, "unread"),
    # S6p1 "futon2.aif.policy/select-action-cascades": (True, "discarded"),  # corrected 2026-12-09: judge only (kimi-5 re-check; callers grepped by claude-27)
    # S6p1 "futon2.aif.cascade-prior/habit-masses": (True, "discarded"),  # corrected 2026-12-09: judge only (kimi-5 re-check; callers grepped by claude-27)
    "futon2.aif.learning-trial-ledger/pattern-theta": (True, "unread"),
    "futon2.aif.cascade-model-manifest/outcome-risk": (True, None),
    "futon2.aif.tripwire/evaluate-wire": (True, None),
    "futon2.aif.tripwire/observe!": (True, None),
    "futon2.aif.cascade-coapply-g/beta-novelty": (True, None),
    # Re-checked 2026-12-09 (kimi-5, E-kimi-task-548): 21 of the 28 entries above stand; four are
    # corrected in place. Three are left as they were: wm.run-output/receipt, tripwire/evaluate-wire
    # and tripwire/observe! run on every click and their results are recorded, not read by the
    # choice. A receipt and a tripwire are not inputs to a choice, so "read by the selection" is
    # the wrong test for them; they stay (True, None) until the page has a test that fits them.
    # Added 2026-12-09 by claude-27, by reading call sites on main (not from the graph above):
    # the want selection, the click's route to an action since 2026-12-07.
    "futon2.aif.want-cascade-acceptance/score": (True, None),               # want-reading-policies/policy
    "futon2.aif.want-cascade-acceptance/acceptance-chance": (True, None),   # called by score
    "futon2.aif.want-execution/tie-at-minimum": (True, None),               # want-execution/after-selection
    "futon2.aif.pattern-belief/history": (True, None),                      # runner/want-test-history, both branches
    # Callers grepped 2026-12-09: the judge (wm/cascade_decision), and runner/want-selection-precision,
    # which returns a typed absence before calling it on a want menu (no habit mass, no F status).
    # R14 B2b (2026-12-09): the want selection computes it when the census certifies every scored cascade
    "futon2.aif.cascade-selection/iterate-precision": (True, None),
    # Added 2026-12-09 by claude-11 after R8 piece 5b (futon2 fee27e9c0): run-want-selection calls it on
    # every want click and the record keeps its beta; the choice does not read beta, so "unread".
    # 2026-12-09 (Joe): 5b's removal of F is reverted and WantFCommon is withdrawn as evidence;
    # precision with F per policy is owed at the task choice.
    "futon2.aif.full-loop-runner/want-selection-precision": (True, "unread"),
    # S6 piece 1 (futon2 d940f8b7c, 2026-12-09): a click no longer calls the judge, so the
    # entries marked "# S6p1" above, reached only through the judge's readings phase or its
    # discarded choice, are no longer reached that way. Their other callers have not been traced
    # from the runtime entry, so they show as "not checked" until a new call graph is read.
    # learning-trial-ledger/pattern-theta stays: want-entry-thetas calls it after selection.
}

MAX_SOURCE_LINES = 40  # a longer declaration is cut, with a note saying how much is left out

BADGE_KEY = """Each row, and each Lean item, carries up to two badges, modelled on the ACM artifact badges. They
are awarded by rule from the checklist; none is awarded by hand.

| badge | awarded when |
|---|---|
| **[Artifact Exists]** | a Lean statement has been read against the code a click runs and says the same thing, and a click reaches that code today. For a row: at least one of its Lean items has this |
| **[Artifact Evaluated]** | a click has run and its run certificate carries a line showing that the Lean statement matches what that click did. No row has this yet: the certificate assembler is not built |

Between the two there is a weaker check, shown as a column and not as a badge: a *same-value script* evaluates
the Lean statement and the running Clojure function on named inputs and the results agree. It is run by hand,
on chosen inputs, outside a click.

**[Artifact Exists]** says a click runs the code. It does not say the click's choice of cascade depends on the
result. Where a step runs on every click and its result is only recorded, the item and the row say so
("runs; the selection does not read its result"). Replacing each such step by one the selection reads is
separate, later work.

A badge says nothing about the parts of the requirement the row's notes list as not covered."""


def requirement(row):
    for p in row["ends"]["catalogue"]["pointers"]:
        t = p.get("text") or ""
        m = re.search(r"\\emph\{Requirement\.\}\s*(.*?)\s*\\textbf\{If\}", t, re.S)
        if m:
            return re.sub(r"\s+", " ", m.group(1)).replace("~", " ").strip()
    return None


def lean_source(p):
    w = p.get("where") or {}
    try:
        lines = open(w["file"]).read().split("\n")
        src = lines[w["start-line"] - 1:w["end-line"]]
        if len(src) > MAX_SOURCE_LINES:
            src = src[:MAX_SOURCE_LINES] + [f"-- ... {len(src) - MAX_SOURCE_LINES} more lines in {os.path.basename(w['file'])}"]
        return "\n".join(src)
    except Exception:
        return None


def reach_of(fn):
    parts = [REACH.get(f.strip()) for f in (fn or "").split(" and ")]
    if not parts or any(r is None for r in parts): return None, "not checked whether a click reaches it"
    if not all(r[0] for r in parts): return False, "no click reaches it"
    kinds = {r[1] for r in parts}
    if "discarded" in kinds: return True, "reached only inside the judge's own choice, which the click discards"
    if "unread" in kinds: return True, "a click runs it; the selection does not read its result"
    return True, "a click reaches it"


def model_decisions(decisions):
    """Render accepted modelling choices carried through the checklist JSON.

    These are not badges and do not claim a matching live implementation.
    They make the bounded choices that shape subsequent Lean declarations
    visible on the public supplement, with their sources and falsifiers.
    """
    out = [
        "## Accepted model decisions\n",
        "These decisions constrain the next Lean declarations. They are not "
        "**[Artifact Exists]** or **[Artifact Evaluated]** claims. Each entry "
        "comes from `wm-r-checklist.edn`, so the public page and the review "
        "source carry the same stable id.\n",
    ]
    for d in decisions or []:
        did = str(d.get("id") or "unnamed")
        out.append(f"### {did}: {d.get('title', '')}\n")
        out.append(
            f"Status: **{d.get('status', 'unknown')}**. Decided by "
            f"{d.get('decided-by', 'unknown')}, {d.get('date', 'undated')}.\n"
        )
        for label, key in (
            ("Decision", "decision"),
            ("Literature and modelling basis", "literature-basis"),
            ("Lean work this authorises", "lean-plan"),
        ):
            if d.get(key):
                out.append(f"**{label}.** {d[key]}\n")
        if d.get("falsifiers"):
            out.append("**Required falsifiers.**\n")
            out.extend(f"- {x}" for x in d["falsifiers"])
            out.append("")
        if d.get("trace"):
            out.append("**Trace.**\n")
            out.extend(f"- `{x}`" for x in d["trace"])
            out.append("")
    return "\n".join(out)


def row_section(row, counts):
    rid = row["id"]; out = []
    lp = row["ends"]["lean"]["pointers"]
    matches = [p for p in lp if p.get("status") == "ok" and p.get("reading") == "matches"]
    reached = [p for p in matches if reach_of(p.get("reading-against"))[0]]
    lost = [p for p in reached if reach_of(p.get("reading-against"))[1] != "a click reaches it"]
    b_match = bool(reached)
    b_value = b_match and rid in wm_map.VALUE_CHECK
    badges = []
    if b_match: badges.append("**[Artifact Exists]**")
    counts["match"] += b_match; counts["value"] += b_value
    all_lost = bool(reached) and len(lost) == len(reached)
    counts["lost"] += all_lost
    counts["table"].append((rid, wm_map.TITLE.get(rid, row.get("title") or ""), b_match, b_value, len(reached), len(matches), len(lp),
                            "no: runs, recorded only" if all_lost else ("no badge" if not reached else ("partly" if lost else "yes"))))
    title = wm_map.TITLE.get(rid, row.get("title") or "")
    out.append(f"## {rid}. {title}\n")
    out.append(f"Badges: {' '.join(badges) if badges else 'none'}. Place: {wm_map.place(rid)}.\n")
    if reached and len(lost) == len(reached):
        out.append("*Every function this row's matching Lean was read against runs on a click, and its result is "
                   "recorded in the run record; the selection does not read it. The step stays until one the "
                   "selection reads is on the click, and is removed only after that.*\n")
    req = requirement(row)
    if req: out.append(f"**Requirement.** {req}\n")
    elif not rid.startswith("R"): out.append("**Requirement.** No R-number; the row exists because a click computes this.\n")
    if matches:
        out.append("### Lean that matches the click\n")
        for p in matches:
            fn = p.get("reading-against"); _, rtxt = reach_of(fn)
            badge = "**[Artifact Exists]** " if p in reached else "*(no badge)* "
            out.append(f"{badge}**`{p['name']}`** read against `{fn}` ({rtxt}).\n")
            src = lean_source(p)
            if src: out.append("```lean\n" + src + "\n```\n")
            if p.get("reading-note"): out.append(p["reading-note"].strip() + "\n")
    else:
        out.append("### Lean that matches the click\n\nNone.\n")
    if rid in wm_map.VALUE_CHECK:
        out.append("### Same-value check\n\n" + wm_map.VALUE_CHECK[rid][0].upper() + wm_map.VALUE_CHECK[rid][1:] + ".\n")
    else:
        out.append("### Same-value check\n\nNone.\n")
    others = [p for p in lp if p not in matches]
    if others:
        out.append("### Other Lean named for this row\n")
        label = {"differs": "says something different from the click", "no-counterpart": "has no counterpart on a click",
                 "old-path": "describes a path a click no longer takes"}
        for key in ("differs", "no-counterpart", "old-path"):
            ps = [p for p in others if p.get("reading") == key]
            if ps:
                names = ", ".join("`" + p["name"].split("DarkTower.")[-1] + "`" for p in ps)
                out.append(f"- {len(ps)} that {label[key]}: {names}")
        out.append("")
    todo = [t for t in row.get("todo") or [] if not t.startswith("add Hazel")]
    if todo:
        out.append("### What the row's notes say is not covered\n")
        for t in todo: out.append("- " + t)
        out.append("")
    return "\n".join(out)


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "holes/labs/wm-contract/SUPPLEMENT-wm.md")
    chk = json.load(open(CHECK)); rows = chk["rows"]
    counts = {"match": 0, "value": 0, "lost": 0, "table": []}
    sections = [row_section(r, counts) for r in rows]
    application_boundary = """## Scope boundary: AIF and the exact War Machine

<div class="wm-application-boundary">

**War Machine application profile — not AIF per se.**  Active inference
supplies the beliefs, policies, expected free energy, learning, precision and
the generic nesting relation.  The choice to run **exactly three** control
layers, and the operational meanings assigned to them, belongs to this War
Machine.

| concern | generic AIF statement | War Machine application ruling |
|---|---|---|
| depth | `AIF.SelectThenAct` permits processes to nest to any depth | `WarMachine.AIFLayer` has exactly task selection, cascade construction and action selection |
| adjacent joins | `AIF.threeLayers` applies the same `SelectThenAct` join twice | task selection conditions construction; construction conditions action selection |
| construction | `AIF.Construction.IsEnactmentOf` relates a selected cascade to the policies it generates | `ActiveInferenceProfile.actionEnacts` requires every lower trial to enact the cascade selected in the middle |
| preservation | generic joins expose their counts, temperature, witness and selected inner process | `PreservesAIFWiring` proves that both joins commute with those projections and that enactment keeps the selected cascade |
| bypasses | AIF itself does not name these three operational roles | `AIFLayer.no_task_to_action` rules out a direct task-to-action edge in this profile |
| runtime evidence | AIF record predicates can validate individual and stacked trials | a whole three-layer rational record and certificate remain an explicit boundary; this page does not claim them |
| retrieval, dispatch and handoff | not consequences of AIF | separate War Machine engineering contracts, even when they supply actions or observations to an AIF layer |

The executable inventory is
`DarkTower/WarMachine/ActiveInferenceProfile.lean`.  Its positive example is
the ordered three-layer trace.  Kernel-checked falsifiers reject a missing
construction layer, a task-to-action bypass, swapped roles and an unexplained
fourth layer.  The generic sources it instantiates are
`DarkTower/AIF/SelectThenAct.lean` and `DarkTower/AIF/Construction.lean`.

The preservation theorem is intentionally not an oracle-provenance theorem.
It proves that the adapter adds no extra input to the generic joins and does
not replace their recorded fields.  A function already supplied to the
profile could still have been computed from an undeclared source.  Excluding
that case requires a source-pinned runtime record and certificate; Lean cannot
recover provenance from an extensional function value.

</div>
"""
    head = [
        "# Supplement: the War Machine in Lean, against the requirements R1 to R20\n",
        f"Generated by `scripts/wm_supplement.py` from the requirement checklist (checker run {chk.get('checked-at')}, "
        f"checklist commit `{str(chk.get('checklist-commit'))[:10]}`). Do not edit by hand; edit the checklist "
        "(`holes/labs/wm-contract/wm-r-checklist.edn`) and regenerate.\n",
        "A *click* is one run of the War Machine's loop. Each section below takes one requirement, quotes it, "
        "and gives the Lean statements that have been read against the code a click runs and found to say the "
        "same thing, with the Lean source. Lean that exists for the row but does not match what a click does is "
        "listed by name only, under its reason.\n",
        "## Badges\n", BADGE_KEY + "\n",
        "## Summary\n",
        application_boundary,
        f"| | rows | of |\n|---|---|---|\n| **[Artifact Exists]** | {counts['match']} | {len(rows)} |\n"
        f"| same-value script agrees | {counts['value']} | {len(rows)} |\n| **[Artifact Evaluated]** | 0 | {len(rows)} |\n",
        f"The selection change is merged (futon2 `e8c237186`, 2026-12-07). Since S6 piece 1 (futon2 `d940f8b7c`, "
        "2026-12-09) a click no longer calls the judge, so a row whose only reached functions were the judge's "
        "readings has lost **[Artifact Exists]** until its Lean is read against the want path. "
        f"For {counts['lost']} of the rows that have it, the code runs on every click and its result is recorded, "
        "but the selection does not read that result. Each is to be replaced, one at a time, by a step the "
        "selection reads. They are marked in their sections. No click has run since the merge.\n",
        "## Status by row\n",
        "One line per requirement, for tracking. *Items* counts Lean statements: those carrying **[Artifact Exists]** "
        "/ those read as matching / all named for the row. *Read by the selection* says whether the click's choice "
        "of cascade depends on the code the row's badge rests on.\n",
        "| row | title | Artifact Exists | same-value script | Artifact Evaluated | items | read by the selection |\n|---|---|---|---|---|---|---|\n"
        + "\n".join(f"| {rid} | {t} | {'yes' if m else 'no'} | {'yes' if v else 'no'} | no | {a} / {b} / {c} | "
                    f"{lost} |"
                    for rid, t, m, v, a, b, c, lost in counts["table"]) + "\n",
        "Alternatives that were recorded and not chosen are in `OPTIONS-wm.md`; the gap table is `MAP-wm.md`.\n",
        model_decisions(chk.get("model-decisions")),
    ]
    open(out, "w").write("\n".join(head) + "\n" + "\n".join(sections))
    print(f"wrote {out}: [Artifact Exists] {counts['match']}/{len(rows)}, same-value {counts['value']}/{len(rows)}, "
          f"run but unread {counts['lost']}")


if __name__ == "__main__":
    main()
