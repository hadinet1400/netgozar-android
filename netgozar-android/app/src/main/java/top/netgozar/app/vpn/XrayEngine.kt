package top.netgozar.app.vpn

import android.util.Log
import libXray.DialerController
import libXray.LibXray
import org.json.JSONObject

/**
 * پل به هستهٔ Xray (libXray.aar داخل app/libs).
 *
 * API نسخهٔ ۳: LibXray.invoke({"apiVersion":3,"method":"runXray","payload":{"xrayJson":"..."}})
 * فایل‌دیسکریپتور TUN داخل env با کلید xray.tun.fd به هسته داده می‌شود.
 * سوکت‌های خروجی هسته با registerDialerController «protect» می‌شوند تا
 * ترافیک خود هسته دوباره وارد تونل نشود.
 *
 * همهٔ فراخوانی‌ها از [NativeLane] عبور می‌کنند: سقف زمانی سخت دارند و اگر
 * هسته جواب ندهد، به‌جای قفل‌کردن کل برنامه `null`/مقدار خنثی برمی‌گردد.
 */
object XrayEngine {
    private const val TAG = "NG-Xray"

    /** کنترلر protect — gobind این کلاس را برای پوشش سوکت‌ها صدا می‌زند */
    private class Protector(private val protect: (Int) -> Boolean) : DialerController {
        override fun protectFd(fd: Long): Boolean = try {
            protect(fd.toInt())
        } catch (t: Throwable) {
            Log.w(TAG, "protect failed: ${t.message}")
            false
        }
    }

    @Volatile private var controller: DialerController? = null

    /** نتیجهٔ بارگذاری کتابخانه؛ یک بار محاسبه و کش می‌شود */
    @Volatile private var avail: Boolean? = null

    /**
     * آیا کتابخانهٔ بومی برای معماری این دستگاه بارگذاری می‌شود؟
     *
     * بارگذاری کتابخانهٔ ۵۳ مگابایتی ممکن است چند ثانیه طول بکشد؛ پس هرگز
     * نباید روی رشتهٔ اصلی صدا زده شود. نتیجه کش می‌شود.
     */
    fun available(): Boolean {
        avail?.let { return it }
        // اگر مسیر بومی مشغول است، فرض می‌کنیم در دسترس است تا اتصال
        // به‌خاطر یک تست پینگ کند، «هسته ندارد» اعلام نشود.
        if (NativeLane.busy()) return true
        val ok = NativeLane.call("touch", 20_000L) {
            try {
                LibXray.touch()
                true
            } catch (t: Throwable) {
                Log.w(TAG, "core not loadable: ${t.message}")
                false
            }
        } ?: return true
        avail = ok
        return ok
    }

    /** نسخهٔ بدون انتظار (برای UI): تا وقتی نتیجه معلوم نشده، در دسترس فرض می‌شود */
    fun availableCached(): Boolean = avail ?: true

    /** بارگذاری کتابخانه را در پس‌زمینه آغاز می‌کند (هرگز روی رشتهٔ اصلی نه) */
    fun warmUp() {
        if (avail != null || NativeLane.busy()) return
        Thread({
            try { available() } catch (_: Throwable) { }
        }, "ng-core-warm").apply { isDaemon = true }.start()
    }

    /** آیا مسیر بومی الان گیر کرده است؟ (برای انتخاب مسیر جایگزین) */
    fun busy(): Boolean = NativeLane.busy()

    /** ثبت protect و DNS پیش از اجرای هسته */
    fun install(protect: (Int) -> Boolean) {
        val c = Protector(protect)
        controller = c
        NativeLane.call("registerController", 5_000L) {
            LibXray.registerDialerController(c)
            LibXray.registerListenerController(c)
        }
    }

    /** اجرای هسته؛ در صورت خطا پیام برمی‌گرداند (null یعنی موفق) */
    fun start(xrayJson: String, dnsServer: String = "1.1.1.1:53"): String? {
        // اگر تست پینگ هنوز داخل کتابخانهٔ بومی باشد، اجرای هم‌زمان هسته
        // می‌تواند پردازه را ببندد. اگر پس از صبر هم آزاد نشد، به‌جای
        // ریسک بسته‌شدن برنامه، خطای روشن برمی‌گردانیم.
        if (!NativeLane.awaitProbeIdle(8_000L)) {
            return if (top.netgozar.app.core.Lang.isEn())
                "The core is still busy with a test — try again in a moment"
            else "هسته هنوز مشغول تست است؛ چند لحظه بعد دوباره امتحان کن"
        }
        val first = startOnce(xrayJson, dnsServer)
        // «already running» یعنی نمونهٔ قبلی هنوز بسته نشده؛ یک بار دیگر
        // با فاصلهٔ کوتاه امتحان می‌شود تا اتصال سالم به‌خاطر این خطا رد نشود.
        if (first != null && first.contains("already running", ignoreCase = true)) {
            invoke("stopXray", JSONObject(), 6_000L)
            try { Thread.sleep(500) } catch (_: InterruptedException) { }
            return startOnce(xrayJson, dnsServer)
        }
        return first
    }

    private fun startOnce(xrayJson: String, dnsServer: String): String? {
        return try {
            // اگر نمونهٔ قبلی هنوز بسته نشده، runXray خطای «already running» می‌دهد
            invoke("stopXray", JSONObject(), 6_000L)
            controller?.let { c ->
                NativeLane.call("setDNS", 3_000L) {
                    try { LibXray.setDNS(c, dnsServer) } catch (t: Throwable) {
                        Log.w(TAG, "setDNS skipped: ${t.message}")
                    }
                }
            }
            val res = invoke("runXray", JSONObject().put("xrayJson", xrayJson), 25_000L)
                ?: return if (NativeLane.busy())
                    "هسته چند لحظه مشغول است؛ دوباره امتحان کن"
                else "هسته پاسخ نداد؛ دوباره امتحان کن"
            if (res.optBoolean("success", false)) null
            else res.optString("error", "").orEmpty().ifBlank { "اتصال هسته برقرار نشد" }
        } catch (t: Throwable) {
            val m = t.message ?: t.javaClass.simpleName
            Log.e(TAG, "start failed: $m", t)
            m
        }
    }

    /* ---------------- ساخت خروجی با خود هسته ---------------- */

    /**
     * ساخت خروجی معتبر از لینک خام سرور با خود هستهٔ Xray.
     *
     * هسته هر نوع لینک (vless/vmess/trojan/ss/hysteria2/tuic و همهٔ
     * ترکیب‌های شبکه و امنیت) را می‌شناسد و خروجی را با سازندهٔ داخلی خودش
     * می‌سازد و اعتبارسنجی می‌کند. این روش از ساخت دستی مطمئن‌تر است و
     * همین باعث می‌شود «همه نوع سرور» وصل شوند.
     */
    fun outboundFromLink(raw: String): JSONObject? {
        if (raw.isBlank()) return null
        cache[raw]?.let { return JSONObject(it) }
        // لینک‌های ناقص (پارامتر خالی) پیش از تبدیل پاک می‌شوند؛ وگرنه هسته
        // خروجی نامعتبر می‌سازد و اتصال با «تنظیمات معتبر نیست» رد می‌شود.
        val fixed = try { top.netgozar.app.core.Links.repairLink(raw) } catch (_: Throwable) { raw }
        return try {
            val res = invoke("convertShareLinksToXrayJson", JSONObject().put("text", fixed), 6_000L)
            if (res?.optBoolean("success", false) != true) return null
            val data = res.opt("data")
            val outs = when (data) {
                is JSONObject -> data.optJSONArray("outbounds")
                is String -> try { JSONObject(data).optJSONArray("outbounds") } catch (_: Exception) { null }
                else -> null
            } ?: return null
            val first = outs.optJSONObject(0) ?: return null
            // خروجی هسته هم اعتبارسنجی می‌شود: مقدار خالی/ناشناخته در
            // security و network باعث خطای parse در اجرا می‌شود.
            if (!normalizeOutbound(first)) return null
            first.put("tag", "proxy")
            // نسخهٔ متنی برای کش؛ هر بار یک شیء تازه به caller داده می‌شود
            val text = first.toString()
            if (cache.size < 400) cache[raw] = text
            JSONObject(text)
        } catch (_: Throwable) {
            null
        }
    }

    /* ---------------- اعتبارسنجی خروجی ---------------- */

    private val knownProtocols = setOf(
        "vless", "vmess", "trojan", "shadowsocks", "socks", "http",
        "wireguard", "hysteria2", "tuic"
    )
    private val knownNetworks = setOf(
        "tcp", "kcp", "ws", "http", "h2", "grpc", "quic",
        "httpupgrade", "splithttp", "xhttp"
    )
    private val knownSecurity = setOf("none", "tls", "reality")

    /**
     * درست‌کردن خروجی ساخته‌شده توسط هسته.
     *
     * هستهٔ Xray در اجرا مقدار `security` را فقط none/tls/reality می‌پذیرد؛
     * رشتهٔ خالی یا ناشناخته کل کانفیگ را رد می‌کند. همین‌طور `network`
     * ناشناخته خطای «unknown transport protocol» می‌دهد. این‌جا مقدارهای
     * خالی با معادل درست پر و مقدارهای ناشناخته به tcp/none برگردانده
     * می‌شوند تا اتصال برقرار شود.
     *
     * `false` یعنی خروجی حتی بعد از اصلاح قابل استفاده نیست (مثلاً بدون
     * شناسه یا رمز) و باید سازندهٔ دستی جای آن را بگیرد.
     */
    private fun normalizeOutbound(out: JSONObject): Boolean {
        val protocol = out.optString("protocol").lowercase().trim()
        if (protocol !in knownProtocols) return false
        val settings = out.optJSONObject("settings")
        when (protocol) {
            "vless", "vmess" -> {
                val node = settings?.optJSONArray("vnext")?.optJSONObject(0) ?: return false
                val user = node.optJSONArray("users")?.optJSONObject(0) ?: return false
                if (user.optString("id").isBlank()) return false
                if (protocol == "vless") {
                    if (user.optString("encryption").isBlank()) user.put("encryption", "none")
                } else {
                    if (user.optString("security").isBlank()) user.put("security", "auto")
                }
            }
            "trojan" -> {
                val node = settings?.optJSONArray("servers")?.optJSONObject(0) ?: return false
                if (node.optString("password").isBlank()) return false
            }
            "shadowsocks" -> {
                val node = settings?.optJSONArray("servers")?.optJSONObject(0) ?: return false
                if (node.optString("method").isBlank()) return false
            }
        }

        val st = out.optJSONObject("streamSettings")
        if (st == null) {
            // hysteria2/tuic/wireguard پروتکل انتقال خودشان را دارند و
            // streamSettings نمی‌خواهند؛ افزودنش بی‌اثر و گاهی مضر است.
            if (protocol != "hysteria2" && protocol != "tuic" && protocol != "wireguard") {
                out.put("streamSettings", JSONObject().put("network", "tcp").put("security", "none"))
            }
            return true
        }
        var sec = st.optString("security").lowercase().trim()
        if (sec.isBlank()) {
            sec = when {
                st.optJSONObject("realitySettings") != null -> "reality"
                st.optJSONObject("tlsSettings") != null -> "tls"
                else -> "none"
            }
        }
        if (sec !in knownSecurity) sec = "none"
        if (sec == "reality") {
            val r = st.optJSONObject("realitySettings")
            if (r == null || r.optString("publicKey").isBlank()) {
                sec = if (st.optJSONObject("tlsSettings") != null) "tls" else "none"
            }
        }
        st.put("security", sec)

        var nw = st.optString("network").lowercase().trim()
        if (nw == "mkcp") nw = "kcp"
        if (nw !in knownNetworks) nw = "tcp"
        st.put("network", nw)
        return true
    }

    private val cache = java.util.concurrent.ConcurrentHashMap<String, String>()

    /**
     * پینگ واقعی چند سرور با هسته، هم‌زمان.
     * برگشت: نقشهٔ id → تأخیر (میلی‌ثانیه)؛ سرور بی‌پاسخ در نقشه نیست.
     * `null` یعنی هسته جواب نداد (مشغول/گیرکرده) و صداکننده باید TCP را امتحان کند.
     */
    fun pingBatch(
        items: List<Pair<String, String>>,
        timeoutMs: Int = 6000,
        url: String = "https://www.gstatic.com/generate_204"
    ): Map<String, Long>? {
        if (items.isEmpty()) return emptyMap()
        val out = HashMap<String, Long>()
        return try {
            val configs = org.json.JSONArray()
            items.forEach { (_, json) ->
                configs.put(JSONObject().put("xrayJson", json).put("outboundTag", "proxy"))
            }
            // سقف بیرونی کمی بیشتر از سقف خود هسته؛ اگر هسته از سقف گذشت،
            // دیگر منتظرش نمی‌مانیم و TCP جایگزین می‌شود.
            val res = invoke("pingBatch", JSONObject()
                .put("configs", configs)
                .put("timeout", timeoutMs)
                .put("url", url), timeoutMs + 5_000L, viaProbe = true) ?: return null
            if (!res.optBoolean("success", false)) return null
            val results = res.optJSONObject("data")?.optJSONArray("results") ?: return null
            for (i in 0 until minOf(results.length(), items.size)) {
                val r = results.optJSONObject(i) ?: continue
                if (r.optBoolean("success", false)) {
                    val d = r.optLong("delay", -1L)
                    if (d > 0) out[items[i].first] = d
                }
            }
            out
        } catch (_: Throwable) {
            null
        }
    }

    fun stop() {
        // اگر تست پینگ هنوز داخل کتابخانه باشد، stopXray هم‌زمان با آن
        // می‌تواند پردازه را ببندد؛ اول (با سقف زمانی) صبر می‌کنیم.
        NativeLane.awaitProbeIdle(6_000L)
        invoke("stopXray", JSONObject(), 6_000L)
        NativeLane.call("resetDNS", 3_000L) {
            try { LibXray.resetDNS() } catch (_: Throwable) { }
        }
    }

    /**
     * تست تأخیر از داخل خود هسته (کانفیگ موقت با همان سرور).
     * پاسخ هسته در نسخه‌های مختلف شکل یکسانی ندارد؛ محافظه‌کارانه خوانده می‌شود
     * و در هر حالت نامشخص، -1 برمی‌گردد تا برنامه خطا ندهد.
     */
    fun probe(xrayJson: String, url: String = "https://www.gstatic.com/generate_204"): Long {
        return try {
            val res = invoke("testXray", JSONObject()
                .put("xrayJson", xrayJson)
                .put("outboundTag", "proxy")
                .put("url", url)
                .put("timeout", 6000), 10_000L, viaProbe = true) ?: return -1L
            val d = res.optJSONObject("data")
            when {
                d == null -> -1L
                d.has("delay") -> d.optLong("delay", -1L)
                d.has("Delay") -> d.optLong("Delay", -1L)
                else -> -1L
            }
        } catch (_: Throwable) {
            -1L
        }
    }

    /**
     * وضعیت هسته. `null` یعنی معلوم نیست (فراخوانی جواب نداد)؛ صداکننده
     * نباید «نامعلوم» را «خاموش» حساب کند، وگرنه اتصال سالم را قطع می‌کند.
     */
    fun running(): Boolean? {
        return try {
            val res = invoke("getXrayState", JSONObject(), 2_500L) ?: return null
            res.optJSONObject("data")?.optBoolean("running", false)
        } catch (_: Throwable) {
            null
        }
    }

    fun version(): String = try {
        invoke("xrayVersion", JSONObject(), 2_500L)
            ?.optJSONObject("data")?.optString("version", "") ?: ""
    } catch (_: Throwable) { "" }

    private fun invoke(
        method: String,
        payload: JSONObject,
        timeoutMs: Long = 8_000L,
        viaProbe: Boolean = false
    ): JSONObject? {
        val req = JSONObject()
            .put("apiVersion", 3)
            .put("method", method)
            .put("payload", payload)
        val raw = if (viaProbe) {
            NativeLane.probe(method, timeoutMs) { LibXray.invoke(req.toString()) }
        } else {
            NativeLane.call(method, timeoutMs) { LibXray.invoke(req.toString()) }
        } ?: return null
        return try { JSONObject(raw) } catch (_: Throwable) { null }
    }
}
