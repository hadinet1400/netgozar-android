package top.netgozar.app.core

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import org.json.JSONObject
import top.netgozar.app.BuildConfig
import java.util.Locale
import java.util.UUID

/**
 * آمار نصب ناشناس.
 *
 * چه چیزی فرستاده می‌شود: یک شناسهٔ تصادفی که همین‌جا ساخته می‌شود (نه
 * ANDROID_ID، نه IMEI، نه شماره)، نسخهٔ برنامه، نسخهٔ اندروید، دستهٔ حافظه
 * (سبک/متوسط/قوی)، زبان و نام بستهٔ فروشگاهی که برنامه را نصب کرده است.
 *
 * چه چیزی فرستاده نمی‌شود: مدل دستگاه، نام، شماره، ایمیل، سریال، آیدی
 * تبلیغاتی، موقعیت و آدرس IP. سرور هم ستون IP ندارد.
 *
 * رفتار: کاملاً بی‌صدا و بی‌اثر. روی رشتهٔ پس‌زمینه اجرا می‌شود، حداکثر هر
 * ۱۲ ساعت یک بار، هیچ خطایی به کاربر نشان نمی‌دهد و اگر شبکه نبود فقط
 * بعداً دوباره تلاش می‌کند. خاموش‌کردنش هم چیزی از کار برنامه کم نمی‌کند.
 */
object InstallStats {
    private const val KEY_ID = "install_id"
    private const val KEY_LAST = "install_last_sent"
    private const val KEY_FAILS = "install_fails"
    private const val INTERVAL_MS = 12L * 60 * 60 * 1000
    private const val MAX_FAILS = 3

    /** شناسهٔ تصادفی نصب؛ یک بار ساخته و تا حذف برنامه ثابت می‌ماند */
    fun id(ctx: Context): String {
        val sp = Prefs.raw()
        val cur = sp.getString(KEY_ID, "").orEmpty()
        if (cur.isNotEmpty()) return cur
        val fresh = UUID.randomUUID().toString()
        sp.edit().putString(KEY_ID, fresh).apply()
        return fresh
    }

    private fun deviceClass(ctx: Context): String {
        return try {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val gb = mi.totalMem / (1024.0 * 1024.0 * 1024.0)
            when {
                gb < 2.5 -> "low"
                gb < 5.0 -> "mid"
                else -> "high"
            }
        } catch (_: Throwable) { "" }
    }

    /** فروشگاه نصب‌کننده: مایکت، بازار، پلی یا نصب مستقیم */
    fun channel(ctx: Context): String {
        val pkg = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ctx.packageManager.getInstallSourceInfo(ctx.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                ctx.packageManager.getInstallerPackageName(ctx.packageName)
            }
        } catch (_: Throwable) { null }
        return when (pkg) {
            null, "" -> "direct"
            "com.myket.store" -> "myket"
            "com.farsitel.bazaar", "ir.mservices.market" -> "bazaar"
            "com.android.vending" -> "play"
            else -> pkg.replace(Regex("[^A-Za-z0-9._-]"), "").take(32).ifEmpty { "other" }
        }
    }

    /**
     * ارسال آمار در صورت رسیدن بازهٔ زمانی. هرگز روی رشتهٔ اصلی صدا زده نشود
     * و هرگز استثنا نمی‌دهد.
     */
    fun track(ctx: Context) {
        try {
            val sp = Prefs.raw()
            val now = System.currentTimeMillis()
            val last = sp.getLong(KEY_LAST, 0L)
            if (last > 0 && now - last < INTERVAL_MS) return
            if (sp.getInt(KEY_FAILS, 0) >= MAX_FAILS) return

            val payload = JSONObject().apply {
                put("install_id", id(ctx))
                put("platform", "android")
                put("version", BuildConfig.VERSION_NAME)
                put("version_code", BuildConfig.VERSION_CODE)
                put("os", Build.VERSION.RELEASE.orEmpty())
                put("device_class", deviceClass(ctx))
                put("locale", Locale.getDefault().language)
                put("channel", channel(ctx))
            }
            Thread {
                try {
                    val res = Net.call(Api.route("install.php"), "POST", payload.toString(), 10000)
                    if (res.ok) {
                        sp.edit().putLong(KEY_LAST, now).putInt(KEY_FAILS, 0).apply()
                    } else {
                        sp.edit().putInt(KEY_FAILS, sp.getInt(KEY_FAILS, 0) + 1).apply()
                    }
                } catch (_: Throwable) { }
            }.apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
        } catch (_: Throwable) { }
    }
}
