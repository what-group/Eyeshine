#!/usr/bin/env bash
set -euo pipefail

mkdir -p fonts .cache
base="https://github.com/google/fonts/raw/main/ofl"

fetch() {
  [ -s "$2" ] || curl -fsSL "$1" -o "$2"
}

fetch "$base/saira/Saira%5Bwdth,wght%5D.ttf" .cache/Saira-VF.ttf
fetch "$base/spacemono/SpaceMono-Regular.ttf" fonts/SpaceMono-Regular.ttf
fetch "$base/spacemono/SpaceMono-Bold.ttf" fonts/SpaceMono-Bold.ttf

cut() {
  local width="$1" weight="$2" family="$3" style="$4" file="$5"
  [ -s "fonts/$file" ] && return
  fonttools varLib.instancer .cache/Saira-VF.ttf "wdth=$width" "wght=$weight" -q -o ".cache/$file"
  uv run --quiet --no-project --with fonttools==4.69.1 python - ".cache/$file" "fonts/$file" "$family" "$style" "$weight" <<'PY'
import sys
from fontTools.ttLib import TTFont
src, dst, family, style, weight = sys.argv[1:]
font = TTFont(src)
name = font["name"]
for rec in list(name.names):
    if rec.nameID in (1, 2, 4, 6, 16, 17):
        name.removeNames(nameID=rec.nameID)
full = f"{family} {style}"
for nid, value in ((1, family), (2, "Regular"), (4, full), (6, full.replace(" ", "")), (16, family), (17, style)):
    name.setName(value, nid, 3, 1, 0x409)
font["OS/2"].usWeightClass = int(weight)
font["OS/2"].usWidthClass = 7 if "Expanded" in family else 5
font.save(dst)
PY
}

cut 125 800 "Saira Expanded" "ExtraBold" SairaExpanded-ExtraBold.ttf
cut 125 700 "Saira Expanded" "Bold" SairaExpanded-Bold.ttf
cut 125 500 "Saira Expanded" "Medium" SairaExpanded-Medium.ttf
cut 100 400 "Saira" "Regular" Saira-Regular.ttf
cut 100 500 "Saira" "Medium" Saira-Medium.ttf
cut 100 600 "Saira" "SemiBold" Saira-SemiBold.ttf
cut 100 700 "Saira" "Bold" Saira-Bold.ttf
