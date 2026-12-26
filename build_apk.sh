#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="$SDK/build-tools/35.0.0"
PLATFORM_JAR="$SDK/platforms/android-35/android.jar"

BUILD_DIR="$PROJECT_DIR/build"
GEN_DIR="$BUILD_DIR/gen"
OBJ_DIR="$BUILD_DIR/obj"
RES_ZIP="$BUILD_DIR/compiled_res.zip"
UNALIGNED_APK="$BUILD_DIR/unaligned.apk"
ALIGNED_APK="$BUILD_DIR/aligned.apk"
FINAL_APK="$BUILD_DIR/YTSarvamManager.apk"
KEYSTORE="$BUILD_DIR/debug.keystore"

rm -rf "$BUILD_DIR"
mkdir -p "$GEN_DIR" "$OBJ_DIR"

echo "[1/6] Compiling resources with aapt2..."
"$BUILD_TOOLS/aapt2" compile --dir "$PROJECT_DIR/res" -o "$RES_ZIP"

echo "[2/6] Linking resources and generating R.java..."
"$BUILD_TOOLS/aapt2" link \
  -o "$UNALIGNED_APK" \
  -I "$PLATFORM_JAR" \
  --manifest "$PROJECT_DIR/AndroidManifest.xml" \
  --java "$GEN_DIR" \
  --auto-add-overlay \
  "$RES_ZIP"

echo "[3/6] Compiling Java sources..."
mapfile -t JAVA_FILES < <(find "$PROJECT_DIR/src" "$GEN_DIR" -name "*.java" | sort)
javac -source 11 -target 11 -classpath "$PLATFORM_JAR" -d "$OBJ_DIR" "${JAVA_FILES[@]}"

echo "[4/6] Converting bytecode to DEX with d8..."
mapfile -t CLASS_FILES < <(find "$OBJ_DIR" -name "*.class" | sort)
"$BUILD_TOOLS/d8" --lib "$PLATFORM_JAR" --output "$BUILD_DIR" "${CLASS_FILES[@]}"

echo "[5/6] Adding classes.dex and aligning APK..."
(cd "$BUILD_DIR" && zip -uj "$UNALIGNED_APK" classes.dex)
"$BUILD_TOOLS/zipalign" -f -p 4 "$UNALIGNED_APK" "$ALIGNED_APK"

echo "[6/6] Signing APK with debug keystore..."
keytool -genkeypair \
  -keystore "$KEYSTORE" \
  -storepass android \
  -keypass android \
  -alias androiddebugkey \
  -dname "CN=YT Sarvam Manager,O=Local,C=IN" \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 >/dev/null 2>&1

"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:android \
  --key-pass pass:android \
  --out "$FINAL_APK" \
  "$ALIGNED_APK"

echo "Verifying APK signature..."
"$BUILD_TOOLS/apksigner" verify --verbose "$FINAL_APK" | head -n 6
ls -lh "$FINAL_APK"
