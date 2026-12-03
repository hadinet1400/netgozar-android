package top.netgozar.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.widget.RemoteViews
import top.netgozar.app.R
import top.netgozar.app.core.IpInfo
import top.netgozar.app.core.Lang
import top.netgozar.app.vpn.VpnState

/**
 * ویجت «وضعیت دستگاه» — مثل ویجت‌های اطلاعات گوشی: حافظه، فضای ذخیره‌سازی،
 * باتری و دما، هر کدام با نوار وضعیت. بالای آن هم وضعیت NetGozar و دکمهٔ
 * وصل/قطع هست تا کاربر برای هر کاری لازم نباشد برنامه را باز کند.
 */
class NgWidgetStats : AppWidgetProvider() {

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { id ->
            try { mgr.updateAppWidget(id, build(context)) } catch (_: Throwable) { }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TOGGLE) {
            try { VpnToggle.toggleQuick(context) } catch (_: Throwable) { }
            refresh(context)
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_TOGGLE = "top.netgozar.app.widget.TOGGLE_STATS"

        fun refresh(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx) ?: return
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, NgWidgetStats::class.java))
                if (ids == null || ids.isEmpty()) return
                val v = build(ctx)
                ids.forEach { mgr.updateAppWidget(it, v) }
            } catch (_: Throwable) { }
        }

        private fun build(ctx: Context): RemoteViews {
            val en = Lang.isEn()
            val st = VpnState.flow.value
            val v = RemoteViews(ctx.packageName, R.layout.widget_ng_stats)

            val status = when {
                st.connecting -> if (en) "Connecting…" else "در حال اتصال…"
                st.running && st.dnsOnly -> if (en) "Server-free (DNS)" else "بدون سرور (DNS)"
                st.running -> {
                    val t = IpInfo.lastTunnel
                    val place = if (t != null) {
                        listOf(t.flag, IpInfo.countryLabel(t, !en)).filter { it.isNotBlank() }.joinToString(" ")
                    } else ""
                    val ip = t?.ip.orEmpty()
                    listOf(if (en) "Connected" else "وصل", place, ip)
                        .filter { it.isNotBlank() }.joinToString(" · ")
                }
                else -> if (en) "Disconnected" else "قطع"
            }
            val on = st.running || st.connecting
            v.setTextViewText(R.id.wgSStatus, status)
            v.setTextViewText(R.id.wgSBtn, if (on) (if (en) "Disconnect" else "قطع") else (if (en) "Connect" else "وصل"))
            v.setInt(R.id.wgSBtn, "setBackgroundResource",
                if (on) R.drawable.widget_btn else R.drawable.widget_btn_off)
            v.setTextColor(R.id.wgSBtn, if (on) 0xFF041820.toInt() else 0xFF2DD4BF.toInt())
            val pi = PendingIntent.getBroadcast(
                ctx, 3,
                Intent(ctx, NgWidgetStats::class.java).setAction(ACTION_TOGGLE),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            v.setOnClickPendingIntent(R.id.wgSBtn, pi)
            v.setOnClickPendingIntent(R.id.wgSStatus, pi)

            // ---- حافظه ----
            try {
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
                val mi = android.app.ActivityManager.MemoryInfo()
                am?.getMemoryInfo(mi)
                if (mi.totalMem > 0) {
                    val used = mi.totalMem - mi.availMem
                    val pct = ((used * 100) / mi.totalMem).toInt().coerceIn(0, 100)
                    v.setTextViewText(R.id.wgSRam, "${gb(used)} / ${gb(mi.totalMem)}")
                    v.setProgressBar(R.id.wgSRamBar, 100, pct, false)
                }
            } catch (_: Throwable) { }

            // ---- فضای ذخیره‌سازی ----
            try {
                val sf = StatFs(Environment.getDataDirectory().absolutePath)
                val total = sf.totalBytes
                val free = sf.availableBytes
                if (total > 0) {
                    val used = total - free
                    val pct = ((used * 100) / total).toInt().coerceIn(0, 100)
                    v.setTextViewText(R.id.wgSStorage, "${gb(used)} / ${gb(total)}")
                    v.setProgressBar(R.id.wgSStorageBar, 100, pct, false)
                }
            } catch (_: Throwable) { }

            // ---- باتری و دما ----
            try {
                val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
                if (level >= 0) {
                    v.setTextViewText(R.id.wgSBattery, "$level%")
                    v.setProgressBar(R.id.wgSBatteryBar, 100, level.coerceIn(0, 100), false)
                }
                val bi = ctx.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val tenths = bi?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
                if (tenths != Int.MIN_VALUE) {
                    val c = tenths / 10f
                    v.setTextViewText(R.id.wgSTemp, "${String.format(java.util.Locale.US, "%.0f", c)}°C")
                    // ۲۰ تا ۶۰ درجه روی نوار نمایش داده می‌شود
                    v.setProgressBar(R.id.wgSTempBar, 100, (((c - 20f) / 40f) * 100).toInt().coerceIn(0, 100), false)
                }
            } catch (_: Throwable) { }

            return v
        }

        private fun gb(bytes: Long): String =
            String.format(java.util.Locale.US, "%.0f GB", bytes / 1073741824.0)
    }
}
