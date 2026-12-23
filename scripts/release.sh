#!/usr/bin/env bash
# Builds the APK for your phone and signs it with your permanent key.

set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/env.sh"

KEY_DIR="$HOME/.config/musicapp"
KEY_FILE="$KEY_DIR/release.p12"
PASSWORD_FILE="$KEY_DIR/release.password"
KEY_ALIAS="musicapp"

OUTPUT_DIR="$PROJECT_DIR/app/build/outputs/apk/release"
UNSIGNED_APK="$OUTPUT_DIR/app-release-unsigned.apk"
SIGNED_APK="$OUTPUT_DIR/musicapp.apk"
APKSIGNER="$ANDROID_HOME/build-tools/$BUILD_TOOLS_VERSION/apksigner"

# An existing key is never replaced: without it the phone cannot take updates.
prepare_key() {
    if [ -f "$KEY_FILE" ] && [ -f "$PASSWORD_FILE" ]; then
        return
    fi

    if [ -e "$KEY_FILE" ] || [ -e "$PASSWORD_FILE" ]; then
        fail "Only one of $KEY_FILE and $PASSWORD_FILE exists. Restore both from your backup"
    fi

    echo "Creating your signing key in $KEY_DIR"
    mkdir -p "$KEY_DIR"
    chmod 700 "$KEY_DIR"

    head -c 32 /dev/urandom | sha256sum | cut -d ' ' -f 1 > "$PASSWORD_FILE"

    "$JAVA_HOME/bin/keytool" -genkeypair \
        -keystore "$KEY_FILE" \
        -storetype PKCS12 \
        -storepass:file "$PASSWORD_FILE" \
        -alias "$KEY_ALIAS" \
        -keyalg RSA \
        -keysize 4096 \
        -validity 18000 \
        -dname "CN=MusicApp"
}

require_setup
[ -x "$APKSIGNER" ] || fail "The Android build tools are missing. Run scripts/setup.sh"

# New key files can be read only by you.
umask 077
prepare_key
chmod 600 "$KEY_FILE" "$PASSWORD_FILE"
umask 022

run_gradle :app:assembleRelease

"$APKSIGNER" sign \
    --ks "$KEY_FILE" \
    --ks-key-alias "$KEY_ALIAS" \
    --ks-pass "file:$PASSWORD_FILE" \
    --v4-signing-enabled false \
    --out "$SIGNED_APK" \
    "$UNSIGNED_APK"

"$APKSIGNER" verify "$SIGNED_APK"

echo
echo "Signed APK: $SIGNED_APK"
echo "Back up the folder $KEY_DIR to a safe place."
echo "If the key is lost, you must uninstall the app to update it, and that deletes the music."
