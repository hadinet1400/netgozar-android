package top.netgozar.app.core

import org.json.JSONObject

/** یک سرور/کانفیگ که از لینک اشتراک یا لینک دستی ساخته می‌شود */
data class Server(
    var id: String = "",
    var name: String = "",
    var type: String = "vless",
    var address: String = "",
    var port: Int = 443,
    var uuid: String = "",
    var password: String = "",
    var method: String = "",
    var alterId: Int = 0,
    var network: String = "tcp",
    var security: String = "none",
    var sni: String = "",
    var host: String = "",
    var path: String = "",
    var fp: String = "chrome",
    var alpn: String = "",
    var headerType: String = "",
    var mode: String = "",
    var flow: String = "",
    var encryption: String = "none",
    var pbk: String = "",
    var sid: String = "",
    var spx: String = "",
    var allowInsecure: Boolean = false,
    var favorite: Boolean = false,
    var group: String = "",
    /** از لینک اشتراک آمده (با هر بار بروزرسانی جایگزین می‌شود) */
    var fromSub: Boolean = false,
    var raw: String = ""
) {
    fun key(): String = if (raw.isNotEmpty()) raw else "$type/$address/$port/$uuid$password"

    /**
     * پرکردن مقدارهای خالی/ناشناخته با پیش‌فرض معتبر.
     *
     * لینک‌های بعضی پنل‌ها پارامتر را خالی می‌فرستند (مثلاً `security=`)؛
     * همان مقدار خالی در کانفیگ می‌نشیند و هسته با «unknown security type»
     * آن را رد می‌کند. هم هنگام خواندن لینک و هم هنگام خواندن سرورهای
     * ذخیره‌شده این تابع صدا زده می‌شود تا سرورهای قبلی هم درست شوند.
     */
    fun normalize(): Server {
        type = type.trim().lowercase().ifBlank { "vless" }
        network = network.trim().lowercase().ifBlank { "tcp" }
        security = security.trim().lowercase()
        if (security != "tls" && security != "reality" && security != "none") {
            security = when {
                pbk.isNotBlank() -> "reality"
                type == "trojan" -> "tls"
                else -> "none"
            }
        }
        if (pbk.isNotBlank() && security == "tls") security = "reality"
        encryption = encryption.trim().ifBlank { "none" }
        fp = fp.trim().ifBlank { "chrome" }
        if (network != "tcp") flow = ""
        if (alterId < 0) alterId = 0
        return this
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("type", type)
        put("address", address); put("port", port)
        put("uuid", uuid); put("password", password); put("method", method)
        put("alterId", alterId); put("network", network); put("security", security)
        put("sni", sni); put("host", host); put("path", path); put("fp", fp)
        put("alpn", alpn); put("headerType", headerType); put("mode", mode)
        put("flow", flow); put("encryption", encryption)
        put("pbk", pbk); put("sid", sid); put("spx", spx)
        put("allowInsecure", allowInsecure); put("favorite", favorite)
        put("group", group); put("raw", raw); put("fromSub", fromSub)
    }

    companion object {
        fun fromJson(o: JSONObject): Server = Server(
            id = o.optString("id", ""),
            name = o.optString("name", ""),
            type = o.optString("type", "vless"),
            address = o.optString("address", ""),
            port = o.optInt("port", 443),
            uuid = o.optString("uuid", ""),
            password = o.optString("password", ""),
            method = o.optString("method", ""),
            alterId = o.optInt("alterId", 0),
            network = o.optString("network", "tcp"),
            security = o.optString("security", "none"),
            sni = o.optString("sni", ""),
            host = o.optString("host", ""),
            path = o.optString("path", ""),
            fp = o.optString("fp", "chrome"),
            alpn = o.optString("alpn", ""),
            headerType = o.optString("headerType", ""),
            mode = o.optString("mode", ""),
            flow = o.optString("flow", ""),
            encryption = o.optString("encryption", "none"),
            pbk = o.optString("pbk", ""),
            sid = o.optString("sid", ""),
            spx = o.optString("spx", ""),
            allowInsecure = o.optBoolean("allowInsecure", false),
            favorite = o.optBoolean("favorite", false),
            group = o.optString("group", ""),
            fromSub = o.optBoolean("fromSub", false),
            raw = o.optString("raw", "")
        )
    }
}

/** اعلان رسمی سایت؛ متن دوزبانه با فیلدهای fa/en */
data class Notice(
    val id: Int,
    val kind: String,
    val severity: String,
    val titleFa: String,
    val titleEn: String,
    val bodyFa: String,
    val bodyEn: String,
    val mediaUrl: String,
    val mediaKind: String,
    val audience: String,
    val pinned: Boolean,
    val startsAt: Long,
    val expiresAt: Long,
    val createdAt: Long,
    /** سرورهایی که با همین اعلان فرستاده شده‌اند (payload.links) */
    val links: List<String> = emptyList(),
    /** برای اعلان «دستگاه خاص»: شناسهٔ دستگاه، سریال یا شناسهٔ نصب */
    val target: String = ""
) {
    fun title(en: Boolean): String {
        val v = if (en) titleEn.ifBlank { titleFa } else titleFa.ifBlank { titleEn }
        return v.ifBlank { "NetGozar" }
    }

    fun body(en: Boolean): String = if (en) bodyEn.ifBlank { bodyFa } else bodyFa.ifBlank { bodyEn }

    fun visible(nowMs: Long, licensed: Boolean, ids: List<String> = emptyList()): Boolean {
        val now = nowMs / 1000L
        if (startsAt > 0 && startsAt > now) return false
        if (expiresAt > 0 && expiresAt <= now) return false
        return when (audience) {
            "all" -> true
            "licensed" -> licensed
            "trial", "guest" -> !licensed
            "device" -> target.isNotBlank() && ids.any { it.equals(target, true) }
            else -> true
        }
    }

    companion object {
        fun fromJson(o: JSONObject): Notice? {
            val id = o.optInt("id", 0)
            if (id <= 0) return null
            val t = o.optJSONObject("title")
            val b = o.optJSONObject("body")
            val m = o.optJSONObject("media")
            return Notice(
                id = id,
                kind = o.optString("kind", "text"),
                severity = o.optString("severity", "info"),
                titleFa = t?.optString("fa", "") ?: "",
                titleEn = t?.optString("en", "") ?: "",
                bodyFa = b?.optString("fa", "") ?: "",
                bodyEn = b?.optString("en", "") ?: "",
                mediaUrl = m?.optString("url", "") ?: "",
                mediaKind = m?.optString("kind", "image") ?: "image",
                audience = o.optString("audience", "all"),
                pinned = o.optBoolean("pinned", false),
                startsAt = o.optLong("startsAt", 0L),
                expiresAt = o.optLong("expiresAt", 0L),
                createdAt = o.optLong("createdAt", 0L),
                target = o.optJSONObject("payload")?.optString("target", "")?.trim().orEmpty(),
                links = run {
                    val p = o.optJSONObject("payload")
                    val arr = p?.optJSONArray("links")
                    val out = mutableListOf<String>()
                    if (arr != null) for (i in 0 until arr.length()) {
                        val v = arr.optString(i, "").trim()
                        if (v.isNotEmpty()) out.add(v)
                    }
                    out
                }
            )
        }
    }
}

/** وضعیت اشتراک برگشتی از سایت */
data class PlanState(
    val active: Boolean = false,
    val serial: String = "",
    val type: String = "free",
    val expiresAt: String = "",
    val daysLeft: Int = -1,
    val used: Long = 0,
    val total: Long = 0,
    val remain: Long = 0,
    val percent: Int = 0,
    val exhausted: Boolean = false,
    val offline: Boolean = false,
    val devices: Int = 0,
    val maxDevices: Int = 0,
    val reason: String = ""
)
