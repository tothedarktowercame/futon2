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

# Whether a click reaches each function a matching Lean statement was read against: (today, after the
# selection change PC-R2' on branch claude32/pc-r2-runner). From claude-32's static call graph of
# 2026-12-07 (clj-kondo over src + scripts, from full-loop-runtime/run-opportunity!, with defmethod bodies,
# production-default ports and requiring-resolve edges). A static graph counts a branch never taken as
# reached. Keyed by the function's name; a function not listed here is shown as "not checked".
REACH = {
    "futon3c.cascade.live-r1/item-r1": (True, True),
    # after the cut the envelope is still built, but from no observation: nothing on the want path
    # computes the fourteen channels (claude-32, checked by claude-27 2026-12-07)
    "futon2.aif.observation/observation-envelope": (True, False),
    "futon2.report.war-machine/apply-arena-belief-events": (True, False),
    "futon2.aif.observation-model/class-of-state": (True, True),
    "futon2.aif.observation-model/query": (True, True),
    "futon2.aif.cascade-model-manifest/co-apply-kernel": (True, True),
    "futon2.aif.cascade-shape-g/class-emission-model": (True, True),
    "futon2.aif.cascade-coapply-g/compare-at-horizon": (True, True),
    "futon2.aif.cascade-selection/selection-posterior": (True, True),
    "futon2.aif.cascade-shape-g/arranged->candidate": (True, False),
    "futon2.aif.wm.family-selection/families-for-field": (True, False),
    "futon2.aif.target-policy-family/policy-family": (True, False),
    "futon2.aif.precision/update-precision-state": (True, False),
    "futon2.aif.observation-label-reader/read-rates-inputs": (True, False),
    "futon2.aif.free-energy/channel-prediction-error": (True, False),
    "futon2.aif.free-energy/compute-prediction-error": (True, False),
    "futon2.aif.r9-checker/check-independence": (False, False),
    "futon2.aif.wm.run-output/receipt": (True, True),
    "futon2.aif.hierarchical-budget/arbitrate": (False, False),
    "futon2.aif.calibration-cycle/check-apparatus": (True, False),
    "futon2.aif.calibration-cycle/apparatus-return": (True, False),
    "futon2.aif.policy/select-action-cascades": (True, True),
    "futon2.aif.cascade-prior/habit-masses": (True, True),
    "futon2.aif.learning-trial-ledger/pattern-theta": (True, False),
    "futon2.aif.cascade-model-manifest/outcome-risk": (True, True),
    "futon2.aif.tripwire/evaluate-wire": (True, True),
    "futon2.aif.tripwire/observe!": (True, True),
    "futon2.aif.cascade-coapply-g/beta-novelty": (True, True),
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
    now, after = all(r[0] for r in parts), all(r[1] for r in parts)
    if now and after: return True, "a click reaches it"
    if now and not after: return True, "a click reaches it today; the pending selection change removes the caller"
    return False, "no click reaches it"


def row_section(row, counts):
    rid = row["id"]; out = []
    lp = row["ends"]["lean"]["pointers"]
    matches = [p for p in lp if p.get("status") == "ok" and p.get("reading") == "matches"]
    reached = [p for p in matches if reach_of(p.get("reading-against"))[0]]
    lost = [p for p in reached if "removes the caller" in reach_of(p.get("reading-against"))[1]]
    b_match = bool(reached)
    b_value = b_match and rid in wm_map.VALUE_CHECK
    badges = []
    if b_match: badges.append("**[Artifact Exists]**")
    counts["match"] += b_match; counts["value"] += b_value
    all_lost = bool(reached) and len(lost) == len(reached)
    counts["lost"] += all_lost
    counts["table"].append((rid, wm_map.TITLE.get(rid, row.get("title") or ""), b_match, b_value, len(reached), len(matches), len(lp), all_lost))
    title = wm_map.TITLE.get(rid, row.get("title") or "")
    out.append(f"## {rid}. {title}\n")
    out.append(f"Badges: {' '.join(badges) if badges else 'none'}. Place: {wm_map.place(rid)}.\n")
    if reached and len(lost) == len(reached):
        out.append("*Every function this row's matching Lean was read against loses its caller in the pending "
                   "selection change as it stands. The merge is held until the branch keeps this code running on a click; "
                   "each step is then replaced by one the selection reads, and removed only after that.*\n")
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
        f"| | rows | of |\n|---|---|---|\n| **[Artifact Exists]** | {counts['match']} | {len(rows)} |\n"
        f"| same-value script agrees | {counts['value']} | {len(rows)} |\n| **[Artifact Evaluated]** | 0 | {len(rows)} |\n",
        f"{counts['lost']} of the rows with **[Artifact Exists]** would lose it if the pending selection change merged as it stands "
        "(it removes the judge, which is what called their code). The merge is held until the branch keeps "
        "those steps running on a click; each is then replaced one at a time. They are marked in their sections.\n",
        "## Status by row\n",
        "One line per requirement, for tracking. *Items* counts Lean statements: those carrying **[Artifact Exists]** "
        "/ those read as matching / all named for the row. *After the merge* says whether the row keeps "
        "**[Artifact Exists]** once the pending selection change is merged.\n",
        "| row | title | Artifact Exists | same-value script | Artifact Evaluated | items | after the merge |\n|---|---|---|---|---|---|---|\n"
        + "\n".join(f"| {rid} | {t} | {'yes' if m else 'no'} | {'yes' if v else 'no'} | no | {a} / {b} / {c} | "
                    f"{'at risk; merge held' if lost else ('keeps' if m else 'none to keep')} |"
                    for rid, t, m, v, a, b, c, lost in counts["table"]) + "\n",
        "Alternatives that were recorded and not chosen are in `OPTIONS-wm.md`; the gap table is `MAP-wm.md`.\n",
    ]
    open(out, "w").write("\n".join(head) + "\n" + "\n".join(sections))
    print(f"wrote {out}: [Artifact Exists] {counts['match']}/{len(rows)}, same-value {counts['value']}/{len(rows)}, "
          f"lapse at the cut {counts['lost']}")


if __name__ == "__main__":
    main()
