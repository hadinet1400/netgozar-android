package top.netgozar.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.BuildConfig
import top.netgozar.app.R
import top.netgozar.app.core.AppLock
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.NetTools
import top.netgozar.app.core.Prefs

private fun Context.activity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

@Composable
fun SettingsScreen(ui: AppState.Ui, onOpen: (Page) -> Unit = {}) {
    val ctx = LocalContext.current
    val en = Lang.isEn()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        // ---- تم برنامه ----
        NgCard(title = if (en) "App theme" else "تم برنامه", icon = Icons.Filled.Palette) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemePill(if (en) "System" else "سیستم", "A", Prefs.themeMode == "system", Modifier.weight(1f)) {
                    applyTheme("system", ctx)
                }
                ThemePill(if (en) "Light" else "روشن", "☀", Prefs.themeMode == "light", Modifier.weight(1f)) {
                    applyTheme("light", ctx)
                }
                ThemePill(if (en) "Dark" else "تیره", "☾", Prefs.themeMode == "dark", Modifier.weight(1f)) {
                    applyTheme("dark", ctx)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (en) "System follows your phone's light/dark setting."
                else "«سیستم» از تنظیم روشن/تیرهٔ گوشی پیروی می‌کند.",
                fontSize = 10.sp, color = NG.Faint
            )
        }

        // ---- زبان ----
        NgCard(title = stringResource(R.string.language), icon = Icons.Filled.Language) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LangPill(stringResource(R.string.persian), "فا", ui.lang == "fa", Modifier.weight(1f)) {
                    if (ui.lang != "fa") {
                        AppState.setLang("fa")
                        ctx.activity()?.recreate()
                    }
                }
                LangPill(stringResource(R.string.english), "EN", ui.lang == "en", Modifier.weight(1f)) {
                    if (ui.lang != "en") {
                        AppState.setLang("en")
                        ctx.activity()?.recreate()
                    }
                }
            }
        }

        // ---- تنظیمات اتصال ----
        NgCard(title = if (en) "Connection" else "اتصال", icon = Icons.Filled.Security) {
            var autoC by remember { mutableStateOf(Prefs.autoConnect) }
            var killS by remember { mutableStateOf(Prefs.killSwitch) }
            var notifyN by remember { mutableStateOf(Prefs.notifyNew) }
            SwitchRow(stringResource(R.string.auto_connect), autoC) { autoC = it; Prefs.autoConnect = it }
            Spacer(Modifier.height(8.dp))
            SwitchRow(stringResource(R.string.kill_switch), killS) { killS = it; Prefs.killSwitch = it }
            Spacer(Modifier.height(8.dp))
            SwitchRow(stringResource(R.string.notifications), notifyN) { notifyN = it; Prefs.notifyNew = it }
            Spacer(Modifier.height(8.dp))
            var notifyS by remember { mutableStateOf(Prefs.notifySpeed) }
            SwitchRow(
                if (en) "Download / upload speed in the notification" else "سرعت دانلود و آپلود در اعلان",
                notifyS
            ) { notifyS = it; Prefs.notifySpeed = it }
        }

        // ---- نوع پینگ ----
        NgCard(title = if (en) "Ping" else "پینگ", icon = Icons.Filled.Speed) {
            var pingT by remember { mutableStateOf(Prefs.pingType) }
            ModeRow(
                if (en) "TCP (fastest)" else "TCP (سریع‌ترین)",
                if (en) "Raw connection to the server port" else "اتصال خام به پورت سرور",
                selected = pingT == "tcp"
            ) { pingT = "tcp"; Prefs.pingType = "tcp" }
            Spacer(Modifier.height(7.dp))
            ModeRow(
                if (en) "Via proxy" else "از داخل پروکسی",
                if (en) "A real request through the core (closest to real use)" else "درخواست واقعی از داخل هسته (نزدیک‌ترین به تجربهٔ واقعی)",
                selected = pingT == "proxy"
            ) { pingT = "proxy"; Prefs.pingType = "proxy" }
            Spacer(Modifier.height(7.dp))
            ModeRow(
                if (en) "ICMP" else "ICMP",
                if (en) "System reachability test" else "تست دسترسی سیستم",
                selected = pingT == "icmp"
            ) { pingT = "icmp"; Prefs.pingType = "icmp" }
            Spacer(Modifier.height(10.dp))
            var timeout by remember { mutableStateOf(Prefs.pingTimeout) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (en) "Timeout" else "مهلت", fontSize = 12.sp, color = NG.Muted, modifier = Modifier.weight(1f))
                Text("${timeout / 1000}s", fontSize = 12.sp, color = NG.Teal, fontWeight = FontWeight.Bold)
            }
            androidx.compose.material3.Slider(
                value = timeout.toFloat(),
                onValueChange = { timeout = it.toInt() },
                onValueChangeFinished = { Prefs.pingTimeout = timeout },
                valueRange = 1000f..15000f,
                steps = 13,
                colors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = NG.Teal, activeTrackColor = NG.Teal,
                    inactiveTrackColor = NG.Surface3
                )
            )
            NgTextField(
                value = Prefs.pingUrl,
                onValueChange = { Prefs.pingUrl = it },
                placeholder = if (en) "Test URL" else "آدرس تست",
                mono = true
            )
        }

        // ---- Mux ----
        NgCard(title = "Mux", icon = Icons.Filled.Speed) {
            var mux by remember { mutableStateOf(Prefs.muxEnabled) }
            var conc by remember { mutableStateOf(Prefs.muxConcurrency) }
            SwitchRow(if (en) "Multiplexing" else "ترکیب اتصال‌ها (Mux)", mux) {
                mux = it; Prefs.muxEnabled = it
            }
            Text(
                if (en) "Fewer connections and smoother browsing on high-latency links."
                else "اتصال‌های کمتر و بارگذاری روان‌تر روی اینترنت پرتأخیر.",
                fontSize = 10.5.sp, color = NG.Faint
            )
            if (mux) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (en) "Concurrency" else "تعداد هم‌زمان", fontSize = 12.sp, color = NG.Muted, modifier = Modifier.weight(1f))
                    Text("$conc", fontSize = 12.sp, color = NG.Teal, fontWeight = FontWeight.Bold)
                }
                androidx.compose.material3.Slider(
                    value = conc.toFloat(),
                    onValueChange = { conc = it.toInt() },
                    onValueChangeFinished = { Prefs.muxConcurrency = conc },
                    valueRange = 1f..32f,
                    steps = 30,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = NG.Teal, activeTrackColor = NG.Teal,
                        inactiveTrackColor = NG.Surface3
                    )
                )
            }
        }

        // ---- شبکه ----
        NgCard(title = if (en) "Network" else "شبکه", icon = Icons.Filled.Cloud) {
            var v6 by remember { mutableStateOf(Prefs.ipv6) }
            SwitchRow(if (en) "IPv6 in the tunnel" else "IPv6 داخل تونل", v6) {
                v6 = it; Prefs.ipv6 = it
            }
            Text(
                if (en) "Off is safer: when the tunnel carries IPv6 but the network or server doesn't, " +
                    "apps wait on IPv6 first and look stuck. Turn on only if your network supports it and " +
                    "the server is reachable over IPv6."
                else "خاموش‌بودن مطمئن‌تر است: اگر تونل IPv6 داشته باشد ولی شبکه یا سرور آن را رد نکند، " +
                    "برنامه‌ها اول IPv6 را امتحان می‌کنند و گیر می‌کنند. فقط وقتی روشن کن که شبکه‌ات " +
                    "IPv6 دارد و سرور هم از مسیر IPv6 در دسترس است.",
                fontSize = 10.5.sp, color = NG.Faint
            )

            Spacer(Modifier.height(10.dp))
            HLine()
            Spacer(Modifier.height(10.dp))

            // ---- تفکیک TLS (fragment) ----
            var frag by remember { mutableStateOf(Prefs.fragmentTls) }
            SwitchRow(if (en) "Split the TLS handshake" else "شکستن بستهٔ آغازین TLS", frag) {
                frag = it; Prefs.fragmentTls = it
            }
            Text(
                if (en) "The start of each TLS connection leaves in a few small pieces. It helps " +
                    "where the network filter reads the server name (SNI). Works on TCP servers " +
                    "(VLESS/VMess/Trojan/Shadowsocks) and applies on the next connect. Turn it off " +
                    "if a server stops connecting."
                else "ابتدای هر اتصال TLS چند تکهٔ کوچک فرستاده می‌شود تا فیلتری که نام دامنه (SNI) را " +
                    "می‌خواند گیج شود. برای سرورهای TCP (VLESS/VMess/Trojan/Shadowsocks) کار می‌کند و " +
                    "با اتصال بعدی اعمال می‌شود. اگر سروری وصل نشد، خاموشش کن.",
                fontSize = 10.5.sp, color = NG.Faint
            )

            Spacer(Modifier.height(10.dp))
            HLine()
            Spacer(Modifier.height(10.dp))

            // ---- حالت روت ----
            var rootOn by remember { mutableStateOf(Prefs.rootMode) }
            var rootBusy by remember { mutableStateOf(false) }
            SwitchRow(if (en) "Root mode (TPROXY)" else "حالت روت (TPROXY)", rootOn) {
                rootOn = it; Prefs.rootMode = it
            }
            Text(
                if (en) "For a rooted phone. Traffic of every app goes through the core with " +
                    "iptables, without the virtual tunnel or the VPN permission window; apps that " +
                    "refuse VpnService are covered too. Su is needed. Per-app selection is ignored. " +
                    "The tunnel reconnects on the next connect."
                else "برای گوشی روت‌شده. ترافیک همهٔ برنامه‌ها با iptables از هسته عبور می‌کند، " +
                    "بدون تونل مجازی و بدون پنجرهٔ اجازهٔ VPN؛ برنامه‌هایی که VpnService را قبول " +
                    "نمی‌کنند هم پوشش داده می‌شوند. به دسترسی روت نیاز دارد و انتخاب برنامه‌ها در " +
                    "این حالت اعمال نمی‌شود. اتصال فعلی با اتصال بعدی عوض می‌شود.",
                fontSize = 10.5.sp, color = NG.Faint
            )
            Spacer(Modifier.height(8.dp))
            GhostButton(
                text = if (rootBusy) (if (en) "Checking…" else "در حال بررسی…")
                       else (if (en) "Test root access" else "تست دسترسی روت"),
                enabled = !rootBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                rootBusy = true
                // su ممکن است پنجرهٔ اجازه باز کند و چند ثانیه طول بکشد؛
                // بررسی روی رشتهٔ جدا و نتیجه روی رشتهٔ اصلی اعمال می‌شود.
                val main = android.os.Handler(android.os.Looper.getMainLooper())
                Thread({
                    val why = top.netgozar.app.vpn.RootNat.diagnose(!en)
                    main.post {
                        rootBusy = false
                        AppState.toast(
                            why ?: if (en) "Root is ready — root mode will work"
                                  else "دسترسی روت آماده است — حالت روت کار می‌کند"
                        )
                        if (why == null) {
                            rootOn = true
                            Prefs.rootMode = true
                        }
                    }
                }, "ng-root-test").apply { isDaemon = true }.start()
            }
        }

        // ---- قفل برنامه ----
        NgCard(title = if (en) "App lock" else "قفل برنامه", icon = Icons.Filled.Lock) {
            var lockOn by remember { mutableStateOf(AppLock.enabled()) }
            var method by remember { mutableStateOf(AppLock.activeMethod()) }
            var pinDraft by remember { mutableStateOf("") }
            var pinConfirm by remember { mutableStateOf("") }
            var patternDraft by remember { mutableStateOf("") }
            var patternFirst by remember { mutableStateOf("") }
            var bioOn by remember { mutableStateOf(AppLock.biometricOn()) }
            val ctx = LocalContext.current

            val bioReady = remember { AppLock.biometricAvailable(ctx) }
            // اثر انگشت فقط وقتی معنا دارد که یک رمز جایگزین (پین یا الگو)
            // هم تنظیم شده باشد؛ وگرنه اگر حسگر از کار بیفتد راه ورودی نمی‌ماند.
            val hasCode = AppLock.hasPin() || AppLock.hasPattern()
            var showCodeHint by remember { mutableStateOf(!hasCode) }

            fun enableFingerprint(force: Boolean = false) {
                if (AppLock.setBioOnly(ctx, force)) {
                    method = "bio"
                    lockOn = true
                    bioOn = true
                    showCodeHint = false
                    AppState.toast(if (en) "Fingerprint unlock is on" else "باز کردن با اثر انگشت فعال شد")
                } else {
                    showCodeHint = true
                    AppState.toast(
                        if (en) "Set a PIN or pattern first"
                        else "اول پین یا الگو بگذار تا اثر انگشت فعال شود"
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniButton(if (en) "Fingerprint" else "اثر انگشت", Icons.Filled.Fingerprint,
                    if (method == "bio") NG.Teal else NG.Muted) {
                    if (method == "bio") return@MiniButton
                    // قدم اول: پین یا الگو
                    if (!AppLock.hasPin() && !AppLock.hasPattern()) {
                        showCodeHint = true
                        method = "pin"
                        AppLock.setMethod("pin")
                        AppState.toast(
                            if (en) "Set a PIN or pattern first, then fingerprint turns on"
                            else "اول پین یا الگو بگذار، بعد اثر انگشت فعال می‌شود"
                        )
                        return@MiniButton
                    }
                    if (bioReady) {
                        // با یک تایید واقعی حسگر روشن می‌شود تا مطمئن شویم کار می‌کند
                        AppLock.promptFingerprint(
                            ctx,
                            if (en) "Confirm your fingerprint" else "اثر انگشت را تأیید کن",
                            onOk = { enableFingerprint(true) },
                            onFail = {
                                if (AppLock.biometricStatus(ctx) != AppLock.BioStatus.NO_HARDWARE) enableFingerprint(true)
                            }
                        )
                    } else {
                        val reason = AppLock.biometricStatus(ctx)
                        if (reason == AppLock.BioStatus.NO_LOCK) {
                            AppState.toast(
                                if (en) "Set a screen lock on the phone first"
                                else "اول برای گوشی قفل صفحه بگذار"
                            )
                            return@MiniButton
                        }
                        if (reason == AppLock.BioStatus.NOT_ENROLLED) {
                            AppState.toast(
                                if (en) "Add a fingerprint in Android settings first"
                                else "اول در تنظیمات اندروید اثر انگشت ثبت کن"
                            )
                            return@MiniButton
                        }
                        // تشخیص نرم‌افزاری همیشه درست نیست؛ واقعاً از حسگر می‌پرسیم
                        AppLock.promptFingerprint(
                            ctx,
                            if (en) "Confirm your fingerprint" else "اثر انگشت را تأیید کن",
                            onOk = { enableFingerprint(true) },
                            onFail = {
                                AppState.toast(
                                    if (en) "Fingerprint is not available on this phone"
                                    else "اثر انگشت روی این گوشی در دسترس نیست"
                                )
                            }
                        )
                    }
                }
                MiniButton(if (en) "PIN" else "پین", null, if (method == "pin") NG.Teal else NG.Muted) {
                    method = "pin"; AppLock.setMethod("pin")
                }
                MiniButton(if (en) "Pattern" else "الگو", null, if (method == "pattern") NG.Teal else NG.Muted) {
                    method = "pattern"; AppLock.setMethod("pattern")
                }
            }
            Spacer(Modifier.height(10.dp))

            // راهنمای روشن: اثر انگشت به‌تنهایی روشن نمی‌شود
            if (!hasCode) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Fingerprint, null, tint = NG.Amber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        if (en) "Fingerprint needs a PIN or pattern first — set one below, then tap Fingerprint."
                        else "برای فعال شدن اثر انگشت، اول پین یا الگو بگذار؛ بعد دکمهٔ «اثر انگشت» را بزن.",
                        fontSize = 11.sp, color = NG.Amber, lineHeight = 16.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
            } else if (showCodeHint && method != "bio") {
                Text(
                    if (en) "PIN or pattern is set — now tap Fingerprint to turn it on."
                    else "پین یا الگو ثبت شد — حالا دکمهٔ «اثر انگشت» را بزن تا فعال شود.",
                    fontSize = 11.sp, color = NG.Teal, lineHeight = 16.sp
                )
                Spacer(Modifier.height(8.dp))
            }

            if (method == "bio") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Fingerprint, null, tint = NG.Teal, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (en) "The app opens with your fingerprint; your PIN or pattern still works as a backup."
                        else "برنامه با اثر انگشت باز می‌شود؛ پین یا الگوی قبلی‌ات هم به‌عنوان راه جایگزین کار می‌کند.",
                        fontSize = 11.5.sp, color = NG.Muted, modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    if (en) "Test fingerprint" else "آزمایش اثر انگشت",
                    icon = Icons.Filled.Fingerprint,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppLock.promptFingerprint(
                        ctx,
                        if (en) "Fingerprint works" else "اثر انگشت درست کار می‌کند",
                        onOk = { AppState.toast(if (en) "Fingerprint is working" else "اثر انگشت درست کار می‌کند") },
                        onFail = { }
                    )
                }
            } else if (method == "pin") {
                NgTextField(
                    value = pinDraft,
                    onValueChange = { pinDraft = it.filter(Char::isDigit).take(4) },
                    placeholder = if (en) "4-digit PIN" else "پین چهاررقمی",
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
                    ),
                    mono = true
                )
                Spacer(Modifier.height(6.dp))
                NgTextField(
                    value = pinConfirm,
                    onValueChange = { pinConfirm = it.filter(Char::isDigit).take(4) },
                    placeholder = if (en) "Repeat the PIN" else "پین را دوباره بزن",
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
                    ),
                    mono = true
                )
                Spacer(Modifier.height(8.dp))
                PrimaryButton(if (en) "Save PIN" else "ذخیرهٔ پین", modifier = Modifier.fillMaxWidth()) {
                    when {
                        pinDraft.length != 4 ->
                            AppState.toast(if (en) "PIN must be 4 digits" else "پین باید چهار رقم باشد")
                        pinDraft != pinConfirm ->
                            AppState.toast(if (en) "PINs do not match" else "دو پین یکسان نیستند")
                        else -> {
                            AppLock.setPin(pinDraft)
                            AppLock.setMethod("pin")
                            lockOn = true
                            pinDraft = ""
                            pinConfirm = ""
                            if (AppLock.biometricAvailable(ctx)) {
                                AppLock.setBiometric(true)
                                bioOn = true
                            }
                            AppState.toast(if (en) "PIN saved" else "پین ذخیره شد")
                        }
                    }
                }
            } else {
                Text(
                    if (patternFirst.isEmpty()) {
                        if (en) "Draw the pattern you want to use (at least 4 dots)."
                        else "الگویی که می‌خواهی را بکش (حداقل ۴ نقطه)."
                    } else {
                        if (en) "Draw the same pattern again to confirm."
                        else "همان الگو را دوباره بکش تا تأیید شود."
                    },
                    fontSize = 11.sp, color = NG.Muted
                )
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PatternLock(
                        error = false,
                        onDone = { seq ->
                            if (patternFirst.isEmpty()) {
                                patternFirst = seq
                                AppState.toast(if (en) "Draw it again" else "دوباره بکش")
                            } else if (patternFirst == seq) {
                                patternDraft = seq
                                AppLock.setPattern(seq)
                                AppLock.setMethod("pattern")
                                lockOn = true
                                patternFirst = ""
                                if (AppLock.biometricAvailable(ctx)) {
                                    AppLock.setBiometric(true)
                                    bioOn = true
                                }
                                AppState.toast(if (en) "Pattern saved" else "الگو ذخیره شد")
                            } else {
                                patternFirst = ""
                                AppState.toast(if (en) "Patterns do not match — start again" else "الگوها یکی نیستند — از اول بکش")
                            }
                        }
                    )
                }
                if (patternDraft.isNotEmpty()) {
                    Text(
                        if (en) "Pattern saved" else "الگو ذخیره شد",
                        fontSize = 11.sp, color = NG.Ok
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            SwitchRow(if (en) "Lock is on" else "قفل فعال است", lockOn) {
                if (!it) {
                    AppLock.setEnabled(false)
                    lockOn = false
                    bioOn = false
                } else if (AppLock.hasAnyLock()) {
                    AppLock.setEnabled(true)
                    lockOn = true
                } else {
                    lockOn = false
                    AppState.toast(if (en) "Set a PIN or pattern first" else "اول پین یا الگو بگذار")
                }
            }
            if (AppLock.hasAnyLock()) {
                Spacer(Modifier.height(6.dp))
                GhostButton(if (en) "Remove lock" else "حذف قفل", modifier = Modifier.fillMaxWidth(), danger = true) {
                    AppLock.clearAll()
                    lockOn = false
                    bioOn = false
                    patternFirst = ""
                    AppState.toast(if (en) "Lock removed" else "قفل برداشته شد")
                }
            }
            // در حالت «فقط اثر انگشت» همین روش قفل است؛ خاموش کردن این
            // سوییچ می‌توانست کاربر را با قفلِ بی‌رمز رها کند.
            if (method != "bio" && AppLock.biometricAvailable(ctx)) {
                Spacer(Modifier.height(8.dp))
                SwitchRow(if (en) "Fingerprint unlock" else "باز کردن با اثر انگشت", bioOn) {
                    if (it && !AppLock.hasAnyLock()) {
                        AppState.toast(if (en) "Set a PIN or pattern first" else "اول پین یا الگو بگذار")
                    } else {
                        bioOn = it
                        AppLock.setBiometric(it)
                    }
                }
            } else if (method != "bio") {
                Spacer(Modifier.height(6.dp))
                val reason = AppLock.biometricStatus(ctx)
                Text(
                    when (reason) {
                        AppLock.BioStatus.NOT_ENROLLED ->
                            if (en) "Add a fingerprint in Android settings, then come back here."
                            else "اول در تنظیمات اندروید اثر انگشت ثبت کن، بعد به اینجا برگرد."
                        AppLock.BioStatus.NO_LOCK ->
                            if (en) "Set a screen lock (PIN or pattern) on the phone first."
                            else "اول برای گوشی قفل صفحه (پین یا الگو) بگذار."
                        AppLock.BioStatus.NO_HARDWARE, AppLock.BioStatus.UNSUPPORTED ->
                            if (en) "This phone has no usable fingerprint sensor."
                            else "این گوشی حسگر اثر انگشت قابل استفاده ندارد."
                        else ->
                            if (en) "Fingerprint is not available." else "اثر انگشت در دسترس نیست."
                    },
                    fontSize = 10.sp, color = NG.Faint
                )
            }
        }

        // ---- امنیت ----
        NgCard(title = if (en) "Security" else "امنیت", icon = Icons.Filled.Shield) {
            var secure by remember { mutableStateOf(Prefs.secureScreen) }
            SwitchRow(if (en) "Screen protection" else "محافظت از صفحه", secure) {
                secure = it
                Prefs.secureScreen = it
                // بی‌درنگ روی پنجرهٔ فعلی اعمال می‌شود. قبلاً فقط صفحه دوباره
                // ساخته می‌شد و اگر قفل برنامه روشن بود پرچم قبلی می‌ماند؛
                // نتیجه این بود که با خاموش کردن این کلید هم عکس‌برداری باز نمی‌شد.
                (ctx as? top.netgozar.app.MainActivity)?.applySecureFlag()
                AppState.toast(
                    if (en) (if (it) "Screenshots are blocked" else "Screenshots are allowed")
                    else (if (it) "عکس‌برداری از برنامه مسدود شد" else "عکس‌برداری از برنامه آزاد شد")
                )
            }
            Text(
                if (en) "Stops screenshots and hides the app in the recents preview, so your subscription link and tunnel IP stay private. Turn it off to take screenshots anywhere in the app."
                else "از عکس‌برداری جلوگیری می‌کند و پیش‌نمایش برنامه در فهرست برنامه‌ها را پنهان می‌کند تا لینک اشتراک و IP تونل خصوصی بمانند. با خاموش کردن آن، از همهٔ صفحه‌های برنامه می‌توانید عکس بگیرید.",
                fontSize = 10.5.sp, color = NG.Faint
            )
            Spacer(Modifier.height(8.dp))
            HLine()
            Spacer(Modifier.height(8.dp))
            listOf(
                if (en) "All traffic is encrypted and only goes through your chosen server."
                else "همهٔ ترافیک رمزنگاری می‌شود و فقط از سرور انتخابی تو عبور می‌کند.",
                if (en) "Copied links are cleared from the clipboard after 90 seconds."
                else "لینک کپی‌شده بعد از ۹۰ ثانیه از کلیپ‌بورد پاک می‌شود.",
                if (en) "The app never stores your browsing history or the sites you visit."
                else "برنامه تاریخچهٔ مرور یا سایت‌های بازدیدشده را ذخیره نمی‌کند."
            ).forEach { line ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Icon(Icons.Filled.Check, null, tint = NG.Ok, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(line, fontSize = 10.8.sp, color = NG.Muted, lineHeight = 16.sp)
                }
            }
        }

        // ---- پشتیبانی و نگهداری ----
        // این کارت از تب «ابزارها» به تنظیمات منتقل شده و با راهنمای قبلی
        // همین صفحه یکی شده است تا هر چیز یک جای مشخص داشته باشد.
        var showBackup by remember { mutableStateOf(false) }
        var showRestore by remember { mutableStateOf(false) }
        var restoreText by remember { mutableStateOf("") }
        var backupText by remember { mutableStateOf("") }

        NgCard(title = if (en) "Support & maintenance" else "پشتیبانی و نگهداری", icon = Icons.Filled.SupportAgent) {
            SetRow(
                Icons.Filled.MenuBook,
                if (en) "Full app guide" else "راهنمای کامل برنامه",
                if (en) "Every tab, every button and common fixes"
                else "هر تب، هر دکمه و رفع مشکل‌های رایج"
            ) { onOpen(Page.HELP) }
            SetRow(
                Icons.Filled.SmartToy,
                if (en) "Support tickets" else "پشتیبانی و تیکت",
                if (en) "Send a message and see the reply" else "پیام بفرست و پاسخ را همین‌جا ببین"
            ) { onOpen(Page.SUPPORT) }
            SetRow(
                Icons.Filled.Speed,
                if (en) "Diagnostics & speed test" else "عیب‌یابی و تست سرعت",
                if (en) "Step-by-step check and a speed test" else "بررسی مرحله‌به‌مرحله و تست سرعت"
            ) { onOpen(Page.TOOLS) }
            SetRow(
                Icons.Filled.Article,
                if (en) "Logs" else "گزارش‌ها",
                if (en) "Recent app events" else "آخرین رویدادهای برنامه"
            ) { onOpen(Page.LOGS) }

            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                text = if (en) "Send network report to support" else "ارسال گزارش شبکه به پشتیبانی",
                icon = Icons.Filled.Send,
                modifier = Modifier.fillMaxWidth(),
                enabled = !ui.ticketBusy
            ) { AppState.sendNetworkReport() }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(
                    text = if (en) "Backup" else "پشتیبان‌گیری",
                    icon = Icons.Filled.Backup,
                    modifier = Modifier.weight(1f)
                ) {
                    backupText = NetTools.backup()
                    showBackup = true
                }
                GhostButton(
                    text = if (en) "Restore" else "بازیابی",
                    icon = Icons.Filled.Restore,
                    modifier = Modifier.weight(1f)
                ) { restoreText = ""; showRestore = true }
            }
            Spacer(Modifier.height(8.dp))
            GhostButton(
                text = if (en) "Send error report" else "ارسال گزارش خطا",
                icon = Icons.Filled.Warning,
                modifier = Modifier.fillMaxWidth()
            ) { AppState.sendErrorReport() }
            Spacer(Modifier.height(6.dp))
            Text(
                if (en) "The backup holds servers, groups, DNS and settings and stays on your phone."
                else "پشتیبان شامل سرورها، گروه‌ها، DNS و تنظیمات است و فقط روی گوشی خودت می‌ماند.",
                fontSize = 10.sp, color = NG.Faint
            )
        }

        if (showBackup) {
            AlertDialog(
                onDismissRequest = { showBackup = false },
                containerColor = NG.Surface2,
                titleContentColor = NG.Text,
                shape = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        if (en) "Settings backup" else "پشتیبان تنظیمات",
                        fontWeight = FontWeight.Bold, fontSize = 15.sp
                    )
                },
                text = {
                    Column {
                        Box(
                            Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(11.dp))
                                .background(NG.Void.copy(alpha = 0.55f))
                                .border(1.dp, NG.Line2, RoundedCornerShape(11.dp))
                                .padding(9.dp)
                        ) {
                            Text(
                                backupText,
                                style = Mono.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Normal),
                                color = NG.Muted
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        GhostButton(
                            text = if (en) "Copy backup text" else "کپی متن پشتیبان",
                            icon = Icons.Filled.ContentCopy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AppState.copyText(
                                ctx, backupText,
                                if (en) "Backup copied" else "پشتیبان کپی شد"
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showBackup = false }) {
                        Text(if (en) "Close" else "بستن", color = NG.Muted)
                    }
                }
            )
        }

        if (showRestore) {
            AlertDialog(
                onDismissRequest = { showRestore = false },
                containerColor = NG.Surface2,
                titleContentColor = NG.Text,
                shape = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        if (en) "Restore settings" else "بازیابی تنظیمات",
                        fontWeight = FontWeight.Bold, fontSize = 15.sp
                    )
                },
                text = {
                    Column {
                        NgTextField(
                            value = restoreText,
                            onValueChange = { restoreText = it },
                            placeholder = if (en) "Paste the backup text here" else "متن پشتیبان را اینجا بچسبان",
                            singleLine = false, minLines = 6, mono = true, fontSize = 9.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (en) "Current servers and settings will be replaced by the backup."
                            else "سرورها و تنظیمات فعلی با محتوای پشتیبان جایگزین می‌شوند.",
                            fontSize = 10.sp, color = NG.Amber
                        )
                    }
                },
                confirmButton = {
                    PrimaryButton(
                        text = if (en) "Restore" else "بازیابی",
                        enabled = restoreText.isNotBlank()
                    ) {
                        AppState.restoreBackup(restoreText)
                        showRestore = false
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRestore = false }) {
                        Text(if (en) "Cancel" else "انصراف", color = NG.Muted)
                    }
                }
            )
        }

        // ---- عیب‌یابی ----
        NgCard(title = if (en) "Diagnostics" else "عیب‌یابی", icon = Icons.Filled.Cloud) {
            Text(
                if (en) "Checks DNS, connection, the service, your server and the subscription link, step by step."
                else "DNS، اتصال، سرویس، سرور و لینک اشتراک را مرحله‌به‌مرحله بررسی می‌کند.",
                fontSize = 11.5.sp, color = NG.Muted
            )
            Spacer(Modifier.height(10.dp))
            GhostButton(
                text = if (ui.diagnosing) (if (en) "Checking…" else "در حال بررسی…")
                       else (if (en) "Run full check" else "شروع بررسی کامل"),
                icon = Icons.Filled.Cloud,
                modifier = Modifier.fillMaxWidth(),
                enabled = !ui.diagnosing
            ) { AppState.runDiagnostics() }

            ui.diag?.let { rep ->
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (rep.ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        null,
                        tint = if (rep.ok) NG.Ok else NG.Danger,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        rep.summary, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        color = if (rep.ok) NG.Ok else NG.Danger
                    )
                }
                Spacer(Modifier.height(6.dp))
                rep.steps.forEach { st ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Dot(if (st.ok) NG.Ok else NG.Danger, 6.dp)
                        Spacer(Modifier.width(7.dp))
                        Text(st.title, fontSize = 11.5.sp, color = NG.Text, modifier = Modifier.weight(1f))
                        Text(
                            st.detail, fontSize = 10.5.sp,
                            color = if (st.ok) NG.Muted else NG.Danger,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = if (en) "Send report to support" else "ارسال گزارش به پشتیبانی",
                    modifier = Modifier.fillMaxWidth()
                ) { AppState.sendErrorReport() }
            }
        }

        // ---- نسخهٔ برنامه ----
        Spacer(Modifier.height(6.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "NetGozar v" + BuildConfig.VERSION_NAME,
                style = Mono.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Normal),
                color = NG.Faint
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (en) "Anti-sanction client for Android" else "کلاینت تحریم‌شکن اندروید",
                fontSize = 9.5.sp, color = NG.Faint
            )
        }
        Spacer(Modifier.height(18.dp))
    }
}

/** ذخیره و اعمال فوری تم؛ فعالیت دوباره ساخته می‌شود تا نوار وضعیت هم هم‌رنگ شود */
/** ردیف ناوبری داخل کارت تنظیمات */
@Composable
private fun SetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 7.dp)
            .clip(shape)
            .background(NG.Glass)
            .border(1.dp, NG.Line, shape)
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))
                .background(NG.Teal.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = NG.Teal, modifier = Modifier.size(15.dp)) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NG.Text, maxLines = 1)
            Text(subtitle, fontSize = 10.5.sp, color = NG.Muted, maxLines = 1)
        }
        Icon(
            Icons.Filled.ChevronRight, contentDescription = null, tint = NG.Faint,
            modifier = Modifier.size(16.dp)
        )
    }
}

private fun applyTheme(mode: String, ctx: Context) {
    Prefs.themeMode = mode
    NgThemeState.mode = mode
    ctx.activity()?.recreate()
}

@Composable
private fun ThemePill(label: String, symbol: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .height(44.dp)
            .clip(shape)
            .background(
                if (selected) Brush.horizontalGradient(listOf(NG.Teal.copy(alpha = 0.22f), NG.Cyan.copy(alpha = 0.06f)))
                else Brush.horizontalGradient(listOf(NG.Glass, NG.Glass))
            )
            .border(1.dp, if (selected) NG.Teal.copy(alpha = 0.42f) else NG.Line2, shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(symbol, fontSize = 13.sp, color = if (selected) NG.Teal else NG.Faint)
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            color = if (selected) NG.Warm else NG.Muted, maxLines = 1)
    }
}

@Composable
private fun LangPill(label: String, code: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .height(44.dp)
            .clip(shape)
            .background(
                if (selected) Brush.horizontalGradient(listOf(NG.Teal.copy(alpha = 0.22f), NG.Cyan.copy(alpha = 0.06f)))
                else Brush.horizontalGradient(listOf(NG.Glass, NG.Glass))
            )
            .border(1.dp, if (selected) NG.Teal.copy(alpha = 0.42f) else NG.Line2, shape)
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (selected) NG.Teal.copy(alpha = 0.20f) else NG.Glass2),
            contentAlignment = Alignment.Center
        ) {
            Text(code, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                color = if (selected) NG.Teal else NG.Faint)
        }
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
            color = if (selected) NG.Warm else NG.Muted)
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NG.Glass)
            .border(1.dp, NG.Line, shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = NG.Text,
            modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = NG.OnAccent,
                checkedTrackColor = NG.Teal,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = NG.Muted,
                uncheckedTrackColor = NG.Line2,
                uncheckedBorderColor = NG.Line2
            )
        )
    }
}

private fun openUrl(ctx: Context, url: String) {
    try {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) { }
}
