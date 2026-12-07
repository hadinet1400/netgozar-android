package top.netgozar.app.core

/**
 * نمایش آدرس IP کاربر: یکی «الان» (بدون تونل) و یکی «از داخل تونل».
 * همان درخواست HTTP، وقتی VPN وصل است، خودکار از تونل عبور می‌کند؛
 * پس با مقایسهٔ دو نتیجه می‌فهمیم تونل واقعاً کار می‌کند.
 */
object IpInfo {

    data class Info(
        val ip: String,
        val country: String = "",
        val countryName: String = "",
        val city: String = "",
        val org: String = "",
        val source: String = ""
    ) {
        /** پرچم کشور به‌صورت ایموجی؛ اگر کد نامعتبر بود خالی برمی‌گردد */
        val flag: String get() = IpInfo.flagOf(country)
    }

    /** آخرین IP خوانده‌شده پیش از روشن شدن تونل (یعنی IP واقعی اینترنت) */
    @Volatile var beforeTunnel: Info? = null

    /** آخرین IP خروجی تونل؛ اعلان سرویس هم از همین می‌خواند */
    @Volatile var lastTunnel: Info? = null

    /** سرویس‌های سادهٔ برگرداندن IP؛ هر کدام جواب نداد بعدی امتحان می‌شود */
    // ترتیب مهم است: سرویس‌هایی که کشور و شهر هم می‌دهند اول‌اند تا
    // پرچم و نام کشور همیشه همراه IP نمایش داده شود. سرویس‌های فقط-IP
    // آخر هستند و فقط وقتی استفاده می‌شوند که بقیه جواب ندهند.
    private val endpoints = listOf(
        Triple("https://ipwho.is/", "ip", "ipwho"),
        Triple("https://ipapi.co/json/", "ip", "ipapi"),
        Triple("https://api.myip.com", "ip", "myip"),
        Triple("https://ip.seeip.org/json", "ip", "seeip"),
        Triple("https://api.ipify.org?format=json", "ip", "ipify")
    )

    private fun parseIp(body: String): Info {
        return try {
            val o = org.json.JSONObject(body)
            val ip = o.optString("ip", o.optString("ip_addr", "")).trim()
            val cc = o.optString("country_code", "").trim()
                .ifBlank { o.optString("cc", "").trim() }
                .ifBlank { o.optString("country", "").trim().takeIf { it.length == 2 } ?: "" }
            val conn = o.optJSONObject("connection")
            val org = o.optString("org", o.optString("asn_org", "")).trim()
                .ifBlank { conn?.optString("isp", "").orEmpty().trim() }
            // ipwho.is نام کشور را در «country» می‌دهد، نه country_name
            val name = o.optString("country_name", "").trim().ifBlank {
                o.optString("country", "").trim().takeIf { it.length > 2 } ?: ""
            }
            Info(
                ip = ip,
                country = cc.uppercase(),
                countryName = name,
                city = o.optString("city", "").trim(),
                org = org
            )
        } catch (_: Exception) {
            // بعضی سرویس‌ها فقط متن خام برمی‌گردانند
            val t = body.trim()
            if (t.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$"))) Info(t) else Info("")
        }
    }

    /**
     * درخواست از مسیر درست: در «حالت روت» ترافیک خود برنامه از قواعد
     * iptables بیرون است، پس مستقیم می‌رود مگر اینکه صریحاً از SOCKS
     * هسته فرستاده شود.
     */
    private fun callViaTunnel(url: String, timeoutMs: Int, ua: String): Net.Res {
        val st = top.netgozar.app.vpn.VpnState.flow.value
        val root = Prefs.rootMode && st.running && !st.dnsOnly
        return if (root) {
            Net.callSocks(top.netgozar.app.vpn.RootNat.SOCKS_PORT, url, "GET", null, timeoutMs, ua)
        } else {
            Net.call(url, "GET", null, timeoutMs, ua)
        }
    }

    fun fetch(timeoutMs: Int = 7000): Info? {
        for ((url, _, name) in endpoints) {
            val r = callViaTunnel(url, timeoutMs, "NetGozar/1.8")
            if (r.error.isNotEmpty() || r.status !in 200..299) continue
            val info = parseIp(r.body)
            if (info.ip.isNotEmpty()) return info.copy(source = name)
        }
        return null
    }

    /**
     * خواندن سریع IP خروجی: همهٔ سرویس‌ها هم‌زمان پرسیده می‌شوند و
     * اولین پاسخ درست برمی‌گردد. قبلاً سرویس‌ها یکی‌یکی امتحان می‌شدند و
     * روی اینترنت کند تا ۳۰ ثانیه طول می‌کشید؛ حالا معمولاً زیر دو ثانیه است.
     */
    fun fetchFast(timeoutMs: Int = 3500): Info? {
        val pool = java.util.concurrent.Executors.newFixedThreadPool(endpoints.size) { r ->
            Thread(r, "ng-ip").apply { isDaemon = true }
        }
        val queue = java.util.concurrent.LinkedBlockingQueue<Info>()
        try {
            endpoints.forEach { (url, _, name) ->
                pool.execute {
                    try {
                        val r = callViaTunnel(url, timeoutMs, "NetGozar/1.8")
                        if (r.error.isEmpty() && r.status in 200..299) {
                            val info = parseIp(r.body)
                            if (info.ip.isNotEmpty()) queue.offer(info.copy(source = name))
                        }
                    } catch (_: Throwable) { }
                }
            }
            val deadline = System.currentTimeMillis() + timeoutMs + 1500L
            // اولین پاسخ «با کشور» برنده است؛ پاسخ فقط-IP نگه داشته می‌شود
            // و اگر تا مهلت پاسخ کامل‌تری نیامد، همان برگردانده می‌شود.
            var plain: Info? = null
            while (System.currentTimeMillis() < deadline) {
                val got = queue.poll(300, java.util.concurrent.TimeUnit.MILLISECONDS) ?: continue
                if (got.country.isNotBlank()) return got
                if (plain == null) plain = got
            }
            if (plain != null) return plain
        } catch (_: Throwable) {
        } finally {
            pool.shutdownNow()
        }
        return null
    }

    /** بررسی دسترسی به یک دامنه از مسیر فعلی (تونل یا اینترنت آزاد) */
    fun reachable(domain: String, timeoutMs: Int = 6000): Boolean {
        val host = domain.trim().removePrefix("http://").removePrefix("https://").substringBefore('/')
        if (host.isEmpty()) return false
        val r = callViaTunnel("https://$host/", timeoutMs, "Mozilla/5.0 NetGozar")
        if (r.error.isEmpty() && r.status in 200..499) return true
        // بعضی سایت‌ها HEAD را نمی‌پذیرند؛ با GET دوباره امتحان می‌شود
        val g = callViaTunnel("https://$host/", timeoutMs, "Mozilla/5.0 NetGozar")
        return g.error.isEmpty() && g.status in 200..499
    }

    /** کد دوحرفی کشور → ایموجی پرچم */
    fun flagOf(cc: String): String {
        val code = cc.trim().uppercase()
        if (code.length != 2 || code.any { it < 'A' || it > 'Z' }) return ""
        val base = 0x1F1E6 - 'A'.code
        val a = Character.toChars(base + code[0].code)
        val b = Character.toChars(base + code[1].code)
        return String(a) + String(b)
    }

    /** نام فارسی کشور برای کدهای پرکاربرد سرورها */
    fun countryNameFa(cc: String): String {
        val code = cc.trim().uppercase()
        return when (code) {
            "IR" -> "ایران"; "TR" -> "ترکیه"; "DE" -> "آلمان"; "NL" -> "هلند"
            "FR" -> "فرانسه"; "GB" -> "بریتانیا"; "US" -> "آمریکا"; "CA" -> "کانادا"
            "AE" -> "امارات"; "FI" -> "فنلاند"; "SE" -> "سوئد"; "RU" -> "روسیه"
            "JP" -> "ژاپن"; "SG" -> "سنگاپور"; "IN" -> "هند"; "PL" -> "لهستان"
            "AT" -> "اتریش"; "CH" -> "سوئیس"; "IT" -> "ایتالیا"; "ES" -> "اسپانیا"
            "RO" -> "رومانی"; "UA" -> "اوکراین"; "KZ" -> "قزاقستان"; "AM" -> "ارمنستان"
            "GE" -> "گرجستان"; "AZ" -> "آذربایجان"; "IQ" -> "عراق"; "OM" -> "عمان"
            "QA" -> "قطر"; "KW" -> "کویت"; "SA" -> "عربستان"; "BH" -> "بحرین"
            "HK" -> "هنگ‌کنگ"; "KR" -> "کرهٔ جنوبی"; "AU" -> "استرالیا"; "BR" -> "برزیل"
            "MY" -> "مالزی"; "TH" -> "تایلند"; "VN" -> "ویتنام"; "ID" -> "اندونزی"
            "PT" -> "پرتغال"; "CZ" -> "چک"; "HU" -> "مجارستان"; "BG" -> "بلغارستان"
            "LV" -> "لتونی"; "LT" -> "لیتوانی"; "EE" -> "استونی"; "MD" -> "مولداوی"
            "AL" -> "آلبانی"; "RS" -> "صربستان"; "MK" -> "مقدونیه"; "BA" -> "بوسنی"
            "HR" -> "کرواسی"; "SI" -> "اسلوونی"; "SK" -> "اسلواکی"; "NO" -> "نروژ"
            "DK" -> "دانمارک"; "BE" -> "بلژیک"; "IE" -> "ایرلند"; "LU" -> "لوکزامبورگ"
            "IS" -> "ایسلند"; "MT" -> "مالت"; "CY" -> "قبرس"; "GR" -> "یونان"
            "EG" -> "مصر"; "PK" -> "پاکستان"; "AF" -> "افغانستان"
            "TJ" -> "تاجیکستان"; "UZ" -> "ازبکستان"; "KG" -> "قرقیزستان"; "TM" -> "ترکمنستان"
            "MN" -> "مغولستان"; "NP" -> "نپال"; "BD" -> "بنگلادش"; "LK" -> "سریلانکا"
            "PH" -> "فیلیپین"; "TW" -> "تایوان"; "NZ" -> "نیوزیلند"; "ZA" -> "آفریقای جنوبی"
            "NG" -> "نیجریه"; "KE" -> "کنیا"; "MA" -> "مراکش"; "TN" -> "تونس"
            "DZ" -> "الجزایر"; "JO" -> "اردن"; "LB" -> "لبنان"; "SY" -> "سوریه"
            else -> ""
        }
    }

    /** نام کشور: فارسی اگر موجود بود، وگرنه همان نام انگلیسی سرویس */
    fun countryLabel(info: Info, fa: Boolean): String {
        val faName = countryNameFa(info.country)
        return when {
            fa && faName.isNotEmpty() -> faName
            info.countryName.isNotEmpty() -> info.countryName
            info.country.isNotEmpty() -> info.country
            else -> ""
        }
    }
}
