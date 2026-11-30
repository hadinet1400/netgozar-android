package top.netgozar.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    val en = Lang.isEn()

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.servers), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Row {
                IconButton(onClick = { AppState.refreshSub() }) {
                    if (ui.loadingSub) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.refresh),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { AppState.pingAll() }) {
                    if (ui.pinging) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Filled.NetworkCheck, contentDescription = stringResource(R.string.test_all),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { showAdd = true }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_server),
                        tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (ui.servers.isEmpty()) {
            EmptyBox(stringResource(R.string.no_servers))
        } else {
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ui.servers, key = { it.id }) { s ->
                    ServerRow(s, selected = s.id == ui.selectedId, ping = ui.pings[s.id])
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(stringResource(R.string.add_server)) },
            text = {
                OutlinedTextField(
                    value = linkText,
                    onValueChange = { linkText = it },
                    label = { Text(stringResource(R.string.paste_link)) },
                    minLines = 4, maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    AppState.addLinks(linkText)
                    linkText = ""
                    showAdd = false
                }) { Text(if (en) "Add" else "افزودن") }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text(if (en) "Cancel" else "انصراف") }
            }
        )
    }
}

@Composable
private fun ServerRow(s: Server, selected: Boolean, ping: Long?) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { AppState.select(s.id) },
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Dot(
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                10
            )
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s.name.ifBlank { s.address }, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                Text(s.address + ":" + s.port, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            PingChip(ping)
            IconButton(onClick = { AppState.toggleFavorite(s.id) }) {
                Icon(
                    if (s.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = stringResource(R.string.favorite),
                    tint = if (s.favorite) Color(0xFFFACC15) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = { AppState.deleteServer(s.id) }) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun PingChip(ping: Long?) {
    if (ping == null) return
    val (color, text) = when {
        ping < 0 -> MaterialTheme.colorScheme.onSurfaceVariant to "—"
        ping < 200 -> Color(0xFF34D399) to "$ping ms"
        ping < 500 -> Color(0xFFFBBF24) to "$ping ms"
        else -> Color(0xFFF87171) to "$ping ms"
    }
    AssistChip(
        onClick = { },
        label = { Text(text, fontSize = 11.sp, color = color) },
        enabled = false
    )
}
