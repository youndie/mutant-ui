#!/usr/bin/env bash
# B-138, B-217: the sample's Kotlin/Native executable bundled by hand into an iOS app, with no Xcode project, unsigned.
# `scripts/sim-bench.sh` and `scripts/iphone-bench.sh` call it and sign what it leaves.
#
#   scripts/ios-bundle.sh <iosSimulatorArm64|iosArm64> <app directory> <bundle id>
set -euo pipefail

TARGET="$1"
APP="$2"
ID="$3"
case "$TARGET" in
  iosSimulatorArm64) PLATFORM=iPhoneSimulator ;;
  iosArm64) PLATFORM=iPhoneOS ;;
  *) sed -n 2,6p "$0"; exit 2 ;;
esac

./gradlew -q ":sample:linkReleaseExecutable${TARGET/#ios/Ios}" ":mutant-core:${TARGET}ProcessResources"
rm -rf "$APP"
mkdir -p "$APP/compose-resources"
cp "sample/build/bin/$TARGET/releaseExecutable/sample.kexe" "$APP/MutantSample"
# Compose reads the bundled fonts from <bundle>/compose-resources/composeResources, as its Xcode integration lays them out.
RES="mutant-core/build/processedResources/$TARGET/main/composeResources"
[ -d "$RES/io.github.youndie.mutant.resources/font" ] || { echo "no fonts in $RES" >&2; exit 1; }
cp -R "$RES" "$APP/compose-resources/"
# Without CADisableMinimumFrameDurationOnPhone iOS holds an iPhone at 60 frames a second.
cat > "$APP/Info.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
  <key>CFBundleExecutable</key><string>MutantSample</string>
  <key>CFBundleIdentifier</key><string>$ID</string>
  <key>CFBundleName</key><string>mutant-ui</string>
  <key>CFBundlePackageType</key><string>APPL</string>
  <key>CFBundleShortVersionString</key><string>0.1</string>
  <key>CFBundleVersion</key><string>1</string>
  <key>CFBundleSupportedPlatforms</key><array><string>$PLATFORM</string></array>
  <key>MinimumOSVersion</key><string>16.0</string>
  <key>UIDeviceFamily</key><array><integer>1</integer></array>
  <key>UILaunchScreen</key><dict/>
  <key>UIApplicationSceneManifest</key>
  <dict><key>UIApplicationSupportsMultipleScenes</key><false/></dict>
  <key>CADisableMinimumFrameDurationOnPhone</key><true/>
</dict></plist>
PLIST
