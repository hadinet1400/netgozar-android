package top.netgozar.app.vpn

import org.json.JSONArray
import org.json.JSONObject
import top.netgozar.app.core.DnsCatalog
import top.netgozar.app.core.GameCatalog
import top.netgozar.app.core.Prefs
import top.netgozar.app.core.RoutingPresets
import top.netgozar.app.core.Rules
import top.netgozar.app.core.SanctionSites
import top.netgozar.app.core.Server

/**
 * ساخت کانفیگ Xray برای اندروید از روی تنظیمات فعلی کاربر.
 * ترافیک از TUN می‌آید؛ فایل‌دیسکریپتور TUN با xray.tun.fd به هسته داده می‌شود.
 */
object XrayConfig {

    /** سقف تعداد آیتم در هر قاعدهٔ مسیریابی (جلوگیری از کانفیگ غول‌آسا) */
    private const val MAX_RULE_ITEMS = 12_000

    fun build(s: Server, tunFd: Int): String {
        val cfg = JSONObject()
        cfg.put("env", JSONObject().put("xray.tun.fd", tunFd.toString()))
        cfg.put("log", JSONObject().put("loglevel", "warning"))

        // ---- ورودی TUN ----
        // نام و mtu دقیقاً همان چیزی است که خود Xray می‌خواند (proxy/tun).
        // sniffing دامنه را از HTTPS و HTTP و QUIC بیرون می‌کشد؛ بدون آن
        // مقصد فقط IP است و قاعده‌های دامنه‌ای (ایرانی/تحریمی) هرگز
        // مطابقت نمی‌کنند.
        val inbound = JSONObject()
            .put("tag", "tun-in")
            .put("protocol", "tun")
            .put("settings", JSONObject()
                .put("name", "xray0")
                .put("mtu", 1400))
            .put("sniffing", JSONObject()
                .put("enabled", true)
                .put("destOverride", JSONArray().put("http").put("tls").put("quic")))
        cfg.put("inbounds", JSONArray().put(inbound))

        // ---- خروجی‌ها ----
        val outs = fragmentOutbounds(s)
        outs.put(proxyOutboundFor(s))
        // خروجی مستقیم: مقصدهای دامنه‌ای را با خود Xray و از روی DNS
        // تنظیم‌شده resolve می‌کند؛ قبلاً resolver سیستم (که هنگام اتصال
        // عوض می‌شود) استفاده می‌شد و ممکن بود مسموم یا کند باشد.
        outs.put(JSONObject()
            .put("tag", "direct")
            .put("protocol", "freedom")
            .put("settings", JSONObject().put("domainStrategy", "UseIPv4")))
        outs.put(JSONObject().put("tag", "block").put("protocol", "blackhole"))
        cfg.put("outbounds", outs)

        // ---- DNS داخلی ----
        // فقط برای resolve کردن مقصدهای «مستقیم» و ساخت کانفیگ پروکسی
        // استفاده می‌شود؛ پرس‌وجوی خود گوشی از مسیریابی پایین می‌رود.
        val dns = JSONObject()
        val servers = JSONArray()
        // اگر برای بازی‌ها DNS جدا انتخاب شده، پرس‌وجوی دامنه‌های بازی از آن برود
        if (Prefs.gameMode && Prefs.gameDnsId.isNotBlank()) {
            val gp = DnsCatalog.byId(Prefs.gameDnsId)
            val gDomains = GameCatalog.directDomains().map { it.removePrefix("domain:") }
            if (gp != null && gDomains.isNotEmpty()) {
                servers.put(JSONObject()
                    .put("address", gp.primary)
                    .put("domains", JSONArray(gDomains)))
            }
        }
        dnsList().forEach { servers.put(it) }
        dns.put("servers", servers)
        dns.put("queryStrategy", "UseIPv4")
        cfg.put("dns", dns)

        // ---- مسیریابی ----
        // AsIs یعنی قاعده‌ها روی همان مقصد اعمال می‌شوند و هر اتصال مجبور نیست
        // اول دامنه را resolve کند؛ سرعت اتصال بیشتر و وابستگی به DNS کمتر می‌شود.
        cfg.put("routing", JSONObject()
            .put("domainStrategy", "AsIs")
            .put("rules", routingRules()))

        return cfg.toString()
    }

    /**
     * کانفیگ ساده و مطمئن: فقط TUN و پروکسی، بدون مسیریابی و DNS داخلی.
     * اگر کانفیگ کامل به هر دلیلی بالا نیاید، اتصال با این یکی برقرار می‌شود
     * تا کاربر بدون تونل نماند.
     */
    fun buildSimple(s: Server, tunFd: Int, useCore: Boolean = true): String {
        // useCore=true: همان خروجی معتبری که خود هسته از لینک ساخته است،
        // فقط بدون مسیریابی و DNS داخلی. useCore=false: سازندهٔ دستی با
        // حذف flow و mux؛ آخرین راه‌حل برای سرورهای ناسازگار.
        val target = if (useCore) s else s.copy(flow = "", raw = "")
        val cfg = JSONObject()
        cfg.put("env", JSONObject().put("xray.tun.fd", tunFd.toString()))
        cfg.put("log", JSONObject().put("loglevel", "warning"))
        cfg.put("inbounds", JSONArray().put(JSONObject()
            .put("tag", "tun-in")
            .put("protocol", "tun")
            .put("settings", JSONObject()
                .put("name", "xray0")
                .put("mtu", 1400))
            .put("sniffing", JSONObject()
                .put("enabled", true)
                .put("destOverride", JSONArray().put("http").put("tls").put("quic")))))
        val outs = fragmentOutbounds(target)
        outs.put(proxyOutboundFor(target, noMux = true))
        outs.put(JSONObject()
            .put("tag", "direct")
            .put("protocol", "freedom")
            .put("settings", JSONObject().put("domainStrategy", "UseIPv4")))
        outs.put(JSONObject().put("tag", "block").put("protocol", "blackhole"))
        cfg.put("outbounds", outs)
        // بدون هیچ قاعده‌ای همه‌چیز از پروکسی می‌رود؛ فقط شبکهٔ محلی و
        // DNS داخلی (که از بیرون ایران جواب نمی‌دهد) مستقیم می‌مانند.
        val rules = JSONArray()
            .put(JSONObject().put("type", "field")
                .put("ip", JSONArray().put("10.0.0.0/8").put("172.16.0.0/12")
                    .put("192.168.0.0/16").put("169.254.0.0/16")
                    .put("127.0.0.0/8"))
                .put("outboundTag", "direct"))
        val domesticDns = dnsList().filter { DnsCatalog.isDomestic(it) }
        if (Prefs.dnsMode == "off") {
            rules.put(JSONObject().put("type", "field")
                .put("port", 53)
                .put("outboundTag", "direct"))
        } else if (domesticDns.isNotEmpty()) {
            rules.put(JSONObject().put("type", "field")
                .put("ip", JSONArray(domesticDns))
                .put("port", 53)
                .put("outboundTag", "direct"))
        }
        cfg.put("routing", JSONObject().put("domainStrategy", "AsIs").put("rules", rules))
        return cfg.toString()
    }

    /** کانفیگ سبک برای تست تأخیر بدون تونل (بدون inbound) */
    fun buildProbe(s: Server): String {
        val cfg = JSONObject()
        cfg.put("log", JSONObject().put("loglevel", "warning"))
        val outs = fragmentOutbounds(s)
        outs.put(proxyOutboundFor(s))
        outs.put(JSONObject().put("tag", "direct").put("protocol", "freedom"))
        outs.put(JSONObject().put("tag", "block").put("protocol", "blackhole"))
        cfg.put("outbounds", outs)
        cfg.put("dns", JSONObject().put("servers", JSONArray().put("1.1.1.1")))
        cfg.put("routing", JSONObject()
            .put("domainStrategy", "IPIfNonMatch")
            .put("rules", JSONArray().put(
                JSONObject().put("type", "field").put("network", "tcp,udp").put("outboundTag", "proxy"))))
        return cfg.toString()
    }

    /**
     * کانفیگ «حالت روت»: به‌جای TUN، یک ورودی tproxy روی 127.0.0.1.
     * بسته‌ها با iptables به همین پورت هدایت می‌شوند (RootNat).
     */
    fun buildRoot(s: Server, port: Int): String {
        val cfg = JSONObject()
        cfg.put("log", JSONObject().put("loglevel", "warning"))
        val inbound = JSONObject()
            .put("tag", "tproxy-in")
            .put("protocol", "tproxy")
            .put("listen", "127.0.0.1")
            .put("port", port)
            .put("settings", JSONObject()
                .put("network", "tcp,udp")
                .put("followRedirect", false))
            .put("streamSettings", JSONObject()
                .put("sockopt", JSONObject().put("tproxy", "tproxy")))
            .put("sniffing", JSONObject()
                .put("enabled", true)
                .put("destOverride", JSONArray().put("http").put("tls").put("quic")))
        // SOCKS محلی: برنامهٔ خودمان از همین مسیر IP خروجی را می‌خواند و
        // می‌تواند «آیا واقعاً از تونل رد می‌شوم؟» را بسنجد.
        val socks = JSONObject()
            .put("tag", "socks-in")
            .put("protocol", "socks")
            .put("listen", "127.0.0.1")
            .put("port", RootNat.SOCKS_PORT)
            .put("settings", JSONObject().put("auth", "noauth").put("udp", true))
            .put("sniffing", JSONObject()
                .put("enabled", true)
                .put("destOverride", JSONArray().put("http").put("tls").put("quic")))
        cfg.put("inbounds", JSONArray().put(inbound).put(socks))

        val outs = fragmentOutbounds(s)
        outs.put(proxyOutboundFor(s))
        outs.put(JSONObject()
            .put("tag", "direct")
            .put("protocol", "freedom")
            .put("settings", JSONObject().put("domainStrategy", "UseIPv4")))
        outs.put(JSONObject().put("tag", "block").put("protocol", "blackhole"))
        cfg.put("outbounds", outs)

        // همان DNS و مسیریابی حالت VPN؛ در حالت روت هم DNSهای داخلی
        // باید مستقیم بمانند و بقیه از تونل بروند.
        val dns = JSONObject()
        val servers = JSONArray()
        if (Prefs.gameMode && Prefs.gameDnsId.isNotBlank()) {
            val gp = DnsCatalog.byId(Prefs.gameDnsId)
            val gDomains = GameCatalog.directDomains().map { it.removePrefix("domain:") }
            if (gp != null && gDomains.isNotEmpty()) {
                servers.put(JSONObject().put("address", gp.primary).put("domains", JSONArray(gDomains)))
            }
        }
        dnsList().forEach { servers.put(it) }
        dns.put("servers", servers)
        dns.put("queryStrategy", "UseIPv4")
        cfg.put("dns", dns)

        cfg.put("routing", JSONObject()
            .put("domainStrategy", "AsIs")
            .put("rules", routingRules()))
        return cfg.toString()
    }

    /* ---------------- تفکیک TLS (fragment) ---------------- */

    /**
     * شکستن بستهٔ آغازین TLS به چند تکه.
     *
     * فیلتر ایران نام دامنه (SNI) را از بایت‌های اول دست‌دادن TLS
     * می‌خواند؛ فرستادن آن به چند تکهٔ کوچک با فاصله، اتصال را در
     * بسیاری از شبکه‌ها از فیلتر رد می‌کند. فقط برای پروتکل‌های
     * TCP معنا دارد (QUIC/Hysteria پروتکل خودشان را دارند).
     */
    private fun fragmentOn(s: Server): Boolean {
        if (!Prefs.fragmentTls) return false
        return s.type.lowercase() in setOf("vless", "vmess", "trojan", "ss", "shadowsocks", "socks", "http")
    }

    /** خروجی‌های تازه: اگر تفکیک روشن است، خروجی fragment اول ساخته می‌شود */
    private fun fragmentOutbounds(s: Server): JSONArray {
        val outs = JSONArray()
        if (fragmentOn(s)) outs.put(fragmentOutbound())
        return outs
    }

    private fun fragmentOutbound(): JSONObject = JSONObject()
        .put("tag", "fragment")
        .put("protocol", "freedom")
        .put("settings", JSONObject()
            .put("domainStrategy", "AsIs")
            .put("fragment", JSONObject()
                .put("packets", "tlshello")
                .put("length", "10-20")
                .put("interval", "10-20")))

    /**
     * تنظیمات سوکت برای سرعت و پایداری روی شبکهٔ موبایل.
     *
     * TFO یک رفت‌وبرگشت از هندشیک کم می‌کند، keepalive اتصال را در
     * جابه‌جایی بین وای‌فای و دیتا زنده نگه می‌دارد و tcpUserTimeout
     * اتصال‌های مرده را زودتر می‌بندد تا صفحه‌ها گیر نکنند.
     * اگر سرور یا کرنل پشتیبانی نکند، Xray بی‌صدا به حالت عادی برمی‌گردد.
     */
    private fun tuneSockopt(out: JSONObject) {
        val st = out.optJSONObject("streamSettings") ?: return
        val sock = st.optJSONObject("sockopt") ?: JSONObject().also { st.put("sockopt", it) }
        if (!sock.has("tcpFastOpen")) sock.put("tcpFastOpen", true)
        if (!sock.has("tcpKeepAliveIdle")) sock.put("tcpKeepAliveIdle", 45)
        if (!sock.has("tcpKeepAliveInterval")) sock.put("tcpKeepAliveInterval", 15)
        if (!sock.has("tcpUserTimeout")) sock.put("tcpUserTimeout", 10_000)
    }

    /** اتصال پروکسی از مسیر خروجی fragment می‌رود (dialerProxy) */
    private fun attachDialer(out: JSONObject) {
        val st = out.optJSONObject("streamSettings") ?: JSONObject().also { out.put("streamSettings", it) }
        val sock = st.optJSONObject("sockopt") ?: JSONObject().also { st.put("sockopt", it) }
        sock.put("dialerProxy", "fragment")
    }

    /** سرورهای DNS از تنظیمات؛ «بدون DNS» یعنی پیش‌فرض امن */
    private fun dnsList(): List<String> {
        if (Prefs.dnsMode == "off") return listOf("1.1.1.1")
        val list = DnsCatalog.tcpDns().filter { it.isNotBlank() }
        return if (list.isEmpty()) listOf("1.1.1.1") else list
    }

    /**
     * خواندن بی‌خطر یک فهرست از تنظیمات کاربر.
     *
     * حالت هوشمند چند فهرست دامنه را از تنظیمات و کاتالوگ‌ها می‌خواند؛
     * اگر یکی از آن‌ها خطا بدهد، ساخت کل کانفیگ شکست می‌خورد و اتصال
     * برقرار نمی‌شد. تعداد هم سقف دارد تا کانفیگ روی گوشی‌های ضعیف
     * بی‌دلیل سنگین نشود.
     */
    private fun safeList(f: () -> List<String>): List<String> =
        try { f().filter { it.isNotBlank() }.take(MAX_RULE_ITEMS) } catch (_: Throwable) { emptyList() }

    private fun routingRules(): JSONArray {
        val rules = JSONArray()
        val smart = Prefs.routingMode != "global"

        // شبکهٔ محلی همیشه مستقیم — باید قبل از قاعدهٔ DNS بیاید تا DNS
        // مودم/شبکهٔ محلی (مثلاً 192.168.1.1) از تونل نرود.
        rules.put(JSONObject().put("type", "field")
            .put("ip", JSONArray().put("10.0.0.0/8").put("172.16.0.0/12")
                .put("192.168.0.0/16").put("169.254.0.0/16")
                .put("127.0.0.0/8"))
            .put("outboundTag", "direct"))

        // ---- DNS ----
        // پرس‌وجوهای DNS گوشی باید از داخل تونل بروند: در ایران پاسخ
        // DNS خارجی که مستقیم پرسیده شود مسموم می‌شود و برنامه‌ها هم
        // «وصل نمی‌شوند» حتی وقتی تونل سالم است. قبلاً یک خروجی dns با
        // آدرس ثابت 1.1.1.1 ساخته می‌شد که همین کار را نمی‌کرد و
        // پرس‌وجو مستقیم و از شبکهٔ محلی می‌رفت.
        // فقط DNSهای داخل ایران مستقیم می‌مانند؛ آن‌ها از بیرون ایران
        // جواب نمی‌دهند.
        val domestic = DnsCatalog.domesticIps()
        if (Prefs.dnsMode == "off") {
            // «بدون تغییر DNS» یعنی پرس‌وجو با DNS خود اپراتور انجام می‌شود.
            // آن سرورها بیرون از ایران جواب نمی‌دهند؛ اگر از تونل بروند
            // هیچ نامی resolve نمی‌شود و همه‌چیز «وصل ولی بی‌کار» می‌ماند.
            rules.put(JSONObject().put("type", "field")
                .put("port", 53)
                .put("outboundTag", "direct"))
        } else {
            if (domestic.isNotEmpty()) {
                rules.put(JSONObject().put("type", "field")
                    .put("ip", JSONArray(domestic))
                    .put("port", 53)
                    .put("outboundTag", "direct"))
            }
            rules.put(JSONObject().put("type", "field")
                .put("port", 53)
                .put("outboundTag", "proxy"))
        }

        // QUIC مسدود (اگر کاربر خواسته) — جلوگیری از افت سرعت در بعضی شبکه‌ها
        if (Prefs.blockQuic) {
            rules.put(JSONObject().put("type", "field")
                .put("network", "udp").put("port", 443)
                .put("outboundTag", "block"))
        }

        if (!smart) {
            rules.put(JSONObject().put("type", "field")
                .put("network", "tcp,udp").put("outboundTag", "proxy"))
            return rules
        }

        // ---- سایت‌های من: کاربر خودش لینک می‌دهد، برنامه زیردامنه‌ها و
        //      دامنه‌های وابسته را خودکار پیدا می‌کند. این قاعده باید قبل از
        //      «دامنه‌های ایرانی مستقیم» بیاید تا اگر کاربر سایت .ir را هم
        //      اضافه کرد، از تونل برود. ----
        val mySites = safeList { Prefs.proxySiteDomains() }
        if (mySites.isNotEmpty()) {
            rules.put(JSONObject().put("type", "field")
                .put("domain", JSONArray(mySites))
                .put("outboundTag", "proxy"))
        }

        // ---- حالت بازی: دامنه‌های بازی مستقیم تا پینگ پایین بماند ----
        if (Prefs.gameMode) {
            val gameDomains = safeList { GameCatalog.directDomains() }
            if (gameDomains.isNotEmpty()) {
                rules.put(JSONObject().put("type", "field")
                    .put("domain", JSONArray(gameDomains))
                    .put("outboundTag", "direct"))
            }
        }

        // ---- سایت‌های تحریمی: همیشه از تونل ----
        if (Prefs.sanctionMode) {
            val extra = Prefs.sanctionSiteDomainList().map { "domain:$it" }
            val sanction = safeList {
                (SanctionSites.domains(Prefs.sanctionCustomList()) + extra).distinct()
            }
            if (sanction.isNotEmpty()) {
                rules.put(JSONObject().put("type", "field")
                    .put("domain", JSONArray(sanction))
                    .put("outboundTag", "proxy"))
            }
        }

        // ---- دامنه‌های ایرانی مستقیم ----
        // بدون geosite: فایل geosite.dat همراه برنامه نیست و ارجاع به آن
        // باعث می‌شود هستهٔ Xray اصلاً بالا نیاید.
        if (Prefs.irDirect) {
            rules.put(JSONObject().put("type", "field")
                .put("domain", JSONArray(safeList { RoutingPresets.iran }))
                .put("outboundTag", "direct"))
        }

        // ---- قوانین دستی کاربر ----
        val direct = try { Rules.split(Prefs.rulesDirect) } catch (_: Throwable) { Rules.Split(emptyList(), emptyList()) }
        if (direct.domain.isNotEmpty()) {
            rules.put(JSONObject().put("type", "field")
                .put("domain", JSONArray(direct.domain)).put("outboundTag", "direct"))
        }
        if (direct.ip.isNotEmpty()) {
            rules.put(JSONObject().put("type", "field")
                .put("ip", JSONArray(direct.ip)).put("outboundTag", "direct"))
        }
        val proxy = try { Rules.split(Prefs.rulesProxy) } catch (_: Throwable) { Rules.Split(emptyList(), emptyList()) }
        if (proxy.domain.isNotEmpty()) {
            rules.put(JSONObject().put("type", "field")
                .put("domain", JSONArray(proxy.domain)).put("outboundTag", "proxy"))
        }
        if (proxy.ip.isNotEmpty()) {
            rules.put(JSONObject().put("type", "field")
                .put("ip", JSONArray(proxy.ip)).put("outboundTag", "proxy"))
        }
        val block = try { Rules.split(Prefs.rulesBlock) } catch (_: Throwable) { Rules.Split(emptyList(), emptyList()) }
        if (block.domain.isNotEmpty()) {
            rules.put(JSONObject().put("type", "field")
                .put("domain", JSONArray(block.domain)).put("outboundTag", "block"))
        }
        if (block.ip.isNotEmpty()) {
            rules.put(JSONObject().put("type", "field")
                .put("ip", JSONArray(block.ip)).put("outboundTag", "block"))
        }

        // پیش‌فرض: بقیه از تونل
        rules.put(JSONObject().put("type", "field")
            .put("network", "tcp,udp").put("outboundTag", "proxy"))
        return rules
    }

    /**
     * خروجی پروکسی: اول تلاش می‌شود خود هسته آن را از لینک خام سرور بسازد
     * (دقیق‌ترین و سازگارترین راه)، و اگر لینک خام نبود یا هسته نپذیرفت،
     * سازندهٔ دستی استفاده می‌شود.
     */
    private fun proxyOutboundFor(s: Server, noMux: Boolean = false): JSONObject {
        val core = try { XrayEngine.outboundFromLink(s.raw) } catch (_: Throwable) { null }
        val out = core ?: proxyOutbound(s, noMux = true)
        out.put("tag", "proxy")
        if (fragmentOn(s)) attachDialer(out)
        tuneSockopt(out)
        if (Prefs.muxEnabled && !noMux) {
            out.put("mux", JSONObject()
                .put("enabled", true)
                .put("concurrency", Prefs.muxConcurrency)
                .put("xudpConcurrency", Prefs.muxConcurrency))
        }
        return out
    }

    /** خروجی اتصال، مطابق همان ساختاری که نسخهٔ ویندوز می‌سازد */
    private fun proxyOutbound(s: Server, noMux: Boolean = false): JSONObject {
        val nw = when (val n = s.network.lowercase().ifBlank { "tcp" }) {
            "mkcp" -> "kcp"
            "tcp", "kcp", "ws", "http", "h2", "grpc", "quic", "httpupgrade",
            "splithttp", "xhttp" -> n
            else -> "tcp"
        }
        var sec = s.security.lowercase().ifBlank { "none" }
        if (s.pbk.isNotEmpty()) sec = "reality"
        // reality بدون کلید عمومی معتبر نیست؛ هسته چنین کانفیگی را رد می‌کند
        if (sec == "reality" && s.pbk.isBlank()) sec = "tls"
        if (sec != "tls" && sec != "reality") sec = "none"

        val st = JSONObject().put("network", nw).put("security", sec)
        when (sec) {
            "tls" -> {
                val tls = JSONObject()
                    .put("serverName", s.sni.ifBlank { s.host.ifBlank { s.address } })
                    .put("allowInsecure", s.allowInsecure)
                    .put("fingerprint", s.fp.ifBlank { "chrome" })
                if (s.alpn.isNotBlank()) {
                    tls.put("alpn", JSONArray(s.alpn.split(',').map { it.trim() }.filter { it.isNotEmpty() }))
                }
                st.put("tlsSettings", tls)
            }
            "reality" -> st.put("realitySettings", JSONObject()
                .put("serverName", s.sni.ifBlank { s.address })
                .put("fingerprint", s.fp.ifBlank { "chrome" })
                .put("publicKey", s.pbk)
                .put("shortId", s.sid)
                .put("spiderX", s.spx))
        }

        when (nw) {
            "tcp" -> if (s.headerType == "http") {
                val req = JSONObject().put("path", JSONArray().put(s.path.ifBlank { "/" }))
                if (s.host.isNotBlank()) req.put("headers", JSONObject().put("Host", JSONArray().put(s.host)))
                st.put("tcpSettings", JSONObject().put("header", JSONObject().put("type", "http").put("request", req)))
            }
            "ws" -> {
                val ws = JSONObject().put("path", s.path.ifBlank { "/" })
                if (s.host.isNotBlank()) ws.put("headers", JSONObject().put("Host", s.host))
                st.put("wsSettings", ws)
            }
            "grpc" -> st.put("grpcSettings", JSONObject()
                .put("serviceName", s.path).put("multiMode", s.mode == "multi"))
            "httpupgrade" -> st.put("httpupgradeSettings", JSONObject()
                .put("path", s.path.ifBlank { "/" }).put("host", s.host))
            "xhttp", "splithttp" -> {
                st.put("network", "xhttp")
                st.put("xhttpSettings", JSONObject()
                    .put("path", s.path.ifBlank { "/" })
                    .put("host", s.host)
                    .put("mode", s.mode.ifBlank { "auto" }))
            }
            "h2", "http" -> {
                st.put("network", "h2")
                val hosts = if (s.host.isBlank()) JSONArray() else JSONArray().put(s.host)
                st.put("httpSettings", JSONObject().put("path", s.path.ifBlank { "/" }).put("host", hosts))
            }
        }

        val out = JSONObject().put("tag", "proxy")
        when (s.type) {
            "vless" -> out.put("protocol", "vless").put("settings", JSONObject().put("vnext",
                JSONArray().put(JSONObject()
                    .put("address", s.address).put("port", s.port)
                    .put("users", JSONArray().put(JSONObject()
                        .put("id", s.uuid)
                        .put("encryption", s.encryption.ifBlank { "none" })
                        .put("flow", s.flow)
                        .put("email", "user@ng"))))))
            "vmess" -> out.put("protocol", "vmess").put("settings", JSONObject().put("vnext",
                JSONArray().put(JSONObject()
                    .put("address", s.address).put("port", s.port)
                    .put("users", JSONArray().put(JSONObject()
                        .put("id", s.uuid)
                        .put("alterId", s.alterId)
                        .put("security", "auto")
                        .put("email", "user@ng"))))))
            "trojan" -> {
                if (sec == "none") {
                    st.put("security", "tls")
                    st.put("tlsSettings", JSONObject()
                        .put("serverName", s.sni.ifBlank { s.address })
                        .put("allowInsecure", s.allowInsecure)
                        .put("fingerprint", s.fp.ifBlank { "chrome" }))
                }
                out.put("protocol", "trojan").put("settings", JSONObject().put("servers",
                    JSONArray().put(JSONObject()
                        .put("address", s.address).put("port", s.port)
                        .put("password", s.password.ifBlank { s.uuid })
                        .put("email", "user@ng"))))
            }
            "ss" -> out.put("protocol", "shadowsocks").put("settings", JSONObject().put("servers",
                JSONArray().put(JSONObject()
                    .put("address", s.address).put("port", s.port)
                    .put("method", s.method.ifBlank { "aes-256-gcm" })
                    .put("password", s.password))))
            else -> throw IllegalArgumentException("protocol")
        }
        out.put("streamSettings", st)
        // Mux: چند اتصال روی یک اتصال — سرعت بارگذاری و تعداد اتصال کمتر
        if (Prefs.muxEnabled && !noMux) {
            out.put("mux", JSONObject()
                .put("enabled", true)
                .put("concurrency", Prefs.muxConcurrency)
                .put("xudpConcurrency", Prefs.muxConcurrency))
        }
        return out
    }
}
