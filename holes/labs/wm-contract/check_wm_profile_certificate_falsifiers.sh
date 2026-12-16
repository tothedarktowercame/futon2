#!/usr/bin/env bash
set -euo pipefail

repo_root=$(cd "$(dirname "$0")/../../.." && pwd)
lean_root=${WM_LEAN_ROOT:-/home/joe/worktrees/mathlib4-c15-turn}
scratch=$(mktemp -d /tmp/wm-profile-certificate.XXXXXX)
trap 'rm -rf "$scratch"' EXIT

cd "$repo_root"
clojure -Sdeps '{:paths ["src" "test" "resources"]}' -M -e '
  (require (quote futon2.aif.wm-profile-certificate-test)
           (quote futon2.aif.wm-profile-certificate))
  (print (futon2.aif.wm-profile-certificate/render
          "run-1" "click-1"
          futon2.aif.wm-profile-certificate-test/carrier))' >"$scratch/good.lean"

sed 's/\[.taskSelection, .cascadeConstruction, .actionSelection\] := by decide/[.taskSelection, .actionSelection, .cascadeConstruction] := by decide/' \
  "$scratch/good.lean" >"$scratch/bad-layer.lean"
sed 's/def planningTaskId : String := "T-1"/def planningTaskId : String := "T-other"/' \
  "$scratch/good.lean" >"$scratch/bad-task.lean"
sed 's/def actionCascadeId : String := "cascade-1"/def actionCascadeId : String := "cascade-other"/' \
  "$scratch/good.lean" >"$scratch/bad-cascade.lean"
sed 's/def selectedPolicy : String := "square-a"/def selectedPolicy : String := "outside"/' \
  "$scratch/good.lean" >"$scratch/bad-policy.lean"

cd "$lean_root"
nice lake env lean "$scratch/good.lean" >/dev/null
for bad in "$scratch"/bad-*.lean; do
  if nice lake env lean "$bad" >/dev/null 2>&1; then
    echo "unexpected pass: $bad" >&2
    exit 1
  fi
done

echo "PASS: good certificate accepted; four coupling falsifiers rejected"
