package top.netgozar.app.core

import android.content.Context
import android.net.ConnectivityManager
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket

/**
 * ابزارهای شبکهٔ درون‌برنامه‌ای: تست پورت، DNS فعال دستگاه، فهرست سایت‌های
 * پرکاربرد برای تست دسترسی، و پشتیبان‌گیری/بازیابی تنظیمات.
 *
 * همهٔ کارها محلی و بدون سرویس بیرونی انجام می‌شوند.
 */
object NetTools {

    data class PortResult(val host: String, val port: Int, val open: Boolean, val ms: Long)

    /** یک اتصال TCP کوتاه؛ اگر برقرار شد یعنی پورت از مسیر فعلی باز است */
    fun portTest(host: String, port: Int, timeoutMs: Int = 4000): PortResult {
        val h = host.trim().removePrefix("http://").removePrefix("https://").substringBefore('/')
        if (h.isEmpty() || port !in 1..65535) return PortResult(h, port, false, -1)
        val t0 = System.nanoTime()
        return try {
            Socket().use { it.connect(InetSocketAddress(h, port), timeoutMs) }
            PortResult(h, port, true, (System.nanoTime() - t0) / 1_000_000)
        } catch (_: Exception) {
            PortResult(h, port, false, -1)
        }
    }

    /** DNSهایی که گوشی همین حالا استفاده می‌کند (بدون هیچ درخواست شبکه‌ای) */
    fun activeDns(): List<String> {
        val ctx = AppState.context() ?: return emptyList()
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val out = LinkedHashSet<String>()
            val nets = cm.allNetworks
            for (n in nets) {
                val lp = cm.getLinkProperties(n) ?: continue
                lp.dnsServers.forEach { a ->
                    val ip = a.hostAddress?.substringBefore('%') ?: return@forEach
                    if (ip.isNotBlank()) out.add(ip)
                }
            }
            out.toList().take(4)
        } catch (_: Exception) { emptyList() }
    }

    /** نام کارت شبکهٔ فعال (Wi-Fi / داده) برای نمایش در گزارش */
    fun activeNetworkName(): String {
        val ctx = AppState.context() ?: return ""
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val n = cm.activeNetwork ?: return ""
            val cap = cm.getNetworkCapabilities(n) ?: return ""
            when {
                cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "دادهٔ موبایل"
                cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> "کابل"
                else -> "نامشخص"
            }
        } catch (_: Exception) { "" }
    }

    /* ---------------- سایت‌های پرکاربرد ---------------- */

    data class SitePreset(val key: String, val fa: String, val en: String, val host: String)

    val sites: List<SitePreset> = listOf(
        SitePreset("instagram", "اینستاگرام", "Instagram", "www.instagram.com"),
        SitePreset("youtube", "یوتیوب", "YouTube", "www.youtube.com"),
        SitePreset("telegram", "تلگرام", "Telegram", "telegram.org"),
        SitePreset("whatsapp", "واتساپ", "WhatsApp", "web.whatsapp.com"),
        SitePreset("x", "ایکس (توییتر)", "X (Twitter)", "x.com"),
        SitePreset("facebook", "فیسبوک", "Facebook", "www.facebook.com"),
        SitePreset("openai", "چت‌جی‌پی‌تی", "ChatGPT", "chatgpt.com"),
        SitePreset("anthropic", "کلود", "Claude", "claude.ai"),
        SitePreset("google", "گوگل", "Google", "www.google.com"),
        SitePreset("github", "گیت‌هاب", "GitHub", "github.com"),
        SitePreset("steam", "استیم", "Steam", "store.steampowered.com"),
        SitePreset("discord", "دیسکورد", "Discord", "discord.com"),
        SitePreset("spotify", "اسپاتیفای", "Spotify", "open.spotify.com"),
        SitePreset("netflix", "نتفلیکس", "Netflix", "www.netflix.com"),
        SitePreset("twitch", "توئیچ", "Twitch", "www.twitch.tv"),
        SitePreset("reddit", "ردیت", "Reddit", "www.reddit.com"),
        SitePreset("wikipedia", "ویکی‌پدیا", "Wikipedia", "www.wikipedia.org"),
        SitePreset("cloudflare", "کلادفلر", "Cloudflare", "www.cloudflare.com")
    )

    /* ---------------- پشتیبان‌گیری ---------------- */

    /** خروجی JSON از همهٔ تنظیمات مهم؛ فقط محلی می‌ماند و کاربر خودش کپی می‌کند */
    fun backup(): String {
        val o = JSONObject()
        o.put("app", "netgozar")
        o.put("version", 1)
        o.put("at", System.currentTimeMillis())
        val servers = JSONArray()
        Prefs.servers().forEach { servers.put(it.toJson()) }
        o.put("servers", servers)
        o.put("groups", JSONArray(Prefs.groups()))
        o.put("selected", Prefs.selectedId)
        o.put("subUrls", Prefs.subUrls)
        o.put("customSites", Prefs.customSites)
        o.put("sanctionCustom", Prefs.sanctionCustom)
        o.put("dnsProvider", Prefs.dnsProviderId)
        o.put("dnsPrimary", Prefs.dnsPrimary)
        o.put("dnsSecondary", Prefs.dnsSecondary)
        o.put("dnsMode", Prefs.dnsMode)
        o.put("routingMode", Prefs.routingMode)
        o.put("irDirect", Prefs.irDirect)
        o.put("muxEnabled", Prefs.muxEnabled)
        o.put("muxConcurrency", Prefs.muxConcurrency)
        o.put("ipv6", Prefs.ipv6)
        o.put("rulesDirect", Prefs.rulesDirect)
        o.put("rulesProxy", Prefs.rulesProxy)
        o.put("rulesBlock", Prefs.rulesBlock)
        return o.toString(2)
    }

    /** بازیابی از متن JSON؛ true یعنی حداقل یک بخش معتبر خوانده شد */
    fun restore(text: String): Boolean {
        val o = try { JSONObject(text.trim()) } catch (_: Exception) { return false }
        if (o.optString("app", "") != "netgozar") return false

        o.optJSONArray("servers")?.let { arr ->
            val list = mutableListOf<Server>()
            for (i in 0 until arr.length()) {
                val so = arr.optJSONObject(i) ?: continue
                val s = Server.fromJson(so)
                if (s.address.isNotEmpty()) list.add(s)
            }
            if (list.isNotEmpty()) Prefs.saveServers(list)
        }
        o.optJSONArray("groups")?.let { arr ->
            val g = mutableListOf<String>()
            for (i in 0 until arr.length()) arr.optString(i, "").takeIf { it.isNotBlank() }?.let { g.add(it) }
            Prefs.saveGroups(g)
        }
        o.optString("selected", "").takeIf { it.isNotBlank() }?.let { Prefs.selectedId = it }
        o.optString("subUrls", "").let { if (it.isNotBlank()) Prefs.subUrls = it }
        o.optString("customSites", "").let { if (it.isNotBlank()) Prefs.customSites = it }
        o.optString("sanctionCustom", "").let { if (it.isNotBlank()) Prefs.sanctionCustom = it }
        o.optString("dnsProvider", "").takeIf { it.isNotBlank() }?.let { Prefs.dnsProviderId = it }
        o.optString("dnsPrimary", "").takeIf { it.isNotBlank() }?.let { Prefs.dnsPrimary = it }
        o.optString("dnsSecondary", "").takeIf { it.isNotBlank() }?.let { Prefs.dnsSecondary = it }
        o.optString("dnsMode", "").takeIf { it.isNotBlank() }?.let { Prefs.dnsMode = it }
        o.optString("routingMode", "").takeIf { it.isNotBlank() }?.let { Prefs.routingMode = it }
        if (o.has("irDirect")) Prefs.irDirect = o.optBoolean("irDirect", true)
        if (o.has("muxEnabled")) Prefs.muxEnabled = o.optBoolean("muxEnabled", false)
        if (o.has("muxConcurrency")) Prefs.muxConcurrency = o.optInt("muxConcurrency", 8)
        if (o.has("ipv6")) Prefs.ipv6 = o.optBoolean("ipv6", false)
        o.optString("rulesDirect", "").let { if (it.isNotBlank()) Prefs.rulesDirect = it }
        o.optString("rulesProxy", "").let { if (it.isNotBlank()) Prefs.rulesProxy = it }
        o.optString("rulesBlock", "").let { if (it.isNotBlank()) Prefs.rulesBlock = it }
        return true
    }
}
