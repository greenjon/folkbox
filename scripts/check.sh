#!/usr/bin/env bash
# The checks a change must pass: translations, unit tests, release lint, a debug build and the repository
# checks (scripts/repo_checks.py). CI runs this too.
# Needs Rockbox's codecs (android-native/build_rockbox.sh). Extra arguments go to Gradle.
# SPDX-License-Identifier: GPL-2.0-or-later
set -euo pipefail
cd "$(dirname "$0")/.."
scripts/strings_parity.py
./gradlew testDebugUnitTest assembleDebug lintVitalRelease --console=plain "$@"
scripts/repo_checks.py
