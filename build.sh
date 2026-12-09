#!/usr/bin/env bash
set -euo pipefail

SDK=${ANDROID_SDK_ROOT:-/opt/android-sdk}
BT=$SDK/build-tools/34.0.0
ANDROID_JAR=$SDK/platforms/android-34/android.jar
# The build-tools 34 d8 breaks on newer JDKs (25+), so insist on JDK 17. Use
# JAVA_HOME if it already is 17 (as in CI); otherwise fall back to JDK17_HOME
# or the standard Debian/Ubuntu path.
if ! "${JAVA_HOME:-/nonexistent}/bin/java" -version 2>&1 | grep -q 'version "17'; then
  export JAVA_HOME=${JDK17_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}
fi
export PATH="$JAVA_HOME/bin:$PATH"
ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

rm -rf build
mkdir -p build/gen build/obj

echo "[1/7] compile resources"
"$BT/aapt2" compile --dir res -o build/compiled.zip

echo "[2/7] link resources + manifest"
"$BT/aapt2" link -o build/base.apk \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  build/compiled.zip \
  --java build/gen \
  --min-sdk-version 26 --target-sdk-version 34

echo "[3/7] javac"
find src build/gen -name '*.java' > build/srcs.txt
javac -nowarn -classpath "$ANDROID_JAR" -d build/obj @build/srcs.txt

echo "[4/7] jar + dex"
( cd build/obj && jar cf ../classes.jar . )
"$BT/d8" --min-api 26 --lib "$ANDROID_JAR" --output build build/classes.jar

echo "[5/7] package dex into apk"
cp build/base.apk build/app-unsigned.apk
( cd build && jar uf app-unsigned.apk classes.dex )

echo "[6/7] zipalign"
"$BT/zipalign" -f -p 4 build/app-unsigned.apk build/app-aligned.apk

echo "[7/7] sign"
# Keystore lives outside build/ so it survives the rm -rf above; a stable key
# means rebuilds install over the existing app without an uninstall.
if [ ! -f "$ROOT/signing.keystore" ]; then
  keytool -genkeypair -v -keystore "$ROOT/signing.keystore" \
    -storepass android -keypass android -alias gatekey \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Scenic Oaks Gate" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$ROOT/signing.keystore" \
  --ks-pass pass:android --key-pass pass:android \
  --out build/ScenicOaksGate.apk build/app-aligned.apk
"$BT/apksigner" verify build/ScenicOaksGate.apk && echo "OK"
ls -la build/ScenicOaksGate.apk
