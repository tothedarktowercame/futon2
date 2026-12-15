#!/usr/bin/env bash
# One gate for the aligned-build ledger and its generated Hazel snapshot.
# Use --refresh after an intentional witness-map change; ordinary check mode
# refuses when the committed Hazel room is stale.
set -euo pipefail

contract_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
futon2_root="$(cd "$contract_dir/../../.." && pwd)"
hazel_root="${WM_HAZEL_ROOT:-/home/joe/hazel}"
manifest="$contract_dir/aligned-build-manifest-v1.edn"
witnesses="$contract_dir/aligned-build-witness-map-v1.edn"
manifest_snapshot="$hazel_root/demo/wm-aligned-build-current-v1.hz"
witness_snapshot="$hazel_root/demo/wm-aligned-build-witnesses-v1.hz"
expected_manifest="$(mktemp)"
expected_witness="$(mktemp)"
trap 'rm -f "$expected_manifest" "$expected_witness"' EXIT

cd "$futon2_root"
bb "$contract_dir/check_aligned_build_manifest.clj" "$manifest" "$expected_manifest"
bb "$contract_dir/check_aligned_build_witnesses.clj" \
  "$manifest" "$witnesses" "$expected_witness"

if [[ "${1:-}" == "--refresh" ]]; then
  cp "$expected_manifest" "$manifest_snapshot"
  cp "$expected_witness" "$witness_snapshot"
else
  stale=0
  if ! cmp -s "$expected_manifest" "$manifest_snapshot"; then
    echo "STALE: $manifest_snapshot does not match $manifest" >&2
    diff -u "$manifest_snapshot" "$expected_manifest" || true
    stale=1
  fi
  if ! cmp -s "$expected_witness" "$witness_snapshot"; then
    echo "STALE: $witness_snapshot does not match $witnesses" >&2
    diff -u "$witness_snapshot" "$expected_witness" || true
    stale=1
  fi
  if [[ "$stale" -ne 0 ]]; then
    echo "Run $0 --refresh, review both repositories, then commit each explicit path." >&2
    exit 1
  fi
fi

cd "$hazel_root"
for snapshot in "$manifest_snapshot" "$witness_snapshot"; do
  ./hazel --built analyze "$snapshot"
  ./hazel --built run "$snapshot"
done
