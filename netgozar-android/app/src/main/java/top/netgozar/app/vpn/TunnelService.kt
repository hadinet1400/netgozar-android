package top.netgozar.app.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import top.netgozar.app.MainActivity
import top.netgozar.app.R
import top.netgozar.app.core.DnsCatalog
import top.netgozar.app.core.LogBook
import top.netgozar.app.core.Prefs
import top.netgozar.app.core.Server
import top.netgozar.app.widget.NgWidgetProvider
import java.io.File
import java.net.NetworkInterface

/**
 * سرویس VPN: TUN را می‌سازد، فایل‌دیسکریپتور را به هستهٔ Xray می‌دهد و
 * اعلان دائمی وضعیت را نگه می‌دارد.
 */
class TunnelService : VpnService() {

    private class Cancelled : RuntimeException()

    companion object {
        const val ACTION_START = "top.netgozar.app.action.START"
        const val ACTION_STOP = "top.netgozar.app.action.STOP"
        const val EXTRA_ID = "server_id"
        private const val TAG = "NG-VPN"
        private const val CHANNEL = "ng_vpn"
        private const val NOTIF_ID = 2101

        /**
         * کانفیگی که برای هر سرور واقعاً ترافیک رد کرده است
         * (`full` / `simple` / `plain`). اتصال بعدی همان را اول امتحان
         * می‌کند تا لازم نباشد هر بار ۱۲ ثانیه با کانفیگ ناکارآمد منتظر بماند.
         */
        private val goodMode = java.util.concurrent.ConcurrentHashMap<String, String>()

        fun start(ctx: Context, serverId: String) {
            val i = Intent(ctx, TunnelService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_ID, serverId)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context) {
            val i = Intent(ctx, TunnelService::class.java).setAction(ACTION_STOP)
            try { ctx.startService(i) } catch (_: Exception) { }
        }

        /** نمونهٔ فعال سرویس؛ برای protect کردن سوکت‌های تست بیرون از تونل */
        @Volatile private var live: TunnelService? = null

        fun protectDatagram(sock: java.net.DatagramSocket): Boolean {
            val svc = live ?: return false
            return try { svc.protect(sock) } catch (_: Throwable) { false }
        }

        fun protectSocket(sock: java.net.Socket): Boolean {
            val svc = live ?: return false
            return try { svc.protect(sock) } catch (_: Throwable) { false }
        }
    }

    override fun onCreate() {
        super.onCreate()
        live = this
    }

    @Volatile private var active = false
    private var tun: ParcelFileDescriptor? = null
    private var worker: Thread? = null
    private var serverId: String = ""
    private var ifaceName: String? = null
    @Volatile private var lastSpeedUp = 0L
    @Volatile private var lastSpeedDown = 0L
    /** هسته در حال بسته/باز شدن است (بررسی پس‌زمینه)؛ نگهبان صبر می‌کند */
    @Volatile private var swapping = false

    /**
     * رشتهٔ بررسی پس‌زمینهٔ اتصال قبلی.
     *
     * این رشته می‌تواند هسته را ببندد و دوباره باز کند. اگر اتصال تازه پیش
     * از تمام‌شدن آن شروع شود، دو رشته هم‌زمان هسته را دست‌کاری می‌کنند و
     * پردازه بی‌پیام بسته می‌شود؛ «اتصال هوشمند» هم دقیقاً همین‌جا سرورها
     * را پشت سر هم امتحان می‌کند.
     */
    @Volatile private var verifyThread: Thread? = null

    /** شمارهٔ اتصال؛ رشتهٔ بررسی قدیمی با تغییر آن خودش را کنار می‌کشد */
    @Volatile private var connectSession = 0
    /** این اتصال در «حالت روت» است (بدون VpnService، با iptables) */
    @Volatile private var rootActive = false
    /** پاک‌سازی پس‌زمینهٔ قواعد؛ اتصال تازه پیش از نوشتن، منتظرش می‌ماند */
    @Volatile private var rootCleanup: Thread? = null
    /** شمارهٔ اتصال روت؛ پاک‌سازی اتصال قدیمی نباید قواعد تازه را ببرد */
    @Volatile private var rootSession = 0
    // عدد پایهٔ شمارندهٔ سیستم در لحظهٔ اتصال
    @Volatile private var baseRx = -1L
    @Volatile private var baseTx = -1L
    // عدد پایهٔ شمارندهٔ رابط تونل در لحظهٔ اتصال. اگر رابط تازه نباشد و
    // شمارنده‌اش از قبل عدد داشته باشد، نمایش از صفر شروع می‌شود؛ قبلاً
    // عدد انباشتهٔ رابط (مثلاً ۱۷ گیگ) نشان داده می‌شد.
    @Volatile private var ifaceBaseRx = -1L
    @Volatile private var ifaceBaseTx = -1L
    /** آیا شمارندهٔ واقعی در دسترس است؟ نگهبان نباید نبودِ آمار را «خرابی» ببیند */
    @Volatile private var countersOk = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                // اگر این سرویس اصلاً فعال نیست (مثلاً موقع رفتن به حالت
                // بدون سرور فقط برای اطمینان صدا زده شده)، وضعیت تونل
                // نباید دست بخورد؛ قبلاً همین کار وضعیت حالت DNS را پاک
                // می‌کرد و دکمه‌ها «کار نمی‌کنند» به نظر می‌رسیدند.
                if (active) shutdown()
                else {
                    stopForegroundCompat()
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val requested = intent.getStringExtra(EXTRA_ID) ?: Prefs.selectedId
                // شروع تکراری: اگر همین سرور در حال اتصال یا وصل است،
                // دوباره ساخته نمی‌شود. قبلاً هر بار زدن «وصل» (یا شروع
                // از ویجت/کاشی) یک تلاش دوم می‌ساخت و ساخت تونل دوم
                // شکست می‌خورد؛ همین باعث می‌شد «وصل نشد» بیاید.
                if (active && requested == serverId) {
                    notifyText(
                        if (Prefs.language == "en") "Connecting…" else "در حال اتصال…"
                    )
                    return START_STICKY
                }
                if (active) teardown()
                serverId = requested
                startForegroundSafe(getString(R.string.vpn_preparing))
                connect(serverId)
                return START_STICKY
            }
            else -> {
                if (active) return START_STICKY
                // سیستم سرویس را پس از کرش/کشته‌شدن برگردانده است؛ اگر کاربر
                // قبلاً وصل بوده، دوباره وصل می‌شود تا اتصال قطع نماند.
                if (Prefs.vpnWasRunning && Prefs.selected() != null) {
                    serverId = Prefs.selectedId
                    startForegroundSafe(getString(R.string.vpn_preparing))
                    connect(serverId)
                    return START_STICKY
                }
                stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    private fun startForegroundSafe(text: String) {
        try {
            createChannel()
            val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
            ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(text), type)
        } catch (t: Throwable) {
            Log.w(TAG, "foreground failed: ${t.message}")
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL) != null) return
        val ch = NotificationChannel(CHANNEL, getString(R.string.vpn_channel), NotificationManager.IMPORTANCE_LOW)
        ch.setShowBadge(false)
        ch.lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        nm.createNotificationChannel(ch)
    }

    private fun buildNotification(text: String): Notification {
        val en = Prefs.language == "en"
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, TunnelService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val action = if (en) "Disconnect" else "قطع اتصال"
        val title: String
        val body: String
        val st = VpnState.flow.value
        when {
            st.connecting -> {
                title = if (en) "Connecting…" else "در حال اتصال…"
                body = st.serverName.ifBlank { text }
            }
            st.running -> {
                // کشور و IP خروجی همان‌جا در اعلان دیده شود
                val t = top.netgozar.app.core.IpInfo.lastTunnel
                title = "NetGozar · " + (if (en) "Connected" else "وصل")
                body = buildString {
                    val place = if (t != null) {
                        listOf(t.flag, top.netgozar.app.core.IpInfo.countryLabel(t, !en))
                            .filter { it.isNotBlank() }.joinToString(" ")
                    } else st.serverName
                    if (place.isNotBlank()) append(place)
                    if (t != null && t.ip.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(t.ip)
                    }
                    if (isNotEmpty()) append("\n")
                    append(text)
                }
            }
            else -> {
                title = "NetGozar · " + (if (en) "Disconnected" else "قطع")
                body = text
            }
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setOngoing(st.running || st.connecting)
            .setAutoCancel(!(st.running || st.connecting))
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, action, stop)
            .build()
    }

    private fun notifyText(text: String) {
        try {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            nm.notify(NOTIF_ID, buildNotification(text))
        } catch (_: Throwable) { }
    }

    /* ---------------- اتصال ---------------- */

    /**
     * بستن کامل تونل و هستهٔ قبلی بدون دست زدن به وضعیت رابط کاربری.
     * لازم است تا ساخت تونل تازه با «آدرس در حال استفاده» رد نشود.
     */
    private fun teardown() {
        // این تابع از onStartCommand (رشتهٔ اصلی) صدا زده می‌شود؛ پس فقط
        // کارهای سریع این‌جا انجام می‌شود. بستن هستهٔ بومی و فاصلهٔ لازم
        // برای آزادشدن آدرس تونل، ابتدای رشتهٔ اتصال تازه انجام می‌شود.
        val old = worker
        active = false
        try { old?.interrupt() } catch (_: Exception) { }
        worker = null
        try { tun?.close() } catch (_: Exception) { }
        tun = null
        // به رشتهٔ قبلی فرصت خروج می‌دهیم تا دو حلقهٔ اتصال هم‌زمان
        // با هم نجنگند؛ حداکثر ۳۰۰ میلی‌ثانیه و به‌محض خروج زودتر تمام می‌شود.
        if (old != null && old !== Thread.currentThread()) {
            try { old.join(300) } catch (_: InterruptedException) { }
        }
    }

    /**
     * ساخت تونل با چند تلاش کوتاه. اندروید اگر تونل قبلی هنوز کامل بسته
     * نشده باشد null برمی‌گرداند؛ چند تلاش ۳۰۰ میلی‌ثانیه‌ای این حالت را
     * می‌پوشاند و اتصال را نجات می‌دهد.
     */
    private fun establishRetry(builder: Builder, attempts: Int = 6): ParcelFileDescriptor {
        var last: Throwable? = null
        repeat(attempts) { i ->
            if (!active) throw Cancelled()
            try {
                val p = builder.establish()
                if (p != null) return p
            } catch (t: Throwable) {
                last = t
            }
            if (i < attempts - 1) {
                try { XrayEngine.stop() } catch (_: Exception) { }
                try { Thread.sleep(300) } catch (_: InterruptedException) { }
            }
        }
        throw IllegalStateException(
            last?.message ?: "اجازهٔ ساخت تونل داده نشد"
        )
    }

    private fun connect(id: String) {
        // اتصال تازه: بررسی پس‌زمینهٔ اتصال قبلی دیگر حق دست‌زدن به هسته را ندارد
        connectSession += 1
        val server: Server? = Prefs.servers().firstOrNull { it.id == id } ?: Prefs.selected()
        if (server == null) {
            fail(getString(R.string.no_servers))
            return
        }
        VpnState.setConnecting(server.id, server.name)
        startForegroundSafe(if (Prefs.language == "en") "Connecting to ${server.name}…" else "در حال اتصال به ${server.name}…")
        // حالت روت مسیر جداگانه دارد: تونل مجازی ساخته نمی‌شود
        if (Prefs.rootMode) { connectRoot(server); return }
        // پایهٔ شمارنده در همین لحظه گرفته می‌شود تا آمار از صفر شروع شود
        resetCounters()
        active = true
        worker = Thread({
            try {
                // بررسی پس‌زمینهٔ اتصال قبلی باید تمام شود؛ اگر همان لحظه
                // هسته را ببندیم و باز کنیم، دو رشته هم‌زمان با کتابخانهٔ
                // بومی کار می‌کنند و برنامه بی‌پیام بسته می‌شود.
                val prevVerify = verifyThread
                if (prevVerify != null && prevVerify !== Thread.currentThread()) {
                    try { prevVerify.join(2_500) } catch (_: InterruptedException) { }
                }
                verifyThread = null
                swapping = false
                // بستن نمونهٔ قبلی و فاصلهٔ آزادشدن تونل — روی همین رشته،
                // نه روی رشتهٔ اصلی؛ وگرنه زدن «وصل» رابط را چند لحظه قفل می‌کرد.
                try { XrayEngine.stop() } catch (_: Exception) { }
                try { Thread.sleep(250) } catch (_: InterruptedException) { }
                if (!active) throw Cancelled()
                // بارگذاری کتابخانهٔ بومی همیشه در پس‌زمینه
                if (!XrayEngine.available()) {
                    throw IllegalStateException(getString(R.string.core_missing))
                }
                // MTU کمی کمتر از شبکهٔ فیزیکی: بستهٔ تونل یک سرآیند اضافه
                // دارد و ۱۵۰۰ در شبکهٔ موبایل باعث تکه‌تکه‌شدن و «وصل است
                // ولی کند/گیر می‌کند» می‌شود.
                val builder = Builder()
                    .setSession("NetGozar")
                    .setMtu(1400)
                    .addAddress("10.10.0.2", 32)
                    .addRoute("0.0.0.0", 0)
                    .setBlocking(false)
                // IPv6 فقط وقتی روشن است که کاربر بخواهد. اگر تونل IPv6
                // داشته باشد ولی شبکه/سرور آن را رد نکند، برنامه‌ها اول
                // IPv6 را امتحان می‌کنند و چند ثانیه و иногда برای همیشه
                // معطل می‌مانند؛ نتیجه «وصل است ولی کاری نمی‌کند».
                if (Prefs.ipv6) {
                    builder.addAddress("fd00::2", 128)
                    builder.addRoute("::", 0)
                }
                // DNS گوشی فقط وقتی تغییر می‌کند که کاربر نخواسته باشد «بدون تغییر» بماند.
                // یک DNS ضدتحریم داخلی هم به‌عنوان پشتیبان اضافه می‌شود:
                // اگر سرور، UDP را رد کند یا پورت ۵۳ را از خارج نبندد،
                // پرس‌وجوهای DNS از تونل بی‌جواب می‌مانند و نتیجه
                // «وصل است ولی هیچ سایتی باز نمی‌شود» است. این آدرس
                // مستقیم و از داخل ایران پاسخ می‌دهد.
                if (Prefs.dnsMode != "off") {
                    val dnsList = DnsCatalog.tcpDns().toMutableList()
                    if (dnsList.none { DnsCatalog.isDomestic(it) }) {
                        dnsList.add("178.22.122.100")
                    }
                    dnsList.distinct().forEach { ip ->
                        try { builder.addDnsServer(ip) } catch (_: Exception) { }
                    }
                }
                // انتخاب برنامه‌ها: اگر کاربر چند برنامه را انتخاب کرده باشد،
                // فقط همان‌ها از تونل عبور می‌کنند؛ وگرنه همه به‌جز خود برنامه.
                // ترافیک خود برنامه داخل تونل می‌ماند تا بررسی سلامت تونل
                // (tunnelWorks) و پینگ‌ها واقعی باشند و برنامه بتواند
                // خرابی تونل را بفهمد؛ اگر بیرون بماند، تست‌ها همیشه
                // «موفق» می‌شوند و اتصال خراب هرگز ترمیم نمی‌شود.
                val allowed = Prefs.allowedApps
                if (allowed.isNotEmpty()) {
                    val set = allowed + packageName
                    set.forEach { pkg ->
                        try { builder.addAllowedApplication(pkg) } catch (_: Exception) { }
                    }
                }
                if (Build.VERSION.SDK_INT >= 29) {
                    try { builder.setMetered(false) } catch (_: Exception) { }
                }
                // IP واقعی قبل از بالا آمدن تونل. معمولاً از قبل موجود است؛
                // فقط در غیر این صورت و با سقف کوتاه خوانده می‌شود تا اتصال
                // به‌خاطر این مرحله معطل نشود.
                if (top.netgozar.app.core.IpInfo.beforeTunnel == null) {
                    try {
                        top.netgozar.app.core.IpInfo.fetchFast(1500)?.let {
                            top.netgozar.app.core.IpInfo.beforeTunnel = it
                        }
                    } catch (_: Throwable) { }
                }
                if (!active) throw Cancelled()
                // هستهٔ قبلی در ابتدای همین رشته بسته شده است
                val p = establishRetry(builder)
                if (!active) { try { p.close() } catch (_: Exception) { }; throw Cancelled() }
                tun = p
                // شبکهٔ پایه را به سیستم واگذار می‌کنیم تا با عوض‌شدن
                // وای‌فای/دیتا، تونل قطع نشود (اندروید ۶ به بعد).
                try { setUnderlyingNetworks(null) } catch (_: Exception) { }

                XrayEngine.install { fd -> protect(fd) }
                val dns = DnsCatalog.tcpDns().firstOrNull() ?: "1.1.1.1"

                /**
                 * تلاش‌ها به ترتیب از دقیق‌ترین به ساده‌ترین:
                 *  full  → کانفیگ کامل با مسیریابی و DNS
                 *  simple→ همان خروجی معتبر، بدون مسیریابی/DNS
                 *  plain → سازندهٔ دستی بدون flow و mux (آخرین راه‌حل)
                 */
                fun startCore(mode: String): String? = try {
                    val json = when (mode) {
                        "simple" -> XrayConfig.buildSimple(server, p.fd, useCore = true)
                        "plain" -> XrayConfig.buildSimple(server, p.fd, useCore = false)
                        else -> XrayConfig.build(server, p.fd)
                    }
                    XrayEngine.start(json, "$dns:53")
                } catch (t: Throwable) {
                    t.message ?: "کانفیگ ساخته نشد"
                }

                if (!active) throw Cancelled()
                // اگر برای همین سرور قبلاً کانفیگ ساده جواب داده، از همان
                // شروع می‌شود؛ وگرنه هر بار ۱۲ ثانیه با کانفیگ ناکارآمد
                // منتظر می‌ماند و کاربر «وصل نمی‌شود» می‌بیند.
                val order = when (goodMode[server.id]) {
                    "simple" -> listOf("simple", "full", "plain")
                    "plain" -> listOf("plain", "simple", "full")
                    else -> listOf("full", "simple", "plain")
                }
                var usedMode = order.first()
                var err: String? = null
                for (mode in order) {
                    if (!active) throw Cancelled()
                    usedMode = mode
                    err = startCore(mode)
                    if (err == null) break
                    // خطای واقعی هسته در گزارش‌ها می‌ماند تا برای پشتیبانی
                    // قابل ارسال باشد؛ به کاربر پیام کوتاه نشان داده می‌شود.
                    Log.w(TAG, "$mode config failed: $err")
                    LogBook.warn("$mode config failed: $err")
                }
                if (err != null) {
                    LogBook.warn("all configs failed: $err")
                    throw IllegalStateException(err)
                }
                if (!active) throw Cancelled()

                // اتصال همین‌جا اعلام می‌شود تا کاربر منتظر نماند. بررسی
                // واقعی ترافیک در پس‌زمینه انجام می‌شود و هیچ‌وقت اتصال
                // سالم را رد نمی‌کند؛ فقط اگر داده رد نشود کانفیگ ساده
                // امتحان می‌شود (قبلاً همین بررسیِ کوتاه باعث می‌شد همهٔ
                // سرورها «وصل نشد» گزارش شوند).
                onConnected()
                LogBook.add("VPN", "connected to ${server.name}")
                verifyInBackground(server, p.fd, dns, usedMode)
                loop()
            } catch (_: Cancelled) {
                // کاربر در حین اتصال «قطع» را زد؛ پیام خطا لازم نیست
            } catch (t: Throwable) {
                if (active) {
                    Log.e(TAG, "connect failed", t)
                    fail(t.message ?: "اتصال برقرار نشد")
                }
            }
        }, "ng-tunnel").apply { isDaemon = true; start() }
    }

    /* ---------------- حالت روت (TPROXY) ---------------- */

    /**
     * اتصال در حالت روت.
     *
     * ترتیب کار مهم است: اول هسته با ورودی tproxy بالا می‌آید، بعد قواعد
     * iptables نوشته می‌شوند. اگر قواعد پیش از آماده‌شدن پورت نوشته
     * شوند، ترافیک گوشی جای جواب‌گرفتن قطع می‌شود.
     */
    private fun connectRoot(server: Server) {
        connectSession += 1
        resetCounters()
        val session = rootSession + 1
        rootSession = session
        active = true
        rootActive = true
        worker = Thread({
            try {
                try { XrayEngine.stop() } catch (_: Exception) { }
                try { Thread.sleep(200) } catch (_: InterruptedException) { }
                if (!active) throw Cancelled()
                if (!XrayEngine.available()) throw IllegalStateException(getString(R.string.core_missing))
                // روت، ip و iptables — پیام دقیق برای کاربر
                RootNat.diagnose(Prefs.language != "en")?.let { throw IllegalStateException(it) }
                // پاک‌سازی پس‌زمینهٔ اتصال قبلی نباید قواعد تازه را پاک کند
                try { rootCleanup?.join(9_000) } catch (_: InterruptedException) { }
                // قواعد مانده از اجرای قبلی پاک می‌شوند
                RootNat.clear()
                if (!active) throw Cancelled()
                // protect لازم نیست: ترافیک خود برنامه با uid مستثنی است
                XrayEngine.install { false }
                val dns = DnsCatalog.tcpDns().firstOrNull() ?: "1.1.1.1"
                var err = try {
                    XrayEngine.start(XrayConfig.buildRoot(server, RootNat.PORT), "$dns:53")
                } catch (t: Throwable) {
                    t.message ?: "کانفیگ ساخته نشد"
                }
                if (err == null) {
                    err = RootNat.apply()
                    if (err != null) { try { XrayEngine.stop() } catch (_: Exception) { } }
                }
                if (err != null) throw IllegalStateException(err)
                Prefs.rootActive = true
                if (!active) throw Cancelled()
                onConnected()
                LogBook.add("VPN", "root mode connected to ${server.name}")
                rootLoop()
            } catch (_: Cancelled) {
                cleanupRoot(session)
            } catch (t: Throwable) {
                if (active && rootActive) {
                    Log.e(TAG, "root connect failed", t)
                    fail(t.message ?: "اتصال برقرار نشد")
                } else {
                    cleanupRoot(session)
                }
            }
        }, "ng-root").apply { isDaemon = true; start() }
    }

    /** حلقهٔ حالت روت: آمار، اعلان و نگهبان */
    private fun rootLoop() {
        var prevUp = 0L
        var prevDown = 0L
        var prevAt = System.currentTimeMillis()
        var lastNotify = 0L
        var lastWatch = System.currentTimeMillis()
        var lastRules = System.currentTimeMillis()
        while (active) {
            try {
                Thread.sleep(2000)
            } catch (_: InterruptedException) {
                if (!active) break
            }
            if (!active) break
            try {
                val (up, down) = traffic()
                val now = System.currentTimeMillis()
                val dt = ((now - prevAt).coerceAtLeast(1)) / 1000.0
                lastSpeedUp = ((up - prevUp).coerceAtLeast(0) / dt).toLong()
                lastSpeedDown = ((down - prevDown).coerceAtLeast(0) / dt).toLong()
                prevUp = up; prevDown = down; prevAt = now
                VpnState.traffic(up, down)
                VpnState.speeds(lastSpeedUp, lastSpeedDown)
                if (now - lastNotify >= 5000) {
                    lastNotify = now
                    if (Prefs.notifySpeed) notifyText(liveText(up, down))
                    else notifyText(getString(R.string.vpn_running))
                }
            } catch (t: Throwable) {
                Log.w(TAG, "root loop: ${t.message}")
            }

            val now = System.currentTimeMillis()
            // هستهٔ خاموش در حالت روت یعنی ترافیک بدون مسیر؛ فوری ترمیم
            if (now - lastWatch >= 10_000) {
                lastWatch = now
                if (XrayEngine.running() == false) {
                    LogBook.warn("root: core is down - reconnecting")
                    reconnectRoot()
                    return
                }
            }
            // بعضی ROMها زنجیر را پس از تغییر شبکه پاک می‌کنند
            if (now - lastRules >= 30_000) {
                lastRules = now
                if (!RootNat.applied()) {
                    LogBook.warn("root: rules were removed - applying again")
                    RootNat.apply()
                }
            }
        }
    }

    private fun reconnectRoot() {
        if (!active) return
        LogBook.warn("root connection lost; reconnecting")
        RootNat.clear()
        try { XrayEngine.stop() } catch (_: Exception) { }
        VpnState.setConnecting(serverId, VpnState.flow.value.serverName)
        notifyText(getString(R.string.vpn_preparing))
        NgWidgetProvider.refresh(this)
        connect(serverId.ifBlank { Prefs.selectedId })
    }

    /**
     * پاک‌کردن قواعد — مسدودکننده؛ فقط روی رشتهٔ کارگر.
     * اگر اتصال تازه‌تری شروع شده باشد (شمارهٔ session عوض شده)، دست نمی‌زند.
     */
    private fun cleanupRoot(session: Int = rootSession) {
        if (session != rootSession) return
        try { RootNat.clear() } catch (_: Throwable) { }
        Prefs.rootActive = false
        rootActive = false
    }

    /** پاک‌کردن در پس‌زمینه (برای onDestroy/shutdown که روی رشتهٔ اصلی‌اند) */
    private fun cleanupRootAsync() {
        if (!rootActive && !Prefs.rootActive) return
        Prefs.rootActive = false
        rootActive = false
        val session = rootSession
        val t = Thread({
            // اتصال تازه در همین فاصله شروع شده؟ قواعدش پاک نمی‌شود
            if (session == rootSession) {
                try { RootNat.clear() } catch (_: Throwable) { }
            }
        }, "ng-root-clear")
        t.isDaemon = true
        rootCleanup = t
        t.start()
    }

    /**
     * بررسی واقعی تونل: یک درخواست کوچک باید از مسیر تونل رد شود.
     *
     * همهٔ مسیرها هم‌زمان امتحان می‌شوند و اولین پاسخ کافی است؛ قبلاً
     * بررسی یکی‌یکی تا ۲۵ ثانیه طول می‌کشید و «اتصال» کند به نظر می‌رسید.
     */
    private fun tunnelWorks(timeoutMs: Long = 3_200L): Boolean {
        if (!active) return false
        // «بدون تغییر DNS» یعنی کاربر خودش DNS را مدیریت می‌کند؛ در این حالت
        // نمی‌شود با نام دامنه بررسی کرد و اتصال سالم نباید رد شود.
        if (Prefs.dnsMode == "off") return true

        val done = java.util.concurrent.atomic.AtomicBoolean(false)
        val pool = java.util.concurrent.Executors.newFixedThreadPool(4) { r ->
            Thread(r, "ng-check").apply { isDaemon = true }
        }
        val urls = listOf(
            // بدون DNS: اگر DNS تونل خراب باشد، این آدرس باز هم جواب
            // می‌دهد و «وصل بودن واقعی» را ثابت می‌کند.
            "https://1.1.1.1/cdn-cgi/trace",
            "https://www.gstatic.com/generate_204",
            "https://cp.cloudflare.com/generate_204",
            "https://connectivitycheck.gstatic.com/generate_204"
        )
        try {
            urls.forEach { u ->
                pool.execute {
                    if (done.get()) return@execute
                    val r = try {
                        top.netgozar.app.core.Net.call(u, "GET", null, 2500, "NetGozar/3.3")
                    } catch (_: Throwable) { null }
                    if (r != null && r.error.isEmpty() && r.status in 200..299) done.set(true)
                }
            }
            pool.execute {
                if (done.get()) return@execute
                val ip = try { top.netgozar.app.core.IpInfo.fetchFast(2500) } catch (_: Throwable) { null }
                if (ip != null && ip.ip.isNotBlank()) done.set(true)
            }
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline && !done.get() && active) {
                try { Thread.sleep(120) } catch (_: InterruptedException) { return done.get() }
            }
        } finally {
            pool.shutdownNow()
        }
        if (!active) return false
        return done.get()
    }

    /**
     * بررسی پس‌زمینهٔ تونل.
     *
     * «وصل» بلافاصله اعلام شده است؛ این‌جا فقط اگر تا ۱۲ ثانیه هیچ داده‌ای
     * از تونل رد نشود، یک بار کانفیگ ساده امتحان می‌شود. هیچ‌وقت اتصال را
     * قطع نمی‌کند تا سرور سالم به‌خاطر کندی شبکه «خراب» گزارش نشود.
     *
     * `usedMode` کانفیگی است که همین حالا اجرا شده؛ نتیجهٔ بررسی برای همان
     * سرور ذخیره می‌شود تا اتصال بعدی مستقیم با کانفیگ کارآمد شروع شود.
     */
    private fun verifyInBackground(server: Server, tunFd: Int, dns: String, usedMode: String) {
        val mySession = connectSession
        val t = Thread({
            // در طول این تابع هسته یک بار بسته و دوباره باز می‌شود؛ نگهبانِ
            // حلقه نباید در همین فاصله وضعیت «خاموش» ببیند و اتصال را از نو
            // بسازد (دو رشته هم‌زمان هسته را دست‌کاری می‌کردند).
            swapping = true
            // اگر اتصال تازه‌ای شروع شده باشد، این بررسی دیگر معتبر نیست
            // و نباید هسته را دست بزند.
            fun gone() = !active || connectSession != mySession
            try {
                if (gone()) return@Thread
                if (tunnelWorks(12_000)) {
                    goodMode[server.id] = usedMode
                    return@Thread
                }
                if (gone()) return@Thread
                Log.w(TAG, "no traffic with the $usedMode config - trying the simple config")
                LogBook.warn("no traffic in 12s - simple retry")
                try { XrayEngine.stop() } catch (_: Exception) { }
                if (gone()) return@Thread
                var err = try {
                    XrayEngine.start(XrayConfig.buildSimple(server, tunFd, useCore = true), "$dns:53")
                } catch (t: Throwable) {
                    t.message ?: "کانفیگ ساخته نشد"
                }
                var mode = "simple"
                if (err != null && !gone()) {
                    LogBook.warn("simple retry failed: $err")
                    err = try {
                        XrayEngine.start(XrayConfig.buildSimple(server, tunFd, useCore = false), "$dns:53")
                    } catch (t: Throwable) {
                        t.message ?: "کانفیگ ساخته نشد"
                    }
                    mode = "plain"
                }
                if (err != null) {
                    LogBook.warn("plain retry failed: $err")
                    return@Thread
                }
                if (tunnelWorks(12_000)) {
                    goodMode[server.id] = mode
                    LogBook.info("connected with the $mode config")
                } else {
                    LogBook.warn("tunnel is up but no traffic passed")
                }
            } catch (_: Throwable) {
            } finally {
                swapping = false
            }
        }, "ng-verify").apply { isDaemon = true; start() }
        verifyThread = t
    }

    /** پس از موفقیت اتصال: وضعیت، اعلان، ویجت و پرچم وصل‌بودن ذخیره می‌شوند */
    private fun onConnected() {
        Prefs.vpnWasRunning = true
        Prefs.dnsOnlyMode = false
        VpnState.setRunning()
        notifyText(getString(R.string.vpn_running))
        NgWidgetProvider.refresh(this)
    }

    /**
     * تلاش دوباره پس از قطع شدن هسته یا خطای موقت. تونل و هستهٔ قبلی
     * بسته می‌شوند و اتصال از نو ساخته می‌شود؛ حلقهٔ فعلی برمی‌گردد.
     */
    private fun reconnect() {
        if (!active) return
        LogBook.warn("connection lost; reconnecting")
        try { XrayEngine.stop() } catch (_: Exception) { }
        try { tun?.close() } catch (_: Exception) { }
        tun = null
        VpnState.setConnecting(serverId, VpnState.flow.value.serverName)
        notifyText(getString(R.string.vpn_preparing))
        NgWidgetProvider.refresh(this)
        val id = serverId.ifBlank { Prefs.selectedId }
        connect(id)
    }

    /** متن اعلان: سرعت لحظه‌ای دانلود و آپلود، و در حالت بی‌کاری مقدار کل */
    private fun liveText(up: Long, down: Long): String {
        val en = Prefs.language == "en"
        val upSpeed = lastSpeedUp
        val downSpeed = lastSpeedDown
        val ip = top.netgozar.app.core.IpInfo.lastTunnel?.ip.orEmpty()
        val tail = if (ip.isNotBlank()) " · $ip" else ""
        return if (downSpeed > 0 || upSpeed > 0) {
            "↓ ${speedText(downSpeed)}   ↑ ${speedText(upSpeed)}$tail"
        } else {
            if (en) "↓ ${bytes(down)}  ↑ ${bytes(up)}$tail"
            else "↓ ${bytes(down)}  ↑ ${bytes(up)}$tail"
        }
    }

    private fun bytes(v: Long): String = when {
        v >= 1L shl 30 -> String.format(java.util.Locale.US, "%.1f GB", v / 1073741824.0)
        v >= 1L shl 20 -> String.format(java.util.Locale.US, "%.1f MB", v / 1048576.0)
        v >= 1024 -> String.format(java.util.Locale.US, "%.0f KB", v / 1024.0)
        else -> "$v B"
    }

    private fun speedText(perSec: Long): String = when {
        perSec >= 1L shl 20 -> String.format(java.util.Locale.US, "%.1f MB/s", perSec / 1048576.0)
        perSec >= 1024 -> String.format(java.util.Locale.US, "%.0f KB/s", perSec / 1024.0)
        else -> "$perSec B/s"
    }

    private fun loop() {
        var ticks = 0
        var prevUp = 0L
        var prevDown = 0L
        var prevAt = System.currentTimeMillis()
        var lastNotify = 0L
        var lastWatchdog = System.currentTimeMillis()
        var failures = 0
        // آخرین لحظه‌ای که واقعاً داده‌ای رد شد و آخرین ترمیم خودکار
        var lastDataAt = System.currentTimeMillis()
        var lastHealAt = 0L
        while (active) {
            try {
                Thread.sleep(2000)
            } catch (_: InterruptedException) {
                if (!active) break
            }
            try {
                val (up, down) = traffic()
                val now = System.currentTimeMillis()
                val dt = ((now - prevAt).coerceAtLeast(1)) / 1000.0
                // مجموع قبلی باید پیش از به‌روزرسانی گرفته شود؛ قبلاً
                // مقایسه بعد از به‌روزرسانی انجام می‌شد و همیشه برابر بود،
                // پس «داده رد شد» هیچ‌وقت ثبت نمی‌شد و برنامه هر ۹۰ ثانیه
                // اتصال سالم را قطع و از نو وصل می‌کرد (حلقهٔ وصل/قطع).
                val prevTotal = prevUp + prevDown
                // سرعت فقط وقتی معنا دارد که شمارنده‌ها جلو رفته باشند
                lastSpeedUp = ((up - prevUp).coerceAtLeast(0) / dt).toLong()
                lastSpeedDown = ((down - prevDown).coerceAtLeast(0) / dt).toLong()
                prevUp = up; prevDown = down; prevAt = now

                // اگر شمارندهٔ واقعی در دسترس نبود، «نبودِ آمار» را نشانهٔ
                // خرابی تونل نگیر؛ وگرنه اتصال سالم هر دو دقیقه عوض می‌شد.
                if (countersOk) {
                    if (up + down > prevTotal) lastDataAt = now
                } else {
                    lastDataAt = now
                }

                VpnState.traffic(up, down)
                VpnState.speeds(lastSpeedUp, lastSpeedDown)

                // اعلان هر ۵ ثانیه حداکثر تازه می‌شود؛ فشار کمتر روی سیستم
                if (now - lastNotify >= 5000) {
                    lastNotify = now
                    if (Prefs.notifySpeed) notifyText(liveText(up, down))
                    else if (++ticks % 6 == 0) notifyText(getString(R.string.vpn_running))
                }

                failures = 0
            } catch (t: Throwable) {
                failures++
                Log.w(TAG, "loop error: ${t.message}")
                LogBook.add("VPN", "loop error: ${t.message}")
                if (failures >= 5 && active) {
                    reconnect()
                    return
                }
            }

            // ترمیم خودکار: «نبودِ ترافیک» به‌تنهایی یعنی خرابی نیست —
            // وقتی گوشی بیکار است هیچ داده‌ای رد نمی‌شود. قبلاً همین حالت
            // هر ۹۰ ثانیه اتصال سالم را قطع می‌کرد. حالا اول یک بررسی
            // واقعی از داخل تونل انجام می‌شود و فقط اگر جواب نداد، اتصال
            // از نو ساخته می‌شود (حداکثر هر ۳ دقیقه).
            val now2 = System.currentTimeMillis()
            if (active && now2 - lastDataAt > 120_000 && now2 - lastHealAt > 180_000) {
                lastHealAt = now2
                if (tunnelWorks(6_000)) {
                    // تونل سالم است؛ کاربر فقط کاری انجام نداده بود
                    lastDataAt = System.currentTimeMillis()
                } else if (active) {
                    LogBook.warn("tunnel did not answer for 2min - reconnecting")
                    notifyText(getString(R.string.vpn_preparing))
                    reconnect()
                    return
                }
            }

            // نگهبان: اگر هسته بی‌صدا از کار افتاده باشد، دوباره وصل می‌شود
            val now = System.currentTimeMillis()
            if (now - lastWatchdog >= 12_000) {
                lastWatchdog = now
                // اگر همین حالا بررسی پس‌زمینه هسته را بسته تا کانفیگ
                // دیگری را امتحان کند، «خاموش» دیدنِ گذرا طبیعی است.
                if (active && !swapping) {
                    // null یعنی «وضعیت معلوم نشد» (هسته دیر جواب داد)؛
                    // فقط خاموشی قطعی باعث اتصال دوباره می‌شود.
                    if (XrayEngine.running() == false) {
                        // اعلان فوراً از «وصل» به «اتصال دوباره» تغییر می‌کند
                        notifyText(getString(R.string.vpn_preparing))
                        reconnect()
                        return
                    }
                }
            }
        }
    }

    /**
     * صفر کردن شمارنده‌ها در آغاز هر اتصال.
     *
     * «از همان لحظه‌ای که وصل شد» یعنی هر عددی که پیش از این لحظه روی
     * رابط یا کل دستگاه بوده نباید در آمار بیاید. نام رابط هم پاک
     * می‌شود؛ قبلاً از اتصال قبلی می‌ماند و ممکن بود رابط قدیمی یا
     * رابط اینترنت موبایل (ppp0) خوانده شود و حجم انباشتهٔ چند روز
     * به‌عنوان «دانلود این اتصال» نشان داده شود.
     */
    private fun resetCounters() {
        baseRx = -1L
        baseTx = -1L
        ifaceName = null
        ifaceBaseRx = -1L
        ifaceBaseTx = -1L
        countersOk = false
        lastSpeedUp = 0L
        lastSpeedDown = 0L
        try {
            baseRx = android.net.TrafficStats.getTotalRxBytes()
            baseTx = android.net.TrafficStats.getTotalTxBytes()
        } catch (_: Throwable) { }
    }

    /**
     * آمار ترافیک همین اتصال.
     *
     * اول شمارندهٔ خود رابط تونل خوانده می‌شود که فقط دادهٔ رد‌شده از
     * تونل را می‌شمارد. اگر خوانا نبود، اختلاف شمارندهٔ کل دستگاه با
     * عدد لحظهٔ اتصال استفاده می‌شود؛ در هر دو حالت نمایش از صفر
     * شروع می‌شود و با قطع‌شدن، صفر می‌شود.
     */
    private fun traffic(): Pair<Long, Long> {
        ifaceTraffic()?.let { return it }

        try {
            val rxTotal = android.net.TrafficStats.getTotalRxBytes()
            val txTotal = android.net.TrafficStats.getTotalTxBytes()
            if (rxTotal >= 0 && txTotal >= 0) {
                if (baseRx < 0 || rxTotal < baseRx) baseRx = rxTotal
                if (baseTx < 0 || txTotal < baseTx) baseTx = txTotal
                val rx = (rxTotal - baseRx).coerceAtLeast(0)
                val tx = (txTotal - baseTx).coerceAtLeast(0)
                countersOk = true
                return tx to rx
            }
        } catch (_: Throwable) { }

        countersOk = false
        return 0L to 0L
    }

    /**
     * ترافیک واقعی رابط تونل (دانلود، آپلود).
     *
     * `TrafficStats.getRxBytes(iface)` از اندروید ۱۰ همین را می‌دهد و
     * معنایش دقیقاً «بایت دریافت‌شده از این رابط» یعنی دانلود است.
     * اگر خوانا نبود، از فایل‌های آمار کرنل استفاده می‌شود.
     */
    private fun ifaceTraffic(): Pair<Long, Long>? {
        val name = ifaceName ?: detectIface()?.also { ifaceName = it } ?: return null
        var rx = -1L
        var tx = -1L
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                rx = android.net.TrafficStats.getRxBytes(name)
                tx = android.net.TrafficStats.getTxBytes(name)
            } catch (_: Throwable) { }
        }
        if (rx < 0 || tx < 0) {
            rx = readStatOrNull(name, "rx_bytes") ?: -1L
            tx = readStatOrNull(name, "tx_bytes") ?: -1L
        }
        if (rx < 0 || tx < 0) return null
        // عدد پایه یک‌بار در اولین خواندن همین اتصال گرفته می‌شود؛ اگر
        // رابط تازه ساخته شده باشد صفر است و اگر نه، از همان‌جا می‌شماریم.
        if (ifaceBaseRx < 0 || ifaceBaseTx < 0 || rx < ifaceBaseRx || tx < ifaceBaseTx) {
            ifaceBaseRx = rx
            ifaceBaseTx = tx
        }
        countersOk = true
        return (tx - ifaceBaseTx).coerceAtLeast(0) to (rx - ifaceBaseRx).coerceAtLeast(0)
    }

    /**
     * نام رابط تونل.
     *
     * فقط رابطی قبول می‌شود که آدرس تونل (10.10.0.2) را داشته باشد.
     * قبلاً هر رابط tun/ppp با آمار قبول می‌شد؛ روی گوشی‌هایی که
     * اینترنت موبایلشان ppp0 است، عدد انباشتهٔ آن (۱۷ گیگ) به‌عنوان
     * دانلود این اتصال نشان داده می‌شد.
     */
    private fun detectIface(): String? {
        try {
            val list = NetworkInterface.getNetworkInterfaces() ?: return null
            for (n in list) {
                if (!n.isUp) continue
                val has = try {
                    n.interfaceAddresses.any { it.address?.hostAddress?.contains("10.10.0.2") == true }
                } catch (_: Throwable) {
                    false
                }
                if (has) return n.name
            }
        } catch (_: Throwable) { }
        return null
    }

    private fun readStatOrNull(name: String, file: String): Long? = try {
        File("/sys/class/net/$name/statistics/$file").readText().trim().toLong()
    } catch (_: Exception) { null }

    private fun fail(message: String) {
        LogBook.add("VPN", "failed: $message")
        val human = friendly(message)
        VpnState.setError(human)
        top.netgozar.app.core.IpInfo.lastTunnel = null
        val kill = Prefs.killSwitch
        // در حالت روت «کیل سوئیچ» یعنی قواعد بمانند تا ترافیک بیرون نرود
        if (rootActive || Prefs.rootActive) {
            if (!kill) cleanupRoot() else rootActive = false
        }
        if (!kill) {
            try { tun?.close() } catch (_: Exception) { }
            tun = null
        }
        stopCoreAsync()
        active = false
        Prefs.vpnWasRunning = false
        NgWidgetProvider.refresh(this)
        if (!kill) {
            // اعلان «قطع شد» با دلیل کوتاه می‌ماند و خودکار پاک می‌شود؛
            // قبلاً اعلان قدیمی «وصل» روی صفحه می‌ماند و کاربر فکر می‌کرد
            // هنوز متصل است.
            stopForegroundCompat()
            showEndedNotification(human)
            stopSelf()
        } else {
            notifyText(human)
        }
    }

    /** اعلان پایانی: «قطع شد» + دلیل، بدون اکشن قطع و بدون ماندن دائمی */
    private fun showEndedNotification(reason: String) {
        try {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val en = Prefs.language == "en"
            val open = PendingIntent.getActivity(
                this, 0,
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("NetGozar · " + (if (en) "Disconnected" else "قطع شد"))
                .setContentText(reason)
                .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setOngoing(false)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            nm.notify(NOTIF_ID, n)
        } catch (_: Throwable) { }
    }

    /**
     * خطاهای هستهٔ Xray فنی و انگلیسی‌اند؛ این‌جا به یک جملهٔ کوتاه فارسی
     * (یا انگلیسی، بسته به زبان برنامه) تبدیل می‌شوند. متن اصلی در لاگ می‌ماند.
     */
    private fun friendly(raw: String): String {
        val en = Prefs.language == "en"
        val m = raw.lowercase()
        return when {
            m.contains("already running") ->
                if (en) "The core was already running. Try again." else "هسته از قبل در حال اجرا بود؛ دوباره امتحان کن."
            m.contains("failed to parse") || m.contains("unknown") || m.contains("invalid") ->
                if (en) "The server settings are not valid for this core." else "تنظیمات این سرور برای این هسته معتبر نیست."
            m.contains("no such host") || m.contains("dns") || m.contains("resolve") ->
                if (en) "The server address could not be resolved." else "آدرس سرور پیدا نشد؛ DNS را عوض کن."
            m.contains("connection refused") || m.contains("connect") || m.contains("timeout") || m.contains("i/o timeout") ->
                if (en) "The server did not answer. Check the port or try another server." else "سرور جواب نداد؛ پورت را چک کن یا سرور دیگری را امتحان کن."
            m.contains("permission") || m.contains("denied") ->
                if (en) "Android blocked the tunnel. Allow VPN access and try again." else "اندروید اجازهٔ تونل را نداد؛ دسترسی VPN را تأیید کن."
            m == "no traffic" ->
                if (en) "The tunnel came up but no data passed. Test the server or try another one."
                else "تونل بالا آمد ولی داده‌ای رد نشد؛ سرور را تست کن یا سرور دیگری را امتحان کن."
            m.contains("tls") || m.contains("certificate") || m.contains("handshake") ->
                if (en) "Secure handshake failed. Check SNI and the security settings." else "دست‌دادن امن برقرار نشد؛ SNI و تنظیمات امنیتی را چک کن."
            m.contains("اجازهٔ ساخت تونل") -> raw
            raw.isBlank() ->
                if (en) "Could not connect." else "اتصال برقرار نشد."
            else -> raw
        }
    }

    /**
     * بستن هسته در پس‌زمینه.
     * `stopXray` یک فراخوانی بومی است و اگر هسته مشغول باشد چند لحظه
     * طول می‌کشد؛ روی رشتهٔ اصلی صدا زدنش رابط کاربری را قفل می‌کرد.
     */
    private fun stopCoreAsync() {
        Thread({ try { XrayEngine.stop() } catch (_: Exception) { } }, "ng-core-stop")
            .apply { isDaemon = true }
            .start()
    }

    private fun shutdown() {
        active = false
        Prefs.vpnWasRunning = false
        // آمار این اتصال با قطع‌شدن پاک می‌شود؛ اتصال بعدی از صفر می‌شمارد
        resetCounters()
        cleanupRootAsync()
        // فقط وضعیت همین سرویس پاک می‌شود، نه حالت بدون سرور
        val isDns = VpnState.flow.value.dnsOnly
        try { tun?.close() } catch (_: Exception) { }
        tun = null
        stopCoreAsync()
        try { worker?.interrupt() } catch (_: Exception) { }
        top.netgozar.app.core.IpInfo.lastTunnel = null
        if (!isDns) VpnState.setStopped()
        NgWidgetProvider.refresh(this)
        stopForegroundCompat()
        // اعلان قبلی هم صریحاً پاک می‌شود تا «وصل» روی صفحه نماند
        try { getSystemService(NotificationManager::class.java)?.cancel(NOTIF_ID) } catch (_: Throwable) { }
        stopSelf()
    }

    private fun stopForegroundCompat() {
        try { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) } catch (_: Exception) { }
    }

    override fun onRevoke() {
        shutdown()
        super.onRevoke()
    }

    override fun onDestroy() {
        if (live === this) live = null
        val wasActive = active
        active = false
        resetCounters()
        cleanupRootAsync()
        try { tun?.close() } catch (_: Exception) { }
        stopCoreAsync()
        top.netgozar.app.core.IpInfo.lastTunnel = null
        if (wasActive && !VpnState.flow.value.dnsOnly) VpnState.setStopped()
        NgWidgetProvider.refresh(this)
        try { getSystemService(NotificationManager::class.java)?.cancel(NOTIF_ID) } catch (_: Throwable) { }
        super.onDestroy()
    }
}
