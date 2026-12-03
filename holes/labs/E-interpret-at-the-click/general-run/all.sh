#!/usr/bin/env bash
# all.sh WORK — every stage in order; resumable. No War Machine click; reader calls only.
set -u; WORK=$1; HERE=$(cd "$(dirname "$0")" && pwd); cd ~/code/futon2
export WORK LIBRARY_COMMIT="futon3 $(git -C ~/code/futon3 rev-parse --short HEAD)"
export CHUNK=${CHUNK:-8}
export READINGS=${READINGS:-1}
export MANIFEST_DIR=${MANIFEST_DIR:-$HOME/storage/cascade-live/concern-graphs/general-run} PROPOSALS_DIR=${PROPOSALS_DIR:-$HOME/storage/wm-proposals}
PHASE=prompts1 clojure -M "$HERE/general.clj" && python3 "$HERE/run.py" "$WORK" statements && python3 "$HERE/run.py" "$WORK" search \
 && PHASE=prompts2 clojure -M "$HERE/general.clj" && python3 "$HERE/run.py" "$WORK" judgement && PHASE=final clojure -M "$HERE/general.clj"
echo "general run finished: $(ls "$WORK"/*/pin.edn 2>/dev/null | wc -l) pinned"
