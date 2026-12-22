#!/usr/bin/env bash
# One gate for the aligned-build ledger, Hazel snapshots, and Hazel/Lean
# crosswalk. Once its room inputs are pinned, it emits a canonical holder
# observation after all checks, including failed checks. Cascade Live consumes
# the receipt; this script does not write its registry.
set -uo pipefail

contract_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
futon2_root="$(cd "$contract_dir/../../.." && pwd)"
hazel_root="${WM_HAZEL_ROOT:-/home/joe/hazel}"
lean_root="${WM_LEAN_ROOT:-/home/joe/code/mathlib4}"
manifest="$contract_dir/aligned-build-manifest-v1.edn"
witnesses="$contract_dir/aligned-build-witness-map-v1.edn"
crosswalk="$contract_dir/hazel-lean-crosswalk-v2.edn"
rooms_dir="$futon2_root/holes/types/wm"
manifest_snapshot="$rooms_dir/wm-aligned-build-current-v1.hz"
witness_snapshot="$rooms_dir/wm-aligned-build-witnesses-v1.hz"
wiring_snapshot="$rooms_dir/wm-aif-wiring-preservation-v1.hz"
receipts_dir="$contract_dir/receipts"
refresh="false"

if [[ "${1:-}" == "--refresh" ]]; then
  refresh="true"
elif [[ -n "${1:-}" ]]; then
  echo "usage: $0 [--refresh]" >&2
  exit 64
fi

for room in "$manifest_snapshot" "$witness_snapshot" "$wiring_snapshot"; do
  if [[ ! -f "$room" || ! -r "$room" ]]; then
    printf 'Missing or unreadable WM room: %s\n' "$room" >&2
    exit 1
  fi
done

work_dir="$(mktemp -d)" || exit 1
trap 'rm -rf "$work_dir"' EXIT
expected_manifest="$work_dir/expected-manifest.hz"
expected_witness="$work_dir/expected-witness.hz"
results_file="$work_dir/results.edn"
: > "$results_file"

sha256_file() {
  sha256sum "$1" | cut -d' ' -f1
}

record_check() {
  local checker_id="$1"
  shift
  local output="$work_dir/${checker_id}.log"
  "$@" >"$output" 2>&1
  local rc=$?
  local status="fail"
  if [[ "$rc" -eq 0 ]]; then status="pass"; fi
  local result_id="sha256:$(sha256_file "$output")"
  printf '  {:checker/id :%s :status :%s :exit %d :result/id "%s"}\n' \
    "$checker_id" "$status" "$rc" "$result_id" >> "$results_file"
  return 0
}

snapshots_fresh() {
  cmp -s "$expected_manifest" "$manifest_snapshot" &&
    cmp -s "$expected_witness" "$witness_snapshot"
}

three_layer_denominator_present() {
  rg -q ':model/concrete-three-layer-profile' "$manifest"
}

read_crosswalk_pin() {
  bb -e '(require (quote [clojure.edn :as edn]))
         (let [[path authority] *command-line-args*
               crosswalk (edn/read-string (slurp path))
               revision (get-in crosswalk [(keyword authority) :revision])]
           (when-not (and (= :wm/hazel-lean-crosswalk-v2 (:schema/id crosswalk))
                          (string? revision) (re-matches #"[0-9a-f]{40}" revision))
             (throw (ex-info "Missing or malformed crosswalk v2 pin" {:authority authority})))
           (println revision))' "$crosswalk" "$1"
}

hazel_engine_at_pin() {
  printf 'Hazel engine pin: %s; observed HEAD: %s\n' \
    "${hazel_revision:-missing}" "${hazel_observed_head:-unavailable}"
  [[ -n "$hazel_revision" && "$hazel_revision" == "$hazel_observed_head" ]]
}

cd "$futon2_root"
record_check aligned-manifest bb "$contract_dir/check_aligned_build_manifest.clj" \
  "$manifest" "$expected_manifest"
record_check aligned-witnesses bb "$contract_dir/check_aligned_build_witnesses.clj" \
  "$manifest" "$witnesses" "$expected_witness"

if [[ "$refresh" == "true" && -s "$expected_manifest" && -s "$expected_witness" ]]; then
  install -m 0664 "$expected_manifest" "$manifest_snapshot" || exit 1
  install -m 0664 "$expected_witness" "$witness_snapshot" || exit 1
fi

# Never pair a room hash with a revision that does not contain those bytes.
futon2_revision="$(git -C "$futon2_root" rev-parse HEAD)" || exit 1
for room in "$manifest_snapshot" "$witness_snapshot" "$wiring_snapshot"; do
  if ! git -C "$futon2_root" show "$futon2_revision:${room#"$futon2_root/"}" | cmp -s - "$room"; then
    printf 'WM room is not pinned at futon2 %s: %s; commit refreshed rooms before issuing a receipt\n' \
      "$futon2_revision" "$room" >&2
    exit 1
  fi
done

hazel_revision="$(read_crosswalk_pin hazel-engine)" || hazel_revision=""
hazel_observed_head="$(git -C "$hazel_root" rev-parse HEAD)" || hazel_observed_head=""
record_check hazel-engine-at-pin hazel_engine_at_pin
record_check aligned-snapshots-fresh snapshots_fresh
record_check hazel-manifest-analyze "$hazel_root/hazel" --built analyze "$manifest_snapshot"
record_check hazel-manifest-run "$hazel_root/hazel" --built run "$manifest_snapshot"
record_check hazel-witness-analyze "$hazel_root/hazel" --built analyze "$witness_snapshot"
record_check hazel-witness-run "$hazel_root/hazel" --built run "$witness_snapshot"
record_check hazel-lean-crosswalk bb "$contract_dir/check_hazel_lean_alignment.clj" "$crosswalk"
record_check concrete-three-layer-denominator three_layer_denominator_present

standing="conformant"
residuals='[]'
if rg -q ':status :(fail|error)' "$results_file"; then
  standing="nonconformant"
fi
if ! three_layer_denominator_present; then
  residuals='[:wm-residual/missing-concrete-three-layer-denominator]'
fi

observed_at="${WM_HOLDER_OBSERVED_AT:-$(date -u +%Y-%m-%dT%H:%M:%SZ)}"
predecessor_revision="${WM_HOLDER_PREDECESSOR_REVISION:-2026-12-16/afe550a0}"
predecessor_node="${WM_HOLDER_PREDECESSOR_NODE:-room/wm-hazel-alignment}"
successor_node="${WM_HOLDER_SUCCESSOR_NODE:-room/wm-hazel-realignment}"
stamp="$(printf '%s' "$observed_at" | tr -d ':-' | sed 's/T/-/; s/Z$//')"
receipt="${WM_HOLDER_RECEIPT_PATH:-$receipts_dir/wm-hazel-holder-observation-$stamp.edn}"
receipt_tmp="$receipt.tmp.$$"
lean_revision="$(read_crosswalk_pin lean)" || exit 1
lean_observed_head="$(git -C "$lean_root" rev-parse HEAD)" || exit 1
profile_sha256="$(git -C "$lean_root" show "$lean_revision:DarkTower/WarMachine/ActiveInferenceProfile.lean" | sha256sum | cut -d' ' -f1)" || exit 1
mkdir -p "$receipts_dir" || exit 1

{
  printf '{:schema/id :wm/hazel-holder-observation-v1\n'
  printf ' :holder/id :wm/hazel-alignment\n'
  printf ' :subject/id :hall/war-machine\n'
  printf ' :predecessor/revision "%s"\n' "$predecessor_revision"
  printf ' :predecessor/node :%s\n' "$predecessor_node"
  printf ' :successor/node :%s\n' "$successor_node"
  printf ' :observed-at "%s"\n' "$observed_at"
  printf ' :standing :%s\n' "$standing"
  printf ' :claim/scope "Directional Hazel-to-Lean alignment and aligned-build accounting for the pinned War Machine sources; not semantic equivalence, runtime reachability closure, or live-run certification."\n'
  printf ' :authorities {:lean {:revision "%s" :observed-head "%s" :profile-sha256 "%s"}\n' \
    "$lean_revision" "$lean_observed_head" "$profile_sha256"
  printf '               :hazel {:revision "%s" :observed-head "%s"}\n' \
    "$hazel_revision" "$hazel_observed_head"
  printf '               :hazel-rooms {:revision "%s" :wiring-room-sha256 "%s"}\n' \
    "$futon2_revision" "$(sha256_file "$wiring_snapshot")"
  printf '               :futon2 {:revision "%s"}}\n' "$futon2_revision"
  printf ' :inputs {:manifest {:path "%s" :sha256 "%s"}\n' "$manifest" "$(sha256_file "$manifest")"
  printf '          :witness-map {:path "%s" :sha256 "%s"}\n' "$witnesses" "$(sha256_file "$witnesses")"
  printf '          :crosswalk {:path "%s" :sha256 "%s"}\n' "$crosswalk" "$(sha256_file "$crosswalk")"
  printf '          :manifest-room {:path "%s" :sha256 "%s"}\n' "$manifest_snapshot" "$(sha256_file "$manifest_snapshot")"
  printf '          :witness-room {:path "%s" :sha256 "%s"}}\n' "$witness_snapshot" "$(sha256_file "$witness_snapshot")"
  printf ' :checker/results [\n'
  cat "$results_file"
  printf ' ]\n'
  printf ' :result/id :wm-result/hazel-alignment-%s\n' "$stamp"
  printf ' :residual/ids %s\n' "$residuals"
  printf ' :receipt/digest-contract {:algorithm :sha256 :scope :exact-file-bytes :value-in :sidecar}\n'
  printf ' :receipt/digest-sidecar "%s.sha256"}\n' "$receipt"
} > "$receipt_tmp"

mv "$receipt_tmp" "$receipt"
receipt_digest="$(sha256_file "$receipt")"
printf '%s  %s\n' "$receipt_digest" "$receipt" > "$receipt.sha256.tmp.$$"
mv "$receipt.sha256.tmp.$$" "$receipt.sha256"

printf 'WM_HAZEL_HOLDER_RECEIPT=%s\n' "$receipt"
printf 'WM_HAZEL_HOLDER_RECEIPT_SHA256=%s\n' "$receipt_digest"
printf 'WM_HAZEL_HOLDER_STANDING=%s\n' "$standing"

if [[ "$standing" != "conformant" ]]; then
  exit 1
fi
