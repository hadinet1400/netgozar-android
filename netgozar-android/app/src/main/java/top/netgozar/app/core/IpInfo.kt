package top.netgozar.app.core

/**
 * نمایش آدرس IP کاربر: یکی «الان» (بدون تونل) و یکی «از داخل تونل».
 * همان درخواست HTTP، وقتی VPN وصل است، خودکار از تونل عبور می‌کند؛
 * پس با مقایسهٔ دو نتیجه می‌فهمیم تونل واقعاً کار می‌کند.
 */
object IpInfo {

    data class Info(val ip: String, val country: String = "", val source: String = "")

    /** آخرین IP خوانده‌شده پیش از روشن شدن تونل (یعنی IP واقعی اینترنت) */
    @Volatile var beforeTunnel: Info? = null

    /** سرویس‌های سادهٔ برگرداندن IP؛ هر کدام جواب نداد بعدی امتحان می‌شود */
    private val endpoints = listOf(
        Triple("https://api.ipify.org?format=json", "ip", "ipify"),
        Triple("https://ip.seeip.org/json", "ip", "seeip"),
        Triple("https://api.myip.com", "ip", "myip"),
        Triple("https://ipapi.co/json/", "ip", "ipapi")
    )

    private fun parseIp(body: String): Pair<String, String> {
        return try {
            val o = org.json.JSONObject(body)
            val ip = o.optString("ip", o.optString("ip_addr", "")).trim()
            val cc = o.optString("country_code", o.optString("country", "")).trim()
            ip to cc
        } catch (_: Exception) {
            // بعضی سرویس‌ها فقط متن خام برمی‌گردانند
            val t = body.trim()
            if (t.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$"))) t to "" else "" to ""
        }
    }

    fun fetch(timeoutMs: Int = 7000): Info? {
        for ((url, _, name) in endpoints) {
            val r = Net.call(url, "GET", null, timeoutMs, "NetGozar/1.8")
            if (r.error.isNotEmpty() || r.status !in 200..299) continue
            val (ip, cc) = parseIp(r.body)
            if (ip.isNotEmpty()) return Info(ip, cc, name)
        }
        return null
    }

    /** بررسی دسترسی به یک دامنه از مسیر فعلی (تونل یا اینترنت آزاد) */
    fun reachable(domain: String, timeoutMs: Int = 6000): Boolean {
        val host = domain.trim().removePrefix("http://").removePrefix("https://").substringBefore('/')
        if (host.isEmpty()) return false
        val r = Net.call("https://$host/", "HEAD", null, timeoutMs, "Mozilla/5.0 NetGozar")
        if (r.error.isEmpty() && r.status in 200..499) return true
        // بعضی سایت‌ها HEAD را نمی‌پذیرند؛ با GET دوباره امتحان می‌شود
        val g = Net.call("https://$host/", "GET", null, timeoutMs, "Mozilla/5.0 NetGozar")
        return g.error.isEmpty() && g.status in 200..499
    }
}
