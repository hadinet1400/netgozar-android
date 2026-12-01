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
import top.netgozar.app.core.Prefs
import top.netgozar.app.core.Server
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
    }

    @Volatile private var active = false
    private var tun: ParcelFileDescriptor? = null
    private var worker: Thread? = null
    private var serverId: String = ""
    private var ifaceName: String? = null
    private var lastSentUp = 0L
    private var lastSentDown = 0L
    private var lastReportAt = 0L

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
                try { builder.addDisallowedApplication(packageName) } catch (_: Exception) { }
                if (Build.VERSION.SDK_INT >= 29) {
                    try { builder.setMetered(false) } catch (_: Exception) { }
                }
                val p = builder.establish() ?: throw IllegalStateException("اجازهٔ ساخت تونل داده نشد")
                if (!active) { try { p.close() } catch (_: Exception) { }; throw Cancelled() }
                tun = p

                XrayEngine.install { fd -> protect(fd) }
                val json = XrayConfig.build(server, p.fd)
                val dns = DnsCatalog.tcpDns().firstOrNull() ?: "1.1.1.1"
                val err = XrayEngine.start(json, "$dns:53")
                if (err != null) throw IllegalStateException(err)

                VpnState.setRunning()
                notifyText(getString(R.string.vpn_running))
                loop()
            } catch (t: Throwable) {
                if (active) {
                    Log.e(TAG, "connect failed", t)
                    fail(t.message ?: "اتصال برقرار نشد")
                }
            }
        }, "ng-tunnel").apply { isDaemon = true; start() }
    }

    private fun loop() {
        var ticks = 0
        while (active) {
            Thread.sleep(2000)
            val (up, down) = traffic()
            VpnState.traffic(up, down)
            if (++ticks % 30 == 0) notifyText(getString(R.string.vpn_running))
            if (System.currentTimeMillis() - lastReportAt >= REPORT_MS) reportUsage(up, down)
        }
    }

    private fun traffic(): Pair<Long, Long> {
        val name = ifaceName ?: detectIface()?.also { ifaceName = it } ?: return 0L to 0L
        val rx = readStat(name, "rx_bytes")
        val tx = readStat(name, "tx_bytes")
        return tx to rx
    }

    private fun detectIface(): String? {
        return try {
            val list = NetworkInterface.getNetworkInterfaces() ?: return null
            for (n in list) {
                if (!n.isUp) continue
                val has = n.interfaceAddresses.any { it.address?.hostAddress?.contains("10.10.0.2") == true }
                if (has) return n.name
            }
            "tun0"
        } catch (_: Exception) {
            "tun0"
        }
    }

    private fun readStat(name: String, file: String): Long = try {
        File("/sys/class/net/$name/statistics/$file").readText().trim().toLong()
    } catch (_: Exception) { 0L }

    private fun reportUsage(up: Long, down: Long) {
        lastReportAt = System.currentTimeMillis()
        val serial = Prefs.serial
        if (!Prefs.SERIAL_RE.matches(serial)) return
        if (up < lastSentUp || down < lastSentDown) { lastSentUp = 0; lastSentDown = 0 }
        val dUp = (up - lastSentUp).coerceAtLeast(0)
        val dDown = (down - lastSentDown).coerceAtLeast(0)
        if (dUp + dDown < 65_536) return
        try {
            runBlocking {
                val r = Api.reportUsage(serial, Prefs.machineId, dUp, dDown)
                if (r != null) { lastSentUp = up; lastSentDown = down }
            }
        } catch (_: Exception) { }
    }

    private fun fail(message: String) {
        VpnState.setError(message)
        val kill = Prefs.killSwitch
        if (!kill) {
            try { tun?.close() } catch (_: Exception) { }
            tun = null
        }
        XrayEngine.stop()
        active = false
        notifyText(message)
        if (!kill) {
            stopForegroundCompat()
            stopSelf()
        }
    }

    private fun shutdown() {
        active = false
        try { XrayEngine.stop() } catch (_: Exception) { }
        try { tun?.close() } catch (_: Exception) { }
        tun = null
        try { worker?.interrupt() } catch (_: Exception) { }
        VpnState.setStopped()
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
        active = false
        try { XrayEngine.stop() } catch (_: Exception) { }
        try { tun?.close() } catch (_: Exception) { }
        VpnState.setStopped()
        super.onDestroy()
    }
}
