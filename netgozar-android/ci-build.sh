#!/usr/bin/env bash
# ساخت APK روی گیت‌هاب یا هر لینوکس — بدون نیاز به Android Studio یا SDK از قبل
# این اسکریپت هر دو چیدمان را می‌شناسد:
#   ۱) پروژه داخل پوشهٔ netgozar-android است
#   ۲) محتوای پروژه مستقیم در ریشهٔ مخزن است
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

find_project() {
  local d
  for d in "$HERE" "$HERE/netgozar-android" "$HERE/.." "$PWD" "$PWD/netgozar-android"; do
    if [ -f "$d/settings.gradle.kts" ] && [ -f "$d/gradlew" ]; then
      (cd "$d" && pwd)
      return 0
    fi
  done
  return 1
}

if ! PROJ="$(find_project)"; then
  echo "پروژه پیدا نشد. این اسکریپت باید کنار settings.gradle.kts باشد." >&2
  echo "پوشهٔ فعلی: $PWD" >&2
  echo "محتوای این پوشه:" >&2
  ls -la >&2
  exit 1
fi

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
  rm -rf /tmp/cmdline && mkdir -p /tmp/cmdline
  GOT=""
  for V in 13114758 12700392 12266719 11076708 10406996 9477386; do
    if curl -L --fail --retry 2 -o /tmp/cmdline.zip \
      "https://dl.google.com/android/repository/commandlinetools-linux-${V}_latest.zip"; then
      GOT="$V"
      break
    fi
  done
  if [ -z "$GOT" ]; then
    echo "sdk: could not download command-line tools" >&2
    exit 1
  fi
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
TASK="${1:-assembleDebug}"
echo "build: $TASK"
chmod +x gradlew
# سرور Maven گاهی درخواست‌ها را موقتاً محدود می‌کند (429 Too Many Requests).
# چند تلاش مجدد با فاصله، این خطای گذرا را می‌پوشاند؛ خطای واقعی کد در
# هر سه تلاش شکست می‌خورد و همان‌جا با خروج غیرصفر گزارش می‌شود.
ok=0
for try in 1 2 3; do
  echo "build attempt $try of 3"
  if ./gradlew "$TASK" --no-daemon --stacktrace; then
    ok=1
    break
  fi
  echo "attempt $try failed"
  [ "$try" = "3" ] || sleep 30
done
if [ "$ok" != "1" ]; then
  echo "build failed after 3 attempts" >&2
  exit 1
fi

echo
echo "===== APK ====="
find app/build/outputs/apk -name '*.apk' -exec ls -lh {} \;
