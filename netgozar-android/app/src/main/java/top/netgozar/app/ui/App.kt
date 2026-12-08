package top.netgozar.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.BuildConfig
import top.netgozar.app.R
import top.netgozar.app.core.AppLock
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Prefs
import top.netgozar.app.vpn.VpnState

/** صفحه‌های اصلی (زبانهٔ پایین) و صفحه‌های زیرمجموعه */
enum class Page(val crumb: String, val titleFa: String, val titleEn: String) {
    HOME("DASHBOARD", "خانه", "Home"),
    SERVERS("SERVERS", "سرورها", "Servers"),
    SHOP("TOOLS", "ابزارها", "Tools"),
    SIGNAL("SIGNAL", "سیگنال", "Signal"),
    NOTICES("NOTICES", "اعلان‌ها", "Notices"),
    MORE("MORE", "بیشتر", "More"),
    DNS("DNS", "DNS", "DNS"),
    ROUTING("ROUTING", "مسیریابی", "Routing"),
    GAME("GAME MODE", "حالت بازی", "Game mode"),
    TOOLS("DIAGNOSTICS", "عیب‌یابی", "Diagnostics"),
    LOGS("LOGS", "گزارش‌ها", "Logs"),
    SETTINGS("SETTINGS", "تنظیمات", "Settings"),
    ABOUT("ABOUT", "درباره", "About"),
    LEGAL("LEGAL", "اطلاعات حقوقی", "Legal"),
    GROUPS("GROUPS", "گروه‌ها", "Groups"),
    SANCTION("SANCTION", "سایت‌های تحریمی", "Blocked sites"),
    APPS("APPS", "برنامه‌ها", "Apps"),
    SUPPORT("SUPPORT", "پشتیبانی", "Support"),
    HELP("HELP", "راهنما", "Guide"),
    DOMAIN("DOMAIN", "بررسی دامنه", "Domain check"),
    DOWNLOAD("DOWNLOAD", "دانلود امن", "Safe download"),
    DOWNLOADER("DOWNLOADER", "دانلودر", "Downloader"),
    WIFI("WIFI", "آنالیز وای‌فای", "Wi-Fi analyzer"),
    DEVICE("DEVICE", "اطلاعات دستگاه", "Device info");

    val title: String get() = if (Lang.isEn()) titleEn else titleFa
    val main: Boolean get() = this == HOME || this == SERVERS || this == SHOP || this == SIGNAL || this == MORE
}

private data class Tab(val page: Page, val icon: ImageVector, val label: Int)

@Composable
fun NetGozarApp(onToggleVpn: () -> Unit, onToggleDnsOnly: () -> Unit = onToggleVpn) {
    val ui by AppState.flow.collectAsState()
    val vpn by VpnState.flow.collectAsState()
    val ctx = LocalContext.current
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    // تاریخچهٔ صفحه‌ها برای دکمهٔ برگشت گوشی
    var stack by rememberSaveable { mutableStateOf(listOf<String>()) }
    var lastBackAt by remember { mutableStateOf(0L) }

    fun go(target: Page) {
        if (target == page) return
        stack = (stack + page.name).takeLast(30)
        page = target
    }

    // true یعنی برگشت انجام شد؛ false یعنی در خانه هستیم
    fun back(): Boolean {
        if (stack.isNotEmpty()) {
            val prev = stack.last()
            stack = stack.dropLast(1)
            page = runCatching { Page.valueOf(prev) }.getOrDefault(Page.HOME)
            return true
        }
        if (page != Page.HOME) { page = Page.HOME; return true }
        return false
    }

    // دکمهٔ برگشت سیستم: اول مرحلهٔ قبل، و فقط با دو بار زدن از برنامه خارج می‌شود
    androidx.activity.compose.BackHandler(enabled = true) {
        if (!back()) {
            val now = System.currentTimeMillis()
            if (now - lastBackAt < 2000) {
                (ctx as? android.app.Activity)?.finish()
            } else {
                lastBackAt = now
                AppState.toast(if (Lang.isEn()) "Press back again to exit" else "برای خروج دوباره برگشت را بزن")
            }
        }
    }
    val snack = remember { SnackbarHostState() }
    // موقعیت اسکرول هر صفحه جدا نگه داشته می‌شود تا با برگشت، از همان‌جا ادامه پیدا کند
    val pageStates = androidx.compose.runtime.saveable.rememberSaveableStateHolder()

    // صفحه‌های گزارش و عیب‌یابی برای فرستادن به پشتیبانی‌اند؛ فقط همان‌ها
    // اجازهٔ عکس‌برداری دارند و بقیهٔ برنامه با FLAG_SECURE محافظت می‌شود.
    LaunchedEffect(page) {
        val allowShot = page == Page.LOGS || page == Page.TOOLS || page == Page.SUPPORT || page == Page.SIGNAL
        top.netgozar.app.core.ScreenGuard.setPageAllows(allowShot)
        (ctx as? top.netgozar.app.MainActivity)?.applySecureFlag()
    }

    // با هر وصل/قطع شدن، IP تونل دوباره خوانده می‌شود
    LaunchedEffect(vpn.running, vpn.dnsOnly) { AppState.onTunnelChanged(vpn.running && !vpn.dnsOnly) }
    // تا وقتی تونل وصل است، IP خروجی هر ۳۰ ثانیه خودکار بروز می‌شود
    // (در حالت بدون سرور، IP خروجی عوض نمی‌شود و لازم نیست)
    LaunchedEffect(vpn.running, vpn.dnsOnly) {
        if (!vpn.running || vpn.dnsOnly) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(30_000)
            AppState.refreshTunnelIp()
        }
    }
    LaunchedEffect(ui.busy) {
        val msg = ui.busy
        if (msg.isNotEmpty()) {
            AppState.clearToast()
            snack.showSnackbar(msg)
        }
    }

    val tabs = listOf(
        Tab(Page.HOME, Icons.Filled.Home, R.string.nav_home),
        Tab(Page.SERVERS, Icons.Filled.Dns, R.string.nav_servers),
        Tab(Page.SHOP, Icons.Filled.Build, R.string.nav_tools),
        Tab(Page.SIGNAL, Icons.Filled.SignalCellularAlt, R.string.nav_signal),
        Tab(Page.MORE, Icons.Filled.MoreHoriz, R.string.more)
    )

    // داده‌های برنامه حتی پیش از پایان خوش‌آمدگویی بارگذاری می‌شوند
    LaunchedEffect(Unit) { AppState.boot() }

    // خوش‌آمدگویی اولین اجرا: زبان، تم و راهنمای کوتاه قابلیت‌ها
    var onboarded by remember { mutableStateOf(Prefs.onboarded) }
    if (!onboarded) {
        OnboardingScreen(onDone = { onboarded = true })
        return
    }

    // قفل برنامه: تا کاربر باز نکند، رابط نمایش داده نمی‌شود.
    // پین، الگو و اثر انگشت هر سه پشتیبانی می‌شوند و با برگشت از پس‌زمینه
    // دوباره قفل اعمال می‌شود.
    val lockedState by top.netgozar.app.core.LockState.locked.collectAsState()
    if (lockedState) {
        AuroraBackdrop()
        LockScreen(onUnlocked = { top.netgozar.app.core.LockState.unlock() })
        return
    }

    Box(Modifier.fillMaxSize()) {
        AuroraBackdrop()

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(snack) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = NG.Surface3,
                        contentColor = NG.Text,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            topBar = {
                TopBar(
                    ui, vpn, page,
                    onBack = { back() },
                    onLanguage = {
                        AppState.setLang(if (Lang.isEn()) "fa" else "en")
                        (ctx as? android.app.Activity)?.recreate()
                    },
                    onNotices = { go(Page.NOTICES) }
                )
            },
            bottomBar = {
                BottomNav(tabs, page, ui.unread) { go(it) }
            }
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                pageStates.SaveableStateProvider(page.name) {
                when (page) {
                    Page.HOME -> HomeScreen(
                        ui, vpn, onToggleVpn,
                        onGoServers = { go(Page.SERVERS) },
                        onToggleDnsOnly = onToggleDnsOnly
                    )
                    Page.SERVERS -> ServersScreen(ui)
                    Page.SHOP -> ShopScreen(ui, onOpen = { go(it) })
                    Page.SIGNAL -> SignalScreen()
                    Page.NOTICES -> NoticesScreen(ui)
                    Page.MORE -> MoreScreen(ui) { go(it) }
                    Page.DNS -> DnsScreen(ui)
                    Page.ROUTING -> RoutingScreen(ui)
                    Page.GAME -> GameScreen(ui)
                    Page.TOOLS -> ToolsScreen(ui)
                    Page.LOGS -> LogsScreen(ui)
                    Page.SETTINGS -> SettingsScreen(ui, onOpen = { go(it) })
                    Page.ABOUT -> AboutScreen(ui, onOpen = { go(it) })
                    Page.LEGAL -> LegalScreen(ui)
                    Page.GROUPS -> GroupsScreen(ui)
                    Page.SANCTION -> SanctionScreen(ui)
                    Page.APPS -> AppsScreen()
                    Page.SUPPORT -> SupportScreen(ui)
                    Page.HELP -> HelpScreen(ui)
                    Page.DOMAIN -> DomainScreen(ui, onToggleVpn)
                    Page.DOWNLOAD -> DownloadScreen(ui, onToggleVpn)
                    Page.DOWNLOADER -> DownloaderScreen()
                    Page.WIFI -> WifiScreen()
                    Page.DEVICE -> DeviceScreen()
                }
                }
            }
        }
    }
}

@Composable
private fun TopBar(
    ui: AppState.Ui,
    vpn: VpnState.Snapshot,
    page: Page,
    onBack: () -> Unit,
    onLanguage: () -> Unit,
    onNotices: () -> Unit
) {
    val en = Lang.isEn()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val sub = !page.main && page != Page.NOTICES

    // هدر یک‌ردیفه و کوتاه: عنوان صفحه پایین در منوها دیده می‌شود و
    // تکرار آن در بالا فقط فضا می‌گرفت.
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(NG.Bg.copy(alpha = 0.98f), NG.Bg.copy(alpha = 0.90f), Color.Transparent)
                )
            )
            .padding(top = statusTop + 4.dp, start = 12.dp, end = 12.dp, bottom = 2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (sub) {
                SquareIcon(Icons.Filled.ArrowBack, size = 34.dp) { onBack() }
                Spacer(Modifier.width(9.dp))
            } else {
                Box(
                    Modifier
                        .size(32.dp)
                        .shadow(8.dp, RoundedCornerShape(10.dp), ambientColor = NG.Cyan.copy(alpha = 0.45f),
                            spotColor = NG.Cyan.copy(alpha = 0.45f))
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(listOf(NG.Teal, NG.Cyan, NG.Blue))),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.logo),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.width(9.dp))
            }
            Text(
                "NetGozar",
                fontWeight = FontWeight.Bold, fontSize = 15.sp, color = NG.Text,
                maxLines = 1, modifier = Modifier.weight(1f)
            )
            if (!sub) {
                when {
                    vpn.running -> StatusChip(if (en) "On" else "وصل", NG.Ok, compact = true)
                    vpn.connecting -> StatusChip("…", NG.Amber, compact = true)
                    else -> StatusChip(if (en) "Off" else "قطع", NG.Faint, compact = true)
                }
                Spacer(Modifier.width(7.dp))
                SquareIcon(Icons.Filled.Notifications, badge = ui.unread, size = 34.dp) { onNotices() }
                Spacer(Modifier.width(6.dp))
            }
            SquareIcon(null, label = if (en) "EN" else "FA", onClick = onLanguage, size = 34.dp)
        }
    }
}

@Composable
private fun SquareIcon(
    icon: ImageVector?,
    badge: Int = 0,
    label: String? = null,
    size: androidx.compose.ui.unit.Dp = 38.dp,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(if (size < 36.dp) 10.dp else 11.dp)
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .background(NG.Glass)
            .border(1.dp, NG.Line2, shape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = NG.Muted, modifier = Modifier.size(17.dp))
        if (label != null) Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = NG.Muted)
        if (badge > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(NG.Blue),
                contentAlignment = Alignment.Center
            ) {
                Text("$badge", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun BottomNav(tabs: List<Tab>, current: Page, unread: Int, onSelect: (Page) -> Unit) {
    val navPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, NG.Bg.copy(alpha = 0.96f))))
    ) {
        HLine()
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, top = 6.dp)
                .padding(bottom = navPad + 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { t ->
                val selected = current == t.page || (t.page == Page.MORE && !current.main)
                val fg by animateColorAsState(if (selected) NG.Warm else NG.Muted, label = "navFg")
                val shape = RoundedCornerShape(12.dp)
                Column(
                    Modifier
                        .weight(1f)
                        .clip(shape)
                        .then(
                            if (selected) Modifier
                                .border(1.dp, NG.Teal.copy(alpha = 0.42f), shape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(NG.Teal.copy(alpha = 0.22f), NG.Cyan.copy(alpha = 0.05f), Color.Transparent)
                                    )
                                )
                            else Modifier
                        )
                        .clickable { onSelect(t.page) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            t.icon, contentDescription = null,
                            tint = if (selected) NG.Teal else fg,
                            modifier = Modifier.size(20.dp)
                        )
                        if (t.page == Page.NOTICES && unread > 0) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(NG.Danger))
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        stringResource(t.label),
                        fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1
                    )
                }
            }
        }
    }
}
