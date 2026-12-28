#!/bin/bash
# Builds both apps and puts the files for a GitHub Release in dist/, named with the version in VERSION.
# Android release signing needs FP_KEYSTORE (path to your release key). The key password is asked for
# here, hidden, so it never appears in a command, a file or your shell history. Optional: FP_KEY_ALIAS.
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION="$(tr -d '[:space:]' < VERSION)"
: "${JAVA_HOME:=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home}"; export JAVA_HOME
[ -f "${FP_KEYSTORE:-}" ] || { echo "Set FP_KEYSTORE to your release key file first (see docs/plans/06-release.md)."; exit 1; }
if [ -z "${FP_KEYSTORE_PASSWORD:-}" ]; then read -rsp "Release key password: " FP_KEYSTORE_PASSWORD; echo; fi
export FP_KEYSTORE FP_KEYSTORE_PASSWORD

# Without one stable certificate the Mac app is signed ad hoc, and every build looks like a different app
# to the Keychain, so the saved pairing key becomes unreadable after an update.
security find-identity -p codesigning | grep -q '"Finding Phone Dev"' || { echo 'No "Finding Phone Dev" certificate. Make it first (README, Build from source), then run this again.'; exit 1; }

rm -rf dist; mkdir dist
(cd android && ./gradlew test assembleRelease)
cp android/app/build/outputs/apk/release/app-release.apk "dist/FindingPhone-$VERSION.apk"

(cd mac && ./scripts/bundle.sh)
ditto -c -k --keepParent "mac/build/Finding Phone.app" "dist/FindingPhone-mac-$VERSION.zip"

(cd dist && shasum -a 256 * > SHA256SUMS.txt)
echo "Ready in dist/ for v$VERSION:"; ls dist
