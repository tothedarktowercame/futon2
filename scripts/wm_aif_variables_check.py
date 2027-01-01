#!/usr/bin/env python3
"""Check the supplement against Git objects, without loading Lean or Clojure."""

import argparse
from collections import Counter
from copy import deepcopy
from functools import lru_cache
import json
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "holes/wm-aif-variables.json"
REPOS = {"futon2": ROOT, "mathlib4": ROOT.parent / "mathlib4",
         "futon2a": ROOT.parent / "futon2a"}
STATUS = {
    "a0": {"implemented", "partial", "absent"},
    "a1": {"implemented", "designed", "absent"},
    **dict.fromkeys(("L1", "L2", "L3"),
                    {"engine", "specialised", "fixed", "zero", "learned", "absent"}),
}
IDENT = r"[\w'₀-₉α-ωΑ-Ω][\w'₀-₉α-ωΑ-Ω.]*"
DECL = re.compile(
    r"^(?:(?:@\[[^]]+\]|private|protected|noncomputable|partial|local|scoped|"
    r"unsafe|public|mutual)\s+)*(def|theorem|lemma|structure|abbrev|instance|inductive)"
    rf"\s+({IDENT})(?=\s|[:({{\[]|$)"
)
CLJ = re.compile(r"^[ \t]*\(def(?:n-?|multi|macro)\s+"
                 r"(?:\^(?:\{[^}]*\}|[^\s{}]+)\s+)*([^\s()\[\]{}]+)", re.M)


@lru_cache(maxsize=None)
def pinned(repo, commit, file):
    """Read the actual pinned blob, including when a checkout has moved."""
    proc = subprocess.run(["git", "show", f"{commit}:{file}"], cwd=REPOS[repo],
                          capture_output=True, text=True)
    if proc.returncode:
        raise ValueError(f"{repo} {commit}:{file} unavailable")
    return proc.stdout


def lean_code(text):
    """Mask nested block comments, line comments and strings, preserving layout."""
    result = list(text)
    depth = 0
    quoted = False
    i = 0
    while i < len(text):
        pair = text[i:i + 2]
        if not depth and not quoted and pair == "--":
            end = text.find("\n", i)
            end = len(text) if end < 0 else end
            result[i:end] = " " * (end - i)
            i = end
        elif not quoted and (pair == "/-" or (depth and pair == "-/")):
            depth += 1 if pair == "/-" else -1
            result[i:i + 2] = "  "
            i += 2
        elif quoted and text[i] == "\\":
            result[i:i + 2] = "  "
            i += 2
        else:
            if not depth and text[i] == '"':
                quoted = not quoted
                result[i] = " "
            elif (quoted or depth) and text[i] != "\n":
                result[i] = " "
            i += 1
    return "".join(result)


@lru_cache(maxsize=None)
def declarations(commit, file):
    """Index names relative to the file namespace, retaining nested qualifiers."""
    names = {}
    scopes = []
    owner = None
    for line in lean_code(pinned("mathlib4", commit, file)).splitlines():
        stripped = line.strip()
        if not stripped:
            continue
        if stripped.startswith(("namespace ", "section ")):
            scopes.append(stripped.split()[1] if stripped.startswith("namespace ") else "")
            owner = None
        elif stripped in ("section", "noncomputable section"):
            scopes.append("")
        elif stripped == "end" or stripped.startswith("end "):
            if scopes:
                scopes.pop()
            owner = None
        elif match := DECL.match(stripped):
            kind, name = match.groups()
            prefix = ".".join(s for s in scopes if s)
            qualified = ".".join(filter(None, (prefix, name)))
            names[qualified] = kind
            owner = (qualified, kind, len(line) - len(line.lstrip())) if kind in (
                "structure", "inductive") else None
        elif owner:
            prefix, kind, indent = owner
            if len(line) - len(line.lstrip()) <= indent:
                owner = None
                continue
            pattern = rf"^({IDENT})\s*:" if kind == "structure" else rf"^\|\s*({IDENT})\b"
            if field := re.match(pattern, stripped):
                names[f"{prefix}.{field[1]}"] = "field"
    return names


def lookup(names, decl):
    # A qualified name must match whole components, never a substring.
    return {kind for name, kind in names.items()
            if name == decl or name.endswith("." + decl)}


@lru_cache(maxsize=None)
def functions(commit, file):
    text = pinned("futon2", commit, file)
    # A multiline docstring or a commented example is not a definition.
    tokens = re.compile(r'\\.|"(?:\\.|[^"\\])*"|;[^\n]*', re.S)
    code = tokens.sub(lambda m: re.sub(r"[^\n]", " ", m[0]), text)
    return {(m[1], text.count("\n", 0, m.start()) + 1) for m in CLJ.finditer(code)}


def validate(data):
    errors = []
    counts = {scope: Counter() for scope in STATUS}
    keys = {source["key"] for source in data["sources"]}
    pins = data["pins"]
    seen = set()
    for var in data["variables"]:
        ident = var["id"]
        if ident in seen:
            errors.append(f"{ident} duplicate variable")
        seen.add(ident)
        layers = var.get("layers")
        if not isinstance(layers, dict):
            layers = {}
        groups = {"a0": var.get("a0"), "a1": var.get("a1"),
                  **{scope: layers.get(scope) for scope in ("L1", "L2", "L3")}}
        refs = list(var.get("lean", []))
        for scope, allowed in STATUS.items():
            group = groups.get(scope)
            if not isinstance(group, dict):
                errors.append(f"{ident} missing {scope}")
                continue
            status = group.get("status")
            if not isinstance(status, str) or status not in allowed:
                errors.append(f"{ident} {scope} unknown status {status!r}")
            else:
                counts[scope][status] += 1
            refs.extend(group.get("lean", []))
        for item in var.get("literature", []):
            if not isinstance(item.get("source"), str) or item.get("source") not in keys:
                errors.append(f"{ident} unknown source {item.get('source')!r}")
        theorems = set()
        for ref in refs:
            file, decl = ref["file"], ref["decl"]
            try:
                kinds = lookup(declarations(pins["mathlib4"], file), decl)
                if not kinds:
                    errors.append(f"{ident} {file} missing declaration {decl}")
                if kinds & {"theorem", "lemma"}:
                    theorems.add(decl)
            except ValueError as exc:
                errors.append(f"{ident} {exc}")
        a0 = groups.get("a0")
        if not isinstance(a0, dict):
            continue
        for ref in a0.get("clojure", []):
            file, fn, line = ref["file"], ref["fn"], ref["line"]
            try:
                if ref["repo"] != "futon2" or (fn, line) not in functions(pins["futon2"], file):
                    errors.append(f"{ident} {file}:{line} missing function {fn}")
            except ValueError as exc:
                errors.append(f"{ident} {exc}")
        if a0.get("lean_link") not in ("theorem", "side-by-side", "none"):
            errors.append(f"{ident} unknown Lean link {a0.get('lean_link')!r}")
        if a0.get("lean_link") == "theorem":
            note = a0.get("lean_link_note", "")
            if not any(re.search(rf"(?<![\w.]){re.escape(name)}(?![\w'])", note)
                       for name in theorems):
                errors.append(f"{ident} theorem link names no verified theorem")
    return errors, counts


def self_test(data):
    for case, message in (("declaration", "missing declaration"),
                          ("layer", "missing L2"), ("status", "unknown status")):
        bad = deepcopy(data)
        entry = bad["variables"][0]
        if case == "declaration":
            entry["lean"][0]["decl"] += "Misspelled"
        elif case == "layer":
            del entry["layers"]["L2"]
        else:
            entry["a0"]["status"] = "unknown"
        errors, _ = validate(bad)
        if len(errors) != 1 or message not in errors[0]:
            print(f"self-test failed: {case} {errors}", file=sys.stderr)
            return False
        print(f"self-test caught {case}: {errors[0]}")
    return True


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    try:
        data = json.loads(DATA.read_text(encoding="utf-8"))
        errors, counts = validate(data)
        for var in data["variables"]:
            if isinstance(var.get("a0"), dict) and var["a0"].get("ants_source") == "pre-update":
                print(f"warning: {var['id']} ant evidence is pre-update", file=sys.stderr)
        for error in errors:
            print(error, file=sys.stderr)
        print(f"{len(data['variables'])} variables, {len(errors)} failures")
        for scope, allowed in STATUS.items():
            print(scope, " ".join(f"{word}={counts[scope][word]}" for word in sorted(allowed)))
        if errors or (args.self_test and not self_test(data)):
            return 1
        return 0
    except (OSError, ValueError, KeyError, TypeError) as exc:
        print(f"invalid data: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
