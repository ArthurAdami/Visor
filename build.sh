#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${SDK:-$(realpath ../../tmp/android-sdk)}"
BT="${BT:-$SDK/android-15}"
PLATFORM="${PLATFORM:-$SDK/android-35/android.jar}"
ECJ="${ECJ:-$SDK/ecj.jar}"
KEYSTORE="${KEYSTORE:-$(realpath -m ../../tmp/visor-dev.keystore)}"
mkdir -p build/classes build/dex
rm -rf build/classes/* build/dex/*
"$BT/aapt2" compile --dir res -o build/resources.zip
"$BT/aapt2" link -I "$PLATFORM" --manifest AndroidManifest.xml -o build/base.apk build/resources.zip
java -jar "$ECJ" -source 8 -target 8 -bootclasspath "$PLATFORM:$BT/core-lambda-stubs.jar" -proc:none -d build/classes $(find src -name '*.java')
"$BT/d8" --min-api 29 --lib "$PLATFORM" --output build/dex $(find build/classes -name '*.class')
cp build/base.apk build/unsigned.apk
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
if [[ ! -e "$KEYSTORE" ]]; then keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android -alias visor -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Visor Development, O=Morp, C=BR"; fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android --out build/Visor-v0.1.apk build/aligned.apk
"$BT/apksigner" verify --verbose --print-certs build/Visor-v0.1.apk
"$BT/aapt" dump badging build/Visor-v0.1.apk | head -22
