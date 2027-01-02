#!/usr/bin/env bash
# Build the public HTML page of the War Machine Lean supplement from the
# generated markdown. Run after scripts/wm_supplement.py. No timer runs this.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$ROOT/holes/labs/wm-contract/SUPPLEMENT-wm.md"
OUT="${1:-/var/www/zone.hyperreal.enterprises/wip/wm-lean-supplement.html}"
LEAN_REPO="${WM_LEAN_REPO:-/home/joe/code/mathlib4}"
LEAN_SHA="$(git -C "$LEAN_REPO" rev-parse HEAD)"
SNAPSHOT_DATE="${WM_SUPPLEMENT_DATE:-$(date -u +%F)}"
SNAPSHOT="${OUT%.html}-v${SNAPSHOT_DATE}-${LEAN_SHA:0:10}.html"
mkdir -p "$(dirname "$OUT")"
CSS="$(mktemp)"
cat > "$CSS" <<'CSSEOF'
<style>
body{max-width:60rem;margin:2rem auto;padding:0 1rem;font-family:Georgia,serif;line-height:1.5;color:#222}
.wm-application-boundary{border:3px solid #6b3fa0;border-left-width:1rem;background:#f7f1ff;padding:1rem 1.25rem;margin:1.25rem 0 2rem}
.wm-application-boundary>p:first-child{font-size:1.12rem}
h1,h2,h3{font-family:Helvetica,Arial,sans-serif}
.source-gap{color:#7d2525}
#layered-adoption td code{overflow-wrap:anywhere}
h2{border-top:1px solid #ccc;padding-top:1rem;margin-top:2.5rem}
table{border-collapse:collapse;margin:1rem 0;font-size:.92rem}
th,td{border:1px solid #bbb;padding:.3rem .6rem;text-align:left;vertical-align:top}
th{background:#eee}
pre{background:#f6f6f6;border:1px solid #ddd;padding:.6rem;overflow-x:auto;font-size:.82rem}
code{font-size:.9em}
strong.badge-exists{background:#fcf3cf;border:1px solid #9a7d0a;border-radius:.3rem;padding:0 .3rem;white-space:nowrap}
strong.badge-evaluated{background:#dff0d8;border:1px solid #3c763d;border-radius:.3rem;padding:0 .3rem;white-space:nowrap}
#changes-since-pin code{overflow-wrap:anywhere}
.change-state{border:1px solid #777;border-radius:.3rem;padding:0 .3rem;overflow-wrap:anywhere}
.change-settled{background:#dff0d8}
.change-stated{background:#e8f1fb}
.change-changing{background:#fcf3cf}
.change-with-joe{background:#f7f1ff}
.change-problem{background:#fde8e8}
nav#TOC{font-size:.9rem;columns:2}
</style>
CSSEOF
pandoc "$SRC" -s --toc --toc-depth=2 -H "$CSS" \
  --metadata title="The War Machine in Lean: what is being built" \
  --metadata lang=en -t html -o "$OUT.tmp"
sed -i -e 's|<strong>\[Artifact Exists\]</strong>|<strong class="badge-exists">Artifact Exists</strong>|g' \
       -e 's|<strong>\[Artifact Evaluated\]</strong>|<strong class="badge-evaluated">Artifact Evaluated</strong>|g' "$OUT.tmp"
python3 "$ROOT/scripts/wm_supplement_page.py" "$OUT.tmp" "$LEAN_REPO" "$LEAN_SHA"
python3 - "$OUT.tmp" "$LEAN_SHA" "$SNAPSHOT_DATE" <<'PY'
import html, pathlib, sys
p = pathlib.Path(sys.argv[1])
sha, day = sys.argv[2:]
s = p.read_text()
banner = ('<aside style="border:1px solid #9a7d0a;background:#fcf3cf;padding:.6rem 1rem;margin:1rem 0">'
          '<strong>Versioned snapshot:</strong> ' + html.escape(day) +
          '; Lean authority <code>' + html.escape(sha) + '</code>. '
          '<a href="wm-hazel-supplement.html">Hazel alignment supplement</a>.</aside>')
s = s.replace('<body>', '<body>' + banner, 1)
p.write_text(s)
PY
# Joe, 2027-01-02: the main page says what is being built; the older pinned material moves to a
# history page. The build list is read from holes/wm-progress.json.
HISTORY="${OUT%.html}-history.html"
python3 "$ROOT/scripts/wm_supplement_split.py" "$OUT.tmp" "$HISTORY.tmp" "$ROOT/holes/wm-progress.json"
sed -i "s|$(basename "$HISTORY").tmp|$(basename "$HISTORY")|g" "$OUT.tmp"
mv "$HISTORY.tmp" "$HISTORY"
mv "$OUT.tmp" "$OUT"
cp "$OUT" "$SNAPSHOT"
rm -f "$CSS"
echo "wrote $OUT"
echo "wrote $HISTORY"
echo "wrote $SNAPSHOT"
