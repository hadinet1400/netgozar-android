package top.netgozar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.R
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Notice
import top.netgozar.app.core.Prefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NoticesScreen(ui: AppState.Ui) {
    val en = Lang.isEn()
    val read = Prefs.readIds()

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.nav_notices), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (ui.unread > 0) {
                    TextButton(onClick = { AppState.markAllRead() }) {
                        Text(if (en) "Read all" else "خواندن همه", fontSize = 12.sp)
                    }
                }
                IconButton(onClick = { AppState.refreshNotices(manual = true) }) {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.refresh),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (ui.notices.isEmpty()) {
            EmptyBox(
                if (ui.noticesError.isNotBlank()) {
                    if (en) "Notices could not be loaded right now." else "در حال حاضر اعلانی در دسترس نیست."
                } else stringResource(R.string.no_notices)
            )
        } else {
            Spacer(Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(ui.notices, key = { it.id }) { n ->
                    NoticeCard(n, read = read.indexOf(n.id) >= 0, en = en)
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun NoticeCard(n: Notice, read: Boolean, en: Boolean) {
    val accent = when (n.severity) {
        "warning" -> Color(0xFFF59E0B)
        "danger", "error", "critical" -> Color(0xFFEF4444)
        "success" -> Color(0xFF34D399)
        else -> MaterialTheme.colorScheme.primary
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable { AppState.markRead(n.id) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(accent))
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!read) {
                        Dot(accent, 8)
                        Spacer(Modifier.size(8.dp))
                    }
                    Text(n.title(en), fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.weight(1f))
                    if (n.pinned) {
                        Text(if (en) "pin" else "سنجاق", fontSize = 10.sp, color = accent)
                    }
                }
                val body = n.body(en)
                if (body.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(body, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (n.createdAt > 0) {
                    Spacer(Modifier.height(8.dp))
                    val fmt = SimpleDateFormat("yyyy/MM/dd", Locale.US)
                    Text(fmt.format(Date(n.createdAt * 1000)), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
