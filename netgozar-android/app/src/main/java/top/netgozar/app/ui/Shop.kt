package top.netgozar.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppLock
import top.netgozar.app.core.AppState
import top.netgozar.app.core.DnsCatalog
import top.netgozar.app.core.IpInfo
import top.netgozar.app.core.Lang
import top.netgozar.app.core.NetCheck
import top.netgozar.app.core.NetTools
import top.netgozar.app.core.Order
import top.netgozar.app.core.Orders
import top.netgozar.app.core.Plan
import top.netgozar.app.core.Prefs
import top.netgozar.app.vpn.VpnState

/** تب «ابزارها» — همهٔ کارهای کاربردی شبکه در یک صفحه */
@Composable
fun ShopScreen(ui: AppState.Ui, onOpen: (Page) -> Unit = {}) {
    val vpn by VpnState.flow.collectAsState()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        ToolsStatus(ui, vpn.running)
        NetCheckCard(ui)
        AccessCard(ui)
        BestDnsCard(ui)

        // ---- تحریم‌شکن و دانلود ----
        NgCard(title = tr("تحریم‌شکن و دانلود", "Unblock & download"), icon = Icons.Filled.Download) {
            HubRow(Icons.Filled.Download, tr("دانلود از سایت تحریمی", "Download from a blocked site"),
                tr("اول تحریم‌شکن را روشن کن، بعد لینک را باز کن", "Turn the tunnel on, then open the link")) { onOpen(Page.DOWNLOAD) }
            HubRow(Icons.Filled.Language, tr("سایت‌های تحریمی و سایت‌های من", "Blocked sites & my sites"),
                tr("فهرست آماده، سایت‌های خودت و وضعیت باز یا بسته", "Built-in list, your own sites and open/blocked status")) { onOpen(Page.SANCTION) }
        }

        SecurityCard(ui, vpn.running, onOpen)
        MaintenanceCard(ui, onOpen)

        Spacer(Modifier.height(18.dp))
    }
}

/* ==================== نوار وضعیت ==================== */

@Composable
private fun ToolsStatus(ui: AppState.Ui, running: Boolean) {
    val en = Lang.isEn()
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        StatusTile(
            if (en) "Tunnel" else "تونل",
            if (running) (if (en) "On" else "وصل") else (if (en) "Off" else "قطع"),
            if (running) NG.Ok else NG.Faint, Modifier.weight(1f)
        )
        StatusTile(
            if (en) "Network" else "شبکه",
            if (ui.netCheck == null) "—" else "${ui.netCheck.score}",
            when {
                ui.netCheck == null -> NG.Faint
                ui.netCheck.score >= 75 -> NG.Ok
                ui.netCheck.score >= 45 -> NG.Amber
                else -> NG.Danger
            },
            Modifier.weight(1f)
        )
        StatusTile(
            "DNS",
            ui.activeDns.firstOrNull() ?: "—",
            NG.Cyan, Modifier.weight(1f)
        )
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun StatusTile(label: String, value: String, tone: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(13.dp)
    Column(
        modifier
            .clip(shape)
            .background(NG.Surface2.copy(alpha = 0.75f))
            .border(1.dp, NG.Line, shape)
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(label, fontSize = 9.5.sp, color = NG.Faint, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = tone,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/* ==================== سنجش کامل شبکه ==================== */

@Composable
private fun NetCheckCard(ui: AppState.Ui) {
    val en = Lang.isEn()
    val c = ui.netCheck
    var baseline by remember { mutableStateOf<NetCheck?>(null) }
    NgCard(title = tr("سنجش کامل شبکه", "Full network check"), icon = Icons.Filled.Speed) {
        Text(
            tr("پینگ، نوسان، افت بسته، سرعت و DNS را پشت‌سرهم می‌سنجد و یک نمره می‌دهد.",
                "Measures ping, jitter, packet loss, speed and DNS, then gives a score."),
            fontSize = 11.5.sp, color = NG.Muted
        )
        Spacer(Modifier.height(10.dp))
        if (ui.netCheckRunning) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = NG.Teal, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    tr("در حال ${ui.netCheckStep}…", "Measuring ${ui.netCheckStep}…"),
                    fontSize = 12.sp, color = NG.Muted
                )
            }
        } else {
            PrimaryButton(
                text = if (c == null) tr("شروع سنجش", "Start check") else tr("سنجش دوباره", "Check again"),
                modifier = Modifier.fillMaxWidth()
            ) { AppState.runNetCheck() }
        }

        if (c != null && !ui.netCheckRunning) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(58.dp).clip(RoundedCornerShape(17.dp))
                        .background(
                            when {
                                c.score >= 75 -> NG.Ok.copy(alpha = 0.16f)
                                c.score >= 45 -> NG.Amber.copy(alpha = 0.16f)
                                else -> NG.Danger.copy(alpha = 0.16f)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${c.score}", fontSize = 21.sp, fontWeight = FontWeight.Bold,
                        color = when {
                            c.score >= 75 -> NG.Ok
                            c.score >= 45 -> NG.Amber
                            else -> NG.Danger
                        })
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.advice, fontSize = 11.5.sp, color = NG.Text)
                    Spacer(Modifier.height(2.dp))
                    Text(c.host, fontSize = 9.5.sp, color = NG.Faint, maxLines = 1,
                        style = Mono.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Normal))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                MiniMetric(tr("پینگ", "Ping"), if (c.ping >= 0) "${c.ping} ms" else "—", NG.Cyan, Modifier.weight(1f))
                MiniMetric(tr("نوسان", "Jitter"), "${c.jitter} ms", NG.Teal, Modifier.weight(1f))
            }
            Spacer(Modifier.height(7.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                MiniMetric(tr("افت بسته", "Loss"), "${c.loss}%", if (c.loss == 0) NG.Ok else NG.Danger, Modifier.weight(1f))
                MiniMetric(tr("سرعت", "Speed"), if (c.mbps > 0) "%.1f Mbps".format(java.util.Locale.US, c.mbps) else "—", NG.Violet, Modifier.weight(1f))
            }
            Spacer(Modifier.height(7.dp))
            MiniMetric(
                tr("پاسخ DNS", "DNS answer"),
                if (c.dnsMs >= 0) "${c.dnsMs} ms" else "—",
                if (c.dnsMs in 1..150) NG.Ok else NG.Amber, Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                MiniButton(tr("ذخیره برای مقایسه", "Save for compare"), null, NG.Teal) { baseline = c }
                if (baseline != null) {
                    MiniButton(tr("پاک کردن مقایسه", "Clear compare"), null, NG.Muted) { baseline = null }
                }
            }
            val b = baseline
            if (b != null) {
                Spacer(Modifier.height(7.dp))
                val dp = c.ping - b.ping
                val ds = c.mbps - b.mbps
                Text(
                    tr(
                        "مقایسه با وضعیت ذخیره‌شده: پینگ ${if (dp <= 0) "↓" else "↑"} ${kotlin.math.abs(dp)} ms · سرعت ${if (ds >= 0) "↑" else "↓"} ${"%.1f".format(java.util.Locale.US, kotlin.math.abs(ds))} Mbps",
                        "Compared to saved: ping ${if (dp <= 0) "↓" else "↑"} ${kotlin.math.abs(dp)} ms · speed ${if (ds >= 0) "↑" else "↓"} ${"%.1f".format(java.util.Locale.US, kotlin.math.abs(ds))} Mbps"
                    ),
                    fontSize = 10.5.sp, color = NG.Muted
                )
            }
        }
    }
}

/* ==================== بررسی دسترسی (ادغام دامنه، سایت‌ها و پورت) ==================== */

@Composable
private fun AccessCard(ui: AppState.Ui) {
    val en = Lang.isEn()
    var tab by remember { mutableStateOf("sites") }

    NgCard(title = tr("بررسی دسترسی", "Access check"), icon = Icons.Filled.Public) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "sites" to tr("سایت‌ها", "Sites"),
                "domain" to tr("دامنهٔ دلخواه", "Custom domain"),
                "port" to tr("پورت", "Port")
            ).forEach { (id, label) ->
                val on = tab == id
                val shape = RoundedCornerShape(10.dp)
                Box(
                    Modifier.weight(1f)
                        .clip(shape)
                        .background(if (on) NG.Teal.copy(alpha = 0.16f) else NG.Glass)
                        .border(1.dp, if (on) NG.Teal.copy(alpha = 0.45f) else NG.Line2, shape)
                        .clickable { tab = id }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label, fontSize = 10.5.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        color = if (on) NG.Teal else NG.Muted, maxLines = 1
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        when (tab) {
            "sites" -> SitePingBody(ui, en)
            "domain" -> DomainCheckBody(en)
            else -> PortBody(ui, en)
        }
    }
}

@Composable
private fun SitePingBody(ui: AppState.Ui, en: Boolean) {
    var selected by remember { mutableStateOf(setOf("instagram", "youtube", "telegram", "openai")) }
    var custom by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    var input by remember { mutableStateOf("") }

    Text(
        tr("سایت‌های پرکاربرد را انتخاب کن تا ببینیم از مسیر فعلی باز می‌شوند یا نه.",
            "Pick common sites to see whether they open on the current route."),
        fontSize = 11.5.sp, color = NG.Muted
    )
    Spacer(Modifier.height(9.dp))
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        NetTools.sites.forEach { s ->
            val on = selected.contains(s.key)
            Pill(if (en) s.en else s.fa, on) {
                selected = if (on) selected - s.key else selected + s.key
            }
        }
    }
    Spacer(Modifier.height(9.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            NgTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = tr("سایت خودت، مثلاً example.com", "Your own site, e.g. example.com"),
                fontSize = 11.5.sp
            )
        }
        Spacer(Modifier.width(7.dp))
        MiniButton(tr("افزودن", "Add"), null, NG.Teal) {
            val host = input.trim().removePrefix("https://").removePrefix("http://").substringBefore('/')
            if (host.contains('.')) {
                custom = custom + (host to host)
                input = ""
            } else {
                AppState.toast(tr("آدرس معتبر بزن", "Enter a valid address"))
            }
        }
    }
    if (custom.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        custom.forEach { (label, host) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, fontSize = 11.sp, color = NG.Muted, modifier = Modifier.weight(1f), maxLines = 1)
                MiniButton(tr("حذف", "Remove"), null, NG.Danger) { custom = custom.filter { it.second != host } }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    PrimaryButton(
        text = if (ui.sitePingRunning) tr("در حال تست…", "Testing…") else tr("تست دسترسی", "Test reachability"),
        modifier = Modifier.fillMaxWidth(),
        enabled = !ui.sitePingRunning && (selected.isNotEmpty() || custom.isNotEmpty())
    ) {
        val list = NetTools.sites.filter { selected.contains(it.key) }
            .map { (if (en) it.en else it.fa) to it.host } + custom
        AppState.pingSites(list)
    }
    if (ui.sitePings.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        ui.sitePings.forEach { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(if (r.ok) NG.Ok else NG.Danger, 7.dp)
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.label, fontSize = 11.5.sp, color = NG.Text, maxLines = 1)
                    Text(r.host, fontSize = 9.sp, color = NG.Faint, maxLines = 1)
                }
                Text(
                    if (r.ok) "${r.ms} ms" else tr("بسته", "blocked"),
                    fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                    color = if (r.ok) NG.Ok else NG.Danger
                )
            }
        }
    }
}

@Composable
private fun DomainCheckBody(en: Boolean) {
    val vpn by VpnState.flow.collectAsState()
    var input by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<Boolean?>(null) }
    var domain by remember { mutableStateOf("") }
    var added by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun check() {
        val d = top.netgozar.app.core.SiteRules.normalize(input)
        if (d == null) {
            AppState.toast(tr("آدرس معتبر بزن", "Enter a valid address"))
            return
        }
        domain = d; added = false; running = true; open = null
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                try { IpInfo.reachable(d, 8000) } catch (_: Exception) { false }
            }
            open = r; running = false
        }
    }

    Text(
        tr("نام سایت را بزن تا ببینیم از مسیر فعلی باز می‌شود یا نه.",
            "Enter a site to see whether it opens on the current route."),
        fontSize = 11.5.sp, color = NG.Muted
    )
    Spacer(Modifier.height(9.dp))
    NgTextField(value = input, onValueChange = { input = it },
        placeholder = tr("مثلاً openai.com", "e.g. openai.com"), mono = true)
    Spacer(Modifier.height(9.dp))
    PrimaryButton(
        text = if (running) tr("در حال بررسی…", "Checking…") else tr("بررسی", "Check"),
        modifier = Modifier.fillMaxWidth(), enabled = !running
    ) { check() }

    if (domain.isNotBlank() && !running) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(domain, fontSize = 12.sp, color = NG.Text, modifier = Modifier.weight(1f), maxLines = 1)
            when (open) {
                null -> Text("—", fontSize = 11.sp, color = NG.Faint)
                true -> Text(tr("باز", "open"), fontSize = 11.sp, color = NG.Ok, fontWeight = FontWeight.Bold)
                false -> Text(tr("بسته", "blocked"), fontSize = 11.sp, color = NG.Danger, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                open == true && vpn.running -> tr("این سایت از تونل باز می‌شود.", "This site opens through the tunnel.")
                open == true -> tr("این سایت مستقیم باز می‌شود؛ تحریم نیست.", "This site opens directly; it is not blocked.")
                open == false && !vpn.running -> tr("مستقیم بسته است؛ اول تحریم‌شکن را روشن کن.", "Blocked directly; turn the tunnel on first.")
                else -> tr("حتی از تونل هم باز نشد؛ سرور یا مسیر را عوض کن.", "It did not open even through the tunnel; try another server.")
            },
            fontSize = 10.5.sp, color = NG.Muted
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (open == false && !added) {
                GhostButton(
                    text = tr("همیشه از تونل", "Always via tunnel"),
                    modifier = Modifier.weight(1f)
                ) {
                    AppState.addSite(domain); added = true
                    AppState.toast(tr("اضافه شد", "Added"))
                }
            }
            GhostButton(
                text = tr("باز کردن", "Open"), icon = Icons.Filled.OpenInNew,
                modifier = Modifier.weight(1f)
            ) { openUrlSafe("https://$domain/") }
        }
    }
}

@Composable
private fun PortBody(ui: AppState.Ui, en: Boolean) {
    var host by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf("443") }
    Text(
        tr("باز بودن یک پورت روی دامنه را از مسیر فعلی بررسی می‌کند.",
            "Checks whether a port on a domain is open on the current route."),
        fontSize = 11.5.sp, color = NG.Muted
    )
    Spacer(Modifier.height(9.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            NgTextField(value = host, onValueChange = { host = it },
                placeholder = tr("مثلاً example.com", "e.g. example.com"), mono = true, fontSize = 11.5.sp)
        }
        Box(Modifier.width(78.dp)) {
            NgTextField(
                value = portText, onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                placeholder = "443", mono = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), fontSize = 12.sp
            )
        }
    }
    Spacer(Modifier.height(9.dp))
    PrimaryButton(
        text = if (ui.portRunning) tr("در حال تست…", "Testing…") else tr("تست پورت", "Test port"),
        modifier = Modifier.fillMaxWidth(), enabled = !ui.portRunning && host.isNotBlank()
    ) {
        AppState.runPortTest(host.trim(), portText.toIntOrNull() ?: 443)
    }
    ui.portResult?.let { r ->
        Spacer(Modifier.height(9.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(if (r.open) NG.Ok else NG.Danger, 8.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                if (r.open) tr("پورت ${r.port} باز است · ${r.ms} ms", "Port ${r.port} is open · ${r.ms} ms")
                else tr("پورت ${r.port} بسته است", "Port ${r.port} is closed"),
                fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
                color = if (r.open) NG.Ok else NG.Danger
            )
        }
    }
}


/** متریک کوچک درون کارت */
@Composable
private fun MiniMetric(label: String, value: String, tone: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier
            .clip(shape)
            .background(NG.Void.copy(alpha = 0.35f))
            .border(1.dp, NG.Line, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 10.sp, color = NG.Faint, modifier = Modifier.weight(1f))
        Text(value, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = tone, maxLines = 1)
    }
}

/** چیپ قابل انتخاب سایت */
@Composable
private fun Pill(label: String, on: Boolean, onClick: () -> Unit) {
    val shape = CircleShape
    Box(
        Modifier
            .clip(shape)
            .background(if (on) NG.Teal.copy(alpha = 0.18f) else NG.Glass)
            .border(1.dp, if (on) NG.Teal.copy(alpha = 0.55f) else NG.Line2, shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            label, fontSize = 10.5.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
            color = if (on) NG.Teal else NG.Muted, maxLines = 1
        )
    }
}

/* ==================== بهترین DNS ==================== */

@Composable
private fun BestDnsCard(ui: AppState.Ui) {
    val en = Lang.isEn()
    NgCard(title = tr("بهترین DNS", "Best DNS"), icon = Icons.Filled.Cloud) {
        Text(
            tr("DNS فعلی دستگاه", "Device DNS now"),
            fontSize = 10.5.sp, color = NG.Faint
        )
        Spacer(Modifier.height(3.dp))
        Text(
            ui.activeDns.joinToString("  ·  ").ifBlank { "—" },
            style = Mono.copy(fontSize = 12.sp), color = NG.Cyan, maxLines = 2
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(
                text = if (ui.dnsBestRunning) tr("در حال تست…", "Testing…") else tr("انتخاب بهترین DNS", "Pick best DNS"),
                modifier = Modifier.weight(1f),
                enabled = !ui.dnsBestRunning
            ) { AppState.findBestDns() }
            GhostButton(
                text = tr("بروزرسانی", "Refresh"),
                modifier = Modifier.weight(0.6f)
            ) { AppState.loadActiveDns() }
        }
        if (ui.dnsBest.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                tr("انتخاب شد: ${ui.dnsBest}", "Selected: ${ui.dnsBest}"),
                fontSize = 11.sp, color = NG.Ok, fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            tr("DNS انتخاب‌شده هنگام اتصال استفاده می‌شود. برای تغییر دستی به «بیشتر ← DNS» برو.",
                "The chosen DNS is used when connecting. To change it manually, open More → DNS."),
            fontSize = 10.sp, color = NG.Faint
        )
    }
}

/* ==================== امنیت ==================== */

@Composable
private fun SecurityCard(ui: AppState.Ui, running: Boolean, onOpen: (Page) -> Unit) {
    val en = Lang.isEn()
    var confirmWipe by remember { mutableStateOf(false) }
    val lockOn = AppLock.enabled() && AppLock.hasAnyLock()
    val bio = AppLock.biometricOn()
    val dnsOk = Prefs.dnsMode != "off"
    val sanction = Prefs.sanctionMode

    NgCard(title = tr("امنیت و حریم خصوصی", "Security & privacy"), icon = Icons.Filled.Security) {
        SecRow(lockOn, tr("قفل برنامه (پین/الگو)", "App lock (PIN/pattern)"))
        SecRow(bio, tr("باز کردن با اثر انگشت", "Fingerprint unlock"))
        SecRow(running, tr("تونل روشن است", "Tunnel is on"))
        SecRow(dnsOk, tr("DNS تنظیم شده", "DNS configured"))
        SecRow(sanction, tr("سایت‌های تحریمی از تونل عبور می‌کنند", "Blocked sites go through the tunnel"))
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton(
                text = tr("تنظیمات امنیتی", "Security settings"),
                icon = Icons.Filled.Lock,
                modifier = Modifier.weight(1f)
            ) { onOpen(Page.SETTINGS) }
            GhostButton(
                text = tr("پاک‌کردن رد پا", "Clear traces"),
                icon = Icons.Filled.DeleteSweep,
                danger = true,
                modifier = Modifier.weight(1f)
            ) { confirmWipe = true }
        }
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            containerColor = NG.Surface2,
            titleContentColor = NG.Text,
            textContentColor = NG.Muted,
            shape = RoundedCornerShape(20.dp),
            title = { Text(tr("پاک‌کردن رد پا", "Clear local traces"), fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    tr("لاگ‌ها و آمار مصرف محلی پاک می‌شوند. سرورها و اشتراک دست نمی‌خورند.",
                        "Local logs and usage stats are cleared. Servers and your plan are untouched."),
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                PrimaryButton(tr("پاک کن", "Clear")) {
                    AppState.clearLocalTraces()
                    confirmWipe = false
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipe = false }) { Text(tr("انصراف", "Cancel"), color = NG.Muted) }
            }
        )
    }
}

@Composable
private fun SecRow(ok: Boolean, label: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.Error,
            contentDescription = null,
            tint = if (ok) NG.Ok else NG.Faint,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(label, fontSize = 11.5.sp, color = if (ok) NG.Text else NG.Muted, modifier = Modifier.weight(1f))
    }
}

/* ==================== پشتیبانی و نگهداری ==================== */

@Composable
private fun MaintenanceCard(ui: AppState.Ui, onOpen: (Page) -> Unit) {
    val ctx = LocalContext.current
    var showBackup by remember { mutableStateOf(false) }
    var showRestore by remember { mutableStateOf(false) }
    var restoreText by remember { mutableStateOf("") }
    var backupText by remember { mutableStateOf("") }

    NgCard(title = tr("پشتیبانی و نگهداری", "Support & maintenance"), icon = Icons.Filled.SupportAgent) {
        HubRow(Icons.Filled.SupportAgent, tr("پشتیبانی و تیکت", "Support & tickets"),
            tr("پیام بفرست و پاسخ را همین‌جا ببین", "Send a message and see the reply")) { onOpen(Page.SUPPORT) }
        HubRow(Icons.Filled.BugReport, tr("عیب‌یابی", "Diagnostics"),
            tr("مرحله‌به‌مرحله بررسی کن کجا مشکل دارد", "Step-by-step check of what fails")) { onOpen(Page.TOOLS) }
        HubRow(Icons.Filled.Language, tr("گزارش‌ها", "Logs"),
            tr("آخرین رویدادهای برنامه", "Recent app events")) { onOpen(Page.LOGS) }
        HubRow(Icons.Filled.SupportAgent, tr("راهنما و عیب‌یابی سریع", "Guide & quick fixes"),
            tr("هر دکمه و مسیر حل مشکل‌های رایج", "Every button and fixes for common issues")) { onOpen(Page.HELP) }

        Spacer(Modifier.height(8.dp))
        PrimaryButton(
            text = tr("ارسال گزارش شبکه به پشتیبانی", "Send network report to support"),
            icon = Icons.Filled.Send,
            modifier = Modifier.fillMaxWidth(),
            enabled = !ui.ticketBusy
        ) { AppState.sendNetworkReport() }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton(
                text = tr("پشتیبان‌گیری", "Backup"),
                icon = Icons.Filled.Backup,
                modifier = Modifier.weight(1f)
            ) {
                backupText = NetTools.backup()
                showBackup = true
            }
            GhostButton(
                text = tr("بازیابی", "Restore"),
                icon = Icons.Filled.Restore,
                modifier = Modifier.weight(1f)
            ) { restoreText = ""; showRestore = true }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            tr("پشتیبان شامل سرورها، گروه‌ها، DNS و تنظیمات است و فقط روی گوشی خودت می‌ماند.",
                "The backup holds servers, groups, DNS and settings and stays on your phone."),
            fontSize = 10.sp, color = NG.Faint
        )
    }

    if (showBackup) {
        AlertDialog(
            onDismissRequest = { showBackup = false },
            containerColor = NG.Surface2,
            titleContentColor = NG.Text,
            shape = RoundedCornerShape(20.dp),
            title = { Text(tr("پشتیبان تنظیمات", "Settings backup"), fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column {
                    Box(
                        Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(11.dp))
                            .background(NG.Void.copy(alpha = 0.55f))
                            .border(1.dp, NG.Line2, RoundedCornerShape(11.dp))
                            .padding(9.dp)
                    ) {
                        Text(
                            backupText,
                            style = Mono.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Normal),
                            color = NG.Muted
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    GhostButton(
                        text = tr("کپی متن پشتیبان", "Copy backup text"),
                        icon = Icons.Filled.ContentCopy,
                        modifier = Modifier.fillMaxWidth()
                    ) { AppState.copyText(ctx, backupText, tr("پشتیبان کپی شد", "Backup copied")) }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackup = false }) { Text(tr("بستن", "Close"), color = NG.Muted) }
            }
        )
    }

    if (showRestore) {
        AlertDialog(
            onDismissRequest = { showRestore = false },
            containerColor = NG.Surface2,
            titleContentColor = NG.Text,
            shape = RoundedCornerShape(20.dp),
            title = { Text(tr("بازیابی تنظیمات", "Restore settings"), fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column {
                    NgTextField(
                        value = restoreText,
                        onValueChange = { restoreText = it },
                        placeholder = tr("متن پشتیبان را اینجا بچسبان", "Paste the backup text here"),
                        singleLine = false, minLines = 6, mono = true, fontSize = 9.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr("سرورها و تنظیمات فعلی با محتوای پشتیبان جایگزین می‌شوند.",
                            "Current servers and settings will be replaced by the backup."),
                        fontSize = 10.sp, color = NG.Amber
                    )
                }
            },
            confirmButton = {
                PrimaryButton(tr("بازیابی", "Restore"), enabled = restoreText.isNotBlank()) {
                    AppState.restoreBackup(restoreText)
                    showRestore = false
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestore = false }) { Text(tr("انصراف", "Cancel"), color = NG.Muted) }
            }
        )
    }
}

@Composable
private fun HubRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 7.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(NG.Surface2, NG.Surface.copy(alpha = 0.7f))))
            .border(1.dp, NG.Line, shape)
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                .background(NG.Teal.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = NG.Teal, modifier = Modifier.size(18.dp)) }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = NG.Text)
            Text(subtitle, fontSize = 10.5.sp, color = NG.Muted, maxLines = 2)
        }
    }
}

private fun openUrlSafe(url: String) {
    val ctx = AppState.context() ?: return
    try {
        ctx.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {}
}

/* ==================== خرید و تمدید (داخل «اشتراک من») ==================== */

/** پلن‌ها + حجم دلخواه */
@Composable
fun PlansSection(ui: AppState.Ui) {
    val catalog = ui.catalog
    var gbText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { AppState.loadCatalog() }

    NgCard(
        title = tr("خرید و تمدید", "Buy & renew"),
        icon = Icons.Filled.ShoppingCart,
        action = {
            MiniButton(tr("بروزرسانی", "Refresh"), Icons.Filled.Refresh) { AppState.loadCatalog(true) }
        }
    ) {
        if (catalog.plans.isEmpty()) {
            if (ui.loadingCatalog) {
                Text(tr("در حال دریافت پلن‌ها…", "Loading plans…"), fontSize = 12.sp, color = NG.Muted)
            } else {
                Text(tr("پلنی برای نمایش نیست.", "No plans available."), fontSize = 12.sp, color = NG.Faint)
            }
        } else {
            catalog.plans.forEach { p ->
                PlanRow(p, busy = ui.loadingCatalog)
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (catalog.pricePerGb > 0) {
        NgCard(title = tr("حجم دلخواه", "Custom traffic"), icon = Icons.Filled.ShoppingCart) {
            Text(
                tr(
                    "هر گیگ ${Orders.money(catalog.pricePerGb)} تومان · حداقل ${catalog.minGb.toInt()} گیگ",
                    "${Orders.money(catalog.pricePerGb)} Toman per GB · minimum ${catalog.minGb.toInt()} GB"
                ),
                fontSize = 11.5.sp, color = NG.Muted
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    NgTextField(
                        value = gbText,
                        onValueChange = { gbText = it.filter(Char::isDigit) },
                        placeholder = tr("مثلاً ۲۵", "e.g. 25"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Spacer(Modifier.width(8.dp))
                PrimaryButton(
                    text = tr("خرید", "Buy"),
                    enabled = gbText.toDoubleOrNull() != null && !ui.loadingCatalog
                ) {
                    val gb = gbText.toDoubleOrNull() ?: return@PrimaryButton
                    AppState.buyCustom(gb)
                }
            }
            val amount = (gbText.toDoubleOrNull() ?: 0.0) * catalog.pricePerGb
            if (amount > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    tr("مبلغ: ${Orders.money(amount.toInt())} تومان", "Amount: ${Orders.money(amount.toInt())} Toman"),
                    fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NG.Cyan
                )
            }
        }
    }
}

/** سفارش‌های کاربر + پرداخت سفارش فعال */
@Composable
fun OrdersSection(ui: AppState.Ui) {
    val ctx = LocalContext.current

    ui.activeOrder?.let { o ->
        NgCard(title = tr("پرداخت سفارش", "Pay order"), icon = Icons.Filled.Upload) {
            LabelValue(tr("شماره سفارش", "Order"), "#${o.orderId}", NG.Text)
            LabelValue(tr("کد پیگیری", "Tracking code"), o.code, NG.Cyan)
            LabelValue(tr("مبلغ", "Amount"), "${Orders.money(o.amount)} ${tr("تومان", "Toman")}", NG.Acid)
            if (o.gb > 0) LabelValue(tr("حجم", "Traffic"), "${fmtGb(o.gb)} GB")
            if (o.days > 0) LabelValue(tr("مدت", "Duration"), tr("${o.days} روز", "${o.days} days"))

            val card = o.card.ifBlank { ui.catalog.card }
            val holder = o.holder.ifBlank { ui.catalog.holder }
            if (card.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp))
                        .background(NG.Void.copy(alpha = 0.60f))
                        .border(1.dp, NG.Line2, RoundedCornerShape(11.dp)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("شماره کارت", "Card number"), fontSize = 10.5.sp, color = NG.Faint)
                        Text(card, style = Mono.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = NG.Cyan)
                        if (holder.isNotBlank()) Text(holder, fontSize = 11.sp, color = NG.Muted)
                    }
                    Icon(
                        Icons.Filled.ContentCopy, null, tint = NG.Teal,
                        modifier = Modifier.size(18.dp).clickable {
                            AppState.copyText(ctx, card, tr("شماره کارت کپی شد", "Card number copied"))
                        }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            ReceiptPicker(busy = ui.sendingReceipt, enabled = o.orderId > 0) { bytes, note ->
                AppState.sendReceipt(o.orderId, bytes, note)
            }
            Spacer(Modifier.height(8.dp))
            GhostButton(text = tr("انصراف", "Dismiss"), modifier = Modifier.fillMaxWidth()) {
                AppState.closePay()
            }
        }
    }

    NgCard(
        title = tr("سفارش‌های من", "My orders"),
        icon = Icons.Filled.ShoppingCart,
        action = {
            MiniButton(tr("بروزرسانی", "Refresh"), Icons.Filled.Refresh) { AppState.loadOrders() }
        }
    ) {
        if (ui.loadingOrders && ui.orders.isEmpty()) {
            Text(tr("در حال دریافت…", "Loading…"), fontSize = 12.sp, color = NG.Muted)
        } else if (ui.orders.isEmpty()) {
            Text(tr("سفارشی ثبت نشده است.", "No orders yet."), fontSize = 12.sp, color = NG.Faint)
        } else {
            ui.orders.forEach { o ->
                OrderRow(o)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun PlanRow(p: Plan, busy: Boolean) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(NG.Surface2, NG.Surface.copy(alpha = 0.70f))))
            .border(1.dp, NG.Line, shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(p.name, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = NG.Text)
            Spacer(Modifier.height(2.dp))
            Text(
                tr("${fmtGb(p.gb)} گیگ · ${p.days} روز", "${fmtGb(p.gb)} GB · ${p.days} days"),
                fontSize = 11.sp, color = NG.Muted
            )
            Text(
                "${Orders.money(p.price)} ${tr("تومان", "Toman")}",
                style = Mono.copy(fontSize = 12.sp), color = NG.Acid
            )
        }
        PrimaryButton(text = tr("خرید", "Buy"), enabled = !busy) { AppState.buyPlan(p) }
    }
}

internal fun fmtGb(v: Double): String =
    if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)

@Composable
private fun OrderRow(o: Order) {
    val (tone, label) = when (o.status) {
        "approved" -> NG.Ok to tr("تأیید شده", "Approved")
        "rejected" -> NG.Danger to tr("رد شده", "Rejected")
        else -> NG.Amber to tr("در انتظار بررسی", "Pending")
    }
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(NG.Void.copy(alpha = 0.45f))
            .border(1.dp, NG.Line, shape)
            .padding(11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("#${o.id}", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = NG.Text)
            Spacer(Modifier.width(6.dp))
            NgTag(label, tone)
            Spacer(Modifier.weight(1f))
            if (o.hasReceipt) NgTag(tr("رسید ثبت شده", "receipt sent"), NG.Blue)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            tr(
                "${fmtGb(o.gb)} گیگ · ${o.days} روز · ${Orders.money(o.amount)} تومان",
                "${fmtGb(o.gb)} GB · ${o.days} days · ${Orders.money(o.amount)} Toman"
            ),
            fontSize = 11.5.sp, color = NG.Muted
        )
        if (o.note.isNotBlank()) Text(o.note, fontSize = 11.sp, color = NG.Amber)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                tr("کد: ${o.code}", "Code: ${o.code}"),
                style = Mono.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Normal), color = NG.Faint
            )
            Spacer(Modifier.weight(1f))
            if (o.pending) {
                MiniButton(if (o.hasReceipt) tr("رسید جدید", "New receipt") else tr("ارسال رسید", "Send receipt"),
                    Icons.Filled.Upload) { AppState.openPayFor(o) }
            } else {
                MiniButton(tr("کپی", "Copy"), Icons.Filled.ContentCopy) {
                    AppState.copyText(ctx, o.code, tr("کد کپی شد", "Code copied"))
                }
            }
        }
    }
}

/** انتخاب عکس رسید از گالری و ارسال آن */
@Composable
private fun ReceiptPicker(busy: Boolean, enabled: Boolean, onSend: (ByteArray, String) -> Unit) {
    val ctx = LocalContext.current
    var note by remember { mutableStateOf("") }
    var pickedName by remember { mutableStateOf("") }
    var pickedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var error by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
            when {
                bytes.size < 200 -> error = tr("فایل معتبر نیست", "Invalid file")
                bytes.size > 8 * 1024 * 1024 -> error = tr("حجم عکس باید کمتر از ۸ مگابایت باشد", "Image must be under 8 MB")
                !isImage(bytes) -> error = tr("فقط تصویر JPG، PNG یا WEBP", "Only JPG, PNG or WEBP")
                else -> {
                    pickedBytes = bytes
                    pickedName = "${bytes.size / 1024} KB"
                    error = ""
                }
            }
        } catch (_: Exception) {
            error = tr("خواندن فایل ناموفق بود", "Could not read the file")
        }
    }

    Text(
        tr("بعد از کارت‌به‌کارت، عکس رسید را اینجا بفرست.",
            "After the transfer, send a photo of the receipt here."),
        fontSize = 11.5.sp, color = NG.Muted
    )
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GhostButton(
            text = if (pickedBytes == null) tr("انتخاب عکس", "Choose image") else tr("تغییر عکس", "Change image"),
            icon = Icons.Filled.Upload,
            modifier = Modifier.weight(1f),
            enabled = enabled && !busy
        ) { picker.launch("image/*") }
        PrimaryButton(
            text = if (busy) tr("در حال ارسال…", "Sending…") else tr("ارسال رسید", "Send receipt"),
            modifier = Modifier.weight(1f),
            enabled = pickedBytes != null && !busy
        ) { pickedBytes?.let { onSend(it, note) } }
    }
    if (pickedName.isNotBlank()) {
        Spacer(Modifier.height(6.dp))
        Text(tr("انتخاب شد: $pickedName", "Selected: $pickedName"), fontSize = 11.sp, color = NG.Ok)
    }
    if (error.isNotBlank()) {
        Spacer(Modifier.height(6.dp))
        Text(error, fontSize = 11.sp, color = NG.Danger)
    }
    Spacer(Modifier.height(8.dp))
    NgTextField(value = note, onValueChange = { note = it }, placeholder = tr("توضیح (اختیاری)", "Note (optional)"))
}

internal fun isImage(b: ByteArray): Boolean {
    if (b.size < 12) return false
    val png = b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte()
    val jpg = b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte()
    val gif = b[0] == 'G'.code.toByte() && b[1] == 'I'.code.toByte()
    val webp = b[0] == 'R'.code.toByte() && b[8] == 'W'.code.toByte()
    return png || jpg || gif || webp
}

/** فرم خرید: شمارهٔ موبایل + کارت + رسید. هیچ چیزی پیش از تأیید مدیر فعال نمی‌شود. */
@Composable
fun CheckoutDialog(ui: AppState.Ui) {
    val c = ui.checkout ?: return
    val ctx = LocalContext.current
    val en = Lang.isEn()
    var phone by remember(c) { mutableStateOf(Prefs.phone.ifBlank { "" }) }
    var email by remember(c) { mutableStateOf(Prefs.recoverEmail) }
    var note by remember(c) { mutableStateOf("") }
    var picked by remember(c) { mutableStateOf<ByteArray?>(null) }
    var pickedName by remember(c) { mutableStateOf("") }
    var localError by remember(c) { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
            when {
                bytes.size < 200 -> localError = tr("فایل معتبر نیست", "Invalid file")
                bytes.size > 8 * 1024 * 1024 -> localError = tr("حجم عکس باید کمتر از ۸ مگابایت باشد", "Image must be under 8 MB")
                !isImage(bytes) -> localError = tr("فقط تصویر JPG، PNG یا WEBP", "Only JPG, PNG or WEBP")
                else -> {
                    picked = bytes
                    pickedName = "${bytes.size / 1024} KB"
                    localError = ""
                }
            }
        } catch (_: Exception) {
            localError = tr("خواندن فایل ناموفق بود", "Could not read the file")
        }
    }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = { if (!ui.checkoutBusy) AppState.closeCheckout() },
        containerColor = NG.Surface2,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                tr("خرید ${c.title}", "Buy ${c.title}"),
                color = NG.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LabelValue(tr("حجم", "Traffic"), if (c.gb > 0) "${fmtGb(c.gb)} GB" else "—", NG.Text)
                LabelValue(tr("مدت", "Duration"), tr("${c.days} روز", "${c.days} days"), NG.Text)
                LabelValue(tr("مبلغ", "Amount"), "${Orders.money(c.amount)} ${tr("تومان", "Toman")}", NG.Acid)

                val card = ui.catalog.card
                val holder = ui.catalog.holder
                if (card.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp))
                            .background(NG.Void.copy(alpha = 0.60f))
                            .border(1.dp, NG.Line2, RoundedCornerShape(11.dp)).padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("شماره کارت", "Card number"), fontSize = 10.5.sp, color = NG.Faint)
                            Text(card, style = Mono.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = NG.Cyan)
                            if (holder.isNotBlank()) Text(holder, fontSize = 11.sp, color = NG.Muted)
                        }
                        Icon(
                            Icons.Filled.ContentCopy, null, tint = NG.Teal,
                            modifier = Modifier.size(18.dp).clickable {
                                AppState.copyText(ctx, card, tr("شماره کارت کپی شد", "Card number copied"))
                            }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(tr("شمارهٔ موبایل", "Mobile number"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = NG.Muted)
                Spacer(Modifier.height(5.dp))
                NgTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' } },
                    placeholder = "09123456789",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    mono = true
                )
                Spacer(Modifier.height(9.dp))
                Text(tr("ایمیل (اختیاری — برای بازیابی سریال)", "Email (optional — for serial recovery)"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = NG.Muted)
                Spacer(Modifier.height(5.dp))
                NgTextField(
                    value = email,
                    onValueChange = { email = it.trim() },
                    placeholder = "name@example.com",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    mono = true
                )
                Spacer(Modifier.height(12.dp))
                Text(tr("عکس رسید پرداخت", "Payment receipt photo"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = NG.Muted)
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(
                        text = if (picked == null) tr("انتخاب عکس", "Choose image") else tr("تغییر عکس", "Change image"),
                        icon = Icons.Filled.Upload,
                        modifier = Modifier.weight(1f),
                        enabled = !ui.checkoutBusy
                    ) { picker.launch("image/*") }
                    if (picked != null) {
                        Text(pickedName, fontSize = 11.sp, color = NG.Ok, modifier = Modifier.align(Alignment.CenterVertically))
                    }
                }
                Spacer(Modifier.height(8.dp))
                NgTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = tr("توضیح (اختیاری)", "Note (optional)")
                )

                val err = ui.checkoutError.ifBlank { localError }
                if (err.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(err, fontSize = 11.5.sp, color = NG.Danger)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("پس از تأیید مدیر، حجم به اشتراک همین شماره اضافه می‌شود.",
                        "After admin approval, the traffic is added to this number's subscription."),
                    fontSize = 10.5.sp, color = NG.Faint
                )
            }
        },
        confirmButton = {
            PrimaryButton(
                text = if (ui.checkoutBusy) tr("در حال ثبت…", "Sending…") else tr("ثبت سفارش و ارسال رسید", "Submit & send receipt"),
                enabled = !ui.checkoutBusy
            ) { AppState.submitCheckout(phone, picked, note, email) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = { AppState.closeCheckout() }) {
                Text(tr("انصراف", "Cancel"), color = NG.Muted)
            }
        }
    )
}
