#!/usr/bin/env python3
"""Write the War Machine map: what is done and what is not, per requirement and per concept.

Reads the checker's output (wm-r-checklist.json) and the concept table
(holes/labs/wm-contract/aif-concepts.json). Writes Markdown to the path given
(default holes/labs/wm-contract/MAP-wm.md). Nothing here is kept by hand except
the three small tables below, which record rulings and titles.
"""
import json, os, sys, collections, datetime

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
CHECK = os.path.expanduser("~/storage/cascade-live/wm-r-checklist.json")
CONCEPTS = os.path.join(ROOT, "holes/labs/wm-contract/aif-concepts.json")

# One-edition titles (R-NUMBERS-one-edition.md).
TITLE = {"R1": "Belief state", "R2": "Observation vector", "R3": "Belief update",
         "R4": "Forward model", "R5": "Expected free energy", "R6": "Policies and their selection",
         "R7": "Precision", "R8": "Free energy and the trace", "R9": "Validation",
         "R10": "Live operation", "R11": "Composition of agents", "R12": "The slower loop",
         "R13": "Temporal depth of policies", "R14": "Precision over policies",
         "R15": "Hierarchy", "R16": "Closed loop", "R17": "Structure learning",
         "R18": "Faithfulness of the quantities", "R19": "Prior preferences",
         "R20": "Interoception", "cascade-scoring": "(cascade scoring, no R-number)",
         "novelty": "(novelty, no R-number)"}
# Joe 2026-12-07, from the harness figure on the about page.
ON_CLICK = {"R1", "R2", "R3", "R4", "R5", "R6", "R7", "R8", "R13", "R14", "R16", "R17", "R19"}
AROUND = {"R20"}
GREY = {"R9", "R10", "R11", "R12", "R15"}
# Same-value checks that exist (scripts/wm_alignment_*.clj).
# R5, R13 and cascade-scoring were removed 2026-12-07 (the script's Lean side was worked by hand for per-step
# kernels WantFreeEnergy.scoreCascadeCoN' cannot take) and restored the same day on WantFreeEnergyIndexed
# (mathlib4 375a2da4d4), whose theorems state every compared value.
# novelty, R8, R14, R15 were removed 2026-12-07 after the audit C-VC-audit.md (no case proved in Lean) and
# restored the same day once DarkTower/WarMachine/ValueCheckInstances.lean was on darktower (94544d32a3).
VALUE_CHECK = {"R2": "the judge's observation envelope only: 10 cases agree with the real observation-envelope, seven through the real observe (wm_alignment_r2_envelope.clj), including the refusal of a non-number, a non-finite number and a number outside [0,1]; observe's projections and the other three observation grains not compared",
               "R20": "45 cases over 12 of 13 tripwires agree on tripped/clear and witness kinds (wm_alignment_r20.clj); T10 and T13's git witnesses not exercised",
               "novelty": "8 inputs agree; each Lean value is a theorem in ValueCheckInstances.lean (wm_alignment_novelty.clj)",
               "R8": "prediction error only: 3 fields agree, each a Lean theorem (wm_alignment_r8.clj); no free-energy scalar is computed",
               "R14": "posterior only: 3 log-ratios agree within 1e-12, each a Lean theorem (wm_alignment_r14.clj); beta does not change the choice",
               "R15": "habit prior only: 3 menus agree within 1e-12, each a Lean theorem with alpha = 1 + count set in its inputs (wm_alignment_r15.clj); nothing else in R15 is reached",
               "R9": "one admission and seventeen refusals of the author/reviewer evidence chain agree with theorems in EngineeringIndependenceChain (wm_alignment_r9.clj); not on a click; hashing, timestamps and anchor validation are observed Booleans in Lean; R9's four validation properties are not stated",
               "R10": "the run-output receipt only: thirteen cases (two grounded outcomes, a non-grounded outcome, nine missing-evidence cases, an absent reviewer note) agree with theorems in EngineeringRunOutputReceipt (wm_alignment_r10.clj); for present receipts the theorems state presence only; no before/after state comparison exists on a click, so R10's liveness condition is not checked",
               "R11": "one accepted hierarchy, nine refusals, four ties, one three-level hierarchy and one mixed selection limit agree with theorems in EngineeringBudgetArbiter (wm_alignment_r11.clj); not on a click; no theorem that the two tie rules agree on every input; id order is an input to the Lean",
               "R12": "structural admission and layer labels only: 9 cases agree, each a Lean decide example or theorem (wm_alignment_r12.clj); no slower-loop inference exists to check",
               "R5": "two accepted candidates (two patterns at horizon 2; one pattern at horizon 1): want term, ambiguity, novelty and whole score agree with theorems in WantFreeEnergyIndexed (wm_alignment_cascade_scoring.clj); three refusals also run: both sides refuse each, with the same reason for the cyclic candidate and different reason names for the missing interpretation and the all-zero want schedule",
               "R13": "same candidate: the sum over steps agrees, step 1 contributes zero by theorem (wm_alignment_cascade_scoring.clj); the multi-step sum is read by the outer selection, and the want choice scores one step",
               "cascade-scoring": "same candidate: whole score log(40/7) - 11/24 agrees with alignmentCandidate_score (wm_alignment_cascade_scoring.clj)",
               "R1": "5 values agree (wm_alignment_r1.clj; not through item-r1)",
               "R4": "transition step: 4 masses agree (wm_alignment_r4.clj; all 4 Lean values are theorems); which observation kernel is read at each step of horizon 2: 4 cases agree (wm_alignment_r4_clocked.clj); contents of the terminal emission not compared here; transition under a declared order: 2 Lean masses agree (wm_alignment_r4_order.clj); the compared kernel is read by the outer selection (which mission), not by the want choice (which cascade)",
               "R6": "posterior only: 4 weights agree within 1e-12 (wm_alignment_r6.clj); that posterior is computed in the judge's recorded reading and no selection reads it; the choice is strict minimum G; policy field: 9 cases agree on the outer checks and row-per-declaration, 7 on the order of reads before the family is built, 13 on the family row's failure order and status, 8 on which policies are kept, 1 whole row, with reads and helpers replaced by fixed results (wm_alignment_r6_field.clj; no real family built)",
               "R3": "judge's belief update: 14 posterior values agree with MachineBeliefUpdate (wm_alignment_r3.clj; all 14 Lean values are theorems); the compared function runs in the judge's recorded reading, and no selection reads it",
               "R7": "3 precisions agree with MachinePrecisionWitness (wm_alignment_r7.clj); the compared function runs in the judge's recorded reading, and no selection reads it; label reader: 13 cases agree on refusal order and per-class exclusion (wm_alignment_r7_reader.clj; descriptor refusals and the invalid-store refusal not run)",
               "R16": "success rate only: 3 trial lists agree exactly with PatternTheta.clickReading (wm_alignment_r16.clj; all 3 Lean values are theorems); ledger file reading not checked",
               "R19": "risk only: 3 values agree with OutcomeRiskKL (wm_alignment_r19.clj; all 3 Lean values are theorems); risk is recorded, the want term is ranked"}


def place(rid):
    if rid in ON_CLICK: return "on the click"
    if rid in AROUND: return "around the click"
    if rid in GREY: return "not on the click (grey in the figure)"
    if rid == "R18": return "about the others"
    return "part of R5 / R17"


def lean_cell(end):
    ps = end["pointers"]
    if not ps: return "none named"
    c = collections.Counter()
    for p in ps:
        r = p.get("reading")
        if p["status"] == "ok" and r == "matches": c["matches"] += 1
        elif r in ("differs",): c["differs"] += 1
        elif r in ("no-counterpart",): c["no counterpart on click"] += 1
        elif r in ("old-path",): c["about the old path"] += 1
        elif p["status"] == "reading-unrecorded": c["not read"] += 1
        else: c[p["status"]] += 1
    return f"{len(ps)}: " + ", ".join(f"{v} {k}" for k, v in c.items())


def clj_cell(end):
    ps = end["pointers"]
    if not ps: return "none named"
    out = []
    for p in ps:
        name = p["name"].split("/")[-1]
        reach = p.get("reach")
        if p["status"] == "missing": out.append(f"`{name}` missing")
        elif reach == "reached": out.append(f"`{name}` reached")
        elif reach == "conditional": out.append(f"`{name}` reached conditionally")
        elif reach == "not-reached": out.append(f"`{name}` not reached")
        else: out.append(f"`{name}` {p['status']}")
    return "; ".join(out)


def simple(end, ok="present"):
    ps = end["pointers"]
    if not ps: return "none"
    good = sum(1 for p in ps if p["status"] == "ok")
    return f"{good} of {len(ps)} current" if good != len(ps) else f"{len(ps)}"


def missing(row, rid):
    e = row["ends"]; m = []
    if not e["catalogue"]["pointers"] and rid.startswith("R"): m.append("requirement paragraph")
    lp = e["lean"]["pointers"]
    if not lp: m.append("Lean statement named")
    elif not any(p["status"] == "ok" and p.get("reading") == "matches" for p in lp):
        m.append("Lean read against the click and matching")
    cp = e["clojure"]["pointers"]
    if not cp: m.append("Clojure named")
    elif not any(p.get("reach") in ("reached",) and p["status"] == "ok" for p in cp):
        if any(p.get("reach") == "conditional" for p in cp): m.append("Clojure reached on every run, not only conditionally")
        elif rid in ON_CLICK or not rid.startswith("R"): m.append("Clojure a click reaches")
        else: m.append("Clojure reached by whatever runs this requirement (not the click)")
    if rid not in VALUE_CHECK: m.append("same-value check")
    m.append("run certificate line")
    if not any(p["status"] == "ok" for p in e["hazel"]["pointers"]): m.append("Hazel room")
    if not any(p["status"] == "ok" for p in e["arxana"]["pointers"]): m.append("Arxana record")
    return ", ".join(m)


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "holes/labs/wm-contract/MAP-wm.md")
    chk = json.load(open(CHECK)); con = json.load(open(CONCEPTS))["concepts"]
    rows = chk["rows"]
    L = []
    w = L.append
    w("# War Machine: the map of what is done")
    w("")
    w(f"Generated by `scripts/wm_map.py` from the checker's output (checked {chk['checked-at']}) and "
      f"`aif-concepts.json`. Do not edit; rerun the script. Written {datetime.datetime.now(datetime.timezone.utc).strftime('%Y-%m-%d %H:%MZ')}.")
    w("")
    w("How to read it. A requirement (R-number) is finished when it has: a requirement paragraph; a Lean statement "
      "read against what a click does and found to match; Clojure that a click reaches; the same values on worked "
      "inputs; a line in the run's certificate; a Hazel room; an Arxana record. A concept is settled when it has one "
      "census entry and every other definition of it in the Lean is proved to agree with that entry.")
    w("")
    # --- summary
    nR = [r for r in rows]
    def has(r, f): return f(r)
    req = sum(1 for r in rows if r["ends"]["catalogue"]["pointers"] and all(p["status"] == "ok" for p in r["ends"]["catalogue"]["pointers"]))
    leanm = sum(1 for r in rows if any(p["status"] == "ok" and p.get("reading") == "matches" for p in r["ends"]["lean"]["pointers"]))
    leanread = sum(1 for r in rows if any(p.get("reading") for p in r["ends"]["lean"]["pointers"]))
    cljr = sum(1 for r in rows if any(p.get("reach") == "reached" for p in r["ends"]["clojure"]["pointers"]))
    cljc = sum(1 for r in rows if any(p.get("reach") == "conditional" for p in r["ends"]["clojure"]["pointers"]))
    hz = sum(1 for r in rows if any(p["status"] == "ok" for p in r["ends"]["hazel"]["pointers"]))
    ax = sum(1 for r in rows if any(p["status"] == "ok" for p in r["ends"]["arxana"]["pointers"]))
    done = sum(1 for r in rows if r["done"])
    dup = [c for c in con if c["other-definitions"] > 0]
    nopt = lambda c: len(c.get("other-definitions-option", [])) + len(c.get("other-definitions-set-aside", []))
    dupdone = [c for c in dup if c["other-definitions-related"] + nopt(c) >= c["other-definitions"]]
    dupproved = [c for c in dup if c["other-definitions-related"] >= c["other-definitions"]]
    settled = [c for c in con if not c["census"].startswith("none")]
    gaps = [
        ("Rows with a current requirement paragraph", req, 20),
        ("Rows whose Lean has been read against the click at all", leanread, len(rows)),
        ("Rows with Lean that matches the click", leanm, len(rows)),
        ("Rows with Clojure a click reaches (conditional counted)", cljr + cljc, len(rows)),
        ("Rows with a same-value check", len(VALUE_CHECK), len(rows)),
        ("Rows with a line in a run certificate", 0, len(rows)),
        ("Rows with a Hazel room", hz, len(rows)),
        ("Rows with a valid Arxana record", ax, len(rows)),
        ("Concepts with one census entry or a stated decision", len(settled), len(con)),
        ("Concepts with duplicates, each other definition proved related or recorded as an option", len(dupdone), len(dup)),
    ]
    total = sum(of - d for _, d, of in gaps)
    w("## Summary: the gap table")
    w("")
    w("| | done | of | left |")
    w("|---|---:|---:|---:|")
    for name, d, of in gaps:
        w(f"| {name} | {d} | {of} | {of - d} |")
    w(f"| **Gaps left** | | | **{total}** |")
    w(f"| Requirement rows complete (all of the above for a row) | {done} | {len(rows)} | {len(rows) - done} |")
    w("")
    # Not in the count above: the table counts a row as matching when ANY one Lean pointer matches. A row is
    # aligned only when none of its pointers disagrees, and the Arxana record builder refuses a row otherwise.
    lp = [p for r in rows for p in r["ends"]["lean"]["pointers"]]
    cp = [p for r in rows for p in r["ends"]["clojure"]["pointers"]]
    nread = lambda v: sum(1 for p in lp if p.get("reading") == v)
    lean_rows_clean = sum(1 for r in rows if r["ends"]["lean"]["pointers"]
                          and all(p.get("reading") == "matches" for p in r["ends"]["lean"]["pointers"]))
    w("### Under the table: pointers that do not match (not in the count above)")
    w("")
    w("The table counts a row as having matching Lean when any one of its Lean statements matches. "
      "The other statements listed against the row are still there:")
    w("")
    w("| | count |")
    w("|---|---:|")
    w(f"| Lean statements that match what a click does | {nread('matches')} |")
    w(f"| Lean statements that differ from what a click does | {nread('differs')} |")
    w(f"| Lean statements with no counterpart on a click | {nread('no-counterpart')} |")
    w(f"| Lean statements about code a click no longer runs | {nread('old-path')} |")
    w(f"| Rows where every Lean statement matches | {lean_rows_clean} of {len(rows)} |")
    w(f"| Clojure functions named by a row that no click reaches | {sum(1 for p in cp if p.get('reach') == 'not-reached')} |")
    w("")
    nm = [p for r in rows for p in r["ends"]["lean"]["pointers"] if p.get("reading") in ("differs", "no-counterpart", "old-path")]
    dc = collections.Counter(p.get("disposition", "none yet") for p in nm)
    DISP = [("superseded-by", "a named statement that matches the click has replaced it; to be marked retired in the Lean"),
            ("dead", "about code no click runs; to be marked retired in the Lean"),
            ("restate", "nearly right; the Lean statement is to be corrected"),
            ("clojure-gap", "the Lean follows the literature and the click does not do it; runner work"),
            ("not-on-click-by-design", "about the scheduler around a click, or a proof-side object"),
            ("option", "one of two alternatives recorded in OPTIONS-wm.md"),
            ("undecided", "read, no disposition reached"),
            ("none yet", "disposition not yet recorded")]
    w("What is to be done with each of the " + str(len(nm)) + " statements that do not match:")
    w("")
    w("| disposition | count | meaning |")
    w("|---|---:|---|")
    for k, meaning in DISP:
        if dc.get(k): w(f"| {k} | {dc[k]} | {meaning} |")
    for k in sorted(set(dc) - {k for k, _ in DISP}): w(f"| {k} | {dc[k]} | |")
    w("")
    w(f"{len(con) - len(dup)} of the {len(con)} concepts have only one definition in the Lean and need no reconciling.")
    w("")
    nopts = sum(nopt(c) for c in con)
    w(f"Of the {len(dup)} concepts with more than one definition, {len(dupproved)} have every other definition related to the census entry by a theorem. "
      f"{len(dupdone) - len(dupproved)} more are counted as settled because their remaining {nopts - sum(nopt(c) for c in dup if c not in dupdone)} definitions are recorded as options in OPTIONS-wm.md, or set aside as not a competing definition ({sum(len(c.get('other-definitions-set-aside', [])) for c in con)}); no theorem relates those. "
      f"{len(dup) - len(dupdone)} still have a definition with neither.")
    w("")
    org = ["|  | done | of | left |", "|---+---+---+---|"]
    org += [f"| {n} | {d} | {of} | {of - d} |" for n, d, of in gaps]
    org += ["|---+---+---+---|", f"| Gaps left | | | {total} |",
            f"| Requirement rows complete | {done} | {len(rows)} | {len(rows) - done} |"]
    open(os.path.join(os.path.dirname(out), "GAPS-wm.org"), "w").write(
        f"#+TITLE: War Machine gap table\n# Generated by scripts/wm_map.py from the checker ({chk['checked-at'][:16]}Z). Rerun; do not edit.\n\n"
        + "\n".join(org) + "\n")
    # --- per requirement
    w("## By requirement")
    w("")
    w("| R | Title | Place | Lean statements | Clojure | Values | Hazel | Arxana | Still missing |")
    w("|---|---|---|---|---|---|---|---|---|")
    for r in rows:
        rid = r["id"]; e = r["ends"]
        w(f"| {rid} | {TITLE.get(rid, r.get('title') or '')} | {place(rid)} | {lean_cell(e['lean'])} | {clj_cell(e['clojure'])} | "
          f"{VALUE_CHECK.get(rid, 'none')} | {simple(e['hazel'])} | {simple(e['arxana'])} | {missing(r, rid)} |")
    w("")
    w("Lettered parts (R6a/b, R8a/b, R9a/b, R12a/b) are in the requirement sentences but are not yet separate rows.")
    w("")
    # --- concepts by requirement
    w("## Concepts under each requirement")
    w("")
    byr = collections.defaultdict(list)
    for c in con:
        for r in c["r"]:
            byr[r].append(c)
    for rid in [f"R{i}" for i in range(1, 21)]:
        cs = byr.get(rid, [])
        w(f"**{rid} {TITLE[rid]}** ({place(rid)}): " + ("; ".join(
            f"{c['concept']} → `{c['census']}`" + (f" [{c['other-definitions-related']}/{c['other-definitions']} other definitions reconciled" + (f", {len(c.get('other-definitions-option', []))} recorded as an option" if c.get('other-definitions-option') else "") + "]" if c["other-definitions"] else "")
            for c in cs) if cs else "no concept of the inventory is assigned here."))
        w("")
    # --- concept table
    w("## By concept")
    w("")
    w("| # | Concept | Census entry (mathlib4 `DarkTower/AIF/`) | File | R | Glossary entry | Other definitions reconciled | In the click's ranking |")
    w("|---|---|---|---|---|---|---|---|")
    for c in con:
        od = c["other-definitions"]
        w(f"| {c['n']} | {c['concept']} | `{c['census']}` | {c['file']} | {' '.join(c['r'])} | {c['glossary']} | "
          f"{'—' if not od else str(c['other-definitions-related']) + ' of ' + str(od) + (('; ' + str(len(c.get('other-definitions-option', []))) + ' recorded as an option') if c.get('other-definitions-option') else '')} | {c['click']} |")
    w("")
    # --- what the click ranks
    w("## What a click's ranking uses today")
    w("")
    w("From the readings PC-N8, PC-N9, PC-N10: a click orders cascades by want term + ambiguity − novelty over a common "
      "horizon, with the co-application transition, starting from a point mass on the empty token state. Risk is "
      "computed and reported, not ranked. The cascade scored is formed from the arrangement's edges, not from fitted squares.")
    w("")
    for label, key in [("Used", "yes"), ("Reported only", "reported"), ("Mismatch known", "passed to")]:
        cs = [c["concept"] for c in con if c["click"].startswith(key)]
        w(f"- {label}: " + ("; ".join(cs) if cs else "none") + ".")
    cs = [c["concept"] for c in con if c["click"] == "no reading"]
    w(f"- Nobody has read the click for: " + "; ".join(cs) + ".")
    w("")
    open(out, "w").write("\n".join(L) + "\n")
    print(out, len(L), "lines")


if __name__ == "__main__":
    main()
