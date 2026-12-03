package top.netgozar.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import top.netgozar.app.R
import top.netgozar.app.core.Lang
import top.netgozar.app.vpn.VpnState

/**
 * ویجت کوچک صفحهٔ خانه: وضعیت اتصال و یک دکمهٔ وصل/قطع، بدون باز کردن برنامه.
 *
 * اگر کاربر قبلاً اجازهٔ VPN را داده باشد مستقیم وصل/قطع می‌شود؛ وگرنه
 * برنامه باز می‌شود تا اجازه گرفته شود.
 */
class NgWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            try { appWidgetManager.updateAppWidget(id, build(context)) } catch (_: Throwable) { }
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
        const val ACTION_TOGGLE = "top.netgozar.app.widget.TOGGLE"

        /** پس از هر تغییر وضعیت تونل از سرویس صدا زده می‌شود */
        fun refresh(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx) ?: return
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, NgWidgetProvider::class.java))
                if (ids != null && ids.isNotEmpty()) {
                    val views = build(ctx)
                    ids.forEach { mgr.updateAppWidget(it, views) }
                }
            } catch (_: Throwable) { }
            // همهٔ نمونه‌های ویجت با هم تازه می‌شوند تا وضعیت یکی نماند
            try { NgWidgetCompact.refresh(ctx) } catch (_: Throwable) { }
            try { NgWidgetStats.refresh(ctx) } catch (_: Throwable) { }
            try { NgWidgetWide.refresh(ctx) } catch (_: Throwable) { }
        }

        private fun build(ctx: Context): RemoteViews {
            val en = Lang.isEn()
            val st = VpnState.flow.value
            val views = RemoteViews(ctx.packageName, R.layout.widget_ng)

            val status = when {
                st.connecting -> if (en) "Connecting…" else "در حال اتصال…"
                st.running && st.dnsOnly -> if (en) "Server-free mode" else "بدون سرور (DNS)"
                st.running -> {
                    // کشور و IP خروجی داخل خود ویجت دیده شود
                    val t = top.netgozar.app.core.IpInfo.lastTunnel
                    val place = if (t != null) {
                        listOf(t.flag, top.netgozar.app.core.IpInfo.countryLabel(t, !en))
                            .filter { it.isNotBlank() }.joinToString(" ")
                    } else ""
                    val ip = t?.ip.orEmpty()
                    val line = listOf(if (en) "Connected" else "وصل", place, ip)
                        .filter { it.isNotBlank() }.joinToString("\n")
                    line
                }
                else -> if (en) "Disconnected" else "قطع"
            }
            val btn = if (st.running || st.connecting) {
                if (en) "Disconnect" else "قطع"
            } else {
                if (en) "Connect" else "وصل"
            }

            views.setTextViewText(R.id.wgTitle, "NetGozar")
            views.setTextViewText(R.id.wgStatus, status)
            views.setTextViewText(R.id.wgBtn, btn)
            views.setInt(
                R.id.wgBtn,
                "setBackgroundResource",
                if (st.running || st.connecting) R.drawable.widget_btn else R.drawable.widget_btn_off
            )
            views.setTextColor(
                R.id.wgBtn,
                if (st.running || st.connecting) 0xFF041820.toInt() else 0xFF2DD4BF.toInt()
            )

            val i = Intent(ctx, NgWidgetProvider::class.java).setAction(ACTION_TOGGLE)
            val pi = PendingIntent.getBroadcast(
                ctx, 0, i,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.wgBtn, pi)
            views.setOnClickPendingIntent(R.id.wgStatus, pi)
            return views
        }
    }
}
