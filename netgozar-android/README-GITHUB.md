# ساخت APK روی گیت‌هاب

نه Android Studio لازم است، نه SDK، نه VPN روی کامپیوتر.

---

## دو چیدمان ممکن — اول مشخص کنید کدام است

در ترمینال مخزن این را بزنید:

```bash
ls
```

**اگر `settings.gradle.kts` و `ci-build.sh` را مستقیم دیدید** → محتوای پروژه در ریشهٔ مخزن است (چیدمان ۲).
**اگر فقط پوشهٔ `netgozar-android` را دیدید** → چیدمان ۱.

برای اطمینان:

```bash
find . -name ci-build.sh -not -path './.git/*'
```

---

## روش ۱ — گیت‌هاب خودش APK را می‌سازد (پیشنهادی، بدون ترمینال)

1. در مخزن تب **Actions** را باز کنید.
2. اگر خالی بود یعنی پوشهٔ `.github` آپلود نشده — بروید سراغ بخش
   «ساخت دستی فایل workflow» پایین همین صفحه.
3. روی **Build APK** → **Run workflow** بزنید (یا فقط یک commit جدید بزنید).
4. روی اجرای زرد کلیک کنید و ۵ تا ۸ دقیقه صبر کنید.
5. پایین صفحه بخش **Artifacts** → `NetGozar-Android-APK` را دانلود کنید.
6. فایل zip را باز کنید؛ `app-debug.apk` داخلش است. روی گوشی نصب کنید.

---

## روش ۲ — Codespaces (ترمینال در مرورگر)

در ترمینال Codespaces، **بسته به چیدمان**:

```bash
# چیدمان ۲: پروژه در ریشه است
bash ci-build.sh

# چیدمان ۱: پروژه داخل پوشه است
bash netgozar-android/ci-build.sh
```

اسکریپت خودش چیدمان را تشخیص می‌دهد، پس اگر مسیر را اشتباه بزنید هم
می‌گردد و پروژه را پیدا می‌کند.

بعد از پایان:

- چیدمان ۲ → `app/build/outputs/apk/debug/app-debug.apk`
- چیدمان ۱ → `netgozar-android/app/build/outputs/apk/debug/app-debug.apk`

روی فایل راست‌کلیک → **Download**.

---

## ساخت دستی فایل workflow

1. در مخزن: **Add file** → **Create new file**.
2. در کادر نام دقیقاً این را بنویسید (با اسلش): `.github/workflows/android.yml`
3. محتوای فایل `.github/workflows/android.yml` این پروژه را کامل در آن
   جای‌گذاری کنید.
4. **Commit changes** → بیلد خودش شروع می‌شود.

---

## چرا روی گوشی (CodeAssist و مشابه) نمی‌شود؟

آن برنامه‌ها مخزن‌های Gradle و بسته‌های AndroidX/Compose را کامل دانلود
نمی‌کنند و SDK هم همراهشان نیست؛ برای همین خطای «dependencies couldn't be
resolved» می‌دهند. این پروژه به JDK 17، Android SDK 34 و حدود ۱ گیگ دانلود
وابستگی نیاز دارد.
