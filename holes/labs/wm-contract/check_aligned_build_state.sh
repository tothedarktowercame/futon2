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
snapshot="$hazel_root/demo/wm-aligned-build-witnesses-v1.hz"
expected="$(mktemp)"
trap 'rm -f "$expected"' EXIT

cd "$futon2_root"
bb "$contract_dir/check_aligned_build_manifest.clj" "$manifest"
bb "$contract_dir/check_aligned_build_witnesses.clj" \
  "$manifest" "$witnesses" "$expected"

if [[ "${1:-}" == "--refresh" ]]; then
  cp "$expected" "$snapshot"
elif ! cmp -s "$expected" "$snapshot"; then
  echo "STALE: $snapshot does not match $witnesses" >&2
  echo "Run $0 --refresh, review both repositories, then commit each explicit path." >&2
  diff -u "$snapshot" "$expected" || true
  exit 1
fi

cd "$hazel_root"
./hazel --built analyze "$snapshot"
./hazel --built run "$snapshot"
