package top.netgozar.app.vpn

import android.os.Process
import android.util.Log
import top.netgozar.app.core.RootShell

/**
 * حالت روت: بدون VpnService، با TPROXY و iptables.
 *
 * چرا: روی گوشی روت‌شده می‌شود همهٔ ترافیک را بدون تونل مجازی و بدون
 * پنجرهٔ اجازهٔ VPN از هستهٔ Xray عبور داد؛ برنامه‌هایی که VpnService را
 * نمی‌پذیرند هم پوشش داده می‌شوند و VPNهای دیگر با این حالت تعارض ندارند.
 *
 * قواعد در زنجیر اختصاصی `NG_ROOT` نوشته می‌شوند و فقط به `OUTPUT`
 * وصل می‌شوند. افزودن قاعده پس از بالا آمدن هسته انجام می‌شود و با هر
 * قطع اتصال پاک می‌شود؛ قواعد iptables در حافظه‌اند و با ری‌استارت گوشی
 * خودبه‌خود پاک می‌شوند.
 *
 * چون iptables فقط بسته‌های برگشتی از این گوشی را می‌گیرد، ترافیک خود
 * برنامه (و هستهٔ Xray) با `--uid-owner` مستثنی می‌شود؛ وگرنه خروجی
 * هسته دوباره وارد تونل می‌شد و حلقه می‌ساخت.
 */
object RootNat {

    private const val TAG = "NG-Root"
    const val PORT = 12345
    /** پورت SOCKS محلی هسته؛ برای خواندن IP خروجی از داخل تونل */
    const val SOCKS_PORT = 10808
    private const val CHAIN = "NG_ROOT"

    /** استثنای مقصدهای محلی — همان چیزی که با VPN هم مستقیم می‌ماند */
    private val locals = listOf(
        "0.0.0.0/8", "10.0.0.0/8", "100.64.0.0/10", "127.0.0.0/8",
        "169.254.0.0/16", "172.16.0.0/12", "192.168.0.0/16",
        "224.0.0.0/4", "240.0.0.0/4"
    )

    /** روت در دسترس است؟ */
    fun available(): Boolean = RootShell.available()

    /** آیا قاعده به OUTPUT وصل است؟ */
    fun applied(): Boolean =
        RootShell.exec("iptables -w -t mangle -C OUTPUT -j $CHAIN 2>/dev/null", 8_000).ok

    /**
     * نوشتن قواعد. `null` یعنی موفق؛ در غیر این صورت متن خطا برمی‌گردد.
     * هم‌زمانی دو نوشتن/پاک‌کردن (اتصال تازه و پاک‌سازی پس‌زمینه) با
     * قفل یکی می‌شوند تا قاعدهٔ اتصال تازه پاک نشود.
     */
    @Synchronized
    fun apply(): String? {
        val uid = try { Process.myUid() } catch (_: Throwable) { -1 }
        val script = StringBuilder()
        // زنجیر از صفر ساخته می‌شود تا قاعدهٔ تکراری/مانده نماند
        script.appendLine("iptables -w -t mangle -N $CHAIN 2>/dev/null")
        script.appendLine("iptables -w -t mangle -F $CHAIN 2>/dev/null")
        if (uid > 0) {
            // ترافیک خود برنامه و هستهٔ Xray بیرون از همهٔ قواعد
            script.appendLine("iptables -w -t mangle -A $CHAIN -m owner --uid-owner $uid -j RETURN")
        }
        // خود پورت پروکسی (جلوگیری از حلقه)
        script.appendLine("iptables -w -t mangle -A $CHAIN -p tcp --dport $PORT -j RETURN")
        locals.forEach { net ->
            script.appendLine("iptables -w -t mangle -A $CHAIN -d $net -j RETURN")
        }
        script.appendLine("iptables -w -t mangle -A $CHAIN -p tcp -j TPROXY --on-ip 127.0.0.1 --on-port $PORT --tproxy-mark 0x1/0x1")
        script.appendLine("iptables -w -t mangle -A $CHAIN -p udp -j TPROXY --on-ip 127.0.0.1 --on-port $PORT --tproxy-mark 0x1/0x1")
        // وصل‌کردن به OUTPUT فقط یک بار
        script.appendLine("while iptables -w -t mangle -D OUTPUT -j $CHAIN 2>/dev/null; do true; done")
        script.appendLine("iptables -w -t mangle -I OUTPUT 1 -j $CHAIN")
        // مسیر بسته‌های علامت‌خورده به رابط محلی
        repeat(5) { script.appendLine("ip rule del fwmark 0x1 table 100 2>/dev/null") }
        script.appendLine("ip rule add fwmark 0x1 table 100 2>/dev/null")
        script.appendLine("ip route flush table 100 2>/dev/null")
        script.appendLine("ip route add local 0.0.0.0/0 dev lo table 100 2>/dev/null")
        script.appendLine("iptables -w -t mangle -L $CHAIN -n >/dev/null 2>&1 && echo NG_OK")

        val out = RootShell.exec(script.toString(), 25_000)
        if (!out.ok || !out.text.contains("NG_OK")) {
            Log.w(TAG, "apply failed: ${out.code} ${out.text.take(400)}")
            clear()
            return out.text.lineSequence().firstOrNull { it.isNotBlank() }
                ?.take(200)?.ifBlank { "iptables failed (${out.code})" }
                ?: "iptables failed (${out.code})"
        }
        // پس از نوشتن، وصل‌بودن دوباره بررسی می‌شود؛ بعضی ROMها ساکت رد می‌کنند
        if (!applied()) {
            Log.w(TAG, "chain was written but is not attached")
            clear()
            return "iptables rules were not applied on this ROM"
        }
        Log.i(TAG, "tproxy rules applied on port $PORT for uid $uid")
        return null
    }

    /** پاک‌کردن کامل قواعد — با هر قطع اتصال و پیش از هر اتصال صدا زده می‌شود */
    @Synchronized
    fun clear() {
        val script = StringBuilder()
        script.appendLine("while iptables -w -t mangle -D OUTPUT -j $CHAIN 2>/dev/null; do true; done")
        script.appendLine("iptables -w -t mangle -F $CHAIN 2>/dev/null")
        script.appendLine("iptables -w -t mangle -X $CHAIN 2>/dev/null")
        repeat(5) { script.appendLine("ip rule del fwmark 0x1 table 100 2>/dev/null") }
        script.appendLine("ip route flush table 100 2>/dev/null")
        RootShell.exec(script.toString(), 20_000)
    }

    /**
     * دسترسی روت و ابزارهای لازم. متن آماده برای نمایش به کاربر؛
     * `null` یعنی همه‌چیز آماده است.
     */
    fun diagnose(fa: Boolean): String? {
        if (!RootShell.available()) {
            return if (fa) "دسترسی روت داده نشد؛ در برنامهٔ مدیریت روت (مثل Magisk) اجازهٔ NetGozar را بده."
            else "Root access was not granted; allow NetGozar in your root manager (e.g. Magisk)."
        }
        val ip = RootShell.exec("command -v ip || toybox ip help", 10_000)
        if (!ip.ok || ip.text.contains("not found")) {
            return if (fa) "دستور ip در این گوشی پیدا نشد."
            else "The ip command was not found on this device."
        }
        val ipt = RootShell.exec("command -v iptables || toybox iptables help", 10_000)
        if (!ipt.ok || ipt.text.contains("not found")) {
            return if (fa) "دستور iptables در این گوشی پیدا نشد."
            else "The iptables command was not found on this device."
        }
        return null
    }
}
