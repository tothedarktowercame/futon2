#!/usr/bin/env bash
# Instrumented entrypoint for an operator-authorized real War Machine click.
# It deliberately delegates machine execution to wm_click.sh; the added
# boundary is compilation history + Android-frame capture + certificate checks.
set -euo pipefail

ROOT="${F2:-/home/joe/code/futon2}"
LEAN_ROOT="${WM_LEAN_ROOT:-/home/joe/worktrees/mathlib4-c15-turn}"
MODE="${1:---preflight}"
shift || true

emacs_eval() {
  emacsclient --eval "$1" 2>/dev/null
}

case "$MODE" in
  --preflight)
    echo "WM qualified-click preflight (fires nothing)"
    "$ROOT/scripts/wm_click.sh"
    test -x "$ROOT/scripts/wm_click.sh"
    test -r "$ROOT/emacs/wm-qualified-click.el"
    test -r "$ROOT/scripts/wm_operational_certificate.clj"
    echo "PASS canonical launcher and certificate generator present"

    history=$(emacs_eval '(and (bound-and-true-p compilation-history-mode) compilation-history-db-file (file-writable-p compilation-history-db-file))')
    if [[ "$history" != "t" ]]; then
      echo "BLOCKED compilation-history is not enabled with a writable database" >&2
      exit 4
    fi
    echo "PASS compilation-history enabled and writable"

    android=$(emacs_eval '(and (seq-find (lambda (f) (eq (window-system f) (quote android))) (frame-list)) t)')
    if [[ "$android" != "t" ]]; then
      echo "BLOCKED no Android graphical Emacs frame is attached; Dramaturge cannot produce PNG evidence" >&2
      exit 4
    fi
    echo "PASS Android frame available for Dramaturge capture"

    (cd "$LEAN_ROOT" && nice lake build DarkTower.AIF.OperationalEvidence)
    (cd "$ROOT" && clojure -M:test \
      -n futon2.aif.kinds.lower-test \
      -n futon2.aif.kinds.qualification-evidence-test \
      -n futon2.aif.kinds.operational-certificate-test)
    echo "READY one click may be authorized through M-x wm-qualified-click"
    ;;
  --run)
    if [[ "${WM_CLICK_AUTHORIZED:-}" != "1" ]]; then
      echo "BLOCKED WM_CLICK_AUTHORIZED=1 is required; use M-x wm-qualified-click" >&2
      exit 4
    fi
    exec "$ROOT/scripts/wm_click.sh" --run --issuing-caller codex-repl:codex-23 "$@"
    ;;
  *)
    echo "usage: $0 --preflight | --run [wm_click options]" >&2
    exit 2
    ;;
esac
