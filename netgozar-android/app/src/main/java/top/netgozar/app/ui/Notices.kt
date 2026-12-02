package top.netgozar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp, top = 2.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (ui.unread > 0) {
                    if (en) "${ui.unread} unread" else "${ui.unread} خوانده‌نشده"
                } else {
                    if (en) "All read" else "همه خوانده شده"
                },
                fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = NG.Muted
            )
            Spacer(Modifier.weight(1f))
            if (ui.unread > 0) {
                MiniButton(if (en) "Read all" else "خواندن همه", Icons.Filled.DoneAll) {
                    AppState.markAllRead()
                }
                Spacer(Modifier.width(8.dp))
            }
            MiniButton(stringResource(R.string.refresh), Icons.Filled.Refresh) {
                AppState.refreshNotices(manual = true)
            }
        }

        if (ui.notices.isEmpty()) {
            Box(Modifier.padding(14.dp)) {
                EmptyBox(
                    if (ui.noticesError.isNotBlank()) {
                        if (en) "Notices could not be loaded right now." else "در حال حاضر اعلانی در دسترس نیست."
                    } else stringResource(R.string.no_notices)
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 14.dp, end = 14.dp, top = 2.dp, bottom = 18.dp
                ),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(ui.notices, key = { it.id }) { n ->
                    NoticeCard(n, read = read.contains(n.id), en = en)
                }
            }
        }
    }
}

@Composable
private fun NoticeCard(n: Notice, read: Boolean, en: Boolean) {
    val accent = when (n.severity) {
        "warning", "warn" -> NG.Amber
        "danger", "error", "critical" -> NG.Danger
        "success" -> NG.Ok
        else -> NG.Cyan
    }
    val shape = RoundedCornerShape(15.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
            .clip(shape)
            .background(Brush.linearGradient(listOf(NG.Surface2, NG.Surface.copy(alpha = 0.70f))))
            .border(1.dp, NG.Line, shape)
            .clickable { AppState.markRead(n.id) }
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .width(3.dp)
                .background(accent)
        )
        Column(Modifier.padding(start = 13.dp, end = 13.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!read) {
                    Dot(accent, 7.dp)
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    n.title(en),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = NG.Text,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 2
                )
                Spacer(Modifier.weight(1f))
                if (n.pinned) NgTag(if (en) "PINNED" else "سنجاق", NG.Amber)
                if (n.kind == "image" || n.kind == "video") {
                    Spacer(Modifier.width(5.dp))
                    NgTag(n.kind.uppercase(), NG.Violet)
                }
            }
            val body = n.body(en)
            if (body.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(body, fontSize = 12.5.sp, color = NG.Muted)
            }
            // سرورهایی که همراه این اعلان آمده‌اند: با یک دکمه اضافه و وصل می‌شوند
            if (n.links.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        text = tr("افزودن ${n.links.size} سرور و اتصال", "Add ${n.links.size} servers and connect"),
                        icon = Icons.Filled.PowerSettingsNew,
                        modifier = Modifier.weight(1f)
                    ) {
                        val added = AppState.addNoticeServers(n)
                        AppState.toast(
                            if (en) "$added servers added from this notice"
                            else "$added سرور از این اعلان اضافه شد"
                        )
                    }
                }
            }
            if (n.createdAt > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(n.createdAt * 1000)),
                    style = Mono.copy(fontSize = 10.sp, fontWeight = FontWeight.Normal),
                    color = NG.Faint
                )
            }
        }
    }
}
