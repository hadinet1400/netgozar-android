package top.netgozar.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import top.netgozar.app.R
import top.netgozar.app.core.AppState
import top.netgozar.app.vpn.VpnState

private data class Tab(val icon: ImageVector, val label: Int, val badge: Boolean = false)

@Composable
fun NetGozarApp(onToggleVpn: () -> Unit) {
    val ui by AppState.flow.collectAsState()
    val vpn by VpnState.flow.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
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
        Tab(Icons.Filled.Home, R.string.nav_home),
        Tab(Icons.Filled.Dns, R.string.nav_servers),
        Tab(Icons.Filled.Person, R.string.nav_account),
        Tab(Icons.Filled.Notifications, R.string.nav_notices, badge = true),
        Tab(Icons.Filled.Settings, R.string.nav_settings)
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = {
                            if (t.badge && ui.unread > 0) {
                                BadgedBox(badge = { Badge { Text(ui.unread.toString()) } }) {
                                    Icon(t.icon, contentDescription = null)
                                }
                            } else Icon(t.icon, contentDescription = null)
                        },
                        label = { Text(stringResource(t.label)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            }
        }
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
