# NetGozar — نسخهٔ اندروید

این پوشه **کاملاً مستقل** از نسخهٔ ویندوز (`../netgozar-app`) است. هیچ فایلی بین این دو
پوشه مشترک نیست، وابستگی مشترکی هم ندارند. پس هر دو نسخه می‌توانند جداگانه و هم‌زمان
منتشر و به‌روز شوند؛ تغییر در یکی، دیگری را نمی‌شکند.

| نسخه | پوشه | خروجی |
| --- | --- | --- |
| ویندوز | `netgozar-app/` | نصب‌کنندهٔ Electron |
| اندروید | `netgozar-android/` | فایل APK / AAB |

---

## ۱) پیش‌نیازها

- **Android Studio** نسخهٔ Koala (2024.1.1) یا جدیدتر — پیشنهاد ما برای ساخت و امضا.
- **JDK 17** (همراه Android Studio هست).
- **Android SDK Platform 34** و **Build-Tools 34**.

اگر با VS Code کار می‌کنید، افزونهٔ **Extension Pack for Java** و **Gradle for Java**
(ناشر: Microsoft) را نصب کنید. ساخت APK با VS Code فقط از راه ترمینال و Gradle ممکن است
(Android Studio برای امضا و اجرا راحت‌تر است).

### ویندوز ۱۰ — ساده‌ترین راه: یک فایل bat

فایل `build-android.bat` کنار پروژه هست. کافی است:

1. بستهٔ `NetGozar-Android-1.6.5.zip` را در یک پوشه خالی باز کنید
   (یا فقط همین فایل bat و همان zip را کنار هم بگذارید).
2. روی `build-android.bat` دوبار کلیک کنید (یا در cmd همان پوشه اجرا کنید).

اسکریپت خودش JDK 17، Android SDK 34 و هستهٔ Xray را داخل پوشهٔ `ng-build`
دانلود می‌کند، `local.properties` را می‌سازد و APK را می‌سازد. هیچ چیزی در
Program Files یا PATH نوشته نمی‌شود و اجرای دوباره، کارهای انجام‌شده را رد می‌کند.

خروجی: `ng-build\netgozar-android\app\build\outputs\apk\debug\app-debug.apk`

اگر دانلود `dl.google.com` یا `services.gradle.org` بسته بود، اسکریپت خودش پیام روشن
می‌دهد؛ یا VPN را روشن کنید و دوباره اجرا کنید، یا فایل
`cmdtools.zip` (از صفحهٔ Command-line tools اندروید) را کنار bat بگذارید.

### یک دستور برای همه‌چیز (پیشنهادی)

اگر نمی‌خواهی مرحله‌به‌مرحله بروی، همین یکی کافی است:

```
cd /d "C:\Users\hadi\Desktop\NetGozar-Android\netgozar-android"
build-now.bat
```

یا اگر SDK را از قبل داری:

```
build-now.bat "C:\Users\hadi\Downloads\Compressed\Android.SDK.Release.26.1.1.Win"
```

این اسکریپت به ترتیب: JDK 17 را پیدا یا نصب می‌کند، SDK را پیدا می‌کند، فقط
اجزای کم را نصب می‌کند، هستهٔ Xray را چک می‌کند، `local.properties` را می‌نویسد
و در آخر APK را می‌سازد. اگر مسیر SDK پیدا نشد، یک بار از تو می‌پرسد.

در VS Code هم: `Ctrl+Shift+B` (کار پیش‌فرض) → **NetGozar: همه‌چیز با هم (چک + بیلد)**.

### اگر SDK قدیمی (مثل Android.SDK.Release.26.1.1) دارید

بستهٔ `26.1.1` فقط پوشهٔ `tools` دارد و **پلتفرم ۳۴ را ندارد**؛ برای بیلد کافی نیست.
دو راه:

- `build-now.bat` خودش این را تشخیص می‌دهد و اگر `sdkmanager` قدیمی کار نکند،
  اجزای لازم را **مستقیم** دانلود و در `ng-build\android-sdk` می‌چیند.
- یا جدا اجرا کنید: `fetch-sdk-zips.bat` (فقط platform 34 و build-tools 34 و
  platform-tools را می‌گیرد و `local.properties` را می‌نویسد).

در VS Code: **NetGozar: دانلود مستقیم اجزای SDK**.

### اگر SDK را از قبل دانلود کرده‌اید

اگر پوشه‌ای مثل `Android.SDK.Release.26.1.1.Win` دارید، لازم نیست دوباره دانلود کنید:

- در VS Code: `Ctrl+Shift+P` → **Run Task** → **NetGozar: 0) استفاده از SDK دانلودشده**
  و مسیر پوشه را بدهید.
- یا در ترمینال: `use-local-sdk.bat "C:\Users\hadi\Downloads\Compressed\Android.SDK.Release.26.1.1.Win"`

اسکریپت خودش `platforms\android-34\android.jar` را پیدا می‌کند. اگر پوشه فقط `tools`
داشته باشد و آن هم `sdkmanager` داشته باشد، اجزای کم را با پروکسی VPN نصب می‌کند.
اگر هم کامل نباشد و راهی برای نصب نداشته باشد، دقیقاً می‌گوید چه چیزی کم است.

### ویندوز — با VS Code در سه کلیک

پوشهٔ `netgozar-android` را در VS Code باز کنید (`File → Open Folder`). تنظیمات
`.vscode/tasks.json` از قبل داخل پروژه است، پس لازم نیست چیزی تایپ کنید:

1. `Ctrl+Shift+P` → تایپ کنید **Run Task** → انتخاب
   **NetGozar: 1) نصب Android SDK**
   (اگر VPN پورت محلی دارد، قبلش در ترمینال VS Code بزنید:
   `set NG_PROXY_HOST=127.0.0.1` و `set NG_PROXY_PORT=10809` — پیش‌فرض همین است)
2. بعد **NetGozar: 2) ساخت APK** را اجرا کنید (`Ctrl+Shift+B` هم همان است).
3. با **NetGozar: 3) باز کردن پوشهٔ خروجی** فایل نصب را بردارید.

اگر مرحلهٔ ۱ خطای دانلود داد، یعنی پروکسی به `dl.google.com` نمی‌رسد؛ VPN را در
حالت سیستم‌پروکسی یا TUN بگذارید و دوباره همان کار را اجرا کنید.

### ویندوز ۱۰ — نصب ابزارها بدون Android Studio

۱. **JDK 17** را نصب کنید (Temurin 17 یا Microsoft OpenJDK 17). بعد متغیر محیطی بسازید:

```
JAVA_HOME = C:\Program Files\Eclipse Adoptium\jdk-17...
```

و `%JAVA_HOME%\bin` را به `Path` اضافه کنید. بررسی: `java -version` باید ۱۷ را نشان دهد.

۲. **Android Command-Line Tools** را از صفحهٔ رسمی اندروید بگیرید
(`commandlinetools-win-..._latest.zip`) و طوری باز کنید که مسیر زیر درست شود:

```
C:\Android\sdk\cmdline-tools\latest\bin\sdkmanager.bat
```

۳. در `cmd` اجزای لازم را نصب و پروانه‌ها را تأیید کنید:

```
set ANDROID_HOME=C:\Android\sdk
%ANDROID_HOME%\cmdline-tools\latest\bin\sdkmanager.bat --licenses
%ANDROID_HOME%\cmdline-tools\latest\bin\sdkmanager.bat "platform-tools" "platforms;android-34" "build-tools;34.0.0"
```

`ANDROID_HOME` را هم به‌صورت متغیر دائمی ویندوز ثبت کنید.

۴. بستهٔ `NetGozar-Android-1.6.5.zip` را از حالت فشرده دربیاورید (این نسخه هستهٔ
`libxray.aar` را هم دارد)، پوشهٔ `netgozar-android` را در VS Code باز کنید و در
ترمینال بزنید:

```
gradlew.bat assembleDebug
```

۵. خروجی: `app\build\outputs\apk\debug\app-debug.apk`

> اگر Gradle نتوانست وابستگی‌ها را از `dl.google.com` و `services.gradle.org` دانلود کند،
> مشکل شبکه است نه کد (همان خطای «dependencies couldn't be resolved»). در آن حالت
> از بیلد ابری GitHub Actions استفاده کنید.


---

## ۲) هستهٔ اتصال — از قبل داخل پروژه است

هستهٔ Xray در فایل زیر همراه پروژه است و نیازی به هیچ کار اضافه‌ای نیست:

```
app/libs/libxray.aar      (نسخهٔ v26.11.9 — از مخزن رسمی libXray)
```

برای **به‌روزرسانی** بعدی هسته: آخرین فایل `libxray-android.zip` را از صفحهٔ
Releases مخزن `XTLS/libXray` بگیرید، `libXray.aar` داخلش را روی همین فایل جای‌گذاری کنید
و دوباره بیلد بگیرید.

> اگر روی شبیه‌ساز x86_64 تست می‌کنید، در `app/build.gradle.kts` مقدار
> `abiFilters` را به `listOf("arm64-v8a", "armeabi-v7a", "x86_64")` تغییر دهید.

## ۳) بیلد

### Android Studio
1. `File → Open` و انتخاب پوشهٔ `netgozar-android`.
2. صبر کنید تا Gradle Sync تمام شود (اولین بار وابستگی‌ها دانلود می‌شوند).
3. برای تست: `Run ▶` روی گوشی یا شبیه‌ساز.
4. برای خروجی: `Build → Build Bundle(s) / APK(s) → Build APK(s)`.
   فایل در `app/build/outputs/apk/debug/app-debug.apk` ساخته می‌شود.

### خط فرمان
Gradle Wrapper همراه پروژه هست؛ فقط JDK 17 لازم است:

```bash
cd netgozar-android
./gradlew assembleDebug      # ویندوز: gradlew.bat assembleDebug
```

اولین اجرا Gradle و وابستگی‌ها را دانلود می‌کند (چند دقیقه). خروجی:
`app/build/outputs/apk/debug/app-debug.apk`.

اگر `./gradlew` اجازهٔ اجرا نداشت: `chmod +x gradlew`.

### بیلد ابری با GitHub Actions (بدون نصب چیزی)
اگر Android Studio نداری، فایل `.github/workflows/android.yml` در ریشهٔ همین مخزن
کار را انجام می‌دهد:

1. کل پروژه (پوشهٔ `netgozar-android` و پوشهٔ `.github`) را در یک مخزن GitHub بگذار و push کن.
2. در GitHub → تب **Actions** → ورک‌فلوی **Build APK** → **Run workflow**.
3. بعد از چند دقیقه، در همان صفحهٔ اجرا بخش **Artifacts** → `NetGozar-Android-APK` را دانلود کن.
4. فایل `app-debug.apk` داخل بسته، روی گوشی نصب می‌شود.

مخزن می‌تواند خصوصی باشد؛ Actions برای مخزن‌های خصوصی هم رایگان است.

> **چرا Code Assist روی گوشی جواب نمی‌دهد؟** خطای
> «dependencies couldn't be resolved / Couldn't download from the configured repositories»
> یعنی برنامه نتوانسته کتابخانه‌های اندروید را از Google دانلود کند (دسترسی شبکه یا حافظه).
> بیلد این پروژه روی گوشی خیلی سنگین است (Compose + Android SDK + هستهٔ بومی) و
> عملاً نتیجه نمی‌دهد؛ از Android Studio یا بیلد ابری استفاده کن.

---

## ۴) امضای نسخهٔ انتشار (Release)

کلید بسازید:
```bash
keytool -genkeypair -v -keystore netgozar-release.jks -alias netgozar \
  -keyalg RSA -keysize 2048 -validity 10000
```

فایل `keystore.properties` را کنار `settings.gradle.kts` بسازید (این فایل را هرگز منتشر نکنید):
```properties
storeFile=../netgozar-release.jks
storePassword=...
keyAlias=netgozar
keyPassword=...
```

در پایان `app/build.gradle.kts` (بیرون بلوک `android`، در بالای فایل هم مجاز است) اضافه کنید:
```kotlin
val ksProps = java.util.Properties()
val ksFile = rootProject.file("keystore.properties")
if (ksFile.exists()) ksProps.load(ksFile.inputStream())

android {
    signingConfigs {
        if (ksFile.exists()) {
            create("release") {
                storeFile = file(ksProps["storeFile"] as String)
                storePassword = ksProps["storePassword"] as String
                keyAlias = ksProps["keyAlias"] as String
                keyPassword = ksProps["keyPassword"] as String
            }
        }
    }
    buildTypes {
        release {
            if (ksFile.exists()) signingConfig = signingConfigs.getByName("release")
        }
    }
}
```

سپس `gradle assembleRelease` و خروجی در `app/build/outputs/apk/release/`.
برای گوگل‌پلی: `Build → Generate Signed Bundle / APK → Android App Bundle`.

---

## ۵) چه چیزی داخل برنامه هست (نسخهٔ ۱.۷.۰)

- **ظاهر یکسان با نسخهٔ ویندوز**: همان پالت «Signal Room»، کارت‌های گرادیانی با نوار فیروزه‌ای،
  حلقهٔ اتصال مداری، چیپ‌های وضعیت، فونت **Vazirmatn** و آیکون لانچر از همان لوگوی ویندوز.
- **اتصال**: دکمهٔ اصلی، آمار دانلود/آپلود، اعلان دائمی وضعیت، دکمهٔ قطع در اعلان.
- **سرورها**: دریافت از اشتراک، افزودن لینک دستی، **گروه‌بندی با ساخت/تغییر نام/حذف گروه**،
  جستجو، علاقه‌مندی، انتقال سرور بین گروه‌ها، پینگ همه، و **تست از داخل هسته**.
- **خرید و تمدید از داخل برنامه**: پلن‌ها، خرید حجم دلخواه، شمارهٔ کارت، ارسال عکس رسید از گالری،
  فهرست سفارش‌ها با وضعیت و کد پیگیری (همان `routes/app-order.php` نسخهٔ ویندوز).
- **اشتراک من**: فعال‌سازی سریال، حجم و مصرف، روز مانده، شناسهٔ دستگاه.
- **DNS**: ۲۸ ارائه‌دهنده در شش دسته (گیمینگ، ضدتحریم، اپراتور، عمومی، امن، خانوادگی)،
  جستجو، انتخاب سرور، حالت «از داخل تونل / دستی / بدون تغییر» و مسدودسازی QUIC.
- **مسیریابی**: حالت هوشمند (دامنه‌های `.ir` و `geosite:category-ir` مستقیم)، حالت سراسری،
  پریست تلگرام/یوتیوب/اینستاگرام/مسدودسازی تبلیغات و قوانین دستی (دامنه و رنج IP).
- **حالت بازی**: هشت بازی آماده + دامنه‌های دلخواه که مستقیم می‌روند تا پینگ پایین بماند.
- **عیب‌یابی**: بررسی مرحله‌ای (DNS، اتصال، TLS، پاسخ سرویس) با گزارش قابل‌کپی.
- **تست سرعت** و **گزارش‌های برنامه** (آخرین ۳۰۰ رویداد).
- **بروزرسانی**: بررسی نسخهٔ تازه از سایت یا `latest.json` و دکمهٔ دانلود.
- **اعلان‌ها**: همان اعلان‌های پنل، دوزبانه، با اعلان اندرویدی برای اعلان تازه.
- **زبان و تنظیمات**: فارسی/انگلیسی کامل با راست‌چین خودکار، اتصال خودکار، کیل‌سوییچ.
- **گزارش مصرف** هر ۲ دقیقه به `usage.php` (همان قرارداد نسخهٔ ویندوز).

## ۶) نکات امنیتی پیاده‌شده

- `usesCleartextTraffic=false` و `network_security_config` — هیچ درخواست HTTP ساده مجاز نیست.
- پشتیبان‌گیری ابری خاموش (`allowBackup=false` + `dataExtractionRules`).
- سریال و شناسهٔ دستگاه فقط در حافظهٔ خصوصی برنامه ذخیره می‌شود.
- ترافیک خود برنامه از تونل مستثنی است (`addDisallowedApplication`) تا حلقهٔ شبکه ایجاد نشود.
- هیچ متن فنی (آدرس سرویس، IP، نام فایل) به کاربر نشان داده نمی‌شود؛ پیام‌ها کاربری هستند.

## ۷) عیب‌یابی

| نشانه | علت | راه‌حل |
| --- | --- | --- |
| «هستهٔ اتصال با این دستگاه سازگار نیست» | معماری دستگاه پشتیبانی نمی‌شود | `abiFilters` را در `app/build.gradle.kts` بررسی کنید |
| دکمهٔ اتصال چیزی نمی‌کند | اجازهٔ VPN داده نشده | پیام اندروید را تأیید کنید |
| سریال فعال نمی‌شود | اینترنت یا آدرس سایت | تنظیمات → «آزمایش ارتباط با سایت» |
| «سریال روی دستگاه دیگری فعال است» | قفل دستگاه در سایت | از پشتیبانی بخواهید دستگاه را آزاد کند |
| اعلان نمی‌آید | اجازهٔ اعلان رد شده | تنظیمات اندروید → برنامه → اعلان‌ها |

## ۸) فونت و آیکون

فونت **Vazirmatn** (پروانهٔ SIL OFL 1.1) در `app/src/main/res/font/` همراه پروژه است؛
متن پروانه در `app/src/main/assets/OFL-Vazirmatn.txt` آمده. آیکون برنامه از همان
لوگوی نسخهٔ ویندوز ساخته شده تا دو نسخه یک برند دیده شوند.

## ۹) ساختار پوشه‌ها

```
netgozar-android/
├─ build.gradle.kts / settings.gradle.kts / gradle.properties
├─ app/
│	├─ build.gradle.kts / proguard-rules.pro
│	├─ libs/libxray.aar         ← هستهٔ Xray (همراه پروژه)
│	└─ src/main/
│		├─ AndroidManifest.xml
│		├─ java/top/netgozar/app/
│		│	├─ MainActivity.kt / NgApp.kt
│		│	├─ core/   (Model, Prefs, Net, Api, Links, AppState, Lang)
│		│	├─ vpn/    (TunnelService, XrayEngine, XrayConfig, VpnState)
│		│	└─ ui/     (Theme, App, Home, Servers, Account, Notices, Settings)
│		└─ res/     (values fa / values-en, font, xml, drawable, mipmap)
```
