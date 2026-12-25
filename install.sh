#!/usr/bin/env bash
# Builds the app and installs it on the device connected by USB. Progress on the device is kept.
#   ./install.sh         the test version, which sits beside the real one as "Cozy Puzzles Test"
#   ./install.sh final   the real, signed version
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-$HOME/Android/jdk-21}" ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
adb="$ANDROID_HOME/platform-tools/adb"

case "${1:-test}" in
    test) task=assembleDebug; apk=app/build/outputs/apk/debug/app-debug.apk; id=app.cozypuzzles.test ;;
    final) task=assembleRelease; apk=app/build/outputs/apk/release/app-release.apk; id=app.cozypuzzles
        if [ ! -f "${COZY_KEY_DIR:-$HOME/cozy-puzzles-key}/key.properties" ]; then
            echo "The signing key is missing, so the real version can't be built. Restore the cozy-puzzles-key folder from your backup."
            exit 1
        fi ;;
    *) echo "Use ./install.sh or ./install.sh final"; exit 1 ;;
esac

# -d means "the USB device", so running emulators are ignored.
if ! state=$("$adb" -d get-state 2>&1); then
    case "$state" in
        *unauthorized*) echo "Unlock the device and tap Allow on the USB debugging message, then run this again." ;;
        *"more than one"*) echo "More than one USB device is connected. Unplug all but one." ;;
        *) echo "No device found. Check the cable, and that USB debugging is on (see README.md)."; echo "($state)" ;;
    esac
    exit 1
fi

./gradlew --quiet "$task"
if ! result=$("$adb" -d install -r "$apk" 2>&1); then
    echo "$result"
    case "$result" in
        *UPDATE_INCOMPATIBLE*) echo "An older copy signed with a different key is in the way. Uninstalling it erases its progress, so save that to a file first (Settings), then remove it and run this again." ;;
    esac
    exit 1
fi
"$adb" -d shell am start -n "$id/app.cozypuzzles.MainActivity" >/dev/null
echo "Installed and opened."
