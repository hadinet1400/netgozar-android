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
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import top.netgozar.app.MainActivity
import top.netgozar.app.R
import top.netgozar.app.core.LogBook
import top.netgozar.app.core.Prefs
import top.netgozar.app.widget.NgWidgetProvider
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress

/**
 * حالت «بدون سرور»: فقط پرس‌وجوهای DNS از تونل عبور می‌کنند و به یک DNS
 * تحریم‌شکن (شکن، رادار، الکترو، بگذر…) فرستاده می‌شوند. با این کار سایت‌هایی
 * که فقط از راه DNS مسدود شده‌اند بدون خرید سرور باز می‌شوند.
 *
 * این سرویس هیچ ترافیک دیگری را عبور نمی‌دهد؛ سرعت و مصرف اینترنت کاربر
 * تغییر نمی‌کند و فقط پاسخ DNS جایگزین می‌شود.
 */
class DnsOnlyService : VpnService() {

    companion object {
        const val ACTION_START = "top.netgozar.app.action.DNS_START"
        const val ACTION_STOP = "top.netgozar.app.action.DNS_STOP"
        private const val TAG = "NG-DNS"
        private const val CHANNEL = "ng_dns"
        private const val NOTIF_ID = 2102

        /** DNSهای تحریم‌شکن؛ به ترتیب امتحان می‌شوند */
        val UPSTREAMS = listOf(
            "178.22.122.100",   // شکن
            "185.51.200.2",     // شکن ۲
            "10.202.10.10",     // رادار
            "78.157.42.100",    // الکترو
            "185.55.226.26",    // بگذر
            "94.103.125.157",   // شِلتر
            "10.202.10.202"     // ۴۰۳
        )

        fun start(ctx: Context) {
            val i = Intent(ctx, DnsOnlyService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context) {
            try { ctx.startService(Intent(ctx, DnsOnlyService::class.java).setAction(ACTION_STOP)) } catch (_: Exception) { }
        }

        @Volatile private var live: DnsOnlyService? = null

        fun protectDatagram(sock: DatagramSocket): Boolean {
            val svc = live ?: return false
            return try { svc.protect(sock) } catch (_: Throwable) { false }
        }
    }

    @Volatile private var active = false
    private var tun: ParcelFileDescriptor? = null
    private var worker: Thread? = null
    private var lastRefresh = 0L

    override fun onCreate() {
        super.onCreate()
        live = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                // اگر حالت بدون سرور روشن نیست، فقط سرویس بسته می‌شود و
                // وضعیت تونل دست نمی‌خورد (قبلاً وضعیت تونل را پاک می‌کرد).
                if (active) shutdown()
                else {
                    try { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) } catch (_: Exception) { }
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_START -> {
                if (!active) {
                    startForegroundSafe(getString(R.string.dns_only_running))
                    startLoop()
                }
                return START_STICKY
            }
            else -> {
                if (!active) {
                    // سیستم سرویس را برگرداند؛ اگر کاربر قبلاً روشن کرده بود ادامه می‌دهد
                    if (Prefs.dnsOnlyMode) {
                        startForegroundSafe(getString(R.string.dns_only_running))
                        startLoop()
                        return START_STICKY
                    }
                    stopSelf()
                }
                return START_STICKY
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
        val ch = NotificationChannel(CHANNEL, getString(R.string.dns_only_channel), NotificationManager.IMPORTANCE_LOW)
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
            this, 2,
            Intent(this, DnsOnlyService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val disconnect = if (Prefs.language == "en") "Turn off" else "خاموش کردن"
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

    private fun startLoop() {
        active = true
        Prefs.dnsOnlyMode = true
        VpnState.setDnsRunning()
        NgWidgetProvider.refresh(this)
        worker = Thread({
            var pfd: ParcelFileDescriptor? = null
            try {
                val b = Builder()
                    .setSession("NetGozar DNS")
                    .setMtu(1500)
                    .addAddress("10.111.0.2", 32)
                    .addDnsServer("10.111.0.1")
                    .addRoute("10.111.0.1", 32)
                    .allowFamily(android.system.OsConstants.AF_INET)
                if (Build.VERSION.SDK_INT >= 29) {
                    try { b.setMetered(false) } catch (_: Exception) { }
                }
                // ساخت تونل با چند تلاش؛ اگر تونل قبلی هنوز بسته نشده
                // باشد اندروید null برمی‌گرداند و حالت بدون سرور روشن نمی‌شد.
                var established: ParcelFileDescriptor? = null
                repeat(8) { i ->
                    if (!active) return@Thread
                    established = try { b.establish() } catch (_: Throwable) { null }
                    if (established == null && i < 7) SystemClock.sleep(350)
                }
                pfd = established ?: throw IllegalStateException("اجازهٔ ساخت تونل DNS داده نشد")
                tun = pfd
                val input = FileInputStream(pfd.fileDescriptor)
                val output = FileOutputStream(pfd.fileDescriptor)
                val buf = ByteArray(4096)
                LogBook.info("DNS-only started")
                while (active) {
                    val n = try { input.read(buf) } catch (_: Throwable) { -1 }
                    if (n <= 0) {
                        if (!active) break
                        SystemClock.sleep(20)
                        continue
                    }
                    try {
                        handlePacket(buf, n, output)
                    } catch (_: Throwable) { }
                    // هر ۳۰ ثانیه متن اعلان تازه می‌شود
                    val now = System.currentTimeMillis()
                    if (now - lastRefresh > 30_000) {
                        lastRefresh = now
                        notifyText(getString(R.string.dns_only_running))
                    }
                }
            } catch (t: Throwable) {
                if (active) {
                    Log.e(TAG, "dns-only failed", t)
                    LogBook.add("DNS", "dns-only failed: ${t.message}")
                    VpnState.setError(t.message ?: getString(R.string.dns_only_failed))
                    shutdown()
                }
            } finally {
                try { pfd?.close() } catch (_: Exception) { }
            }
        }, "ng-dns").apply { isDaemon = true; start() }
    }

    private fun notifyText(text: String) {
        try {
            getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, buildNotification(text))
        } catch (_: Throwable) { }
    }

    /* ---------------- پردازش بسته ---------------- */

    /** بستهٔ IPv4/UDP را می‌خواند، DNS را فوروارد می‌کند و پاسخ را برمی‌گرداند */
    private fun handlePacket(buf: ByteArray, len: Int, out: FileOutputStream) {
        if (len < 28) return
        val version = (buf[0].toInt() ushr 4) and 0xF
        if (version != 4) return
        val ihl = (buf[0].toInt() and 0xF) * 4
        if (ihl < 20 || len < ihl + 8) return
        val proto = buf[9].toInt() and 0xFF
        if (proto != 17) return
        val dstPort = ((buf[ihl + 2].toInt() and 0xFF) shl 8) or (buf[ihl + 3].toInt() and 0xFF)
        if (dstPort != 53) return
        val srcPort = ((buf[ihl].toInt() and 0xFF) shl 8) or (buf[ihl + 1].toInt() and 0xFF)
        val udpLen = ((buf[ihl + 4].toInt() and 0xFF) shl 8) or (buf[ihl + 5].toInt() and 0xFF)
        val dnsLen = udpLen - 8
        if (dnsLen <= 0 || ihl + 8 + dnsLen > len) return

        val query = ByteArray(dnsLen)
        System.arraycopy(buf, ihl + 8, query, 0, dnsLen)

        val srcIp = buf.copyOfRange(12, 16)   // مبدأ درخواست
        val dstIp = buf.copyOfRange(16, 20)   // DNS مجازی ما

        val answer = forward(query) ?: return

        // پاسخ: مبدأ و مقصد جابه‌جا می‌شوند
        val total = 20 + 8 + answer.size
        val pkt = ByteArray(total)
        pkt[0] = 0x45
        pkt[1] = 0
        pkt[2] = ((total shr 8) and 0xFF).toByte()
        pkt[3] = (total and 0xFF).toByte()
        pkt[4] = buf[4]; pkt[5] = buf[5]
        pkt[6] = 0x40; pkt[7] = 0
        pkt[8] = 64
        pkt[9] = 17
        // مبدأ = DNS مجازی، مقصد = دستگاه
        System.arraycopy(dstIp, 0, pkt, 12, 4)
        System.arraycopy(srcIp, 0, pkt, 16, 4)
        // UDP
        pkt[20] = (53 shr 8).toByte(); pkt[21] = (53 and 0xFF).toByte()
        pkt[22] = ((srcPort shr 8) and 0xFF).toByte(); pkt[23] = (srcPort and 0xFF).toByte()
        pkt[24] = ((8 + answer.size) shr 8).toByte(); pkt[25] = ((8 + answer.size) and 0xFF).toByte()
        pkt[26] = 0; pkt[27] = 0
        System.arraycopy(answer, 0, pkt, 28, answer.size)

        // چک‌سام UDP با شبه‌هدر
        val udpSum = checksumUdp(pkt, 12, 16, 20, 8 + answer.size)
        pkt[26] = ((udpSum shr 8) and 0xFF).toByte()
        pkt[27] = (udpSum and 0xFF).toByte()
        // چک‌سام IP
        val ipSum = checksumIp(pkt, 0, 20)
        pkt[10] = ((ipSum shr 8) and 0xFF).toByte()
        pkt[11] = (ipSum and 0xFF).toByte()

        try { out.write(pkt) } catch (_: Throwable) { }
    }

    /** پرس‌وجو را به اولین DNS تحریم‌شکنی که جواب داد می‌فرستد */
    private fun forward(query: ByteArray): ByteArray? {
        val custom = Prefs.dnsOnlyServer.trim()
        val list = buildList {
            if (custom.isNotEmpty()) add(custom)
            val primary = Prefs.dnsPrimary.trim()
            if (primary.isNotEmpty() && !primary.startsWith("10.111.")) add(primary)
            addAll(UPSTREAMS)
        }.distinct()

        for (server in list) {
            var sock: DatagramSocket? = null
            try {
                sock = DatagramSocket()
                protect(sock)
                sock.soTimeout = 2500
                val addr = InetAddress.getByName(server)
                sock.send(DatagramPacket(query, query.size, InetSocketAddress(addr, 53)))
                val resp = ByteArray(4096)
                val p = DatagramPacket(resp, resp.size)
                sock.receive(p)
                if (p.length > 0) return resp.copyOfRange(0, p.length)
            } catch (_: Throwable) {
                // DNS بعدی امتحان می‌شود
            } finally {
                try { sock?.close() } catch (_: Throwable) { }
            }
        }
        return null
    }

    /* ---------------- چک‌سام ---------------- */

    private fun checksumIp(p: ByteArray, off: Int, len: Int): Int {
        var sum = 0
        var i = off
        while (i < off + len) {
            sum += ((p[i].toInt() and 0xFF) shl 8) or (p[i + 1].toInt() and 0xFF)
            i += 2
        }
        while (sum shr 16 != 0) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.inv() and 0xFFFF
    }

    private fun checksumUdp(p: ByteArray, srcOff: Int, dstOff: Int, udpOff: Int, udpLen: Int): Int {
        var sum = 0
        // شبه‌هدر: src, dst, zero+proto, udpLen
        var i = srcOff
        while (i < srcOff + 8) {
            sum += ((p[i].toInt() and 0xFF) shl 8) or (p[i + 1].toInt() and 0xFF)
            i += 2
        }
        sum += 17
        sum += udpLen
        i = udpOff
        val end = udpOff + udpLen
        while (i < end - 1) {
            sum += ((p[i].toInt() and 0xFF) shl 8) or (p[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < end) sum += (p[i].toInt() and 0xFF) shl 8
        while (sum shr 16 != 0) sum = (sum and 0xFFFF) + (sum shr 16)
        val c = sum.inv() and 0xFFFF
        return if (c == 0) 0xFFFF else c
    }

    /* ---------------- توقف ---------------- */

    private fun shutdown() {
        active = false
        Prefs.dnsOnlyMode = false
        try { worker?.interrupt() } catch (_: Exception) { }
        try { tun?.close() } catch (_: Exception) { }
        tun = null
        // فقط وضعیت همین حالت پاک می‌شود
        if (VpnState.flow.value.dnsOnly) VpnState.setStopped()
        NgWidgetProvider.refresh(this)
        try { getSystemService(NotificationManager::class.java)?.cancel(NOTIF_ID) } catch (_: Throwable) { }
        try { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) } catch (_: Exception) { }
        stopSelf()
    }

    override fun onRevoke() {
        shutdown()
        super.onRevoke()
    }

    override fun onDestroy() {
        if (live === this) live = null
        val wasActive = active
        active = false
        try { tun?.close() } catch (_: Exception) { }
        if (wasActive && VpnState.flow.value.dnsOnly) VpnState.setStopped()
        super.onDestroy()
    }
}
