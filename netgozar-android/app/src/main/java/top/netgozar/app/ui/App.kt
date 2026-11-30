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
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VpnKey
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.BuildConfig
import top.netgozar.app.R
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.vpn.VpnState

private data class Tab(val icon: ImageVector, val label: Int, val crumb: String, val eyebrow: Int, val badge: Boolean = false)

@Composable
fun NetGozarApp(onToggleVpn: () -> Unit) {
    val ui by AppState.flow.collectAsState()
    val vpn by VpnState.flow.collectAsState()
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(0) }
    val snack = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { AppState.boot() }
    LaunchedEffect(ui.busy) {
        val msg = ui.busy
        if (msg.isNotEmpty()) {
            AppState.clearToast()
            snack.showSnackbar(msg)
        }
    }

    val tabs = listOf(
        Tab(Icons.Filled.Home, R.string.nav_home, "DASHBOARD", R.string.nav_home),
        Tab(Icons.Filled.Dns, R.string.nav_servers, "SERVERS", R.string.nav_servers),
        Tab(Icons.Filled.VpnKey, R.string.nav_account, "ACCOUNT", R.string.nav_account),
        Tab(Icons.Filled.Notifications, R.string.nav_notices, "NOTICES", R.string.nav_notices, badge = true),
        Tab(Icons.Filled.Settings, R.string.nav_settings, "SETTINGS", R.string.nav_settings)
    )
    val current = tabs[tab]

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
            topBar = { TopBar(ui, vpn, current, onLanguage = {
                AppState.setLang(if (Lang.isEn()) "fa" else "en")
                (ctx as? android.app.Activity)?.recreate()
            }) },
            bottomBar = { BottomNav(tabs, tab, ui.unread) { tab = it } }
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                when (tab) {
                    0 -> HomeScreen(ui, vpn, onToggleVpn, onGoServers = { tab = 1 })
                    1 -> ServersScreen(ui)
                    2 -> AccountScreen(ui)
                    3 -> NoticesScreen(ui)
                    else -> SettingsScreen(ui)
                }
            }
        }
    }
}

@Composable
private fun TopBar(ui: AppState.Ui, vpn: VpnState.Snapshot, tab: Tab, onLanguage: () -> Unit) {
    val en = Lang.isEn()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Column(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(NG.Bg.copy(alpha = 0.98f), NG.Bg.copy(alpha = 0.90f), Color.Transparent)
                )
            )
            .padding(top = statusTop + 10.dp, start = 14.dp, end = 14.dp, bottom = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(38.dp)
                    .shadow(10.dp, RoundedCornerShape(12.dp), ambientColor = NG.Cyan.copy(alpha = 0.5f),
                        spotColor = NG.Cyan.copy(alpha = 0.5f))
                    .clip(RoundedCornerShape(12.dp))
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
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text("NetGozar", fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = NG.Text)
                Text(
                    "v" + BuildConfig.VERSION_NAME,
                    style = Mono.copy(fontSize = 10.sp, fontWeight = FontWeight.Normal),
                    color = NG.Faint
                )
            }
            IconButtonBox(null, onClick = onLanguage) {
                Text(if (en) "EN" else "FA", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NG.Muted,
                    modifier = Modifier.align(Alignment.Center))
            }
            Spacer(Modifier.width(8.dp))
            IconButtonBox(Icons.Filled.Refresh, onClick = {
                AppState.refreshPlan(quiet = true)
                AppState.refreshNotices(manual = false)
            })
        }

        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tab.crumb, style = Mono.copy(fontSize = 9.5.sp, letterSpacing = 1.4.sp), color = NG.Teal)
                Text(stringResource(tab.eyebrow), style = MaterialTheme.typography.titleLarge, color = NG.Text)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    ui.plan.active -> StatusChip(if (en) "Active" else "فعال", NG.Ok)
                    else -> StatusChip(if (en) "Guest" else "مهمان", NG.Faint)
                }
                when {
                    vpn.running -> StatusChip(if (en) "On" else "وصل", NG.Ok,
                        icon = Icons.Filled.PowerSettingsNew)
                    vpn.connecting -> StatusChip(if (en) "…" else "…", NG.Amber)
                    else -> StatusChip(if (en) "Off" else "قطع", NG.Faint)
                }
            }
        }
    }
}

@Composable
private fun IconButtonBox(
    icon: ImageVector?,
    onClick: () -> Unit = {},
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {}
) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        Modifier
            .size(38.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.03f))
            .border(1.dp, NG.Line2, shape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = NG.Muted, modifier = Modifier.size(18.dp))
        content()
    }
}

@Composable
private fun BottomNav(tabs: List<Tab>, selected: Int, unread: Int, onSelect: (Int) -> Unit) {
    val navPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color.Transparent, NG.Bg.copy(alpha = 0.96f)))
            )
    ) {
        HLine()
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 7.dp)
                .padding(bottom = navPad + 7.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { i, t ->
                val active = i == selected
                val fg by animateColorAsState(if (active) NG.Warm else NG.Muted, label = "navFg")
                val shape = RoundedCornerShape(12.dp)
                Column(
                    Modifier
                        .weight(1f)
                        .clip(shape)
                        .then(
                            if (active) Modifier
                                .border(1.dp, NG.Teal.copy(alpha = 0.42f), shape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(NG.Teal.copy(alpha = 0.22f), NG.Cyan.copy(alpha = 0.05f), Color.Transparent)
                                    )
                                )
                            else Modifier
                        )
                        .clickable { onSelect(i) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            t.icon, contentDescription = null,
                            tint = if (active) NG.Teal else fg,
                            modifier = Modifier.size(21.dp)
                        )
                        if (t.badge && unread > 0) {
                            Box(
                                Modifier
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(NG.Blue.copy(alpha = 0.24f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("$unread", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = NG.Blue)
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        stringResource(t.label),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
