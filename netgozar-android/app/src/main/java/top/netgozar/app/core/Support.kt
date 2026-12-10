package top.netgozar.app.core

/**
 * مقصد دکمه‌های پشتیبانی و دانلود.
 *
 * پشتیبانی فقط از یک صفحه باز می‌شود و هر دو دکمهٔ آن به ربات می‌روند:
 * تلگرام به ربات @netgozar_topbot و بله به ربات بله. لینک خام گفتگو
 * هیچ‌جا به‌عنوان متن نمایش داده نمی‌شود؛ فقط دکمه.
 */
object Support {
    /** ربات تلگرام پشتیبانی */
    const val TELEGRAM_USER = "netgozar_topbot"

    /** ربات بله؛ اگر پنل آدرس دیگری بدهد همان استفاده می‌شود */
    const val BALE_BOT = "https://ble.ir/netgozarbot"

    fun telegram(info: Api.SiteInfo): String {
        val raw = info.telegram.trim()
        if (raw.startsWith("http", true) && raw.contains("t.me", true)) return raw
        return "https://t.me/$TELEGRAM_USER"
    }

    fun bale(info: Api.SiteInfo): String {
        val raw = info.botLink.trim()
        return if (raw.startsWith("http", true)) raw else BALE_BOT
    }

    /** نسخهٔ ویندوز از پنل؛ خالی یعنی اعلام نشده */
    fun windowsVersion(info: Api.SiteInfo): String = info.winVersion.trim().removePrefix("v")

    fun windowsUrl(info: Api.SiteInfo): String = info.winUrl.trim()

    /**
     * نسخهٔ اندروید. پنل گاهی نسخهٔ ویندوز را در همین بلوک می‌گذارد و
     * نسخهٔ اندروید همیشه ۳ و بالاتر است، پس فقط همان‌ها پذیرفته می‌شوند.
     */
    fun androidVersion(info: Api.SiteInfo, installed: String): String {
        val v = info.androidVersion.trim().removePrefix("v")
        val major = v.substringBefore('.').toIntOrNull() ?: 0
        return if (major >= 3) v else installed
    }

    /** لینک مستقیم APK؛ اگر پنل لینک درست بدهد همان، وگرنه نسخهٔ رسمی گیت‌هاب */
    fun androidUrl(info: Api.SiteInfo, version: String, arm64: Boolean): String {
        val direct = (if (arm64) info.androidArm64 else info.androidArm32).trim()
        if (direct.endsWith(".apk", true)) return direct
        val v = version.trim().removePrefix("v")
        return "https://github.com/hadinet1400/netgozar-android/releases/download/v$v/" +
            "NetGozar-$v-arm" + if (arm64) "64.apk" else "32.apk"
    }
}
