package top.netgozar.app.widget

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import top.netgozar.app.MainActivity
import top.netgozar.app.core.Prefs
import top.netgozar.app.vpn.DnsOnlyService
import top.netgozar.app.vpn.TunnelService
import top.netgozar.app.vpn.VpnState

/**
 * وصل/قطع سریع از ویجت و کاشی تنظیمات. منطق در یک جا نگه داشته می‌شود
 * تا از هر دو مسیر رفتار یکسان باشد.
 */
object VpnToggle {

    /** 0 = خاموش، 1 = تونل، 2 = حالت بدون سرور */
    fun mode(): Int {
        val st = VpnState.flow.value
        if (!st.running && !st.connecting) return 0
        return if (st.dnsOnly) 2 else 1
    }

    fun stopAll(ctx: Context) {
        TunnelService.stop(ctx)
        DnsOnlyService.stop(ctx)
        Prefs.vpnWasRunning = false
        NgWidgetProvider.refresh(ctx)
    }

    fun startTunnel(ctx: Context) {
        DnsOnlyService.stop(ctx)
        Prefs.dnsOnlyMode = false
        try {
            TunnelService.start(ctx, Prefs.selected()?.id ?: Prefs.selectedId)
        } catch (_: Throwable) {
            // اندروید ۱۲+ اجازهٔ شروع سرویس از پس‌زمینه را می‌دهد فقط اگر مجاز باشد
            openApp(ctx)
        }
        NgWidgetProvider.refresh(ctx)
    }

    fun startDnsOnly(ctx: Context) {
        TunnelService.stop(ctx)
        Prefs.dnsOnlyMode = true
        try {
            DnsOnlyService.start(ctx)
        } catch (_: Throwable) {
            openApp(ctx)
        }
        NgWidgetProvider.refresh(ctx)
    }

    /**
     * دکمهٔ ویجت/کاشی: اگر روشن است قطع، وگرنه همان حالتی که کاربر
     * دفعهٔ قبل انتخاب کرده وصل می‌شود. اگر اجازهٔ VPN داده نشده باشد
     * برنامه باز می‌شود.
     */
    fun toggleQuick(ctx: Context) {
        val st = VpnState.flow.value
        if (st.running || st.connecting) {
            stopAll(ctx)
            return
        }
        if (Prefs.dnsOnlyMode) {
            if (needsConsent(ctx)) { openApp(ctx); return }
            startDnsOnly(ctx)
            return
        }
        if (Prefs.selected() == null) { openApp(ctx); return }
        // حالت روت اجازهٔ VPN نمی‌خواهد
        if (!Prefs.rootMode && needsConsent(ctx)) { openApp(ctx); return }
        startTunnel(ctx)
    }

    private fun needsConsent(ctx: Context): Boolean =
        try { VpnService.prepare(ctx) != null } catch (_: Throwable) { true }

    fun openApp(ctx: Context) {
        try {
            ctx.startActivity(
                Intent(ctx, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        } catch (_: Throwable) { }
    }
}
