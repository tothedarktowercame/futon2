#!/usr/bin/env bash
# Build the public HTML page of the War Machine Lean supplement from the
# generated markdown. Run after scripts/wm_supplement.py. No timer runs this.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$ROOT/holes/labs/wm-contract/SUPPLEMENT-wm.md"
OUT="${1:-/var/www/zone.hyperreal.enterprises/wip/wm-lean-supplement.html}"
CSS="$(mktemp)"
cat > "$CSS" <<'CSSEOF'
<style>
body{max-width:60rem;margin:2rem auto;padding:0 1rem;font-family:Georgia,serif;line-height:1.5;color:#222}
h1,h2,h3{font-family:Helvetica,Arial,sans-serif}
h2{border-top:1px solid #ccc;padding-top:1rem;margin-top:2.5rem}
table{border-collapse:collapse;margin:1rem 0;font-size:.92rem}
th,td{border:1px solid #bbb;padding:.3rem .6rem;text-align:left;vertical-align:top}
th{background:#eee}
pre{background:#f6f6f6;border:1px solid #ddd;padding:.6rem;overflow-x:auto;font-size:.82rem}
code{font-size:.9em}
strong.badge-exists{background:#fcf3cf;border:1px solid #9a7d0a;border-radius:.3rem;padding:0 .3rem;white-space:nowrap}
strong.badge-evaluated{background:#dff0d8;border:1px solid #3c763d;border-radius:.3rem;padding:0 .3rem;white-space:nowrap}
nav#TOC{font-size:.9rem;columns:2}
</style>
CSSEOF
pandoc "$SRC" -s --toc --toc-depth=2 -H "$CSS" \
  --metadata title="The War Machine in Lean, against R1 to R20" \
  --metadata lang=en -t html -o "$OUT.tmp"
sed -i -e 's|<strong>\[Artifact Exists\]</strong>|<strong class="badge-exists">Artifact Exists</strong>|g' \
       -e 's|<strong>\[Artifact Evaluated\]</strong>|<strong class="badge-evaluated">Artifact Evaluated</strong>|g' "$OUT.tmp"
python3 "$ROOT/scripts/wm_supplement_page.py" "$OUT.tmp"
mv "$OUT.tmp" "$OUT"
rm -f "$CSS"
echo "wrote $OUT"
