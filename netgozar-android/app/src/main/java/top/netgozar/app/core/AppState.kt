package top.netgozar.app.core

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

/** نتیجهٔ سنجش کامل شبکه: پینگ، جیتر، پکت‌لاس، سرعت و DNS با یک نمره */
data class NetCheck(
    val ping: Long,
    val jitter: Long,
    val loss: Int,
    val mbps: Double,
    val dnsMs: Long,
    val score: Int,
    val advice: String,
    val host: String
)

/** یک ردیف از تست دسترسی سایت‌ها */
data class SitePingRow(val label: String, val host: String, val ok: Boolean, val ms: Long)

/** پیش‌نویس خرید: تا پیش از تأیید مدیر هیچ چیزی فعال نمی‌شود */
data class Checkout(
    val planId: Int,
    val gb: Double,
    val days: Int,
    val amount: Int,
    val title: String
)

/** وضعیت مشترک برنامه؛ همهٔ درخواست‌های شبکه روی Dispatchers.IO اجرا می‌شوند */
object AppState {
    data class Ui(
        val servers: List<Server> = emptyList(),
        val selectedId: String = "",
        val groups: List<String> = emptyList(),
        val collapsed: Set<String> = emptySet(),
        val plan: PlanState = PlanState(),
        val notices: List<Notice> = emptyList(),
        val unread: Int = 0,
        val noticesError: String = "",
        val noticesAt: Long = 0,
        val lang: String = "fa",
        val pings: Map<String, Long> = emptyMap(),
        /** جیتر هر سرور بر حسب میلی‌ثانیه (از تست سرور) */
        val pingJitter: Map<String, Long> = emptyMap(),
        /** پکت‌لاس هر سرور بر حسب درصد */
        val pingLoss: Map<String, Int> = emptyMap(),
        val pinging: Boolean = false,
        val busy: String = "",
        val loadingPlan: Boolean = false,
        val loadingSub: Boolean = false,
        val coreReady: Boolean = false,
        val siteInfo: Api.SiteInfo = Api.SiteInfo(),
        /** لینک کوتاه اشتراک همین دستگاه؛ خالی یعنی سرور هنوز پشتیبانی نمی‌کند */
        val subLink: String = "",
        // ---- فروشگاه ----
        val catalog: Catalog = Catalog(),
        val loadingCatalog: Boolean = false,
        val orders: List<Order> = emptyList(),
        val loadingOrders: Boolean = false,
        val activeOrder: Orders.Created? = null,
        val sendingReceipt: Boolean = false,
        /** پنجرهٔ خرید: انتخاب پلن، شمارهٔ موبایل و رسید */
        val checkout: Checkout? = null,
        val checkoutBusy: Boolean = false,
        val checkoutError: String = "",
        // ---- هدیهٔ نصب ----
        val showTrialBanner: Boolean = false,
        val trialGb: Double = 1.0,
        // ---- پایداری اینترنت ----
        val stability: NetQuality.Result? = null,
        val stabilityDns: Long = -1L,
        val stabilityRunning: Boolean = false,
        val stabilityScore: Int = -1,
        // ---- پشتیبانی ----
        val tickets: List<Api.Ticket> = emptyList(),
        val ticketsLoading: Boolean = false,
        val ticketBusy: Boolean = false,
        val ticketUnread: Int = 0,
        val recoverBusy: Boolean = false,
        // ---- عیب‌یابی / تست / لاگ ----
        val diag: Diagnostics.Report? = null,
        val diagnosing: Boolean = false,
        val speed: SpeedTest.Result? = null,
        val speedRunning: Boolean = false,
        val speedProgress: Long = 0,
        val logs: List<LogBook.Entry> = emptyList(),
        // ---- بروزرسانی ----
        val update: Updater.Info? = null,
        val checkingUpdate: Boolean = false,
        // ---- پینگ DNS ----
        val dnsPings: List<DnsPing.Result> = emptyList(),
        val dnsPinging: Boolean = false,
        // ---- IP و سایت‌های تحریمی ----
        val ipNow: IpInfo.Info? = null,
        val ipTunnel: IpInfo.Info? = null,
        val ipLoading: Boolean = false,
        val sanctionSiteList: List<SanctionSites.Site> = emptyList(),
        val sanctionStatus: Map<String, Boolean> = emptyMap(),
        val sanctionChecking: Boolean = false,
        // ---- ابزارهای شبکه ----
        val netCheck: NetCheck? = null,
        val netCheckRunning: Boolean = false,
        val netCheckStep: String = "",
        val sitePings: List<SitePingRow> = emptyList(),
        val sitePingRunning: Boolean = false,
        val activeDns: List<String> = emptyList(),
        val portResult: NetTools.PortResult? = null,
        val portRunning: Boolean = false,
        val dnsBest: String = "",
        val dnsBestRunning: Boolean = false
    )

    val flow = MutableStateFlow(Ui())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var appCtx: Context? = null
    private var booted = false

    fun context(): Context? = appCtx

    fun attach(ctx: Context) {
        if (appCtx == null) {
            appCtx = ctx.applicationContext
            Prefs.init(ctx)
        }
    }

    /**
     * تغییر وضعیت به‌صورت اتمیک.
     * قبلاً `flow.value = block(flow.value)` بود؛ با پینگ موازی چند رشته
     * هم‌زمان می‌خواندند و نتیجهٔ یکی روی دیگری نوشته می‌شد (نتیجه‌ها گم
     * می‌شد). `update` این چرخه را CAS می‌کند و امن است.
     */
    private fun upd(block: (Ui) -> Ui) = flow.update(block)

    fun toast(msg: String) = upd { it.copy(busy = msg) }
    fun clearToast() = upd { it.copy(busy = "") }

    /* ---------------- راه‌اندازی ---------------- */

    fun boot() {
        if (booted) return
        booted = true
        val list = Prefs.servers()
        val sel = Prefs.selected()?.id ?: list.firstOrNull()?.id ?: ""
        upd {
            it.copy(
                servers = list, selectedId = sel, lang = Prefs.language,
                groups = Prefs.groups(), collapsed = Prefs.collapsedGroups(),
                logs = LogBook.list(),
                notices = visibleNotices(Prefs.noticeCache(), Prefs.hasSerial),
                noticesAt = Prefs.notesAt,
                coreReady = top.netgozar.app.vpn.XrayEngine.availableCached(),
                showTrialBanner = Prefs.trialBanner,
                trialGb = 1.0
            )
        }
        recountUnread()
        // بارگذاری کتابخانهٔ بومی (۵۳ مگابایت) چند ثانیه طول می‌کشد؛
        // اگر روی رشتهٔ اصلی انجام شود برنامه همان اول هنگ می‌کند.
        scope.launch {
            val ok = try { top.netgozar.app.vpn.XrayEngine.available() } catch (_: Throwable) { false }
            upd { it.copy(coreReady = ok) }
        }
        refreshPlan(quiet = true)
        refreshNotices(manual = false)
        scope.launch {
            val info = Api.siteInfo()
            upd { it.copy(siteInfo = info) }
        }
        upd { it.copy(subLink = Prefs.shortSubLink) }
        refreshSubLink()
        refreshIp()
        loadActiveDns()
        loadSanctionSites()
        // مشخصات دستگاه در پنل سایت ثبت می‌شود تا مدیر بتواند اعلان/سرور بفرستد
        scope.launch {
            Prefs.launchCount = Prefs.launchCount + 1
            try { Api.registerDevice() } catch (_: Throwable) { }
        }
        // هدیهٔ نصب: هر دستگاه یک بار
        ensureTrial()
        // تیکت‌های پشتیبانی و پاسخ‌های خوانده‌نشده
        loadTickets()
    }

    /**
     * هدیهٔ ۱ گیگ برای نصب تازه.
     * فقط وقتی سریال نداریم اجرا می‌شود؛ سرور هم برای هر دستگاه فقط یک بار می‌دهد.
     */
    fun ensureTrial() {
        if (Prefs.hasSerial || Prefs.trialDone) return
        scope.launch {
            try {
                val t = Api.appTrial()
                if (!Prefs.SERIAL_RE.matches(t.serial)) return@launch
                Prefs.serial = t.serial
                Prefs.trialDone = true
                // اگر خودمان تازه گرفتیم، بنر خوش‌آمد نمایش داده می‌شود
                if (!t.existing) {
                    Prefs.trialBanner = true
                    LogBook.info("trial issued: ${t.gb}GB")
                }
                upd { it.copy(showTrialBanner = Prefs.trialBanner, trialGb = t.gb.coerceAtLeast(1.0)) }
                refreshPlan(quiet = true)
                refreshSub(silent = true)
            } catch (e: Exception) {
                LogBook.warn("trial failed: ${e.message}")
            }
        }
    }

    fun dismissTrialBanner() {
        Prefs.trialBanner = false
        upd { it.copy(showTrialBanner = false) }
    }

    /**
     * اعمال فوری DNS روی گوشی.
     *
     * DNS گوشی فقط از راه تونل (VpnService) قابل تغییر است؛ پس اگر تونل
     * روشن باشد یک بار قطع/وصل می‌شود تا آدرس‌های تازه اعمال شوند.
     * اگر تونل خاموش باشد فقط ذخیره می‌شود و بار بعدی اتصال اثر می‌کند.
     */
    fun applyDnsNow() {
        val st = top.netgozar.app.vpn.VpnState.flow.value
        if (!st.running && !st.connecting) {
            toast(if (Lang.isEn()) "Saved — it applies on the next connect" else "ذخیره شد — با اتصال بعدی اعمال می‌شود")
            return
        }
        scope.launch {
            val ctx = appCtx ?: return@launch
            val srv = Prefs.selected()
            val wasDns = st.dnsOnly
            withContext(Dispatchers.Main) {
                if (wasDns) top.netgozar.app.vpn.DnsOnlyService.stop(ctx)
                else top.netgozar.app.vpn.TunnelService.stop(ctx)
            }
            kotlinx.coroutines.delay(900)
            withContext(Dispatchers.Main) {
                if (wasDns) top.netgozar.app.vpn.DnsOnlyService.start(ctx)
                else if (srv != null) top.netgozar.app.vpn.TunnelService.start(ctx, srv.id)
            }
            toast(if (Lang.isEn()) "DNS applied — reconnecting" else "DNS اعمال شد — اتصال دوباره برقرار می‌شود")
        }
    }

    /** DNS فعال روی دستگاه؛ برای نمایش «اعمال شده» در صفحهٔ DNS */
    fun appliedDnsLabel(): String {
        val st = top.netgozar.app.vpn.VpnState.flow.value
        val p = DnsCatalog.byId(Prefs.dnsProviderId)
        val primary = Prefs.dnsPrimary.ifBlank { p?.primary.orEmpty() }
        val secondary = Prefs.dnsSecondary.ifBlank { p?.secondary.orEmpty() }
        val name = p?.name ?: primary
        val addrs = listOf(primary, secondary).filter { it.isNotBlank() }.joinToString(" · ")
        val suffix = when {
            st.running && st.dnsOnly -> if (Lang.isEn()) " (server-free mode)" else " (حالت بدون سرور)"
            st.running -> if (Lang.isEn()) " (tunnel)" else " (تونل)"
            else -> if (Lang.isEn()) " (not connected)" else " (اتصال برقرار نیست)"
        }
        return if (addrs.isBlank()) name + suffix else "$name — $addrs$suffix"
    }

    /* ---------------- ابزارهای شبکه ---------------- */

    /** DNSهایی که گوشی همین حالا استفاده می‌کند */
    fun loadActiveDns() {
        scope.launch {
            val list = withContext(Dispatchers.IO) { NetTools.activeDns() }
            upd { it.copy(activeDns = list) }
        }
    }

    /**
     * سنجش کامل شبکه با یک دکمه: پینگ/جیتر/پکت‌لاس، سرعت دانلود و پاسخ DNS.
     * نتیجه یک نمرهٔ ۰ تا ۱۰۰ و یک پیشنهاد کاربردی دارد.
     */
    fun runNetCheck() {
        if (flow.value.netCheckRunning) return
        val en = Lang.isEn()
        upd { it.copy(netCheckRunning = true, netCheck = null, netCheckStep = if (en) "Ping" else "پینگ") }
        scope.launch {
            try {
                val srv = Prefs.selected()
                val host = srv?.address?.takeIf { it.isNotBlank() }
                    ?: try { java.net.URL(Api.base()).host } catch (_: Exception) { "" }
                val port = srv?.port?.takeIf { it > 0 } ?: 443
                val q = if (host.isBlank()) null else withContext(Dispatchers.IO) {
                    NetQuality.measure(host, port, 8, 2500)
                }
                upd { it.copy(netCheckStep = if (en) "Speed" else "سرعت") }
                val sp = withContext(Dispatchers.IO) { SpeedTest.run(bytes = 3_000_000L) }
                upd { it.copy(netCheckStep = "DNS") }
                val dnsIp = NetTools.activeDns().firstOrNull() ?: "1.1.1.1"
                val dns = withContext(Dispatchers.IO) {
                    try { DnsPing.ping(dnsIp, 2500) } catch (_: Exception) { null }
                }
                val dnsMs = if (dns?.ok == true) dns.ms else -1L

                val ping = q?.avgMs ?: -1L
                val jitter = q?.jitterMs ?: 0L
                val loss = q?.lossPct ?: 100
                val mbps = if (sp.ok) sp.mbps else 0.0

                var score = 0
                score += when {
                    ping < 0 -> 0
                    ping <= 80 -> 40
                    ping <= 150 -> 32
                    ping <= 250 -> 22
                    else -> 12
                }
                score += when {
                    jitter <= 15 -> 20
                    jitter <= 40 -> 13
                    jitter <= 80 -> 7
                    else -> 3
                }
                score += when {
                    loss == 0 -> 20
                    loss <= 2 -> 13
                    loss <= 5 -> 6
                    else -> 0
                }
                score += when {
                    mbps >= 20 -> 20
                    mbps >= 10 -> 15
                    mbps >= 3 -> 8
                    mbps > 0 -> 3
                    else -> 0
                }
                if (dnsMs in 1..120) score += 0 // DNS فقط برای نمایش است
                score = score.coerceIn(0, 100)

                val advice = when {
                    loss >= 10 -> if (en) "Heavy packet loss — try another server or network." else "افت بسته زیاد است؛ سرور یا شبکهٔ دیگری را امتحان کن."
                    ping < 0 -> if (en) "The server did not answer — pick another server." else "سرور جواب نداد؛ سرور دیگری انتخاب کن."
                    jitter > 60 -> if (en) "Connection is unstable — pick a closer server." else "اتصال نوسان دارد؛ سرور نزدیک‌تر انتخاب کن."
                    mbps in 0.1..3.0 -> if (en) "Speed is low — try a different DNS or server." else "سرعت پایین است؛ DNS یا سرور دیگری را امتحان کن."
                    dnsMs > 300 -> if (en) "DNS is slow — use Tools → Best DNS." else "پاسخ DNS کند است؛ از «بهترین DNS» استفاده کن."
                    score >= 80 -> if (en) "Connection is healthy." else "اتصال سالم و پایدار است."
                    else -> if (en) "Acceptable, but a closer server may help." else "قابل قبول است، ولی سرور نزدیک‌تر بهتر می‌شود."
                }

                upd {
                    it.copy(
                        netCheck = NetCheck(ping, jitter, loss, mbps, dnsMs, score, advice, host),
                        netCheckStep = ""
                    )
                }
            } catch (t: Throwable) {
                LogBook.warn("net check failed: ${t.message}")
            } finally {
                // دکمه هیچ‌وقت در حالت «در حال اجرا» گیر نمی‌کند
                upd { it.copy(netCheckRunning = false, netCheckStep = "") }
            }
        }
    }

    /** تست دسترسی و پینگ چند سایت هم‌زمان (۴ تا ۴ تا) */
    fun pingSites(items: List<Pair<String, String>>) {
        if (flow.value.sitePingRunning || items.isEmpty()) return
        upd { it.copy(sitePingRunning = true, sitePings = emptyList()) }
        scope.launch {
            try {
                val out = mutableListOf<SitePingRow>()
                items.chunked(4).forEach { chunk ->
                    val rows = coroutineScope {
                        chunk.map { (label, host) ->
                            async(Dispatchers.IO) {
                                val q = try { NetQuality.measure(host, 443, 3, 2500) } catch (_: Throwable) { null }
                                SitePingRow(label, host, q?.ok == true, q?.avgMs ?: -1L)
                            }
                        }.awaitAll()
                    }
                    out.addAll(rows)
                    upd { it.copy(sitePings = out.toList()) }
                }
            } catch (t: Throwable) {
                LogBook.warn("site ping failed: ${t.message}")
            } finally {
                upd { it.copy(sitePingRunning = false) }
            }
        }
    }

    /** تست باز بودن یک پورت روی دامنه یا IP */
    fun runPortTest(host: String, port: Int) {
        if (flow.value.portRunning) return
        upd { it.copy(portRunning = true, portResult = null) }
        scope.launch {
            try {
                val r = withContext(Dispatchers.IO) { NetTools.portTest(host, port) }
                upd { it.copy(portResult = r) }
            } catch (t: Throwable) {
                LogBook.warn("port test failed: ${t.message}")
            } finally {
                upd { it.copy(portRunning = false) }
            }
        }
    }

    /** همهٔ DNSهای پرکاربرد را می‌سنجد و سریع‌ترین را انتخاب می‌کند */
    fun findBestDns() {
        if (flow.value.dnsBestRunning) return
        val en = Lang.isEn()
        upd { it.copy(dnsBestRunning = true, dnsBest = "") }
        scope.launch {
            try {
                val servers = DnsPingPresets.all().distinct()
                val results = coroutineScope {
                    servers.map { ip ->
                        async(Dispatchers.IO) {
                            try { DnsPing.ping(ip, 1800) } catch (_: Exception) { null }
                        }
                    }.awaitAll()
                }
                val best = results.filterNotNull().filter { it.ok && it.ms > 0 }.minByOrNull { it.ms }
                if (best == null) {
                    toast(if (en) "No DNS answered; check your connection" else "هیچ DNS جواب نداد؛ اتصال را بررسی کن")
                    return@launch
                }
                val provider = DnsCatalog.everything().firstOrNull {
                    it.primary == best.server || it.secondary == best.server
                }
                if (provider != null) {
                    Prefs.dnsProviderId = provider.id
                    Prefs.dnsPrimary = provider.primary
                    Prefs.dnsSecondary = provider.secondary
                } else {
                    Prefs.dnsPrimary = best.server
                    Prefs.dnsSecondary = ""
                }
                Prefs.dnsMode = "custom"
                upd { it.copy(dnsBest = best.server) }
                toast(
                    if (en) "Best DNS: ${provider?.name ?: best.server} (${best.ms} ms)"
                    else "بهترین DNS: ${provider?.name ?: best.server} (${best.ms} میلی‌ثانیه)"
                )
            } catch (t: Throwable) {
                LogBook.warn("best dns failed: ${t.message}")
            } finally {
                upd { it.copy(dnsBestRunning = false) }
            }
        }
    }

    /** بازیابی تنظیمات از متن پشتیبان */
    fun restoreBackup(text: String) {
        val ok = try { NetTools.restore(text) } catch (_: Exception) { false }
        if (ok) {
            upd {
                it.copy(
                    servers = Prefs.servers(),
                    groups = Prefs.groups(),
                    selectedId = Prefs.selectedId,
                    collapsed = Prefs.collapsedGroups()
                )
            }
            toast(if (Lang.isEn()) "Settings restored" else "تنظیمات بازیابی شد")
        } else {
            toast(if (Lang.isEn()) "Invalid backup text" else "متن پشتیبان معتبر نیست")
        }
    }

    /** پاک کردن لاگ‌ها و آمار مصرف محلی */
    fun clearLocalTraces() {
        LogBook.clear()
        Prefs.usageSubBytes = 0L
        Prefs.usageOtherBytes = 0L
        AppUsage.reset()
        upd { it.copy(logs = emptyList()) }
        toast(if (Lang.isEn()) "Local logs and usage cleared" else "لاگ‌ها و آمار مصرف پاک شد")
    }

    /** متن گزارش کامل شبکه برای فرستادن به پشتیبانی */
    fun networkReportText(): String {
        val ui = flow.value
        val en = Lang.isEn()
        val b = StringBuilder()
        b.appendLine(if (en) "NetGozar network report" else "گزارش شبکهٔ NetGozar")
        b.appendLine("serial: " + Prefs.serial.ifBlank { "—" })
        b.appendLine("network: " + NetTools.activeNetworkName())
        b.appendLine("dns: " + (ui.activeDns.joinToString(", ").ifBlank { "—" }))
        b.appendLine("tunnel: " + if (top.netgozar.app.vpn.VpnState.flow.value.running) "on" else "off")
        ui.ipNow?.let { b.appendLine("ip: ${it.ip} ${it.country} ${it.city}".trim()) }
        ui.ipTunnel?.let { b.appendLine("exit: ${it.ip} ${it.country} ${it.city}".trim()) }
        ui.netCheck?.let { c ->
            b.appendLine("ping: ${c.ping} ms  jitter: ${c.jitter} ms  loss: ${c.loss}%")
            b.appendLine("speed: ${"%.1f".format(java.util.Locale.US, c.mbps)} Mbps  dns: ${c.dnsMs} ms  score: ${c.score}")
        }
        if (ui.sitePings.isNotEmpty()) {
            b.appendLine(if (en) "sites:" else "سایت‌ها:")
            ui.sitePings.forEach { r ->
                b.appendLine("  ${r.host}: " + if (r.ok) "${r.ms} ms" else "blocked")
            }
        }
        ui.diag?.let { d ->
            b.appendLine("diag: " + d.summary)
        }
        return b.toString()
    }

    /** گزارش شبکه را به‌صورت تیکت برای مدیر می‌فرستد */
    fun sendNetworkReport() {
        val text = networkReportText()
        sendTicket(
            subject = if (Lang.isEn()) "Network report" else "گزارش شبکه",
            message = text,
            kind = "support"
        )
    }

    /* ---------------- پایداری اینترنت ---------------- */

    /**
     * سنجش ساده و کاربری پایداری: چند نمونه به سایت و یک پرس‌وجوی DNS.
     * نتیجه به یک امتیاز ۰ تا ۱۰۰ تبدیل می‌شود تا کاربر سریع بفهمد وضعیت چطور است.
     */
    fun checkStability() {
        if (flow.value.stabilityRunning) return
        upd { it.copy(stabilityRunning = true, stability = null, stabilityDns = -1L, stabilityScore = -1) }
        scope.launch {
            try {
                val host = try { java.net.URL(Api.base()).host } catch (_: Exception) { "" }
                val q = if (host.isBlank()) null else NetQuality.measure(host, 443, 6, 2500)
                val dns = withContext(Dispatchers.IO) {
                    try { DnsPing.ping("1.1.1.1", 2000) } catch (_: Exception) { null }
                }
                val dnsMs = if (dns?.ok == true) dns.ms else -1L
                // امتیاز: تأخیر، جیتر و پکت‌لاس
                var score = 100
                if (q == null || !q.ok) score = 0 else {
                    score -= (q.avgMs / 12).toInt().coerceIn(0, 45)
                    score -= (q.jitterMs / 8).toInt().coerceIn(0, 25)
                    score -= q.lossPct.coerceIn(0, 100) * 2 / 3
                    if (dnsMs < 0) score -= 10
                }
                val finalScore = score.coerceIn(0, 100)
                upd {
                    it.copy(
                        stability = q, stabilityDns = dnsMs,
                        stabilityScore = finalScore
                    )
                }
                LogBook.info("stability: $finalScore")
            } catch (t: Throwable) {
                LogBook.warn("stability failed: ${t.message}")
            } finally {
                upd { it.copy(stabilityRunning = false) }
            }
        }
    }

    /* ---------------- پشتیبانی ---------------- */

    fun loadTickets() {
        if (flow.value.ticketsLoading) return
        upd { it.copy(ticketsLoading = true) }
        scope.launch {
            try {
                val list = try { Api.tickets() } catch (_: Exception) { emptyList() }
                upd {
                    it.copy(
                        tickets = list,
                        ticketUnread = list.count { t -> t.replies.any { r -> r.admin } && t.status == "open" }
                    )
                }
            } finally {
                upd { it.copy(ticketsLoading = false) }
            }
        }
    }

    fun sendTicket(subject: String, message: String, kind: String = "support", meta: String = "") {
        if (flow.value.ticketBusy) return
        if (message.trim().length < 3) {
            toast(if (Lang.isEn()) "Write a few more words" else "کمی بیشتر توضیح بده")
            return
        }
        upd { it.copy(ticketBusy = true) }
        scope.launch {
            try {
                Api.sendTicket(subject.trim(), message.trim(), kind, meta)
                toast(if (Lang.isEn()) "Sent — reply appears here" else "ارسال شد — پاسخ همین‌جا می‌آید")
                loadTickets()
            } catch (t: Throwable) {
                toast(t.message ?: (if (Lang.isEn()) "Could not send" else "ارسال نشد"))
            } finally {
                upd { it.copy(ticketBusy = false) }
            }
        }
    }

    fun replyTicket(id: Int, message: String) {
        if (flow.value.ticketBusy) return
        upd { it.copy(ticketBusy = true) }
        scope.launch {
            try {
                val ok = try { Api.replyTicket(id, message) } catch (_: Exception) { false }
                if (ok) loadTickets()
                else toast(if (Lang.isEn()) "Reply failed" else "پاسخ ارسال نشد")
            } finally {
                upd { it.copy(ticketBusy = false) }
            }
        }
    }

    /** گزارش خطا با مشخصات فنی و آخرین لاگ‌ها — از تنظیمات فرستاده می‌شود */
    fun sendErrorReport() {
        val fmt = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
        val logs = LogBook.list().takeLast(40).joinToString("\n") {
            fmt.format(java.util.Date(it.at)) + " " + it.level + ": " + it.text
        }
        val meta = org.json.JSONObject()
            .put("version", top.netgozar.app.BuildConfig.VERSION_NAME)
            .put("android", android.os.Build.VERSION.RELEASE ?: "")
            .put("device", android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL)
            .put("serial", Prefs.serial)
            .put("logs", logs)
            .toString()
        sendTicket(
            if (Lang.isEn()) "App error report" else "گزارش خطای برنامه",
            if (Lang.isEn()) "Automatic report from the app settings." else "گزارش خودکار از تنظیمات برنامه.",
            kind = "error",
            meta = meta
        )
    }

    /* ---------------- بازیابی سریال ---------------- */

    fun recoverSerial(phone: String, email: String = "") {
        if (flow.value.recoverBusy) return
        val p = normalizePhone(phone)
        val em = email.trim().lowercase()
        if (p.isEmpty() && em.isEmpty()) {
            toast(if (Lang.isEn()) "Enter your mobile number or email" else "شمارهٔ موبایل یا ایمیل خرید را بزن")
            return
        }
        if (em.isNotEmpty() && !Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(em)) {
            toast(if (Lang.isEn()) "Enter a valid email" else "ایمیل معتبر نیست")
            return
        }
        upd { it.copy(recoverBusy = true) }
        scope.launch {
            try {
                val serial = Api.recoverSerial(p, em)
                Prefs.serial = serial
                if (p.isNotEmpty()) Prefs.phone = p
                upd { it.copy(recoverBusy = false) }
                toast(if (Lang.isEn()) "Serial recovered" else "سریال بازیابی شد")
                refreshPlan(quiet = true)
                refreshSub()
            } catch (e: Exception) {
                upd { it.copy(recoverBusy = false) }
                toast(e.message ?: (if (Lang.isEn()) "Not found" else "پیدا نشد"))
            }
        }
    }

    /* ---------------- زبان ---------------- */

    fun setLang(code: String) {
        Prefs.language = code
        upd { it.copy(lang = Prefs.language) }
    }

    /* ---------------- سریال و اشتراک ---------------- */

    fun activate(raw: String) {
        val serial = raw.trim().uppercase().replace(" ", "")
        if (!Prefs.SERIAL_RE.matches(serial)) {
            toast(if (Lang.isEn()) "Serial format is not valid (NG-XXXX-XXXX-XXXX)" else "فرمت سریال درست نیست (نمونه: NG-A1B2-C3D4-E5F6)")
            return
        }
        upd { it.copy(loadingPlan = true) }
        scope.launch {
            try {
                Api.activate(serial, Prefs.machineId)
                Prefs.serial = serial
                val plan = Api.status(serial, Prefs.machineId)
                upd { it.copy(plan = plan, loadingPlan = false) }
                toast(if (Lang.isEn()) "Serial activated" else "سریال با موفقیت فعال شد")
                refreshSub()
                refreshSubLink()
                refreshNotices(manual = false)
            } catch (e: Exception) {
                upd { it.copy(loadingPlan = false, plan = PlanState(active = false, serial = serial, reason = e.message.orEmpty())) }
                toast(e.message ?: "خطا")
            }
        }
    }

    /** ساخت سریال رایگان با شمارهٔ موبایل و فعال‌سازی خودکار */
    fun createSerial(phone: String, name: String = "") {
        if (flow.value.busy.isNotEmpty()) return
        val clean = phone.filter(Char::isDigit)
        if (clean.length < 10) {
            toast(if (Lang.isEn()) "Enter a valid phone number" else "شمارهٔ موبایل را درست وارد کن")
            return
        }
        upd { it.copy(loadingPlan = true) }
        scope.launch {
            try {
                val serial = Orders.createSerial(clean, name)
                Prefs.serial = serial
                val plan = try { Api.status(serial, Prefs.machineId) } catch (_: Exception) {
                    PlanState(active = true, serial = serial)
                }
                upd { it.copy(plan = plan, loadingPlan = false) }
                LogBook.info("serial created")
                toast(if (Lang.isEn()) "Serial created and activated" else "سریال ساخته و فعال شد")
                refreshSub()
                refreshSubLink()
            } catch (e: Exception) {
                upd { it.copy(loadingPlan = false) }
                toast(e.message ?: "ساخت سریال ناموفق بود")
            }
        }
    }

    fun refreshPlan(quiet: Boolean = false) {
        val serial = Prefs.serial
        if (!Prefs.SERIAL_RE.matches(serial)) {
            upd { it.copy(plan = PlanState(active = false)) }
            return
        }
        if (!quiet) upd { it.copy(loadingPlan = true) }
        scope.launch {
            try {
                val plan = Api.status(serial, Prefs.machineId)
                upd { it.copy(plan = plan, loadingPlan = false) }
            } catch (e: Exception) {
                val cached = flow.value.plan
                upd {
                    it.copy(
                        loadingPlan = false,
                        plan = if (cached.active) cached.copy(offline = true)
                        else PlanState(active = false, serial = serial, reason = e.message.orEmpty())
                    )
                }
            }
        }
    }

    fun refreshSub(silent: Boolean = false) {
        val serial = Prefs.serial
        if (!Prefs.SERIAL_RE.matches(serial)) {
            if (!silent) toast(if (Lang.isEn()) "Activate a serial first" else "اول سریال را فعال کن")
            return
        }
        upd { it.copy(loadingSub = true) }
        scope.launch {
            try {
                var sub = Api.subscription(serial, Prefs.machineId)
                // اگر اشتراک کاربر خالی بود، سرورهای پیش‌فرض سایت را بردار
                // تا کاربری که سریال/اشتراک خریده بدون هیچ لینکی نماند.
                if (sub.links.isEmpty()) {
                    val fallback = try { Api.defaultServers() } catch (_: Exception) { emptyList() }
                    if (fallback.isNotEmpty()) {
                        sub = Api.SubResult(fallback, sub.info, false, "")
                    } else {
                        upd { it.copy(loadingSub = false) }
                        toast(sub.note.ifBlank { if (Lang.isEn()) "No servers in subscription" else "سروری در اشتراک نیست" })
                        return@launch
                    }
                }
                val old = Prefs.servers()
                val favKeys = old.filter { it.favorite }.map { it.key() }.toSet()
                val groupByKey = old.associate { it.key() to it.group }
                // هر اشتراک گروه خودش را دارد تا با سرورهای دیگر قاطی نشود
                // نام پایدار تا هر بروزرسانی گروه تکراری نسازد
                val subGroup = "اشتراک"
                Prefs.addGroup(subGroup)
                val merged = mutableListOf<Server>()
                var unparsed = 0
                sub.links.forEach { link ->
                    val s = Links.parse(link)
                    if (s == null) { unparsed++; return@forEach }
                    val k = s.key()
                    val prev = old.firstOrNull { it.key() == k }
                    s.id = prev?.id ?: s.id
                    s.favorite = prev?.favorite ?: favKeys.contains(k)
                    // سرور تازه در گروه همان اشتراک می‌رود؛ سرور قبلی گروه خودش را نگه می‌دارد
                    s.group = prev?.group?.takeIf { it.isNotBlank() } ?: subGroup
                    s.fromSub = true
                    merged.add(s)
                }
                // اگر هیچ لینکی خوانده نشد، فهرست قبلی پاک نمی‌شود
                if (merged.isEmpty()) {
                    upd { it.copy(loadingSub = false) }
                    toast(
                        if (Lang.isEn())
                            "The subscription arrived but none of its links could be read ($unparsed). Paste them manually in Servers."
                        else
                            "اشتراک آمد ولی هیچ‌کدام از لینک‌هایش خوانده نشد ($unparsed). در صفحهٔ سرورها دستی اضافه کن."
                    )
                    return@launch
                }
                // سرورهایی که خود کاربر دستی اضافه کرده و در اشتراک نیستند هم می‌مانند
                old.forEach { s ->
                    if (merged.none { it.key() == s.key() } && !s.fromSub) merged.add(s)
                }
                Prefs.saveServers(merged)
                val sel = Prefs.selectedId.takeIf { id -> merged.any { it.id == id } } ?: merged.firstOrNull()?.id.orEmpty()
                Prefs.selectedId = sel
                upd { it.copy(servers = merged, selectedId = sel, loadingSub = false, groups = Prefs.groups()) }
                LogBook.info("subscription: ${merged.size} servers, group=$subGroup")
                if (!silent) toast(
                    if (Lang.isEn()) "${merged.size} servers loaded" else "${merged.size} سرور بارگذاری شد"
                )
            } catch (e: Exception) {
                upd { it.copy(loadingSub = false) }
                toast(e.message ?: "خطا")
            }
        }
    }

    /**
     * لینک‌های سرور را اضافه می‌کند.
     * اگر groupName داده شود (مثلاً از یک لینک اشتراک)، سرورها داخل همان گروه می‌روند
     * و گروه هم ساخته می‌شود. برای لینک‌های خالی/دستی هیچ گروهی ساخته نمی‌شود.
     */
    fun addLinks(text: String, groupName: String = "") {
        val found = Links.extract(text)
        if (found.isEmpty()) {
            toast(if (Lang.isEn()) "No valid link found" else "لینک معتبری پیدا نشد")
            return
        }
        val list = Prefs.servers().toMutableList()
        var added = 0
        found.forEach { link ->
            val s = Links.parse(link) ?: return@forEach
            if (list.any { it.key() == s.key() }) return@forEach
            if (groupName.isNotBlank()) { s.group = groupName; s.fromSub = true }
            list.add(s); added++
        }
        if (added == 0) {
            toast(if (Lang.isEn()) "These servers already exist" else "این سرورها قبلاً اضافه شده‌اند")
            return
        }
        if (groupName.isNotBlank()) Prefs.addGroup(groupName)
        Prefs.saveServers(list)
        val sel = Prefs.selectedId.ifBlank { list.firstOrNull()?.id.orEmpty() }
        Prefs.selectedId = sel
        upd { it.copy(servers = list, selectedId = sel, groups = Prefs.groups()) }
        toast(
            when {
                groupName.isNotBlank() && Lang.isEn() -> "$added server(s) added to \"$groupName\""
                groupName.isNotBlank() -> "$added سرور در گروه «$groupName» اضافه شد"
                Lang.isEn() -> "$added server(s) added"
                else -> "$added سرور اضافه شد"
            }
        )
    }

    /**
     * بروزرسانی گروه یک لینک اشتراک: سرورهای همان گروه با محتوای تازه
     * جایگزین می‌شوند (سرور حذف‌شده از اشتراک هم از فهرست می‌رود) و
     * ستاره و شناسهٔ سرورهای باقی‌مانده حفظ می‌شود.
     */
    fun replaceSubGroup(group: String, body: String) {
        val found = Links.extract(body)
        val parsed = found.mapNotNull { Links.parse(it) }
        if (parsed.isEmpty()) {
            toast(if (Lang.isEn()) "No valid server in this subscription" else "سرور معتبری در این اشتراک نبود")
            return
        }
        val list = Prefs.servers().toMutableList()
        val oldInGroup = list.filter { it.group == group && it.fromSub }
        val byKey = oldInGroup.associateBy { it.key() }
        val newKeys = parsed.map { it.key() }.toSet()
        val before = list.size
        list.removeAll { it.group == group && it.fromSub && it.key() !in newKeys }
        var added = 0
        var updated = 0
        parsed.forEach { srv ->
            val prev = byKey[srv.key()]
            if (prev != null) {
                val idx = list.indexOfFirst { it.id == prev.id }
                if (idx >= 0) {
                    srv.id = prev.id
                    srv.favorite = prev.favorite
                    srv.group = group
                    srv.fromSub = true
                    list[idx] = srv
                    updated++
                }
            } else if (list.none { it.key() == srv.key() }) {
                srv.group = group
                srv.fromSub = true
                list.add(srv)
                added++
            }
        }
        Prefs.addGroup(group)
        Prefs.saveServers(list)
        val sel = Prefs.selectedId.takeIf { id -> list.any { it.id == id } } ?: list.firstOrNull()?.id.orEmpty()
        Prefs.selectedId = sel
        upd { it.copy(servers = list, selectedId = sel, groups = Prefs.groups()) }
        val removed = (before - list.size).coerceAtLeast(0)
        LogBook.info("subscription refresh: +$added ~$updated -$removed")
        toast(
            if (Lang.isEn()) "Updated: $added new, $updated refreshed, $removed removed"
            else "بروزرسانی شد: $added تازه · $updated تازه‌سازی · $removed حذف"
        )
    }

    /** نام کوتاه و خوانا برای گروهی که از یک لینک اشتراک ساخته می‌شود */
    private fun subGroupName(url: String): String {
        val host = try { java.net.URL(url).host } catch (_: Exception) { "" }
        // نام گروه پایدار است تا هر بار بروزرسانی، گروه تکراری ساخته نشود
        return host.removePrefix("www.").ifBlank { "اشتراک" }
    }

    /**
     * لینک اشتراک (http) که از QR اسکن شده: محتوایش گرفته و به سرورها اضافه می‌شود.
     * اگر لینک خودش اشتراک نبود، همان متن به‌عنوان چند لینک خوانده می‌شود.
     */
    fun addSubscriptionUrl(url: String) {
        if (url.startsWith("http://") || url.startsWith("https://")) Prefs.addSubUrl(url)
        scope.launch {
            upd { it.copy(loadingSub = true) }
            val r = try { Net.call(url, "GET", null, 25000, "v2rayN/6.45 NetGozar-Android") } catch (_: Exception) { null }
            val body = if (r != null && r.error.isEmpty() && r.status in 200..299) r.body else ""
            if (body.isBlank()) {
                upd { it.copy(loadingSub = false) }
                toast(
                    if (Lang.isEn()) "Subscription link did not respond"
                    else "لینک اشتراک پاسخ نداد؛ اتصال اینترنت یا VPN را چک کن"
                )
                return@launch
            }
            // هر لینک اشتراک گروه خودش را دارد تا با سرورهای دیگر قاطی نشود
            val group = subGroupName(url)
            LogBook.info("subscription url imported: $group")
            withContext(Dispatchers.Main) {
                replaceSubGroup(group, body)
                upd { it.copy(loadingSub = false) }
            }
        }
    }

    /** بروزرسانی یک لینک اشتراک مشخص (دکمهٔ کنار همان لینک) */
    fun refreshSubUrl(url: String) {
        val u = url.trim()
        if (u.isEmpty()) return
        scope.launch {
            upd { it.copy(loadingSub = true) }
            val r = try { Net.call(u, "GET", null, 25000, "v2rayN/6.45 NetGozar-Android") } catch (_: Exception) { null }
            if (r == null || r.error.isNotEmpty() || r.status !in 200..299 || r.body.isBlank()) {
                upd { it.copy(loadingSub = false) }
                toast(if (Lang.isEn()) "Subscription did not respond" else "لینک اشتراک پاسخ نداد")
                return@launch
            }
            withContext(Dispatchers.Main) {
                replaceSubGroup(subGroupName(u), r.body)
                upd { it.copy(loadingSub = false) }
            }
        }
    }

    /** حذف یک لینک اشتراک از فهرست (سرورهایش دست نمی‌خورند) */
    fun removeSubUrl(url: String) {
        Prefs.removeSubUrl(url)
        toast(if (Lang.isEn()) "Subscription link removed" else "لینک اشتراک حذف شد")
    }

    /** بروزرسانی همهٔ اشتراک‌ها: اشتراک سریال + لینک‌های خارجی ذخیره‌شده */
    fun refreshAllSubs() {
        refreshSub()
        val urls = Prefs.subUrls.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (urls.isEmpty() && Prefs.serial.isBlank()) {
            toast(if (Lang.isEn()) "No subscription link saved yet" else "هنوز لینک اشتراکی ذخیره نشده")
        }
        urls.forEach { u ->
            scope.launch {
                try {
                    val r = Net.call(u, "GET", null, 25000, "v2rayN/6.45 NetGozar-Android")
                    if (r.error.isEmpty() && r.status in 200..299 && r.body.isNotBlank()) {
                        withContext(Dispatchers.Main) { replaceSubGroup(subGroupName(u), r.body) }
                    }
                } catch (_: Exception) { }
            }
        }
    }

    /** لینک اشتراک همین سریال برای کپی/کیو‌آر */
    fun mySubscriptionLink(): String {
        val serial = Prefs.serial
        if (!Prefs.SERIAL_RE.matches(serial)) return ""
        return Prefs.shortSubLink.ifBlank { Api.subscriptionLink(serial, Prefs.machineId) }
    }

    /** لینک کوتاه را از سرور می‌گیرد؛ سرور قدیمی این مسیر را ندارد و خالی می‌ماند */
    fun refreshSubLink() {
        val serial = Prefs.serial
        if (!Prefs.SERIAL_RE.matches(serial)) return
        scope.launch {
            try {
                val short = Api.shortSubscriptionLink(serial, Prefs.machineId)
                if (short.isNotBlank()) {
                    Prefs.shortSubLink = short
                    upd { it.copy(subLink = short) }
                }
            } catch (_: Throwable) { }
        }
    }

    /**
     * سرورهای یک اعلان را در گروهی به نام همان اعلان اضافه می‌کند
     * تا کاربر بفهمد از کجا آمده‌اند. برگشت: تعداد اضافه‌شده.
     */
    fun addNoticeServers(notice: Notice): Int {
        val group = "اعلان · " + notice.title(Lang.isEn()).take(24)
        addLinks(notice.links.joinToString("\n"), group)
        return flow.value.servers.count { it.group == group }
    }

    /* ---------------- گروه‌ها ---------------- */

    fun createGroup(name: String) {
        Prefs.addGroup(name)
        upd { it.copy(groups = Prefs.groups()) }
    }

    fun renameGroup(from: String, to: String) {
        Prefs.renameGroup(from, to)
        upd { it.copy(groups = Prefs.groups(), servers = Prefs.servers()) }
    }

    fun deleteGroup(name: String) {
        Prefs.removeGroup(name)
        upd { it.copy(groups = Prefs.groups(), servers = Prefs.servers()) }
    }

    fun moveToGroup(serverId: String, group: String) {
        Prefs.moveToGroup(serverId, group)
        upd { it.copy(groups = Prefs.groups(), servers = Prefs.servers()) }
    }

    /** ستاره‌دار/بی‌ستاره کردن همهٔ سرورهای یک گروه */
    fun favoriteGroup(group: String, favorite: Boolean) {
        val list = Prefs.servers()
        var changed = false
        list.forEach { if (it.group == group && it.favorite != favorite) { it.favorite = favorite; changed = true } }
        if (!changed) return
        Prefs.saveServers(list)
        upd { it.copy(servers = list.toList()) }
        toast(
            if (Lang.isEn()) (if (favorite) "All starred" else "Stars removed")
            else (if (favorite) "همهٔ سرورهای گروه ستاره‌دار شد" else "ستارهٔ همه برداشته شد")
        )
    }

    /** انتخاب و اتصال به سریع‌ترین سرور یک گروه (اگر پینگ نباشد، اول پینگ می‌گیرد) */
    fun connectFastestInGroup(group: String) {
        val list = flow.value.servers.filter { it.group == group }
        if (list.isEmpty()) return
        val known = list.mapNotNull { s -> flow.value.pings[s.id]?.takeIf { it > 0 }?.let { s to it } }
        if (known.isNotEmpty()) {
            val best = known.minByOrNull { it.second }!!.first
            select(best.id)
            if (!top.netgozar.app.vpn.VpnState.flow.value.running && !top.netgozar.app.vpn.VpnState.flow.value.connecting) startVpnFor(best.id)
            toast(if (Lang.isEn()) "Fastest: ${best.name}" else "سریع‌ترین: ${best.name}")
            return
        }
        scope.launch {
            var bestId = ""
            var bestMs = Long.MAX_VALUE
            for (s in list) {
                val q = try { NetQuality.measure(s.address, s.port.coerceAtLeast(1), 2, 1200) } catch (_: Exception) { null }
                val ms = q?.takeIf { it.ok }?.avgMs ?: -1L
                upd { it.copy(pings = it.pings + (s.id to ms)) }
                if (ms > 0 && ms < bestMs) { bestMs = ms; bestId = s.id }
            }
            if (bestId.isBlank()) {
                toast(if (Lang.isEn()) "No server in this group answered" else "هیچ سروری در این گروه جواب نداد")
            } else {
                select(bestId)
                if (!top.netgozar.app.vpn.VpnState.flow.value.running && !top.netgozar.app.vpn.VpnState.flow.value.connecting) startVpnFor(bestId)
            }
        }
    }

    /** کپی همهٔ لینک‌های یک گروه (برای انتقال به برنامهٔ دیگر) */
    fun copyGroupLinks(group: String) {
        val ctx = appCtx ?: return
        val text = flow.value.servers.filter { it.group == group && it.raw.isNotBlank() }
            .joinToString("\n") { it.raw }
        if (text.isBlank()) {
            toast(if (Lang.isEn()) "This group has no shareable links" else "این گروه لینک قابل اشتراک ندارد")
            return
        }
        copyText(ctx, text, if (Lang.isEn()) "Group links copied" else "لینک‌های گروه کپی شد")
    }

    /**
     * شروع تونل روی سرور مشخص. اگر اجازهٔ VPN داده نشده، فقط انتخاب می‌شود
     * تا کاربر با دکمهٔ اصلی اجازه را تأیید کند.
     */
    fun startVpnFor(id: String) {
        val ctx = appCtx ?: return
        try {
            val need = android.net.VpnService.prepare(ctx)
            if (need != null) {
                toast(if (Lang.isEn()) "Open the app and allow VPN access" else "برنامه را باز کن و دسترسی VPN را تأیید کن")
                return
            }
            top.netgozar.app.vpn.TunnelService.start(ctx, id)
        } catch (_: Throwable) {
        }
    }

    fun toggleGroup(name: String) {
        val nowCollapsed = !flow.value.collapsed.contains(name)
        Prefs.setGroupCollapsed(name, nowCollapsed)
        upd { it.copy(collapsed = Prefs.collapsedGroups()) }
    }

    /* ---------------- فروشگاه ---------------- */

    fun loadCatalog(force: Boolean = false) {
        if (flow.value.loadingCatalog) return
        if (!force && flow.value.catalog.plans.isNotEmpty()) return
        upd { it.copy(loadingCatalog = true) }
        scope.launch {
            try {
                val c = Orders.catalog()
                upd { it.copy(catalog = c, loadingCatalog = false) }
            } catch (e: Exception) {
                upd { it.copy(loadingCatalog = false) }
                toast(e.message ?: "دریافت پلن‌ها ناموفق بود")
            }
        }
    }

    fun buyPlan(plan: Plan) = openCheckout(plan.id, plan.gb, plan.days, plan.price, plan.name)

    fun buyCustom(gb: Double) {
        val perGb = flow.value.catalog.pricePerGb
        if (perGb <= 0) {
            toast(if (Lang.isEn()) "Custom traffic is not available" else "خرید حجم دلخواه فعلاً فعال نیست")
            return
        }
        openCheckout(0, gb, 30, (gb * perGb).toInt(), if (Lang.isEn()) "Custom traffic" else "حجم دلخواه")
    }

    /** باز کردن فرم خرید: شمارهٔ موبایل، کارت و رسید — بدون فعال‌سازی فوری */
    fun openCheckout(planId: Int, gb: Double, days: Int, amount: Int, title: String) {
        upd {
            it.copy(
                checkout = Checkout(planId, gb, days, amount, title),
                checkoutBusy = false,
                checkoutError = ""
            )
        }
    }

    fun closeCheckout() = upd { it.copy(checkout = null, checkoutBusy = false, checkoutError = "") }

    fun setCheckoutError(msg: String) = upd { it.copy(checkoutError = msg) }

    /**
     * ثبت سفارش + ارسال رسید در یک مرحله.
     * تا تأیید مدیر هیچ حجمی فعال نمی‌شود؛ سریال فقط برای پیگیری ساخته می‌شود.
     */
    fun submitCheckout(phoneRaw: String, receipt: ByteArray?, note: String = "", emailRaw: String = "") {
        val c = flow.value.checkout ?: return
        if (flow.value.checkoutBusy) return
        val phone = normalizePhone(phoneRaw)
        if (phone.isEmpty()) {
            upd { it.copy(checkoutError = if (Lang.isEn()) "Enter a valid mobile number (09…)" else "شمارهٔ موبایل معتبر بزن (۰۹…)") }
            return
        }
        if (receipt == null) {
            upd { it.copy(checkoutError = if (Lang.isEn()) "Attach the payment receipt photo" else "عکس رسید پرداخت را انتخاب کن") }
            return
        }
        Prefs.phone = phone
        val em = emailRaw.trim().lowercase()
        if (em.isNotEmpty() && !Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(em)) {
            upd { it.copy(checkoutError = if (Lang.isEn()) "Enter a valid email" else "ایمیل معتبر نیست") }
            return
        }
        if (em.isNotEmpty()) Prefs.recoverEmail = em
        upd { it.copy(checkoutBusy = true, checkoutError = "") }
        scope.launch {
            try {
                val o = Orders.create(c.planId, c.gb, phone, em)
                if (Prefs.SERIAL_RE.matches(o.serial)) Prefs.serial = o.serial
                upd { it.copy(checkoutBusy = false, checkout = null, activeOrder = o) }
                LogBook.info("order created #${o.orderId}")
                var receiptOk = false
                try {
                    Orders.sendReceipt(o.orderId, receipt, note)
                    receiptOk = true
                    upd { it.copy(activeOrder = null) }
                } catch (e: Exception) {
                    LogBook.warn("receipt failed: ${e.message}")
                    upd {
                        it.copy(
                            activeOrder = o,
                            checkoutError = (e.message ?: "").ifBlank {
                                if (Lang.isEn()) "Receipt upload failed; try again below" else "ارسال رسید ناموفق بود؛ پایین دوباره بفرست"
                            }
                        )
                    }
                }
                toast(
                    when {
                        receiptOk && Lang.isEn() -> "Order #${o.orderId} sent — waiting for admin approval"
                        receiptOk -> "سفارش #${o.orderId} ثبت و رسید ارسال شد — منتظر تأیید مدیر"
                        Lang.isEn() -> "Order #${o.orderId} created — send the receipt"
                        else -> "سفارش #${o.orderId} ثبت شد — رسید را بفرست"
                    }
                )
                loadOrders()
                refreshPlan(quiet = true)
            } catch (e: Exception) {
                upd {
                    it.copy(
                        checkoutBusy = false,
                        checkoutError = e.message.orEmpty().ifBlank {
                            if (Lang.isEn()) "Could not create the order" else "ثبت سفارش ناموفق بود"
                        }
                    )
                }
                LogBook.warn("checkout failed: ${e.message}")
            }
        }
    }

    /** 09123456789 / +98912… / 912… → 09123456789 */
    fun normalizePhone(raw: String): String {
        var d = raw.filter(Char::isDigit)
        if (d.length == 10 && d.startsWith("9")) d = "0$d"
        if (d.length == 12 && d.startsWith("98")) d = "0" + d.substring(2)
        return if (Regex("^09\\d{9}$").matches(d)) d else ""
    }

    fun loadOrders() {
        if (!Prefs.hasSerial && Prefs.phone.isBlank()) return
        upd { it.copy(loadingOrders = true) }
        scope.launch {
            val prev = flow.value.orders.associate { it.id to it.status }
            val list = Orders.list()
            val approved = list.any { o -> o.status == "approved" && prev[o.id] != null && prev[o.id] != "approved" }
            upd { it.copy(orders = list, loadingOrders = false) }
            if (approved) {
                toast(if (Lang.isEn()) "Order approved — traffic added" else "سفارش تأیید شد — حجم اضافه شد")
                refreshPlan(quiet = true)
                // سرورهای اشتراک هم تازه شوند تا کاربر بلافاصله وصل شود
                refreshSub(silent = true)
            }
        }
    }

    fun openPayFor(order: Order) {
        upd {
            it.copy(activeOrder = Orders.Created(
                orderId = order.id, code = order.code, amount = order.amount,
                gb = order.gb, days = order.days, type = order.type, title = "", card = "",
                holder = "", message = ""
            ))
        }
    }

    fun closePay() = upd { it.copy(activeOrder = null) }

    fun sendReceipt(orderId: Int, bytes: ByteArray, note: String) {
        if (flow.value.sendingReceipt) return
        upd { it.copy(sendingReceipt = true) }
        scope.launch {
            try {
                Orders.sendReceipt(orderId, bytes, note)
                upd { it.copy(sendingReceipt = false, activeOrder = null) }
                toast(if (Lang.isEn()) "Receipt sent — waiting for review" else "رسید ثبت شد و برای بررسی ارسال شد")
                loadOrders()
                LogBook.info("receipt sent #$orderId")
            } catch (e: Exception) {
                upd { it.copy(sendingReceipt = false) }
                toast(e.message ?: "ارسال رسید ناموفق بود")
                LogBook.warn("receipt failed: ${e.message}")
            }
        }
    }

    /* ---------------- عیب‌یابی، تست سرعت، لاگ ---------------- */

    /**
     * بررسی مرحله‌ای. کل بررسی سقف زمانی دارد؛ اگر هسته یا شبکه جواب ندهد،
     * به‌جای معلق‌ماندن دکمه، گزارش «ناتمام» نشان داده می‌شود.
     */
    fun runDiagnostics() {
        val stuck = flow.value.diagnosing &&
            System.currentTimeMillis() - diagStartedAt > 120_000
        if (flow.value.diagnosing && !stuck) {
            toast(if (Lang.isEn()) "A check is already running" else "یک بررسی در جریان است؛ چند لحظه صبر کن")
            return
        }
        if (stuck) LogBook.warn("diagnostics flag was stuck - reset")
        diagStartedAt = System.currentTimeMillis()
        upd { it.copy(diagnosing = true, diag = null) }
        scope.launch {
            try {
                // Diagnostics.run() کاملاً مسدودکننده است؛ روی رشتهٔ جدا اجرا
                // می‌شود و await با سقف زمانی، پس بررسی هیچ‌وقت معلق نمی‌ماند.
                val job = async(Dispatchers.IO) { Diagnostics.run() }
                val rep = try {
                    kotlinx.coroutines.withTimeout(75_000L) { job.await() }
                } catch (_: Throwable) {
                    job.cancel()
                    Diagnostics.Report(
                        false,
                        if (Lang.isEn()) "The check timed out — network or core did not respond"
                        else "بررسی طول کشید و کامل نشد — شبکه یا هسته پاسخ نداد",
                        listOf(
                            Diagnostics.Step(
                                if (Lang.isEn()) "Check" else "اجرای بررسی",
                                false,
                                if (Lang.isEn()) "Timed out" else "زمان تمام شد"
                            )
                        )
                    )
                }
                upd { it.copy(diag = rep) }
                LogBook.info("diagnostics: " + rep.summary)
            } catch (t: Throwable) {
                LogBook.warn("diagnostics failed: ${t.message}")
                upd {
                    it.copy(
                        diag = Diagnostics.Report(
                            false,
                            if (Lang.isEn()) "The check could not run" else "بررسی انجام نشد",
                            listOf(
                                Diagnostics.Step(
                                    if (Lang.isEn()) "Check" else "اجرای بررسی",
                                    false,
                                    t.message?.take(60) ?: ""
                                )
                            )
                        )
                    )
                }
            } finally {
                upd { it.copy(diagnosing = false) }
            }
        }
    }

    fun runSpeedTest() {
        if (flow.value.speedRunning) return
        upd { it.copy(speedRunning = true, speed = null, speedProgress = 0) }
        scope.launch {
            try {
                val r = SpeedTest.run(progress = { got -> upd { it.copy(speedProgress = got) } })
                upd { it.copy(speed = r) }
                LogBook.info("speed: %.1f Mbps".format(r.mbps))
            } catch (t: Throwable) {
                LogBook.warn("speed test failed: ${t.message}")
            } finally {
                upd { it.copy(speedRunning = false) }
            }
        }
    }

    fun refreshLogs() = upd { it.copy(logs = LogBook.list()) }

    fun clearLogs() {
        LogBook.clear()
        upd { it.copy(logs = emptyList()) }
    }

    fun checkUpdate() {
        if (flow.value.checkingUpdate) return
        upd { it.copy(checkingUpdate = true) }
        scope.launch {
            try {
                val cur = top.netgozar.app.BuildConfig.VERSION_NAME
                val info = Updater.check(cur)
                Prefs.lastUpdateCheck = System.currentTimeMillis()
                Prefs.lastUpdateVersion = info.version
                upd { it.copy(update = info) }
                LogBook.info("update check: ${info.version} available=${info.available}")
            } catch (t: Throwable) {
                LogBook.warn("update check failed: ${t.message}")
            } finally {
                upd { it.copy(checkingUpdate = false) }
            }
        }
    }

    fun deleteServer(id: String) {
        val list = Prefs.servers().filter { it.id != id }
        Prefs.saveServers(list)
        val sel = if (Prefs.selectedId == id) (list.firstOrNull()?.id ?: "") else Prefs.selectedId
        Prefs.selectedId = sel
        upd { it.copy(servers = list, selectedId = sel) }
    }

    /** حذف همهٔ سرورها (و گروه‌ها) با یک تأیید از رابط کاربری */
    fun deleteAllServers() {
        Prefs.saveServers(emptyList())
        Prefs.selectedId = ""
        Prefs.saveGroups(mutableListOf())
        upd { it.copy(servers = emptyList(), selectedId = "", groups = emptyList()) }
        toast(if (Lang.isEn()) "All servers removed" else "همهٔ سرورها حذف شدند")
    }

    fun toggleFavorite(id: String) {
        val list = Prefs.servers()
        val s = list.firstOrNull { it.id == id } ?: return
        s.favorite = !s.favorite
        Prefs.saveServers(list)
        upd { it.copy(servers = list.toList()) }
    }

    /**
     * انتخاب سرور. اگر تونل همین حالا وصل است، اتصال به‌طور خودکار روی
     * سرور تازه برقرار می‌شود؛ قبلاً انتخاب سرور در حالت وصل هیچ اثری
     * نداشت و کاربر فکر می‌کرد سرورها وصل نمی‌شوند.
     */
    private var switchJob: kotlinx.coroutines.Job? = null

    fun select(id: String) {
        val prev = flow.value.selectedId
        Prefs.selectedId = id
        upd { it.copy(selectedId = id) }
        if (prev == id) return
        val st = top.netgozar.app.vpn.VpnState.flow.value
        if (!st.running && !st.connecting) return
        if (st.dnsOnly) return
        // اگر کاربر چند سرور را پشت سر هم بزند، فقط آخرین درخواست اجرا
        // می‌شود؛ وگرنه چند قطع/وصل هم‌زمان با هم می‌جنگند.
        switchJob?.cancel()
        switchJob = scope.launch {
            val ctx = appCtx ?: return@launch
            top.netgozar.app.vpn.TunnelService.stop(ctx)
            kotlinx.coroutines.delay(700)
            top.netgozar.app.vpn.TunnelService.start(ctx, id)
        }
    }

    fun selected(): Server? = flow.value.servers.firstOrNull { it.id == flow.value.selectedId }
        ?: flow.value.servers.firstOrNull()

    /* ---------------- پینگ ---------------- */

    /**
     * پینگ همهٔ سرورها؛ در پایان کم‌پینگ‌ترین سرور خودکار انتخاب می‌شود
     * تا کاربر لازم نباشد دستی بگردد.
     */
    /**
     * پینگ واقعی از داخل هسته برای چند سرور، هم‌زمان.
     *
     * این عدد همان تأخیر واقعی عبور از سرور است، نه فقط باز بودن پورت؛
     * پس اگر سروری پینگ خوب ولی اتصالش خراب باشد، همین‌جا معلوم می‌شود.
     * وقتی تونل وصل است هسته اجازهٔ این تست را نمی‌دهد و نقشه خالی برمی‌گردد.
     */
    private suspend fun corePingMap(list: List<Server>): Map<String, Long>? {
        val st = top.netgozar.app.vpn.VpnState.flow.value
        if (st.running || st.connecting || list.isEmpty()) return null
        // اگر مسیر بومی از فراخوانی قبلی هنوز گیر کرده، مستقیم سراغ TCP می‌رویم
        if (top.netgozar.app.vpn.NativeLane.busy()) return null
        // هستهٔ Xray تست پینگ را فقط وقتی می‌پذیرد که هیچ نمونهٔ فعالی
        // نداشته باشد؛ اگر کتابخانه بارگذاری نشود همین‌جا رد می‌شویم.
        if (!top.netgozar.app.vpn.XrayEngine.available()) return null
        val items = list.mapNotNull { srv ->
            val json = try { top.netgozar.app.vpn.XrayConfig.buildProbe(srv) } catch (_: Throwable) { null }
            if (json == null) null else srv.id to json
        }
        if (items.isEmpty()) return null
        // هسته تست پینگ را فقط وقتی می‌پذیرد که نمونهٔ مدیریت‌شده‌ای نداشته
        // باشد («pingBatch requires an isolated process…»). اگر تونل تازه
        // قطع شده و نمونهٔ قبلی هنوز بسته نشده، این‌جا یک‌بار پاک می‌شود؛
        // چون بالاتر مطمئن شدیم تونلی روشن نیست، به اتصال فعال آسیب نمی‌زند.
        try { top.netgozar.app.vpn.XrayEngine.stop() } catch (_: Throwable) { }
        val url = Prefs.pingUrl.ifBlank { "https://www.gstatic.com/generate_204" }
        // سقف ۸ ثانیه: عدد بالاتر یعنی کاربر تا ۱۲ ثانیه منتظر می‌ماند؛
        // برای تشخیص سریع‌ترین سرور همین کافی است.
        val timeout = Prefs.pingTimeout.coerceIn(3_000, 8_000)
        val out = HashMap<String, Long>()
        var answered = false
        // دسته‌های کوچک تا یک فراخوانی بومی هیچ‌وقت خیلی طول نکشد
        for (chunk in items.chunked(8)) {
            val r = try {
                top.netgozar.app.vpn.XrayEngine.pingBatch(chunk, timeout, url)
            } catch (_: Throwable) { null } ?: break
            if (r.isNotEmpty()) {
                out.putAll(r)
                answered = true
            }
        }
        return if (answered) out else emptyMap()
    }

    /**
     * تست پینگ یک مجموعه سرور با دو مسیر پشت سر هم:
     *  ۱) تست واقعی هسته (دقیق‌ترین عدد؛ فقط وقتی تونل خاموش است)
     *  ۲) اتصال TCP مستقیم و بیرون از تونل (اگر هسته در دسترس نبود یا
     *     هیچ سروری از مسیر هسته جواب نداد)
     *
     * مسیر TCP موازی اجرا می‌شود تا تست چند ده سرور هم چند ثانیه بیشتر
     * طول نکشد؛ قبلاً یکی‌یکی بود و «پینگ همه» می‌توانست دقیقه‌ها طول بکشد
     * و در این مدت دکمه‌ها قفل بمانند.
     */
    private suspend fun pingServers(list: List<Server>, samples: Int = 3): Map<String, Long> {
        if (list.isEmpty()) return emptyMap()
        val out = HashMap<String, Long>()
        val core = try { corePingMap(list) } catch (_: Throwable) { null }
        if (core != null && core.values.any { it > 0 }) {
            list.forEach { srv -> out[srv.id] = core[srv.id] ?: -1L }
            LogBook.info("ping core: ${out.values.count { it > 0 }}/${list.size}")
            return out
        }
        // فهرست بلند → نمونهٔ کمتر، تا زمان کل قابل‌قبول بماند
        val n = when {
            list.size > 20 -> 1
            list.size > 8 -> 2
            else -> samples
        }
        val gate = Semaphore(6)
        val measured = kotlinx.coroutines.coroutineScope {
            list.map { srv ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        val q = try {
                            NetQuality.measure(srv.address, srv.port.coerceAtLeast(1), n, 1_500)
                        } catch (_: Throwable) { null }
                        srv.id to q
                    }
                }
            }.awaitAll()
        }
        measured.forEach { (id, q) ->
            out[id] = q?.takeIf { it.ok }?.avgMs ?: -1L
            if (q != null) {
                upd {
                    it.copy(
                        pingJitter = it.pingJitter + (id to q.jitterMs),
                        pingLoss = it.pingLoss + (id to q.lossPct)
                    )
                }
            }
        }
        LogBook.info("ping tcp: ${out.values.count { it > 0 }}/${list.size}")
        return out
    }

    /* ---------------- تست پینگ ---------------- */

    /**
     * شروع یک تست پینگ. اگر تستی در جریان باشد false برمی‌گرداند.
     *
     * اگر تست قبلی بیش از دو دقیقه «در جریان» مانده باشد (مثلاً فراخوانی
     * بومی روی دستگاه گیر کرده باشد) رها می‌شود تا دکمه‌ها هیچ‌وقت برای
     * همیشه قفل نمانند.
     */
    @Volatile private var pingStartedAt = 0L
    @Volatile private var diagStartedAt = 0L
    private val pingLock = Any()

    private fun pingBegin(): Boolean {
        var started = false
        synchronized(pingLock) {
            val stuck = flow.value.pinging &&
                System.currentTimeMillis() - pingStartedAt > 120_000
            if (!flow.value.pinging || stuck) {
                if (stuck) LogBook.warn("ping flag was stuck - reset")
                pingStartedAt = System.currentTimeMillis()
                upd { it.copy(pinging = true) }
                started = true
            }
        }
        return started
    }

    private fun pingEnd() = synchronized(pingLock) {
        upd { it.copy(pinging = false) }
    }

    /** پینگ یک سرور؛ نتیجه همان‌جا در فهرست به‌روز می‌شود */
    fun pingOne(id: String) {
        val s = flow.value.servers.firstOrNull { it.id == id } ?: return
        if (!pingBegin()) {
            toast(if (Lang.isEn()) "A test is already running" else "یک تست در جریان است؛ چند لحظه صبر کن")
            return
        }
        scope.launch {
            try {
                val m = pingServers(listOf(s), 3)
                upd { it.copy(pings = it.pings + m) }
                val ms = m[s.id] ?: -1L
                if (ms <= 0) {
                    toast(if (Lang.isEn()) "${s.name}: no answer" else "${s.name}: جواب نداد")
                }
            } catch (t: Throwable) {
                LogBook.warn("ping one failed: ${t.message}")
                toast(if (Lang.isEn()) "Ping failed" else "تست پینگ انجام نشد")
            } finally {
                pingEnd()
            }
        }
    }

    /** پینگ همهٔ سرورهای یک گروه؛ سریع‌ترین همان گروه انتخاب می‌شود */
    fun pingGroup(name: String) {
        if (!pingBegin()) {
            toast(if (Lang.isEn()) "A test is already running" else "یک تست در جریان است؛ چند لحظه صبر کن")
            return
        }
        val list = flow.value.servers.filter { it.group == name }
        if (list.isEmpty()) {
            pingEnd()
            toast(if (Lang.isEn()) "This group has no servers" else "این گروه سروری ندارد")
            return
        }
        scope.launch {
            try {
                val results = pingServers(list, 3)
                upd { it.copy(pings = it.pings + results) }
                val best = results.entries.filter { it.value > 0 }.minByOrNull { it.value }
                if (best != null) {
                    toast(
                        if (Lang.isEn()) "Fastest in group: ${best.value} ms"
                        else "سریع‌ترین این گروه: ${best.value} میلی‌ثانیه"
                    )
                } else {
                    toast(if (Lang.isEn()) "No server in this group answered" else "هیچ سروری در این گروه جواب نداد")
                }
            } catch (t: Throwable) {
                LogBook.warn("ping group failed: ${t.message}")
                toast(if (Lang.isEn()) "Ping failed" else "تست پینگ انجام نشد")
            } finally {
                pingEnd()
            }
        }
    }

    fun pingAll() {
        if (!pingBegin()) {
            toast(if (Lang.isEn()) "A test is already running" else "یک تست در جریان است؛ چند لحظه صبر کن")
            return
        }
        val list = flow.value.servers
        if (list.isEmpty()) {
            pingEnd()
            toast(if (Lang.isEn()) "Add a server first" else "اول یک سرور اضافه کن")
            return
        }
        scope.launch {
            try {
                val results = pingServers(list, 4)
                upd { it.copy(pings = it.pings + results) }
                val best = results.entries.filter { it.value > 0 }.minByOrNull { it.value }
                val bestServer = best?.let { e -> list.firstOrNull { it.id == e.key } }
                if (bestServer != null) {
                    Prefs.selectedId = bestServer.id
                    upd { it.copy(selectedId = bestServer.id) }
                    LogBook.info("fastest server: ${bestServer.name} ${best!!.value}ms")
                    toast(
                        if (Lang.isEn()) "Fastest: ${bestServer.name} (${best!!.value} ms)"
                        else "سریع‌ترین: ${bestServer.name} (${best!!.value} میلی‌ثانیه)"
                    )
                } else {
                    toast(if (Lang.isEn()) "No server answered" else "هیچ سروری جواب نداد")
                }
            } catch (t: Throwable) {
                LogBook.warn("ping all failed: ${t.message}")
                toast(if (Lang.isEn()) "Ping failed" else "تست پینگ انجام نشد")
            } finally {
                pingEnd()
            }
        }
    }

    /** تست واقعی از داخل هسته (نه فقط اتصال TCP) — برای سرور انتخاب‌شده */
    /** پینگ واقعی DNS برای سرورهای انتخاب‌شده و پرکاربرد */
    fun pingDns(servers: List<String>) {
        if (flow.value.dnsPinging) {
            toast(if (Lang.isEn()) "DNS test is already running" else "تست DNS در جریان است؛ چند لحظه صبر کن")
            return
        }
        val list = servers.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (list.isEmpty()) {
            toast(if (Lang.isEn()) "Choose a DNS server first" else "اول یک DNS انتخاب کن")
            return
        }
        upd { it.copy(dnsPinging = true, dnsPings = emptyList()) }
        scope.launch {
            try {
                val res = try { DnsPing.pingAll(list) } catch (_: Exception) { emptyList() }
                upd { it.copy(dnsPings = res) }
                val best = res.filter { it.ok }.minByOrNull { it.ms }
                if (best != null) {
                    // بهترین DNS خودکار انتخاب و ذخیره می‌شود تا با اتصال بعدی اعمال شود
                    val prov = try {
                        DnsCatalog.everything().firstOrNull { it.primary == best.server || it.secondary == best.server }
                    } catch (_: Throwable) { null }
                    if (prov != null) {
                        Prefs.dnsProviderId = prov.id
                        Prefs.dnsPrimary = prov.primary
                        Prefs.dnsSecondary = prov.secondary
                    } else {
                        Prefs.dnsPrimary = best.server
                        Prefs.dnsSecondary = ""
                    }
                    Prefs.dnsMode = "custom"
                    LogBook.info("best dns: ${best.server} ${best.ms}ms")
                }
                toast(
                    when {
                        best != null && Lang.isEn() -> "Best DNS picked: ${best.server} (${best.ms} ms)"
                        best != null -> "بهترین DNS انتخاب شد: ${best.server} با ${best.ms} میلی‌ثانیه"
                        Lang.isEn() -> "No DNS answered"
                        else -> "هیچ DNS جواب نداد"
                    }
                )
            } catch (t: Throwable) {
                LogBook.warn("dns ping failed: ${t.message}")
                toast(if (Lang.isEn()) "DNS test failed" else "تست DNS انجام نشد")
            } finally {
                // قبلاً اگر خطایی رخ می‌داد این پرچم روشن می‌ماند و هر دو دکمهٔ
                // تست DNS برای همیشه بی‌اثر می‌شدند.
                upd { it.copy(dnsPinging = false) }
            }
        }
    }

    /* ---------------- سایت‌های من ---------------- */

    /** یک دامنه اضافه می‌کند و دامنه‌های وابسته/زیردامنه‌ها را خودکار می‌آورد */
    fun addSite(raw: String): Boolean {
        val d = SiteRules.normalize(raw) ?: return false
        val list = SiteRules.parse(Prefs.customSites).toMutableList()
        if (list.any { it == d || SiteRules.registrable(it) == SiteRules.registrable(d) }) return false
        list.add(d)
        Prefs.customSites = SiteRules.join(list)
        if (Prefs.autoSubdomains) refreshSiteSubdomains()
        return true
    }

    fun removeSite(domain: String) {
        val base = SiteRules.registrable(domain)
        val list = SiteRules.parse(Prefs.customSites).filter { it != domain }
        Prefs.customSites = SiteRules.join(list)
        // زیردامنه‌های همان سایت هم پاک شوند
        val subs = SiteRules.parse(Prefs.siteSubs).filter { !it.endsWith(".$base") && it != base }
        Prefs.siteSubs = SiteRules.join(subs)
    }

    /**
     * زیردامنه‌های واقعی هر سایت را از گواهی‌های عمومی می‌خواند و ذخیره می‌کند.
     * در شبکهٔ بسته بی‌صدا رد می‌شود؛ فهرست محلی همچنان کار می‌کند.
     */
    fun refreshSiteSubdomains() {
        val sites = SiteRules.parse(Prefs.customSites)
        if (sites.isEmpty() || !Prefs.autoSubdomains) return
        scope.launch {
            val found = LinkedHashSet<String>(SiteRules.parse(Prefs.siteSubs))
            sites.forEach { d ->
                val subs = withContext(Dispatchers.IO) { SiteRules.fetchSubdomains(d) }
                found.addAll(subs)
            }
            // فقط زیردامنهٔ سایت‌های فعلی نگه داشته شود
            val keep = found.filter { n -> sites.any { n.endsWith("." + SiteRules.registrable(it)) } }
            Prefs.siteSubs = SiteRules.join(keep)
            if (keep.isNotEmpty()) LogBook.info("site subdomains: ${keep.size}")
        }
    }

    fun probeSelected() {
        val s = selected() ?: run {
            toast(if (Lang.isEn()) "Choose a server first" else "اول یک سرور انتخاب کن")
            return
        }
        if (!pingBegin()) {
            toast(if (Lang.isEn()) "A test is already running" else "یک تست در جریان است؛ چند لحظه صبر کن")
            return
        }
        scope.launch {
            try {
                // ۱) تست واقعی از داخل هسته
                val delay = try {
                    top.netgozar.app.vpn.XrayEngine.probe(
                        top.netgozar.app.vpn.XrayConfig.buildProbe(s)
                    )
                } catch (_: Throwable) { -1L }
                if (delay > 0) {
                    upd { it.copy(pings = it.pings + (s.id to delay)) }
                    toast(
                        if (Lang.isEn()) "Core test: $delay ms"
                        else "تست هسته: $delay میلی‌ثانیه"
                    )
                    return@launch
                }
                // ۲) اگر هسته جواب نداد، اتصال TCP بیرون از تونل — تا کاربر
                //    بداند مشکل از سرور است یا از هسته
                val q = try {
                    NetQuality.measure(s.address, s.port.coerceAtLeast(1), 3, 2000)
                } catch (_: Throwable) { null }
                val ms = q?.takeIf { it.ok }?.avgMs ?: -1L
                upd { it.copy(pings = it.pings + (s.id to ms)) }
                val coreOk = try { top.netgozar.app.vpn.XrayEngine.available() } catch (_: Throwable) { false }
                toast(
                    when {
                        ms > 0 && Lang.isEn() -> "Core did not answer; TCP: $ms ms"
                        ms > 0 -> "هسته جواب نداد؛ اتصال TCP: $ms میلی‌ثانیه"
                        !coreOk && Lang.isEn() -> "Core is not available on this build"
                        !coreOk -> "هسته در این نسخه در دسترس نیست"
                        Lang.isEn() -> "Server did not answer"
                        else -> "سرور جواب نداد"
                    }
                )
            } catch (t: Throwable) {
                LogBook.warn("core test failed: ${t.message}")
                toast(if (Lang.isEn()) "Core test failed" else "تست هسته انجام نشد")
            } finally {
                pingEnd()
            }
        }
    }

    /**
     * پینگ سرور بر اساس نوع انتخاب‌شده:
     *  tcp   → اتصال خام به پورت سرور (سریع‌ترین و ساده‌ترین)
     *  proxy → درخواست واقعی از داخل هسته (نزدیک‌ترین به تجربهٔ کاربر)
     *  icmp  → isReachable سیستم (اگر اجازه بدهد)
     */
    private fun ping(s: Server): Long? {
        val timeout = Prefs.pingTimeout
        return when (Prefs.pingType) {
            "proxy" -> {
                val ms = try {
                    top.netgozar.app.vpn.XrayEngine.probe(
                        top.netgozar.app.vpn.XrayConfig.buildProbe(s),
                        Prefs.pingUrl.ifBlank { "https://www.gstatic.com/generate_204" }
                    )
                } catch (_: Exception) { -1L }
                if (ms > 0) ms else null
            }
            "icmp" -> try {
                val t0 = System.nanoTime()
                val addr = InetAddress.getByName(s.address)
                if (addr.isReachable(timeout)) (System.nanoTime() - t0) / 1_000_000 else null
            } catch (_: Exception) { null }
            else -> try {
                val t0 = System.nanoTime()
                Socket().use { it.connect(InetSocketAddress(s.address, s.port), timeout) }
                (System.nanoTime() - t0) / 1_000_000
            } catch (_: Exception) { null }
        }
    }

    /* ---------------- IP و سایت‌های تحریمی ---------------- */

    /** IP فعلی (بدون تونل) و IP خروجی تونل را می‌گیرد */
    /**
     * خواندن هر دو آدرس IP.
     *
     * نکتهٔ مهم: وقتی تونل وصل است، هر درخواستی از خود برنامه هم از تونل می‌رود؛
     * پس نمی‌توان «IP فعلی» را دوباره خواند، وگرنه همان IP تونل نشان داده می‌شد.
     * IP فعلی از آخرین خواندنِ قبل از اتصال (beforeTunnel) می‌آید و IP تونل
     * از خواندن همین حالا.
     */
    fun refreshIp() {
        if (flow.value.ipLoading) return
        upd { it.copy(ipLoading = true) }
        scope.launch {
            try {
                val running = top.netgozar.app.vpn.VpnState.flow.value.running &&
                    !top.netgozar.app.vpn.VpnState.flow.value.dnsOnly
                if (running) {
                    val tunnel = try { IpInfo.fetchFast() } catch (_: Exception) { null }
                    val outside = IpInfo.beforeTunnel ?: flow.value.ipNow
                    upd {
                        it.copy(
                            ipNow = outside,
                            ipTunnel = tunnel ?: it.ipTunnel
                        )
                    }
                } else {
                    val now = try { IpInfo.fetchFast() } catch (_: Exception) { null }
                    if (now != null) IpInfo.beforeTunnel = now
                    upd { it.copy(ipNow = now ?: it.ipNow, ipTunnel = null) }
                    if (now == null) {
                        toast(if (Lang.isEn()) "Could not read your IP" else "آدرس IP خوانده نشد")
                    }
                }
            } catch (t: Throwable) {
                LogBook.warn("ip refresh failed: ${t.message}")
            } finally {
                upd { it.copy(ipLoading = false) }
            }
        }
    }

    /** فقط IP خروجی تونل را تازه می‌کند (برای بروزرسانی خودکار دوره‌ای) */
    fun refreshTunnelIp() {
        val st = top.netgozar.app.vpn.VpnState.flow.value
        if (!st.running || st.dnsOnly) return
        scope.launch {
            val tunnel = try { IpInfo.fetchFast() } catch (_: Exception) { null }
            if (tunnel != null) {
                IpInfo.lastTunnel = tunnel
                upd { it.copy(ipTunnel = tunnel) }
            }
        }
    }

    /** بعد از هر تغییر وضعیت تونل صدا زده می‌شود تا IP تازه خوانده شود */
    fun onTunnelChanged(running: Boolean) {
        if (running) {
            // IP خروجی بلافاصله خوانده می‌شود و اگر مسیر تونل هنوز بالا
            // نیامده باشد، هر ۱٫۲ ثانیه دوباره تلاش می‌شود تا کشور و پرچم
            // چند لحظه بعد از اتصال نمایش داده شوند.
            scope.launch {
                val outside = IpInfo.beforeTunnel
                // IP فعلی هرگز با IP تونل جایگزین نمی‌شود
                if (outside != null) upd { it.copy(ipNow = outside) }
                repeat(10) { attempt ->
                    if (attempt > 0) kotlinx.coroutines.delay(1200)
                    val cur = top.netgozar.app.vpn.VpnState.flow.value
                    if (!cur.running || cur.dnsOnly) return@launch
                    val tunnel = try { IpInfo.fetchFast() } catch (_: Exception) { null }
                    if (tunnel != null) {
                        IpInfo.lastTunnel = tunnel
                        upd { it.copy(ipTunnel = tunnel, ipNow = outside ?: it.ipNow) }
                        return@launch
                    }
                }
                // تونل وصل است ولی آدرس خروجی خوانده نشد؛ پیام روشن بده
                val cur = top.netgozar.app.vpn.VpnState.flow.value
                if (cur.running && !cur.dnsOnly) {
                    LogBook.warn("tunnel ip: exit address not readable")
                }
            }
        } else {
            IpInfo.lastTunnel = null
            upd { it.copy(ipTunnel = null) }
        }
    }

    /** فهرست پایه + هر چه سایت داده + دستی‌های کاربر */
    fun loadSanctionSites() {
        scope.launch {
            var siteList = emptyList<SanctionSites.Site>()
            try {
                val (res, obj) = Api.callRoute("app-config.php", "GET", null, 12000)
                val arr = if (res.error.isEmpty() && obj != null) obj.optJSONArray("sanctionSites") else null
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        // سایت ممکن است رشته («example.com») یا شیء ({name, domain}) بدهد
                        val raw = arr.opt(i)
                        val o = raw as? org.json.JSONObject
                        val d = if (o != null) o.optString("domain", o.optString("url", ""))
                                else raw?.toString().orEmpty()
                        var clean = d.trim().removePrefix("https://").removePrefix("http://")
                            .substringBefore('/').removePrefix("www.")
                        // سایت ممکن است با پیشوند قاعده بدهد: domain:openai.com / full:x.com
                        clean = clean.removePrefix("domain:").removePrefix("full:")
                            .removePrefix("regexp:").trim()
                        if (clean.isEmpty() || !clean.contains('.')) continue
                        siteList = siteList + SanctionSites.Site(
                            nameFa = o?.optString("name", "")?.ifBlank { clean } ?: clean,
                            nameEn = o?.optString("nameEn", "")?.ifBlank { o.optString("name", clean) } ?: clean,
                            domain = clean,
                            cat = o?.optString("cat", "work") ?: "work"
                        )
                    }
                }
            } catch (_: Exception) { }
            val merged = (siteList + SanctionSites.all(Prefs.sanctionCustomList()))
                .distinctBy { it.domain }
            // برای مسیریابی هم نگه داشته می‌شوند تا بعد از اتصال اعمال شوند
            if (siteList.isNotEmpty()) {
                Prefs.sanctionSiteDomains = siteList.joinToString("\n") { it.domain }
            }
            upd { it.copy(sanctionSiteList = merged) }
        }
    }

    /** بررسی دسترسی به چند دامنه به‌صورت هم‌زمان */
    fun checkSanction(domains: List<String>) {
        if (flow.value.sanctionChecking || domains.isEmpty()) return
        upd { it.copy(sanctionChecking = true) }
        scope.launch {
            val map = HashMap<String, Boolean>()
            // همهٔ دامنه‌ها بررسی می‌شوند، ۸ تا هم‌زمان تا شبکه اشباع نشود
            domains.chunked(8).forEach { chunk ->
                val threads = chunk.map { d ->
                    Thread {
                        val ok = try { IpInfo.reachable(d, 7000) } catch (_: Exception) { false }
                        synchronized(map) { map[d] = ok }
                    }.apply { isDaemon = true; start() }
                }
                threads.forEach { try { it.join(9000) } catch (_: Exception) { } }
                // نتیجه‌های جزئی همان‌طور که می‌آیند نشان داده می‌شوند
                synchronized(map) {
                    val soFar = HashMap(map)
                    upd { it.copy(sanctionStatus = soFar) }
                }
            }
            upd { it.copy(sanctionChecking = false) }
            val okCount = map.count { it.value }
            toast(
                if (Lang.isEn()) "$okCount of ${map.size} sites answered"
                else "$okCount از ${map.size} سایت پاسخ داد"
            )
        }
    }

    /* ---------------- اعلان‌ها ---------------- */

    private fun visibleNotices(list: List<Notice>, licensed: Boolean): List<Notice> {
        val now = System.currentTimeMillis()
        val ids = listOf(Prefs.machineId, Prefs.serial, Prefs.installId).filter { it.isNotBlank() }
        return list.filter { it.visible(now, licensed, ids) }
            .sortedWith(compareByDescending<Notice> { if (it.pinned) 1 else 0 }.thenByDescending { it.createdAt })
    }

    private fun recountUnread() {
        val read = Prefs.readIds()
        val unread = flow.value.notices.count { read.indexOf(it.id) < 0 }
        upd { it.copy(unread = unread) }
    }

    fun refreshNotices(manual: Boolean = false) {
        scope.launch {
            try {
                val arr = Api.notices()
                if (arr == null) {
                    if (manual) toast(if (Lang.isEn()) "Could not refresh notices" else "دریافت اعلان‌ها ناموفق بود")
                    upd { it.copy(noticesError = Lang.isEn().let { en -> if (en) "Could not reach the server" else "ارتباط با سرور برقرار نشد" }) }
                    return@launch
                }
                Prefs.saveNoticeCache(arr)
                val parsed = mutableListOf<Notice>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { Notice.fromJson(it)?.let { n -> parsed.add(n) } }
                }
                Prefs.notesAt = System.currentTimeMillis()
                val prevIds = flow.value.notices.map { it.id }.toSet()
                val vis = visibleNotices(parsed, Prefs.hasSerial)
                val fresh = vis.filter { !prevIds.contains(it.id) && !Prefs.readIds().contains(it.id) }
                upd { it.copy(notices = vis, noticesError = "", noticesAt = System.currentTimeMillis()) }
                recountUnread()
                if (fresh.isNotEmpty() && prevIds.isNotEmpty() && Prefs.notifyNew) notifyNew(fresh.size, fresh.first())
                if (manual) toast(if (Lang.isEn()) "Notices updated" else "اعلان‌ها به‌روز شد")
            } catch (e: Exception) {
                Log.w("NG", e.message.orEmpty())
                upd { it.copy(noticesError = e.message.orEmpty()) }
                if (manual) toast(e.message ?: "خطا")
            }
        }
    }

    fun markRead(id: Int) {
        Prefs.markRead(id)
        recountUnread()
    }

    fun markAllRead() {
        Prefs.markAllRead(flow.value.notices.map { it.id })
        recountUnread()
    }

    /** اعلان اندرویدی برای اعلان‌های تازهٔ سایت */
    private fun notifyNew(count: Int, first: Notice) {
        val ctx = appCtx ?: return
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return
            val channel = "ng_notices"
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                if (nm.getNotificationChannel(channel) == null) {
                    nm.createNotificationChannel(
                        android.app.NotificationChannel(
                            channel,
                            if (Lang.isEn()) "Site notices" else "اعلان‌های سایت",
                            android.app.NotificationManager.IMPORTANCE_DEFAULT
                        )
                    )
                }
            }
            val intent = android.content.Intent(ctx, top.netgozar.app.MainActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pi = android.app.PendingIntent.getActivity(
                ctx, 2, intent,
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
            )
            val en = Lang.isEn()
            val n = androidx.core.app.NotificationCompat.Builder(ctx, channel)
                .setSmallIcon(top.netgozar.app.R.drawable.ic_notification)
                .setContentTitle(
                    if (en) "NetGozar — $count new notice" + (if (count > 1) "s" else "")
                    else "NetGozar — $count اعلان جدید"
                )
                .setContentText(first.title(en))
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            nm.notify(2300, n)
        } catch (_: Throwable) { }
    }

    /* ---------------- عیب‌یابی ---------------- */

    /** سلامت سرویس‌های سایت: پیکربندی، سریال و اشتراک را جدا بررسی می‌کند */
    fun checkSite() {
        scope.launch {
            val cfg = Net.call(Api.route("app-config.php"), "GET", null, 12000)
            val ser = Net.call(Api.route("serial.php?action=ping"), "GET", null, 12000)
            val cfgOk = cfg.error.isEmpty() && cfg.status in 200..299
            val serOk = ser.error.isEmpty() && ser.status in 200..299 &&
                try { org.json.JSONObject(ser.body).optBoolean("ok", false) } catch (_: Exception) { false }
            val msg = when {
                cfgOk && serOk && Lang.isEn() -> "Site is OK: config and serial service both answer"
                cfgOk && serOk -> "ارتباط با سایت سالم است: پیکربندی و سرویس سریال جواب دادند"
                !cfgOk && !serOk && Lang.isEn() -> "Site unreachable: ${cfg.error.ifBlank { "HTTP ${cfg.status}" }}"
                !cfgOk && !serOk -> "سایت در دسترس نیست: ${cfg.error.ifBlank { "HTTP ${cfg.status}" }}"
                !serOk && Lang.isEn() -> "Serial service error: HTTP ${ser.status} ${ser.body.take(80)}"
                !serOk -> "سرویس سریال خطا داد: HTTP ${ser.status} ${ser.body.take(80)}"
                Lang.isEn() -> "Config service error: HTTP ${cfg.status}"
                else -> "سرویس پیکربندی خطا داد: HTTP ${cfg.status}"
            }
            toast(msg)
            LogBook.add("site", msg)
        }
    }

    /**
     * کپی در کلیپ‌بورد با پاک شدن خودکار.
     *
     * لینک اشتراک و سریال کلید دسترسی کاربرند؛ اگر در کلیپ‌بورد بمانند،
     * هر برنامه‌ای می‌تواند آن‌ها را بخواند. بعد از ۹۰ ثانیه، اگر همان
     * مقدار هنوز در کلیپ‌بورد باشد پاک می‌شود.
     */
    fun copyText(ctx: Context, text: String, message: String = "") {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager ?: return
        cm.setPrimaryClip(android.content.ClipData.newPlainText("netgozar", text))
        toast(message.ifBlank { if (Lang.isEn()) "Copied" else "کپی شد" })
        scope.launch {
            kotlinx.coroutines.delay(90_000)
            try {
                val cur = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()
                if (cur == text) {
                    if (android.os.Build.VERSION.SDK_INT >= 28) {
                        cm.clearPrimaryClip()
                    } else {
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("", ""))
                    }
                }
            } catch (_: Throwable) { }
        }
    }

    fun copyDeviceId(ctx: Context) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager ?: return
        cm.setPrimaryClip(android.content.ClipData.newPlainText("device", Prefs.machineId))
        toast(if (Lang.isEn()) "Copied" else "کپی شد")
    }

    suspend fun withIo(block: suspend () -> Unit) = withContext(Dispatchers.IO) { block() }
}
