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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.R
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Prefs
import top.netgozar.app.core.Server

@Composable
fun ServersScreen(ui: AppState.Ui) {
    var showAdd by remember { mutableStateOf(false) }
    var linkText by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var newGroup by remember { mutableStateOf(false) }
    var groupDraft by remember { mutableStateOf("") }
    var renameFrom by remember { mutableStateOf<String?>(null) }
    var showClear by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    var qrServer by remember { mutableStateOf<top.netgozar.app.core.Server?>(null) }
    // links = افزودن لینک سرور، sub = افزودن لینک اشتراک
    var addMode by remember { mutableStateOf("links") }

    val matches = ui.servers.filter {
        query.isBlank() ||
            it.name.contains(query, true) ||
            it.address.contains(query, true) ||
            it.type.contains(query, true) ||
            it.group.contains(query, true)
    }

    // گروه‌بندی: گروه‌های تعریف‌شده + سرورهای بدون گروه + گروه‌های ناشناخته
    val known = ui.groups
    val usedGroups = matches.map { it.group }.filter { it.isNotBlank() }.distinct()
    val ordered = (known + usedGroups.filter { !known.contains(it) }).distinct()
    val sections = buildList {
        if (known.isEmpty() && usedGroups.isEmpty()) {
            add(null to matches)
        } else {
            add(null to matches.filter { it.group.isBlank() })
            ordered.forEach { g ->
                val list = matches.filter { it.group == g }
                if (list.isNotEmpty() || known.contains(g)) add(g to list)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        // ---- جستجو در بالا، تمام‌عرض ----
        Box(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 6.dp)) {
            NgTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = tr("جستجوی سرور…", "Search servers…"),
                fontSize = 12.5.sp
            )
        }
        // ---- دکمه‌های اصلی: افزودن سرور و لینک اشتراک ----
        val scan = rememberQrScanner { text ->
            if (text.startsWith("http://") || text.startsWith("https://")) {
                AppState.addSubscriptionUrl(text)
            } else {
                AppState.addLinks(text)
            }
        }
        val fromGallery = rememberGalleryScanner { text ->
            if (text.startsWith("http://") || text.startsWith("https://")) {
                AppState.addSubscriptionUrl(text)
            } else {
                AppState.addLinks(text)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PrimaryButton(
                text = tr("افزودن سرور", "Add server"),
                icon = Icons.Filled.Add,
                modifier = Modifier.weight(1f)
            ) { showAdd = true; addMode = "links" }
            GhostButton(
                text = tr("لینک اشتراک", "Subscription link"),
                icon = Icons.Filled.Link,
                modifier = Modifier.weight(1f)
            ) { showAdd = true; addMode = "sub" }
        }

        // ---- دکمه‌های ابزار با برچسب ----
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            LabeledBtn(Icons.Filled.QrCodeScanner, tr("اسکن", "Scan"), Modifier.weight(1f)) { scan() }
            LabeledBtn(Icons.Filled.PhotoLibrary, tr("گالری", "Gallery"), Modifier.weight(1f)) { fromGallery() }
            LabeledBtn(Icons.Filled.Refresh, tr("اشتراک", "Refresh"), Modifier.weight(1f)) { AppState.refreshAllSubs() }
            LabeledBtn(Icons.Filled.NetworkCheck, tr("تست همه", "Test all"), Modifier.weight(1f)) { AppState.pingAll() }
            LabeledBtn(Icons.Filled.Speed, tr("تست هسته", "Core test"), Modifier.weight(1f)) { AppState.probeSelected() }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            LabeledBtn(Icons.Filled.Folder, tr("گروه", "Group"), Modifier.weight(1f)) { groupDraft = ""; newGroup = true }
            LabeledBtn(Icons.Filled.QrCode2, tr("ارسال QR", "Share QR"), Modifier.weight(1f)) { showShare = true }
            LabeledBtn(Icons.Filled.DeleteSweep, tr("حذف همه", "Clear all"), Modifier.weight(1f)) { showClear = true }
        }

        MySubCard(ui)

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                tr("${ui.servers.size} سرور · ${ordered.size} گروه", "${ui.servers.size} servers · ${ordered.size} groups"),
                fontSize = 11.5.sp, color = NG.Muted, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
            if (ui.loadingSub) {
                CircularProgressIndicator(color = NG.Teal, strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
            }
        }

        if (matches.isEmpty()) {
            Box(Modifier.padding(14.dp)) {
                EmptyBox(
                    if (ui.servers.isEmpty()) stringResource(R.string.no_servers)
                    else tr("نتیجه‌ای برای این جستجو نیست.", "Nothing matches this search.")
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 14.dp, end = 14.dp, top = 6.dp, bottom = 18.dp
                ),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                sections.forEach { (group, list) ->
                    if (group != null) {
                        item(key = "g-$group") {
                            GroupHeader(
                                name = group,
                                count = list.size,
                                collapsed = ui.collapsed.contains(group),
                                onToggle = { AppState.toggleGroup(group) },
                                onRename = { renameFrom = group },
                                onDelete = { AppState.deleteGroup(group) }
                            )
                        }
                    }
                    if (group == null || !ui.collapsed.contains(group)) {
                        items(list, key = { it.id }) { s ->
                            ServerRow(
                                s,
                                active = s.id == ui.selectedId,
                                ping = ui.pings[s.id],
                                jitter = ui.pingJitter[s.id],
                                loss = ui.pingLoss[s.id],
                                groups = ordered,
                                onMove = { g -> AppState.moveToGroup(s.id, g) },
                                onQr = { qrServer = it }
                            )
                        }
                    }
                }
            }
        }
    }

    // ---- افزودن سرور ----
    // ---- QR یک سرور ----
    qrServer?.let { srv ->
        AlertDialog(
            onDismissRequest = { qrServer = null },
            containerColor = NG.Surface2,
            shape = RoundedCornerShape(20.dp),
            title = { Text(tr("کد QR سرور", "Server QR code"), color = NG.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Box(Modifier.fillMaxWidth().height(430.dp)) { ServerQrScreen(srv) }
            },
            confirmButton = {
                TextButton(onClick = { qrServer = null }) { Text(tr("بستن", "Close"), color = NG.Muted) }
            }
        )
    }

    // ---- اشتراک‌گذاری با QR ----
    if (showShare) {
        ShareServersDialog(
            servers = ui.servers,
            groups = ui.groups,
            onDismiss = { showShare = false }
        )
    }

    // ---- تأیید حذف همه ----
    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            containerColor = NG.Surface2,
            titleContentColor = NG.Text,
            textContentColor = NG.Muted,
            shape = RoundedCornerShape(20.dp),
            title = { Text(tr("حذف همهٔ سرورها", "Remove all servers"), fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    tr("همهٔ سرورها و گروه‌ها پاک می‌شوند. با «بروزرسانی اشتراک» دوباره برمی‌گردند.",
                        "All servers and groups will be removed. Refreshing the subscription brings them back."),
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                PrimaryButton(tr("حذف همه", "Remove all")) {
                    AppState.deleteAllServers()
                    showClear = false
                }
            },
            dismissButton = {
                TextButton(onClick = { showClear = false }) { Text(tr("انصراف", "Cancel"), color = NG.Muted) }
            }
        )
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = NG.Surface2,
            titleContentColor = NG.Text,
            textContentColor = NG.Muted,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    if (addMode == "sub") tr("افزودن لینک اشتراک", "Add subscription link")
                    else tr("افزودن سرور", "Add server"),
                    fontWeight = FontWeight.Bold, fontSize = 16.sp
                )
            },
            text = {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MiniButton(tr("لینک سرور", "Server link"), null, if (addMode == "links") NG.Teal else NG.Muted) {
                            addMode = "links"
                        }
                        MiniButton(tr("لینک اشتراک", "Subscription"), null, if (addMode == "sub") NG.Teal else NG.Muted) {
                            addMode = "sub"
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (addMode == "sub") {
                        NgTextField(
                            value = linkText,
                            onValueChange = { linkText = it },
                            placeholder = "https://example.com/sub/…",
                            singleLine = false, minLines = 3, mono = true, fontSize = 11.5.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            tr("لینک اشتراک را بگذار؛ سرورهایش گرفته و در گروهی به نام همان سایت اضافه می‌شوند.",
                                "Paste the subscription URL; its servers are fetched into a group named after the site."),
                            fontSize = 11.sp, color = NG.Faint
                        )
                    } else {
                        NgTextField(
                            value = linkText,
                            onValueChange = { linkText = it },
                            placeholder = "vless://… / vmess://… / trojan://… / ss://…",
                            singleLine = false, minLines = 4, mono = true, fontSize = 11.5.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            tr("چند لینک را خط‌به‌خط بچسبان. گروه ساخته نمی‌شود؛ خودت هر وقت خواستی گروه بساز.",
                                "Paste several links one per line. No group is created; make one yourself when you want."),
                            fontSize = 11.sp, color = NG.Faint
                        )
                    }
                }
            },
            confirmButton = {
                PrimaryButton(
                    if (addMode == "sub") tr("دریافت سرورها", "Fetch servers") else tr("افزودن", "Add")
                ) {
                    val text = linkText.trim()
                    linkText = ""
                    showAdd = false
                    if (text.isEmpty()) {
                        AppState.toast(tr("چیزی وارد نشد", "Nothing entered"))
                    } else if (addMode == "sub" || text.startsWith("http")) {
                        val url = text.lines().firstOrNull { it.trim().startsWith("http") }?.trim().orEmpty()
                        if (url.isBlank()) AppState.toast(tr("لینک اشتراک معتبر نیست", "Not a valid subscription link"))
                        else AppState.addSubscriptionUrl(url)
                    } else {
                        AppState.addLinks(text)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text(tr("انصراف", "Cancel"), color = NG.Muted) }
            }
        )
    }

    // ---- QR یک سرور ----
    qrServer?.let { srv ->
        AlertDialog(
            onDismissRequest = { qrServer = null },
            containerColor = NG.Surface2,
            shape = RoundedCornerShape(20.dp),
            title = { Text(tr("کد QR سرور", "Server QR code"), color = NG.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Box(Modifier.fillMaxWidth().height(430.dp)) { ServerQrScreen(srv) }
            },
            confirmButton = {
                TextButton(onClick = { qrServer = null }) { Text(tr("بستن", "Close"), color = NG.Muted) }
            }
        )
    }

    // ---- اشتراک‌گذاری با QR ----
    if (showShare) {
        ShareServersDialog(
            servers = ui.servers,
            groups = ui.groups,
            onDismiss = { showShare = false }
        )
    }

    // ---- تأیید حذف همه ----
    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            containerColor = NG.Surface2,
            titleContentColor = NG.Text,
            textContentColor = NG.Muted,
            shape = RoundedCornerShape(20.dp),
            title = { Text(tr("حذف همهٔ سرورها", "Remove all servers"), fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    tr("همهٔ سرورها و گروه‌ها پاک می‌شوند. با «بروزرسانی اشتراک» دوباره برمی‌گردند.",
                        "All servers and groups will be removed. Refreshing the subscription brings them back."),
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                PrimaryButton(tr("حذف همه", "Remove all")) {
                    AppState.deleteAllServers()
                    showClear = false
                }
            },
            dismissButton = {
                TextButton(onClick = { showClear = false }) { Text(tr("انصراف", "Cancel"), color = NG.Muted) }
            }
        )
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
                        placeholder = "vless://… / vmess://… / https://… (subscription)",
                        singleLine = false, minLines = 4, mono = true, fontSize = 11.5.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr("چند لینک را خط‌به‌خط بچسبان، یا لینک اشتراک (https) را بگذار تا سرورهایش گرفته شوند.",
                            "Paste several links one per line, or a subscription URL (https) to fetch its servers."),
                        fontSize = 11.sp, color = NG.Faint
                    )
                    Spacer(Modifier.height(8.dp))
                    GhostButton(tr("افزودن از لینک اشتراک", "Add from subscription URL"),
                        modifier = Modifier.fillMaxWidth()) {
                        val url = linkText.lines().firstOrNull { it.trim().startsWith("http") }?.trim()
                        if (url.isNullOrBlank()) {
                            AppState.toast(tr("اول لینک اشتراک (https://…) را بگذار",
                                "Put the subscription URL (https://…) first"))
                        } else {
                            AppState.addSubscriptionUrl(url)
                            linkText = ""
                            showAdd = false
                        }
                    }
                }
            },
            confirmButton = {
                PrimaryButton(tr("افزودن", "Add")) {
                    AppState.addLinks(linkText)
                    linkText = ""
                    showAdd = false
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text(tr("انصراف", "Cancel"), color = NG.Muted) }
            }
        )
    }

    // ---- گروه جدید / تغییر نام ----
    val renaming = renameFrom
    if (newGroup || renaming != null) {
        AlertDialog(
            onDismissRequest = { newGroup = false; renameFrom = null },
            containerColor = NG.Surface2,
            titleContentColor = NG.Text,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    if (renaming != null) tr("تغییر نام گروه", "Rename group") else tr("گروه جدید", "New group"),
                    fontWeight = FontWeight.Bold, fontSize = 16.sp
                )
            },
            text = {
                NgTextField(
                    value = groupDraft,
                    onValueChange = { groupDraft = it },
                    placeholder = tr("نام گروه، مثلاً «آلمان»", "Group name, e.g. Germany")
                )
            },
            confirmButton = {
                PrimaryButton(tr("ذخیره", "Save"), enabled = groupDraft.isNotBlank()) {
                    if (renaming != null) AppState.renameGroup(renaming, groupDraft)
                    else AppState.createGroup(groupDraft)
                    groupDraft = ""
                    newGroup = false
                    renameFrom = null
                }
            },
            dismissButton = {
                TextButton(onClick = { newGroup = false; renameFrom = null }) {
                    Text(tr("انصراف", "Cancel"), color = NG.Muted)
                }
            }
        )
    }
}

@Composable
private fun GroupHeader(
    name: String,
    count: Int,
    collapsed: Boolean,
    onToggle: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NG.Surface2.copy(alpha = 0.55f))
            .border(1.dp, NG.Line, RoundedCornerShape(12.dp))
            .clickable { onToggle() }
            .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
            contentDescription = null, tint = NG.Teal, modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(name, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = NG.Text,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        NgTag("$count", NG.Muted)
        Box {
            Icon(
                Icons.Filled.MoreVert, contentDescription = null, tint = NG.Faint,
                modifier = Modifier.size(20.dp).clickable { menu = true }
            )
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false },
                containerColor = NG.Surface3) {
                DropdownMenuItem(
                    text = { Text(tr("تغییر نام", "Rename"), color = NG.Text, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Filled.Edit, null, tint = NG.Muted, modifier = Modifier.size(16.dp)) },
                    onClick = { menu = false; onRename() }
                )
                DropdownMenuItem(
                    text = { Text(tr("حذف گروه", "Delete group"), color = NG.Danger, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Filled.Delete, null, tint = NG.Danger, modifier = Modifier.size(16.dp)) },
                    onClick = { menu = false; onDelete() }
                )
            }
        }
    }
}

/** دکمهٔ مربعی کوچک با برچسب زیرش — خوانا و قابل تشخیص */
@Composable
private fun LabeledBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.03f))
            .border(1.dp, NG.Line2, shape)
            .clickable { onClick() }
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = NG.Teal, modifier = Modifier.size(19.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 9.5.sp, color = NG.Muted, maxLines = 1)
    }
}

@Composable
private fun SquareBtn(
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
        Icon(icon, contentDescription = null, tint = if (accent) NG.Teal else NG.Muted, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun ServerRow(
    s: Server,
    active: Boolean,
    ping: Long?,
    jitter: Long? = null,
    loss: Int? = null,
    groups: List<String>,
    onMove: (String) -> Unit,
    onQr: (Server) -> Unit
) {
    var menu by remember { mutableStateOf(false) }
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
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
                )
                if (s.favorite) {
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.Filled.Star, contentDescription = null, tint = NG.Amber, modifier = Modifier.size(13.dp))
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "${s.address}:${s.port}",
                style = Mono.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Normal),
                color = NG.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                NgTag(s.type.uppercase(), NG.Blue)
                NgTag(s.network.uppercase(), NG.Muted)
                if (s.security != "none") NgTag(s.security.uppercase(), NG.Violet)
                PingMetric(ping)
                if (jitter != null && ping != null && ping > 0) {
                    NgTag("±${jitter}ms · ${loss ?: 0}%", if ((loss ?: 0) == 0) NG.Muted else NG.Amber)
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SmallIcon(Icons.Filled.StarBorder, if (s.favorite) NG.Amber else NG.Faint) {
                AppState.toggleFavorite(s.id)
            }
            Box {
                SmallIcon(Icons.Filled.MoreVert, NG.Faint) { menu = true }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = NG.Surface3) {
                    DropdownMenuItem(
                        text = { Text(tr("بدون گروه", "No group"), fontSize = 12.5.sp, color = NG.Text) },
                        onClick = { menu = false; onMove("") }
                    )
                    groups.forEach { g ->
                        DropdownMenuItem(
                            text = { Text(g, fontSize = 12.5.sp, color = NG.Text) },
                            onClick = { menu = false; onMove(g) }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(tr("کد QR این سرور", "QR code for this server"), fontSize = 12.5.sp, color = NG.Text) },
                        leadingIcon = { Icon(Icons.Filled.QrCode2, null, tint = NG.Teal, modifier = Modifier.size(15.dp)) },
                        onClick = { menu = false; onQr(s) }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("حذف سرور", "Delete server"), fontSize = 12.5.sp, color = NG.Danger) },
                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = NG.Danger, modifier = Modifier.size(15.dp)) },
                        onClick = { menu = false; AppState.deleteServer(s.id) }
                    )
                }
            }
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
        Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
    }
}

/** لینک اشتراک خود کاربر + لینک‌های اشتراک خارجی ذخیره‌شده */
@Composable
private fun MySubCard(ui: AppState.Ui) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var showQr by remember { mutableStateOf(false) }
    val link = remember(ui.plan.serial) { AppState.mySubscriptionLink() }
    var saved by remember(ui.servers.size, ui.loadingSub) {
        mutableStateOf(Prefs.subUrls.split('\n').map { it.trim() }.filter { it.isNotEmpty() })
    }
    if (link.isBlank() && saved.isEmpty()) return

    NgCard(title = tr("لینک اشتراک من", "My subscription link"), icon = Icons.Filled.Link) {
        if (link.isNotBlank()) {
            Text(
                link,
                fontSize = 10.sp, color = NG.Muted, maxLines = 2,
                style = Mono.copy(fontSize = 10.sp, fontWeight = FontWeight.Normal)
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                MiniButton(tr("کپی", "Copy"), Icons.Filled.ContentCopy) {
                    AppState.copyText(ctx, link, tr("لینک اشتراک کپی شد", "Subscription link copied"))
                }
                MiniButton(tr("کد QR", "QR"), Icons.Filled.QrCode2) { showQr = true }
                MiniButton(tr("بروزرسانی", "Refresh"), Icons.Filled.Refresh) { AppState.refreshAllSubs() }
            }
        }
        if (saved.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(tr("اشتراک‌های خارجی", "External subscriptions"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NG.Muted)
            Spacer(Modifier.height(4.dp))
            saved.forEach { u ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        u.removePrefix("https://").removePrefix("http://").take(38),
                        fontSize = 11.sp, color = NG.Text, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                    )
                    MiniButton(tr("حذف", "Remove"), tint = NG.Danger) {
                        Prefs.removeSubUrl(u)
                        saved = saved.filter { it != u }
                    }
                }
            }
        }
    }

    if (showQr) {
        AlertDialog(
            onDismissRequest = { showQr = false },
            containerColor = NG.Surface2,
            shape = RoundedCornerShape(20.dp),
            title = { Text(tr("کد QR اشتراک", "Subscription QR"), color = NG.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                val bmp = remember(link) { qrBitmap(link, 900) }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (bmp != null) {
                        Box(
                            Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.foundation.Image(
                                bitmap = bmp.asImageBitmap(), contentDescription = null,
                                modifier = Modifier.size(260.dp)
                            )
                        }
                    } else {
                        Text(tr("ساخت کد ممکن نشد", "Could not build the QR"), fontSize = 12.sp, color = NG.Danger)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQr = false }) { Text(tr("بستن", "Close"), color = NG.Muted) }
            }
        )
    }
}
