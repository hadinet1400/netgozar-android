package top.netgozar.app.core

import android.content.Context
import android.content.pm.PackageManager
import android.net.TrafficStats

/**
 * مصرف اینترنت هر برنامه از زمان شروع اندازه‌گیری.
 * TrafficStats.getUidRxBytes/TxBytes آمار کل عمر نصب را می‌دهد؛
 * برای همین عدد پایه در اولین اندازه‌گیری گرفته می‌شود و اختلاف نمایش داده می‌شود.
 */
object AppUsage {

    data class Row(val pkg: String, val label: String, val rx: Long, val tx: Long) {
        val total: Long get() = rx + tx
    }

    private val base = HashMap<Int, Pair<Long, Long>>()

    /** آمار تجمعی از شروع برنامه تا حالا، مرتب‌شده بر اساس مصرف */
    fun snapshot(limit: Int = 25): List<Row> {
        val ctx = AppState.context() ?: return emptyList()
        val pm = ctx.packageManager
        val pkgs = try {
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
        } catch (_: Exception) {
            return emptyList()
        }
        val rows = ArrayList<Row>(pkgs.size)
        for (ai in pkgs) {
            val uid = try { ai.uid } catch (_: Exception) { -1 }
            if (uid <= 0) continue
            val rxNow = TrafficStats.getUidRxBytes(uid)
            val txNow = TrafficStats.getUidTxBytes(uid)
            if (rxNow < 0 || txNow < 0) continue
            val prev = base[uid]
            if (prev == null || rxNow < prev.first || txNow < prev.second) {
                base[uid] = rxNow to txNow
                continue
            }
            val rx = rxNow - prev.first
            val tx = txNow - prev.second
            if (rx + tx <= 0) continue
            val label = try { pm.getApplicationLabel(ai).toString() } catch (_: Exception) { ai.packageName }
            rows.add(Row(ai.packageName, label, rx, tx))
        }
        return rows.sortedByDescending { it.total }.take(limit)
    }

    /** آمار را از صفر شروع می‌کند (مثلاً با وصل شدن تونل) */
    fun reset() {
        base.clear()
    }
}

/**
 * اندازه‌گیری کیفیت خط: جیتر و پکت‌لاس.
 * برای هر هدف چند نمونهٔ TCP گرفته می‌شود؛ جیتر انحراف زمان‌ها و
 * پکت‌لاس نسبت اتصال‌های ناموفق است.
 */
object NetQuality {
    data class Result(
        val host: String,
        val sent: Int,
        val lost: Int,
        val avgMs: Long,
        val jitterMs: Long,
        val lossPct: Int
    ) {
        val ok: Boolean get() = lost < sent && sent > 0
    }

    fun measure(host: String, port: Int, samples: Int = 8, timeoutMs: Int = 2500): Result {
        val times = mutableListOf<Long>()
        var lost = 0
        // وقتی تونل روشن است، سوکت تست باید از تونل بیرون برود؛ وگرنه
        // اندازه‌گیری از داخل تونل انجام می‌شود و همهٔ سرورها «بی‌پاسخ»
        // دیده می‌شوند. protect باید پیش از connect صدا زده شود.
        val bypassTunnel = try { top.netgozar.app.vpn.VpnState.flow.value.running } catch (_: Throwable) { false }
        repeat(samples) {
            val t0 = System.nanoTime()
            val ok = try {
                java.net.Socket().use { s ->
                    if (bypassTunnel) {
                        try { top.netgozar.app.vpn.TunnelService.protectSocket(s) } catch (_: Throwable) { }
                    }
                    s.connect(java.net.InetSocketAddress(host, port), timeoutMs)
                }
                true
            } catch (_: Exception) { false }
            if (ok) times.add((System.nanoTime() - t0) / 1_000_000) else lost++
        }
        val avg = if (times.isEmpty()) -1L else times.sum() / times.size
        // جیتر: میانگین اختلاف نمونه‌های پشت‌سرهم
        var jitter = 0L
        if (times.size >= 2) {
            var sum = 0L
            for (i in 1 until times.size) sum += kotlin.math.abs(times[i] - times[i - 1])
            jitter = sum / (times.size - 1)
        }
        val lossPct = if (samples > 0) (lost * 100 / samples) else 0
        return Result(host, samples, lost, avg, jitter, lossPct)
    }
}
