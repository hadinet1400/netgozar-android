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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Prefs

/**
 * مدیریت گروه‌ها: همهٔ گروه‌ها در یک صفحه، با ویرایش نام، حذف
 * و جابه‌جایی سرورها بین گروه‌ها.
 */
@Composable
fun GroupsScreen(ui: AppState.Ui) {
    val en = Lang.isEn()
    var editing by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<String?>(null) }
    var moveServer by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }

    // همهٔ گروه‌ها: تعریف‌شده + گروه‌هایی که سرور دارند
    val allGroups = (ui.groups + ui.servers.map { it.group }.filter { it.isNotBlank() }).distinct()
    val ungrouped = ui.servers.filter { it.group.isBlank() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        NgCard(title = tr("گروه تازه", "New group"), icon = Icons.Filled.Folder) {
            NgTextField(
                value = newName,
                onValueChange = { newName = it },
                placeholder = tr("نام گروه…", "Group name…")
            )
            Spacer(Modifier.height(8.dp))
            PrimaryButton(tr("ساختن گروه", "Create group"), modifier = Modifier.fillMaxWidth()) {
                if (newName.isBlank()) {
                    AppState.toast(tr("نام گروه را بنویس", "Type a group name"))
                } else {
                    AppState.createGroup(newName.trim())
                    newName = ""
                }
            }
        }

        NgCard(title = tr("${allGroups.size} گروه", "${allGroups.size} groups")) {
            if (allGroups.isEmpty()) {
                Text(
                    tr("هنوز گروهی نداری. با وارد کردن لینک اشتراک، خودکار ساخته می‌شود.",
                        "No groups yet. Importing a subscription creates one automatically."),
                    fontSize = 11.5.sp, color = NG.Faint
                )
            }
            allGroups.forEach { g ->
                val count = ui.servers.count { it.group == g }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 7.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NG.Surface2.copy(alpha = 0.7f))
                        .border(1.dp, NG.Line2, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Dot(if (count > 0) NG.Teal else NG.Faint)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g, fontSize = 12.5.sp, color = NG.Text, fontWeight = FontWeight.Bold)
                            Text(
                                if (en) "$count servers" else "$count سرور",
                                fontSize = 10.5.sp, color = NG.Faint
                            )
                        }
                        MiniButton(tr("ویرایش", "Edit"), Icons.Filled.Edit, NG.Teal) {
                            editing = g; draft = g
                        }
                        Spacer(Modifier.width(6.dp))
                        MiniButton(tr("حذف", "Delete"), Icons.Filled.Delete, NG.Danger) { deleting = g }
                    }
                    // سرورهای داخل گروه با دکمهٔ جابه‌جایی
                    ui.servers.filter { it.group == g }.take(12).forEach { s ->
                        Row(
                            Modifier.fillMaxWidth().padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                s.name.ifBlank { s.address },
                                fontSize = 11.sp, color = NG.Muted,
                                modifier = Modifier.weight(1f), maxLines = 1
                            )
                            MiniButton(tr("جابه‌جایی", "Move"), null, NG.Muted) { moveServer = s.id }
                        }
                    }
                    if (count > 12) {
                        Text(
                            tr("و ${count - 12} سرور دیگر…", "and ${count - 12} more…"),
                            fontSize = 10.sp, color = NG.Faint, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        if (ungrouped.isNotEmpty()) {
            NgCard(title = tr("بدون گروه (${ungrouped.size})", "Ungrouped (${ungrouped.size})")) {
                ungrouped.take(20).forEach { s ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            s.name.ifBlank { s.address },
                            fontSize = 11.5.sp, color = NG.Text,
                            modifier = Modifier.weight(1f), maxLines = 1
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
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = NG.Surface2,
            shape = RoundedCornerShape(20.dp),
            title = { Text(tr("حذف گروه", "Delete group"), color = NG.Text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    tr("گروه «$delName» حذف می‌شود و سرورهایش بدون گروه می‌مانند.",
                        "Group \"$delName\" is removed; its servers become ungrouped."),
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
                }
            },
            confirmButton = {
                TextButton(onClick = { moveServer = null }) { Text(tr("بستن", "Close"), color = NG.Muted) }
            }
        )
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
