package top.netgozar.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Prefs
import top.netgozar.app.ui.NgTheme
import top.netgozar.app.ui.NetGozarApp
import top.netgozar.app.vpn.TunnelService
import top.netgozar.app.vpn.VpnState

class MainActivity : ComponentActivity() {

    private val vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) startVpnNow()
    }

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val dnsPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) startDnsNow()
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Lang.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppState.attach(this)
        // قفل قدیمی «فقط اثر انگشت» بدون رمز جایگزین برداشته می‌شود
        top.netgozar.app.core.AppLock.migrateLegacyBioOnly()
        // اگر قفل هست و گوشی اثر انگشت دارد، گزینهٔ اثر انگشت را یک‌بار روشن کن
        top.netgozar.app.core.AppLock.migrateBiometricDefault(this)
        // تم انتخاب‌شده پیش از اولین ترکیب اعمال می‌شود تا صفحهٔ روشن/تیره درست باز شود
        top.netgozar.app.ui.NgThemeState.mode = Prefs.themeMode
        applyBarIcons()
        askNotificationPermission()
        // اگر قفل روشن است، برنامه با صفحهٔ قفل شروع شود
        if (top.netgozar.app.core.AppLock.enabled() && top.netgozar.app.core.AppLock.hasAnyLock()) {
            top.netgozar.app.core.LockState.locked.value = true
        }

        setContent {
            NgTheme {
                NetGozarApp(
                    onToggleVpn = { toggleVpn() },
                    onToggleDnsOnly = { toggleDnsOnly() }
                )
            }
        }

        if (Prefs.autoConnect) {
            Handler(Looper.getMainLooper()).postDelayed({
                if (!VpnState.flow.value.running && AppState.selected() != null) toggleVpn()
            }, 900)
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** آیکون‌های نوار وضعیت با تم روشن/تیره هم‌رنگ می‌شوند */
    private fun applyBarIcons() {
        try {
            val dark = top.netgozar.app.ui.resolveDark(this)
            val c = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
            c.isAppearanceLightStatusBars = !dark
            c.isAppearanceLightNavigationBars = !dark
        } catch (_: Exception) { }
    }

    /** روشن/خاموش کردن حالت بدون سرور (فقط DNS) */
    private fun toggleDnsOnly() {
        val st = VpnState.flow.value
        // اگر حالت بدون سرور روشن است، خاموش می‌شود
        if (st.running && st.dnsOnly) {
            top.netgozar.app.widget.VpnToggle.stopAll(this)
            return
        }
        // اگر تونل معمولی روشن است، اول قطع و بعد حالت DNS روشن می‌شود
        if (st.running || st.connecting) {
            top.netgozar.app.widget.VpnToggle.stopAll(this)
            Handler(Looper.getMainLooper()).postDelayed({ startDnsNow() }, 700)
            return
        }
        val prep = try { VpnService.prepare(this) } catch (_: Exception) { null }
        if (prep == null) startDnsNow() else dnsPermission.launch(prep)
    }

    private fun startDnsNow() {
        top.netgozar.app.widget.VpnToggle.startDnsOnly(this)
    }

    private fun toggleVpn() {
        val st = VpnState.flow.value
        if (st.running || st.connecting) {
            top.netgozar.app.widget.VpnToggle.stopAll(this)
            return
        }
        if (AppState.selected() == null) {
            AppState.toast(if (Lang.isEn()) "Add a server first" else "اول یک سرور اضافه کن")
            return
        }
        // حالت روت به VpnService و اجازهٔ VPN نیازی ندارد
        if (Prefs.rootMode) { startVpnNow(); return }
        val prep = try { VpnService.prepare(this) } catch (e: Exception) { null }
        if (prep == null) startVpnNow() else vpnPermission.launch(prep)
    }

    private fun startVpnNow() {
        val s = AppState.selected() ?: return
        // انتخاب از قبل انجام شده است؛ AppState.select اگر اتصال در جریان
        // باشد یک قطع/وصل دیگر هم می‌ساخت و دو تونل هم‌زمان با هم می‌جنگیدند.
        Prefs.selectedId = s.id
        TunnelService.start(this, s.id)
    }

    override fun onStart() {
        super.onStart()
        top.netgozar.app.core.LockState.onForeground()
        top.netgozar.app.core.ScreenGuard.onForeground()
        applySecureFlag()
    }

    override fun onResume() {
        super.onResume()
        top.netgozar.app.core.ScreenGuard.onForeground()
        applySecureFlag()
    }

    override fun onStop() {
        super.onStop()
        // رفتن به پس‌زمینه = قفل دوباره (اگر قفل روشن باشد)
        top.netgozar.app.core.LockState.onBackground()
        // پیش‌نمایش برنامه در فهرست برنامه‌ها نباید محتوای گزارش را نشان دهد
        top.netgozar.app.core.ScreenGuard.onBackground()
        applySecureFlag()
    }

    /**
     * محافظت از صفحه فقط با کلید «محافظت از صفحه» کنترل می‌شود:
     *  • روشن: عکس‌برداری در همهٔ صفحه‌ها بسته است، جز صفحه‌های گزارش،
     *    ابزارها، پشتیبانی و سیگنال که برای فرستادن به پشتیبانی ساخته شده‌اند.
     *  • خاموش: هیچ‌جا FLAG_SECURE نیست و از همهٔ صفحه‌ها می‌شود عکس گرفت.
     *
     * قفل برنامه عمداً در این تصمیم دخالت نمی‌کند؛ قبلاً اگر قفل روشن بود،
     * خاموش کردن «محافظت از صفحه» هیچ اثری نداشت و عکس‌برداری بسته می‌ماند.
     * پرچم با setFlags هم‌زمان پاک و اعمال می‌شود تا حالت قبلی نماند.
     */
    fun applySecureFlag() {
        val secure = Prefs.secureScreen && !top.netgozar.app.core.ScreenGuard.captureAllowed
        val flag = android.view.WindowManager.LayoutParams.FLAG_SECURE
        window.setFlags(if (secure) flag else 0, flag)
    }
}
