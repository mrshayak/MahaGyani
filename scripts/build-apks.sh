#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# MahaGyani — 1-Command Dual APK Builder (for GitHub Codespaces or Linux/macOS)
# Builds:
#   1. dist-apks/MahaGyani-Student.apk  (com.lumopus.mahagyani)
#   2. dist-apks/MahaGyani-Admin.apk    (com.lumopus.mahagyani.admin)
# ==============================================================================

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT_DIR="$ROOT_DIR/dist-apks"
mkdir -p "$OUT_DIR"

echo "==> [1/4] Checking Java 17 & Android SDK..."
if ! command -v java >/dev/null 2>&1; then
  echo "Installing OpenJDK 17..."
  sudo apt-get update -qq && sudo apt-get install -y -qq openjdk-17-jdk unzip curl
fi

export ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

if [ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]; then
  echo "Installing Android SDK Command-Line Tools..."
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  curl -fsSL "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip" -o /tmp/cmdline-tools.zip
  unzip -q -o /tmp/cmdline-tools.zip -d /tmp/ct
  mv /tmp/ct/cmdline-tools "$ANDROID_HOME/cmdline-tools/latest"
  rm -rf /tmp/cmdline-tools.zip /tmp/ct
fi

yes | sdkmanager --licenses >/dev/null 2>&1 || true
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0" "platforms;android-36" "platforms;android-37" >/dev/null || \
  sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0" "platforms;android-36" >/dev/null

# Helper: ensure debug keystore exists
ensure_keystore() {
  local ks="$1"
  if [ ! -f "$ks" ]; then
    keytool -genkeypair \
      -keystore "$ks" \
      -storepass android \
      -alias androiddebugkey \
      -keypass android \
      -keyalg RSA \
      -keysize 2048 \
      -validity 10000 \
      -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
  fi
}

echo "==> [2/4] Building Admin Console web bundle..."
cd "$ROOT_DIR/admin"
export VITE_SUPABASE_URL="${VITE_SUPABASE_URL:-https://dyyesfrhfmwjolgaoqar.supabase.co}"
export VITE_SUPABASE_ANON_KEY="${VITE_SUPABASE_ANON_KEY:-sb_publishable_JJ_sPmUPV-_xESA0oPivsw_RCBjzShX}"
npm ci --silent
npx vite build --base=/assets/www/
rm -rf "$ROOT_DIR/admin-android/app/src/main/assets/www"
mkdir -p "$ROOT_DIR/admin-android/app/src/main/assets/www"
cp -r dist/* "$ROOT_DIR/admin-android/app/src/main/assets/www/"

echo "==> [3/4] Building Admin Panel APK..."
cd "$ROOT_DIR/admin-android"
echo "sdk.dir=$ANDROID_HOME" > local.properties
ensure_keystore "$ROOT_DIR/admin-android/debug.keystore"
if [ ! -x ./gradlew ]; then
  if command -v gradle >/dev/null 2>&1; then
    gradle assembleDebug --no-daemon
  else
    curl -fsSL "https://services.gradle.org/distributions/gradle-8.11.1-bin.zip" -o /tmp/gradle.zip
    unzip -q -o /tmp/gradle.zip -d /tmp/g
    /tmp/g/gradle-8.11.1/bin/gradle assembleDebug --no-daemon
    rm -rf /tmp/gradle.zip /tmp/g
  fi
else
  ./gradlew assembleDebug --no-daemon
fi
cp app/build/outputs/apk/debug/app-debug.apk "$OUT_DIR/MahaGyani-Admin.apk"

echo "==> [4/4] Building Student App APK..."
cd "$ROOT_DIR/android"
echo "sdk.dir=$ANDROID_HOME" > local.properties
ensure_keystore "$ROOT_DIR/android/debug.keystore"
chmod +x ./gradlew
./gradlew assembleDebug --no-daemon
cp app/build/outputs/apk/debug/app-debug.apk "$OUT_DIR/MahaGyani-Student.apk"

echo ""
echo "======================================================"
echo " DONE! Both APKs are ready in: dist-apks/"
ls -lh "$OUT_DIR"
echo " Right-click either .apk in Codespaces Explorer -> Download"
echo "======================================================"
