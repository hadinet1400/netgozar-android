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
import kotlinx.coroutines.runBlocking
import top.netgozar.app.MainActivity
import top.netgozar.app.R
import top.netgozar.app.core.Api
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
        private const val REPORT_MS = 120_000L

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
    private var lastSentUp = 0L
    private var lastSentDown = 0L
    private var lastReportAt = 0L
    @Volatile private var lastSpeedUp = 0L
    @Volatile private var lastSpeedDown = 0L
    // عدد پایهٔ شمارندهٔ سیستم در لحظهٔ اتصال
    @Volatile private var baseRx = -1L
    @Volatile private var baseTx = -1L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                shutdown()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                serverId = intent.getStringExtra(EXTRA_ID) ?: Prefs.selectedId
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
        val disconnect = if (Prefs.language == "en") "Disconnect" else "قطع اتصال"
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("NetGozar")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, disconnect, stop)
            .build()
    }

    private fun notifyText(text: String) {
        try {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            nm.notify(NOTIF_ID, buildNotification(text))
        } catch (_: Throwable) { }
    }

    /* ---------------- اتصال ---------------- */

    private fun connect(id: String) {
        val server: Server? = Prefs.servers().firstOrNull { it.id == id } ?: Prefs.selected()
        if (server == null) {
            fail(getString(R.string.no_servers))
            return
        }
        if (!XrayEngine.available()) {
            fail(getString(R.string.core_missing))
            return
        }
        VpnState.setConnecting(server.id, server.name)
        // پایهٔ شمارنده در همین لحظه گرفته می‌شود تا آمار از صفر شروع شود
        baseRx = -1L
        baseTx = -1L
        try {
            baseRx = android.net.TrafficStats.getTotalRxBytes()
            baseTx = android.net.TrafficStats.getTotalTxBytes()
        } catch (_: Throwable) { }
        active = true
        worker = Thread({
            try {
                val builder = Builder()
                    .setSession("NetGozar")
                    .setMtu(1500)
                    .addAddress("10.10.0.2", 32)
                    .addRoute("0.0.0.0", 0)
                    .addAddress("fd00::2", 128)
                    .addRoute("::", 0)
                    .setBlocking(false)
                // DNS گوشی فقط وقتی تغییر می‌کند که کاربر نخواسته باشد «بدون تغییر» بماند
                if (Prefs.dnsMode != "off") {
                    DnsCatalog.tcpDns().forEach { ip ->
                        try { builder.addDnsServer(ip) } catch (_: Exception) { }
                    }
                }
                // انتخاب برنامه‌ها: اگر کاربر چند برنامه را انتخاب کرده باشد،
                // فقط همان‌ها از تونل عبور می‌کنند؛ وگرنه همه به‌جز خود برنامه.
                // خود برنامه هم از تونل عبور می‌کند تا «IP تونل» همان IP خروجی سرور باشد.
                // سوکت‌های خود هسته با protect خارج می‌مانند و حلقه ایجاد نمی‌شود.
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
                // قبل از بالا آمدن تونل، IP واقعی خوانده می‌شود تا با IP تونل مقایسه شود
                try {
                    // fetchFast موازی است؛ قبلاً این خواندن تا ۲۵ ثانیه طول
                    // می‌کشید و اتصال کند به نظر می‌رسید.
                    top.netgozar.app.core.IpInfo.fetchFast(2500)?.let {
                        top.netgozar.app.core.IpInfo.beforeTunnel = it
                    }
                } catch (_: Throwable) { }
                val p = builder.establish() ?: throw IllegalStateException("اجازهٔ ساخت تونل داده نشد")
                if (!active) { try { p.close() } catch (_: Exception) { }; throw Cancelled() }
                tun = p

                XrayEngine.install { fd -> protect(fd) }
                val dns = DnsCatalog.tcpDns().firstOrNull() ?: "1.1.1.1"

                // تلاش اول با تنظیمات کامل کاربر
                var err = try {
                    XrayEngine.start(XrayConfig.build(server, p.fd), "$dns:53")
                } catch (t: Throwable) {
                    t.message ?: "کانفیگ ساخته نشد"
                }

                // اگر تنظیمات کامل رد شد، با کانفیگ ساده و مطمئن دوباره تلاش می‌شود
                if (err != null) {
                    Log.w(TAG, "full config failed: $err - retrying with the simple config")
                    LogBook.add("VPN", "simple retry: $err")
                    err = try {
                        XrayEngine.start(XrayConfig.buildSimple(server, p.fd), "$dns:53")
                    } catch (t: Throwable) {
                        t.message ?: "کانفیگ ساخته نشد"
                    }
                    if (err == null && !tunnelWorks()) {
                        err = "no traffic"
                    }
                    if (err == null) {
                        onConnected()
                        LogBook.add("VPN", "connected with the simple config")
                        loop()
                        return@Thread
                    }
                }

                // هسته بالا آمده ولی ممکن است ترافیک رد نشود (سرور خاموش،
                // پورت بسته یا تنظیمات ناسازگار). «وصل» فقط وقتی اعلام می‌شود
                // که یک درخواست واقعی از تونل رد شده باشد؛ وگرنه یک بار با
                // کانفیگ ساده دوباره تلاش و بعد خطای روشن به کاربر داده می‌شود.
                if (err == null && !tunnelWorks()) {
                    Log.w(TAG, "no traffic through the tunnel - retrying with the simple config")
                    LogBook.add("VPN", "no traffic after start - simple retry")
                    try { XrayEngine.stop() } catch (_: Exception) { }
                    err = try {
                        XrayEngine.start(XrayConfig.buildSimple(server, p.fd), "$dns:53")
                    } catch (t: Throwable) {
                        t.message ?: "کانفیگ ساخته نشد"
                    }
                    if (err == null && !tunnelWorks()) {
                        err = "no traffic"
                    }
                }
                if (err != null) throw IllegalStateException(err)

                onConnected()
                LogBook.add("VPN", "connected to ${server.name} (${server.address}:${server.port})")
                loop()
            } catch (t: Throwable) {
                if (active) {
                    Log.e(TAG, "connect failed", t)
                    fail(t.message ?: "اتصال برقرار نشد")
                }
            }
        }, "ng-tunnel").apply { isDaemon = true; start() }
    }

    /**
     * بررسی واقعی تونل: یک درخواست کوچک باید از مسیر تونل رد شود.
     * خواندن IP و دو آدرس generate_204 امتحان می‌شوند تا اگر یکی از
     * سرویس‌ها فیلتر بود، اتصال سالم اشتباه «خراب» گزارش نشود.
     */
    private fun tunnelWorks(): Boolean {
        // «بدون تغییر DNS» یعنی کاربر خودش DNS را مدیریت می‌کند؛ در این حالت
        // نمی‌شود با نام دامنه بررسی کرد و اتصال سالم نباید رد شود.
        if (Prefs.dnsMode == "off") return true
        repeat(3) { attempt ->
            if (attempt > 0) {
                try { Thread.sleep(1200) } catch (_: InterruptedException) { }
            }
            if (!active) return false
            try {
                val ip = top.netgozar.app.core.IpInfo.fetchFast(3500)
                if (ip != null && ip.ip.isNotBlank()) return true
            } catch (_: Throwable) { }
            for (u in listOf(
                "https://www.gstatic.com/generate_204",
                "https://cp.cloudflare.com/generate_204"
            )) {
                val r = try {
                    top.netgozar.app.core.Net.call(u, "GET", null, 3500, "NetGozar/3.2")
                } catch (_: Throwable) { null }
                if (r != null && r.error.isEmpty() && r.status in 200..299) return true
            }
        }
        return false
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
        return if (downSpeed > 0 || upSpeed > 0) {
            if (en) "↓ ${speedText(downSpeed)}   ↑ ${speedText(upSpeed)}"
            else "↓ ${speedText(downSpeed)}   ↑ ${speedText(upSpeed)}"
        } else {
            if (en) "Connected · ↓ ${bytes(down)}  ↑ ${bytes(up)}"
            else "متصل · ↓ ${bytes(down)}  ↑ ${bytes(up)}"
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
                // سرعت فقط وقتی معنا دارد که شمارنده‌ها جلو رفته باشند
                lastSpeedUp = ((up - prevUp).coerceAtLeast(0) / dt).toLong()
                lastSpeedDown = ((down - prevDown).coerceAtLeast(0) / dt).toLong()
                prevUp = up; prevDown = down; prevAt = now

                VpnState.traffic(up, down)
                VpnState.speeds(lastSpeedUp, lastSpeedDown)

                // اعلان هر ۵ ثانیه حداکثر تازه می‌شود؛ فشار کمتر روی سیستم
                if (now - lastNotify >= 5000) {
                    lastNotify = now
                    if (Prefs.notifySpeed) notifyText(liveText(up, down))
                    else if (++ticks % 6 == 0) notifyText(getString(R.string.vpn_running))
                }

                if (now - lastReportAt >= REPORT_MS) reportUsage(up, down)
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

            // نگهبان: اگر هسته بی‌صدا از کار افتاده باشد، دوباره وصل می‌شود
            val now = System.currentTimeMillis()
            if (now - lastWatchdog >= 30_000) {
                lastWatchdog = now
                if (active) {
                    val alive = try { XrayEngine.running() } catch (_: Throwable) { true }
                    if (!alive) {
                        reconnect()
                        return
                    }
                }
            }
        }
    }

    private var zeroTicks = 0

    /**
     * آمار ترافیک.
     *
     * خواندن /sys/class/net/... روی اندروید معمولاً با SELinux رد می‌شود و همیشه
     * صفر برمی‌گردد؛ برای همین از TrafficStats خود اندروید استفاده می‌کنیم که
     * شمارندهٔ کل دستگاه است و همیشه خوانا. اختلافش با عدد شروع اتصال، همان
     * حجم رد و بدل‌شده از زمان وصل شدن است.
     */
    private fun traffic(): Pair<Long, Long> {
        // ۱) شمارندهٔ سیستم
        try {
            val rxTotal = android.net.TrafficStats.getTotalRxBytes()
            val txTotal = android.net.TrafficStats.getTotalTxBytes()
            if (rxTotal >= 0 && txTotal >= 0) {
                if (baseRx < 0 || rxTotal < baseRx) baseRx = rxTotal
                if (baseTx < 0 || txTotal < baseTx) baseTx = txTotal
                val rx = (rxTotal - baseRx).coerceAtLeast(0)
                val tx = (txTotal - baseTx).coerceAtLeast(0)
                if (rx > 0 || tx > 0) return tx to rx
            }
        } catch (_: Throwable) { }

        // ۲) اگر سیستم عدد نداد، آمار رابط تونل امتحان می‌شود
        var name = ifaceName ?: detectIface()?.also { ifaceName = it } ?: return 0L to 0L
        var rx = readStat(name, "rx_bytes")
        var tx = readStat(name, "tx_bytes")
        if (rx == 0L && tx == 0L) {
            if (++zeroTicks >= 4) {
                zeroTicks = 0
                ifaceName = null
                name = detectIface() ?: return 0L to 0L
                ifaceName = name
                rx = readStat(name, "rx_bytes")
                tx = readStat(name, "tx_bytes")
            }
        } else {
            zeroTicks = 0
        }
        return tx to rx
    }

    /**
     * نام رابط تونل. اول با آدرس، بعد با نام tun* در /sys/class/net،
     * و در آخر tun0. بعضی گوشی‌ها نام دیگری می‌گذارند و آمار همیشه صفر می‌ماند.
     */
    private fun detectIface(): String? {
        // ۱) رابطی که آدرس تونل را دارد
        try {
            val list = NetworkInterface.getNetworkInterfaces()
            if (list != null) {
                for (n in list) {
                    if (!n.isUp) continue
                    val has = n.interfaceAddresses.any {
                        it.address?.hostAddress?.contains("10.10.0.2") == true
                    }
                    if (has) return n.name
                }
            }
        } catch (_: Exception) { }

        // ۲) هر رابطی که نامش با tun شروع شود و آماری داشته باشد
        try {
            val dir = File("/sys/class/net")
            val names = dir.list()?.filter { it.startsWith("tun") || it.startsWith("ppp") } ?: emptyList()
            for (name in names) {
                if (readStat(name, "rx_bytes") > 0 || readStat(name, "tx_bytes") > 0) return name
            }
            names.firstOrNull()?.let { return it }
        } catch (_: Exception) { }

        return "tun0"
    }

    private fun readStat(name: String, file: String): Long = try {
        File("/sys/class/net/$name/statistics/$file").readText().trim().toLong()
    } catch (_: Exception) { 0L }

    /**
     * ثبت مصرف.
     *
     * قاعدهٔ اصلی: فقط وقتی از سروری که جزو اشتراک است استفاده می‌کنیم،
     * از حجم اشتراک کم می‌شود. اگر کاربر سرور خودش را اضافه کرده و از آن
     * استفاده می‌کند، فقط آمار محلی ثبت می‌شود و چیزی از اشتراک کم نمی‌شود.
     */
    private fun reportUsage(up: Long, down: Long) {
        lastReportAt = System.currentTimeMillis()
        val serial = Prefs.serial
        if (!Prefs.SERIAL_RE.matches(serial)) return
        if (up < lastSentUp || down < lastSentDown) { lastSentUp = 0; lastSentDown = 0 }
        val dUp = (up - lastSentUp).coerceAtLeast(0)
        val dDown = (down - lastSentDown).coerceAtLeast(0)
        if (dUp + dDown < 65_536) return

        val srv = Prefs.servers().firstOrNull { it.id == serverId }
        val fromSub = srv?.fromSub == true
        if (!fromSub) {
            // سرور خارج از اشتراک: فقط آمار، بدون کسر حجم
            Prefs.usageOtherBytes = Prefs.usageOtherBytes + dUp + dDown
            lastSentUp = up
            lastSentDown = down
            return
        }
        try {
            runBlocking {
                val r = kotlinx.coroutines.withTimeoutOrNull(15_000L) {
                    Api.reportUsage(serial, Prefs.machineId, dUp, dDown)
                }
                if (r != null) {
                    Prefs.usageSubBytes = Prefs.usageSubBytes + dUp + dDown
                    lastSentUp = up
                    lastSentDown = down
                }
            }
        } catch (_: Exception) { }
    }

    private fun fail(message: String) {
        LogBook.add("VPN", "failed: $message")
        VpnState.setError(friendly(message))
        val kill = Prefs.killSwitch
        if (!kill) {
            try { tun?.close() } catch (_: Exception) { }
            tun = null
        }
        XrayEngine.stop()
        active = false
        Prefs.vpnWasRunning = false
        notifyText(message)
        NgWidgetProvider.refresh(this)
        if (!kill) {
            stopForegroundCompat()
            stopSelf()
        }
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

    private fun shutdown() {
        active = false
        Prefs.vpnWasRunning = false
        try { XrayEngine.stop() } catch (_: Exception) { }
        try { tun?.close() } catch (_: Exception) { }
        tun = null
        try { worker?.interrupt() } catch (_: Exception) { }
        VpnState.setStopped()
        NgWidgetProvider.refresh(this)
        stopForegroundCompat()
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
        active = false
        try { XrayEngine.stop() } catch (_: Exception) { }
        try { tun?.close() } catch (_: Exception) { }
        VpnState.setStopped()
        NgWidgetProvider.refresh(this)
        super.onDestroy()
    }
}
