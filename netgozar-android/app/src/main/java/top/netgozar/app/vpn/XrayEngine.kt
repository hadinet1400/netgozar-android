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

    /** آیا کتابخانهٔ بومی برای معماری این دستگاه بارگذاری می‌شود؟ */
    fun available(): Boolean = try {
        LibXray.touch()
        true
    } catch (t: Throwable) {
        Log.w(TAG, "core not loadable: ${t.message}")
        false
    }

    /** ثبت protect و DNS پیش از اجرای هسته */
    fun install(protect: (Int) -> Boolean) {
        val c = Protector(protect)
        controller = c
        LibXray.registerDialerController(c)
        LibXray.registerListenerController(c)
    }

    /** اجرای هسته؛ در صورت خطا پیام برمی‌گرداند (null یعنی موفق) */
    fun start(xrayJson: String, dnsServer: String = "1.1.1.1:53"): String? {
        return try {
            // اگر نمونهٔ قبلی هنوز بسته نشده، runXray خطای «already running» می‌دهد
            try { invoke("stopXray", JSONObject()) } catch (_: Throwable) { }
            controller?.let { c ->
                try { LibXray.setDNS(c, dnsServer) } catch (t: Throwable) {
                    Log.w(TAG, "setDNS skipped: ${t.message}")
                }
            }
            val res = invoke("runXray", JSONObject().put("xrayJson", xrayJson))
            if (res?.optBoolean("success", false) == true) null
            else res?.optString("error", "").orEmpty().ifBlank { "اتصال هسته برقرار نشد" }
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
        return try {
            val res = invoke("convertShareLinksToXrayJson", JSONObject().put("text", raw))
            if (res?.optBoolean("success", false) != true) return null
            val data = res.opt("data")
            val outs = when (data) {
                is JSONObject -> data.optJSONArray("outbounds")
                is String -> try { JSONObject(data).optJSONArray("outbounds") } catch (_: Exception) { null }
                else -> null
            } ?: return null
            val first = outs.optJSONObject(0) ?: return null
            first.put("tag", "proxy")
            // نسخهٔ متنی برای کش؛ هر بار یک شیء تازه به caller داده می‌شود
            val text = first.toString()
            if (cache.size < 400) cache[raw] = text
            JSONObject(text)
        } catch (_: Throwable) {
            null
        }
    }

    private val cache = java.util.concurrent.ConcurrentHashMap<String, String>()

    /**
     * پینگ واقعی چند سرور با هسته، هم‌زمان.
     * برگشت: نقشهٔ id → تأخیر (میلی‌ثانیه)؛ سرور بی‌پاسخ در نقشه نیست.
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
            val res = invoke("pingBatch", JSONObject()
                .put("configs", configs)
                .put("timeout", timeoutMs)
                .put("url", url)) ?: return null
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
        try {
            invoke("stopXray", JSONObject())
        } catch (t: Throwable) {
            Log.w(TAG, "stop failed: ${t.message}")
        }
        try { LibXray.resetDNS() } catch (_: Throwable) { }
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
                .put("timeout", 6000)) ?: return -1L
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

    fun running(): Boolean = try {
        invoke("getXrayState", JSONObject())
            ?.optJSONObject("data")?.optBoolean("running", false) ?: false
    } catch (_: Throwable) { false }

    fun version(): String = try {
        invoke("xrayVersion", JSONObject())
            ?.optJSONObject("data")?.optString("version", "") ?: ""
    } catch (_: Throwable) { "" }

    private fun invoke(method: String, payload: JSONObject): JSONObject? {
        val req = JSONObject()
            .put("apiVersion", 3)
            .put("method", method)
            .put("payload", payload)
        val raw = LibXray.invoke(req.toString()) ?: return null
        return try { JSONObject(raw) } catch (_: Throwable) { null }
    }
}
