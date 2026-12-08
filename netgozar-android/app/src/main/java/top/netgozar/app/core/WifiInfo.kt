package top.netgozar.app.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import android.net.wifi.WifiInfo as AndroidWifiInfo

/**
 * خواندن وضعیت وای‌فای: شبکهٔ متصل، همهٔ شبکه‌های اطراف، باند، فرکانس،
 * کانال، پهنای کانال، امنیت و شلوغی کانال‌ها.
 *
 * هر فیلدی که روی این گوشی یا این نسخهٔ اندروید در دسترس نباشد خالی
 * می‌ماند و برنامه خطا نمی‌دهد.
 */
object WifiInfo {

    data class Net(
        val ssid: String,
        val bssid: String,
        val frequency: Int,
        val channel: Int,
        val band: String,
        val widthMhz: Int,
        val rssi: Int,
        val linkMbps: Int,
        val maxMbps: Int,
        val security: String,
        val standard: String,
        val ip: String,
        val ipv6: String,
        val gateway: String,
        val dns: List<String>,
        val hidden: Boolean
    )

    data class Ap(
        val ssid: String,
        val bssid: String,
        val frequency: Int,
        val channel: Int,
        val band: String,
        val widthMhz: Int,
        val rssi: Int,
        val security: String,
        val standard: String,
        val isCurrent: Boolean
    ) {
        /** قدرت ۰ تا ۱۰۰ برای میله و رنگ */
        val strength: Int get() = ((rssi + 100) * 100 / 60).coerceIn(0, 100)
    }

    data class Snap(
        val enabled: Boolean,
        val connected: Boolean,
        val current: Net?,
        val aps: List<Ap>,
        val scanAllowed: Boolean,
        val scanError: String
    )

    /** مجوز لازم برای دیدن فهرست شبکه‌ها */
    fun hasPermission(ctx: Context): Boolean {
        val nearby = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, "android.permission.NEARBY_WIFI_DEVICES") ==
            PackageManager.PERMISSION_GRANTED
        // روی اندروید ۱۲ و پایین‌تر، اسکن وای‌فای به مجوز مکان نیاز دارد.
        val location = Build.VERSION.SDK_INT >= 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return nearby && location
    }

    /** مجوزهایی که صفحهٔ وای‌فای باید درخواست کند */
    fun permissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= 33) {
            arrayOf(
                "android.permission.NEARBY_WIFI_DEVICES",
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    private fun manager(ctx: Context): WifiManager? =
        try { ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager } catch (_: Throwable) { null }

    /** یک اسکن تازه می‌خواهد؛ اندروید ممکن است درخواست‌های پشت‌سرهم را محدود کند */
    fun startScan(ctx: Context): Boolean =
        try { manager(ctx)?.startScan() == true } catch (_: Throwable) { false }

    fun read(ctx: Context): Snap {
        val wm = manager(ctx)
            ?: return Snap(false, false, null, emptyList(), false, "وای‌فای در دسترس نیست")
        val enabled = safe { wm.isWifiEnabled } ?: false
        val allowed = hasPermission(ctx)
        val info = if (allowed) safe { wm.connectionInfo } else null

        var error = ""
        var raw: List<ScanResult> = emptyList()
        if (!allowed) {
            error = "برای دیدن شبکه‌های اطراف، اجازهٔ وای‌فای لازم است"
        } else {
            try {
                raw = wm.scanResults
            } catch (_: Throwable) {
                error = "فهرست شبکه‌ها خوانده نشد"
            }
        }

        // پهنای کانال و امنیت شبکهٔ متصل از روی نتیجهٔ اسکن همان BSSID
        val current = info?.let { i ->
            val bssid = safe { i.bssid }.orEmpty()
            val match = raw.firstOrNull { it.BSSID.equals(bssid, true) }
            currentOf(ctx, i, match)
        }
        val curBssid = current?.bssid.orEmpty()
        val aps = raw.mapNotNull { r ->
            try { apOf(r, r.BSSID.equals(curBssid, true)) } catch (_: Throwable) { null }
        }.sortedByDescending { it.rssi }

        return Snap(
            enabled = enabled,
            connected = current != null && current.ssid.isNotBlank(),
            current = current,
            aps = aps,
            scanAllowed = allowed,
            scanError = error
        )
    }

    /* ---------------- ساخت مدل‌ها ---------------- */

    private fun currentOf(ctx: Context, info: AndroidWifiInfo?, scan: ScanResult?): Net? {
        val ssid = safe { info?.ssid }?.replace("\"", "").orEmpty()
        val bssid = safe { info?.bssid }.orEmpty()
        if (ssid.isBlank() && bssid.isBlank()) return null
        val freq = safeInt { info?.frequency } ?: 0
        val cm = safe { ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }
        var ip = ""
        var ipv6 = ""
        var gateway = ""
        var dns: List<String> = emptyList()
        try {
            val active = cm?.activeNetwork
            val caps = if (active != null) cm?.getNetworkCapabilities(active) else null
            if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                val lp = cm?.getLinkProperties(active)
                if (lp != null) {
                    ip = lp.linkAddresses.firstOrNull { it.address is java.net.Inet4Address }
                        ?.address?.hostAddress.orEmpty()
                    ipv6 = lp.linkAddresses.firstOrNull { it.address is java.net.Inet6Address }
                        ?.address?.hostAddress?.substringBefore('%').orEmpty()
                    gateway = lp.routes.firstOrNull { it.isDefaultRoute }?.gateway?.hostAddress.orEmpty()
                    dns = lp.dnsServers.mapNotNull { it.hostAddress?.substringBefore('%') }
                }
            }
        } catch (_: Throwable) { }

        return Net(
            ssid = ssid,
            bssid = bssid,
            frequency = freq,
            channel = channelOf(freq),
            band = bandOf(freq),
            widthMhz = if (scan != null) widthOf(scan) else 0,
            rssi = safeInt { info?.rssi } ?: 0,
            linkMbps = safeInt { info?.linkSpeed } ?: 0,
            maxMbps = if (Build.VERSION.SDK_INT >= 30) (safeInt { info?.maxSupportedRxLinkSpeedMbps } ?: 0) else 0,
            security = if (scan != null) securityOf(scan) else "",
            standard = if (scan != null) standardOf(scan) else "",
            ip = ip,
            ipv6 = ipv6,
            gateway = gateway,
            dns = dns,
            hidden = ssid.isBlank()
        )
    }

    private fun apOf(r: ScanResult, current: Boolean): Ap {
        val freq = safeInt { r.frequency } ?: 0
        return Ap(
            ssid = safe { r.SSID }.orEmpty(),
            bssid = safe { r.BSSID }.orEmpty(),
            frequency = freq,
            channel = channelOf(freq),
            band = bandOf(freq),
            widthMhz = widthOf(r),
            rssi = safeInt { r.level } ?: -127,
            security = securityOf(r),
            standard = standardOf(r),
            isCurrent = current
        )
    }

    /* ---------------- تبدیل‌ها ---------------- */

    fun bandOf(freq: Int): String = when {
        freq <= 0 -> "—"
        freq < 3000 -> "2.4 GHz"
        freq < 5925 -> "5 GHz"
        else -> "6 GHz"
    }

    fun channelOf(freq: Int): Int = when {
        freq in 2412..2472 -> (freq - 2407) / 5
        freq == 2484 -> 14
        freq in 5000..5925 -> (freq - 5000) / 5
        freq in 5925..7125 -> (freq - 5950) / 5
        else -> 0
    }

    private fun widthOf(r: ScanResult): Int {
        val w = safeInt { r.channelWidth } ?: return 0
        return when (w) {
            ScanResult.CHANNEL_WIDTH_20MHZ -> 20
            ScanResult.CHANNEL_WIDTH_40MHZ -> 40
            ScanResult.CHANNEL_WIDTH_80MHZ -> 80
            ScanResult.CHANNEL_WIDTH_160MHZ -> 160
            ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
            else -> 0
        }
    }

    fun securityOf(r: ScanResult): String {
        val c = safe { r.capabilities }.orEmpty().uppercase()
        return when {
            c.contains("SAE") || c.contains("WPA3") -> "WPA3"
            c.contains("EAP") -> "WPA2-Enterprise"
            c.contains("WPA2") -> "WPA2"
            c.contains("WPA") -> "WPA"
            c.contains("WEP") -> "WEP"
            else -> "باز"
        }
    }

    private fun standardOf(r: ScanResult): String {
        if (Build.VERSION.SDK_INT < 30) return ""
        val s = safeInt { r.wifiStandard } ?: return ""
        return when (s) {
            ScanResult.WIFI_STANDARD_LEGACY -> "Wi-Fi 1/2"
            ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4"
            ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5"
            ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6"
            ScanResult.WIFI_STANDARD_11AD -> "WiGig"
            else -> if (s >= 8) "Wi-Fi 7" else ""
        }
    }

    /* ---------------- شلوغی کانال ---------------- */

    data class ChannelLoad(val channel: Int, val count: Int, val score: Int)

    /**
     * برای هر کانال تعداد شبکه‌هایی که واقعاً روی همان کانال هستند و
     * روی کانال‌های هم‌پوشان (۲٫۴ گیگاهرتز) شمرده می‌شود.
     */
    fun channelLoad(aps: List<Ap>, band: String): List<ChannelLoad> {
        val channels = if (band == "2.4 GHz") (1..13).toList() else (36..165 step 4).toList()
        val list = aps.filter { it.band == band && it.channel > 0 }
        return channels.map { ch ->
            var score = 0
            var count = 0
            for (a in list) {
                val overlap = if (band == "2.4 GHz") {
                    // کانال‌های ۲٫۴ هر ۵ کانال هم‌پوشانی کامل دارند
                    val d = kotlin.math.abs(a.channel - ch)
                    when {
                        d == 0 -> 3
                        d <= 2 -> 2
                        d <= 4 -> 1
                        else -> 0
                    }
                } else if (a.channel == ch) 3 else 0
                if (overlap > 0) {
                    // شبکهٔ قوی‌تر شلوغی بیشتری ایجاد می‌کند
                    val weight = ((a.rssi + 100).coerceIn(0, 60) / 20) + 1
                    score += overlap * weight
                    if (overlap == 3) count++
                }
            }
            ChannelLoad(ch, count, score)
        }
    }

    /** خلوت‌ترین کانال استاندارد (۱، ۶ یا ۱۱) */
    fun bestChannel(aps: List<Ap>): Int {
        val load = channelLoad(aps, "2.4 GHz")
        val standard = listOf(1, 6, 11)
        val best = standard.minByOrNull { ch -> load.firstOrNull { it.channel == ch }?.score ?: 0 }
        return best ?: 1
    }

    private inline fun <T> safe(block: () -> T): T? = try { block() } catch (_: Throwable) { null }
    private inline fun safeInt(block: () -> Int?): Int? = try { block() } catch (_: Throwable) { null }
}
