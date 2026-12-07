#!/usr/bin/env bash
# Makes the two CurseForge release JARs from one tested build:
#   tools/make-release-variants.sh build/PickUpChestsAndStuff-1.2.1.jar OUTDIR
# CurseForge's Game version field is single-select and it rejects byte-identical files,
# so the 0.7 and 0.8 uploads differ only in manifest.json's Description, which names
# the target. Code, assets and the ServerVersion range are identical: both run on both.
set -euo pipefail
SRC=$(realpath "$1"); OUT=$(realpath -m "${2:-$(dirname "$SRC")}")
BASE=$(basename "$SRC" .jar)
mkdir -p "$OUT"
for target in 0.7 0.8; do
  WORK=$(mktemp -d)
  unzip -q -p "$SRC" manifest.json > "$WORK/manifest.json"
  python3 - "$WORK/manifest.json" "$target" <<'PY'
import json, re, sys
path, target = sys.argv[1], sys.argv[2]
text = open(path, encoding="utf-8").read()
desc = json.loads(text)["Description"]
new = desc.rstrip() + " Build for Hytale " + target + "."
text = text.replace(json.dumps(desc, ensure_ascii=False), json.dumps(new, ensure_ascii=False), 1)
assert json.loads(text)["Description"] == new
open(path, "w", encoding="utf-8").write(text)
PY
  DEST="$OUT/$BASE-hytale$target.jar"
  cp "$SRC" "$DEST"
  jar --update --file "$DEST" -C "$WORK" manifest.json
  rm -rf "$WORK"
  echo "Wrote $DEST"
done
