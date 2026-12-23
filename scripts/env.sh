# Settings shared by the other scripts. It is not run by itself.

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

JDK_DIR="$HOME/.jdks/temurin-21"
export JAVA_HOME="$JDK_DIR"

export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export ANDROID_AVD_HOME="${ANDROID_AVD_HOME:-$HOME/.android/avd}"

BUILD_TOOLS_VERSION="36.0.0"
SDK_TOOLS_DIR="$ANDROID_HOME/cmdline-tools/20.0"
AVD_NAME="musicapp"

fail() {
    echo "Error: $*" >&2
    exit 1
}

require_setup() {
    [ -x "$JAVA_HOME/bin/java" ] || fail "JDK 21 is missing. Run scripts/setup.sh"
    [ -d "$ANDROID_HOME/platforms" ] || fail "The Android SDK is missing. Run scripts/setup.sh"
}

# No Gradle daemon stays in memory, because the emulator needs that memory.
run_gradle() {
    "$PROJECT_DIR/gradlew" --no-daemon --project-dir "$PROJECT_DIR" "$@"
}
