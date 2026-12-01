#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ $# -lt 1 ]]; then
  echo "Usage: $0 SIMULATOR_UUID [additional xcodebuild arguments]" >&2
  exit 2
fi
simulator_id="$1"
shift
simulator_arch="${IOS_SIMULATOR_ARCH:-$(uname -m)}"
if [[ ! -x "${JAVA_HOME:-}/bin/java" ]]; then
  export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
fi
export GRADLE_USER_HOME="${GRADLE_USER_HOME:-$PWD/.local/gradle-home}"
export KONAN_DATA_DIR="${KONAN_DATA_DIR:-$PWD/.local/konan}"
result_path="${IOS_TEST_RESULT_PATH:-$PWD/.local/ios-tests-$(date +%Y%m%d-%H%M%S).xcresult}"
exec xcodebuild -project iosApp/iosApp.xcodeproj -scheme ParkingCoach \
  -configuration Debug -destination "platform=iOS Simulator,id=$simulator_id,arch=$simulator_arch" \
  -derivedDataPath .local/ios-readiness -resultBundlePath "$result_path" \
  -parallel-testing-enabled NO CODE_SIGNING_ALLOWED=NO JAVA_HOME="$JAVA_HOME" test "$@"
