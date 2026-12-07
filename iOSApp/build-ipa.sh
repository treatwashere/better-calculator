#!/usr/bin/env bash
# Builds BetterCalculator.ipa. Run on a Mac with Xcode 16+.
#
#   ./build-ipa.sh                 Unsigned IPA (for sideloading with AltStore, Sideloadly, etc.,
#                                  which re-sign it with your Apple ID)
#   TEAM_ID=ABCDE12345 ./build-ipa.sh --signed
#                                  Signed IPA via archive + export, using ExportOptions.plist
#
# Output: iOSApp/build/BetterCalculator.ipa
set -euo pipefail

cd "$(dirname "$0")"
PROJECT="BetterCalculator.xcodeproj"
SCHEME="BetterCalculator"
BUILD_DIR="$PWD/build"
IPA="$BUILD_DIR/BetterCalculator.ipa"

rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR"

if [[ "${1:-}" == "--signed" ]]; then
  : "${TEAM_ID:?Set TEAM_ID to your Apple Developer Team ID}"
  xcodebuild archive \
    -project "$PROJECT" -scheme "$SCHEME" \
    -configuration Release -destination "generic/platform=iOS" \
    -archivePath "$BUILD_DIR/BetterCalculator.xcarchive" \
    DEVELOPMENT_TEAM="$TEAM_ID" -allowProvisioningUpdates
  xcodebuild -exportArchive \
    -archivePath "$BUILD_DIR/BetterCalculator.xcarchive" \
    -exportOptionsPlist ExportOptions.plist \
    -exportPath "$BUILD_DIR/export" -allowProvisioningUpdates
  mv "$BUILD_DIR"/export/*.ipa "$IPA"
else
  xcodebuild build \
    -project "$PROJECT" -scheme "$SCHEME" \
    -configuration Release -sdk iphoneos -destination "generic/platform=iOS" \
    -derivedDataPath "$BUILD_DIR/DerivedData" \
    CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO CODE_SIGN_IDENTITY=""
  APP="$BUILD_DIR/DerivedData/Build/Products/Release-iphoneos/BetterCalculator.app"
  mkdir -p "$BUILD_DIR/Payload"
  cp -R "$APP" "$BUILD_DIR/Payload/"
  (cd "$BUILD_DIR" && zip -qry "$IPA" Payload)
  rm -rf "$BUILD_DIR/Payload"
fi

echo "IPA ready: $IPA"
