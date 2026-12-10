package top.netgozar.app.core

import org.json.JSONArray
import org.json.JSONObject

class ApiError(message: String) : Exception(message)

/** کلاینت API سایت (netgozar.top). همهٔ مسیرها زیر /routes/ هستند. */
object Api {
    const val DEFAULT_SITE = "https://netgozar.top"
    const val DEFAULT_API = "$DEFAULT_SITE/netgozar-api"

    fun normalizeBase(raw: String?): String {
        val b = raw?.trim().orEmpty()
        if (!b.startsWith("http://") && !b.startsWith("https://")) return DEFAULT_API
        val trimmed = b.trimEnd('/')
        return try {
            val u = java.net.URL(trimmed)
            val p = u.path.trimEnd('/')
            if (p.isEmpty() || p == "/api" || p == "/index.php") "$DEFAULT_SITE/netgozar-api" else trimmed
        } catch (_: Exception) { DEFAULT_API }
    }

    fun base(): String = normalizeBase(Prefs.apiBase)

    fun route(path: String): String {
        val clean = path.trimStart('/')
        return base() + "/routes/" + clean
    }

    private fun candidates(path: String): List<String> {
        val out = mutableListOf<String>()
        val clean = path.trimStart('/')
        out.add(base() + "/routes/" + clean)
        val site = normalizeBase(Prefs.siteUrl)
        if (site != base()) out.add(site + "/routes/" + clean)
        return out
    }

    private fun jsonOf(res: Net.Res): JSONObject? = try {
        if (res.body.trim().isEmpty()) null else JSONObject(res.body)
    } catch (_: Exception) { null }

    private fun errorOf(res: Net.Res, obj: JSONObject?, fallback: String): String {
        obj?.let {
            val e = it.optString("error", "")
            if (e.isNotBlank()) return humanize(it, e)
        }
        if (res.error.isNotEmpty()) return res.error
        return if (res.status >= 400) "$fallback (${res.status})" else fallback
    }

    /** پیام‌های سرور را برای کاربر روشن‌تر می‌کند؛ متن اصلی حفظ می‌شود */
    private fun humanize(obj: JSONObject, raw: String): String {
        val en = Prefs.language == "en"
        val code = obj.optString("code", "")
        return when (code) {
            "DEVICE_LIMIT" -> if (en)
                "$raw. Open the Bale bot and send /reset to free a slot, or use the same serial on this device only."
            else
                "$raw. در ربات بله /reset بزن تا یک جایگاه آزاد شود، یا این سریال را فقط روی همین دستگاه نگه دار."
            "SERVER_ERROR", "CONFIG_ERROR" -> {
                val d = obj.optString("detail", "")
                if (d.isBlank()) raw else "$raw ($d)"
            }
            "DEVICE_MISMATCH" -> if (en)
                "This serial is bound to another device. Open the Bale bot and send /reset to move it here."
            else
                "این سریال به دستگاه دیگری وصل است. در ربات بله /reset بزن تا به این دستگاه منتقل شود."
            else -> raw
        }
    }

    /** یک GET/POST با تلاش روی آدرس اصلی و سپس آدرس سایت */
    fun callRoute(
        path: String,
        method: String = "GET",
        body: String? = null,
        timeoutMs: Int = 20000,
        userAgent: String = "NetGozar/1.6.5 (Android)"
    ): Pair<Net.Res, JSONObject?> {
        var last: Net.Res = Net.Res(0, "", emptyMap(), "ارتباط با سرور برقرار نشد")
        var lastObj: JSONObject? = null
        for (url in candidates(path)) {
            val r = Net.call(url, method, body, timeoutMs, userAgent)
            if (r.error.isNotEmpty() && last.error.isEmpty()) last = r
            if (r.error.isNotEmpty()) continue
            val obj = jsonOf(r)
            if (obj != null && obj.optBoolean("ok", true) == false) {
                last = r; lastObj = obj
                continue
            }
            if (r.status in 200..299) return r to obj
            last = r; lastObj = obj
        }
        return last to lastObj
    }

    /* ---------------- سریال ---------------- */

    fun activate(serial: String, machineId: String): JSONObject {
        val payload = JSONObject().put("serial", serial).put("machine_id", machineId).toString()
        val (res, obj) = callRoute("serial.php?action=activate", "POST", payload)
        if (res.error.isNotEmpty() && obj == null) throw ApiError(res.error)
        if (obj == null || res.status >= 400) throw ApiError(errorOf(res, obj, "فعال‌سازی ناموفق بود"))
        val accepted = if (obj.has("ok")) obj.optBoolean("ok", false) else obj.optBoolean("success", false)
        if (!accepted) throw ApiError(errorOf(res, obj, "فعال‌سازی ناموفق بود"))
        return obj
    }

    fun status(serial: String, machineId: String): PlanState {
        val path = "serial.php?action=status&key=" + enc(serial) + "&machine_id=" + enc(machineId)
        val (res, obj) = callRoute(path)
        if (res.error.isNotEmpty() && obj == null) throw ApiError(res.error)
        if (obj == null) throw ApiError(errorOf(res, null, "وضعیت اشتراک دریافت نشد"))
        val valid = obj.optBoolean("valid", false)
        if (!valid) {
            return PlanState(active = false, serial = serial, reason = obj.optString("error", "سریال نامعتبر است"))
        }
        val used = obj.optLong("traffic_used", 0L)
        val total = obj.optLong("traffic_total", 0L)
        val exp = obj.optString("expires_at", "")
        return PlanState(
            active = true, serial = serial,
            type = obj.optString("type", "free"),
            expiresAt = exp,
            daysLeft = daysLeft(exp),
            used = used, total = total,
            remain = (total - used).coerceAtLeast(0L),
            percent = if (total > 0) ((used * 100) / total).coerceIn(0L, 100L).toInt() else 0,
            exhausted = total > 0 && used >= total,
            devices = obj.optInt("devices", 0),
            maxDevices = obj.optInt("max_devices", 0)
        )
    }

    fun daysLeft(exp: String): Int {
        if (exp.isBlank()) return -1
        return try {
            val norm = exp.replace(' ', 'T')
            val sdf = java.text.SimpleDateFormat(
                if (norm.length >= 19) "yyyy-MM-dd'T'HH:mm:ss" else "yyyy-MM-dd'T'HH:mm",
                java.util.Locale.US
            )
            val d = sdf.parse(norm.substring(0, minOf(norm.length, 19))) ?: return -1
            val diff = d.time - System.currentTimeMillis()
            (diff / 86_400_000L).toInt().coerceAtLeast(0)
        } catch (_: Exception) { -1 }
    }

    /* ---------------- اشتراک ---------------- */

    data class SubResult(
        val links: List<String>,
        val info: Map<String, Long>,
        val blocked: Boolean,
        val note: String
    )

    fun subscription(serial: String, machineId: String): SubResult {
        val path = "subscription.php?serial=" + enc(serial) + "&machine_id=" + enc(machineId)
        var res: Net.Res = Net.Res(0, "", emptyMap(), "ارتباط برقرار نشد")
        for (url in candidates(path)) {
            val r = Net.call(url, "GET", null, 25000, "v2rayN/6.45 NetGozar-Android")
            if (r.error.isNotEmpty()) { res = r; continue }
            res = r
            if (r.status in 200..299) break
        }
        if (res.error.isNotEmpty()) throw ApiError(res.error)
        if (res.status >= 400) {
            val msg = try { JSONObject(res.body).optString("error", "") } catch (_: Exception) { "" }
            throw ApiError(msg.ifBlank { "سرور لینک اشتراک را نپذیرفت (${res.status})" })
        }
        val info = HashMap<String, Long>()
        val ui = res.headers["subscription-userinfo"].orEmpty()
        ui.split(';').forEach { part ->
            val i = part.indexOf('=')
            if (i > 0) {
                val k = part.substring(0, i).trim()
                val v = part.substring(i + 1).trim().toLongOrNull()
                if (v != null) info[k] = v
            }
        }
        val links = Links.extract(res.body).distinct()
        val blocked = links.isEmpty()
        val note = if (blocked) {
            res.body.lineSequence().map { it.trim() }
                .firstOrNull { it.startsWith("#") && !it.contains("NetGozar") && !it.contains("netgozar") }
                ?.removePrefix("#")?.trim()
                ?: "حجم تمام شده یا سروری موجود نیست"
        } else ""
        return SubResult(links, info, blocked, note)
    }

    /**
     * سرورهای پیش‌فرض سایت — آخرین راه‌حل وقتی اشتراک کاربر خالی است.
     * سایت آن‌ها را از تنظیمات پنل یا سرورهای فعال عمومی می‌دهد.
     */
    fun defaultServers(): List<String> {
        val (res, obj) = callRoute("app-config.php", "GET", null, 12000)
        if (res.error.isNotEmpty() || obj == null) return emptyList()
        val arr = obj.optJSONArray("servers") ?: return emptyList()
        val out = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val v = arr.optString(i, "")
            if (v.isNotBlank()) out.add(v)
        }
        return out.distinct()
    }

    /** آدرس لینک اشتراک این سریال — برای کپی و استفاده در کلاینت‌های دیگر */
    fun subscriptionLink(serial: String, machineId: String): String =
        route("subscription.php?serial=" + enc(serial) + "&machine_id=" + enc(machineId))

    /**
     * لینک کوتاه اشتراک (اگر سرور پشتیبانی کند).
     * سرور قدیمی این مسیر را ندارد؛ در آن حالت رشتهٔ خالی برمی‌گردد و
     * برنامه همان لینک بلند قبلی را نشان می‌دهد.
     */
    fun shortSubscriptionLink(serial: String, machineId: String): String {
        val path = "sub-link.php?serial=" + enc(serial) + "&machine_id=" + enc(machineId)
        return try {
            val (res, obj) = callRoute(path, "GET", null, 12000)
            if (res.error.isNotEmpty() || obj == null) return ""
            if (res.status !in 200..299 || !obj.optBoolean("ok", false)) return ""
            obj.optString("url", "").trim().takeIf { it.startsWith("http") }.orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    /* ---------------- مصرف ---------------- */

    fun reportUsage(serial: String, machineId: String, up: Long, down: Long): JSONObject? {
        val body = JSONObject()
            .put("serial", serial)
            .put("machine_id", machineId)
            .put("upload", up)
            .put("download", down)
            .toString()
        val (res, obj) = callRoute("usage.php", "POST", body, 12000)
        if (res.error.isNotEmpty() || res.status >= 400) return null
        return obj
    }

    /* ---------------- اعلان‌ها ---------------- */

    private fun deepNotices(o: JSONObject, depth: Int = 0): JSONArray? {
        if (depth > 3) return null
        o.optJSONArray("notices")?.let { return it }
        val keys = o.keys()
        while (keys.hasNext()) {
            val v = o.opt(keys.next())
            if (v is JSONObject) {
                v.optJSONArray("notices")?.let { return it }
                deepNotices(v, depth + 1)?.let { return it }
            }
        }
        return null
    }

    fun notices(): JSONArray? {
        // شناسه‌های همین دستگاه برای اعلان‌های «دستگاه خاص» فرستاده می‌شوند
        val ids = "_m=" + java.net.URLEncoder.encode(Prefs.machineId, "UTF-8") +
            "&_s=" + java.net.URLEncoder.encode(Prefs.serial, "UTF-8") +
            "&_i=" + java.net.URLEncoder.encode(Prefs.installId, "UTF-8")
        val urls = listOf("notices.php?action=list&$ids", "app-config.php?$ids", "site.php?action=catalog&$ids")
        for (p in urls) {
            val sep = if (p.contains('?')) "&" else "?"
            val (res, obj) = callRoute("$p${sep}_ts=" + System.currentTimeMillis(), "GET", null, 15000)
            if (res.error.isNotEmpty() || obj == null) continue
            if (obj.optBoolean("ok", true) == false) continue
            obj.optJSONArray("notices")?.let { return it }
            obj.optJSONObject("landing")?.optJSONArray("notices")?.let { return it }
            obj.optJSONObject("about")?.optJSONArray("notices")?.let { return it }
            deepNotices(obj)?.let { return it }
        }
        return null
    }

    /* ---------------- اطلاعات سایت ---------------- */

    /**
     * ثبت مشخصات دستگاه در پنل سایت (routes/devices.php).
     * پنل از همین فهرست برای ارسال اعلان یا سرور به کاربر استفاده می‌کند.
     */
    fun registerDevice(): Boolean {
        val ctx = Prefs.ctx ?: return false
        return try {
            val dm = android.util.DisplayMetrics()
            try {
                @Suppress("DEPRECATION")
                (ctx.getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager)
                    .defaultDisplay.getMetrics(dm)
            } catch (_: Throwable) { }
            val body = JSONObject()
                .put("install_id", Prefs.installId)
                .put("machine_hash", Prefs.machineId)
                .put("hostname", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                .put("os_name", "Android")
                .put("os_release", android.os.Build.VERSION.RELEASE ?: "")
                .put("os_arch", android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "")
                .put("cpu_model", android.os.Build.HARDWARE ?: "")
                .put("app_version", top.netgozar.app.BuildConfig.VERSION_NAME)
                .put("locale", java.util.Locale.getDefault().toString())
                .put("timezone", java.util.TimeZone.getDefault().id)
                .put("screen_w", dm.widthPixels)
                .put("screen_h", dm.heightPixels)
                .put("screen_scale", dm.density)
                .put("serial_key", Prefs.serial)
                .put("server_count", Prefs.servers().size)
                .put("connected", top.netgozar.app.vpn.VpnState.flow.value.running)
                .put("kill_switch", Prefs.killSwitch)
                .put("game_mode", Prefs.gameMode)
                .put("launch_count", Prefs.launchCount)
            val (res, obj) = callRoute("devices.php?action=register", "POST", body.toString(), 15000)
            res.error.isEmpty() && obj != null && obj.optBoolean("ok", false)
        } catch (_: Throwable) {
            false
        }
    }

    data class SiteInfo(
        val botLink: String = "",
        val supportLink: String = "",
        val site: String = DEFAULT_SITE,
        val brand: String = "NetGozar",
        /** متن‌های حقوقی از سایت؛ خالی یعنی متن پیش‌فرض برنامه */
        val privacyFa: String = "",
        val privacyEn: String = "",
        val termsFa: String = "",
        val termsEn: String = "",
        val securityFa: String = "",
        val securityEn: String = "",
        val aboutFa: String = "",
        val aboutEn: String = "",
        val contact: String = "",
        val privacyUrl: String = "",
        val termsUrl: String = "",
        /** کارت حمایت مالی؛ از پنل مدیریت می‌شود */
        val donateEnabled: Boolean = false,
        val donateTitle: String = "",
        val donateText: String = "",
        val donateCard: String = "",
        val donateHolder: String = "",
        val donateLink: String = "",
        /** حجم و مدت هدیهٔ نصب */
        val trialGb: Double = 1.0,
        val trialDays: Int = 30,
        /** نام کاربری یا لینک ربات تلگرام؛ خالی یعنی ربات پیش‌فرض برنامه */
        val telegram: String = "",
        /** نسخه و لینک مستقیم ویندوز (از بلوک latest پنل) */
        val winVersion: String = "",
        val winUrl: String = "",
        /** نسخه و لینک‌های مستقیم اندروید (از بلوک android پنل) */
        val androidVersion: String = "",
        val androidArm64: String = "",
        val androidArm32: String = ""
    )

    fun siteInfo(): SiteInfo {
        val (res, obj) = callRoute("app-config.php", "GET", null, 12000)
        if (res.error.isNotEmpty() || obj == null) return SiteInfo()
        val brand = obj.optJSONObject("brand")
        val chat = obj.optString("supportChatLink", "")
        val bot = brand?.optString("botLink", "").orEmpty()
        // متن‌های حقوقی: هم از بلوک legal و هم از about (کلیدهای fa/en).
        // پنل گاهی این بلوک‌ها را به‌صورت رشتهٔ JSON ذخیره می‌کند، پس هر دو
        // حالت (شیء و رشته) خوانده می‌شود.
        fun asObject(v: Any?): JSONObject? = when (v) {
            is JSONObject -> v
            is String -> try { JSONObject(v.trim()) } catch (_: Exception) { null }
            else -> null
        }

        val legal = asObject(obj.opt("legal"))
        val about = asObject(obj.opt("about"))
        val donate = asObject(obj.opt("donate"))
        val trial = asObject(obj.opt("trial"))
        // بلوک‌های نسخه: latest برای ویندوز و android برای اپ اندروید
        val latest = asObject(obj.opt("latest"))
        val android = asObject(obj.opt("android"))
        /** بازکردن رشته‌های escape‌شده: \n، \"، \\ و \uXXXX */
        fun unescape(t: String): String {
            if (!t.contains('\\')) return t
            val b = StringBuilder(t.length)
            var i = 0
            while (i < t.length) {
                val c = t[i]
                if (c == '\\' && i + 1 < t.length) {
                    when (t[i + 1]) {
                        'n', 'r' -> { b.append('\n'); i += 2 }
                        't' -> { b.append('\t'); i += 2 }
                        '"' -> { b.append('"'); i += 2 }
                        '\\' -> { b.append('\\'); i += 2 }
                        'u' -> {
                            val hex = if (i + 5 < t.length) t.substring(i + 2, i + 6) else ""
                            val code = hex.toIntOrNull(16)
                            if (code != null) { b.append(code.toChar()); i += 6 }
                            else { b.append(c); i++ }
                        }
                        else -> { b.append(c); i++ }
                    }
                } else { b.append(c); i++ }
            }
            return b.toString()
        }

        fun clean(raw: String): String {
            if (raw.isBlank()) return ""
            var t = raw.replace("\uFEFF", "").replace("\u200B", "")
            // متن‌های textarea پنل ممکن است یک یا چند بار escape شده باشند
            var guard = 0
            while (guard++ < 2 && (t.contains("\\n") || t.contains("\\\"") || t.contains("\\u"))) {
                t = unescape(t)
            }
            t = t.replace("\r\n", "\n").replace('\r', '\n')
            return t.trim()
        }

        /**
         * مقدار یک کلید را به متن همان زبان تبدیل می‌کند.
         * شیء تودرتو ({"fa":…,"en":…}) و رشتهٔ JSON هر دو باز می‌شوند تا
         * هیچ‌وقت JSON خام به رابط کاربری نرسد.
         */
        fun textOf(v: Any?, sub: String): String {
            when (v) {
                null -> return ""
                is String -> return asObject(v)?.let { textOf(it, sub) } ?: clean(v)
                is JSONObject -> {
                    (v.opt(sub) as? String)?.takeIf { it.isNotBlank() }?.let { return clean(it) }
                    for (k in listOf("body", "text", "about", "content", "value")) {
                        (v.opt(k) as? String)?.takeIf { it.isNotBlank() }?.let { return clean(it) }
                    }
                    // نسخهٔ زبان دیگر برگردانده نمی‌شود: اگر متن انگلیسی خالی
                    // بود، برنامه متن پیش‌فرض انگلیسی خودش را نشان می‌دهد و
                    // کاربر در حالت انگلیسی متن فارسی نمی‌بیند.
                    return ""
                }
                is JSONArray -> return (0 until v.length()).mapNotNull { i ->
                    textOf(v.opt(i), sub).takeIf { it.isNotBlank() }
                }.joinToString("\n\n")
                else -> return clean(v.toString())
            }
        }

        fun pick(key: String, sub: String): String {
            // ۱) بلوک legal، ۲) بلوک about، ۳) about با کلید زبان یا body
            var out = textOf(legal?.opt(key), sub)
            if (out.isBlank()) out = textOf(about?.opt(key), sub)
            if (out.isBlank() && key == "about") {
                out = textOf(about?.opt(sub), sub)
                if (out.isBlank()) out = textOf(about?.opt("body"), sub)
            }
            return out
        }

        return SiteInfo(
            botLink = bot.ifBlank { "https://ble.ir/" },
            supportLink = chat,
            site = brand?.optString("website", DEFAULT_SITE).orEmpty().ifBlank { DEFAULT_SITE },
            brand = brand?.optString("name", "NetGozar").orEmpty().ifBlank { "NetGozar" },
            privacyFa = pick("privacy", "fa"),
            privacyEn = pick("privacy", "en"),
            termsFa = pick("terms", "fa"),
            termsEn = pick("terms", "en"),
            securityFa = pick("security", "fa"),
            securityEn = pick("security", "en"),
            aboutFa = pick("about", "fa"),
            aboutEn = pick("about", "en"),
            contact = legal?.optString("contact", "").orEmpty().ifBlank { obj.optString("supportChatLink", "") },
            privacyUrl = legal?.optString("privacyUrl", "").orEmpty(),
            termsUrl = legal?.optString("termsUrl", "").orEmpty(),
            donateEnabled = donate?.optBoolean("enabled", false) ?: false,
            donateTitle = donate?.optString("title", "").orEmpty(),
            donateText = donate?.optString("text", "").orEmpty(),
            donateCard = donate?.optString("card", "").orEmpty(),
            donateHolder = donate?.optString("holder", "").orEmpty(),
            donateLink = donate?.optString("link", "").orEmpty(),
            trialGb = trial?.optDouble("gb", 1.0) ?: 1.0,
            trialDays = trial?.optInt("days", 30) ?: 30,
            telegram = brand?.optString("telegram", "").orEmpty(),
            winVersion = latest?.optString("version", "").orEmpty(),
            winUrl = latest?.optString("url", "").orEmpty(),
            androidVersion = android?.optString("version", "").orEmpty(),
            androidArm64 = android?.optString("arm64", "").orEmpty(),
            androidArm32 = android?.optString("arm32", "").orEmpty()
        )
    }

    /* ---------------- هدیهٔ نصب ---------------- */

    data class Trial(val serial: String, val gb: Double, val days: Int, val existing: Boolean)

    /** هدیهٔ ۱ گیگ برای همین دستگاه؛ اگر قبلاً گرفته باشد همان سریال برمی‌گردد */
    fun appTrial(): Trial {
        val body = JSONObject()
            .put("machine_id", Prefs.machineId)
            .put("install_id", Prefs.installId)
            .put("device_hint", Prefs.deviceHint)
            .toString()
        val (res, obj) = callRoute("app-trial.php", "POST", body, 30000)
        if (res.error.isNotEmpty() && obj == null) throw ApiError(res.error)
        if (obj == null) throw ApiError("پاسخ سرور نامعتبر بود")
        if (!obj.optBoolean("ok", false)) throw ApiError(obj.optString("error", "دریافت هدیه ناموفق بود"))
        return Trial(
            serial = obj.optString("serial", ""),
            gb = obj.optDouble("gb", 0.0),
            days = obj.optInt("days", 0),
            existing = obj.optBoolean("existing", false)
        )
    }

    /** بازیابی سریال با شمارهٔ موبایل */
    /** بازیابی سریال با شمارهٔ موبایل یا ایمیل خرید */
    fun recoverSerial(phone: String, email: String = ""): String {
        val body = JSONObject()
            .put("phone", phone)
            .put("email", email)
            .put("machine_id", Prefs.machineId)
            .toString()
        val (res, obj) = callRoute("serial.php?action=recover", "POST", body, 25000)
        if (res.error.isNotEmpty() && obj == null) throw ApiError(res.error)
        if (obj == null) throw ApiError("پاسخ سرور نامعتبر بود")
        if (!obj.optBoolean("ok", false)) throw ApiError(obj.optString("error", "سریالی با این شماره پیدا نشد"))
        val serial = obj.optString("serial", "").uppercase()
        if (!Prefs.SERIAL_RE.matches(serial)) throw ApiError("سرور سریال معتبر برنگرداند")
        return serial
    }

    /* ---------------- پشتیبانی و گزارش خطا ---------------- */

    data class TicketReply(val text: String, val admin: Boolean, val at: Long)
    data class Ticket(
        val id: Int,
        val kind: String,
        val subject: String,
        val message: String,
        val status: String,
        val unread: Boolean,
        val createdAt: String,
        val replies: List<TicketReply>
    )

    private fun supportBody(): JSONObject {
        val b = JSONObject().put("machine_id", Prefs.machineId)
        if (Prefs.SERIAL_RE.matches(Prefs.serial)) b.put("serial", Prefs.serial)
        if (Prefs.phone.isNotBlank()) b.put("phone", Prefs.phone)
        return b
    }

    fun sendTicket(subject: String, message: String, kind: String = "support", meta: String = ""): Int {
        val body = supportBody()
            .put("kind", kind)
            .put("subject", subject)
            .put("message", message)
        if (meta.isNotBlank()) body.put("meta", meta)
        val (res, obj) = callRoute("support.php?action=create", "POST", body.toString(), 30000)
        if (res.error.isNotEmpty() && obj == null) throw ApiError(res.error)
        if (obj == null || !obj.optBoolean("ok", false)) {
            val msg = obj?.optString("error", "").orEmpty()
            throw ApiError(msg.ifBlank { "ارسال پیام ناموفق بود" })
        }
        return obj.optInt("ticket_id", 0)
    }

    fun replyTicket(id: Int, message: String): Boolean {
        val body = supportBody().put("ticket_id", id).put("message", message)
        val (res, obj) = callRoute("support.php?action=reply", "POST", body.toString(), 25000)
        return res.error.isEmpty() && obj != null && obj.optBoolean("ok", false)
    }

    fun tickets(): List<Ticket> {
        val (res, obj) = callRoute("support.php?action=list", "POST", supportBody().toString(), 25000)
        if (res.error.isNotEmpty() || obj == null || !obj.optBoolean("ok", false)) return emptyList()
        val arr = obj.optJSONArray("tickets") ?: return emptyList()
        val out = ArrayList<Ticket>()
        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            val reps = ArrayList<TicketReply>()
            t.optJSONArray("replies")?.let { ra ->
                for (k in 0 until ra.length()) {
                    val r = ra.optJSONObject(k) ?: continue
                    reps.add(TicketReply(r.optString("text", ""), r.optBoolean("admin", false), r.optLong("at", 0L)))
                }
            }
            out.add(
                Ticket(
                    id = t.optInt("id", 0),
                    kind = t.optString("kind", "support"),
                    subject = t.optString("subject", ""),
                    message = t.optString("message", ""),
                    status = t.optString("status", "open"),
                    unread = t.optBoolean("unread", false),
                    createdAt = t.optString("created_at", ""),
                    replies = reps
                )
            )
        }
        return out
    }

    private fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")
}
