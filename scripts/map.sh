#!/bin/bash
# Builds the offline road map for your own region into personal/assets. Then rebuild the app, or copy the file to a USB stick
# and load it in the app: Settings > Map > Map from USB stick.
# Usage: scripts/map.sh REGION      REGION is a path below https://download.geofabrik.de, for example
#        scripts/map.sh europe/germany/bremen
# Pick the smallest region that covers your drives: the map becomes part of the app, about 4 MB for 2 million people.
# Data: (c) OpenStreetMap contributors, ODbL. Large regions need more memory: MEMORY=8g scripts/map.sh …
set -e
cd "$(dirname "$0")/.."
[ -n "$1" ] || { sed -n '2,7s/^# //p' "$0"; exit 1; }
. scripts/env.sh
REGION="${1%-latest.osm.pbf}"
FILE="build/map/$(basename "$REGION")-latest.osm.pbf"
URL="https://download.geofabrik.de/$REGION-latest.osm.pbf"
mkdir -p build/map personal/assets
curl -fL -o "$FILE" "$URL"
if command -v md5sum >/dev/null; then SUM=$(md5sum "$FILE" | cut -d' ' -f1); else SUM=$(md5 -q "$FILE"); fi
[ "$(curl -fsSL "$URL.md5" | cut -d' ' -f1)" = "$SUM" ] || { echo "Checksum does not match, please try again."; exit 1; }
DATE=$(date -v-1d +%Y%m%d 2>/dev/null || date -d yesterday +%Y%m%d)
java -Xmx"${MEMORY:-4g}" scripts/RoadMap.java "$FILE" "$DATE" personal/assets/strassen.bin
echo "Done: personal/assets/strassen.bin. Copy it to a USB stick (Settings > Map > Map from USB stick) or rebuild the app."
echo "For the share of your own town in My roads, set personal_city and personal_city_area in personal/res/values/personal.xml."
