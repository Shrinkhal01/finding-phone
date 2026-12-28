#!/bin/bash
# Rebuilds the Mac icon files from branding/*.svg. Needs node + npm (downloads @resvg/resvg-js once).
set -euo pipefail
cd "$(dirname "$0")"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
( cd "$T" && npm init -y >/dev/null && npm i @resvg/resvg-js >/dev/null 2>&1 )
cat > "$T/r.mjs" <<'JS'
import {Resvg} from '@resvg/resvg-js';
import fs from 'fs';
const [,, src, out, px] = process.argv;
fs.writeFileSync(out, new Resvg(fs.readFileSync(src), {fitTo:{mode:'width', value:+px}}).render().asPng());
JS
ICONSET="$T/AppIcon.iconset"; mkdir "$ICONSET"
for s in 16 32 128 256 512; do
  node "$T/r.mjs" icon.svg "$ICONSET/icon_${s}x${s}.png" "$s"
  node "$T/r.mjs" icon.svg "$ICONSET/icon_${s}x${s}@2x.png" "$((s*2))"
done
iconset_out=../mac/Resources/AppIcon.icns
iconutil -c icns "$ICONSET" -o "$iconset_out"
node "$T/r.mjs" menubar.svg ../mac/Resources/MenuBarIcon.png 44
echo "Wrote mac/Resources/AppIcon.icns and MenuBarIcon.png"
