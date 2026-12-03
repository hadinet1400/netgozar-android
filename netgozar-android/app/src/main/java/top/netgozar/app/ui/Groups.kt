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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang

/**
 * مدیریت گروه‌ها (از «بیشتر»).
 *
 * هر گروه یک کارت مستقل دارد: تعداد سرور، بهترین پینگ و دکمه‌های
 * گروهی (تست پینگ، اتصال به سریع‌ترین، ستاره‌دار کردن همه، تغییر نام و
 * حذف). سرورهای بدون گروه هم کارت جدا دارند تا هیچ سروری گم نشود.
 */
@Composable
fun GroupsScreen(ui: AppState.Ui) {
    val en = Lang.isEn()
    var editing by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<String?>(null) }
    var moveServer by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    // گروه‌های باز؛ پیش‌فرض همه بسته‌اند تا فهرست کوتاه بماند
    var open by remember { mutableStateOf(setOf<String>()) }

    // همهٔ گروه‌ها: تعریف‌شده + گروه‌هایی که سرور دارند
    val allGroups = (ui.groups + ui.servers.map { it.group }.filter { it.isNotBlank() }).distinct()
    val ungrouped = ui.servers.filter { it.group.isBlank() }
    val favoriteCount = ui.servers.count { it.favorite }

    fun bestPing(group: String): Long? =
        ui.servers.filter { it.group == group }
            .mapNotNull { ui.pings[it.id] }
            .filter { it > 0 }
            .minOrNull()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        // ---- خلاصه ----
        NgCard(title = tr("گروه‌ها", "Groups"), icon = Icons.Filled.Folder) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GroupStat(tr("گروه", "Groups"), "${allGroups.size}", NG.Teal, Modifier.weight(1f))
                GroupStat(tr("سرور", "Servers"), "${ui.servers.size}", NG.Blue, Modifier.weight(1f))
                GroupStat(tr("بدون گروه", "Ungrouped"), "${ungrouped.size}", NG.Muted, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                tr(
                    "گروه یعنی چند سرور با یک نام؛ با یک ضربه می‌توانی همهٔ سرورهای یک گروه را تست کنی یا به سریع‌ترینش وصل شوی.",
                    "A group is a set of servers under one name; one tap tests the whole group or connects to its fastest server."
                ),
                fontSize = 10.8.sp, color = NG.Faint, lineHeight = 16.sp
            )
            if (favoriteCount > 0) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, null, tint = NG.Amber, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        tr("$favoriteCount سرور ستاره‌دار همیشه بالای فهرست سرورها می‌آید",
                            "$favoriteCount starred servers always appear at the top"),
                        fontSize = 10.5.sp, color = NG.Amber
                    )
                }
            }
        }

        // ---- گروه تازه ----
        NgCard(title = tr("گروه تازه", "New group"), icon = Icons.Filled.Add) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    NgTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = tr("نام گروه…", "Group name…")
                    )
                }
                Spacer(Modifier.width(8.dp))
                MiniButton(tr("ساختن", "Create"), Icons.Filled.Add, NG.Teal) {
                    if (newName.isBlank()) {
                        AppState.toast(tr("نام گروه را بنویس", "Type a group name"))
                    } else {
                        AppState.createGroup(newName.trim())
                        newName = ""
                    }
                }
            }
        }

        // ---- گروه‌ها ----
        if (allGroups.isEmpty()) {
            NgCard(title = tr("هنوز گروهی نداری", "No groups yet")) {
                Text(
                    tr("با وارد کردن لینک اشتراک، گروه خودکار ساخته می‌شود. از دکمهٔ بالا هم می‌توانی گروه بسازی.",
                        "Importing a subscription creates a group automatically. You can also create one above."),
                    fontSize = 11.5.sp, color = NG.Faint, lineHeight = 17.sp
                )
            }
        }

        allGroups.forEach { g ->
            val servers = ui.servers.filter { it.group == g }
            val expanded = open.contains(g)
            val best = bestPing(g)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(NG.Surface2.copy(alpha = 0.65f))
                    .border(1.dp, NG.Line2, RoundedCornerShape(14.dp))
            ) {
                // سرتیتر گروه
                Row(
                    Modifier.fillMaxWidth()
                        .clickable { open = if (expanded) open - g else open + g }
                        .padding(start = 11.dp, end = 8.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Dot(if (servers.isEmpty()) NG.Faint else NG.Teal)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            g, fontSize = 13.sp, color = NG.Text, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            tr("${servers.size} سرور", "${servers.size} servers"),
                            fontSize = 10.5.sp, color = NG.Faint
                        )
                    }
                    if (best != null) {
                        NgTag("$best ms", if (best < 200) NG.Ok else if (best < 500) NG.Amber else NG.Danger)
                        Spacer(Modifier.width(6.dp))
                    }
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        null, tint = NG.Muted, modifier = Modifier.size(20.dp)
                    )
                }

                // دکمه‌های گروهی
                Row(
                    Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GroupAction(tr("پینگ", "Ping"), Icons.Filled.NetworkCheck, NG.Teal, Modifier.weight(1f)) {
                        if (servers.isEmpty()) AppState.toast(tr("این گروه سروری ندارد", "This group has no servers"))
                        else AppState.pingGroup(g)
                    }
                    GroupAction(tr("سریع‌ترین", "Fastest"), Icons.Filled.Speed, NG.Amber, Modifier.weight(1f)) {
                        if (servers.isEmpty()) AppState.toast(tr("این گروه سروری ندارد", "This group has no servers"))
                        else AppState.connectFastestInGroup(g)
                    }
                    GroupAction(tr("ستاره", "Star"), Icons.Filled.Star, NG.Amber, Modifier.weight(0.85f)) {
                        AppState.favoriteGroup(g, true)
                    }
                    GroupAction(tr("ویرایش", "Edit"), Icons.Filled.Edit, NG.Muted, Modifier.weight(0.9f)) {
                        editing = g; draft = g
                    }
                    GroupAction(tr("حذف", "Delete"), Icons.Filled.Delete, NG.Danger, Modifier.weight(0.85f)) {
                        deleting = g
                    }
                }

                // سرورهای گروه
                if (expanded) {
                    if (servers.isEmpty()) {
                        Text(
                            tr("سروری در این گروه نیست؛ از «بدون گروه» یکی را این‌جا بیاور.",
                                "No servers here; move one from the ungrouped list."),
                            fontSize = 10.8.sp, color = NG.Faint,
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                        )
                    } else {
                        Column(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 8.dp)) {
                            servers.forEach { s ->
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (s.favorite) {
                                        Icon(Icons.Filled.Star, null, tint = NG.Amber, modifier = Modifier.size(11.dp))
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        s.name.ifBlank { s.address },
                                        fontSize = 11.5.sp, color = NG.Text,
                                        modifier = Modifier.weight(1f), maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val p = ui.pings[s.id]
                                    if (p != null && p > 0) {
                                        Text("$p ms", fontSize = 10.sp, color = NG.Muted)
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    MiniButton(tr("جابه‌جایی", "Move"), null, NG.Muted) { moveServer = s.id }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ---- بدون گروه ----
        if (ungrouped.isNotEmpty()) {
            NgCard(title = tr("بدون گروه (${ungrouped.size})", "Ungrouped (${ungrouped.size})")) {
                ungrouped.forEach { s ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (s.favorite) {
                            Icon(Icons.Filled.Star, null, tint = NG.Amber, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            s.name.ifBlank { s.address },
                            fontSize = 11.5.sp, color = NG.Text,
                            modifier = Modifier.weight(1f), maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        MiniButton(tr("بردن به گروه", "Move to group"), null, NG.Teal) { moveServer = s.id }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
    }

    // ---- ویرایش نام گروه ----
    val editingName = editing
    if (editingName != null) {
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = NG.Surface2,
            shape = RoundedCornerShape(20.dp),
            title = { Text(tr("نام گروه", "Group name"), color = NG.Text, fontWeight = FontWeight.Bold) },
            text = {
                NgTextField(value = draft, onValueChange = { draft = it }, placeholder = tr("نام تازه…", "New name…"))
            },
            confirmButton = {
                PrimaryButton(tr("ذخیره", "Save")) {
                    if (draft.isNotBlank() && draft.trim() != editingName) {
                        AppState.renameGroup(editingName, draft.trim())
                    }
                    editing = null
                }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text(tr("انصراف", "Cancel"), color = NG.Muted) }
            }
        )
    }

    // ---- حذف گروه ----
    val delName = deleting
    if (delName != null) {
        val count = ui.servers.count { it.group == delName }
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = NG.Surface2,
            shape = RoundedCornerShape(20.dp),
            title = { Text(tr("حذف گروه", "Delete group"), color = NG.Text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    tr("گروه «$delName» حذف می‌شود و ${count} سرورش بدون گروه می‌مانند (پاک نمی‌شوند).",
                        "Group \"$delName\" is removed; its $count servers become ungrouped (they are not deleted)."),
                    fontSize = 12.sp, color = NG.Muted
                )
            },
            confirmButton = {
                PrimaryButton(tr("حذف", "Delete")) {
                    AppState.deleteGroup(delName)
                    deleting = null
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(tr("انصراف", "Cancel"), color = NG.Muted) }
            }
        )
    }

    // ---- جابه‌جایی سرور بین گروه‌ها ----
    val movingId = moveServer
    if (movingId != null) {
        val server = ui.servers.firstOrNull { it.id == movingId }
        AlertDialog(
            onDismissRequest = { moveServer = null },
            containerColor = NG.Surface2,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    tr("گروه سرور «${server?.name ?: ""}»", "Group for \"${server?.name ?: ""}\""),
                    color = NG.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp
                )
            },
            text = {
                Column {
                    GroupChoice(tr("بدون گروه", "No group"), server?.group.isNullOrBlank()) {
                        AppState.moveToGroup(movingId, ""); moveServer = null
                    }
                    allGroups.forEach { g ->
                        GroupChoice(g, server?.group == g) {
                            AppState.moveToGroup(movingId, g); moveServer = null
                        }
                    }
                    if (allGroups.isEmpty()) {
                        Text(
                            tr("هنوز گروهی نساخته‌ای.", "You have not created a group yet."),
                            fontSize = 11.sp, color = NG.Faint
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveServer = null }) { Text(tr("بستن", "Close"), color = NG.Muted) }
            }
        )
    }
}

/** یک عدد با برچسب، برای نوار خلاصه */
@Composable
private fun GroupStat(label: String, value: String, tone: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(11.dp))
            .background(NG.Void.copy(alpha = 0.45f))
            .border(1.dp, NG.Line2, RoundedCornerShape(11.dp))
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = tone)
        Text(label, fontSize = 9.8.sp, color = NG.Faint)
    }
}

/** دکمهٔ کوچک عملیات گروه با آیکون */
@Composable
private fun GroupAction(
    label: String,
    icon: ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(NG.Glass)
            .border(1.dp, NG.Line2, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 9.sp, color = NG.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun GroupChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(shape)
            .background(if (selected) NG.Teal.copy(alpha = 0.14f) else NG.Surface3)
            .border(1.dp, if (selected) NG.Teal.copy(alpha = 0.4f) else NG.Line2, shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Dot(if (selected) NG.Teal else NG.Faint, 8.dp)
        Spacer(Modifier.width(9.dp))
        Text(label, fontSize = 12.sp, color = if (selected) NG.Teal else NG.Text, maxLines = 1)
    }
}
