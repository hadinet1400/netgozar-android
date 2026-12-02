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
