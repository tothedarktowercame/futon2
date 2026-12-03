#!/usr/bin/env bash
# tests.sh WORK — test step over a finished general run; resumable. Reader calls only, no click.
set -u; WORK=$1; HERE=$(cd "$(dirname "$0")" && pwd); cd ~/code/futon2
export WORK MANIFEST_DIR=${MANIFEST_DIR:-$HOME/storage/cascade-live/concern-graphs/general-run}
PHASE=prompts3 clojure -M "$HERE/tests.clj" && python3 "$HERE/run.py" "$WORK" tests && PHASE=final3 clojure -M "$HERE/tests.clj"
