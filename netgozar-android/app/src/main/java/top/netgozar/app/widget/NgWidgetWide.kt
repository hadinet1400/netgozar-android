package top.netgozar.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import top.netgozar.app.R
import top.netgozar.app.core.IpInfo
import top.netgozar.app.core.Lang
import top.netgozar.app.vpn.VpnState

/**
 * ویجت باریک (۴×۱): وضعیت اتصال، پرچم و کشور خروجی و دکمهٔ وصل/قطع.
 * برای بالای صفحهٔ خانه یا زیر نوار وضعیت مناسب است.
 */
class NgWidgetWide : AppWidgetProvider() {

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
        const val ACTION_TOGGLE = "top.netgozar.app.widget.TOGGLE_WIDE"

        fun refresh(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx) ?: return
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, NgWidgetWide::class.java))
                if (ids == null || ids.isEmpty()) return
                val v = build(ctx)
                ids.forEach { mgr.updateAppWidget(it, v) }
            } catch (_: Throwable) { }
        }

        private fun build(ctx: Context): RemoteViews {
            val en = Lang.isEn()
            val st = VpnState.flow.value
            val on = st.running || st.connecting
            val v = RemoteViews(ctx.packageName, R.layout.widget_ng_wide)

            val title = when {
                st.connecting -> if (en) "NetGozar · Connecting…" else "NetGozar · در حال اتصال…"
                st.running && st.dnsOnly -> if (en) "NetGozar · Server-free" else "NetGozar · بدون سرور"
                st.running -> if (en) "NetGozar · Connected" else "NetGozar · وصل"
                else -> if (en) "NetGozar · Disconnected" else "NetGozar · قطع"
            }
            val t = IpInfo.lastTunnel
            val sub = when {
                st.connecting -> st.serverName
                st.running && st.dnsOnly -> if (en) "Anti-sanction DNS is on" else "DNS تحریم‌شکن روشن است"
                st.running && t != null -> {
                    val place = listOf(t.flag, IpInfo.countryLabel(t, !en)).filter { it.isNotBlank() }.joinToString(" ")
                    listOf(place, t.ip).filter { it.isNotBlank() }.joinToString(" · ")
                }
                st.running -> if (en) "Connected" else "وصل"
                else -> if (en) "Tap to connect" else "برای اتصال بزن"
            }
            v.setTextViewText(R.id.wgWTitle, title)
            v.setTextViewText(R.id.wgWSub, sub)
            v.setTextViewText(R.id.wgWBtn, if (on) (if (en) "Disconnect" else "قطع") else (if (en) "Connect" else "وصل"))
            v.setInt(R.id.wgWBtn, "setBackgroundResource",
                if (on) R.drawable.widget_btn else R.drawable.widget_btn_off)
            v.setTextColor(R.id.wgWBtn, if (on) 0xFF041820.toInt() else 0xFF2DD4BF.toInt())
            v.setInt(R.id.wgWDot, "setBackgroundResource",
                if (on) R.drawable.widget_btn else R.drawable.widget_btn_off)
            v.setTextColor(R.id.wgWDot, if (on) 0xFF041820.toInt() else 0xFF2DD4BF.toInt())

            val pi = PendingIntent.getBroadcast(
                ctx, 4,
                Intent(ctx, NgWidgetWide::class.java).setAction(ACTION_TOGGLE),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            v.setOnClickPendingIntent(R.id.wgWBtn, pi)
            v.setOnClickPendingIntent(R.id.wgWDot, pi)
            v.setOnClickPendingIntent(R.id.wgWSub, pi)
            v.setOnClickPendingIntent(R.id.wgWTitle, pi)
            return v
        }
    }
}
