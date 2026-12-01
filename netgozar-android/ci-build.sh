#!/usr/bin/env bash
# ساخت APK روی گیت‌هاب یا هر لینوکس — بدون نیاز به Android Studio یا SDK از قبل
set -euo pipefail

PROJ="$(cd "$(dirname "$0")" && pwd)"
cd "$PROJ"
echo "project: $PROJ"

# ---------- 1) هستهٔ Xray ----------
if [ -s app/libs/libxray.aar ]; then
  echo "core: already present"
else
  echo "core: downloading"
  mkdir -p app/libs
  curl -L --fail --retry 3 -o /tmp/core.zip \
    https://github.com/XTLS/libXray/releases/download/v26.11.9/libxray-android.zip
  unzip -j -o /tmp/core.zip 'libxray-android/libXray.aar' -d app/libs
  mv app/libs/libXray.aar app/libs/libxray.aar
fi
ls -lh app/libs/

# ---------- 2) Android SDK ----------
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ] || [ ! -d "$SDK" ]; then
  SDK="$HOME/android-sdk"
  mkdir -p "$SDK"
fi
if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
  echo "sdk: installing command-line tools"
  curl -L --fail --retry 3 -o /tmp/cmdline.zip \
    https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
  rm -rf /tmp/cmdline && mkdir -p /tmp/cmdline
  unzip -q -o /tmp/cmdline.zip -d /tmp/cmdline
  mkdir -p "$SDK/cmdline-tools"
  rm -rf "$SDK/cmdline-tools/latest"
  mv /tmp/cmdline/cmdline-tools "$SDK/cmdline-tools/latest"
fi
export ANDROID_HOME="$SDK"
export ANDROID_SDK_ROOT="$SDK"
export PATH="$SDK/cmdline-tools/latest/bin:$SDK/platform-tools:$PATH"

if [ ! -f "$SDK/platforms/android-34/android.jar" ] || [ ! -d "$SDK/build-tools/34.0.0" ]; then
  echo "sdk: installing platform 34 and build-tools 34"
  yes | sdkmanager --licenses >/dev/null 2>&1 || true
  sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0" >/dev/null
fi
echo "sdk: $SDK"
echo "sdk.dir=$SDK" > local.properties

# ---------- 3) بیلد ----------
echo "build: assembleDebug"
chmod +x gradlew
./gradlew assembleDebug --no-daemon --stacktrace

echo
echo "===== APK ====="
ls -lh app/build/outputs/apk/debug/*.apk
