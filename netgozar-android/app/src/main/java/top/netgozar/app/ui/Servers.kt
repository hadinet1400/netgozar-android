package top.netgozar.app.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.R
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Server

@Composable
fun ServersScreen(ui: AppState.Ui) {
    var showAdd by remember { mutableStateOf(false) }
    var linkText by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    val en = Lang.isEn()

    val list = ui.servers.filter {
        query.isBlank() ||
            it.name.contains(query, true) ||
            it.address.contains(query, true) ||
            it.type.contains(query, true) ||
            it.group.contains(query, true)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.weight(1f)) {
                NgTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = if (en) "Search servers…" else "جستجوی سرور…",
                    fontSize = 12.5.sp
                )
            }
            SquareAction(Icons.Filled.Refresh) { AppState.refreshSub() }
            SquareAction(Icons.Filled.NetworkCheck) { AppState.pingAll() }
            SquareAction(Icons.Filled.Add, accent = true) { showAdd = true }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (en) "${ui.servers.size} servers" else "${ui.servers.size} سرور",
                fontSize = 11.5.sp, color = NG.Muted, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
            if (ui.loadingSub) {
                CircularProgressIndicator(color = NG.Teal, strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
            }
        }

        if (list.isEmpty()) {
            Box(Modifier.padding(14.dp)) {
                EmptyBox(stringResource(R.string.no_servers))
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 14.dp, end = 14.dp, top = 6.dp, bottom = 18.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(list, key = { it.id }) { s ->
                    ServerRow(s, active = s.id == ui.selectedId, ping = ui.pings[s.id])
                }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = NG.Surface2,
            titleContentColor = NG.Text,
            textContentColor = NG.Muted,
            shape = RoundedCornerShape(20.dp),
            title = { Text(stringResource(R.string.add_server), fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column {
                    NgTextField(
                        value = linkText,
                        onValueChange = { linkText = it },
                        placeholder = "vless://… / vmess://… / trojan://… / ss://…",
                        singleLine = false,
                        minLines = 4,
                        mono = true,
                        fontSize = 11.5.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (en) "You can paste several links, one per line."
                        else "می‌توانی چند لینک را خط‌به‌خط بچسبانی.",
                        fontSize = 11.sp, color = NG.Faint
                    )
                }
            },
            confirmButton = {
                PrimaryButton(if (en) "Add" else "افزودن") {
                    AppState.addLinks(linkText)
                    linkText = ""
                    showAdd = false
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) {
                    Text(if (en) "Cancel" else "انصراف", color = NG.Muted)
                }
            }
        )
    }
}

@Composable
private fun SquareAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        Modifier
            .size(44.dp)
            .clip(shape)
            .background(if (accent) NG.Teal.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.03f))
            .border(1.dp, if (accent) NG.Teal.copy(alpha = 0.42f) else NG.Line2, shape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = if (accent) NG.Teal else NG.Muted,
            modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun ServerRow(s: Server, active: Boolean, ping: Long?) {
    val shape = RoundedCornerShape(15.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (active) Brush.linearGradient(listOf(NG.Ok.copy(alpha = 0.11f), NG.Surface.copy(alpha = 0.70f)))
                else Brush.linearGradient(listOf(NG.Surface2, NG.Surface.copy(alpha = 0.60f)))
            )
            .border(1.dp, if (active) NG.Ok.copy(alpha = 0.50f) else NG.Line, shape)
            .clickable { AppState.select(s.id) }
            .padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(NG.Void.copy(alpha = 0.55f))
                .border(1.dp, NG.Line, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                s.name.firstOrNull()?.uppercase() ?: s.type.take(1).uppercase(),
                fontWeight = FontWeight.Bold, fontSize = 15.sp,
                color = if (active) NG.Ok else NG.Teal
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    s.name.ifBlank { s.address },
                    fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NG.Text,
                    maxLines = 1, modifier = Modifier.weight(1f, fill = false)
                )
                if (s.favorite) {
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.Filled.Star, contentDescription = null, tint = NG.Amber,
                        modifier = Modifier.size(13.dp))
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "${s.address}:${s.port}",
                style = Mono.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Normal),
                color = NG.Muted, maxLines = 1
            )
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                NgTag(s.type.uppercase(), NG.Blue)
                NgTag(s.network.uppercase(), NG.Muted)
                if (s.security != "none") NgTag(s.security.uppercase(), NG.Violet)
                PingMetric(ping)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SmallIcon(Icons.Filled.StarBorder, if (s.favorite) NG.Amber else NG.Faint) {
                AppState.toggleFavorite(s.id)
            }
            SmallIcon(Icons.Filled.Delete, NG.Faint) { AppState.deleteServer(s.id) }
        }
    }
}

@Composable
private fun PingMetric(ping: Long?) {
    if (ping == null) return
    val (color, text) = when {
        ping < 0 -> NG.Faint to "—"
        ping < 200 -> NG.Ok to "$ping ms"
        ping < 500 -> NG.Amber to "$ping ms"
        else -> NG.Danger to "$ping ms"
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(NG.Void.copy(alpha = 0.55f))
            .border(1.dp, color.copy(alpha = 0.30f), RoundedCornerShape(9.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(text, style = Mono.copy(fontSize = 10.sp), color = color)
    }
}

@Composable
private fun SmallIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
    }
}
