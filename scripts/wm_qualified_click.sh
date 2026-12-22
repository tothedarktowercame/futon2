#!/usr/bin/env bash
# Instrumented entrypoint for an operator-authorized real War Machine click.
# It deliberately delegates machine execution to wm_click.sh; the added
# boundary is compilation history + machine artifacts + certificate checks.
# GUI capture is optional supporting evidence and never an admission gate.
set -euo pipefail

ROOT="${F2:-/home/joe/code/futon2}"
LEAN_ROOT="${WM_LEAN_ROOT:-/home/joe/code/mathlib4}"
HAZEL_ROOT="${WM_HAZEL_ROOT:-/home/joe/hazel}"
# The WM's Hazel rooms live in futon2 (Joe, 2026-12-22); the Hazel checkout is the engine only.
HAZEL_ROOMS_DIR="holes/types/wm"
EVIDENCE_LEDGER="${WM_EVIDENCE_LEDGER:-/home/joe/storage/wm-evidence-ledger}"
MODE="${1:---preflight}"
shift || true

emacs_eval() {
  emacsclient --eval "$1" 2>/dev/null
}

authority_revision() {
  local label="$1" repo="$2" dirty
  git -C "$repo" rev-parse --git-dir >/dev/null
  dirty=$(git -C "$repo" status --porcelain --untracked-files=no)
  if [[ -n "$dirty" ]]; then
    echo "BLOCKED $label authority has tracked changes not covered by HEAD" >&2
    return 4
  fi
  git -C "$repo" rev-parse HEAD
}

# The rooms are pinned by the futon2 revision that holds them; only their own
# directory must be clean (other futon2 lanes may be mid-edit elsewhere).
rooms_revision() {
  local dirty
  test -d "$ROOT/$HAZEL_ROOMS_DIR"
  dirty=$(git -C "$ROOT" status --porcelain --untracked-files=all -- "$HAZEL_ROOMS_DIR")
  if [[ -n "$dirty" ]]; then
    echo "BLOCKED Hazel rooms ($HAZEL_ROOMS_DIR) have changes not covered by HEAD" >&2
    return 4
  fi
  git -C "$ROOT" rev-parse HEAD
}

refresh_giraffe_pin() {
  curl -fsS -X POST -m 30 \
    http://127.0.0.1:7070/api/alpha/wm/giraffe-pin/refresh
}

write_live_preview() {
  local output="$1"
  curl -fsS -m 120 \
    http://127.0.0.1:7070/api/alpha/wm/author-reach-preview > "$output"
  python3 - "$output" <<'PY'
import json, sys
with open(sys.argv[1], encoding="utf-8") as fh:
    receipt = json.load(fh)
if receipt.get("status") != "ready":
    print(json.dumps(receipt, indent=2), file=sys.stderr)
    raise SystemExit(4)
PY
}

case "$MODE" in
  --preflight)
    echo "WM qualified-click preflight (fires nothing)"
    test -x "$ROOT/scripts/wm_click.sh"
    test -r "$ROOT/emacs/wm-qualified-click.el"
    test -r "$ROOT/scripts/wm_operational_certificate.clj"
    test -r "$ROOT/scripts/wm_qualified_finalize.clj"
    git -C "$EVIDENCE_LEDGER" rev-parse --git-dir >/dev/null
    test -w "$EVIDENCE_LEDGER"
    authority_revision "Lean" "$LEAN_ROOT" >/dev/null
    authority_revision "Hazel engine" "$HAZEL_ROOT" >/dev/null
    rooms_revision >/dev/null
    echo "PASS canonical launcher, finalizer, and evidence ledger present"

    history=$(emacs_eval '(and (bound-and-true-p compilation-history-mode) compilation-history-db-file (file-writable-p compilation-history-db-file))')
    if [[ "$history" != "t" ]]; then
      echo "BLOCKED compilation-history is not enabled with a writable database" >&2
      exit 4
    fi
    echo "PASS compilation-history enabled and writable"

    (cd "$ROOT" && clojure -M -m wm-runtime-preflight)
    echo "PASS live makeup/state agree and self-heal is disabled"

    refresh_giraffe_pin >/dev/null
    preview_file=$(mktemp)
    if ! write_live_preview "$preview_file"; then
      echo "BLOCKED current production replay does not reach outer-target selection" >&2
      echo "If the receipt says preclick/focus-absent, trigger the canonical Circus/Monkey operator-focus reader, then rerun preflight; the preview itself never acquires focus." >&2
      rm -f "$preview_file"
      exit 4
    fi
    rm -f "$preview_file"
    echo "PASS inert production replay reaches outer-target selection"

    android=$(emacs_eval '(and (seq-find (lambda (f) (eq (window-system f) (quote android))) (frame-list)) t)')
    if [[ "$android" = "t" ]]; then
      echo "OPTIONAL Android frame available for Dramaturge capture"
    else
      echo "OPTIONAL no Android frame in this daemon; machine evidence remains sufficient"
    fi

    (cd "$LEAN_ROOT" && nice lake build DarkTower.AIF.OperationalEvidence)
    (cd "$ROOT" && clojure -M:test \
      -n futon2.aif.kinds.lower-test \
      -n futon2.aif.kinds.qualification-evidence-test \
      -n futon2.aif.kinds.operational-certificate-test \
      -n futon2.aif.kinds.qualified-finalize-test)
    echo "READY one click may be authorized through M-x wm-qualified-click"
    ;;
  --run)
    if [[ "${WM_CLICK_AUTHORIZED:-}" != "1" ]]; then
      echo "BLOCKED WM_CLICK_AUTHORIZED=1 is required; use M-x wm-qualified-click" >&2
      exit 4
    fi
    : "${WM_EVIDENCE_DIR:?WM_EVIDENCE_DIR is required; use M-x wm-qualified-click}"
    : "${WM_AUTHORIZATION_REF:?WM_AUTHORIZATION_REF is required; use M-x wm-qualified-click}"
    : "${WM_ISSUING_CALLER:?WM_ISSUING_CALLER is required; authority identity has no default}"
    WM_ALIGNED_LEAN_REVISION=$(authority_revision "Lean" "$LEAN_ROOT")
    WM_ALIGNED_HAZEL_ENGINE_REVISION=$(authority_revision "Hazel engine" "$HAZEL_ROOT")
    WM_ALIGNED_HAZEL_ROOMS_REVISION=$(rooms_revision)
    export WM_ALIGNED_LEAN_REVISION WM_ALIGNED_HAZEL_ENGINE_REVISION WM_ALIGNED_HAZEL_ROOMS_REVISION
    (cd "$ROOT" && clojure -M -m wm-runtime-preflight)
    mkdir -p "$WM_EVIDENCE_DIR"
    WM_AUTHOR_REACH_PREVIEW="$WM_EVIDENCE_DIR/author-reach-preview.json"
    export WM_AUTHOR_REACH_PREVIEW
    refresh_giraffe_pin > "$WM_EVIDENCE_DIR/giraffe-pin-refresh.json"
    write_live_preview "$WM_AUTHOR_REACH_PREVIEW"
    curl -fsS -m 20 http://127.0.0.1:7070/api/alpha/agents > "$WM_EVIDENCE_DIR/roster.json"
    git -C "$ROOT" rev-parse HEAD > "$WM_EVIDENCE_DIR/source-head.txt"
    set +e
    "$ROOT/scripts/wm_click.sh" --run --issuing-caller "$WM_ISSUING_CALLER" "$@" \
      2>&1 | tee "$WM_EVIDENCE_DIR/transcript.log"
    click_status=${PIPESTATUS[0]}
    set -e
    printf '%s\n' "$click_status" > "$WM_EVIDENCE_DIR/click-exit-code.txt"
    exit "$click_status"
    ;;
  *)
    echo "usage: $0 --preflight | --run [wm_click options]" >&2
    exit 2
    ;;
esac
