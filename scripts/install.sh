#!/usr/bin/env bash
# Builds the app, starts the emulator if needed, installs the app and opens it.
# Extra emulator options can be given in EMULATOR_OPTIONS, for example "-no-window".

set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/env.sh"

ADB="$ANDROID_HOME/platform-tools/adb"
EMULATOR="$ANDROID_HOME/emulator/emulator"
EMULATOR_LOG="$PROJECT_DIR/build/emulator.log"
APK="$PROJECT_DIR/app/build/outputs/apk/debug/app-debug.apk"

APP_ACTIVITY="app.musicapp/.MainActivity"
BOOT_TIMEOUT_SECONDS=300

# Runs adb only on the emulator. A connected phone is never touched.
emulator_adb() {
    [[ "$SERIAL" == emulator-* ]] || fail "No emulator to use"
    "$ADB" -s "$SERIAL" "$@"
}

# Prints the adb name of the running emulator of this project, or nothing.
# 'adb devices' only lists the names. Phones and other virtual devices are skipped.
find_emulator() {
    local serials
    serials="$("$ADB" devices | awk '/^emulator-/ { print $1 }')"

    for serial in $serials; do
        local name
        name="$("$ADB" -s "$serial" emu avd name 2> /dev/null | head -n 1 | tr -d '\r')" || continue

        if [ "$name" = "$AVD_NAME" ]; then
            echo "$serial"
            return
        fi
    done
}

start_emulator() {
    echo "Starting the emulator. Its log is in $EMULATOR_LOG"
    mkdir -p "$(dirname "$EMULATOR_LOG")"

    local options=()
    read -r -a options <<< "${EMULATOR_OPTIONS:-}"

    # setsid keeps the emulator running after this script ends.
    setsid "$EMULATOR" -avd "$AVD_NAME" -memory 2048 "${options[@]}" \
        > "$EMULATOR_LOG" 2>&1 < /dev/null &
}

wait_for_android() {
    local deadline=$((SECONDS + BOOT_TIMEOUT_SECONDS))

    while [ "$SECONDS" -lt "$deadline" ]; do
        SERIAL="$(find_emulator)"

        if [ -n "$SERIAL" ]; then
            local booted
            booted="$(emulator_adb shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" || true

            if [ "$booted" = "1" ]; then
                return
            fi
        fi

        sleep 2
    done

    fail "Android did not start. See $EMULATOR_LOG"
}

require_setup
[ -x "$EMULATOR" ] || fail "The emulator is missing. Run scripts/setup.sh"

run_gradle :app:assembleDebug

"$ADB" start-server > /dev/null

if [ -z "$(find_emulator)" ]; then
    start_emulator
fi

wait_for_android

emulator_adb install -r "$APK"
emulator_adb shell am start -W -n "$APP_ACTIVITY"

echo "MusicApp is running on $SERIAL."
