#!/usr/bin/env bash
# The checks a change must pass: unit tests, release lint and a debug build. CI runs this too.
# Needs Rockbox's codecs (android-native/build_rockbox.sh). Extra arguments go to Gradle.
set -euo pipefail
cd "$(dirname "$0")/.."
scripts/strings_parity.py
./gradlew testDebugUnitTest assembleDebug lintVitalRelease --console=plain "$@"
