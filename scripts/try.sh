#!/bin/bash
# Opens OpenDroidDash in an emulator window that looks like a head unit (1280 x 720).
# Usage: scripts/try.sh [APK]      Without APK: builds the current state.
#        AVD=name                  Virtual device, default: the first one. Android 8.1 or 9 comes closest to real head units.
#        QUIET=1                   No window, for scripts/smoke.sh
# The FM radio is a stand-in: everything can be tapped, but there is no sound. Closing the window forgets all settings.
set -e
cd "$(dirname "$0")/.."
. scripts/env.sh
PORT=5580
DEVICE=emulator-$PORT
PKG=app.opendroiddash
APK=$1
if [ -z "$APK" ]; then
    ./gradlew :app:assembleRelease -q
    APK=app/build/outputs/apk/release/app-release.apk
fi
./gradlew :testapps:funk:assembleDebug :testapps:fakezlink:assembleDebug -q

if ! adb devices | grep -q "^$DEVICE"; then
    AVD=${AVD:-$("$ANDROID_HOME/emulator/emulator" -list-avds | grep -v ' ' | head -1)}
    [ -n "$AVD" ] || { echo "No virtual device found. Create one in Android Studio (Device Manager)."; exit 1; }
    echo "Starting $AVD, this takes a minute or two …"
    nohup "$ANDROID_HOME/emulator/emulator" -avd "$AVD" -port $PORT -read-only -skin 1280x720 ${QUIET:+-no-window -no-audio} \
        -no-snapshot -no-boot-anim </dev/null >"${TMPDIR:-/tmp}/opendroiddash-emulator.log" 2>&1 &
fi
ready() { [ "$(adb -s $DEVICE shell getprop sys.boot_completed 2>/dev/null </dev/null | tr -d '\r')" = 1 ]; }
for _ in $(seq 180); do ready && break; sleep 1; done
ready || { echo "The emulator did not start, see ${TMPDIR:-/tmp}/opendroiddash-emulator.log"; exit 1; }

for FILE in testapps/funk/build/outputs/apk/debug/funk-debug.apk testapps/fakezlink/build/outputs/apk/debug/fakezlink-debug.apk "$APK"; do
    adb -s $DEVICE install -r "$FILE" >/dev/null </dev/null
done
for PERMISSION in ACCESS_FINE_LOCATION READ_EXTERNAL_STORAGE; do
    adb -s $DEVICE shell pm grant $PKG android.permission.$PERMISSION </dev/null || true
done
adb -s $DEVICE shell am start -n $PKG/.MainActivity >/dev/null </dev/null
echo "Running on $DEVICE: $APK. Simulated drive: scripts/drive.py"
