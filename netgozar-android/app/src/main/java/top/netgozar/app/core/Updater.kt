package top.netgozar.app.core

import org.json.JSONObject

/**
 * بررسی نسخهٔ تازه از سایت. همان فایل `latest.json` نسخهٔ ویندوز را می‌خواند،
 * ولی اگر سایت فقط `app-config.php` را بدهد، از آن هم استفاده می‌کند.
 * هیچ‌وقت خودکار نصب نمی‌کند؛ فقط لینک دانلود را نشان می‌دهد.
 */
object Updater {
    data class Info(val version: String, val notes: String, val url: String, val available: Boolean)

    fun check(current: String): Info {
        // ۱) نسخهٔ سایت
        runCatching {
            val (res, obj) = Api.callRoute("app-version.php", "GET", null, 10000)
            if (res.error.isEmpty() && obj != null) {
                val v = obj.optString("version", "")
                if (v.isNotBlank()) return build(current, v, obj.optString("notes", ""), obj.optString("url", ""))
            }
        }
        // ۲) فایل استاتیک
        runCatching {
            for (u in listOf(
                Api.base().substringBefore("/netgozar-api") + "/latest.json",
                Api.base() + "/latest.json"
            )) {
                val r = Net.call(u, "GET", null, 10000)
                if (r.error.isEmpty() && r.status in 200..299) {
                    val o = JSONObject(r.body)
                    val v = o.optString("version", o.optString("android", ""))
                    if (v.isNotBlank()) {
                        return build(current, v, o.optString("notes", ""), o.optString("android_url", o.optString("url", "")))
                    }
                }
            }
        }
        // ۳) پیکربندی برنامه (بلوک android که پنل سایت می‌دهد)
        runCatching {
            val (res, obj) = Api.callRoute("app-config.php", "GET", null, 10000)
            if (res.error.isEmpty() && obj != null) {
                val a = obj.optJSONObject("android")
                if (a != null) {
                    val v = a.optString("version", "")
                    if (v.isNotBlank()) {
                        // لینک مناسب همین گوشی: ۶۴ بیتی یا ۳۲ بیتی
                        val arm64 = android.os.Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()
                        val direct = if (arm64) a.optString("arm64", "") else a.optString("arm32", "")
                        // فقط فایل اندروید پذیرفته می‌شود؛ اگر لینک exe بود، خالی می‌ماند
                        val fallback = a.optString("url", "")
                        val url = direct.ifBlank {
                            if (fallback.endsWith(".apk", true)) fallback
                            else a.optString("arm64", a.optString("arm32", ""))
                        }
                        return build(current, v, a.optString("notes", ""), url)
                    }
                }
                val v = obj.optString("androidVersion", obj.optString("appVersion", ""))
                if (v.isNotBlank()) {
                    return build(current, v, obj.optString("androidNotes", ""), obj.optString("androidUrl", ""))
                }
            }
        }
        return Info(current, "", "", false)
    }

    private fun build(current: String, latest: String, notes: String, url: String): Info {
        val newer = compare(latest, current) > 0
        return Info(latest.trim(), notes.trim(), url.trim(), newer)
    }

    /** مقایسهٔ نسخه‌ها به‌صورت عددی: «1.6.10» بزرگ‌تر از «1.6.9» */
    fun compare(a: String, b: String): Int {
        fun parts(s: String) = s.trim().removePrefix("v").split('.', '-', ' ')
            .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val x = parts(a); val y = parts(b)
        for (i in 0 until maxOf(x.size, y.size)) {
            val l = x.getOrElse(i) { 0 }
            val r = y.getOrElse(i) { 0 }
            if (l != r) return l.compareTo(r)
        }
        return 0
    }
}
