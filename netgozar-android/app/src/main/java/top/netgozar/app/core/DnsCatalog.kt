package top.netgozar.app.core

/** یک ارائه‌دهندهٔ DNS با دو آدرس */
data class DnsProvider(
    val id: String,
    val name: String,
    val primary: String,
    val secondary: String,
    val tag: String,
    val category: String
)

/**
 * فهرست DNS — همان فهرست نسخهٔ ویندوز تا کاربر هر دو نسخه یک چیز ببیند.
 * دسته‌ها: gaming / sanction / isp / public / secure / family
 */
object DnsCatalog {
    val categories: List<Pair<String, String>> = listOf(
        "gaming" to "گیمینگ",
        "sanction" to "ضدتحریم",
        "isp" to "اپراتور",
        "public" to "عمومی",
        "secure" to "امن",
        "family" to "خانوادگی"
    )

    val all: List<DnsProvider> = listOf(
        DnsProvider("radar", "رادار گیم", "10.202.10.10", "10.202.10.11", "بازی و تحریم", "gaming"),
        DnsProvider("radar2", "رادار گیم ۲", "10.202.10.11", "10.202.10.10", "بازی", "gaming"),
        DnsProvider("electro-game", "الکترو گیم", "78.157.42.100", "78.157.42.101", "بازی و تحریم", "gaming"),
        DnsProvider("403-game", "۴۰۳ گیم", "10.202.10.202", "10.202.10.102", "بازی", "gaming"),
        DnsProvider("shecan", "شکن", "178.22.122.100", "185.51.200.2", "ضدتحریم", "sanction"),
        DnsProvider("electro", "الکترو", "78.157.42.100", "78.157.42.101", "ضدتحریم", "sanction"),
        DnsProvider("begzar", "بگذر", "185.55.226.26", "185.55.225.25", "ضدتحریم", "sanction"),
        DnsProvider("403", "۴۰۳", "10.202.10.202", "10.202.10.102", "ضدتحریم", "sanction"),
        DnsProvider("shelter", "شِلتر", "94.103.125.157", "94.103.125.158", "ضدتحریم", "sanction"),
        DnsProvider("hostiran", "هاست ایران", "172.29.0.100", "172.29.2.100", "ضدتحریم", "sanction"),
        DnsProvider("pishgaman", "پیشگامان", "5.202.100.100", "5.202.100.101", "ضدتحریم", "sanction"),
        DnsProvider("shatel", "شاتل", "85.15.1.14", "85.15.1.15", "اپراتور", "isp"),
        DnsProvider("asiatech", "آسیاتک", "185.161.112.112", "185.161.113.113", "اپراتور", "isp"),
        DnsProvider("cloudflare", "Cloudflare", "1.1.1.1", "1.0.0.1", "عمومی", "public"),
        DnsProvider("google", "Google", "8.8.8.8", "8.8.4.4", "عمومی", "public"),
        DnsProvider("opendns", "OpenDNS", "208.67.222.222", "208.67.220.220", "عمومی", "public"),
        DnsProvider("control-d", "Control D", "76.76.2.0", "76.76.10.0", "عمومی", "public"),
        DnsProvider("verisign", "Verisign", "64.6.64.6", "64.6.65.6", "عمومی", "public"),
        DnsProvider("yandex", "Yandex", "77.88.8.8", "77.88.8.1", "عمومی", "public"),
        DnsProvider("quad9", "Quad9", "9.9.9.9", "149.112.112.112", "امن", "secure"),
        DnsProvider("adguard", "AdGuard", "94.140.14.14", "94.140.15.15", "ضدتبلیغ", "secure"),
        DnsProvider("nextdns", "NextDNS", "45.90.28.0", "45.90.30.0", "امن", "secure"),
        DnsProvider("comodo", "Comodo", "8.26.56.26", "8.20.247.20", "امن", "secure"),
        DnsProvider("norton", "Norton", "199.85.126.10", "199.85.127.10", "امن", "secure"),
        DnsProvider("cloudflare-family", "Cloudflare Family", "1.1.1.3", "1.0.0.3", "خانوادگی", "family"),
        DnsProvider("opendns-family", "OpenDNS Family", "208.67.222.123", "208.67.220.123", "خانوادگی", "family"),
        DnsProvider("adguard-family", "AdGuard Family", "94.140.14.15", "94.140.15.16", "خانوادگی", "family"),
        DnsProvider("cleanbrowsing", "CleanBrowsing", "185.228.168.9", "185.228.169.9", "خانوادگی", "family")
    )

    /** DNSهای دستی خود کاربر که در صفحهٔ DNS ویرایش می‌شوند */
    fun custom(): List<DnsProvider> = Prefs.dnsCustomList()

    /** فهرست کامل: پایه + دستی‌های کاربر */
    fun everything(): List<DnsProvider> = all + custom()

    fun byId(id: String): DnsProvider? = everything().firstOrNull { it.id == id }
        ?: everything().firstOrNull { it.primary == id || it.secondary == id }

    fun current(): DnsProvider =
        byId(Prefs.dnsProviderId) ?: all.first { it.id == "cloudflare" }

    /** یک DNS دستی با شناسهٔ یکتا می‌سازد */
    fun newCustomId(): String = "own-" + java.util.UUID.randomUUID().toString().take(8)

    fun categoryLabel(cat: String): String =
        categories.firstOrNull { it.first == cat }?.second ?: cat

    /** آدرس‌هایی که به تونل داده می‌شود */
    fun tcpDns(): List<String> {
        val p = current()
        val first = Prefs.dnsPrimary.ifBlank { p.primary }
        val second = Prefs.dnsSecondary.ifBlank { p.secondary }
        return listOf(first, second).filter { it.isNotBlank() }.distinct()
    }

    /**
     * DNSهای داخل ایران (رادار، شکن، الکترو، ۴۰۳، بگذر، شِلتر، هاست‌ایران،
     * پیشگامان، شاتل، آسیاتک).
     *
     * این سرورها فقط از داخل ایران جواب می‌دهند: اگر پرس‌وجویشان از تونل
     * (یعنی از خود سرور خارجی) فرستاده شود، هیچ پاسخی نمی‌آید. پس مسیر
     * پرس‌وجو باید «مستقیم» باشد. برعکس، DNS خارجی مستقیم در ایران مسموم
     * یا کند می‌شود و باید از تونل برود.
     */
    private val domesticIds = setOf(
        "radar", "radar2", "electro-game", "403-game", "shecan", "electro",
        "begzar", "403", "shelter", "hostiran", "pishgaman", "shatel", "asiatech"
    )

    /** آیا این آدرس IP یک DNS داخلی است؟ (مبنای انتخاب مسیر مستقیم/تونل) */
    fun isDomestic(addr: String): Boolean {
        val a = addr.trim()
        if (a.isEmpty()) return false
        return all.any { it.id in domesticIds && (it.primary == a || it.secondary == a) }
    }

    /** همهٔ IPهای DNS داخلی فهرست؛ برای قاعدهٔ «پورت ۵۳ داخلی مستقیم» */
    fun domesticIps(): List<String> =
        all.filter { it.id in domesticIds }
            .flatMap { listOf(it.primary, it.secondary) }
            .filter { it.isNotBlank() }
            .distinct()
}

/**
 * سرورهایی که در «تست پینگ DNS» اندازه‌گیری می‌شوند:
 * چند DNS عمومی جهانی + چند DNS ایرانی پرکاربرد.
 */
object DnsPingPresets {
    fun all(): List<String> = listOf(
        // جهانی
        "1.1.1.1", "1.0.0.1",
        "8.8.8.8", "8.8.4.4",
        "9.9.9.9", "149.112.112.112",
        "208.67.222.222", "208.67.220.220",
        // ایران
        "178.22.122.100", "185.51.200.2",
        "10.202.10.10", "10.202.10.202",
        "78.157.42.100", "185.55.226.26"
    )
}
