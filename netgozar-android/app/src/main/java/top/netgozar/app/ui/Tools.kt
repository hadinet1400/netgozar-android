package top.netgozar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapVert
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Diagnostics
import top.netgozar.app.core.SpeedTest

@Composable
fun ToolsScreen(ui: AppState.Ui) {
    val ctx = LocalContext.current

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        // ---- عیب‌یابی ----
        NgCard(title = tr("عیب‌یابی", "Diagnostics"), icon = Icons.Filled.BugReport) {
            Text(
                tr("ارتباط با سایت را مرحله‌به‌مرحله بررسی می‌کند.",
                    "Checks the connection to the site step by step."),
                fontSize = 11.5.sp, color = NG.Muted
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = if (ui.diagnosing) tr("در حال بررسی…", "Checking…") else tr("شروع بررسی", "Run check"),
                    modifier = Modifier.weight(1f),
                    enabled = !ui.diagnosing
                ) { AppState.runDiagnostics() }
                if (ui.diag != null) {
                    GhostButton(
                        text = tr("کپی", "Copy"),
                        icon = Icons.Filled.ContentCopy,
                        modifier = Modifier.weight(0.6f)
                    ) { AppState.copyText(ctx, Diagnostics.plain(ui.diag!!), tr("گزارش کپی شد", "Report copied")) }
                }
            }

            ui.diag?.let { rep ->
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (rep.ok) Icons.Filled.CheckCircle else Icons.Filled.Error,
                        contentDescription = null,
                        tint = if (rep.ok) NG.Ok else NG.Danger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(rep.summary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                        color = if (rep.ok) NG.Ok else NG.Danger)
                }
                Spacer(Modifier.height(8.dp))
                rep.steps.forEach { st ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Dot(if (st.ok) NG.Ok else NG.Danger, 7.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(st.title, fontSize = 12.sp, color = NG.Text, modifier = Modifier.weight(1f))
                        Text(st.detail, fontSize = 11.sp, color = if (st.ok) NG.Muted else NG.Danger)
                    }
                }
            }
        }

        // ---- جیتر و پکت‌لاس ----
        QualityCard()

        // ---- تست سرعت ----
        NgCard(title = tr("تست سرعت", "Speed test"), icon = Icons.Filled.Speed) {
            Text(
                tr("سرعت اتصال پایهٔ دستگاه را می‌سنجد (حدود ۱۰ مگابایت). برای مقایسه، یک‌بار قبل و یک‌بار بعد از اتصال اجرا کن.",
                    "Measures the device's underlying connection speed (about 10 MB). Run it before and after connecting to compare."),
                fontSize = 11.5.sp, color = NG.Muted
            )
            Spacer(Modifier.height(10.dp))
            if (ui.speedRunning) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = NG.Teal, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(bytesText(ui.speedProgress), style = Mono.copy(fontSize = 12.sp), color = NG.Cyan)
                }
            } else {
                PrimaryButton(
                    text = tr("شروع تست", "Start test"),
                    modifier = Modifier.fillMaxWidth()
                ) { AppState.runSpeedTest() }
            }
            ui.speed?.let { r ->
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard(
                        tr("سرعت", "Speed"),
                        if (r.ok) "%.1f Mbps".format(r.mbps) else "—",
                        icon = Icons.Filled.Speed, tone = NG.Cyan, modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        tr("حجم", "Data"),
                        bytesText(r.bytes),
                        icon = Icons.Filled.Speed, tone = NG.Violet, modifier = Modifier.weight(1f)
                    )
                }
                if (!r.ok && r.error.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(r.error, fontSize = 11.sp, color = NG.Danger)
                }
            }
        }

        Spacer(Modifier.height(18.dp))
    }
}

@Composable
fun LogsScreen(ui: AppState.Ui) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton(
                text = tr("بروزرسانی", "Refresh"),
                modifier = Modifier.weight(1f)
            ) { AppState.refreshLogs() }
            GhostButton(
                text = tr("پاک‌کردن", "Clear"),
                icon = Icons.Filled.Delete,
                danger = true,
                modifier = Modifier.weight(1f)
            ) { AppState.clearLogs() }
        }

        // ---- مصرف اینترنت هر برنامه ----
        AppUsageCard()

        Text(
            tr("از همین صفحه می‌توانی عکس بگیری و برای پشتیبانی بفرستی.",
                "You can take a screenshot of this screen and send it to support."),
            fontSize = 10.sp, color = NG.Faint,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        if (ui.logs.isEmpty()) {
            EmptyBox(tr("هنوز رویدادی ثبت نشده است.", "No events recorded yet."))
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(13.dp))
                    .background(NG.Void.copy(alpha = 0.55f))
                    .border(1.dp, NG.Line, RoundedCornerShape(13.dp))
                    .padding(10.dp)
            ) {
                androidx.compose.foundation.lazy.LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    items(ui.logs.size) { i ->
                        val e = ui.logs[ui.logs.size - 1 - i]
                        val color = when (e.level) {
                            "error" -> NG.Danger
                            "warn" -> NG.Amber
                            else -> NG.Muted
                        }
                        val d = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                        Row {
                            Text(
                                d.format(java.util.Date(e.at)),
                                style = Mono.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Normal),
                                color = NG.Faint
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                e.text,
                                fontSize = 11.sp, color = color
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}


/** مصرف اینترنت هر برنامه از زمان باز شدن برنامه */
@Composable
private fun AppUsageCard() {
    var rows by remember { mutableStateOf(emptyList<top.netgozar.app.core.AppUsage.Row>()) }
    var loading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    fun load() {
        loading = true
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val r = top.netgozar.app.core.AppUsage.snapshot(20)
            withContext(kotlinx.coroutines.Dispatchers.Main) {
                rows = r
                loading = false
            }
        }
    }
    LaunchedEffect(Unit) { load() }

    NgCard(title = tr("مصرف اینترنت برنامه‌ها", "App data usage")) {
        Text(
            tr("مصرف هر برنامه از زمان باز شدن این صفحه اندازه‌گیری می‌شود.",
                "Usage of each app is measured from when this screen opened."),
            fontSize = 10.5.sp, color = NG.Faint
        )
        Spacer(Modifier.height(8.dp))
        if (loading) {
            Text(tr("در حال خواندن…", "Reading…"), fontSize = 11.sp, color = NG.Muted)
        } else if (rows.isEmpty()) {
            Text(tr("هنوز مصرفی ثبت نشده است.", "No usage recorded yet."), fontSize = 11.sp, color = NG.Faint)
        } else {
            rows.take(12).forEach { r ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(r.label, fontSize = 11.5.sp, color = NG.Text, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(
                        "↓ ${bytesText(r.rx)}  ↑ ${bytesText(r.tx)}",
                        fontSize = 10.sp, color = NG.Muted
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniButton(tr("بروزرسانی", "Refresh"), null, NG.Teal) { load() }
            MiniButton(tr("شروع از صفر", "Reset"), null, NG.Muted) {
                top.netgozar.app.core.AppUsage.reset()
                load()
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}


/** جیتر و پکت‌لاس اتصال فعلی (به سرور انتخاب‌شده یا سایت) */
@Composable
private fun QualityCard() {
    var result by remember { mutableStateOf<top.netgozar.app.core.NetQuality.Result?>(null) }
    var running by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun run() {
        if (running) return
        running = true
        result = null
        scope.launch {
            try {
                val srv = top.netgozar.app.core.Prefs.selected()
                val siteHost = try { java.net.URL(top.netgozar.app.core.Api.base()).host } catch (_: Exception) { "" }
                val host = srv?.address?.takeIf { it.isNotBlank() } ?: siteHost
                val port = srv?.port?.takeIf { it > 0 } ?: 443
                result = if (host.isBlank()) null else withContext(kotlinx.coroutines.Dispatchers.IO) {
                    top.netgozar.app.core.NetQuality.measure(host, port, 8, 2500)
                }
            } catch (_: Throwable) {
                result = null
            } finally {
                // دکمه نباید در حالت «در حال اندازه‌گیری» گیر کند
                running = false
            }
        }
    }

    NgCard(title = tr("کیفیت اتصال", "Connection quality"), icon = Icons.Filled.NetworkCheck) {
        Text(
            tr("هشت نمونهٔ اتصال به سرور انتخابی می‌فرستد و جیتر (نوسان پینگ) و پکت‌لاس را می‌سنجد.",
                "Sends eight connection samples to the selected server and measures jitter and packet loss."),
            fontSize = 11.5.sp, color = NG.Muted
        )
        Spacer(Modifier.height(10.dp))
        if (running) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = NG.Teal, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("در حال اندازه‌گیری…", "Measuring…"), fontSize = 12.sp, color = NG.Muted)
            }
        } else {
            PrimaryButton(
                text = tr("اندازه‌گیری جیتر و پکت‌لاس", "Measure jitter and loss"),
                modifier = Modifier.fillMaxWidth()
            ) { run() }
        }
        result?.let { r ->
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard(
                    tr("میانگین", "Average"),
                    if (r.avgMs >= 0) "${r.avgMs} ms" else "—",
                    foot = r.host,
                    icon = Icons.Filled.Speed, tone = NG.Cyan, modifier = Modifier.weight(1f)
                )
                MetricCard(
                    tr("جیتر", "Jitter"),
                    "${r.jitterMs} ms",
                    foot = if (r.jitterMs < 30) tr("پایدار", "stable") else tr("نوسان دارد", "unstable"),
                    icon = Icons.Filled.SwapVert, tone = NG.Teal, modifier = Modifier.weight(1f)
                )
                MetricCard(
                    tr("پکت‌لاس", "Loss"),
                    "${r.lossPct}%",
                    foot = if (r.lossPct == 0) tr("بدون افت", "no loss") else tr("${r.lost} از ${r.sent}", "${r.lost} of ${r.sent}"),
                    icon = Icons.Filled.Error, tone = if (r.lossPct == 0) NG.Ok else NG.Danger, modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
