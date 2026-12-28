#!/bin/bash
# Builds "Finding Phone.app" into mac/build/. Always run the bundled app: macOS needs the
# Info.plist text to allow Bluetooth. Sign with the one certificate named below so macOS keeps
# its Bluetooth permission between builds (see README in docs/plans/02-bluetooth-link.md notes).
set -euo pipefail
cd "$(dirname "$0")/.."
IDENTITY="Finding Phone Dev"

swift build -c release
APP="build/Finding Phone.app"
rm -rf "$APP"
mkdir -p "$APP/Contents/MacOS"
cp "$(swift build -c release --show-bin-path)/FindingPhone" "$APP/Contents/MacOS/FindingPhone"
cp Resources/Info.plist "$APP/Contents/Info.plist"
mkdir -p "$APP/Contents/Resources"
cp Resources/AppIcon.icns Resources/MenuBarIcon.png "$APP/Contents/Resources/"

# The version lives in ../VERSION (x.y.z), shared with the Android app.
VERSION="$(tr -d '[:space:]' < ../VERSION)"
/usr/libexec/PlistBuddy -c "Set :CFBundleShortVersionString $VERSION" -c "Set :CFBundleVersion $VERSION" "$APP/Contents/Info.plist"

if security find-identity -p codesigning | grep -q "\"$IDENTITY\""; then
  codesign --force --sign "$IDENTITY" "$APP"
  echo "Signed with \"$IDENTITY\"."
else
  codesign --force --sign - "$APP"
  echo "WARNING: no \"$IDENTITY\" certificate, so this build is ad-hoc signed and macOS may ask for Bluetooth permission again after each build."
fi
echo "Built: $APP"
