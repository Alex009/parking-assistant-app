#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ ! -x "${JAVA_HOME:-}/bin/java" ]] && [[ -x /usr/libexec/java_home ]]; then
  export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
fi
export GRADLE_USER_HOME="${GRADLE_USER_HOME:-$PWD/.local/gradle-home}"
export KONAN_DATA_DIR="${KONAN_DATA_DIR:-$PWD/.local/konan}"
if [[ $# -eq 0 ]]; then
  set -- :composeApp:testDebugUnitTest :composeApp:lintDebug :composeApp:assembleDebug :composeApp:bundleRelease
fi
exec ./gradlew "$@" --console=plain
