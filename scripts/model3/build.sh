#!/bin/bash
# Turns a daylight photo of the Tesla Model 3 into the studio pictures of the app: cut out, lit, mirrored, repaintable.
# Usage: scripts/model3/build.sh photo.jpg      Needs macOS 14, Google Chrome, ffmpeg and cwebp.
#
# The photo is not part of the repository. Original, 4685 x 2143: "2019 Tesla Model 3 Performance AWD Front" by Vauxford,
# CC BY-SA 4.0, https://commons.wikimedia.org/wiki/File:2019_Tesla_Model_3_Performance_AWD_Front.jpg
#
# For another car copy this folder, cut out your photo and measure the outlines in shapes.js anew.
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
RES="$HERE/../../app/src/main/res/drawable-nodpi"
CHROME="${CHROME:-/Applications/Google Chrome.app/Contents/MacOS/Google Chrome}"
[ -f "${1:-}" ] || { sed -n 3p "$0"; exit 1; }
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
cp "$HERE"/*.html "$HERE"/*.js "$WORK/"

# page#part  width  height  scale  target
shot() {
    "$CHROME" --headless=new --allow-file-access-from-files --user-data-dir="$WORK/profile" --hide-scrollbars \
        --default-background-color=00000000 --force-device-scale-factor="$4" --window-size="$2,$3" \
        --virtual-time-budget=2500 --screenshot="$5" "file://$WORK/$1" >/dev/null 2>&1
}

swift "$HERE/cut.swift" "$1" "$WORK/cut.png"
ffmpeg -v error -y -i "$WORK/cut.png" -vf "scale=1500:686:flags=lanczos" -frames:v 1 "$WORK/source.png"
shot paint.html 1500 686 1 "$WORK/paint.png"
shot car.html 1500 686 1 "$WORK/car.png"
for PART in studio black paint; do
    shot "scene.html#$PART" 928 600 1.5 "$WORK/scene.png"
    cwebp -quiet -q 90 -alpha_q 90 "$WORK/scene.png" -o "$RES/scene_model3_$PART.webp"
    [ "$PART" = paint ] && continue
    # Small picture for Settings > Look > Background
    ffmpeg -v error -y -f lavfi -i color=black:s=1392x900 -i "$WORK/scene.png" \
        -filter_complex "[0][1]overlay,crop=1070:600:322:80,scale=464:260" -frames:v 1 "$WORK/preview.png"
    cwebp -quiet -q 86 "$WORK/preview.png" -o "$RES/preview_$PART.webp"
done
ls -la "$RES"/scene_model3_*
