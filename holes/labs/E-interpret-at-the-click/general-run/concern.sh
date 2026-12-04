#!/usr/bin/env bash
# concern.sh WORK — prompt, read, and pin one concern per sampled mission.
set -eu
WORK=$1
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(git -C "$HERE" rev-parse --show-toplevel)
cd "$ROOT"
export WORK
export CONCERN_DIR=${CONCERN_DIR:-$HOME/storage/cascade-live/concern-graphs/general-run-concern}
PHASE=prompts-concern clojure -M "$HERE/general.clj"
python3 "$HERE/run.py" "$WORK" concern
PHASE=concern-final clojure -M "$HERE/general.clj"
echo "concern run finished: $(find "$WORK" -mindepth 2 -maxdepth 2 -name concern-pin.edn | wc -l) pinned"
