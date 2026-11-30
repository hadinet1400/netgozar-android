package top.netgozar.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.R
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.vpn.VpnState

@Composable
fun HomeScreen(
    ui: AppState.Ui,
    vpn: VpnState.Snapshot,
    onToggle: () -> Unit,
    onGoServers: () -> Unit
) {
    val connected = vpn.running
    val connecting = vpn.connecting
    val err = vpn.error

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))
        Text("NetGozar", fontSize = 26.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground)

        Spacer(Modifier.height(28.dp))

        Box(
            modifier = Modifier
                .size(190.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            if (connected) Color(0xFF2DD4BF) else Color(0xFF24344F),
                            if (connected) Color(0xFF0F766E) else Color(0xFF121C2E)
                        )
                    )
                )
                .clickable(enabled = !connecting) { onToggle() },
            contentAlignment = Alignment.Center
        ) {
            if (connecting) {
                CircularProgressIndicator(color = Color(0xFF2DD4BF), strokeWidth = 3.dp,
                    modifier = Modifier.size(64.dp))
            } else {
                Icon(
                    Icons.Filled.PowerSettingsNew, contentDescription = null,
                    tint = if (connected) Color(0xFF04231F) else Color(0xFF9FB3D1),
                    modifier = Modifier.size(78.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        val statusText = when {
            connecting -> stringResource(R.string.connecting)
            connected -> stringResource(R.string.connected)
            else -> stringResource(R.string.disconnected)
        }
        val statusColor = when {
            connecting -> MaterialTheme.colorScheme.secondary
            connected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(statusColor, 10)
            Spacer(Modifier.size(8.dp))
            Text(statusText, color = statusColor, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
        if (err.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(err, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, textAlign = TextAlign.Center)
        }

        Spacer(Modifier.height(24.dp))

        val srv = ui.servers.firstOrNull { it.id == ui.selectedId } ?: ui.servers.firstOrNull()
        SectionCard(title = srv?.name?.ifBlank { stringResource(R.string.servers) }) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                val s = srv
                Column(Modifier.weight(1f)) {
                    Text(
                        if (s == null) stringResource(R.string.no_servers)
                        else "${s.address}:${s.port}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (s != null) {
                        Spacer(Modifier.height(2.dp))
                        Text("${s.type.uppercase()} · ${s.network} · ${s.security}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
                Text(stringResource(R.string.nav_servers), color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onGoServers() })
            }
        }

        Spacer(Modifier.height(12.dp))

        if (connected || vpn.up > 0 || vpn.down > 0) {
            SectionCard(title = stringResource(R.string.session)) {
                LabelValue(stringResource(R.string.download), bytesText(vpn.down))
                LabelValue(stringResource(R.string.upload), bytesText(vpn.up))
            }
            Spacer(Modifier.height(12.dp))
        }

        PlanCard(ui)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun PlanCard(ui: AppState.Ui) {
    val plan = ui.plan
    val en = Lang.isEn()
    SectionCard(title = if (en) "My plan" else "اشتراک من") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    plan.active -> if (en) "Active" else "فعال"
                    ui.loadingPlan -> if (en) "Checking…" else "در حال بررسی…"
                    else -> if (en) "Guest" else "مهمان"
                },
                fontWeight = FontWeight.Bold,
                color = if (plan.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(onClick = { AppState.refreshPlan() }) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.refresh),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (plan.active) {
            Spacer(Modifier.height(6.dp))
            val pct = if (plan.percent > 0) plan.percent else 0
            LinearProgressIndicator(
                progress = { pct / 100f },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = if (pct >= 90) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (plan.total > 0) "${bytesText(plan.used)} / ${bytesText(plan.total)}"
                else (if (en) "Unlimited" else "نامحدود"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (plan.daysLeft >= 0) {
                LabelValue(if (en) "Days left" else "روز مانده", plan.daysLeft.toString())
            }
            if (plan.offline) {
                Text(if (en) "Offline — showing the last known figures" else "آفلاین — آخرین عدد ثبت‌شده",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary)
            }
        } else if (plan.reason.isNotBlank()) {
            Text(plan.reason, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
