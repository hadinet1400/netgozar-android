package top.netgozar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.R
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Prefs
import top.netgozar.app.core.Server

/** کلید گروه «بدون گروه» برای جمع/باز کردن؛ خود گروه نام ندارد */
private const val NO_GROUP_KEY = "__ungrouped__"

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
    var qrServer by remember { mutableStateOf<Server?>(null) }
    // links = افزودن لینک سرور، sub = افزودن لینک اشتراک
    var addMode by remember { mutableStateOf("links") }
    // با هر تغییر، فهرست لینک‌های اشتراک تازه خوانده می‌شود
    var subTick by remember { mutableStateOf(0) }
    val subUrls = remember(subTick) {
        Prefs.subUrls.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    }

    val matches = ui.servers.filter {
        query.isBlank() ||
            it.name.contains(query, true) ||
            it.address.contains(query, true) ||
            it.type.contains(query, true) ||
            it.group.contains(query, true)
    }.sortedWith(
        compareByDescending<Server> { it.favorite }
            .thenBy { s ->
                // پس از تست پینگ، سریع‌ترین سرور اول می‌آید
                val p = ui.pings[s.id]
                if (p != null && p > 0) p else Long.MAX_VALUE
            }
            .thenBy { it.name.lowercase() }
    )

    // همهٔ گروه‌ها و سرورهای بدون گروه یک‌جا و بدون صفحه‌بندی دیده می‌شوند.
    // «بدون گروه» همیشه اول می‌آید و سرتیتر خودش را دارد تا کاربر بداند
    // سرورهایش کجا رفته‌اند؛ گروه‌های خالی هم پنهان نمی‌شوند.
    val known = ui.groups
    val usedGroups = matches.map { it.group }.filter { it.isNotBlank() }.distinct()
    val ordered = (known + usedGroups.filter { !known.contains(it) }).distinct()
    val noGroup = matches.filter { it.group.isBlank() }
    val sections: List<Pair<String?, List<Server>>> = buildList {
        add(null to noGroup)
        ordered.forEach { g -> add(g to matches.filter { it.group == g }) }
    }

    Column(Modifier.fillMaxSize()) {
        // ---- جستجو ----
        Box(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 6.dp)) {
            NgTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = tr("جستجوی سرور…", "Search servers…"),
                fontSize = 12.5.sp
            )
        }

        val scan = rememberQrScanner { text ->
            if (text.startsWith("http://") || text.startsWith("https://")) {
                AppState.addSubscriptionUrl(text)
            } else {
                AppState.addLinks(text)
            }
        }

        // ---- دکمه‌های اصلی ----
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PrimaryButton(
                text = tr("افزودن سرور", "Add server"),
                icon = Icons.Filled.Add,
                modifier = Modifier.weight(1f)
            ) { showAdd = true; addMode = "links" }
            GhostButton(
                text = tr("لینک اشتراک", "Subscription"),
                icon = Icons.Filled.Link,
                modifier = Modifier.weight(1f)
            ) { showAdd = true; addMode = "sub" }
        }

        // ---- ابزارها: دو ردیف جمع‌وجور ----
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactBtn(Icons.Filled.QrCodeScanner, tr("از عکس QR", "QR image"), Modifier.weight(1f)) { scan() }
            CompactBtn(Icons.Filled.Refresh, tr("بروزرسانی", "Refresh"), Modifier.weight(1f)) { AppState.refreshAllSubs() }
            CompactBtn(Icons.Filled.NetworkCheck, tr("تست همه", "Test all"), Modifier.weight(1f)) { AppState.pingAll() }
            CompactBtn(Icons.Filled.Speed, tr("تست هسته", "Core test"), Modifier.weight(1f)) { AppState.probeSelected() }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactBtn(Icons.Filled.Folder, tr("گروه", "Group"), Modifier.weight(1f)) { groupDraft = ""; newGroup = true }
            CompactBtn(Icons.Filled.QrCode2, tr("ارسال QR", "Share QR"), Modifier.weight(1f)) { showShare = true }
            CompactBtn(Icons.Filled.DeleteSweep, tr("حذف همه", "Clear all"), Modifier.weight(1f)) { showClear = true }
        }

        // ---- لینک‌های اشتراک ذخیره‌شده: هر کدام دکمهٔ بروزرسانی خودش را دارد ----
        if (subUrls.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 6.dp)) {
                subUrls.take(4).forEach { u ->
                    val host = remember(u) {
                        try { java.net.URL(u).host.removePrefix("www.") } catch (_: Exception) { u }
                    }
                    val group = remember(u) {
                        try { java.net.URL(u).host.removePrefix("www.") } catch (_: Exception) { "اشتراک" }
                    }
                    val count = ui.servers.count { it.group == group }
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(NG.Surface2.copy(alpha = 0.55f))
                            .border(1.dp, NG.Line2, RoundedCornerShape(11.dp))
                            .padding(start = 10.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Link, null, tint = NG.Teal, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(7.dp))
                        Column(Modifier.weight(1f)) {
                            Text(host, fontSize = 11.5.sp, color = NG.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                tr("$count سرور در این اشتراک", "$count servers in this subscription"),
                                fontSize = 9.5.sp, color = NG.Faint
                            )
                        }
                        if (ui.loadingSub) {
                            CircularProgressIndicator(color = NG.Teal, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        } else {
                            SmallIcon(Icons.Filled.Refresh, NG.Teal) { AppState.refreshSubUrl(u) }
                        }
                        SmallIcon(Icons.Filled.Delete, NG.Faint) {
                            AppState.removeSubUrl(u)
                            subTick++
                        }
                    }
                }
                if (subUrls.size > 4) {
                    Text(
                        tr("و ${subUrls.size - 4} لینک دیگر…", "and ${subUrls.size - 4} more…"),
                        fontSize = 9.5.sp, color = NG.Faint
                    )
                }
            }
        }

        // ---- ستاره‌دارها: همیشه بالای فهرست ----
        val favorites = matches.filter { it.favorite }
        if (favorites.isNotEmpty() && query.isBlank()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Star, null, tint = NG.Amber, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    tr("ستاره‌دارها · ${favorites.size}", "Favorites · ${favorites.size}"),
                    fontSize = 11.sp, color = NG.Amber, fontWeight = FontWeight.Bold
                )
            }
            Column(Modifier.padding(horizontal = 14.dp)) {
                favorites.take(3).forEach { s ->
                    ServerRow(
                        s,
                        active = s.id == ui.selectedId,
                        ping = ui.pings[s.id],
                        jitter = ui.pingJitter[s.id],
                        loss = ui.pingLoss[s.id],
                        groups = ordered,
                        onPing = { AppState.pingOne(s.id) },
                        onMove = { g -> AppState.moveToGroup(s.id, g) },
                        onQr = { qrServer = it }
                    )
                }
            }
        }

        // ---- شمارنده ----
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                tr(
                    "${matches.size} سرور · ${ordered.size} گروه" + if (noGroup.isNotEmpty()) " · ${noGroup.size} بدون گروه" else "",
                    "${matches.size} servers · ${ordered.size} groups" + if (noGroup.isNotEmpty()) " · ${noGroup.size} ungrouped" else ""
                ),
                fontSize = 11.sp, color = NG.Muted, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            if (ui.loadingSub) {
                CircularProgressIndicator(color = NG.Teal, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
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
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                sections.forEach { (group, list) ->
                    val key = group ?: NO_GROUP_KEY
                    val collapsed = ui.collapsed.contains(key)
                    // سرتیتر «بدون گروه» فقط وقتی نمایش داده می‌شود که گروه‌بندی
                    // معنا داشته باشد؛ اگر همهٔ سرورها بی‌گروه باشند فهرست ساده است.
                    if (group != null || noGroup.isNotEmpty()) {
                        item(key = "h-$key") {
                            GroupHeader(
                                name = group ?: tr("بدون گروه", "No group"),
                                count = list.size,
                                collapsed = collapsed,
                                muted = group == null,
                                bestPing = list.mapNotNull { ui.pings[it.id] }.filter { it > 0 }.minOrNull(),
                                onToggle = { AppState.toggleGroup(key) },
                                onPing = { AppState.pingGroup(group ?: "") },
                                onFastest = { AppState.connectFastestInGroup(group ?: "") },
                                onStarAll = { AppState.favoriteGroup(group ?: "", true) },
                                onUnstarAll = { AppState.favoriteGroup(group ?: "", false) },
                                onCopyLinks = { AppState.copyGroupLinks(group ?: "") },
                                onRename = { renameFrom = group },
                                onDelete = if (group != null) ({ AppState.deleteGroup(group) }) else null
                            )
                        }
                    }
                    if (!collapsed) {
                        items(list, key = { it.id }) { s ->
                            ServerRow(
                                s,
                                active = s.id == ui.selectedId,
                                ping = ui.pings[s.id],
                                jitter = ui.pingJitter[s.id],
                                loss = ui.pingLoss[s.id],
                                groups = ordered,
                                onPing = { AppState.pingOne(s.id) },
                                onMove = { g -> AppState.moveToGroup(s.id, g) },
                                onQr = { qrServer = it }
                            )
                        }
                    }
                }
            }
        }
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
                    tr("همهٔ سرورها و گروه‌ها پاک می‌شوند. با «بروزرسانی» دوباره برمی‌گردند.",
                        "All servers and groups will be removed. Refreshing brings them back."),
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

    // ---- افزودن سرور / لینک اشتراک ----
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

/** دکمهٔ کوچک با آیکون و برچسب — جمع‌وجور تا سرورها بیشتر دیده شوند */
@Composable
private fun CompactBtn(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier
            .height(38.dp)
            .clip(shape)
            .background(NG.Glass)
            .border(1.dp, NG.Line2, shape)
            .clickable { onClick() }
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = NG.Teal, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 9.5.sp, color = NG.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun GroupHeader(
    name: String,
    count: Int,
    collapsed: Boolean,
    muted: Boolean = false,
    bestPing: Long? = null,
    onToggle: () -> Unit,
    onPing: () -> Unit,
    onFastest: () -> Unit,
    onStarAll: () -> Unit,
    onUnstarAll: () -> Unit,
    onCopyLinks: () -> Unit,
    onRename: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NG.Surface2.copy(alpha = if (muted) 0.35f else 0.55f))
            .border(1.dp, NG.Line, RoundedCornerShape(12.dp))
            .clickable { onToggle() }
            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
            contentDescription = null, tint = if (muted) NG.Muted else NG.Teal,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            name, fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
            color = if (muted) NG.Muted else NG.Text,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
        // بهترین پینگ گروه: کاربر بدون باز کردن گروه می‌بیند کدام گروه سریع‌تر است
        if (bestPing != null && bestPing > 0) {
            NgTag("$bestPing ms", if (bestPing < 200) NG.Ok else if (bestPing < 500) NG.Amber else NG.Danger)
            Spacer(Modifier.width(4.dp))
        }
        NgTag("$count", NG.Muted)
        Box(
            Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).clickable { onPing() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.NetworkCheck, null, tint = NG.Teal, modifier = Modifier.size(15.dp))
        }
        Box {
            Icon(
                Icons.Filled.MoreVert, contentDescription = null, tint = NG.Faint,
                modifier = Modifier.size(20.dp).clickable { menu = true }
            )
            // همهٔ کارهای گروه از همین یک منو در دسترس است؛ قبلاً فقط
            // تغییر نام و حذف بود و تست/انتخاب گروهی جایی نداشت.
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false },
                containerColor = NG.Surface3) {
                DropdownMenuItem(
                    text = { Text(tr("تست پینگ این گروه", "Ping this group"), color = NG.Text, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Filled.NetworkCheck, null, tint = NG.Teal, modifier = Modifier.size(16.dp)) },
                    onClick = { menu = false; onPing() }
                )
                DropdownMenuItem(
                    text = { Text(tr("اتصال به سریع‌ترین", "Connect to the fastest"), color = NG.Text, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Filled.Speed, null, tint = NG.Amber, modifier = Modifier.size(16.dp)) },
                    onClick = { menu = false; onFastest() }
                )
                DropdownMenuItem(
                    text = { Text(tr("ستاره‌دار کردن همه", "Star all"), color = NG.Text, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Filled.Star, null, tint = NG.Amber, modifier = Modifier.size(16.dp)) },
                    onClick = { menu = false; onStarAll() }
                )
                DropdownMenuItem(
                    text = { Text(tr("برداشتن ستارهٔ همه", "Remove all stars"), color = NG.Text, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Filled.StarBorder, null, tint = NG.Muted, modifier = Modifier.size(16.dp)) },
                    onClick = { menu = false; onUnstarAll() }
                )
                DropdownMenuItem(
                    text = { Text(tr("کپی لینک‌های گروه", "Copy group links"), color = NG.Text, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Filled.ContentCopy, null, tint = NG.Muted, modifier = Modifier.size(16.dp)) },
                    onClick = { menu = false; onCopyLinks() }
                )
                // «بدون گروه» نام ندارد که عوض شود؛ بقیهٔ کارها برایش هم معنا دارد
                if (!muted) {
                    DropdownMenuItem(
                        text = { Text(tr("تغییر نام", "Rename"), color = NG.Text, fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Filled.Edit, null, tint = NG.Muted, modifier = Modifier.size(16.dp)) },
                        onClick = { menu = false; onRename() }
                    )
                }
                if (onDelete != null) {
                    DropdownMenuItem(
                        text = { Text(tr("حذف گروه", "Delete group"), color = NG.Danger, fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = NG.Danger, modifier = Modifier.size(16.dp)) },
                        onClick = { menu = false; onDelete() }
                    )
                }
            }
        }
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
    onPing: () -> Unit,
    onMove: (String) -> Unit,
    onQr: (Server) -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    var pickGroup by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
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
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(NG.Void.copy(alpha = 0.55f))
                .border(1.dp, NG.Line, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                s.name.firstOrNull()?.uppercase() ?: s.type.take(1).uppercase(),
                fontWeight = FontWeight.Bold, fontSize = 15.sp,
                color = if (active) NG.Ok else NG.Teal
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    s.name.ifBlank { s.address },
                    fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = NG.Text,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
                )
                if (s.favorite) {
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.Filled.Star, contentDescription = null, tint = NG.Amber, modifier = Modifier.size(12.dp))
                }
            }
            Spacer(Modifier.height(1.dp))
            Text(
                "${s.address}:${s.port}",
                style = Mono.copy(fontSize = 10.sp, fontWeight = FontWeight.Normal),
                color = NG.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                NgTag(s.type.uppercase(), NG.Blue)
                if (s.network != "tcp") NgTag(s.network.uppercase(), NG.Muted)
                if (s.security != "none") NgTag(s.security.uppercase(), NG.Violet)
                PingTap(ping, onPing)
                if (jitter != null && ping != null && ping > 0) {
                    NgTag("±${jitter} · ${loss ?: 0}%", if ((loss ?: 0) == 0) NG.Muted else NG.Amber)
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
                        text = { Text(tr("تست پینگ این سرور", "Ping this server"), fontSize = 12.5.sp, color = NG.Text) },
                        leadingIcon = { Icon(Icons.Filled.NetworkCheck, null, tint = NG.Teal, modifier = Modifier.size(15.dp)) },
                        onClick = { menu = false; onPing() }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("انتقال به گروه…", "Move to group…"), fontSize = 12.5.sp, color = NG.Text) },
                        leadingIcon = { Icon(Icons.Filled.Folder, null, tint = NG.Amber, modifier = Modifier.size(15.dp)) },
                        onClick = { menu = false; pickGroup = true }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("کد QR این سرور", "QR code for this server"), fontSize = 12.5.sp, color = NG.Text) },
                        leadingIcon = { Icon(Icons.Filled.QrCode2, null, tint = NG.Teal, modifier = Modifier.size(15.dp)) },
                        onClick = { menu = false; onQr(s) }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("کپی لینک", "Copy link"), fontSize = 12.5.sp, color = NG.Text) },
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, null, tint = NG.Muted, modifier = Modifier.size(15.dp)) },
                        onClick = {
                            menu = false
                            val ctx = AppState.context()
                            if (ctx != null && s.raw.isNotBlank()) {
                                AppState.copyText(ctx, s.raw, tr("لینک کپی شد", "Link copied"))
                            } else {
                                AppState.toast(tr("لینک خام این سرور موجود نیست", "Raw link not available"))
                            }
                        }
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

    // ---- انتخاب گروه در یک پنجرهٔ مرتب ----
    if (pickGroup) {
        AlertDialog(
            onDismissRequest = { pickGroup = false },
            containerColor = NG.Surface2,
            titleContentColor = NG.Text,
            textContentColor = NG.Muted,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(tr("انتقال «${s.name}» به گروه", "Move \"${s.name}\" to a group"),
                    fontWeight = FontWeight.Bold, fontSize = 15.sp)
            },
            text = {
                Column {
                    GroupPickRow(tr("بدون گروه", "No group"), s.group.isBlank()) {
                        onMove(""); pickGroup = false
                    }
                    groups.forEach { g ->
                        GroupPickRow(g, s.group == g) { onMove(g); pickGroup = false }
                    }
                    if (groups.isEmpty()) {
                        Text(
                            tr("هنوز گروهی نساخته‌ای. از دکمهٔ «گروه» یکی بساز.",
                                "No groups yet. Create one with the Group button."),
                            fontSize = 11.sp, color = NG.Faint
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickGroup = false }) { Text(tr("بستن", "Close"), color = NG.Muted) }
            }
        )
    }
}

/** یک ردیف قابل انتخاب در پنجرهٔ انتقال به گروه */
@Composable
private fun GroupPickRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp)
            .clip(shape)
            .background(if (selected) NG.Teal.copy(alpha = 0.14f) else NG.Glass)
            .border(1.dp, if (selected) NG.Teal.copy(alpha = 0.45f) else NG.Line2, shape)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (selected) Icons.Filled.Check else Icons.Filled.Folder,
            null, tint = if (selected) NG.Teal else NG.Muted,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(9.dp))
        Text(label, fontSize = 12.5.sp, color = NG.Text, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}

/** پینگ قابل لمس: با زدن، همین سرور تست می‌شود */
@Composable
private fun PingTap(ping: Long?, onPing: () -> Unit) {
    val (color, text) = when {
        ping == null -> NG.Teal to tr("پینگ", "ping")
        ping < 0 -> NG.Faint to "—"
        ping < 200 -> NG.Ok to "$ping ms"
        ping < 500 -> NG.Amber to "$ping ms"
        else -> NG.Danger to "$ping ms"
    }
    // دکمهٔ کوچک قبلی داخل ردیف قابل‌لمس گم می‌شد و لمس آن سرور را
    // انتخاب می‌کرد؛ حالا هدف لمس بزرگ‌تر و آیکون هم دارد.
    Box(
        Modifier
            .height(24.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(NG.Void.copy(alpha = 0.55f))
            .border(1.dp, color.copy(alpha = 0.30f), RoundedCornerShape(9.dp))
            .clickable { onPing() }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (ping == null) {
                Icon(
                    Icons.Filled.NetworkCheck, null, tint = color,
                    modifier = Modifier.size(11.dp)
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(text, style = Mono.copy(fontSize = 10.sp), color = color)
        }
    }
}

@Composable
private fun SmallIcon(
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    }
}
