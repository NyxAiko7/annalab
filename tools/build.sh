#!/usr/bin/env bash
# Builds the APK with nothing but the Android SDK command-line tools.
# Usage: tools/build.sh [--release]
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
if [ ! -d "$SDK" ] && [ -f local.properties ]; then
  SDK="$(sed -n 's/^sdk.dir=//p' local.properties | head -1)"
fi
if [ ! -d "$SDK" ]; then
  echo "Android SDK not found. Set ANDROID_HOME or local.properties (sdk.dir=...)" >&2
  exit 1
fi

BUILD_TOOLS="$SDK/build-tools/$(ls "$SDK/build-tools" | sort -V | tail -1)"
PLATFORM="$SDK/platforms/$(ls "$SDK/platforms" | sort -V | tail -1)/android.jar"
if [ ! -f "$PLATFORM" ]; then
  echo "android.jar not found under $SDK/platforms" >&2
  exit 1
fi

AAPT2="$BUILD_TOOLS/aapt2"
D8="$BUILD_TOOLS/d8"
ZIPALIGN="$BUILD_TOOLS/zipalign"
APKSIGNER="$BUILD_TOOLS/apksigner"

BUILD="$ROOT/build"
rm -rf "$BUILD"
mkdir -p "$BUILD/res" "$BUILD/gen" "$BUILD/classes" "$BUILD/dex"

echo "• compiling resources"
"$AAPT2" compile --dir app/src/main/res -o "$BUILD/res"

echo "• linking resources"
FLATS=()
while IFS= read -r -d '' f; do FLATS+=( -R "$f" ); done < <(find "$BUILD/res" -name '*.flat' -print0)
"$AAPT2" link \
  -o "$BUILD/app-unsigned.apk" \
  -I "$PLATFORM" \
  --manifest app/src/main/AndroidManifest.xml \
  "${FLATS[@]}" \
  --java "$BUILD/gen" \
  --min-sdk-version 26 \
  --target-sdk-version 36 \
  --auto-add-overlay

echo "• compiling Java"
find app/src/main/java -name '*.java' > "$BUILD/sources.txt"
echo "$BUILD/gen/ru/annalab/server/R.java" >> "$BUILD/sources.txt"
javac --release 17 -classpath "$PLATFORM" -d "$BUILD/classes" @"$BUILD/sources.txt"

echo "• dexing"
mapfile -t CLASSES < <(find "$BUILD/classes" -name '*.class')
"$D8" --lib "$PLATFORM" --min-api 26 --output "$BUILD/dex" "${CLASSES[@]}"
( cd "$BUILD/dex" && zip -q -u ../app-unsigned.apk classes.dex )

echo "• aligning and signing"
"$ZIPALIGN" -f 4 "$BUILD/app-unsigned.apk" "$BUILD/app-aligned.apk"
if [ -n "${ANNALAB_KEYSTORE:-}" ]; then
  KEYSTORE="$ANNALAB_KEYSTORE"
  KS_PASS="${ANNALAB_KEYSTORE_PASS:-android}"
  KEY_PASS="${ANNALAB_KEY_PASS:-android}"
  KS_ALIAS="${ANNALAB_KEY_ALIAS:-androiddebugkey}"
elif [ -f "$ROOT/tools/debug.keystore" ]; then
  KEYSTORE="$ROOT/tools/debug.keystore"
  KS_PASS="android"
  KEY_PASS="android"
  KS_ALIAS="androiddebugkey"
else
  KEYSTORE="$HOME/.android/debug.keystore"
  KS_PASS="android"
  KEY_PASS="android"
  KS_ALIAS="androiddebugkey"
  mkdir -p "$(dirname "$KEYSTORE")"
  if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -keystore "$KEYSTORE" \
      -storepass android -alias androiddebugkey -keypass android \
      -dname "CN=Android Debug,O=Android,C=US" \
      -keyalg RSA -keysize 2048 -validity 10000 >/dev/null 2>&1
  fi
fi
"$APKSIGNER" sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:"$KS_PASS" \
  --ks-key-alias "$KS_ALIAS" \
  --key-pass pass:"$KEY_PASS" \
  --out "$ROOT/Annalab-debug.apk" \
  "$BUILD/app-aligned.apk" >/dev/null
"$APKSIGNER" verify --print-certs "$ROOT/Annalab-debug.apk" >/dev/null

echo "✓ $ROOT/Annalab-debug.apk ($(du -h "$ROOT/Annalab-debug.apk" | cut -f1))"
