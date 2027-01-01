#!/bin/bash
set -euo pipefail
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Android SDK required}}"
ROOT="$(cd "$(dirname "$0")" && pwd)"
B="$SDK/build-tools/35.0.0"
J="$SDK/platforms/android-35/android.jar"
D="$ROOT/main"
cd "$ROOT"
rm -rf classes dex out
mkdir -p classes dex out
sed 's/<manifest /<manifest package="vn.ptf.mobile.next" android:versionCode="23" android:versionName="2.21" /;s/<application /<uses-sdk android:minSdkVersion="23" android:targetSdkVersion="35"\/><application /' "$D/AndroidManifest.xml" > AndroidManifest.xml
javac -source 8 -target 8 -encoding UTF-8 -bootclasspath "$J:$B/core-lambda-stubs.jar" -d classes "$D"/java/vn/ptf/reader/*.java
"$B/d8" --min-api 23 --lib "$J" --output dex $(find classes -name '*.class')
"$B/aapt2" compile --dir "$D/res" -o res.zip
"$B/aapt2" link -A "$D/assets" -I "$J" --manifest AndroidManifest.xml -o ptf.zip res.zip
zip -jq ptf.zip dex/classes.dex
"$B/zipalign" -f 4 ptf.zip out/PTF-2.21-unsigned.apk
"$B/aapt" dump badging out/PTF-2.21-unsigned.apk | head -10
cp "$B/lib/apksigner.jar" out/
