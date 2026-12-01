#!/usr/bin/env bash
# این اسکریپت فایل بیلد خودکار گیت‌هاب را می‌سازد و commit می‌کند.
# اجرا:  bash setup-ci.sh
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

# ریشهٔ مخزن را پیدا کن (جایی که .git هست)
REPO="$ROOT"
while [ "$REPO" != "/" ] && [ ! -d "$REPO/.git" ]; do
  REPO="$(dirname "$REPO")"
done
if [ ! -d "$REPO/.git" ]; then
  echo "این پوشه داخل یک مخزن گیت نیست." >&2
  exit 1
fi

# مسیر پروژه نسبت به ریشهٔ مخزن
REL="${ROOT#$REPO}"
REL="${REL#/}"
[ -z "$REL" ] && REL="."

WF="$REPO/.github/workflows/android.yml"
mkdir -p "$(dirname "$WF")"

cat > "$WF" <<'YAML'
name: Build APK

on:
  push:
    branches: [ main, master ]
  workflow_dispatch:

jobs:
  apk:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - name: Locate project
        id: find
        run: |
          if [ -f netgozar-android/settings.gradle.kts ]; then
            echo "dir=netgozar-android" >> "$GITHUB_OUTPUT"
          elif [ -f settings.gradle.kts ]; then
            echo "dir=." >> "$GITHUB_OUTPUT"
          else
            echo "no project folder; unzipping"
            unzip -q -o NetGozar-Android*.zip 'netgozar-android/*' -d .
            echo "dir=netgozar-android" >> "$GITHUB_OUTPUT"
          fi
          ls -la

      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Build
        run: bash "${{ steps.find.outputs.dir }}/ci-build.sh"

      - uses: actions/upload-artifact@v4
        with:
          name: NetGozar-Android-APK
          path: ${{ steps.find.outputs.dir }}/app/build/outputs/apk/debug/*.apk
          if-no-files-found: error
YAML

chmod +x "$ROOT/ci-build.sh" 2>/dev/null || true
# gradlew باید اجرایی باشد، وگرنه روی لینوکس بیلد نمی‌شود
[ -f "$ROOT/gradlew" ] && chmod +x "$ROOT/gradlew"

printf '* text=auto\n*.sh text eol=lf\n*.bat text eol=crlf\n*.jar binary\n*.aar binary\ngradlew text eol=lf\n' > "$REPO/.gitattributes"

echo "ساخته شد: $WF"
echo
echo "حالا این دو دستور را بزنید:"
echo "  git add -A"
echo "  git commit -m \"add android build workflow\" && git push"
echo
echo "بعد از push، تب Actions در گیت‌هاب بیلد را شروع می‌کند."
