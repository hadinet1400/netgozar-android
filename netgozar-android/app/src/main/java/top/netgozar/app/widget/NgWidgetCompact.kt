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
 * نمونهٔ کوچک ویجت: یک دکمهٔ گرد برای وصل/قطع، بدون هیچ متن اضافه.
 * برای صفحه‌هایی که فضای کمی دارند مناسب است.
 */
class NgWidgetCompact : AppWidgetProvider() {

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
        const val ACTION_TOGGLE = "top.netgozar.app.widget.TOGGLE_COMPACT"

        fun refresh(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx) ?: return
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, NgWidgetCompact::class.java))
                if (ids == null || ids.isEmpty()) return
                val v = build(ctx)
                ids.forEach { mgr.updateAppWidget(it, v) }
            } catch (_: Throwable) { }
        }

        private fun build(ctx: Context): RemoteViews {
            val en = Lang.isEn()
            val st = VpnState.flow.value
            val on = st.running || st.connecting
            val v = RemoteViews(ctx.packageName, R.layout.widget_ng_compact)
            v.setTextViewText(
                R.id.wgMini,
                when {
                    st.connecting -> "…"
                    st.running && st.dnsOnly -> if (en) "DNS" else "DNS"
                    st.running -> if (en) "On" else "وصل"
                    else -> if (en) "Off" else "قطع"
                }
            )
            v.setTextColor(R.id.wgMini, if (on) 0xFF31D68A.toInt() else 0xFF5F7C98.toInt())
            v.setInt(R.id.wgPower, "setBackgroundResource",
                if (on) R.drawable.widget_btn else R.drawable.widget_btn_off)
            v.setTextColor(R.id.wgPower, if (on) 0xFF041820.toInt() else 0xFF2DD4BF.toInt())
            val pi = PendingIntent.getBroadcast(
                ctx, 1,
                Intent(ctx, NgWidgetCompact::class.java).setAction(ACTION_TOGGLE),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            v.setOnClickPendingIntent(R.id.wgPower, pi)
            v.setOnClickPendingIntent(R.id.wgMini, pi)
            return v
        }
    }
}
