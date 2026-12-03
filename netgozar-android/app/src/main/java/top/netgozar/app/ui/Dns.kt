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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppState
import top.netgozar.app.core.DnsCatalog
import top.netgozar.app.core.DnsPingPresets
import top.netgozar.app.core.Prefs

@Composable
fun DnsScreen(ui: AppState.Ui) {
    var mode by remember { mutableStateOf(Prefs.dnsMode) }
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("") }
    var providerId by remember { mutableStateOf(Prefs.dnsProviderId) }
    var blockQuic by remember { mutableStateOf(Prefs.blockQuic) }
    var customP by remember { mutableStateOf(Prefs.dnsPrimary) }
    var customS by remember { mutableStateOf(Prefs.dnsSecondary) }
    // پینگ هر DNS جلوی خودش
    var pings by remember { mutableStateOf(mapOf<String, Long>()) }
    val pingScope = androidx.compose.runtime.rememberCoroutineScope()
    // ویرایش/افزودن DNS سفارشی
    var ownList by remember { mutableStateOf(Prefs.dnsCustomList()) }
    var editId by remember { mutableStateOf<String?>(null) }
    var editName by remember { mutableStateOf("") }
    var editP by remember { mutableStateOf("") }
    var editS by remember { mutableStateOf("") }

    val list = DnsCatalog.everything().filter { p ->
        (cat.isBlank() || p.category == cat) &&
            (query.isBlank() || p.name.contains(query, true) || p.primary.contains(query) || p.tag.contains(query, true))
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        // ---- وضعیت اعمال روی گوشی ----
        val vpnNow by top.netgozar.app.vpn.VpnState.flow.collectAsState()
        NgCard(title = tr("وضعیت DNS روی گوشی", "DNS status on this phone"), icon = Icons.Filled.Dns) {
            Text(
                AppState.appliedDnsLabel(),
                fontSize = 12.sp, color = NG.Text, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (vpnNow.running)
                    tr("DNS گوشی فقط وقتی تونل روشن است تغییر می‌کند. با «اعمال فوری» اتصال یک بار تازه می‌شود.",
                        "The phone DNS only changes while the tunnel is on. Apply now reconnects once.")
                else tr("تونل خاموش است؛ با اتصال بعدی همین DNS روی گوشی اعمال می‌شود.",
                        "The tunnel is off; this DNS applies on the next connection."),
                fontSize = 10.5.sp, color = NG.Faint
            )
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    tr("اعمال فوری", "Apply now"),
                    modifier = Modifier.weight(1f)
                ) { AppState.applyDnsNow() }
                GhostButton(
                    tr("DNS فعال دستگاه", "Device DNS"),
                    modifier = Modifier.weight(1f)
                ) {
                    AppState.loadActiveDns()
                    val a = ui.activeDns.joinToString(", ").ifBlank { "—" }
                    AppState.toast(tr("DNS فعلی گوشی: $a", "Phone DNS: $a"))
                }
            }
        }

        // ---- حالت استفاده ----
        NgCard(title = tr("نوع استفاده", "Mode"), icon = Icons.Filled.Dns) {
            ModeRow(
                title = tr("از داخل تونل", "Inside the tunnel"),
                hint = tr("همهٔ پرس‌وجوها از تونل عبور می‌کنند (پیشنهادی)",
                    "All queries go through the tunnel (recommended)"),
                selected = mode == "tunnel"
            ) { mode = "tunnel"; Prefs.dnsMode = "tunnel" }
            Spacer(Modifier.height(7.dp))
            ModeRow(
                title = tr("انتخاب دستی", "Manual servers"),
                hint = tr("همان آدرس‌هایی که خودت وارد می‌کنی", "Use the addresses you type below"),
                selected = mode == "custom"
            ) { mode = "custom"; Prefs.dnsMode = "custom" }
            Spacer(Modifier.height(7.dp))
            ModeRow(
                title = tr("بدون تغییر", "Leave as is"),
                hint = tr("DNS گوشی دست نمی‌خورد؛ از پیش‌فرض تونل استفاده می‌شود",
                    "Phone DNS is untouched; the tunnel default is used"),
                selected = mode == "off"
            ) { mode = "off"; Prefs.dnsMode = "off" }
        }

        // ---- سرورهای دستی ----
        if (mode == "custom") {
            NgCard(title = tr("آدرس‌های دستی", "Manual addresses")) {
                NgTextField(
                    value = customP,
                    onValueChange = { customP = it.trim() },
                    placeholder = tr("سرور اصلی، مثلاً 1.1.1.1", "Primary, e.g. 1.1.1.1"),
                    mono = true
                )
                Spacer(Modifier.height(8.dp))
                NgTextField(
                    value = customS,
                    onValueChange = { customS = it.trim() },
                    placeholder = tr("سرور دوم (اختیاری)", "Secondary (optional)"),
                    mono = true
                )
                Spacer(Modifier.height(10.dp))
                PrimaryButton(tr("ذخیره و اعمال", "Save & apply"), modifier = Modifier.fillMaxWidth()) {
                    if (customP.isNotBlank()) Prefs.dnsPrimary = customP
                    if (customS.isNotBlank()) Prefs.dnsSecondary = customS
                    Prefs.dnsMode = "custom"
                    AppState.applyDnsNow()
                }
            }
        }

        // ---- DNS اختصاصی خود کاربر ----
        NgCard(title = tr("DNS اختصاصی من", "My own DNS")) {
            Text(
                tr("اگر DNS اختصاصی خریده‌ای، همین‌جا اضافه‌اش کن؛ در فهرست پایین هم می‌آید و می‌شود ویرایش یا حذفش کرد.",
                    "If you bought a private DNS, add it here; it also appears in the list below and can be edited or removed."),
                fontSize = 10.5.sp, color = NG.Faint
            )
            Spacer(Modifier.height(9.dp))
            NgTextField(
                value = editName,
                onValueChange = { editName = it },
                placeholder = tr("نام (مثلاً DNS من)", "Name (e.g. My DNS)")
            )
            Spacer(Modifier.height(7.dp))
            NgTextField(
                value = editP,
                onValueChange = { editP = it.trim() },
                placeholder = tr("آدرس اصلی، مثلاً 10.1.2.3", "Primary address, e.g. 10.1.2.3"),
                mono = true
            )
            Spacer(Modifier.height(7.dp))
            NgTextField(
                value = editS,
                onValueChange = { editS = it.trim() },
                placeholder = tr("آدرس دوم (اختیاری)", "Secondary (optional)"),
                mono = true
            )
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    if (editId == null) tr("افزودن", "Add") else tr("ذخیرهٔ ویرایش", "Save edit"),
                    modifier = Modifier.weight(1f)
                ) {
                    val ipOk = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$").matches(editP) ||
                        Regex("^[0-9a-fA-F:]{6,}$").matches(editP)
                    if (!ipOk) {
                        AppState.toast(tr("آدرس IP معتبر وارد کن", "Enter a valid IP address"))
                    } else {
                        val id = editId ?: DnsCatalog.newCustomId()
                        val entry = top.netgozar.app.core.DnsProvider(
                            id = id,
                            name = editName.ifBlank { editP },
                            primary = editP,
                            secondary = editS,
                            tag = tr("دستی", "custom"),
                            category = "own"
                        )
                        ownList = if (editId == null) ownList + entry
                                  else ownList.map { if (it.id == id) entry else it }
                        Prefs.saveDnsCustom(ownList)
                        Prefs.dnsProviderId = id
                        Prefs.dnsPrimary = editP
                        Prefs.dnsSecondary = editS
                        editId = null; editName = ""; editP = ""; editS = ""
                        AppState.applyDnsNow()
                    }
                }
                if (editId != null) {
                    GhostButton(tr("انصراف", "Cancel"), modifier = Modifier.weight(1f)) {
                        editId = null; editName = ""; editP = ""; editS = ""
                    }
                }
            }
            if (ownList.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                HLine()
                Spacer(Modifier.height(8.dp))
                ownList.forEach { d ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.name, fontSize = 12.sp, color = NG.Text, fontWeight = FontWeight.Bold)
                            Text(
                                if (d.secondary.isBlank()) d.primary else "${d.primary} · ${d.secondary}",
                                fontSize = 10.sp, color = NG.Faint,
                                style = Mono.copy(fontSize = 10.sp, fontWeight = FontWeight.Normal)
                            )
                        }
                        MiniButton(tr("ویرایش", "Edit"), null, NG.Teal) {
                            editId = d.id; editName = d.name; editP = d.primary; editS = d.secondary
                        }
                        Spacer(Modifier.width(6.dp))
                        MiniButton(tr("حذف", "Delete"), null, NG.Danger) {
                            ownList = ownList.filter { it.id != d.id }
                            Prefs.saveDnsCustom(ownList)
                            if (Prefs.dnsProviderId == d.id) Prefs.dnsProviderId = "cloudflare"
                        }
                    }
                }
            }
        }

        // ---- QUIC ----
        NgCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("مسدودسازی QUIC", "Block QUIC"), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NG.Text)
                    Text(
                        tr("اگر بعضی سایت‌ها کند هستند یا باز نمی‌شوند، این را روشن کن.",
                            "Turn this on if some sites are slow or fail to load."),
                        fontSize = 11.sp, color = NG.Muted
                    )
                }
                Switch(
                    checked = blockQuic,
                    onCheckedChange = { blockQuic = it; Prefs.blockQuic = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = NG.OnAccent, checkedTrackColor = NG.Teal,
                        checkedBorderColor = Color.Transparent,
                        uncheckedThumbColor = NG.Muted,
                        uncheckedTrackColor = NG.Line2,
                        uncheckedBorderColor = NG.Line2
                    )
                )
            }
        }

        // ---- پینگ DNS ----
        NgCard(title = tr("تست پینگ DNS", "DNS ping test")) {
            Text(
                tr("سرعت پاسخ DNSهای پرکاربرد را اندازه می‌گیرد؛ سبز یعنی جواب داده و سریع است.",
                    "Measures how fast common DNS servers answer; green means it replied quickly."),
                fontSize = 11.sp, color = NG.Muted
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    if (ui.dnsPinging) tr("در حال تست…", "Testing…") else tr("تست همه", "Test all"),
                    modifier = Modifier.weight(1f),
                    enabled = !ui.dnsPinging
                ) {
                    // همهٔ سرورهای همین فهرست (شامل DNSهای دستی) تست می‌شوند
                    val addrs = list.flatMap { listOf(it.primary, it.secondary) }
                        .filter { it.isNotBlank() }
                    AppState.pingDns(addrs.ifEmpty { DnsPingPresets.all() })
                }
                GhostButton(
                    tr("تست انتخاب‌شده", "Test selected"),
                    modifier = Modifier.weight(1f),
                    enabled = !ui.dnsPinging
                ) {
                    val p = DnsCatalog.byId(providerId)
                    val list = if (p != null) listOf(p.primary, p.secondary) else listOf(customP, customS)
                    AppState.pingDns(list)
                }
            }
            if (ui.dnsPings.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("نتیجه روی هر سرور در فهرست پایین نوشته شد؛ همان‌جا ببین.",
                        "Results are shown next to each server in the list below."),
                    fontSize = 10.5.sp, color = NG.Faint
                )
            }
        }

        // ---- فهرست ----
        NgCard(
            title = tr("سرورهای DNS", "DNS servers"),
            action = {
                MiniButton(tr("اعمال و اتصال", "Apply & connect"), Icons.Filled.Check) {
                    Prefs.dnsProviderId = providerId
                    val p = DnsCatalog.byId(providerId)
                    if (p != null && mode != "custom") {
                        Prefs.dnsPrimary = p.primary
                        Prefs.dnsSecondary = p.secondary
                    }
                    AppState.applyDnsNow()
                }
            }
        ) {
            NgTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = tr("جستجوی DNS…", "Search DNS…"),
                fontSize = 12.5.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CatChip(tr("همه", "All"), cat.isBlank()) { cat = "" }
            }
            Spacer(Modifier.height(6.dp))
            // ردیف‌های دسته به‌صورت دو ردیف قابل اسکرول افقی در قالب FlowRow ساده
            Column {
                DnsCatalog.categories.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                        row.forEach { (id, label) ->
                            CatChip(if (id == "gaming") tr("گیمینگ", "Gaming")
                            else if (id == "sanction") tr("ضدتحریم", "Anti-sanction")
                            else if (id == "isp") tr("اپراتور", "ISP")
                            else if (id == "public") tr("عمومی", "Public")
                            else if (id == "secure") tr("امن", "Secure")
                            else tr("خانوادگی", "Family"), cat == id) { cat = if (cat == id) "" else id }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            if (list.isEmpty()) {
                Text(tr("نتیجه‌ای نیست.", "Nothing found."), fontSize = 12.sp, color = NG.Faint)
            } else {
                list.forEach { p ->
                    DnsRow(
                        name = p.name,
                        primary = p.primary,
                        secondary = p.secondary,
                        tag = p.tag,
                        selected = providerId == p.id,
                        ping = pings[p.id] ?: ui.dnsPings.firstOrNull { it.server == p.primary }
                            ?.let { if (it.ok) it.ms else -1L },
                        quality = ui.dnsPings.firstOrNull { it.server == p.primary }
                            ?.takeIf { it.ok }?.let { r -> "±${r.jitterMs}ms · ${r.lossPct}%" },
                        onPing = {
                            pingScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                val r = top.netgozar.app.core.DnsPing.ping(p.primary, 2500)
                                withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    pings = pings + (p.id to (if (r.ok) r.ms else -1L))
                                }
                            }
                        },
                        onSelect = {
                            providerId = p.id
                            Prefs.dnsProviderId = p.id
                            Prefs.dnsPrimary = p.primary
                            Prefs.dnsSecondary = p.secondary
                            if (mode == "off") { mode = "tunnel"; Prefs.dnsMode = "tunnel" }
                            val st = top.netgozar.app.vpn.VpnState.flow.value
                            if (st.running || st.connecting) AppState.applyDnsNow()
                            else AppState.toast(tr("${p.name} انتخاب شد — با اتصال اعمال می‌شود",
                                "${p.name} selected — applies on connect"))
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
    }
}

@Composable
fun ModeRow(title: String, hint: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) Brush.horizontalGradient(listOf(NG.Teal.copy(alpha = 0.18f), NG.Cyan.copy(alpha = 0.04f)))
                else Brush.horizontalGradient(listOf(NG.Glass, NG.Glass))
            )
            .border(1.dp, if (selected) NG.Teal.copy(alpha = 0.42f) else NG.Line, shape)
            .clickable { onClick() }
            .padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(18.dp).clip(CircleShape)
                .background(if (selected) NG.Teal else Color.Transparent)
                .border(1.5.dp, if (selected) NG.Teal else NG.Line3, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Icon(Icons.Filled.Check, null, tint = NG.OnAccent, modifier = Modifier.size(12.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = NG.Text)
            Text(hint, fontSize = 10.5.sp, color = NG.Muted)
        }
    }
}

@Composable
private fun CatChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = CircleShape
    Box(
        Modifier
            .clip(shape)
            .background(if (selected) NG.Teal.copy(alpha = 0.20f) else NG.Glass)
            .border(1.dp, if (selected) NG.Teal.copy(alpha = 0.45f) else NG.Line2, shape)
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            color = if (selected) NG.Teal else NG.Muted)
    }
}

@Composable
private fun DnsRow(
    name: String,
    primary: String,
    secondary: String,
    tag: String,
    selected: Boolean,
    ping: Long?,
    quality: String? = null,
    onPing: () -> Unit,
    onSelect: () -> Unit
) {
    val shape = RoundedCornerShape(13.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 7.dp)
            .clip(shape)
            .background(
                if (selected) Brush.linearGradient(listOf(NG.Ok.copy(alpha = 0.10f), NG.Surface.copy(alpha = 0.7f)))
                else Brush.linearGradient(listOf(NG.Surface2.copy(alpha = 0.8f), NG.Surface.copy(alpha = 0.6f)))
            )
            .border(1.dp, if (selected) NG.Ok.copy(alpha = 0.45f) else NG.Line, shape)
            .clickable { onSelect() }
            .padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = NG.Text, maxLines = 1)
                Spacer(Modifier.width(6.dp))
                NgTag(tag, NG.Violet)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                if (secondary.isBlank()) primary else "$primary · $secondary",
                style = Mono.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Normal),
                color = NG.Muted, maxLines = 1
            )
        }
        // جیتر و پکت‌لاس همین DNS
        if (quality != null) {
            Text(quality, fontSize = 9.5.sp, color = NG.Muted, maxLines = 1)
            Spacer(Modifier.width(6.dp))
        }
        // پینگ همین DNS: بزن تا اندازه‌گیری شود، نتیجه همان‌جا می‌ماند
        Box(
            Modifier
                .clip(CircleShape)
                .background(
                    when {
                        ping == null -> NG.Surface3
                        ping < 0 -> NG.Danger.copy(alpha = 0.16f)
                        ping < 80 -> NG.Ok.copy(alpha = 0.16f)
                        ping < 180 -> NG.Amber.copy(alpha = 0.16f)
                        else -> NG.Surface3
                    }
                )
                .clickable { onPing() }
                .padding(horizontal = 9.dp, vertical = 5.dp)
        ) {
            Text(
                when {
                    ping == null -> tr("پینگ", "ping")
                    ping < 0 -> tr("بی‌پاسخ", "no reply")
                    else -> "$ping ms"
                },
                fontSize = 10.sp, fontWeight = FontWeight.Bold,
                color = when {
                    ping == null -> NG.Muted
                    ping < 0 -> NG.Danger
                    ping < 80 -> NG.Ok
                    ping < 180 -> NG.Amber
                    else -> NG.Muted
                }
            )
        }
        if (selected) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Filled.Check, contentDescription = null, tint = NG.Ok, modifier = Modifier.size(18.dp))
        }
    }
}
