package top.netgozar.app.core

/**
 * «سایت‌های من» — کاربر خودش لینک سایت را وارد می‌کند و برنامه
 * دامنهٔ اصلی و دامنه‌های وابسته (CDN، احراز هویت، زیردامنه‌ها) را
 * خودکار پیدا می‌کند تا سایت بدون تونل هم کامل باز شود.
 *
 * نکته: در Xray قاعدهٔ domain:example.com خودش همهٔ زیردامنه‌ها را
 * پوشش می‌دهد؛ چیزی که این‌جا اضافه می‌شود دامنه‌های *همکار* است
 * (مثل cdninstagram.com برای instagram.com) که وگرنه باز نمی‌شوند.
 */
object SiteRules {

    /** پیشوندهای رایج؛ برای نمایش در فهرست و برای دامنه‌های بدون قاعدهٔ domain: */
    private val commonPrefixes = listOf(
        "www", "m", "api", "cdn", "static", "media", "img", "video",
        "assets", "edge", "ws", "socket", "login", "auth", "accounts", "upload"
    )

    /** دامنه‌های همکار سرویس‌های پرکاربرد (بر اساس دامنهٔ پایه) */
    private val related: Map<String, List<String>> = mapOf(
        "instagram.com" to listOf("cdninstagram.com", "fbcdn.net", "facebook.com", "fb.com", "ig.me", "threads.net"),
        "facebook.com" to listOf("fbcdn.net", "fb.com", "messenger.com", "instagram.com", "cdninstagram.com"),
        "threads.net" to listOf("instagram.com", "cdninstagram.com", "fbcdn.net"),
        "youtube.com" to listOf("youtu.be", "googlevideo.com", "ytimg.com", "youtube-nocookie.com", "ggpht.com", "gstatic.com"),
        "youtu.be" to listOf("youtube.com", "googlevideo.com", "ytimg.com", "ggpht.com"),
        "twitter.com" to listOf("x.com", "twimg.com", "t.co", "twitter.co"),
        "x.com" to listOf("twitter.com", "twimg.com", "t.co"),
        "telegram.org" to listOf("t.me", "telegram.me", "telegra.ph", "telesco.pe", "tdesktop.com", "telegram-cdn.org"),
        "t.me" to listOf("telegram.org", "telegram.me", "telegra.ph", "telesco.pe"),
        "whatsapp.com" to listOf("whatsapp.net", "wa.me", "fbcdn.net"),
        "openai.com" to listOf("chatgpt.com", "oaistatic.com", "oaiusercontent.com", "auth0.com"),
        "chatgpt.com" to listOf("openai.com", "oaistatic.com", "oaiusercontent.com"),
        "netflix.com" to listOf("nflxvideo.net", "nflximg.net", "nflxext.com", "nflxso.net"),
        "spotify.com" to listOf("scdn.co", "spotifycdn.com", "spotify.link"),
        "discord.com" to listOf("discordapp.com", "discordapp.net", "discord.gg", "discord.media"),
        "twitch.tv" to listOf("ttvnw.net", "jtvnw.net", "twitchcdn.net"),
        "reddit.com" to listOf("redd.it", "redditmedia.com", "redditstatic.com"),
        "linkedin.com" to listOf("licdn.com", "lnkd.in"),
        "pinterest.com" to listOf("pinimg.com"),
        "tiktok.com" to listOf("tiktokcdn.com", "tiktokv.com", "musical.ly", "byteoversea.com"),
        "github.com" to listOf("githubusercontent.com", "githubassets.com", "github.io", "ghcr.io"),
        "gitlab.com" to listOf("gitlab.io", "gitlab-static.net"),
        "cloudflare.com" to listOf("cloudflare-dns.com", "cf-dns.com"),
        "google.com" to listOf("googleapis.com", "gstatic.com", "googleusercontent.com", "gmail.com", "googlevideo.com"),
        "gmail.com" to listOf("google.com", "googleapis.com", "gstatic.com", "googleusercontent.com"),
        "microsoft.com" to listOf("live.com", "office.com", "microsoftonline.com", "msftconnecttest.com", "windowsupdate.com"),
        "office.com" to listOf("microsoft.com", "microsoftonline.com", "live.com", "office.net"),
        "apple.com" to listOf("icloud.com", "mzstatic.com", "apple-cloudkit.com"),
        "amazon.com" to listOf("media-amazon.com", "ssl-images-amazon.com", "amazonaws.com", "a2z.com"),
        "steampowered.com" to listOf("steamcommunity.com", "steamstatic.com", "steamcontent.com", "steamserver.net"),
        "epicgames.com" to listOf("epicgames.dev", "unrealengine.com", "fortnite.com"),
        "riotgames.com" to listOf("leagueoflegends.com", "playvalorant.com", "riotcdn.net"),
        "battle.net" to listOf("blizzard.com", "blzstatic.cn"),
        "playstation.com" to listOf("playstation.net", "sonyentertainmentnetwork.com"),
        "xbox.com" to listOf("xboxlive.com", "xboxservices.com"),
        "speedtest.net" to listOf("ookla.com", "speedtestcustom.com"),
        "soundcloud.com" to listOf("sndcdn.com"),
        "vimeo.com" to listOf("vimeocdn.com"),
        "dailymotion.com" to listOf("dmcdn.net"),
        "medium.com" to listOf("mediumcdn.com"),
        "notion.so" to listOf("notion.site", "notionusercontent.com"),
        "figma.com" to listOf("figma-alpha-api.s3.us-west-2.amazonaws.com"),
        "zoom.us" to listOf("zoom.com", "zoomgov.com"),
        "canva.com" to listOf("canva.cn"),
        "dropbox.com" to listOf("dropboxstatic.com", "dropboxusercontent.com"),
        "wikipedia.org" to listOf("wikimedia.org", "wikipedia.com"),
        "yahoo.com" to listOf("yimg.com"),
        "bing.com" to listOf("bing.net", "msn.com"),
        "duckduckgo.com" to listOf("duckduckgo.com"),
        "torproject.org" to listOf("torproject.net", "tpo.nl")
    )

    private val multiPartTlds = listOf(
        "co.uk", "com.au", "co.jp", "com.br", "co.in", "com.tr", "co.ir", "com.de",
        "net.au", "org.uk", "ac.uk", "gov.uk", "com.cn", "com.hk", "com.sg", "com.mx"
    )

    /** ورودی کاربر را به دامنهٔ تمیز تبدیل می‌کند؛ نامعتبر → null */
    fun normalize(raw: String): String? {
        var s = raw.trim().lowercase()
        if (s.isEmpty()) return null
        s = s.substringBefore(' ').substringBefore('\t').substringBefore('\n')
        s = s.removePrefix("http://").removePrefix("https://").removePrefix("vless://")
            .removePrefix("vmess://").removePrefix("trojan://").removePrefix("ss://")
        s = s.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore('@')
        s = s.substringBefore(':')
        s = s.trimEnd('.')
        if (s.startsWith("*.")) s = s.removePrefix("*.")
        if (s.startsWith("www.")) s = s.removePrefix("www.")
        if (s.length < 3 || s.length > 190) return null
        if (!s.contains('.')) return null
        if (!s.matches(Regex("^[a-z0-9._-]+$"))) return null
        if (s.startsWith('.') || s.startsWith('-') || s.endsWith('-')) return null
        if (s.endsWith(".local") || s.endsWith(".lan") || s.endsWith(".invalid")) return null
        // IP خالص را به‌عنوان دامنه نمی‌پذیریم
        if (s.matches(Regex("^[0-9.]+$"))) return null
        return s
    }

    /** دامنهٔ ثبت‌شده: cdn.news.example.co.uk → example.co.uk */
    fun registrable(domain: String): String {
        val parts = domain.split('.')
        if (parts.size <= 2) return domain
        val tail = parts.takeLast(2).joinToString(".")
        if (multiPartTlds.contains(tail) && parts.size >= 3) return parts.takeLast(3).joinToString(".")
        return tail
    }

    /** دامنه‌های همکار + زیردامنه‌های پرتکرار (بدون تکرار) */
    fun expand(domain: String, withPrefixes: Boolean = true): List<String> {
        val base = registrable(domain)
        val out = LinkedHashSet<String>()
        out.add(domain)
        related[domain]?.let { out.addAll(it) }
        if (base != domain) related[base]?.let { out.addAll(it) }
        if (withPrefixes) {
            // فقط زیردامنه‌های دامنهٔ پایه؛ خودِ domain: در Xray زیردامنه‌ها را می‌گیرد
            commonPrefixes.take(6).forEach { out.add("$it.$base") }
        }
        return out.filter { it.isNotBlank() }.distinct()
    }

    /** آیا دامنه از قبل در فهرست (با احتساب زیردامنه) هست؟ */
    fun contains(list: List<String>, domain: String): Boolean {
        val base = registrable(domain)
        return list.any { d ->
            val e = registrable(d)
            e == base || d == domain
        }
    }

    fun parse(raw: String): List<String> =
        raw.split('\n', ',', ';', ' ')
            .mapNotNull { normalize(it) }
            .distinct()

    fun join(list: List<String>): String = list.distinct().joinToString("\n")

    /**
     * زیردامنه‌های واقعی را از گواهی‌های عمومی (crt.sh) می‌گیرد.
     * اگر شبکه بسته بود یا پاسخی نیامد، فهرست خالی برمی‌گردد و
     * برنامه با همان فهرست محلی کار می‌کند.
     */
    fun fetchSubdomains(domain: String, timeoutMs: Int = 6000): List<String> {
        val base = registrable(domain)
        return try {
            val url = "https://crt.sh/?q=" + java.net.URLEncoder.encode("%." + base, "UTF-8") + "&output=json"
            val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("User-Agent", "NetGozar/2.6")
            conn.setRequestProperty("Accept", "application/json")
            val text = try {
                if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().readText() else ""
            } finally { conn.disconnect() }
            if (text.isBlank()) return emptyList()
            val arr = org.json.JSONArray(text)
            val out = LinkedHashSet<String>()
            var i = 0
            while (i < arr.length() && out.size < 80) {
                val nameValue = arr.optJSONObject(i)?.optString("name_value", "").orEmpty()
                nameValue.split('\n').forEach { raw ->
                    val n = raw.trim().lowercase().removePrefix("*.")
                    if (n.endsWith(".$base") && n.count { it == '.' } <= 3 && n.length < 80) out.add(n)
                }
                i++
            }
            out.toList()
        } catch (_: Throwable) {
            emptyList()
        }
    }
}
