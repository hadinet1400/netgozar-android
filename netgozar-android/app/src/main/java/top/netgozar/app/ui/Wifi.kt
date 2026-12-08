package top.netgozar.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.WifiInfo

/**
 * صفحهٔ «آنالیز وای‌فای»: شبکهٔ متصل، همهٔ شبکه‌های اطراف با باند و فرکانس و
 * کانال، و نمودار شلوغی کانال‌ها با پیشنهاد خلوت‌ترین کانال.
 */
@Composable
fun WifiScreen() {
    val ctx = LocalContext.current
    val en = Lang.isEn()
    val scope = rememberCoroutineScope()

    var snap by remember { mutableStateOf<WifiInfo.Snap?>(null) }
    var perm by remember { mutableStateOf(WifiInfo.hasPermission(ctx)) }
    var scanning by remember { mutableStateOf(false) }
    var band by remember { mutableStateOf("2.4 GHz") }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        perm = WifiInfo.hasPermission(ctx)
        scope.launch {
            snap = withContext(Dispatchers.IO) { runCatching { WifiInfo.read(ctx) }.getOrNull() }
        }
    }

    // خواندن هر ۳ ثانیه تا وضعیت متصل و شبکه‌های اطراف تازه بماند
    LaunchedEffect(perm) {
        while (true) {
            snap = withContext(Dispatchers.IO) { runCatching { WifiInfo.read(ctx) }.getOrNull() }
            delay(3_000)
        }
    }

    fun rescan() {
        if (scanning) return
        scanning = true
        scope.launch {
            WifiInfo.startScan(ctx)
            delay(2_200)
            snap = withContext(Dispatchers.IO) { runCatching { WifiInfo.read(ctx) }.getOrNull() }
            scanning = false
            if (snap?.aps.isNullOrEmpty()) {
                AppState.toast(
                    tr("شبکه‌ای پیدا نشد؛ چند لحظه بعد دوباره امتحان کن",
                        "No networks found; try again in a moment")
                )
            }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(6.dp))

        if (!perm) {
            NgCard(title = tr("اجازهٔ وای‌فای", "Wi-Fi permission"), icon = Icons.Filled.Wifi) {
                Text(
                    tr("برای دیدن شبکه‌های اطراف، باند، کانال و قدرت سیگنال، اندروید اجازهٔ وای‌فای می‌خواهد. هیچ اطلاعاتی ذخیره یا ارسال نمی‌شود.",
                        "Android needs Wi-Fi permission to show nearby networks, band, channel and signal. Nothing is stored or sent."),
                    fontSize = 11.5.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    text = tr("دادن اجازه", "Grant permission"),
                    icon = Icons.Filled.Wifi,
                    modifier = Modifier.fillMaxWidth()
                ) { launcher.launch(WifiInfo.permissions()) }
            }
        }

        val s = snap
        val cur = s?.current

        // ---- شبکهٔ متصل ----
        NgCard(title = tr("شبکهٔ متصل", "Connected network"), icon = Icons.Filled.Wifi) {
            when {
                s == null -> Text(tr("در حال خواندن…", "Reading…"), fontSize = 11.5.sp, color = NG.Muted)
                !s.enabled -> {
                    Text(
                        tr("وای‌فای گوشی خاموش است.", "Wi-Fi is turned off."),
                        fontSize = 11.5.sp, color = NG.Muted
                    )
                    Spacer(Modifier.height(9.dp))
                    GhostButton(
                        text = tr("روشن کردن وای‌فای", "Turn Wi-Fi on"),
                        icon = Icons.Filled.Wifi,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        runCatching {
                            ctx.startActivity(
                                Intent(Settings.ACTION_WIFI_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
                cur == null -> Text(
                    tr("به هیچ شبکهٔ وای‌فای وصل نیستی؛ شبکه‌های اطراف را پایین ببین.",
                        "Not connected to Wi-Fi; see nearby networks below."),
                    fontSize = 11.5.sp, color = NG.Muted
                )
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SignalBars(level = barLevel(cur.rssi), size = 30.dp)
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (cur.hidden) tr("شبکهٔ مخفی", "Hidden network") else cur.ssid,
                                fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NG.Text,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                listOf(
                                    cur.band,
                                    if (cur.channel > 0) tr("کانال ${cur.channel}", "channel ${cur.channel}") else "",
                                    cur.security
                                ).filter { it.isNotBlank() && it != "—" }.joinToString(" · "),
                                fontSize = 11.sp, color = NG.Muted, maxLines = 1
                            )
                        }
                        NgTag("${cur.rssi} dBm", signalTone(cur.rssi))
                    }

                    Spacer(Modifier.height(10.dp))
                    HLine()
                    Spacer(Modifier.height(8.dp))

                    SpecRow(tr("فرکانس", "Frequency"), if (cur.frequency > 0) "${cur.frequency} MHz" else "—")
                    SpecRow(tr("باند", "Band"), cur.band)
                    SpecRow(tr("کانال", "Channel"), if (cur.channel > 0) "${cur.channel}" else "—")
                    SpecRow(
                        tr("پهنای کانال", "Channel width"),
                        if (cur.widthMhz > 0) "${cur.widthMhz} MHz" else "—"
                    )
                    SpecRow(tr("سرعت لینک", "Link speed"), if (cur.linkMbps > 0) "${cur.linkMbps} Mbps" else "—")
                    if (cur.maxMbps > 0) SpecRow(tr("بیشترین سرعت", "Max speed"), "${cur.maxMbps} Mbps")
                    SpecRow(tr("استاندارد", "Standard"), cur.standard.ifBlank { "—" })
                    SpecRow(tr("امنیت", "Security"), cur.security.ifBlank { "—" })
                    SpecRow("BSSID", cur.bssid.ifBlank { "—" })
                    SpecRow(tr("آی‌پی", "IP address"), cur.ip.ifBlank { "—" })
                    if (cur.ipv6.isNotBlank()) SpecRow("IPv6", cur.ipv6)
                    SpecRow(tr("دروازه", "Gateway"), cur.gateway.ifBlank { "—" })
                    if (cur.dns.isNotEmpty()) SpecRow("DNS", cur.dns.joinToString(" · "))

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(
                            text = if (scanning) tr("در حال اسکن…", "Scanning…")
                            else tr("اسکن دوباره", "Scan again"),
                            icon = Icons.Filled.Refresh,
                            enabled = !scanning,
                            modifier = Modifier.weight(1f)
                        ) { rescan() }
                        GhostButton(
                            text = tr("تنظیمات وای‌فای", "Wi-Fi settings"),
                            modifier = Modifier.weight(1f)
                        ) {
                            runCatching {
                                ctx.startActivity(
                                    Intent(Settings.ACTION_WIFI_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---- شلوغی کانال‌ها ----
        if (s != null && s.aps.isNotEmpty()) {
            val hasBand = s.aps.any { it.band == band }
            NgCard(title = tr("شلوغی کانال‌ها", "Channel congestion"), icon = Icons.Filled.Router) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("2.4 GHz", "5 GHz").forEach { b ->
                        val on = band == b
                        val shape = RoundedCornerShape(10.dp)
                        Box(
                            Modifier.weight(1f)
                                .clip(shape)
                                .background(if (on) NG.Teal.copy(alpha = 0.16f) else NG.Glass)
                                .border(1.dp, if (on) NG.Teal.copy(alpha = 0.45f) else NG.Line2, shape)
                                .clickable { band = b }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                b,
                                fontSize = 11.sp,
                                fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                                color = if (on) NG.Teal else NG.Muted
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                if (!hasBand) {
                    Text(
                        tr("هیچ شبکه‌ای در این باند پیدا نشد.", "No networks found on this band."),
                        fontSize = 11.sp, color = NG.Faint
                    )
                } else {
                    val load = WifiInfo.channelLoad(s.aps, band)
                    val maxScore = load.maxOfOrNull { it.score }?.coerceAtLeast(1) ?: 1
                    Row(
                        Modifier.fillMaxWidth().height(92.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        load.forEach { c ->
                            val ratio = (c.score.toFloat() / maxScore).coerceIn(0.06f, 1f)
                            val tone = when {
                                c.score == 0 -> NG.Line2
                                ratio > 0.66f -> NG.Danger
                                ratio > 0.33f -> NG.Amber
                                else -> NG.Ok
                            }
                            Column(
                                Modifier.weight(1f).fillMaxHeight(),
                                verticalArrangement = Arrangement.Bottom,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(ratio)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(tone.copy(alpha = 0.85f), tone.copy(alpha = 0.30f))
                                            )
                                        )
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "${c.channel}",
                                    fontSize = 8.sp, color = NG.Faint, maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (band == "2.4 GHz") {
                        val best = WifiInfo.bestChannel(s.aps)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Wifi, null, tint = NG.Ok, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(
                                tr("خلوت‌ترین کانال: ${best}",
                                    "Least crowded channel: $best"),
                                fontSize = 11.5.sp, color = NG.Ok, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr("برای تغییر کانال روتر، به تنظیمات مودم (معمولاً 192.168.1.1) برو و کانال پیشنهادی را انتخاب کن.",
                            "To change the router channel, open your modem settings (usually 192.168.1.1) and pick the suggested channel."),
                        fontSize = 10.sp, color = NG.Faint
                    )
                }
            }

            // ---- شبکه‌های اطراف ----
            NgCard(
                title = tr("شبکه‌های اطراف (${s.aps.size})", "Nearby networks (${s.aps.size})"),
                icon = Icons.Filled.Wifi,
                action = {
                    if (scanning) {
                        CircularProgressIndicator(
                            color = NG.Teal, strokeWidth = 2.dp,
                            modifier = Modifier.size(15.dp)
                        )
                    } else {
                        MiniButton(tr("اسکن", "Scan"), Icons.Filled.Refresh, NG.Teal) { rescan() }
                    }
                }
            ) {
                s.aps.take(40).forEach { ap -> ApRow(ap) }
                Spacer(Modifier.height(6.dp))
                Text(
                    tr("اندروید برای صرفه‌جویی در باتری، اسکن وای‌فای را در پس‌زمینه محدود می‌کند؛ فهرست ممکن است چند دقیقه قدیمی باشد.",
                        "Android limits Wi-Fi scans in the background to save battery; the list may be a few minutes old."),
                    fontSize = 9.5.sp, color = NG.Faint
                )
            }
        }

        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun ApRow(ap: WifiInfo.Ap) {
    val tone = signalTone(ap.rssi)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SignalBars(level = barLevel(ap.rssi), size = 18.dp)
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    ap.ssid.ifBlank { tr("بدون نام (مخفی)", "Hidden") },
                    fontSize = 12.sp, color = NG.Text, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (ap.isCurrent) {
                    Spacer(Modifier.width(6.dp))
                    NgTag(tr("متصل", "connected"), NG.Ok)
                }
            }
            Spacer(Modifier.height(1.dp))
            Text(
                listOf(
                    ap.band,
                    if (ap.channel > 0) tr("کانال ${ap.channel}", "ch ${ap.channel}") else "",
                    if (ap.widthMhz > 0) "${ap.widthMhz} MHz" else "",
                    ap.security,
                    ap.standard
                ).filter { it.isNotBlank() && it != "—" }.joinToString(" · "),
                fontSize = 9.5.sp, color = NG.Muted, maxLines = 1
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            if (ap.security == "باز") Icons.Filled.LockOpen else Icons.Filled.Lock,
            contentDescription = null,
            tint = if (ap.security == "باز") NG.Amber else NG.Faint,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            "${ap.rssi}",
            style = Mono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
            color = tone
        )
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 10.5.sp, color = NG.Faint, modifier = Modifier.weight(1f))
        Text(
            value,
            fontSize = 11.sp, color = NG.Text, maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** چهار میلهٔ سیگنال با ارتفاع پله‌ای */
@Composable
private fun SignalBars(level: Int, size: androidx.compose.ui.unit.Dp) {
    val tone = when (level) {
        4 -> NG.Ok
        3 -> NG.Teal
        2 -> NG.Amber
        else -> NG.Danger
    }
    Row(
        Modifier.size(size),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (i in 1..4) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(0.25f * i)
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (i <= level) tone else NG.Line2)
            )
        }
    }
}

private fun barLevel(rssi: Int): Int = when {
    rssi >= -55 -> 4
    rssi >= -67 -> 3
    rssi >= -78 -> 2
    else -> 1
}

private fun signalTone(rssi: Int): Color = when {
    rssi >= -55 -> NG.Ok
    rssi >= -67 -> NG.Teal
    rssi >= -78 -> NG.Amber
    else -> NG.Danger
}
