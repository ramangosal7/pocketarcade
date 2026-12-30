#!/usr/bin/env bash
# Build Pocket Arcade APK using Android SDK build-tools (no Gradle needed).
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
# Auto-detect newest build-tools / platform so the same script works on
# local machines and GitHub Actions runners alike.
BUILD_TOOLS="$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)"
PLATFORM="$(ls -d "$SDK"/platforms/android-* | sort -V | tail -1)/android.jar"
AAPT2="$BUILD_TOOLS/aapt2"
D8="$BUILD_TOOLS/d8"
APKSIGNER="$BUILD_TOOLS/apksigner"

OUT="build"
rm -rf "$OUT"
mkdir -p "$OUT/compiled" "$OUT/classes" "$OUT/gen"

echo "== 1. Launcher icon + sounds =="
python3 tools/make_icon.py
python3 tools/make_sounds.py

echo "== 2. Compile resources =="
"$AAPT2" compile --dir app/src/main/res -o "$OUT/compiled/res.zip"

echo "== 3. Link APK =="
"$AAPT2" link \
  -o "$OUT/app-unsigned.apk" \
  -I "$PLATFORM" \
  --manifest app/src/main/AndroidManifest.xml \
  "$OUT/compiled/res.zip" \
  --java "$OUT/gen" \
  --auto-add-overlay

echo "== 4. Compile Java =="
javac --release 17 \
  -classpath "$PLATFORM" \
  -d "$OUT/classes" \
  "$OUT/gen/io/github/ramangosal7/pocketarcade/R.java" \
  app/src/main/java/io/github/ramangosal7/pocketarcade/*.java

echo "== 5. Dex =="
"$D8" --release --min-api 24 \
  --lib "$PLATFORM" \
  --output "$OUT" \
  $(find "$OUT/classes" -name '*.class')

echo "== 6. Add dex to APK =="
python3 - "$OUT/app-unsigned.apk" "$OUT/classes.dex" <<'EOF'
import sys, zipfile
apk, dex = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(apk, "a") as z:
    z.write(dex, "classes.dex")
EOF

echo "== 7. Align + sign =="
"$BUILD_TOOLS/zipalign" -f 4 "$OUT/app-unsigned.apk" "$OUT/app-aligned.apk"

KS="tools/debug.keystore"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -storepass android \
    -keypass android -alias androiddebugkey \
    -dname "CN=Android Debug,O=Android,C=US" \
    -keyalg RSA -keysize 2048 -validity 10000
fi
"$APKSIGNER" sign --ks "$KS" --ks-pass pass:android \
  --key-pass pass:android --ks-key-alias androiddebugkey \
  --out "$OUT/PocketArcade.apk" "$OUT/app-aligned.apk"

"$APKSIGNER" verify "$OUT/PocketArcade.apk" && echo "OK: $OUT/PocketArcade.apk"