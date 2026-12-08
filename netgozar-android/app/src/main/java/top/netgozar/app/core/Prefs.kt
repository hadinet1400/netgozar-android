package top.netgozar.app.core

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import org.json.JSONArray
import java.security.MessageDigest

/** سایتی که کاربر خودش با عنوان و دسته اضافه کرده */
data class MySite(val domain: String, val title: String, val cat: String)

/**
 * ذخیره‌سازی محلی. عمداً از DataStore استفاده نشده تا بیلد سبک و بدون
 * وابستگی اضافه بماند و همین یک فایل تنها منبع تنظیمات باشد.
 */
object Prefs {
    private const val FILE = "netgozar"
    private lateinit var sp: SharedPreferences
    private var cachedMachineId: String? = null

    fun init(ctx: Context) {
        if (!::sp.isInitialized) sp = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    @Volatile private var appContext: Context? = null

    private fun s(): SharedPreferences = sp

    /** دسترسی خام برای ماژول‌هایی مثل قفل برنامه */
    fun raw(): SharedPreferences = sp

    /* ---------------- سریال و دستگاه ---------------- */
    var serial: String
        get() = s().getString("serial", "").orEmpty()
        set(v) { s().edit().putString("serial", v.trim().uppercase()).apply() }

    val hasSerial: Boolean get() = SERIAL_RE.matches(serial)

    /** هدیهٔ نصب: یک بار درخواست شود */
    var trialDone: Boolean
        get() = s().getBoolean("trial_done", false)
        set(v) = s().edit().putBoolean("trial_done", v).apply()

    /** بنر «هدیه فعال شد» هنوز بسته نشده */
    var trialBanner: Boolean
        get() = s().getBoolean("trial_banner", false)
        set(v) = s().edit().putBoolean("trial_banner", v).apply()

    /** آدرس Worker کلادفلر که کاربر ساخته است (تحریم‌شکن سبک) */
    var workerUrl: String
        get() = s().getString("worker_url", "").orEmpty()
        set(v) { s().edit().putString("worker_url", v.trim()).apply() }

    /** مصرف ثبت‌شده روی اشتراک (فقط وقتی از سرور اشتراک استفاده شده) */
    var usageSubBytes: Long
        get() = s().getLong("usage_sub_bytes", 0L)
        set(v) = s().edit().putLong("usage_sub_bytes", v).apply()

    /** مصرف روی سرورهای خارج از اشتراک (کم نمی‌شود، فقط آمار) */
    var usageOtherBytes: Long
        get() = s().getLong("usage_other_bytes", 0L)
        set(v) = s().edit().putLong("usage_other_bytes", v).apply()

    /** ایمیل خرید؛ برای بازیابی سریال */
    var recoverEmail: String
        get() = s().getString("recover_email", "").orEmpty()
        set(v) { s().edit().putString("recover_email", v.trim().lowercase()).apply() }

    /** شمارهٔ موبایل کاربر؛ برای خرید بدون سریال و پیگیری سفارش */
    var phone: String
        get() = s().getString("user_phone", "").orEmpty()
        set(v) { s().edit().putString("user_phone", v.trim()).apply() }

    val machineId: String
        get() {
            cachedMachineId?.let { return it }
            val saved = s().getString("machine_id", "").orEmpty()
            if (saved.length == 32) { cachedMachineId = saved; return saved }
            val raw = buildString {
                append(s().getString("android_id", "").orEmpty())
                append('|'); append(android.os.Build.MANUFACTURER)
                append('|'); append(android.os.Build.MODEL)
                append('|'); append(s().getString("install_salt", "").orEmpty())
                append("|netgozar")
            }
            val md = MessageDigest.getInstance("SHA-256")
            val hex = md.digest(raw.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)
            cachedMachineId = hex
            s().edit().putString("machine_id", hex).apply()
            return hex
        }

    /**
     * شناسهٔ پایدار دستگاه (بدون نمک تصادفی) — برای اینکه هدیهٔ نصب با
     * پاک‌کردن دادهٔ برنامه دوباره گرفته نشود. روی همان گوشی ثابت می‌ماند.
     */
    val deviceHint: String
        get() {
            val raw = buildString {
                append(s().getString("android_id", "").orEmpty())
                append('|'); append(android.os.Build.MANUFACTURER)
                append('|'); append(android.os.Build.MODEL)
                append("|ng-hint")
            }
            return try {
                java.security.MessageDigest.getInstance("SHA-256")
                    .digest(raw.toByteArray())
                    .joinToString("") { "%02x".format(it) }
                    .take(32)
            } catch (_: Exception) { machineId }
        }

    /** شناسهٔ نصب پایدار برای ثبت دستگاه در پنل سایت */
    val installId: String
        get() {
            val saved = s().getString("install_id", "").orEmpty()
            if (saved.isNotBlank()) return saved
            val id = java.util.UUID.randomUUID().toString()
            s().edit().putString("install_id", id).apply()
            return id
        }

    /** تعداد دفعات اجرای برنامه (برای پنل) */
    var launchCount: Int
        get() = s().getInt("launch_count", 0)
        set(v) { s().edit().putInt("launch_count", v).apply() }

    /** دسترسی به Context برای درخواست‌های شبکه‌ای */
    val ctx: Context? get() = appContext

    fun ensureIdentity(ctx: Context) {
        appContext = ctx
        val e = s().edit()
        if (s().getString("android_id", "").isNullOrEmpty()) {
            val id = try {
                Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
            } catch (e: Exception) { "" }
            e.putString("android_id", id)
        }
        if (s().getString("install_salt", "").isNullOrEmpty()) {
            e.putString("install_salt", java.util.UUID.randomUUID().toString())
        }
        e.apply()
    }

    /* ---------------- آدرس‌ها ---------------- */
    var apiBase: String
        get() = s().getString("api_base", Api.DEFAULT_API).orEmpty()
        set(v) { s().edit().putString("api_base", v).apply() }

    var siteUrl: String
        get() = s().getString("site_url", Api.DEFAULT_SITE).orEmpty()
        set(v) { s().edit().putString("site_url", v).apply() }

    /* ---------------- تنظیمات کاربر ---------------- */
    var language: String
        get() = s().getString("language", "fa").orEmpty()
        set(v) { s().edit().putString("language", if (v == "en") "en" else "fa").apply() }

    /** تم برنامه: system از تنظیمات گوشی پیروی می‌کند، light روشن، dark تیره */
    var themeMode: String
        get() = s().getString("theme_mode", "system").orEmpty()
        set(v) {
            s().edit().putString("theme_mode", if (v in listOf("light", "dark", "system")) v else "system").apply()
        }

    /** خوش‌آمدگویی و راهنمای اولین اجرا نمایش داده شده است */
    var onboarded: Boolean
        get() = s().getBoolean("onboarded", false)
        set(v) = s().edit().putBoolean("onboarded", v).apply()

    /** آخرین باری که بنر حمایت مالی نمایش داده شد (میلی‌ثانیه) */
    var donateBannerAt: Long
        get() = s().getLong("donate_banner_at", 0L)
        set(v) = s().edit().putLong("donate_banner_at", v).apply()

    var autoConnect: Boolean
        get() = s().getBoolean("auto_connect", false)
        set(v) = s().edit().putBoolean("auto_connect", v).apply()

    var killSwitch: Boolean
        get() = s().getBoolean("kill_switch", false)
        set(v) = s().edit().putBoolean("kill_switch", v).apply()

    /**
     * IPv6 روی تونل. پیش‌فرض خاموش است.
     *
     * اگر تونل آدرس و مسیر IPv6 داشته باشد ولی شبکه/سرور IPv6 را رد نکند،
     * برنامه‌ها ابتدا IPv6 را امتحان می‌کنند، جواب نمی‌گیرند و چند ثانیه
     * معطل می‌مانند؛ نتیجه «وصل است ولی کاری نمی‌کند» می‌شود. به همین دلیل
     * مثل v2rayNG فقط وقتی روشن می‌شود که کاربر خودش بخواهد.
     */
    var ipv6: Boolean
        get() = s().getBoolean("ipv6", false)
        set(v) = s().edit().putBoolean("ipv6", v).apply()

    /**
     * حالت روت (TPROXY): بدون VpnService، با iptables و خود هسته.
     *
     * برای گوشی روت‌شده. همهٔ برنامه‌ها پوشش داده می‌شوند و نیازی به
     * پنجرهٔ اجازهٔ VPN نیست؛ انتخاب برنامه‌ها در این حالت اعمال نمی‌شود.
     */
    var rootMode: Boolean
        get() = s().getBoolean("root_mode", false)
        set(v) = s().edit().putBoolean("root_mode", v).apply()

    /**
     * علامت «قواعد iptables همین حالا نوشته شده‌اند».
     *
     * اگر برنامه یا سرویس ناگهانی کشته شود، قواعد در حافظهٔ گوشی می‌مانند
     * و ترافیک را قطع می‌کنند؛ در اجرای بعدی با همین پرچم پاک می‌شوند.
     */
    var rootActive: Boolean
        get() = s().getBoolean("root_active", false)
        set(v) = s().edit().putBoolean("root_active", v).apply()

    /**
     * شکستن بستهٔ آغازین TLS (fragment) برای رد شدن از فیلتر SNI.
     * پیش‌فرض خاموش؛ روی سرورهای TCP (VLESS/VMess/Trojan/SS) کار می‌کند.
     */
    var fragmentTls: Boolean
        get() = s().getBoolean("fragment_tls", false)
        set(v) = s().edit().putBoolean("fragment_tls", v).apply()

    var notifyNew: Boolean
        get() = s().getBoolean("notify_new", true)
        set(v) = s().edit().putBoolean("notify_new", v).apply()

    /** نمایش سرعت لحظه‌ای دانلود/آپلود داخل اعلان */
    var notifySpeed: Boolean
        get() = s().getBoolean("notify_speed", true)
        set(v) = s().edit().putBoolean("notify_speed", v).apply()

    /* ---------------- سرورها ---------------- */
    fun servers(): MutableList<Server> {
        val out = mutableListOf<Server>()
        try {
            val arr = JSONArray(s().getString("servers", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val sv = Server.fromJson(o)
                if (sv.address.isNotEmpty()) out.add(sv.normalize())
            }
        } catch (_: Exception) { }
        return out
    }

    fun saveServers(list: List<Server>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        s().edit().putString("servers", arr.toString()).apply()
    }

    var selectedId: String
        get() = s().getString("selected_id", "").orEmpty()
        set(v) { s().edit().putString("selected_id", v).apply() }

    fun selected(): Server? {
        val id = selectedId
        val list = servers()
        return list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }

    /* ---------------- گروه‌های سرور ---------------- */
    fun groups(): MutableList<String> {
        val raw = s().getString("server_groups", "").orEmpty()
        return raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
    }

    fun saveGroups(list: List<String>) {
        val clean = list.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        s().edit().putString("server_groups", clean.joinToString("\n")).apply()
    }

    fun addGroup(name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        val g = groups()
        if (!g.contains(n)) { g.add(n); saveGroups(g) }
    }

    fun removeGroup(name: String) {
        saveGroups(groups().filter { it != name })
        // اعضای گروه حذف‌شده به «بدون گروه» برمی‌گردند
        val list = servers()
        var changed = false
        list.forEach { if (it.group == name) { it.group = ""; changed = true } }
        if (changed) saveServers(list)
    }

    fun renameGroup(from: String, to: String) {
        val n = to.trim()
        if (n.isEmpty()) return
        saveGroups(groups().map { if (it == from) n else it })
        val list = servers()
        var changed = false
        list.forEach { if (it.group == from) { it.group = n; changed = true } }
        if (changed) saveServers(list)
    }

    fun collapsedGroups(): MutableSet<String> =
        s().getString("group_collapsed", "").orEmpty()
            .split('\n').map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()

    fun setGroupCollapsed(name: String, collapsed: Boolean) {
        val set = collapsedGroups()
        if (collapsed) set.add(name) else set.remove(name)
        s().edit().putString("group_collapsed", set.joinToString("\n")).apply()
    }

    fun moveToGroup(serverId: String, group: String) {
        val list = servers()
        var changed = false
        list.forEach { if (it.id == serverId) { it.group = group; changed = true } }
        if (changed) saveServers(list)
        if (group.isNotEmpty()) addGroup(group)
    }

    /* ---------------- DNS ---------------- */
    /** نوع DNS: tunnel = از داخل تونل، off = بدون تغییر، custom = سرورهای انتخابی */
    var dnsMode: String
        get() = s().getString("dns_mode", "tunnel").orEmpty()
        set(v) { s().edit().putString("dns_mode", v).apply() }

    var dnsPrimary: String
        get() = s().getString("dns_primary", "1.1.1.1").orEmpty()
        set(v) { s().edit().putString("dns_primary", v.trim()).apply() }

    var dnsSecondary: String
        get() = s().getString("dns_secondary", "8.8.8.8").orEmpty()
        set(v) { s().edit().putString("dns_secondary", v.trim()).apply() }

    var dnsProviderId: String
        get() = s().getString("dns_provider", "cloudflare").orEmpty()
        set(v) { s().edit().putString("dns_provider", v).apply() }

    /** DNSهای دستی کاربر به‌صورت JSON: [{id,name,primary,secondary}] */
    var dnsCustomRaw: String
        get() = s().getString("dns_custom", "[]").orEmpty()
        set(v) { s().edit().putString("dns_custom", v).apply() }

    fun dnsCustomList(): List<DnsProvider> {
        val out = mutableListOf<DnsProvider>()
        try {
            val arr = org.json.JSONArray(dnsCustomRaw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val p = o.optString("primary", "").trim()
                if (p.isEmpty()) continue
                out.add(
                    DnsProvider(
                        id = o.optString("id", "own-$i"),
                        name = o.optString("name", p),
                        primary = p,
                        secondary = o.optString("secondary", "").trim(),
                        tag = o.optString("tag", "دستی"),
                        category = "own"
                    )
                )
            }
        } catch (_: Exception) { }
        return out
    }

    fun saveDnsCustom(list: List<DnsProvider>) {
        val arr = org.json.JSONArray()
        list.forEach { d ->
            arr.put(org.json.JSONObject()
                .put("id", d.id).put("name", d.name)
                .put("primary", d.primary).put("secondary", d.secondary))
        }
        dnsCustomRaw = arr.toString()
    }

    var blockQuic: Boolean
        get() = s().getBoolean("block_quic", false)
        set(v) = s().edit().putBoolean("block_quic", v).apply()

    /* ---------------- مسیریابی ---------------- */
    var routingMode: String
        get() = s().getString("routing_mode", "smart").orEmpty()
        set(v) { s().edit().putString("routing_mode", if (v == "global") "global" else "smart").apply() }

    var irDirect: Boolean
        get() = s().getBoolean("ir_direct", true)
        set(v) = s().edit().putBoolean("ir_direct", v).apply()

    var presetTelegram: Boolean
        get() = s().getBoolean("preset_telegram", false)
        set(v) = s().edit().putBoolean("preset_telegram", v).apply()

    var presetYoutube: Boolean
        get() = s().getBoolean("preset_youtube", false)
        set(v) = s().edit().putBoolean("preset_youtube", v).apply()

    var presetInstagram: Boolean
        get() = s().getBoolean("preset_instagram", false)
        set(v) = s().edit().putBoolean("preset_instagram", v).apply()

    var presetAds: Boolean
        get() = s().getBoolean("preset_ads", false)
        set(v) = s().edit().putBoolean("preset_ads", v).apply()

    /** قوانین دستی؛ هر خط یک قاعده. پشتیبانی domain: / full: / regexp: و CIDR */
    var rulesDirect: String
        get() = s().getString("rules_direct", "").orEmpty()
        set(v) { s().edit().putString("rules_direct", v).apply() }

    var rulesProxy: String
        get() = s().getString("rules_proxy", "").orEmpty()
        set(v) { s().edit().putString("rules_proxy", v).apply() }

    var rulesBlock: String
        get() = s().getString("rules_block", "").orEmpty()
        set(v) { s().edit().putString("rules_block", v).apply() }

    /** لینک‌های اشتراک خارجی که کاربر خودش اضافه کرده (هر خط یکی) */
    var subUrls: String
        get() = s().getString("sub_urls", "").orEmpty()
        set(v) { s().edit().putString("sub_urls", v).apply() }

    /** لینک کوتاه اشتراک همین دستگاه (اگر سرور ساخته باشد) */
    var shortSubLink: String
        get() = s().getString("short_sub_link", "").orEmpty()
        set(v) { s().edit().putString("short_sub_link", v.trim()).apply() }

    fun addSubUrl(url: String) {
        val clean = url.trim()
        if (clean.isEmpty()) return
        val list = subUrls.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        if (!list.contains(clean)) list.add(clean)
        subUrls = list.joinToString("\n")
    }

    fun removeSubUrl(url: String) {
        val list = subUrls.split('\n').map { it.trim() }.filter { it.isNotEmpty() && it != url.trim() }
        subUrls = list.joinToString("\n")
    }

    /* ---------------- سایت‌های من با عنوان و دسته ---------------- */

    /**
     * سایت‌های دستی با عنوان فارسی و دسته؛ JSON آرایه‌ای از
     * [{domain,title,cat}] تا کاربر خودش دسته بسازد.
     */
    var mySitesRaw: String
        get() = s().getString("my_sites", "[]").orEmpty()
        set(v) { s().edit().putString("my_sites", v).apply() }

    fun mySites(): MutableList<MySite> {
        val out = mutableListOf<MySite>()
        try {
            val arr = org.json.JSONArray(mySitesRaw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val d = o.optString("domain", "").trim()
                if (d.isEmpty()) continue
                out.add(
                    MySite(
                        domain = d,
                        title = o.optString("title", "").trim().ifBlank { d },
                        cat = o.optString("cat", "own").trim().ifBlank { "own" }
                    )
                )
            }
        } catch (_: Exception) { }
        return out
    }

    fun saveMySites(list: List<MySite>) {
        val arr = org.json.JSONArray()
        list.forEach { m ->
            arr.put(org.json.JSONObject().put("domain", m.domain).put("title", m.title).put("cat", m.cat))
        }
        mySitesRaw = arr.toString()
    }

    fun addMySite(domain: String, title: String, cat: String) {
        val d = domain.trim().removePrefix("https://").removePrefix("http://").substringBefore('/')
        if (d.isEmpty()) return
        val list = mySites()
        val idx = list.indexOfFirst { it.domain.equals(d, true) }
        val item = MySite(d, title.trim().ifBlank { d }, cat.trim().ifBlank { "own" })
        if (idx >= 0) list[idx] = item else list.add(item)
        saveMySites(list)
        if (item.cat.isNotBlank()) addSiteCat(item.cat)
    }

    fun removeMySite(domain: String) {
        saveMySites(mySites().filter { !it.domain.equals(domain, true) })
    }

    /** دسته‌های ساختهٔ کاربر (خط‌به‌خط) */
    var siteCatsRaw: String
        get() = s().getString("site_cats", "").orEmpty()
        set(v) { s().edit().putString("site_cats", v).apply() }

    fun siteCats(): MutableList<String> =
        siteCatsRaw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()

    fun addSiteCat(name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        val list = siteCats()
        if (list.none { it.equals(n, true) }) {
            list.add(n)
            siteCatsRaw = list.joinToString("\n")
        }
    }

    fun removeSiteCat(name: String) {
        siteCatsRaw = siteCats().filter { !it.equals(name, true) }.joinToString("\n")
    }

    /** سایت‌هایی که کاربر خودش اضافه کرده (هر خط یک دامنه) */
    var customSites: String
        get() = s().getString("custom_sites", "").orEmpty()
        set(v) { s().edit().putString("custom_sites", v).apply() }

    /** دامنه‌های وابسته‌ای که خودکار پیدا شده‌اند (هر خط یکی) */
    var siteExtra: String
        get() = s().getString("site_extra", "").orEmpty()
        set(v) { s().edit().putString("site_extra", v).apply() }

    /** زیردامنه‌های واقعی که از گواهی‌های عمومی خوانده شده‌اند */
    var siteSubs: String
        get() = s().getString("site_subs", "").orEmpty()
        set(v) { s().edit().putString("site_subs", v).apply() }

    /** زیردامنه‌ها خودکار دریافت شوند */
    var autoSubdomains: Boolean
        get() = s().getBoolean("auto_subdomains", true)
        set(v) = s().edit().putBoolean("auto_subdomains", v).apply()

    /** فهرست کامل دامنه‌هایی که باید از تونل بروند */
    fun proxySiteDomains(): List<String> {
        val out = LinkedHashSet<String>()
        SiteRules.parse(customSites).forEach { d -> SiteRules.expand(d).forEach { out.add(it) } }
        mySites().forEach { m -> SiteRules.expand(m.domain).forEach { out.add(it) } }
        SiteRules.parse(siteSubs).forEach { out.add(it) }
        return out.map { "domain:$it" }
    }

    /* ---------------- حالت بازی ---------------- */
    var gameMode: Boolean
        get() = s().getBoolean("game_mode", false)
        set(v) = s().edit().putBoolean("game_mode", v).apply()

    var gameId: String
        get() = s().getString("game_id", "").orEmpty()
        set(v) { s().edit().putString("game_id", v).apply() }

    /** DNS اختصاصی بازی (شناسهٔ ارائه‌دهنده در DnsCatalog) */
    var gameDnsId: String
        get() = s().getString("game_dns", "").orEmpty()
        set(v) { s().edit().putString("game_dns", v).apply() }

    /** دامنه‌های بازی که مستقیم می‌روند، خط‌به‌خط (بازی‌های دلخواه هم اینجا می‌آیند) */
    var gameExtra: String
        get() = s().getString("game_extra", "").orEmpty()
        set(v) { s().edit().putString("game_extra", v).apply() }

    /* ---------------- سایت‌های تحریمی ---------------- */
    /** فهرست پایه از تونل عبور می‌کند (پیش‌فرض روشن) */
    var sanctionMode: Boolean
        get() = s().getBoolean("sanction_mode", true)
        set(v) = s().edit().putBoolean("sanction_mode", v).apply()

    /** دامنه‌هایی که کاربر دستی اضافه کرده، خط‌به‌خط */
    var sanctionCustom: String
        get() = s().getString("sanction_custom", "").orEmpty()
        set(v) { s().edit().putString("sanction_custom", v).apply() }

    /** دامنه‌هایی که از سایت گرفته شده‌اند (برای مسیریابی هم استفاده می‌شوند) */
    var sanctionSiteDomains: String
        get() = s().getString("sanction_site_domains", "").orEmpty()
        set(v) { s().edit().putString("sanction_site_domains", v).apply() }

    fun sanctionSiteDomainList(): List<String> =
        sanctionSiteDomains.split('\n', ',', ';').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun sanctionCustomList(): List<String> =
        sanctionCustom.split('\n', ',', ';').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    /* ---------------- نوع پینگ ---------------- */
    /** tcp | proxy | icmp */
    var pingType: String
        get() = s().getString("ping_type", "tcp").orEmpty()
        set(v) { s().edit().putString("ping_type", if (v in listOf("tcp", "proxy", "icmp")) v else "tcp").apply() }

    var pingTimeout: Int
        get() = s().getInt("ping_timeout", 5000)
        set(v) { s().edit().putInt("ping_timeout", v.coerceIn(1000, 15000)).apply() }

    /** آدرس تست پینگ پروکسی */
    var pingUrl: String
        get() = s().getString("ping_url", "https://www.gstatic.com/generate_204").orEmpty()
        set(v) { s().edit().putString("ping_url", v.trim()).apply() }

    /* ---------------- Mux و برنامه‌ها ---------------- */
    var muxEnabled: Boolean
        get() = s().getBoolean("mux_enabled", false)
        set(v) = s().edit().putBoolean("mux_enabled", v).apply()

    var muxConcurrency: Int
        get() = s().getInt("mux_concurrency", 8)
        set(v) { s().edit().putInt("mux_concurrency", v.coerceIn(1, 1024)).apply() }

    /**
     * محافظت از صفحه: از عکس‌برداری و نمایش در پیش‌نمایش برنامه‌ها
     * جلوگیری می‌کند (FLAG_SECURE). پیش‌فرض روشن است چون لینک اشتراک،
     * سریال و IP تونل روی همین صفحه‌ها دیده می‌شوند.
     */
    var secureScreen: Boolean
        get() = s().getBoolean("secure_screen", true)
        set(v) = s().edit().putBoolean("secure_screen", v).apply()

    /**
     * نقاط ثبت‌شدهٔ سنجش آنتن/اینترنت (JSON) برای مقایسهٔ مکان‌ها.
     * هر نقطه: زمان، اپراتور، باند، قدرت سیگنال، پینگ و سرعت.
     */
    var signalPoints: String
        get() = s().getString("signal_points", "[]").orEmpty()
        set(v) = s().edit().putString("signal_points", v).apply()

    /** بسته‌های مجاز؛ خالی یعنی همهٔ برنامه‌ها از تونل عبور می‌کنند */
    var allowedApps: Set<String>
        get() = s().getStringSet("allowed_apps", emptySet())?.toSet() ?: emptySet()
        set(v) { s().edit().putStringSet("allowed_apps", v).apply() }

    /* ---------------- عیب‌یابی و بروزرسانی ---------------- */
    var lastUpdateCheck: Long
        get() = s().getLong("update_checked", 0L)
        set(v) { s().edit().putLong("update_checked", v).apply() }

    var lastUpdateVersion: String
        get() = s().getString("update_version", "").orEmpty()
        set(v) { s().edit().putString("update_version", v).apply() }

    /* ---------------- اعلان‌ها ---------------- */
    fun noticeCache(): List<Notice> {
        val out = mutableListOf<Notice>()
        try {
            val arr = JSONArray(s().getString("notices", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                Notice.fromJson(o)?.let { out.add(it) }
            }
        } catch (_: Exception) { }
        return out
    }

    fun saveNoticeCache(raw: JSONArray) {
        s().edit().putString("notices", raw.toString()).apply()
    }

    fun readIds(): MutableSet<Int> =
        s().getString("notices_read", "").orEmpty()
            .split(',').mapNotNull { it.trim().toIntOrNull() }.toMutableSet()

    fun markRead(id: Int) {
        val set = readIds(); set.add(id)
        s().edit().putString("notices_read", set.joinToString(",")).apply()
    }

    fun markAllRead(ids: List<Int>) {
        val set = readIds(); set.addAll(ids)
        s().edit().putString("notices_read", set.joinToString(",")).apply()
    }

    var notesAt: Long
        get() = s().getLong("notices_at", 0L)
        set(v) { s().edit().putLong("notices_at", v).apply() }

    /* ---------------- پایداری و حالت بدون سرور ---------------- */

    /** تونل هنگام خروج/کرش باز بوده؛ برای وصل شدن دوباره خودکار پس از ری‌استارت */
    var vpnWasRunning: Boolean
        get() = s().getBoolean("vpn_was_running", false)
        set(v) = s().edit().putBoolean("vpn_was_running", v).apply()

    /** حالت «بدون سرور»: فقط DNS از تونل عبور می‌کند و به DNS تحریم‌شکن می‌رود */
    var dnsOnlyMode: Boolean
        get() = s().getBoolean("dns_only_mode", false)
        set(v) = s().edit().putBoolean("dns_only_mode", v).apply()

    /** آدرس DNS تحریم‌شکن برای حالت بدون سرور */
    var dnsOnlyServer: String
        get() = s().getString("dns_only_server", "").orEmpty()
        set(v) { s().edit().putString("dns_only_server", v.trim()).apply() }

    fun wipe() {
        s().edit().clear().apply()
        cachedMachineId = null
    }

    val SERIAL_RE = Regex("^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$")
}
