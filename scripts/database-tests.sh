#!/usr/bin/env bash
# Runs the database and migration tests (app/src/androidTest/.../data) on the connected emulator.
# Fails if any test fails, or if none ran. Run it before each release.
#
# Usage: ./scripts/database-tests.sh [more Gradle arguments]
#
#   ANDROID_SERIAL          which device to use, when more than one is connected
#   DATABASE_TESTS_MINUTES  time limit for the run (default 30)
#
# The run uninstalls the app from the device when it ends, along with the app's data.

set -euo pipefail
cd "$(dirname "$0")/.."

fail() {
  echo "Database tests FAILED: $*" >&2
  exit 1
}

adb=adb
if [ -n "${ANDROID_HOME:-}" ]; then
  adb="$ANDROID_HOME/platform-tools/adb"
fi
command -v "$adb" >/dev/null || fail "adb not found. Set ANDROID_HOME to the Android SDK."

devices=$("$adb" devices | tr -d '\r' | awk '$2 == "device" { print $1 }')
serial="${ANDROID_SERIAL:-}"
if [ -z "$serial" ]; then
  [ -n "$devices" ] || fail "no emulator is connected."
  [ "$(echo "$devices" | wc -l)" -eq 1 ] || fail "more than one device is connected. Set ANDROID_SERIAL to one of:
$devices"
  serial="$devices"
  # A phone would lose the app and its data, so it has to be asked for by name
  emulator=$(timeout 30 "$adb" -s "$serial" shell 'getprop ro.kernel.qemu; getprop ro.boot.qemu' | tr -d '\r\n')
  case "$emulator" in
    *1*) ;;
    *) fail "$serial does not look like an emulator. To use it anyway, set ANDROID_SERIAL=$serial" ;;
  esac
else
  echo "$devices" | grep -qxF "$serial" || fail "$serial is not connected."
fi
export ANDROID_SERIAL="$serial"

results=app/build/outputs/androidTest-results/connected
rm -rf "$results" # so that an earlier run cannot count for this one

echo "Running the database and migration tests on $serial. The app and its data are removed from it afterwards."
status=0
timeout "${DATABASE_TESTS_MINUTES:-30}m" ./gradlew connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.package=dev.lanthoor.spendly.data \
  --console=plain "$@" || status=$?

# Adds up one count, such as tests or failures, over every result file
count() {
  { find "$results" -name '*.xml' -exec grep -ho '<testsuite [^>]*>' {} + 2>/dev/null || true; } |
    { grep -o " $1=\"[0-9]*\"" || true; } |
    awk -F'"' '{ sum += $2 } END { print sum + 0 }'
}
ran=$(($(count tests) - $(count skipped)))
failed=$(($(count failures) + $(count errors)))

[ "$status" -ne 124 ] || fail "they did not finish within ${DATABASE_TESTS_MINUTES:-30} minutes."
[ "$failed" -eq 0 ] || fail "$failed of $ran tests failed. Reports: app/build/reports/androidTests/connected"
[ "$ran" -gt 0 ] || fail "no tests ran (Gradle exit code $status)."
[ "$status" -eq 0 ] || fail "Gradle stopped with exit code $status."

echo "Database tests passed: $ran ran on $serial."
