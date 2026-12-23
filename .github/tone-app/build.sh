#!/usr/bin/env bash
# Builds the tone app (Tone.java, AndroidManifest.xml) into $1 with the SDK's own tools - javac, d8,
# aapt2, zipalign, apksigner - and a throwaway key: no Gradle, nothing of myCar's.
set -eu
out=$1
here=$(cd "$(dirname "$0")" && pwd)
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
jar=$(ls "$ANDROID_HOME"/platforms/android-*/android.jar | sort -V | tail -1)
work=$(mktemp -d)
javac -source 8 -target 8 -bootclasspath "$jar" -nowarn -d "$work/classes" "$here/Tone.java" 2>&1 | grep -v "^warning: \[options\]" || true
test -f "$work/classes/io/github/sirionero/tone/Tone.class"
"$tools/d8" --min-api 31 --lib "$jar" --output "$work" $(find "$work/classes" -name '*.class')
"$tools/aapt2" link -o "$work/unsigned.apk" -I "$jar" --manifest "$here/AndroidManifest.xml" \
    --min-sdk-version 31 --target-sdk-version 34
(cd "$work" && zip -q unsigned.apk classes.dex)
"$tools/zipalign" -f 4 "$work/unsigned.apk" "$work/aligned.apk"
keytool -genkeypair -keystore "$work/key.p12" -storetype PKCS12 -storepass tonetone -alias tone \
    -keyalg RSA -keysize 2048 -validity 30 -dname CN=Tone >/dev/null 2>&1
"$tools/apksigner" sign --ks "$work/key.p12" --ks-pass pass:tonetone --out "$out" "$work/aligned.apk"
rm -rf "$work"
echo "tone app: built with $(basename "$tools") against $(basename "$(dirname "$jar")")"
