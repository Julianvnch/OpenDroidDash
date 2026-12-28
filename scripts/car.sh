#!/bin/bash
# Renders the five unbranded cars (the Model 3 comes from scripts/model3) and puts them into the app. Needs Java 17; cwebp and ffmpeg make the files small.
#   scripts/car.sh                 all shapes, about one to two minutes each
#   scripts/car.sh suv             one shape
#   SAMPLES=9 scripts/car.sh suv   quick and noisy draft
set -e
cd "$(dirname "$0")/.."
. scripts/env.sh
OUT=build/studio
RES=app/src/main/res
mkdir -p "$OUT"
for SHAPE in ${@:-hatch city sedan suv van}; do
    java scripts/CarStudio.java "$SHAPE" "$OUT" "${SAMPLES:-64}" 2>&1 | tail -1
    for KIND in studio black paint; do
        cwebp -quiet -q 88 -alpha_q 90 "$OUT/scene_${SHAPE}_$KIND.png" -o "$RES/drawable-nodpi/scene_${SHAPE}_$KIND.webp"
    done
    cp "$OUT/scene_$SHAPE.xml" "$RES/values/"
done
