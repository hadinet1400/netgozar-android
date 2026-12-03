package top.netgozar.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import top.netgozar.app.R
import top.netgozar.app.core.AppState
import top.netgozar.app.core.IpInfo
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Prefs
import top.netgozar.app.vpn.VpnState

@Composable
fun HomeScreen(
    ui: AppState.Ui,
    vpn: VpnState.Snapshot,
    onToggle: () -> Unit,
    onGoServers: () -> Unit,
    onGoAccount: () -> Unit = onGoServers,
    onToggleDnsOnly: () -> Unit = onToggle
) {
    val en = Lang.isEn()
    val selected = ui.servers.firstOrNull { it.id == ui.selectedId } ?: ui.servers.firstOrNull()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        // ---- بنر هدیهٔ تحریم‌شکن ----
        if (ui.showTrialBanner) {
            TrialBanner(gb = ui.trialGb, onClose = { AppState.dismissTrialBanner() })
        }

        // ---- بنر حمایت مالی: هر سه روز یک بار ----
        DonateBanner(ui)

        // ---- صحنهٔ اتصال ----
        NgCard(big = true) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                // در حین اتصال هم دکمه زنده است تا کاربر بتواند متوقفش کند
                ConnectOrbit(
                    running = vpn.running,
                    connecting = vpn.connecting,
                    enabled = true,
                    onClick = onToggle
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    when {
                        vpn.connecting -> stringResource(R.string.connecting)
                        vpn.running && vpn.dnsOnly -> tr("بدون سرور", "Server-free")
                        vpn.running -> stringResource(R.string.connected)
                        else -> stringResource(R.string.disconnected)
                    },
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        vpn.connecting -> NG.Amber
                        vpn.running -> NG.Ok
                        else -> NG.Text
                    }
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (vpn.dnsOnly) tr("DNS تحریم‌شکن · بدون نیاز به سرور", "Anti-sanction DNS · no server needed")
                    else selected?.name?.ifBlank { selected.address } ?: stringResource(R.string.no_servers),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NG.Muted,
                    maxLines = 1
                )
                // IP خروجی بلافاصله بعد از اتصال، همان‌جا کنار دکمه دیده شود
                if (vpn.running && !vpn.dnsOnly) {
                    val t = ui.ipTunnel
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (t != null && t.flag.isNotEmpty()) {
                            Text(t.flag, fontSize = 15.sp)
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            when {
                                t == null -> tr("خواندن آدرس خروجی…", "Reading exit address…")
                                else -> {
                                    val place = IpInfo.countryLabel(t, !en).ifBlank { t.country }
                                    listOf(t.ip, place).filter { it.isNotBlank() }.joinToString(" · ")
                                }
                            },
                            style = Mono.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Normal),
                            color = if (t == null) NG.Faint else NG.Ok,
                            maxLines = 1
                        )
                    }
                }
                if (vpn.running) {
                    Spacer(Modifier.height(8.dp))
                    SessionTimer(vpn.since)
                }
                if (vpn.error.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(vpn.error, fontSize = 11.5.sp, color = NG.Danger, maxLines = 3,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                Spacer(Modifier.height(14.dp))
                if (vpn.running || vpn.connecting) {
                    GhostButton(
                        text = if (vpn.connecting) {
                            if (en) "Stop connecting" else "توقف اتصال"
                        } else stringResource(R.string.disconnect),
                        danger = true,
                        enabled = true,
                        modifier = Modifier.fillMaxWidth()
                    ) { onToggle() }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(
                            text = stringResource(R.string.connect),
                            icon = Icons.Filled.PowerSettingsNew,
                            modifier = Modifier.weight(1.6f)
                        ) { onToggle() }
                        GhostButton(
                            text = stringResource(R.string.test_all),
                            icon = Icons.Filled.NetworkCheck,
                            modifier = Modifier.weight(1f)
                        ) { AppState.pingAll() }
                    }
                }
            }
        }

        // ---- پایداری اینترنت ----
        StabilityCard(ui)

        // ---- IP فعلی و IP تونل ----
        NgCard(title = tr("آدرس IP", "IP address")) {
            IpRow(tr("IP فعلی", "Current IP"), ui.ipNow, NG.Text)
            Spacer(Modifier.height(8.dp))
            HLine()
            Spacer(Modifier.height(8.dp))
            IpRow(
                tr("IP تونل", "Tunnel IP"),
                ui.ipTunnel,
                NG.Ok,
                empty = if (vpn.running) tr("در حال خواندن…", "reading…") else tr("اتصال برقرار نیست", "not connected")
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (ui.ipNow != null && ui.ipTunnel != null && ui.ipNow.ip != ui.ipTunnel.ip) {
                    Text(
                        tr("آدرس خروجی عوض شد؛ تونل فعال است.", "Exit address changed; the tunnel is working."),
                        fontSize = 10.5.sp, color = NG.Ok, modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                MiniButton(tr("بروزرسانی", "Refresh"), Icons.Filled.Refresh) { AppState.refreshIp() }
            }
        }

        // ---- حالت بدون سرور: فقط DNS ----
        DnsOnlyCard(vpn, onToggleDnsOnly)

        // ---- متریک‌ها ----
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard(stringResource(R.string.download), bytesText(vpn.down), icon = Icons.Filled.ArrowDownward,
                tone = NG.Cyan, modifier = Modifier.weight(1f))
            MetricCard(stringResource(R.string.upload), bytesText(vpn.up), icon = Icons.Filled.ArrowUpward,
                tone = NG.Violet, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard(
                if (en) "Traffic" else "حجم",
                if (ui.plan.total > 0) bytesText(ui.plan.used) else "—",
                foot = if (ui.plan.total > 0) (if (en) "of " else "از ") + bytesText(ui.plan.total)
                else (if (en) "Unlimited" else "نامحدود"),
                icon = Icons.Filled.DataUsage, tone = NG.Amber, modifier = Modifier.weight(1f)
            )
            MetricCard(
                stringResource(R.string.days_left),
                if (ui.plan.daysLeft >= 0) "${ui.plan.daysLeft}" else "—",
                icon = Icons.Filled.CalendarMonth, tone = NG.Acid, modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(12.dp))

        // ---- سرور فعال ----
        NgCard(
            title = if (en) "Current server" else "سرور فعال",
            icon = Icons.Filled.PowerSettingsNew,
            action = {
                MiniButton(stringResource(R.string.servers), null) { onGoServers() }
            }
        ) {
            if (selected == null) {
                Text(stringResource(R.string.no_servers), fontSize = 12.5.sp, color = NG.Faint)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(11.dp))
                            .background(NG.Void.copy(alpha = 0.55f))
                            .border(1.dp, NG.Line, RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            selected.type.take(1).uppercase(),
                            fontWeight = FontWeight.Bold, fontSize = 15.sp, color = NG.Teal
                        )
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(selected.name.ifBlank { selected.address }, fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp, color = NG.Text, maxLines = 1)
                        Text(
                            "${selected.address}:${selected.port}",
                            style = Mono.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                            color = NG.Muted, maxLines = 1
                        )
                    }
                    NgTag(selected.network.uppercase(), NG.Blue)
                    Spacer(Modifier.width(5.dp))
                    NgTag(selected.security.uppercase(), if (selected.security == "reality") NG.Violet else NG.Muted)
                }
            }
        }

        Spacer(Modifier.height(18.dp))
    }
}

/** یک ردیف IP با پرچم، نام کشور و شهر */
@Composable
private fun IpRow(label: String, info: IpInfo.Info?, tone: Color, empty: String = "—") {
    val en = Lang.isEn()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 11.sp, color = NG.Muted)
            if (info == null || info.ip.isBlank()) {
                Text(empty, fontSize = 13.sp, color = NG.Faint, fontWeight = FontWeight.Bold)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (info.flag.isNotEmpty()) {
                        Text(info.flag, fontSize = 17.sp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(info.ip, style = Mono.copy(fontSize = 13.5.sp), color = tone, maxLines = 1)
                }
                val country = IpInfo.countryLabel(info, !en)
                val place = listOf(country, info.city).filter { it.isNotBlank() }.joinToString(" · ")
                if (place.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(place, fontSize = 10.5.sp, color = NG.Muted, maxLines = 1)
                }
                if (info.org.isNotBlank()) {
                    Text(info.org, fontSize = 9.5.sp, color = NG.Faint, maxLines = 1)
                }
            }
        }
    }
}

/** حالت بدون سرور: فقط DNS از تونل عبور می‌کند و از DNS تحریم‌شکن می‌آید */
@Composable
private fun DnsOnlyCard(vpn: VpnState.Snapshot, onToggle: () -> Unit) {
    val en = Lang.isEn()
    val on = vpn.running && vpn.dnsOnly
    var menu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    val current = Prefs.dnsOnlyServer.ifBlank { "178.22.122.100" }
    val label = DNS_OPTIONS.firstOrNull { it.first == current }?.second ?: (if (en) "Custom DNS" else "DNS دلخواه")

    fun apply(ip: String) {
        val clean = ip.trim()
        if (!clean.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$"))) {
            AppState.toast(if (en) "Enter a valid IP like 178.22.122.100" else "یک IP درست وارد کن، مثل 178.22.122.100")
            return
        }
        Prefs.dnsOnlyServer = clean
        Prefs.dnsPrimary = clean
        // اگر همین حالا روشن است، برای اعمال، یک بار قطع/وصل می‌شود
        if (on) onToggle()
    }

    NgCard(title = tr("بدون سرور (DNS تحریم‌شکن)", "Server-free (anti-sanction DNS)"), icon = Icons.Filled.Public) {
        Text(
            tr("بدون خرید سرور، فقط پرس‌وجوی DNS از مسیر تحریم‌شکن می‌رود و سایت‌هایی که با DNS باز می‌شوند کار می‌کنند. سرعت و مصرف اینترنت عوض نمی‌شود.",
                "Without a server, only DNS goes through the anti-sanction route, so sites that open with DNS work. Your speed and data usage stay the same."),
            fontSize = 11.sp, color = NG.Muted
        )
        Spacer(Modifier.height(9.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(NG.Void.copy(alpha = 0.55f))
                        .border(1.dp, NG.Line2, RoundedCornerShape(11.dp))
                        .clickable { menu = true }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("DNS تحریم‌شکن", "Anti-sanction DNS"), fontSize = 10.sp, color = NG.Faint)
                        Text(label, fontSize = 12.sp, color = NG.Text, maxLines = 1)
                        // آدرس واقعی همین‌جا دیده می‌شود تا معلوم باشد به کدام وصل است
                        Text(current, style = Mono.copy(fontSize = 10.sp), color = NG.Teal, maxLines = 1)
                    }
                    Text("▾", fontSize = 12.sp, color = NG.Muted)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = NG.Surface3) {
                    DNS_OPTIONS.forEach { (ip, name) ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(name, color = NG.Text, fontSize = 12.5.sp)
                                    Text(ip, style = Mono.copy(fontSize = 10.sp), color = NG.Muted)
                                }
                            },
                            onClick = {
                                menu = false
                                apply(ip)
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(tr("DNS دلخواه…", "Custom DNS…"), color = NG.Teal, fontSize = 12.5.sp) },
                        onClick = { menu = false; draft = current; editing = true }
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            // ویرایش همان‌جا، بدون رفتن به صفحهٔ دیگر
            SquareIconEdit {
                draft = current
                editing = true
            }
            Spacer(Modifier.width(6.dp))
            androidx.compose.material3.Switch(
                checked = on,
                onCheckedChange = { onToggle() },
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = NG.OnAccent, checkedTrackColor = NG.Teal,
                    uncheckedThumbColor = NG.Muted, uncheckedTrackColor = NG.Line2
                )
            )
        }
        if (on) {
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(NG.Ok, 7.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    tr("فعال است — همهٔ پرس‌وجوها به $current می‌رود", "Active — all queries go to $current"),
                    fontSize = 10.5.sp, color = NG.Ok
                )
            }
        } else {
            Spacer(Modifier.height(7.dp))
            Text(
                tr("برای حالت کامل (همهٔ سایت‌ها و سرعت ثابت) از دکمهٔ اتصال بالا استفاده کن.",
                    "For the full mode (all sites and steady speed), use the connect button above."),
                fontSize = 10.sp, color = NG.Faint
            )
        }
    }

    if (editing) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { editing = false },
            containerColor = NG.Surface2,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    tr("آدرس DNS تحریم‌شکن", "Anti-sanction DNS address"),
                    color = NG.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp
                )
            },
            text = {
                Column {
                    NgTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = "178.22.122.100",
                        mono = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr("آدرس سرور DNS را وارد کن. همین لحظه اعمال و ذخیره می‌شود.",
                            "Enter the DNS server address. It is saved and applied right away."),
                        fontSize = 10.5.sp, color = NG.Faint
                    )
                }
            },
            confirmButton = {
                PrimaryButton(tr("ذخیره و اعمال", "Save & apply")) {
                    apply(draft)
                    editing = false
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { editing = false }) {
                    Text(tr("انصراف", "Cancel"), color = NG.Muted)
                }
            }
        )
    }
}

/** دکمهٔ ریز ویرایش کنار انتخاب DNS */
@Composable
private fun SquareIconEdit(onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
            .background(NG.Glass)
            .border(1.dp, NG.Line2, RoundedCornerShape(10.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Filled.Edit, null, tint = NG.Teal, modifier = Modifier.size(15.dp))
    }
}

/** گزینه‌های DNS برای حالت بدون سرور */
private val DNS_OPTIONS = listOf(
    "178.22.122.100" to "شکن (Shecan)",
    "185.51.200.2" to "شکن ۲ (Shecan)",
    "10.202.10.10" to "رادار (Radar)",
    "78.157.42.100" to "الکترو (Electro)",
    "185.55.226.26" to "بگذر (Begzar)",
    "94.103.125.157" to "شِلتر (Shelter)",
    "10.202.10.202" to "۴۰۳ (403)",
    "94.140.14.14" to "AdGuard",
    "1.1.1.1" to "Cloudflare",
    "8.8.8.8" to "Google"
)

/** بنر حمایت مالی: هر سه روز یک بار بالای خانه می‌آید و قابل بستن است */
@Composable
private fun DonateBanner(ui: AppState.Ui) {
    val en = Lang.isEn()
    val d = ui.siteInfo
    if (!d.donateEnabled) return
    val due = remember { System.currentTimeMillis() - Prefs.donateBannerAt >= 3L * 24 * 3600 * 1000 }
    var closed by remember { mutableStateOf(false) }
    if (!due || closed) return
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(18.dp)

    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(NG.Amber.copy(alpha = 0.16f), NG.Magenta.copy(alpha = 0.10f), NG.Surface)
                )
            )
            .border(1.dp, NG.Amber.copy(alpha = 0.35f), shape)
            .padding(15.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
                    .background(NG.Amber.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.CardGiftcard, null, tint = NG.Amber, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (en) "Help keep NetGozar running" else "کمک کنید نت‌گذر پایدار بمونه",
                    fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = NG.Text
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    d.donateText.ifBlank {
                        if (en) "A small donation keeps the servers and updates alive."
                        else "با یک کمک کوچک، سرورها و بروزرسانی‌ها پایدار می‌مانند."
                    },
                    fontSize = 10.5.sp, color = NG.Muted, maxLines = 3
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (d.donateCard.isNotBlank()) {
                        MiniButton(tr("کپی کارت", "Copy card"), Icons.Filled.ContentCopy, NG.Teal) {
                            AppState.copyText(ctx, d.donateCard, tr("شماره کارت کپی شد", "Card number copied"))
                        }
                    }
                    if (d.donateLink.isNotBlank()) {
                        MiniButton(tr("حمایت آنلاین", "Support online"), Icons.Filled.OpenInNew, NG.Cyan) {
                            try {
                                ctx.startActivity(
                                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(d.donateLink))
                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (_: Exception) { }
                        }
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier.size(26.dp).clip(CircleShape)
                    .background(NG.Glass2)
                    .clickable {
                        Prefs.donateBannerAt = System.currentTimeMillis()
                        closed = true
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("✕", fontSize = 11.sp, color = NG.Muted)
            }
        }
    }
}

/** حلقهٔ اتصال: مدارهای چرخان + دکمهٔ مرکزی مثل نسخهٔ ویندوز */
@Composable
private fun ConnectOrbit(running: Boolean, connecting: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val accent = when {
        connecting -> NG.Amber
        running -> NG.Ok
        else -> NG.Cyan
    }
    val infinite = rememberInfiniteTransition(label = "orbit")
    val spinDur = when {
        connecting -> 1100
        running -> 4500
        else -> 9000
    }
    val spin by infinite.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(spinDur, easing = LinearEasing), RepeatMode.Restart),
        label = "spin"
    )
    val rev by infinite.animateFloat(
        0f, -360f,
        infiniteRepeatable(tween(13000, easing = LinearEasing), RepeatMode.Restart),
        label = "rev"
    )
    val slow by infinite.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(60000, easing = LinearEasing), RepeatMode.Restart),
        label = "slow"
    )
    val halo by infinite.animateFloat(
        0.55f, 1f,
        infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse),
        label = "halo"
    )

    Box(Modifier.size(184.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            // هاله
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.20f * halo), Color.Transparent),
                    center = center,
                    radius = r
                ),
                radius = r,
                center = center
            )
            // مسیر پایه
            drawCircle(
                color = NG.Line.copy(alpha = 0.55f),
                radius = r - 3.dp.toPx(),
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        // تیک‌های محیطی
        Canvas(Modifier.fillMaxSize().rotate(if (running) slow * 0.6f else slow)) {
            val r = size.minDimension / 2f - 3.dp.toPx()
            drawCircle(
                color = accent.copy(alpha = 0.28f),
                radius = r,
                style = Stroke(
                    width = 6.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5f, 12f), 0f)
                )
            )
        }

        // کمان چرخان
        Canvas(Modifier.fillMaxSize().rotate(spin)) {
            val pad = 6.dp.toPx()
            drawArc(
                brush = Brush.sweepGradient(listOf(Color.Transparent, accent)),
                startAngle = 0f,
                sweepAngle = 92f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = Size(size.width - pad * 2, size.height - pad * 2),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // کمان معکوس
        Canvas(Modifier.fillMaxSize().rotate(rev)) {
            val pad = 17.dp.toPx()
            drawArc(
                color = NG.Violet.copy(alpha = 0.55f),
                startAngle = 0f,
                sweepAngle = 46f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = Size(size.width - pad * 2, size.height - pad * 2),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = NG.Magenta.copy(alpha = 0.45f),
                startAngle = 190f,
                sweepAngle = 30f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = Size(size.width - pad * 2, size.height - pad * 2),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // ماهواره
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val rad = size.minDimension / 2f - 3.dp.toPx()
            val a = Math.toRadians(spin.toDouble())
            val dot = Offset(
                (cx + rad * Math.cos(a)).toFloat(),
                (cy + rad * Math.sin(a)).toFloat()
            )
            drawCircle(if (running) NG.Acid else NG.Cyan, radius = 3.5.dp.toPx(), center = dot)
            val b = Math.toRadians(rev.toDouble())
            val dot2 = Offset(
                (cx + rad * 0.78f * Math.cos(b)).toFloat(),
                (cy + rad * 0.78f * Math.sin(b)).toFloat()
            )
            drawCircle(NG.Violet, radius = 2.5.dp.toPx(), center = dot2)
        }

        // هسته
        Box(
            Modifier
                .size(116.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            if (running) NG.Ok.copy(alpha = 0.26f) else NG.Cyan.copy(alpha = 0.12f),
                            NG.Void
                        )
                    )
                )
                .border(2.5.dp, if (running) NG.Ok.copy(alpha = 0.75f) else accent.copy(alpha = 0.55f), CircleShape)
                .clickable(enabled = enabled) { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Filled.PowerSettingsNew,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    if (running) "ON" else if (connecting) "…" else "OFF",
                    style = Mono.copy(fontSize = 12.sp, letterSpacing = 1.2.sp),
                    color = if (running) NG.Ok else NG.Muted
                )
            }
        }
    }
}

@Composable
private fun SessionTimer(since: Long) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val secs = ((now - since) / 1000).coerceAtLeast(0)
    val text = String.format(java.util.Locale.US, "%02d:%02d:%02d", secs / 3600, (secs % 3600) / 60, secs % 60)
    Row(
        Modifier
            .clip(CircleShape)
            .background(NG.Void.copy(alpha = 0.55f))
            .border(1.dp, NG.Line, CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Dot(NG.Teal, 6.dp)
        Spacer(Modifier.width(6.dp))
        Text(text, style = Mono.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Normal), color = NG.Muted)
    }
}

/** بنر خوش‌آمد هدیهٔ ۱ گیگ */
@Composable
private fun TrialBanner(gb: Double, onClose: () -> Unit) {
    val en = Lang.isEn()
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(NG.Teal.copy(alpha = 0.22f), NG.Cyan.copy(alpha = 0.10f), NG.Surface)
                )
            )
            .border(1.dp, NG.Teal.copy(alpha = 0.45f), shape)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
                    .background(NG.Teal.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.CardGiftcard, null, tint = NG.Teal, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (en) "Your anti-sanction plan is active" else "اشتراک تحریم‌شکن شما فعال شد",
                    fontWeight = FontWeight.Bold, fontSize = 14.sp, color = NG.Text
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    if (en) "${fmtGb(gb)} GB gift is ready — connect and browse freely."
                    else "${fmtGb(gb)} گیگ هدیه آماده است — وصل شو و راحت استفاده کن.",
                    fontSize = 11.5.sp, color = NG.Muted
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(28.dp).clip(CircleShape)
                    .background(NG.Glass2)
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Text("✕", fontSize = 12.sp, color = NG.Muted)
            }
        }
    }
}

/** کارت کوتاه پایداری اینترنت */
@Composable
private fun StabilityCard(ui: AppState.Ui) {
    val en = Lang.isEn()
    val score = ui.stabilityScore
    val tone = when {
        score < 0 -> NG.Faint
        score >= 75 -> NG.Ok
        score >= 45 -> NG.Amber
        else -> NG.Danger
    }
    NgCard(title = tr("پایداری اینترنت این دستگاه", "Connection stability"), icon = Icons.Filled.NetworkCheck) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        ui.stabilityRunning -> tr("در حال سنجش…", "Measuring…")
                        score < 0 -> tr("هنوز سنجیده نشده", "Not measured yet")
                        score >= 75 -> tr("پایدار", "Stable")
                        score >= 45 -> tr("نوسان دارد", "Unstable")
                        else -> tr("ضعیف", "Weak")
                    },
                    fontWeight = FontWeight.Bold, fontSize = 14.sp, color = tone
                )
                val q = ui.stability
                if (q != null && q.ok) {
                    Text(
                        tr("پینگ ${q.avgMs} · جیتر ${q.jitterMs} · افت ${q.lossPct}%",
                            "Ping ${q.avgMs} · jitter ${q.jitterMs} · loss ${q.lossPct}%"),
                        fontSize = 10.5.sp, color = NG.Muted
                    )
                }
            }
            if (score >= 0) {
                Box(
                    Modifier.size(52.dp).clip(RoundedCornerShape(15.dp))
                        .background(tone.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) { Text("$score", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = tone) }
                Spacer(Modifier.width(10.dp))
            }
            MiniButton(tr("سنجش", "Check"), Icons.Filled.Refresh) { AppState.checkStability() }
        }
    }
}
