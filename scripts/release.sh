#!/usr/bin/env bash
# Builds, signs (local key, key.properties) and publishes a Folkbox release on GitHub.
#   scripts/release.sh 1.0.0
# The release notes are the version's section of CHANGELOG.md ("## 1.0.0", written and committed
# beforehand), plus a link to the whole file.
# Sets versionName (and bumps versionCode) in app/build.gradle.kts, puts today's date on the
# CHANGELOG.md heading ("## 1.0.0 (2026-01-31)") and commits both, rebuilds
# Rockbox's codecs from scratch, runs the tests, builds the signed APK from the committed tree,
# checks the signature, tags vVERSION, pushes, and creates the GitHub release with the APK.
# Then deletes all but the 5 newest GitHub releases; their tags stay.
# 0.x releases are pre-releases. The tag's Release workflow then only re-checks the build (no
# signing secrets in CI). F-Droid rebuilds the tag and must get the same bytes, so the APK is
# built from exactly the tagged commit with a clean tree (docs/fdroid/README.md).
# SPDX-License-Identifier: GPL-2.0-or-later
set -euo pipefail
cd "$(dirname "$0")/.."
ver="${1:?usage: scripts/release.sh VERSION}"
[[ "$ver" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "version must look like 1.0.0" >&2; exit 1; }
[ -f key.properties ] || { echo "no key.properties: the release key is needed to sign" >&2; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "working tree not clean" >&2; exit 1; }
git rev-parse "v$ver" >/dev/null 2>&1 && { echo "tag v$ver exists" >&2; exit 1; }
export JAVA_HOME="${JAVA_HOME:-$(ls -d ~/.gradle/jdks/eclipse_adoptium-17-amd64-linux/*/ | head -1)}"

grep -q "^For Folkbox ${ver%.*}\." docs/manual/README.md ||
  { echo "docs/manual/README.md doesn't say \"For Folkbox ${ver%.*}.\": update it" >&2; exit 1; }

scripts/strings_parity.py --strict || { echo "translations are missing or wrong: see above" >&2; exit 1; }

notes=$(awk -v ver="$ver" '/^## /{on = ($2 == ver); next} on && (NF || text) {text = 1; print}' CHANGELOG.md)
[ -n "${notes//[[:space:]]/}" ] || { echo "CHANGELOG.md has no notes under \"## $ver\": add them" >&2; exit 1; }
notes_file="/tmp/folkbox-v$ver-notes.md" # kept, for finishing by hand if the upload fails
printf '%s\n\n%s\n' "$notes" \
  "[All releases and their changes](https://github.com/greenjon/folkbox/blob/main/CHANGELOG.md)" > "$notes_file"

code=$(grep -oP 'versionCode = \K[0-9]+' app/build.gradle.kts)
cur=$(grep -oP 'versionName = "\K[^"]+' app/build.gradle.kts)
# F-Droid's What's New for the versionCode this release gets: there, and under its 500-character limit.
next=$code; [ "$cur" = "$ver" ] || next=$((code + 1))
whatsnew="fastlane/metadata/android/en-US/changelogs/$next.txt"
[ -f "$whatsnew" ] || { echo "no $whatsnew (F-Droid's What's New): write and commit it" >&2; exit 1; }
[ "$(wc -m < "$whatsnew")" -le 500 ] || { echo "$whatsnew is over 500 characters" >&2; exit 1; }
if [ "$cur" != "$ver" ]; then
  code=$((code + 1))
  sed -i -E "s/versionCode = [0-9]+/versionCode = $code/; s/versionName = \"[^\"]+\"/versionName = \"$ver\"/" app/build.gradle.kts
fi
sed -i -E "s/^## ${ver//./\\.}( .*)?$/## $ver ($(date +%F))/" CHANGELOG.md
git add app/build.gradle.kts CHANGELOG.md
if ! git diff --cached --quiet; then
  git commit -q -m "Release $ver"
  echo "committed the version bump; if the build fails, undo it with: git reset --hard HEAD~1"
fi

# Native code from scratch, as F-Droid builds it: stale objects would not match its build.
rm -rf build-android app/.cxx app/build
android-native/build_rockbox.sh
./gradlew --no-daemon --console=plain -q testDebugUnitTest assembleRelease
apk=app/build/outputs/apk/release/app-release.apk
store=$(grep -oP '^storeFile=\K.*' key.properties)
want=$("$JAVA_HOME/bin/keytool" -list -v -keystore "$store" -storepass "$(grep -oP '^storePassword=\K.*' key.properties)" | grep -m1 'SHA256:' | awk '{print $2}' | tr -d ':' | tr 'A-F' 'a-f')
apksigner=$(ls "${ANDROID_HOME:-$HOME/Android/Sdk}"/build-tools/*/apksigner | sort -V | tail -1)
got=$("$apksigner" verify --print-certs "$apk" | grep -m1 'SHA-256 digest' | awk '{print $NF}')
[ "$want" = "$got" ] || { echo "APK is not signed with the release key ($got)" >&2; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "the build changed tracked files; F-Droid's build would differ" >&2; exit 1; }

out="folkbox-v$ver.apk"
cp "$apk" "/tmp/$out"
git tag -a "v$ver" -m "Folkbox $ver"
git push -q origin HEAD "v$ver"
pre=""; [[ "$ver" == 0.* ]] && pre="--prerelease"
gh release create "v$ver" "/tmp/$out" --title "Folkbox $ver" --notes-file "$notes_file" --verify-tag $pre
echo "released v$ver (versionCode $code): $(gh release view "v$ver" --json url -q .url)"

# Keep the 5 newest releases. CHANGELOG.md has the history, and the tags stay.
gh release list --limit 1000 --json tagName -q '.[].tagName' | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' |
  sort -Vr | tail -n +6 | while read -r old; do
    gh release delete "$old" --yes </dev/null
    echo "deleted the old GitHub release $old (its tag stays)"
  done
