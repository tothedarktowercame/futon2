#!/usr/bin/env python3
"""Draw the active-inference model as a cascade of squares meeting at corners.

  aif_cascade_squares.py [OUT.html]     default: the zone wip page
  aif_cascade_squares.py --check        run the checks, write nothing

Joe, 2026-12-12: "we really need to draw this up in the way that we've been discussing
as a proper design pattern cascade."  One turn of the model; the same drawing serves the
outer loop (select a task) and the inner loop (carry it out), which differ only in where
they look in the pattern library.

Input: holes/labs/wm-contract/aif-harness-wires-2026-10-04.json, the 53 quantity wires of
the harness figure on hyperreal.enterprises/about.html (drawn from p4ng aif-lean-dag.edn).
Everything else is in the three tables below, kept by hand and all claude-15's first
reading, for Joe to correct:
  SPLIT    two boxes of the figure are two squares each
  NEXT     wires that carry something to the next turn (the cascade repeating)
  CORNER   the corner of the receiving square each quantity lands on

A square's corners: IF and HOWEVER are its two inputs, BECAUSE its ground, THEN its blend.
A meeting is the THEN of one square used as a different corner of another.

Checks (the script refuses to write the page if one fails):
  - every wire is either NEXT or has a CORNER entry;
  - the within-turn meetings have no cycle;
  - no CORNER entry names a wire that does not exist.
"""
import collections, html, json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WIRES = os.path.join(ROOT, "holes/labs/wm-contract/aif-harness-wires-2026-10-04.json")
OUT = "/var/www/zone.hyperreal.enterprises/wip/aif-cascade-squares.html"
DUMP = os.path.join(ROOT, "holes/labs/wm-contract/aif-cascade-squares-v1.json")

NAME = {"R1": "Belief state", "R2": "Structured observation", "R3": "Belief update",
        "R3a": "Prediction error", "R4.model": "Forward model: the model",
        "R4.rollout": "Forward model: the rollout", "R5": "Expected free energy G",
        "R6.candidates": "Selection: the candidates", "R6.posterior": "Selection: the posterior",
        "R7": "Channel precision", "R8": "Free energy F", "R13": "Horizon", "R14": "Commitment temperature",
        "R16": "Enactment", "R17": "Structure learning", "R19": "Preferences",
        "SCAN": "Scan observation model", "CTAU-TOKEN": "Token C-tau", "CTAU-CLASS": "Class C-tau"}
FREE = {"R9": "No self-certification", "R10": "Scheduled entrypoint", "R11": "Shared budget",
        "R12": "Two-layer calibration", "R15": "Hierarchy and timescale", "R18": "Faithful quantities",
        "R20": "Tripwires"}


def split(a, b, q):
    """SPLIT: the forward model is a model and a rollout; selection is candidates and a posterior."""
    if a == "R4": a = "R4.model" if q in ("A", "B") else "R4.rollout"
    if b == "R4": b = "R4.model" if q == "rates" else "R4.rollout"
    if a == "R6": a = "R6.posterior" if (q == "Q-π" or b in ("R16", "R17")) else "R6.candidates"
    if b == "R6": b = "R6.candidates" if q == "interp" else "R6.posterior"
    return a, b, q


# NEXT: (from, to, quantity) -> which way round it goes.
NEXT = {("R16", "R1", "u"): "state", ("R16", "R2", "u"): "state", ("R16", "R2", "world"): "state",
        ("R3", "R1", "s-next"): "state",
        ("R17", "R6.posterior", "E"): "learning", ("R17", "SCAN", "a-conc"): "learning",
        ("R7", "R17", "wc"): "learning", ("R7", "R4.model", "rates"): "learning"}

# Where what arrives from the turn before lands.  Same three corners.
NEXT_CORNER = {("R1", "s-next"): "however", ("R1", "u"): "if", ("R2", "world"): "if", ("R2", "u"): "if",
               ("R6.posterior", "E"): "because", ("SCAN", "a-conc"): "because",
               ("R17", "wc"): "if", ("R4.model", "rates"): "however"}
NEXT_WHY = {("R1", "s-next"): "the belief the last turn left, which the new observation is set against",
            ("R6.posterior", "E"): "habit: a standing prior over the options, learned from earlier turns",
            ("R4.model", "rates"): "how often each check has been wrong limits how far the model is trusted"}

# GLOSS: each quantity in plain words, as the software factory has it.  Copied 2026-12-12 from
# TERMS in futon3c/scripts/cascade_live_page.py (the Cascade Live page's own vocabulary).
GLOSS = {"o": "what was observed", "μ": "the current belief", "π": "the chosen policy", "u": "the action taken",
         "world": "the changed world", "ε": "the prediction error", "A": "how states show up as observations",
         "B": "how states change", "C": "what is preferred", "C-τ": "what is preferred, by time",
         "G": "the expected cost of each option", "F-π": "how badly each option fits what was seen",
         "E": "habit: what has been chosen before", "Π": "how much each source is trusted",
         "Q-π": "the weight given to each option", "Q-o-π": "what each option is expected to show",
         "s-next": "the predicted next state", "a-conc": "the running counts of what was seen in each state",
         "interp": "a pattern as it is read: what it needs, forbids and produces",
         "r": "which use of a pattern sits inside which", "rates": "how often each check is wrong, in each direction",
         "ref-label": "the reviewed judgement a check is measured against", "T": "how many steps ahead a policy looks",
         "τ": "how sharply it chooses between options", "U-t": "the things a target's own text names",
         "wc": "the verdict on one piece of work: its failures, or none"}

# WM: what each square is in the War Machine.  The "War Machine:" line of the row's short pattern in
# futon3/library/cascade-live/twenty-by-three.md (claude-27's compressions, 2026-12-04; R1 and R14
# shortened here).  None for a square that file has no row for.
WM = {"R1": "three beliefs: over items of work (where each stands), over patterns (does it hold), over benefits",
      "R2": "the observation vector of a tick", "R3": "the filter step on each recorded event",
      "R3a": None, "R4.model": "the forward model", "R4.rollout": "the forward model",
      "R5": "the score of a cascade as what is wanted less what would be learned",
      "R6.candidates": "the cascades of a click", "R6.posterior": "the cascades of a click",
      "R7": "the per-channel precision", "R8": "free energy per tick", "R13": "the horizon of H tests; policy rollout",
      "R14": "policy precision, updated from outcomes at the task choice",
      "R16": "the commit that closes a row; the trail of marks in the hypergraph (designed)",
      "R17": "model reduction over learned counts", "R19": "the class preference, with class read from the operator's focus",
      "SCAN": None, "CTAU-TOKEN": None, "CTAU-CLASS": None}

# LEVELS: what each square is at the two choices of a click, from claude-11 by five whistles on
# 2026-12-12 (jobs invoke-1797118448542.. onward; claude-11 owns the Lean and ran the campaign).
# Not checked by claude-15 beyond: outer_select.clj requires task-posterior, task-policy-free-energy,
# selection-remaining-g and task-learned-model.  The Lean half of each gap code is claude-11's
# judgement from module names, provisional by its own account.
# square -> {"task": (reading, gap), "want": (reading, gap)};  gap codes in GAP.
GAP = {"M": "met", "D": "built and read; only data from real clicks is missing",
       "R": "computed, but the choice does not read it", "C": "no code on the click path computes it",
       "L": "no Lean statement for the path a click takes", "J": "the Lean describes the removed judge path",
       "?": "not known"}
LEVELS = {
    "R2": {"task": ("outer-observation field facts; per-epoch policy-f/trial-observe", "D"),
           "want": ("the sources of the retained class history (class-history index)", "D")},
    "R1": {"task": ("selection-shared-prediction/prediction-summary: a predicted trajectory; no state posterior carried across clicks", "C"),
           "want": ("token belief and joint-q0 were removed (acb73f61b); only the class-emission state belief is left", "C")},
    "R3a": {"task": ("nothing", "C"),
            "want": ("free-energy/compute-prediction-error and channel-prediction-error exist; nothing calls them", "C")},
    "R3": {"task": ("nothing", "C"),
           "want": ("the token-belief carry was removed (acb73f61b); the Lean states the update for that removed path only", "C")},
    "R7": {"task": ("nothing known", "?"), "want": ("precision (ChannelPrecision.lean); no consumer seen on the reading route", "C")},
    "R8": {"task": ("task-policy-free-energy/trial-free-energy per policy from click 2; at click 1 it is 0.0 for every policy by a ruling (the first observation is common)", "D"),
           "want": ("reading-policy-class-free-energy/evaluate, read by the posterior; the check of F at enactment was lost (7e369adea, 708a2bbc1)", "R")},
    "R4.model": {"task": ("learned A exists only inside task-learned-model/learned-model, which nothing calls", "C"),
                 "want": ("A: class-emission-model, one-hot (learned counts are not passed); B: cascade transitions", "R")},
    "R4.rollout": {"task": ("selection-canonical-g; remaining-g re-evaluated over the steps left", "D"),
                   "want": ("rollout.clj; the cascade lanes were cut on the reading route", "R")},
    "R5": {"task": ("selection-canonical-g, remaining-g at click t", "D"),
           "want": ("cascade-shape-g class G, summed over completion and relevance", "D")},
    "R19": {"task": ("C from the makeup; the learned C is computed only in learned-model, which nothing calls", "C"),
            "want": ("the seeded 55/35/5/5 split into completion and relevance; not learned; no source recorded", "R")},
    "CTAU-CLASS": {"task": ("not asked", "?"), "want": ("the class-preference schedule in class-emission-model: null before the horizon, the seeded entry at step T; G reads it", "R")},
    "CTAU-TOKEN": {"task": ("not asked", "?"), "want": ("progress-preference: the same at every step, standing in for a preference over sets of tokens; on the click path not confirmed", "?")},
    "SCAN": {"task": ("not asked", "?"), "want": ("the learned A for the class channel (a-counts from task-learned-model), not passed to the decision", "R")},
    "R13": {"task": ("max-chain-depth as T", "D"), "want": ("the cascade horizon; the preference schedule over steps 1..T", "M")},
    "R14": {"task": ("policy-precision/initial-beta-state at click 1; fixed point in task-posterior/posterior; carried from the click before", "D"),
            "want": ("the R20 beta posterior (6a36b6006), carried with the decision; its Lean mentions the judge", "J")},
    "R6.candidates": {"task": ("scored benefit entries with a pick, plus stopping; pinned in the trial after click 1", "D"),
                      "want": ("three reading policies (4089b46f3)", "D")},
    "R6.posterior": {"task": ("task-posterior/posterior: sigma(ln E - F - gamma G); argmax over first tasks that can be enacted", "D"),
                     "want": (":cascade-selection-posterior, the same formula; its Lean (WantChoice) still states the strict minimum of G", "L")},
    "R16": {"task": ("task-posterior/action; ties abstain; the result is the task handed to the want step", "D"),
            "want": ("selected-entry then execute; validates only the outer enactment pin", "R")},
    "R17": {"task": ("habit E learned and read (task-learned-model/learned-e); learned A and C have no caller", "R"),
            "want": ("advance-a-trial; token-A model reduction removed (acb73f61b); measured-a-version has no caller", "C")},
}
# What claude-11 would fold together (whistle 1), and timing corrections (whistle 5).
FOLDS = ["The two C-tau squares are one square, C over time, read on two channels.",
         "The scan observation model is part of the A square: the learned A for the class channel, fed by structure learning.",
         "Prediction error is a square of its own: it is the missing input to the belief update."]
TIMING = ["The learning wires (habit E, the counts, and C) go to the next TRIAL, a run of several clicks, not to the next turn; the state wires (action, world, next state) go to the next turn.",
          "One wire is missing from the October figure: policy precision carries from one click to the next within a trial, from the posterior to the next turn's posterior."]
# Where the Lean layer itself has a gap (whistle 4; claude-11's grep of mathlib4/DarkTower).
# LEAN_GAPS (section 5 until 2026-12-13) was merged into wm-defproject.clj :design-questions; the
# defproject is the one authority (Joe 2026-12-13).
ONE_MACHINE = {
    "nearer": "the task-choice family (task-posterior, task-policy-free-energy, task-epoch-choice, task-learned-model, selection-canonical-g, remaining-g): it has per-policy F over observed epochs, learned E, precision carried within a trial, G over the steps left, and Lean for each",
    "hand_it": ["the policy set, with a stopping policy that has a numeric G", "the outcome space and A for each policy",
                "the observations so far, as epochs", "C over time", "E counts keyed by its own policy key",
                "the horizon T and the current epoch t", "a predicate saying which actions can be enacted",
                "the makeup rates at its own level"],
    "fixed_to_task_level": ["the stop action and what stopping means", "the action rule, keyed by task target",
                            "candidates built from benefit entries with a pick", "remaining-g's context, keyed by cascade id",
                            "learned-e, which reads the outer state's trials", "the click-1 rule F = 0.0, an assumption about the task trial",
                            "enactable?, built from the outer field", "the default starting precision, which the makeup does not carry"],
    "lean": "claude-11: Lean can say what 'same machine' means: one definition taking the policy set, F, G, E and gamma as parameters, with WantChoice restated as an instance of it. A statement to write, not a proof to search for.",
}

# CORNER: receiving square -> {quantity: corner}.  if / however / because.
CORNER = {
    "R1": {"o": "if", "A": "because", "B": "because"},
    "R2": {"A": "because", "B": "because"},
    "R3": {"o": "if", "ε": "if", "μ": "however", "Π": "however", "F-π": "however", "A": "because", "B": "because"},
    "R3a": {"o": "if", "μ": "however", "A": "because", "B": "because"},
    "R4.rollout": {"μ": "if", "π": "if", "r": "if", "interp": "if", "T": "because"},
    "R5": {"Q-o-π": "if", "C": "however", "U-t": "however", "C-τ": "however", "A": "because"},
    "R6.candidates": {"interp": "if"},
    "R6.posterior": {"G": "if", "F-π": "however", "τ": "because"},
    "R7": {"o": "if", "ref-label": "if", "ε": "however", "A": "because"},
    "R8": {"o": "if", "π": "if", "A": "because"},
    "R16": {"Q-π": "if", "π": "if"},
    "R17": {"o": "if", "π": "if", "μ": "however"},
    "SCAN": {"o": "if"},
    "CTAU-TOKEN": {"T": "if"}, "CTAU-CLASS": {"T": "if"},
}
# Why, for the corners that are not just "the thing it works on".
WHY = {
    ("R3", "μ"): "the belief already held, which the update must not simply discard",
    ("R3", "Π"): "how far the channel is trusted limits how far to move",
    ("R3", "F-π"): "placed with the limits on the update; not argued",
    ("R3a", "μ"): "an error is what was expected set against what was observed",
    ("R5", "C"): "risk is what is predicted set against what is wanted",
    ("R5", "U-t"): "as C", ("R5", "C-τ"): "as C",
    ("R6.posterior", "F-π"): "what outcomes favour, set against what the scores favour (G)",
    ("R6.posterior", "τ"): "how firmly to commit is a standing setting the comparison rests on",
    ("R7", "ε"): "the errors a channel makes limit the trust it is given",
    ("R17", "μ"): "the structure already believed, set against the counts",
    ("R4.rollout", "T"): "the horizon is a standing setting, not something that arrives",
}


# SITUATION: the tension a square answers when no wire carries it.  Joe, 2026-12-12: "none of
# the variables are simple feed-through wires, they all do something."  Each entry is the
# glossary's own account (p4ng/sec-glossary.tex) of what the quantity is for, shortened; the
# opposing force is a fact of the situation the machine is in, not a quantity another square
# yields.  (glossary entry, the tension in its words)
SITUATION = {
    "R1": ("Belief state", "the whole history cannot be reread every time, so a compact estimate is kept"),
    "R2": ("Observation vector", "'tests failed', 'operator objected' and 'diff got larger' cannot be compared unless normalised into named channels"),
    "R8": ("Variational free energy F", "how badly the current belief explains the current observation; the glossary's formula uses the precision and the error, which the figure does not wire into F"),
    "R6.candidates": ("Policy", "it is tempting to read a composition as one thing after another; a cascade also composes side by side"),
    "R4.rollout": ("Temporal horizon T", "one step ahead is the greedy score; the best first step may be a poor step taken alone"),
    "R16": ("Actuation witness", "a record the model writes about its own construction is not evidence that an act changed something"),
    "R17": ("Bayesian Model Reduction; Policy prior E and habit", "a simpler model may explain the evidence well enough; and repeated selection raises a habit without establishing that the policy is good"),
    "R4.model": ("Observation model A", "the agent needs a theory of its own sensors: what each state would show"),
    "R19": ("Preference distribution C", "with nothing stated as wanted there is nothing for predicted outcomes to be compared against"),
    "R14": ("Policy precision", "confidence in one's own ranking: commit too firmly or keep the field open too long"),
    "R13": ("Temporal horizon T", "how far ahead to look is a choice with a cost"),
}


def load():
    raw = json.load(open(WIRES))
    wires = [split(a, b, q) + (st,) for a, b, q, st in raw]
    return wires


def check(wires):
    errs = []
    keys = {(a, b, q) for a, b, q, _ in wires}
    for k in NEXT:
        if k not in keys: errs.append(f"NEXT names a wire that does not exist: {k}")
    for sq, m in CORNER.items():
        for q in m:
            if not any(b == sq and qq == q and (a, b, qq) not in NEXT for a, b, qq, _ in wires):
                errs.append(f"CORNER names a wire that does not exist: {q} into {sq}")
    within = [(a, b, q, st) for a, b, q, st in wires if (a, b, q) not in NEXT]
    for a, b, q, _ in within:
        if q not in CORNER.get(b, {}): errs.append(f"no corner for {q} from {a} into {b}")
    g = collections.defaultdict(set); indeg = collections.Counter(); nodes = set()
    for a, b, _, _ in within:
        nodes |= {a, b}
        if b not in g[a]: g[a].add(b); indeg[b] += 1
    depth = {n: 0 for n in nodes if indeg[n] == 0}; queue = sorted(depth); seen = []
    while queue:
        n = queue.pop(0); seen.append(n)
        for m in sorted(g[n]):
            depth[m] = max(depth.get(m, 0), depth[n] + 1); indeg[m] -= 1
            if indeg[m] == 0: queue.append(m)
    if len(seen) != len(nodes): errs.append(f"the within-turn meetings have a cycle among {sorted(nodes - set(seen))}")
    return errs, within, depth, seen


def model(wires):
    errs, within, depth, order = check(wires)
    if errs: sys.exit("refusing to draw:\n  " + "\n  ".join(errs))
    sq = {}
    for n in order:
        sq[n] = {"id": n, "name": NAME[n], "depth": depth[n], "if": [], "however": [], "because": [], "then": [], "next_out": [], "next_in": []}
    for a, b, q, st in within:
        c = CORNER[b][q]
        sq[b][c].append({"q": q, "from": a, "lean": st, "why": WHY.get((b, q))})
        if q not in sq[a]["then"]: sq[a]["then"].append(q)
    for (a, b, q), way in NEXT.items():
        sq[a]["next_out"].append({"q": q, "to": b, "way": way})
        sq[b]["next_in"].append({"q": q, "from": a, "way": way, "corner": NEXT_CORNER[(b, q)], "why": NEXT_WHY.get((b, q))})
        if q not in sq[a]["then"]: sq[a]["then"].append(q)
    for s in sq.values():
        s["situation"] = SITUATION.get(s["id"])
        s["shape"] = ("pattern" if s["however"] else "situation" if s["situation"] else "unstated")
        s["starts"] = not (s["if"] or s["however"] or s["because"])
        s["wm"] = WM.get(s["id"])
        s["levels"] = LEVELS.get(s["id"])
    return sq, within, order


# RECORD: what one finished click recorded, by square.  Read 2026-12-13 by claude-15 from
# data/wm-runs/tick-run-record-2026-11-07-ebafc353-4705-4166-bc0a-df99c6f5910d.edn (no failure, ended
# :grounded-progress).  Every value is copied from that record; nothing was read from code, and which
# square a recorded value belongs to is claude-15's first reading.  A November record: none of the
# work of the week of 7 December is in it.
# square -> (status, short line for the drawing, [(level, what, where in the record, value)])
# status: "v" a value is recorded; "u" recorded but empty, unchanged or marked not applicable; "n" nothing found.
RECORD_SRC = "tick-run-record-2026-11-07-ebafc353 (click wm-click-27369492, target T-arxana-direct-reads)"
DSTAT = {"v": ("a value is recorded", "#dff0d8"), "u": ("recorded, but empty, unchanged or marked not applicable", "#fcf3cf"),
         "n": ("nothing found in the record", "#eeeeee")}
RECORD = {
 "R1": ("v", "task: doable 0.99, blocked 0.01 · policy: q0 = nothing done yet, 1.0", [
     ("task", "belief over two states", ":outer/selection :prediction :q", "{:doable 0.9907, :blocked 0.0093}"),
     ("policy", "starting belief", ":decision :selection-certificate :pattern-prediction-input :q0", "{#{} 1}: all mass on 'no pattern done yet'"),
     ("policy", "belief over tokens", ":selection-certificate :retired-diagnostics :token-belief-input", "marked retired")]),
 "R2": ("v", "task: 350 items admitted, 174 excluded · policy: the ticket as read; 20 labels written", [
     ("task", "the field of work", ":outer/selection :field-facts, :outer-field/admitted, :outer-field/excluded", "350 admitted; 174 excluded, each with a reason (976 KB)"),
     ("task", "the world when choosing", ":world-at-selection", "open tasks, enumerated tasks, seat roster, pattern-library digest"),
     ("policy", "the target as read", ":selected-target-reading", "path and hashes of the ticket; reader seat and model; one format correction allowed"),
     ("policy", "observation labels", ":observation-labels", "5118 in total; this run wrote 20, skipped 40, dropped 12")]),
 "R3": ("u", "a state hash and the previous tick's id; no update step recorded", [
     ("policy", "accumulated state", ":decision :accumulation", "status :accumulated, a state hash, previous tick id, one entity"),
     ("both", "a belief before and after an observation", "—", "not found")]),
 "R3a": ("n", "nothing found", [("both", "prediction error", "—", "not found")]),
 "R4.model": ("v", "policy: a named transition kernel and an observation model over 'pattern done' tokens", [
     ("policy", "B", ":pattern-prediction-input :transition-kernel", ":co-application-frontier-theta-v1 (a name, not a table)"),
     ("policy", "A", ":pattern-prediction-input :observation-model", "progress tokens: (target, :pattern-done, (pattern, index))"),
     ("policy", "A as consumed by G", ":decision :g-term-decomposition :policies 0 :terms :A", "status :missing, reason :consumed-value-not-recorded"),
     ("policy", "measured A", ":retired-diagnostics :measured-a", "marked retired"),
     ("task", "A and B", "—", "not found; only the prediction they yield (see the rollout)")]),
 "R4.rollout": ("v", "task: 15 outcome pairs, e.g. unrelated/none 0.74, stop-the-line/none 0.26 · policy: traces to step 10", [
     ("task", "predicted outcome", ":outer/selection :prediction :outcomes", "a distribution over (not-yet-evaluated, stop-the-line, related, unrelated, focused) x (none, one, several); here [:unrelated :none] 0.743, [:stop-the-line :none] 0.257"),
     ("task", "one prediction per candidate", ":outer/selection :cascades [i] :prediction, :classes [i] :prediction", "4 cascades in 3 classes"),
     ("policy", "evaluation along the policy", ":selection-certificate :node-evaluation-traces", "1 trace, horizon 10 (304 KB)")]),
 "R5": ("v", "task: G 2.44 = risk 1.88 + ambiguity 0.56 − novelty 0.005 · policy: g 1.93", [
     ("task", "G and its terms per class", ":outer/selection :classes [i] :G, :terms", "e.g. 2.437 = 1.885 + 0.557 − 0.005; the chosen class 0.895"),
     ("task", "G of every item", ":outer/selection :per-task-rating", "350 rows with G, rank, terms"),
     ("task", "G of stopping", ":outer/selection :abstention", "11.251 = risk 1.251 + 10 nats read from a file"),
     ("policy", "g of the candidate", ":selection-certificate :candidates 0 :g", "1.931; class risk 0.263, ambiguity 0.0"),
     ("policy", "novelty of parameters", ":selection-certificate :parameter-novelty", "expected KL :absent, reason :trajectory-unavailable; mode :record-only"),
     ("policy", "the decomposition as a whole", ":decision :g-term-decomposition :status", ":missing")]),
 "R6.candidates": ("v", "task: 4 cascades in 3 classes, plus stopping · policy: 1 candidate", [
     ("task", "candidate cascades", ":outer/selection :cascades, :cascade-picks, :cascade-scores", "4, each with a pick and its patterns"),
     ("task", "classes compared", ":outer/selection :classes", "3; candidates with the same prediction are one class"),
     ("policy", "candidate policies", ":selection-certificate :candidates, :policies, :q4 :compared", "1, so nothing was compared"),
     ("policy", "what was proposed", ":selection-certificate :proposal-supply", "proposals, declines, files (678 KB)")]),
 "R6.posterior": ("v", "task: least G, 0.90 against stopping 11.25 · policy: a posterior over 1 policy", [
     ("task", "the choice", ":outer/selection :why :decision", "chose T-arxana-direct-reads, G 0.895; margin to stopping 10.355 nats; rule :strict-G-minimum-over-prediction-classes"),
     ("task", "weights over the options", "—", "not found: the rule is least G, no posterior"),
     ("policy", "posterior", ":decision :selection-law :posterior, :softmax-weights", "a map over 1 policy"),
     ("policy", "the chosen policy", ":decision :chosen", "target, policy id, precedence")]),
 "R7": ("u", "label counts and a carried trust of one half each way", [
     ("policy", "trust in the reading", ":selection-certificate :reading-precision-carry :q", "{:pos 0.5 :neg 0.5}"),
     ("both", "precision per channel", "—", "not found")]),
 "R8": ("u", "policy: F computed, 0.135, then marked not applicable", [
     ("policy", "F from the reading's fit", ":candidates 0 :computed-f", "0.135, source :xiang-reading-fit"),
     ("policy", "F as used", ":candidates 0 :f, :f-status", "nil, :not-applicable, reason :certified-zero-history"),
     ("task", "F", "—", "not found")]),
 "R13": ("v", "horizon 10", [
     ("policy", "T", ":pattern-prediction-input :horizon", "10"),
     ("policy", "preference schedule", ":g-term-decomposition :policies 0 :terms :C :schedule", "[1 .. 10], one distribution per step")]),
 "R14": ("u", "beta 1.25 before and after; 16 iterations", [
     ("policy", "precision", ":selection-certificate :precision-row", "prior 1.25, posterior 1.25, 16 iterations, from the run before"),
     ("policy", "valence", ":valence-carry", "q before and after {:pos 0.5 :neg 0.5}; charge 0.0; :gamma-applied false")]),
 "R16": ("v", "a reviewed patch, one commit, outcome grounded-progress, want coverage 1/5", [
     ("policy", "the author's answer", ":answer-delivery", "a reviewed patch (namespace, var, commit); the (pattern, index) pairs answered"),
     ("policy", "what was built", ":run-output :summary", "one sentence; want coverage \"1/5\"; :matches-intent? true"),
     ("policy", "the result", ":terminal-receipt, :grounded-commit", ":grounded-progress, commit sha and repo, reviewer id"),
     ("policy", "who took part", ":participants :roles", "author, reviewer, repair reviewer, issuing caller"),
     ("policy", "time and tokens", ":registered-run/timing, :registered-run/model-usage", "about 25 phases; tokens per job")]),
 "R17": ("u", "wants refused on a census mismatch; patterns empty; habit not reinforced", [
     ("policy", "wants met", ":cascade-feedback :mission-state", "5 selected; reached, progressed, blocked all empty; :refused, :selected-want-census-mismatch"),
     ("policy", "patterns used", ":cascade-feedback :patterns", "selected, applications, reinforcement: all empty"),
     ("policy", "habit", ":habit-reinforcement, :selection-event", ":legacy-habit-store-retired; reinforcement :none, :selection-is-not-outcome"),
     ("policy", "model reduction", ":decision :accumulation-bmr", ":absent, :proposal-family-unavailable"),
     ("task", "learning", ":outer/selection :outer/learning", ":deferred, :run-in-flight")]),
 "R19": ("v", "focused 12/25, related 6/25, unrelated 4/25, stop-the-line 3/25; operator focus APM, patterns", [
     ("policy", "preference over outcome classes", ":selection-certificate :factorized-preference :terminal-distribution", "{:focused 12/25, :related 6/25, :unrelated 4/25, :stop-the-line 3/25}"),
     ("policy", "preference over progress", ":selection-certificate :preference", "a named function, cascade-shape-g/progress-preference; :live-c :observation-only"),
     ("task", "operator focus", ":outer/selection :focus", "#{\"APM\" \"patterns\"}"),
     ("task", "the price of stopping", ":outer/selection :abstention :altitude-source", "10 nats, from resources/wm/outer-abstention-altitude.edn")]),
 "SCAN": ("u", "a scan report file is named; class model present in the candidate", [
     ("policy", "scan report", ":scan-report", "a markdown file, 25 KB, with its hash"),
     ("policy", "class observation model", ":candidates 0 :class-emission :model", "class universe (focused, ...)")]),
 "CTAU-TOKEN": ("v", "a distribution per step, steps 1 to 10", [
     ("policy", "preference by step", ":g-term-decomposition :policies 0 :terms :C", ":form :step-indexed, 10 steps, each a distribution over (count, done?) pairs")]),
 "CTAU-CLASS": ("v", "class risk 0.263, added once", [
     ("policy", "class risk", ":candidates 0 :class-emission", "risk 0.263, ambiguity 0.0, :composition :add-class-risk-and-ambiguity-once")]),
}

# LEAN_*: one step of a trial as the Lean specification states it (mathlib4 c15/aif-turn, DarkTower/AIF
# Turn, Smoothing, TrialLearning, DeepTrial), read 2026-12-13 by claude-15 from the definitions named in
# LEAN_SRC.  Joe, 2026-12-13: "I suspect that the drawing is the one that is incorrect b/c we have been
# quite careful with the formal model."  Which corner a quantity lands on is claude-15's reading.
LEAN_NAME = {"MODEL": "The model", "PREF": "Preferences", "HABIT": "Habit", "TEMP0": "Starting temperature",
             "POLICIES": "The allowable policies", "OBS": "Observation", "BELIEF": "Belief under each policy, and F",
             "G": "Expected free energy G", "POST": "Posterior and temperature, settled together",
             "ACT": "Action", "HAND": "What is handed to the level below", "LEARN": "Learning, at the end of the trial",
             "LINK": "The join between levels", "RATE": "Learning rate"}
LEAN_SRC = {"MODEL": "GenerativeModel.model: A, B, q₀; Concentrations.trial (the novelty weight from counts a); TaskModelContract.LearnedTransitions records the enacted-binding update of B",
            "PREF": "GenerativeModel.C, a preference for each step; Preference.shift",
            "HABIT": "GenerativeModel.E", "TEMP0": "Trial.betaPrior",
            "POLICIES": "Policy U T; Construction.cascadeHabit; TaskModelContract.CandidateRoster fixes a finite, corpus-pinned roster with retrieval and gating receipts",
            "OBS": "the argument o : ℕ → O; KindTables carries masked per-kind vectors; TaskOutcome gives the joint completion/station rule; in DeepTrial, DeepRun.passedState",
            "BELIEF": "Trial.beliefUnder, Trial.freeEnergy; Smoothing: freeEnergy_eq_neg_log_evidence",
            "G": "Trial.expectedFreeEnergy: risk + ambiguity − novelty over the steps left, 0 at the last step",
            "POST": "Trial.policyPosterior, policyPrior, PrecisionSettled; PrecisionExists.exists_yields",
            "ACT": "Trial.actionMass, Selects, Yields",
            "HAND": "DeepTrial: predictedStateAt, predictedOutcomeAt; DeepLink.descend",
            "LEARN": "TrialLearning: Concentrations.learnSoft, softStateEstimate, softTransitionCount; KindsSoftRun.learnStoppedMasked; LearnedTransitions.Valid ties B to the enacted pattern/cascade binding",
            "LINK": "Levels.Join: descend, up, kernel; DeepLink.Link.join; LevelsKinds.FactorLink.join",
            "RATE": "the argument η of Concentrations.learnSoft and KindCounts.learn"}
LEAN_WIRES = [  # (from, to, quantity, corner)
    ("OBS", "BELIEF", "o", "if"), ("MODEL", "BELIEF", "D", "however"), ("MODEL", "BELIEF", "A", "because"),
    ("MODEL", "BELIEF", "B", "because"), ("POLICIES", "BELIEF", "π", "because"),
    ("BELIEF", "G", "s-π", "if"), ("PREF", "G", "C-τ", "however"), ("MODEL", "G", "A", "because"),
    ("MODEL", "G", "B", "because"), ("MODEL", "G", "W", "because"), ("POLICIES", "G", "π", "because"),
    ("G", "POST", "G", "if"), ("BELIEF", "POST", "F-π", "however"), ("HABIT", "POST", "E", "because"),
    ("TEMP0", "POST", "β0", "because"),
    ("POST", "ACT", "Q-π", "if"), ("POLICIES", "ACT", "π", "because"),
    ("POST", "HAND", "Q-π", "if"), ("BELIEF", "HAND", "s-π", "if"), ("MODEL", "HAND", "A", "because"),
    ("MODEL", "HAND", "B", "because"), ("POLICIES", "HAND", "π", "because"),
    ("OBS", "LEARN", "o", "if"), ("BELIEF", "LEARN", "s-smoothed", "if"), ("POST", "LEARN", "Q-final", "if"),
    ("POLICIES", "LEARN", "π", "because"), ("MODEL", "LEARN", "A", "because"), ("MODEL", "LEARN", "B", "because"),
    ("LINK", "HAND", "join-down", "because"), ("LINK", "BELIEF", "join-up", "because"),
    ("LINK", "LEARN", "join-up", "because"), ("RATE", "LEARN", "η", "because")]
# Added 2026-12-13 (DQ3; claude-11 r12 Q6, r20 Q3 H): the join between levels as a source.  It enters what
# is handed down (the descent), perception (what is passed up is read through its kernel) and learning;
# and the learning rate as a source of learning.  What is handed down stays apart from the action: it
# takes the posterior and the beliefs, not the action selected.
# Corrected 2026-12-13 after claude-11's reading (whistle r12): HAND takes B and π as well (the predicted
# next state under each policy's own action, DeepTrial.predictedStateAt); LEARN takes the beliefs
# smoothed over the whole trial and the posterior at the last step, not this step's, and needs A, B and
# the policies.
LEAN_NEXT = {("BELIEF", "BELIEF", "s-π"): "state", ("ACT", "OBS", "u"): "state", ("HAND", "OBS", "O-down"): "layer",
             ("LEARN", "MODEL", "a-conc"): "learning", ("LEARN", "MODEL", "b-conc"): "learning",
             ("LEARN", "MODEL", "d-conc"): "learning", ("LEARN", "PREF", "c-conc"): "learning",
             ("LEARN", "HABIT", "e-conc"): "learning", ("LEARN", "LEARN", "counts"): "learning"}
LEAN_NEXT_CORNER = {("BELIEF", "s-π"): "however", ("OBS", "u"): "if", ("OBS", "O-down"): "because",
                    ("MODEL", "a-conc"): "if", ("MODEL", "b-conc"): "if", ("MODEL", "d-conc"): "if",
                    ("PREF", "c-conc"): "if", ("HABIT", "e-conc"): "if", ("LEARN", "counts"): "however"}
LEAN_NEXT_WHY = {("BELIEF", "s-π"): "the belief the step before left, which the new observation is set against; D at the first step",
                 ("OBS", "O-down"): "between levels, not to this level's next step: what is handed down starts the level below, and that level's estimate of its own first state comes back as this level's next observation",
                 ("LEARN", "counts"): "what was counted before, which what was just seen is added to"}
LEAN_SITUATION = {"OBS": ("Observation", "comes from the world, or is handed up by the level below as its estimate of its own first state"),
                  "POLICIES": ("Allowable policies", "which sequences of actions are considered at all; in the machine, the cascades"),
                  "TEMP0": ("Starting temperature", "how decisive to be before anything is known"),
                  "MODEL": ("The model", "what is assumed about how states change and show"),
                  "PREF": ("Preferences", "what is wanted, step by step"), "HABIT": ("Habit", "what has been done before"),
                  "ACT": ("Action", "one action must be taken though several policies have weight"),
                  "HAND": ("Handing down", "the level below needs a starting point before this level has finished choosing"),
                  "LEARN": ("Learning", "one trial is little evidence against all that was counted before"),
                  "LINK": ("The join between levels", "how this level's outcomes correspond to the states of the level below"),
                  "RATE": ("Learning rate", "how much one trial counts against what was counted before")}
LEAN_GLOSS = {"s-smoothed": "the belief under each policy at every step, revised in the light of the whole trial",
              "Q-final": "the weight given to each policy at the end of the trial", "D": "the belief before anything is seen", "s-π": "the belief under each policy", "W": "what would be learned about the model",
              "β0": "the starting temperature", "O-down": "what the level above expects this level to start from",
              "b-conc": "the running counts of how states changed", "c-conc": "the running counts of what was observed",
              "d-conc": "the running counts of where trials started", "e-conc": "the running counts of what was chosen",
              "counts": "all the running counts",
              "join-down": "from what this level predicts to where the level below starts",
              "join-up": "how what the level below passes up is read as this level's observation",
              "η": "the learning rate"}
# OCT_VS_LEAN: each square of the October figure, and what the Lean has in its place.
OCT_VS_LEAN = [
    ("R1 Belief state, R3 Belief update", "one square", "Belief under each policy, and F. The belief is updated by exact Bayes along each policy's own actions, and carried from step to step. The figure has two squares and carries a single belief."),
    ("R3a Prediction error", "not in the Lean", "The Lean states the exact update, so no error signal is passed between squares. Declared in the Turn header."),
    ("R7 Channel precision", "stated beside the step", "A precision on each kind's likelihood is stated (LikelihoodPrecision), as a way of making the likelihood the model square holds; no trial learns it yet, so it is not a square of one step."),
    ("R8 Free energy F", "moved", "F is yielded together with the belief (it is the surprise of what was seen under each policy) and goes only to the posterior. The figure computes it separately and also feeds it to the belief update."),
    ("R4 Forward model: the model", "same", "The model, which also yields D and the novelty weight W."),
    ("R4 Forward model: the rollout", "inside another square", "The rollout is part of the definition of G; the Lean yields no separate predicted outcome within a level. Across levels it does: what is handed down."),
    ("R5 Expected free energy G", "same, with one more input", "G also takes the novelty weight W; the figure has no wire for it."),
    ("R6 Selection: the candidates", "same", "The allowable policies."),
    ("R6 Selection: the posterior, R14 Commitment temperature", "one square", "The posterior and the temperature are settled together and both are yielded by one square. Only the starting temperature comes from outside. The figure has the temperature as a source in the first round, before G exists."),
    ("R13 Horizon", "a parameter", "The length of the trial is a parameter of the trial and of the policies, not a quantity passed between squares."),
    ("R19 Preferences, Token C-tau, Class C-tau", "one square", "One preference for each step."),
    ("R2 Structured observation", "same, narrower", "The observation. The figure's interp and ref-label belong to the pattern layer, not to the active inference specification."),
    ("Scan observation model", "not separate", "The likelihood is learned through the counts in Learning."),
    ("R16 Enactment", "two squares", "Action, and what is handed to the level below. In the literature's form the level below is started from the predicted outcome, not from the chosen action."),
    ("R17 Structure learning", "same, wider", "Learning yields five sets of counts (likelihood, transitions, preferences, first state, habit), once per trial. Reducing the model is not stated."),
]

E = lambda x: html.escape(str(x))
COL = {"if": "#1a1a1a", "however": "#8a3a2a", "because": "#2a5a8a"}
S, GX, GY = 178, 262, 250


def lean_model():
    """Build the Lean-derived squares with the same machinery, by swapping the tables."""
    g = globals(); keep = {k: g[k] for k in ("NAME", "CORNER", "NEXT", "NEXT_CORNER", "NEXT_WHY", "SITUATION", "WM", "LEVELS", "WHY", "GLOSS")}
    corner = collections.defaultdict(dict)
    for a, b, q, c in LEAN_WIRES: corner[b][q] = c
    g.update(NAME=LEAN_NAME, CORNER=dict(corner), NEXT=LEAN_NEXT, NEXT_CORNER=LEAN_NEXT_CORNER, NEXT_WHY=LEAN_NEXT_WHY,
             SITUATION=LEAN_SITUATION, WM={}, LEVELS={}, WHY={}, GLOSS={**keep["GLOSS"], **LEAN_GLOSS})
    try:
        wires = [(a, b, q, "") for a, b, q, _ in LEAN_WIRES] + [(a, b, q, "") for (a, b, q) in LEAN_NEXT]
        sq, within, order = model(wires)
        fig = draw(sq, within, order)
        rounds = "; ".join(f"round {d+1}: " + ", ".join(sq[n]["name"] for n in order if sq[n]["depth"] == d)
                           for d in range(max(x["depth"] for x in sq.values()) + 1))
        return sq, within, order, fig, rounds
    finally:
        g.update(keep)


def diagram_queue(sq, order):
    """The defproject's :diagram-queue, read with bb, as a table by square.  The defproject is the authority."""
    import subprocess
    dp = os.path.join(ROOT, "holes/labs/wm-contract/wm-defproject.clj")
    d = json.loads(subprocess.run(["bb", os.path.join(ROOT, "scripts/wm_diagram_queue.clj"), dp],
                                  capture_output=True, text=True, check=True).stdout)
    q, cur = d["items"], d["working-on"]
    def row(it):
        cs = it["criteria"]; k = sum(1 for c in cs if c["done"]); n = len(cs)
        left = it.get("leave-declared")
        bg = "#eeeeee" if left else "#dff0d8" if k == n else "#fcf3cf"
        sqs = ", ".join(sq[x]["name"] for x in it.get("squares", []) if x in sq) or "the whole drawing"
        lis = "".join(f'<li style="list-style:none">{"☑" if c["done"] else "☐"} {E(c["c"])}'
                      + (f'<br><span class=why>{E(c["where"])}</span>' if c.get("where") else "") + "</li>" for c in cs)
        mark = " ◀ working on this" if it["id"] == cur else ""
        state = "declared and left" if left else f"{k} of {n}"
        return (f'<tr><th style="background:{bg}" id="{E(it["id"])}">{E(it["id"])}{E(mark)}<br><b>{E(state)}</b><br><span class=why>{E(it["kind"])}</span></th>'
                f'<td>{E(sqs)}</td><td>{E(it["is"])}</td><td><ul style="margin:0;padding-left:.2rem">{lis}</ul></td></tr>')
    live = [it for it in q if not it.get("leave-declared")]
    per = collections.Counter(n for it in live for n in it.get("squares", []) if not all(c["done"] for c in it["criteria"]))
    counts = "; ".join(f'{sq[n]["name"]}: {per[n]}' for n in order if per[n])
    done = sum(1 for it in live for c in it["criteria"] if c["done"]); tot = sum(len(it["criteria"]) for it in live)
    summary = f"{len(live)} items, {done} of {tot} criteria met, {sum(1 for it in live if all(c['done'] for c in it['criteria']))} items closed"
    return ('<table class=rec><tr><th>item</th><th>squares it would change</th><th>what</th><th>criteria</th></tr>'
            + "".join(row(it) for it in q) + "</table>", counts, summary)


def lean_tables(sq, order):
    src = "".join(f'<tr><th>{E(sq[n]["name"])}</th><td><code>{E(LEAN_SRC[n])}</code></td></tr>' for n in order)
    diff = "".join(f'<tr><th>{E(a)}</th><td>{E(b)}</td><td>{E(c)}</td></tr>' for a, b, c in OCT_VS_LEAN)
    return ('<table><tr><th>square</th><th>read from these Lean definitions</th></tr>' + src + '</table>',
            '<table><tr><th>in the October figure</th><th>in the Lean</th><th>the difference</th></tr>' + diff + '</table>')


def layout(sq, within, order):
    """Columns by depth; within a column, order by the average row of what feeds the square."""
    cols = collections.defaultdict(list)
    for n in order: cols[sq[n]["depth"]].append(n)
    preds = collections.defaultdict(set)
    for a, b, _, _ in within: preds[b].add(a)
    row = {}
    for d in sorted(cols):
        ns = cols[d]
        key = lambda n: (sum(row[p] for p in preds[n]) / len(preds[n]) if preds[n] else 99, n)
        ns = sorted(ns, key=key) if d else sorted(ns, key=lambda n: ["R19", "R4.model", "R13", "R14"].index(n) if n in ("R19", "R4.model", "R13", "R14") else 9)
        cols[d] = ns
        for i, n in enumerate(ns): row[n] = i
    pos = {n: (34 + sq[n]["depth"] * GX, 44 + row[n] * GY) for n in order}
    W = 70 + (max(cols) + 1) * GX; H = 60 + max(len(v) for v in cols.values()) * GY
    return pos, W, H


def corner_label(s, k):
    wired = list(dict.fromkeys(w["q"] for w in s[k]))
    prev = ["↻ " + w["q"] for w in s["next_in"] if w["corner"] == k]
    sit = ["+ the situation"] if (k == "however" and s["situation"]) else []
    return ", ".join(wired + prev + sit) or "—"


def draw(sq, within, order, doubled=False, data=False):
    pos, W, H = layout(sq, within, order)
    corner_xy = {"if": (14, 14), "however": (S - 14, S - 14), "because": (14, S - 14)}
    carry_col = {"state": "#6b4c9a", "learning": "#1f7a4d", "layer": "#c56a00"}
    suffix = int(doubled) + int(data)
    markers = "".join(f'<marker id="m{k}{suffix}" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="6" markerHeight="6" orient="auto"><path d="M0,0 L10,5 L0,10 z" fill="{c}"/></marker>' for k, c in COL.items())
    markers += "".join(f'<marker id="mwrap{k}{suffix}" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="6" markerHeight="6" orient="auto"><path d="M0,0 L10,5 L0,10 z" fill="{c}"/></marker>' for k, c in carry_col.items())
    b = ['<defs>' + markers + '</defs>']
    # A carried quantity is not an edge of this acyclic turn.  Two matching
    # dashed stubs show where it leaves this drawing and where the next turn
    # or neighbouring level consumes it, without closing a visual cycle.
    carries = [(a, w["to"], w["q"], w["way"]) for a in order for w in sq[a]["next_out"]]
    out_groups = collections.defaultdict(list)
    for a, bb, q, way in carries: out_groups[(a, way)].append((bb, q))
    out_seen = collections.Counter()
    for (a, way), items in out_groups.items():
        oi = out_seen[a]; out_seen[a] += 1
        ax, ay = pos[a]; col = carry_col[way]
        x1, y1 = ax + S - 14, ay + 14 + oi * 8
        xo, yo = min(W - 8, x1 + 72), y1 - 16
        qs = ", ".join(q for _, q in items); dests = ", ".join(NAME[bb] for bb, _ in items)
        title = f'{qs}: {way} carry from {NAME[a]} to {dests}'
        b.append(f'<path class="e wrap {way}" data-a="{E(a)}" data-b="{E(items[0][0])}" d="M{x1},{y1} C{x1+28},{y1} {xo-24},{yo} {xo},{yo}" fill="none" stroke="{col}" stroke-width="1.7" stroke-dasharray="5,4"><title>{E(title)}</title></path>')
        b.append(f'<circle cx="{xo}" cy="{yo}" r="3" fill="white" stroke="{col}" stroke-width="1.5"><title>{E(title)}; continues at the matching stubs</title></circle>')
        b.append(f'<text x="{xo-4}" y="{yo-6}" font-size="8.5" text-anchor="end" fill="{col}">↻ {E(qs)}</text>')
    in_seen = collections.Counter()
    for a, bb, q, way in carries:
        ii = in_seen[bb]; in_seen[bb] += 1
        bx, by = pos[bb]; c = NEXT_CORNER[(bb, q)]; dx, dy = corner_xy[c]; col = carry_col[way]
        x2, y2 = bx + dx, by + dy + ii * 5
        xi, yi = max(8, x2 - 72), y2 + 16
        title = f'{q} ({GLOSS.get(q, "no gloss")}): {way} carry from {NAME[a]} to {NAME[bb]}'
        b.append(f'<path class="e wrap {way}" data-a="{E(a)}" data-b="{E(bb)}" d="M{xi},{yi} C{xi+24},{yi} {x2-28},{y2} {x2},{y2}" fill="none" stroke="{col}" stroke-width="1.7" stroke-dasharray="5,4" marker-end="url(#mwrap{way}{suffix})"><title>{E(title)}</title></path>')
    for a, bb, q, st in within:
        c = CORNER[bb][q]; ax, ay = pos[a]; bx, by = pos[bb]; dx, dy = corner_xy[c]
        x1, y1, x2, y2 = ax + S - 14, ay + 14, bx + dx, by + dy
        bend = max(40, abs(x2 - x1) * .45)
        b.append(f'<path class="e" data-a="{E(a)}" data-b="{E(bb)}" d="M{x1},{y1} C{x1+bend},{y1} {x2-bend},{y2} {x2},{y2}" fill="none" stroke="{COL[c]}" stroke-width="1.1" opacity=".45" marker-end="url(#m{c}{suffix})"><title>{E(q)} ({E(GLOSS.get(q, "no gloss"))}): THEN of {E(NAME[a])} → {c.upper()} of {E(NAME[bb])}</title></path>')
    for n in order:
        s = sq[n]; x, y = pos[n]
        fill = {"pattern": "#fff8e8", "situation": "#eef6ee", "unstated": "#ffffff"}[s["shape"]]
        g = [f'<g class="sq" data-id="{E(n)}">']
        if data: g = [f'<a href="#rec-{E(n)}"><g class="sq" data-id="{E(n)}">']
        if doubled:
            codes = {v[1] for v in (s["levels"] or {}).values()}
            back = "#dff0d8" if codes and codes <= {"M", "D"} else "#fde8e8" if codes & {"C", "L"} else "#fcf3cf"
            if data: back = DSTAT[RECORD[n][0]][1] if n in RECORD else "#eeeeee"
            g.append(f'<rect x="{x+9}" y="{y+9}" width="{S}" height="{S}" rx="5" fill="{back}" stroke="#777"/>')
        g.append(f'<rect x="{x}" y="{y}" width="{S}" height="{S}" rx="5" fill="{fill}" stroke="#1a1a1a"/>')
        for k, (dx, dy) in corner_xy.items():
            g.append(f'<circle cx="{x+dx}" cy="{y+dy}" r="3.5" fill="#fff" stroke="{COL[k]}"/>')
        g.append(f'<circle cx="{x+S-14}" cy="{y+14}" r="4.5" fill="#fff1d6" stroke="#8a3a2a" stroke-width="1.4"/>')
        g.append(f'<text x="{x+24}" y="{y+18}" font-size="10" fill="{COL["if"]}">IF {E(corner_label(s, "if"))}</text>')
        g.append(f'<text x="{x+S-24}" y="{y+34}" font-size="10.5" text-anchor="end" font-weight="700" fill="#8a3a2a">THEN {E(", ".join(s["then"]) or "—")}</text>')
        g.append(f'<text x="{x+S/2}" y="{y+S/2-6}" font-size="12" text-anchor="middle" font-weight="700">{E(n.split(".")[0])}</text>')
        g.append(f'<text x="{x+S/2}" y="{y+S/2+9}" font-size="10" text-anchor="middle" fill="#333">{E(s["name"].split(": ")[-1])}</text>')
        if n == "R16":
            g.append(f'<rect x="{x+S/2-34}" y="{y+S/2+16}" width="68" height="20" rx="3" fill="none" stroke="#666" stroke-dasharray="3,3"/>')
            g.append(f'<text x="{x+S/2}" y="{y+S/2+30}" font-size="8.5" text-anchor="middle" fill="#666">this drawing again</text>')
        g.append(f'<text x="{x+S-24}" y="{y+S-28}" font-size="10" text-anchor="end" fill="{COL["however"]}">HOWEVER {E(corner_label(s, "however"))}</text>')
        g.append(f'<text x="{x+24}" y="{y+S-10}" font-size="10" fill="{COL["because"]}">BECAUSE {E(corner_label(s, "because"))}</text>')
        below = []
        if s["next_out"]: below.append("↻ to the next turn: " + ", ".join(dict.fromkeys(w["q"] for w in s["next_out"])))
        if data:
            below.append(RECORD[n][1] if n in RECORD else "nothing found")
        elif doubled:
            lv = s["levels"]
            below.append(("in the War Machine: " + s["wm"]) if s["wm"] else "in the War Machine: no reading in the patterns")
            if lv: below.append(f'task choice: {lv["task"][1]} · want choice: {lv["want"][1]}')
        for i, line in enumerate(wrap(below, 44)):
            g.append(f'<text x="{x+S/2}" y="{y+S+22+i*12}" font-size="9.3" text-anchor="middle" fill="#555">{E(line)}</text>')
        g.append('</g></a>' if data else '</g>')
        b.append("".join(g))
    return f'<svg viewBox="0 0 {W} {H}" width="{W}" xmlns="http://www.w3.org/2000/svg" style="font-family:Helvetica,Arial,sans-serif">{"".join(b)}</svg>'


def wrap(lines, width):
    import textwrap
    out = []
    for l in lines: out += textwrap.wrap(l, width)[:3]
    return out


def levels_table(sq, order):
    rows = "".join(
        f'<tr><th>{E(sq[n]["name"])}</th>' + "".join(
            f'<td class="g{E(sq[n]["levels"][k][1].replace("?", "q"))}">{E(sq[n]["levels"][k][0])}<br><b>{E(sq[n]["levels"][k][1])}</b> <span class=why>{E(GAP[sq[n]["levels"][k][1]])}</span></td>'
            for k in ("task", "want")) + "</tr>"
        for n in order if sq[n]["levels"])
    return '<table class=lv><tr><th>square</th><th>at the task choice (outer loop)</th><th>at the want choice (inner loop)</th></tr>' + rows + "</table>"


def record_table(sq, order):
    rows = []
    for n in order:
        st, _, items = RECORD.get(n, ("n", "", [("both", "—", "—", "not found")]))
        for i, (lv, what, where, val) in enumerate(items):
            head = (f'<th rowspan="{len(items)}" id="rec-{E(n)}" style="background:{DSTAT[st][1]}">{E(n.split(".")[0])} {E(sq[n]["name"])}'
                    f'<br><span class=why>{E(DSTAT[st][0])}</span></th>') if i == 0 else ""
            rows.append(f'<tr>{head}<td>{E(lv)}</td><td>{E(what)}</td><td><code>{E(where)}</code></td><td>{E(val)}</td></tr>')
    return ('<table class=rec><tr><th>square</th><th>choice</th><th>what</th><th>where in the record</th><th>value in this record</th></tr>'
            + "".join(rows) + "</table>")


def record_counts(order):
    c = collections.Counter(RECORD.get(n, ("n",))[0] for n in order)
    return ", ".join(f"{c[k]} squares where {DSTAT[k][0]}" for k in "vun")


def level_counts(sq):
    c = {k: collections.Counter(s["levels"][k][1] for s in sq.values() if s["levels"]) for k in ("task", "want")}
    say = lambda k: ", ".join(f"{n} {code} ({GAP[code]})" for code, n in sorted(c[k].items(), key=lambda kv: "MDRCLJ?".index(kv[0])))
    return E(f"Task choice: {say('task')}. Want choice: {say('want')}.")


def double_table(sq, order):
    rows = []
    for n in order:
        s = sq[n]
        def cell(k):
            items = [(w["q"], "from " + NAME[w["from"]]) for w in s[k]]
            items += [(w["q"], "from the turn before") for w in s["next_in"] if w["corner"] == k]
            out = [f'<b>{E(q)}</b> {E(GLOSS.get(q, "(no gloss yet)"))} <span class=why>{E(src)}</span>' for q, src in dict.fromkeys(items)]
            if k == "however" and s["situation"]: out.append(f'<span class=sit>from the situation: {E(s["situation"][1])}</span>')
            return "<br>".join(out) or "—"
        then = "<br>".join(f'<b>{E(q)}</b> {E(GLOSS.get(q, "(no gloss yet)"))}' for q in s["then"]) or "—"
        rows.append(f'<tr><th>{E(s["name"])}<br><span class=why>{E(s["wm"] or "not stated for the War Machine")}</span></th>'
                    f'<td>{cell("if")}</td><td>{cell("however")}</td><td>{cell("because")}</td><td>{then}</td></tr>')
    return ('<table class=dbl><tr><th>square, and what it is in the War Machine</th><th>IF</th><th>HOWEVER</th><th>BECAUSE</th><th>THEN</th></tr>'
            + "".join(rows) + "</table>")


def read_back(sq, order):
    out = []
    for n in order:
        s = sq[n]
        part = lambda k: ", ".join(f'{w["q"]} (from {NAME[w["from"]]})' for w in s[k])
        if s["starts"]:
            line = f'<b>{E(s["name"])}</b> starts the turn: nothing made in this turn reaches it. It yields {E(", ".join(s["then"]))}.'
        else:
            bits = [f'over the ground {E(part("because"))}' if s["because"] else "with no ground wired",
                    f'starting from {E(part("if"))}' if s["if"] else "with nothing wired to start from",
                    f'against {E(part("however"))}' if s["however"] else "with no quantity wired against it"]
            line = f'<b>{E(s["name"])}</b>: {", ".join(bits)}, it yields {E(", ".join(s["then"]) or "nothing a wire carries")}.'
        if s["next_in"]: line += f' From the turn before it receives {E(", ".join(w["q"] + " on its " + w["corner"].upper() for w in s["next_in"]))}.'
        whys = [f'{w["q"]}: {w["why"]}' for k in ("however", "because") for w in s[k] if w["why"]]
        if whys: line += " <span class=why>" + E("; ".join(whys)) + ".</span>"
        if s["situation"]: line += f' <span class=sit>Tension from the situation (glossary, {E(s["situation"][0])}): {E(s["situation"][1])}.</span>'
        out.append(f'<li class="{s["shape"]}">{line}</li>')
    return "<ol>" + "".join(out) + "</ol>"


def page(sq, within, order):
    LEAN = lean_model()
    DQ = diagram_queue(LEAN[0], LEAN[2])
    shapes = collections.Counter(s["shape"] for s in sq.values())
    types = collections.Counter(CORNER[b][q] for a, b, q, _ in within)
    unstated = [s["name"] for s in sq.values() if s["shape"] == "unstated"]
    nowm = [s["name"] for s in sq.values() if not s["wm"]]
    ungloss = sorted({q for a, b, q, _ in within if q not in GLOSS} | {q for (_, _, q) in NEXT if q not in GLOSS})
    key = (f'<p class=k>Solid lines stay inside one pass through the drawing: '
           f'they run from a square\'s THEN to the corner where another square uses the quantity. '
           f'<span style="color:{COL["if"]}">black lands on IF</span> · <span style="color:{COL["however"]}">red on HOWEVER</span> · '
           f'<span style="color:{COL["because"]}">blue lands on BECAUSE</span>. Matching broken stubs show a continuation outside this pass: '
           '<span style="color:#6b4c9a">purple continues at the next step</span> · '
           '<span style="color:#1f7a4d">green continues in the next trial after learning</span> · '
           '<span style="color:#c56a00">orange crosses to the neighbouring level</span>. '
           'Cream: the tension is a quantity another square yields. Green: the tension comes from the situation (some green squares also have one wired). White: none stated yet. '
           'Rest the pointer on a square to pick out its lines, or on a line to see what it carries.</p>')
    return f"""<!doctype html><html lang="en"><head><meta charset="utf-8"><title>Active inference as a cascade of squares</title>
<style>body{{max-width:none;margin:2rem auto;padding:0 .5rem;font-family:Georgia,serif;line-height:1.5;color:#222}}
h1,h2{{font-family:Helvetica,Arial,sans-serif}} h2{{margin-top:2.4rem;border-top:1px solid #ccc;padding-top:1rem}}
.fig{{overflow-x:auto;border:1px solid #ccc;background:#fff;padding:.5rem}} .fig svg{{display:block;width:100%;height:auto;min-width:70rem}}
table{{border-collapse:collapse;font-size:.9rem}}td,th{{border:1px solid #bbb;padding:.3rem .6rem;text-align:left;vertical-align:top}}
table.dbl th:first-child{{width:13rem}} table.rec th:first-child{{width:11rem}} table.rec code{{font-size:.78rem}} svg a{{cursor:pointer}} table.lv td{{width:42%}} td.gM,td.gD{{background:#eef7ea}} td.gR,td.gJ,td.gq{{background:#fdf8e2}} td.gC,td.gL{{background:#fdeeee}} li{{margin:.35rem 0}} .why{{color:#666;font-size:.9em;font-weight:400}} .sit{{color:#2e6b3a;font-size:.95em}}
.k{{font-family:Helvetica,Arial,sans-serif;font-size:.85rem}} svg .e.dim{{opacity:.06}} svg .e.lit{{opacity:1;stroke-width:1.8}}</style></head><body>
<h1>Active inference as a cascade of squares</h1>
<p><b>Regenerated 15 December 2026 from the current Lean-layer map and defproject.</b> Each square is one part of the model with four corners: IF and HOWEVER are its two inputs, BECAUSE is its ground, THEN is what it yields. A corner holds whatever is fitted to it; some of that may come from another square's THEN (a meeting) and some from the situation.</p>
<p>The first drawing is the abstract machine: one turn of active inference, which should match the Lean. The second is the same machine fitted to one situation, building a software factory that runs on active inference. That fitted version is meant as the specification of the War Machine, and it is mostly still to be written: the drawing shows how much is.</p>
<p><b>The machine repeats the same perception, choice, action and learning loop at different scales.</b> The task level chooses work; the level below chooses how to act; enactment changes the world and supplies the next observation. The inner turn is the outer turn's Enactment square opened up. The levels differ in the states, actions, outcomes and pattern library they use, and are joined by the orange continuation.</p>

<h2 id="lean">0. One step of a trial, as the Lean specification states it</h2>
<p><b>Added 13 December and checked again 15 December 2026.</b> Joe: "I suspect that the drawing is the one that is incorrect b/c we have been quite careful with the formal model." This drawing is read from the Lean definitions (table below), not from the October figure. The later record, stopping, roster and rational-check modules certify or constrain these quantities without adding a new within-turn wire; they are named below as the evidence boundary around the drawing. Sections 1 to 6 still follow the October figure, and the table at the end of this section says where it differs. Which corner each quantity lands on is claude-15's reading, for correction.</p>
{key}
<div class=fig>{LEAN[3]}</div>
<table style="margin-top:1rem"><tr><th>squares</th><td>{len(LEAN[0])}</td></tr>
<tr><th>meetings inside the step</th><td>{len(LEAN[1])}</td></tr>
<tr><th>continued outside this pass</th><td>{sum(1 for v in LEAN_NEXT.values() if v == 'state')} purple continuations to the next step of the same trial (the belief under each policy and the action by way of the world); {sum(1 for v in LEAN_NEXT.values() if v == 'learning')} green continuations to the next trial (the learned counts); {sum(1 for v in LEAN_NEXT.values() if v == 'layer')} orange continuation to the neighbouring level (what is handed down)</td></tr>
<tr><th>order of filling</th><td>{E(LEAN[4])}</td></tr>
<tr><th>what settles together</th><td>The posterior and the temperature, inside one square: the Lean defines the turn's result as a temperature at which the precision equation holds and an action selected under the posterior at that temperature, and proves one exists. Nothing else in a step iterates.</td></tr></table>
<h3>Where each square is read from</h3>
{lean_tables(LEAN[0], LEAN[2])[0]}
<h3>The October figure against the Lean</h3>
{lean_tables(LEAN[0], LEAN[2])[1]}
<h3 id="queue">The queue: what is still to change in this drawing</h3>
<p>Read from <code>:diagram-queue</code> in <code>wm-defproject.clj</code>, which is the authority; this table is regenerated from it. An item leaves the queue when it is stated in Lean (a change to the model) or its shape is specified in Lean (data a run must record, so that the run can be certified). No Clojure is written until the queue is worked through. Each item has a list of criteria; a criterion is ticked only when something named meets it, and an item's state is the number ticked of the number listed. Items are worked one at a time. {E(DQ[2])}. Open items per square: {E(DQ[1])}.</p>
{DQ[0]}
<p>The shape of what a run must record of one step, one group of fields per square, is in <code>DarkTower/AIF/StepRecord.lean</code>. The November record (section 2b) is indicative only.</p>
<p>Not in this drawing: several kinds of outcome and several state factors (<code>Modalities</code>, each an index on the quantities here, not a new square); the pattern-and-cascade layer, which says what the allowable policies are.</p>

<h2>1. The abstract machine: one turn</h2>
{key}
<div class=fig>{draw(sq, within, order)}</div>
<table style="margin-top:1rem"><tr><th>squares</th><td>{len(sq)}: {shapes['pattern']} with a tension wired in from another square, {shapes['situation']} whose tension comes from the situation, {shapes['unstated']} with none stated yet ({E('; '.join(unstated))})</td></tr>
<tr><th>meetings inside the turn</th><td>{len(within)}: {types['if']} on an IF, {types['however']} on a HOWEVER, {types['because']} on a BECAUSE</td></tr>
<tr><th>carried to the next turn</th><td>{len(NEXT)}: {sum(1 for v in NEXT.values() if v=='state')} of state, {sum(1 for v in NEXT.values() if v=='learning')} of what was learned</td></tr>
<tr><th>as a formal cascade</th><td>Proved in Lean (<code>DarkTower/AIF/CascadeOfSquaresDrawing.lean</code>, generated from this drawing's data by <code>scripts/aif_cascade_squares_lean.py</code>): the {len(sq)} squares and {len(within)} meetings are a cascade of squares, with no chain of arrows leading back, in one piece, and every corner supplied by a meeting or by the situation. Applying every square as soon as its corners are supplied, all have yielded after {max(s['depth'] for s in sq.values())+1} rounds and not sooner: {E('; '.join(f"round {dd+1}: " + ', '.join(n.split('.')[0] + ' ' + sq[n]['name'].split(': ')[-1] for n in order if sq[n]['depth'] == dd) for dd in range(max(s['depth'] for s in sq.values())+1)))}. The {len(NEXT)} wires to the next turn are the ones that would close a loop; a cascade has none, so whatever must settle together is either inside one square or carried to the next turn.</td></tr>
<tr><th>not in the drawing</th><td>{E(', '.join(f'{k} {v}' for k, v in FREE.items()))}: the source figure gives them no wires</td></tr></table>

<h2>2. The double squares: the machine fitted to building a software factory</h2>
<p>Each square is drawn twice: in front, the abstract square; behind it, the same square fitted to the War Machine. Under each square is its one-line War Machine reading from the short patterns, and its gap code at each of the two choices (section 4 explains the codes and colours the back square). The table under the drawing gives the fitted half corner by corner: each quantity in plain words, and where it comes from.</p>
<div class=fig>{draw(sq, within, order, doubled=True)}</div>
<h2 id="record">2b. The same squares with what one finished click recorded</h2>
<p><b>Added 13 December 2026.</b> The back square is now coloured by what a real run recorded for it, and the line under each square gives the values. <span style="background:#dff0d8">Green</span>: a value is recorded. <span style="background:#fcf3cf">Yellow</span>: recorded, but empty, unchanged or marked not applicable. <span style="background:#eeeeee">Grey</span>: nothing found. Select a square to go to its rows in the table below the drawing.</p>
<p>Read from one record, {E(RECORD_SRC)}: a whole loop with no failure that ended in grounded progress. It is a sketch. The record is from November, so none of the work of the week of 7 December is in it, and where the code has changed since, this shows November. The values are copied from the record; which square each belongs to is claude-15's first reading; which function writes or reads each value is not yet named. "task" is the choice of a task (outer loop); "policy" is the choice of a policy within the task and its carrying out.</p>
<div class=fig>{draw(sq, within, order, doubled=True, data=True)}</div>
<p><b>Counts.</b> {E(record_counts(order))}.</p>
{record_table(sq, order)}
<p>In this run the work made real progress and nothing that should carry that back changed: wants were refused on a census mismatch, the patterns used are empty, valence and precision did not move, and habit was not reinforced (squares R14 and R17).</p>

<h2>3. The double squares, corner by corner</h2>
<p>This table is the beginning of the specification. Quantities are glossed in the Cascade Live page's words. What is missing here is what the specification still owes: {len(nowm)} squares with no War Machine reading ({E('; '.join(nowm))}){", and quantities with no gloss (" + E(", ".join(ungloss)) + ")" if ungloss else ""}. No corner is yet fitted to actual records of a run; the fitted half so far is words, not data.</p>
{double_table(sq, order)}

<h2>4. The two loops today: what each square is at each choice, and what kind of gap it has</h2>
<p>From claude-11, who ran the reconstruction campaign and owns the Lean, in five short exchanges on 12 December. claude-15 checked one thing only (that the task choice's code on main does compute a policy posterior). The Lean half of each code is claude-11's judgement from module names and is provisional. In the second drawing above, the back square is green when both choices are built and read, yellow when something is computed but not read or not known, red when code or Lean is missing.</p>
{levels_table(sq, order)}
<p><b>Counts.</b> {level_counts(sq)}</p>
<p><b>Are the two loops one machine?</b> Not in the code: the task choice and the want choice follow the same formula, σ(ln E − F − γG), in separate code, and nothing makes them one machine looking up different patterns. Nearer to being the single machine: {E(ONE_MACHINE["nearer"])}. The other choice would have to hand it: {E("; ".join(ONE_MACHINE["hand_it"]))}. Fixed to the task level in it today: {E("; ".join(ONE_MACHINE["fixed_to_task_level"]))}.</p>
<p>{E(ONE_MACHINE["lean"])}</p>
<h2>5. Corrections to the drawing from the same exchange</h2>
<ul>{"".join(f"<li>{E(x)}</li>" for x in FOLDS + TIMING)}</ul>
<p>These are not yet applied to the drawings above, which still follow the October figure.</p>

<h2>6. The turn, read back</h2>
<p>Generated from the same data as the drawings, in the order the turn runs.</p>
{read_back(sq, order)}

<h2>What is whose</h2>
<ul><li>The wires and the quantities on them are the harness figure's (hyperreal.enterprises/about.html, drawn 4 October 2026 from the Lean dependency data). It may be out of date.</li>
<li>claude-15's first reading, for correction: which corner each quantity lands on; that the forward model and selection are two squares each; which {len(NEXT)} wires go to the next turn. They are small tables at the top of <code>futon2/scripts/aif_cascade_squares.py</code>.</li>
<li>The tensions from the situation are the paper's glossary, shortened (<code>p4ng/sec-glossary.tex</code>). The War Machine readings are the short patterns' own lines (<code>futon3/library/cascade-live/twenty-by-three.md</code>). The plain-words glosses are the Cascade Live page's.</li></ul>
<script>
document.querySelectorAll('svg').forEach(svg => {{
  const es = svg.querySelectorAll('.e');
  svg.querySelectorAll('.sq').forEach(g => {{
    g.addEventListener('mouseenter', () => es.forEach(e => {{
      const on = e.dataset.a === g.dataset.id || e.dataset.b === g.dataset.id;
      e.classList.toggle('lit', on); e.classList.toggle('dim', !on); }}));
    g.addEventListener('mouseleave', () => es.forEach(e => e.classList.remove('lit', 'dim')));
  }});
}});
</script>
</body></html>"""


def main():
    wires = load()
    sq, within, order = model(wires)
    if "--check" in sys.argv:
        print(f"ok: {len(sq)} squares, {len(within)} meetings inside the turn, {len(NEXT)} to the next turn, no cycle"); return
    out = next((a for a in sys.argv[1:] if not a.startswith("--")), OUT)
    open(out, "w").write(page(sq, within, order))
    L = lean_model()
    json.dump({"order": order, "squares": sq, "lean": {"order": L[2], "squares": L[0]}}, open(DUMP, "w"), ensure_ascii=False, indent=1)
    c = collections.Counter(s["shape"] for s in sq.values())
    print(f"wrote {out}: {len(sq)} squares ({dict(c)}), {len(within)} meetings, {len(NEXT)} to the next turn")


if __name__ == "__main__":
    main()
