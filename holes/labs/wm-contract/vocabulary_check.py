#!/usr/bin/env python3
"""Count retired War Machine vocabulary in the files that state what the machine is now.

Vocabulary settled with Joe on 2026-12-27 (E-wm-lifecycle-breadcrumbs.md, "Vocabulary settled
with Joe"): "want" is retired (breadcrumbs replace wants; preference means C only); "residual"
is not used (the general thing is a hole); nothing states completion criteria in advance.
"fuel" and "resolver" are counted separately and do not fail the check: fuel is not a token
balance but keeps other meanings, and who decides that a hole goes to the operator was not
settled that day.

Scope is the aligned route only: the lifecycle Lean, the lifecycle adapters, the build ledger,
the lock note and the paper's two planning files. Dated design notes and the old runner are
history and are not counted. Exit status is 1 while any retired term remains, so this can gate.

Run: python3 holes/labs/wm-contract/vocabulary_check.py [--files]
"""
import glob, os, re, sys

HOME = os.path.expanduser("~")
SCOPE = {
    "Lean lifecycle": glob.glob(f"{HOME}/code/mathlib4/DarkTower/WarMachine/Lifecycle*.lean"),
    "Clojure adapters": glob.glob(f"{HOME}/code/futon2/src/futon2/aif/wm/lifecycle_*.clj"),
    "build ledger": [f"{HOME}/code/futon2/holes/excursions/WM-build-ledger.md"],
    "lock note": [f"{HOME}/code/futon2/holes/labs/wm-contract/LOCK-A0-A3.md"],
    "paper plan": [f"{HOME}/code/p4ng/plop-2026-budget.md", f"{HOME}/code/p4ng/plop-2026-runnable.md"],
}
RETIRED = {
    "want": r"\bwants?\b|\bWant[A-Z]\w*|want-unknown|wantUnknown",
    "residual": r"residual",
    "completion stated in advance": r"completion[ -]?(criteri\w+|definition|predicate)|completionDefinition",
}
# Counted but not failing. "fuel" keeps two meanings (the engine's numeric recursion limit, and the
# bound on the cascade search), so each remaining use needs reading, not deleting; the token
# balance is the meaning that is gone. "resolver" waits on Joe.
PENDING = {"fuel": r"fuel", "resolver": r"resolver"}


def count(paths, pattern):
    rx, hits, files = re.compile(pattern, re.I), 0, []
    for p in sorted(paths):
        try:
            n = len(rx.findall(open(p, encoding="utf-8", errors="replace").read()))
        except OSError:
            continue
        if n:
            hits += n
            files.append((n, p))
    return hits, files


def main():
    show = "--files" in sys.argv
    total = 0
    names = list(RETIRED) + [k + " (to read)" for k in PENDING]
    print(f"{'scope':18}" + "".join(f"{n:>30}" for n in names))
    for scope, paths in SCOPE.items():
        row, detail = [], []
        for term, pat in list(RETIRED.items()) + list(PENDING.items()):
            hits, files = count(paths, pat)
            row.append(f"{hits} in {len(files)}")
            if term in RETIRED:
                total += hits
            detail += [(term, n, p) for n, p in files]
        print(f"{scope:18}" + "".join(f"{c:>30}" for c in row))
        if show:
            for term, n, p in sorted(detail, key=lambda d: (-d[1], d[2])):
                print(f"    {term:28} {n:5}  {p.replace(HOME, '~')}")
    print(f"retired terms remaining in scope: {total}")
    return 1 if total else 0


if __name__ == "__main__":
    sys.exit(main())
