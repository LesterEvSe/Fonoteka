#!/usr/bin/env bash
# Prepares a Linux computer: JDK 21, Android SDK and a virtual device, all in the home folder.
# Safe to run again: what is already there is not downloaded or changed.

set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/env.sh"

JDK_URL="https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz"

# The checksum is the one from https://dl.google.com/android/repository/repository2-3.xml
SDK_TOOLS_URL="https://dl.google.com/android/repository/commandlinetools-linux-14742923_latest.zip"
SDK_TOOLS_SHA1="48833c34b761c10cb20bcd16582129395d121b27"

SYSTEM_IMAGE="system-images;android-36;google_apis;x86_64"
SDK_PACKAGES=(
    "platform-tools"
    "emulator"
    "platforms;android-37.2"
    "build-tools;$BUILD_TOOLS_VERSION"
    "$SYSTEM_IMAGE"
)

check_computer() {
    [ "$(uname -s)" = "Linux" ] || fail "This script works only on Linux"
    [ "$(uname -m)" = "x86_64" ] || fail "This script works only on x86_64 computers"

    for tool in curl tar sha1sum sha256sum; do
        command -v "$tool" > /dev/null || fail "Please install '$tool' first"
    done
}

install_jdk() {
    if [ -x "$JDK_DIR/bin/javac" ]; then
        echo "JDK 21: already installed"
        return
    fi

    echo "JDK 21: downloading"
    local archive="$WORK_DIR/jdk.tar.gz"
    curl -fL --progress-bar -o "$archive" "$JDK_URL"

    local published
    published="$(curl -fsSL "$JDK_URL.sha256.txt")"
    local expected="${published%% *}"
    echo "$expected  $archive" | sha256sum --check --quiet || fail "The JDK download is damaged"

    mkdir -p "$JDK_DIR"
    tar -xzf "$archive" -C "$JDK_DIR" --strip-components=1
}

install_sdk_tools() {
    if [ -x "$SDK_TOOLS_DIR/bin/sdkmanager" ]; then
        echo "Android command-line tools: already installed"
        return
    fi

    echo "Android command-line tools: downloading"
    local archive="$WORK_DIR/sdk-tools.zip"
    curl -fL --progress-bar -o "$archive" "$SDK_TOOLS_URL"
    echo "$SDK_TOOLS_SHA1  $archive" | sha1sum --check --quiet || fail "The download is damaged"

    # The JDK unpacks zip files, so 'unzip' is not needed. It drops the "can run" flag.
    local unpacked="$WORK_DIR/unpacked"
    mkdir -p "$unpacked"
    (cd "$unpacked" && "$JAVA_HOME/bin/jar" --extract --file "$archive")
    chmod +x "$unpacked"/cmdline-tools/bin/*

    mkdir -p "$(dirname "$SDK_TOOLS_DIR")"
    mv "$unpacked/cmdline-tools" "$SDK_TOOLS_DIR"
}

# A package is installed when its folder has the description file.
is_installed() {
    local folder="${1//;//}"
    [ -f "$ANDROID_HOME/$folder/package.xml" ]
}

install_sdk_packages() {
    local missing=()

    for package in "${SDK_PACKAGES[@]}"; do
        if ! is_installed "$package"; then
            missing+=("$package")
        fi
    done

    if [ "${#missing[@]}" -eq 0 ]; then
        echo "Android SDK packages: already installed"
        return
    fi

    echo "Android SDK packages: installing ${missing[*]}"
    echo "Read the Android SDK licences and accept them when asked."
    "$SDK_TOOLS_DIR/bin/sdkmanager" --sdk_root="$ANDROID_HOME" "${missing[@]}"

    for package in "${missing[@]}"; do
        is_installed "$package" || fail "$package was not installed"
    done
}

create_virtual_device() {
    if [ -f "$ANDROID_AVD_HOME/$AVD_NAME.ini" ]; then
        echo "Virtual device '$AVD_NAME': already exists"
        return
    fi

    echo "Virtual device '$AVD_NAME': creating"
    mkdir -p "$ANDROID_AVD_HOME"
    echo "no" | "$SDK_TOOLS_DIR/bin/avdmanager" create avd \
        --name "$AVD_NAME" \
        --package "$SYSTEM_IMAGE" \
        --device "pixel_7"

    local config="$ANDROID_AVD_HOME/$AVD_NAME.avd/config.ini"
    sed -i '/^hw.ramSize/d; /^hw.keyboard/d' "$config"
    echo "hw.ramSize=2048" >> "$config"
    echo "hw.keyboard=yes" >> "$config"
}

check_kvm() {
    if [ -r /dev/kvm ] && [ -w /dev/kvm ]; then
        return
    fi

    echo "Warning: /dev/kvm is not available, so the emulator will not run well or at all."
    echo "Turn on virtualisation in the BIOS and add your user to the 'kvm' group."
}

check_computer

WORK_DIR="$(mktemp -d)"
trap 'rm -rf "$WORK_DIR"' EXIT

install_jdk
install_sdk_tools
install_sdk_packages
create_virtual_device
check_kvm

echo "Setup is complete."
