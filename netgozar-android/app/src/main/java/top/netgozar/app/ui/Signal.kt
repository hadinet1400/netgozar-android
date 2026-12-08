package top.netgozar.app.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.NetQuality
import top.netgozar.app.core.Prefs
import top.netgozar.app.core.SignalInfo
import top.netgozar.app.core.SpeedTest
import java.util.concurrent.atomic.AtomicBoolean

/**
 * صفحهٔ «سیگنال»: آنتن، دکل، باند، قدرت سیگنال، سرعت و پینگ — همه در یک نما،
 * با نمودار زنده و امکان ثبت نقاط برای مقایسهٔ مکان‌ها.
 */
@Composable
fun SignalScreen() {
    val ctx = LocalContext.current
    val en = Lang.isEn()
    val scope = rememberCoroutineScope()

    var snap by remember { mutableStateOf<SignalInfo.Snap?>(null) }
    var perm by remember { mutableStateOf(SignalInfo.hasPermission(ctx)) }
    val history = remember { mutableStateListOf<Int>() }
    val points = remember { mutableStateListOf<Point>() }

    var measuring by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf<SpeedTest.Result?>(null) }
    var ping by remember { mutableStateOf<NetQuality.Result?>(null) }
    var score by remember { mutableStateOf(-1) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        perm = result.values.all { it } || SignalInfo.hasPermission(ctx)
    }

    // خواندن هر ۲ ثانیه: نمودار زنده و مقدارهای تازه
    LaunchedEffect(perm) {
        while (true) {
            val s = withContext(Dispatchers.IO) { runCatching { SignalInfo.read(ctx) }.getOrNull() }
            if (s != null) {
                snap = s
                val v = s.main?.strength ?: -1
                if (v >= 0) {
                    history.add(v)
                    while (history.size > 72) history.removeAt(0)
                }
            }
            delay(2000)
        }
    }

    LaunchedEffect(Unit) { loadPoints(points) }

    fun measure() {
        if (measuring) return
        measuring = true
        scope.launch {
            try {
                val s0 = withContext(Dispatchers.IO) { runCatching { SignalInfo.read(ctx) }.getOrNull() }
                snap = s0
                val p = withContext(Dispatchers.IO) {
                    runCatching { NetQuality.measure("1.1.1.1", 443, 4, 1800) }.getOrNull()
                }
                ping = p
                val sp = withContext(Dispatchers.IO) {
                    runCatching { SpeedTest.run(AtomicBoolean(false), {}, 6_000_000L) }.getOrNull()
                }
                speed = sp
                val sig = s0?.main?.strength ?: 0
                val pingScore = if (p != null && p.ok && p.avgMs > 0) (100 - (p.avgMs / 3)).coerceIn(0L, 100L) else 0L
                val spScore = if (sp != null && sp.ok) (sp.mbps * 100 / 50).coerceIn(0.0, 100.0) else 0.0
                score = (sig * 0.4 + pingScore * 0.3 + spScore * 0.3).toInt().coerceIn(0, 100)
            } finally {
                measuring = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)
    ) {
        Spacer(Modifier.height(6.dp))

        if (!perm) {
            PermissionCard {
                launcher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.READ_PHONE_STATE
                    )
                )
            }
        }

        val s = snap
        // ---- کارت اپراتور و وضعیت ----
        NgCard(title = tr("وضعیت شبکه", "Network"), icon = Icons.Filled.SignalCellularAlt) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        s?.operator?.ifBlank { tr("نامشخص", "Unknown") } ?: tr("در حال خواندن…", "Reading…"),
                        fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NG.Text, maxLines = 1
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        buildString {
                            append(s?.tech ?: "—")
                            val main = s?.main
                            if (main != null && main.band != "—") append(" · ${main.band}")
                            if (s != null && s.simCount > 1) append(tr(" · دو سیم‌کارت", " · dual SIM"))
                            if (s != null) append(if (s.wifi) tr(" · وای‌فای", " · Wi-Fi") else tr(" · دیتا", " · mobile data"))
                        },
                        fontSize = 11.sp, color = NG.Muted, maxLines = 1
                    )
                }
                val main = s?.main
                if (main != null) {
                    val tone = strengthColor(main.strength)
                    Box(
                        Modifier.size(54.dp).clip(RoundedCornerShape(16.dp))
                            .background(tone.copy(alpha = 0.15f))
                            .border(1.dp, tone.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${main.strength}", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = tone)
                            Text(tr("قدرت", "score"), fontSize = 8.sp, color = NG.Faint)
                        }
                    }
                }
            }
            if (s != null && s.main == null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    tr("اطلاعات دکل خوانده نشد. مطمئن شو مجوز مکان و تلفن داده شده و سیم‌کارت فعال است.",
                        "No cell data. Make sure location/phone permission is granted and the SIM is active."),
                    fontSize = 10.sp, color = NG.Faint
                )
            }
        }

        // ---- گیج قدرت + نمودار زنده ----
        NgCard(title = tr("قدرت سیگنال (زنده)", "Live signal strength")) {
            val current = s?.main?.strength ?: 0
            SignalGauge(
                value = current,
                label = SignalInfo.qualityLabel(current, en),
                sub = s?.main?.let { c ->
                    buildString {
                        if (c.rsrp != Int.MIN_VALUE) append("RSRP ${c.rsrp} dBm")
                        if (c.sinr != Int.MIN_VALUE) {
                            if (isNotEmpty()) append(" · ")
                            append("SINR ${c.sinr} dB")
                        }
                        if (isEmpty()) append(tr("بدون مقدار", "no value"))
                    }
                } ?: ""
            )
            Spacer(Modifier.height(10.dp))
            LiveChart(history.toList())
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NgTag("RSRP", NG.Cyan)
                NgTag("SINR", NG.Violet)
                NgTag("RSRQ", NG.Blue)
                Spacer(Modifier.weight(1f))
                Text(
                    tr("۶۰ ثانیهٔ اخیر", "last 60 s"),
                    fontSize = 9.sp, color = NG.Faint
                )
            }
        }

        // ---- دکل و باند ----
        val c = s?.main
        if (c != null) {
            NgCard(title = tr("دکل و باند", "Tower & band"), icon = Icons.Filled.CellTower) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (c.band != "—") c.band else tr("باند نامشخص", "band unknown"),
                            fontWeight = FontWeight.Bold, fontSize = 26.sp, color = NG.Teal
                        )
                        Text(
                            listOf(c.bandLabel, if (c.bandwidthMhz > 0) "${c.bandwidthMhz} MHz" else "")
                                .filter { it.isNotBlank() }.joinToString(" · "),
                            fontSize = 10.5.sp, color = NG.Muted
                        )
                    }
                    NgTag(c.tech, if (c.tech.startsWith("5G")) NG.Violet else NG.Cyan)
                }
                Spacer(Modifier.height(10.dp))
                HLine()
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    MetricCol(tr("EARFCN", "EARFCN"), if (c.earfcn > 0) "${c.earfcn}" else "—", Modifier.weight(1f))
                    MetricCol(tr("PCI", "PCI"), if (c.pci >= 0) "${c.pci}" else "—", Modifier.weight(1f))
                    MetricCol(tr("TAC", "TAC"), if (c.tac >= 0) "${c.tac}" else "—", Modifier.weight(1f))
                }
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth()) {
                    MetricCol("Cell ID", c.cellId, Modifier.weight(1.4f))
                    MetricCol(tr("اپراتور دکل", "Cell operator"), c.operator.ifBlank { "—" }, Modifier.weight(1f))
                }
            }

            // ---- مقدارهای رادیویی ----
            NgCard(title = tr("مقدارهای رادیویی", "Radio values")) {
                Row(Modifier.fillMaxWidth()) {
                    RadioCell("RSRP", dbm(c.rsrp), qualityTone(c.rsrp, true), Modifier.weight(1f))
                    RadioCell("RSRQ", db(c.rsrq), qualityTone(c.rsrq, false), Modifier.weight(1f))
                    RadioCell("SINR", db(c.sinr), qualityTone(c.sinr, false), Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    RadioCell("RSSI", dbm(c.rssi), qualityTone(c.rssi, true), Modifier.weight(1f))
                    RadioCell(tr("سطح آنتن", "Bars"), "${c.level}/4", if (c.level >= 3) NG.Ok else if (c.level >= 2) NG.Amber else NG.Danger, Modifier.weight(1f))
                    RadioCell(tr("باند", "Band"), c.band, NG.Teal, Modifier.weight(1f))
                }
            }
        }

        // ---- سرعت و پینگ ----
        NgCard(title = tr("سرعت و پینگ این نقطه", "Speed & ping here"), icon = Icons.Filled.Speed) {
            Row(Modifier.fillMaxWidth()) {
                MetricCol(tr("دانلود", "Download"),
                    speed?.let { if (it.ok) "%.1f Mbps".format(it.mbps) else "—" } ?: "—", Modifier.weight(1f))
                MetricCol(tr("پینگ", "Ping"),
                    ping?.let { if (it.ok) "${it.avgMs} ms" else "—" } ?: "—", Modifier.weight(1f))
                MetricCol(tr("جیتر", "Jitter"),
                    ping?.let { if (it.ok) "${it.jitterMs} ms" else "—" } ?: "—", Modifier.weight(1f))
            }
            if (score >= 0) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("امتیاز این نقطه", "Score"), fontSize = 11.sp, color = NG.Muted)
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.weight(1f).height(8.dp).clip(CircleShape)
                            .background(NG.Void.copy(alpha = 0.6f))
                    ) {
                        Box(
                            Modifier.fillMaxWidth(score / 100f).height(8.dp).clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(NG.Danger, NG.Amber, NG.Ok)
                                    )
                                )
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("$score", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = strengthColor(score))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = if (measuring) tr("در حال سنجش…", "Measuring…") else tr("سنجش دقیق", "Measure"),
                    icon = Icons.Filled.Bolt,
                    enabled = !measuring,
                    modifier = Modifier.weight(1.3f)
                ) { measure() }
                GhostButton(
                    text = tr("ثبت این نقطه", "Save point"),
                    icon = Icons.Filled.Place,
                    enabled = !measuring,
                    modifier = Modifier.weight(1f)
                ) {
                    val m = snap?.main
                    if (m == null) {
                        AppState.toast(tr("اول اطلاعات آنتن خوانده شود", "Wait for the cell data"))
                    } else {
                        val p = Point(
                            at = System.currentTimeMillis(),
                            operator = snap?.operator.orEmpty(),
                            band = m.band,
                            tech = m.tech,
                            strength = m.strength,
                            rsrp = m.rsrp,
                            pingMs = ping?.takeIf { it.ok }?.avgMs ?: -1L,
                            mbps = speed?.takeIf { it.ok }?.mbps ?: 0.0,
                            score = score
                        )
                        points.add(p)
                        savePoints(points)
                        AppState.toast(tr("این نقطه ثبت شد", "Point saved"))
                    }
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(
                tr("سنجش، سرعت و پینگ را از مسیر فعلی گوشی (با تونل یا بدون آن) اندازه می‌گیرد.",
                    "Measures speed and ping over the phone's current path (with or without the tunnel)."),
                fontSize = 9.5.sp, color = NG.Faint
            )
        }

        // ---- مقایسهٔ نقاط ----
        if (points.isNotEmpty()) {
            NgCard(title = tr("مقایسهٔ نقاط", "Saved points"), icon = Icons.Filled.Place) {
                val best = points.maxByOrNull { it.score }
                points.sortedByDescending { it.score }.forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))
                                .background(strengthColor(p.score).copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${p.score}", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                color = strengthColor(p.score))
                        }
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                listOf(p.operator.ifBlank { "—" }, p.tech, p.band)
                                    .filter { it.isNotBlank() }.joinToString(" · "),
                                fontSize = 11.5.sp, color = NG.Text, maxLines = 1
                            )
                            Text(
                                buildString {
                                    append(timeText(p.at))
                                    if (p.rsrp != Int.MIN_VALUE) append(" · ${p.rsrp} dBm")
                                    if (p.pingMs > 0) append(" · ${p.pingMs} ms")
                                    if (p.mbps > 0) append(" · %.1f Mbps".format(p.mbps))
                                },
                                fontSize = 9.5.sp, color = NG.Muted, maxLines = 1
                            )
                        }
                        if (best != null && p.at == best.at) {
                            NgTag(tr("بهترین", "Best"), NG.Ok)
                            Spacer(Modifier.width(6.dp))
                        }
                        MiniButton("", Icons.Filled.Delete, NG.Danger) {
                            points.remove(p)
                            savePoints(points)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    tr("هر جا آنتن بهتر بود، همین‌جا «ثبت این نقطه» را بزن تا بعداً مقایسه کنی.",
                        "Wherever signal is better, tap “Save point” to compare later."),
                    fontSize = 9.5.sp, color = NG.Faint
                )
            }
        }

        Spacer(Modifier.height(18.dp))
    }
}

/* ---------------- اجزای صفحه ---------------- */

private data class Point(
    val at: Long,
    val operator: String,
    val band: String,
    val tech: String,
    val strength: Int,
    val rsrp: Int,
    val pingMs: Long,
    val mbps: Double,
    val score: Int
)

private fun loadPoints(list: MutableList<Point>) {
    try {
        val arr = JSONArray(Prefs.signalPoints)
        list.clear()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                Point(
                    at = o.optLong("at"),
                    operator = o.optString("op"),
                    band = o.optString("band"),
                    tech = o.optString("tech"),
                    strength = o.optInt("strength"),
                    rsrp = o.optInt("rsrp", Int.MIN_VALUE),
                    pingMs = o.optLong("ping", -1L),
                    mbps = o.optDouble("mbps", 0.0),
                    score = o.optInt("score")
                )
            )
        }
    } catch (_: Throwable) { }
}

private fun savePoints(list: List<Point>) {
    try {
        val arr = JSONArray()
        list.takeLast(40).forEach { p ->
            arr.put(
                JSONObject()
                    .put("at", p.at).put("op", p.operator).put("band", p.band)
                    .put("tech", p.tech).put("strength", p.strength).put("rsrp", p.rsrp)
                    .put("ping", p.pingMs).put("mbps", p.mbps).put("score", p.score)
            )
        }
        Prefs.signalPoints = arr.toString()
    } catch (_: Throwable) { }
}

private fun timeText(at: Long): String = try {
    val f = java.text.SimpleDateFormat("MM/dd HH:mm", java.util.Locale.US)
    f.format(java.util.Date(at))
} catch (_: Throwable) { "" }

private fun strengthColor(v: Int): Color = when {
    v >= 75 -> NG.Ok
    v >= 50 -> NG.Teal
    v >= 30 -> NG.Amber
    else -> NG.Danger
}

private fun qualityTone(v: Int, rsrp: Boolean): Color {
    if (v == Int.MIN_VALUE) return NG.Faint
    return if (rsrp) when {
        v >= -85 -> NG.Ok
        v >= -100 -> NG.Amber
        else -> NG.Danger
    } else when {
        v >= 13 -> NG.Ok
        v >= 0 -> NG.Amber
        else -> NG.Danger
    }
}

private fun dbm(v: Int): String = if (v == Int.MIN_VALUE) "—" else "$v dBm"
private fun db(v: Int): String = if (v == Int.MIN_VALUE) "—" else "$v dB"

@Composable
private fun MetricCol(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(end = 6.dp)) {
        Text(label, fontSize = 9.5.sp, color = NG.Faint, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(value, style = Mono.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
            color = NG.Text, maxLines = 1)
    }
}

@Composable
private fun RadioCell(label: String, value: String, tone: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, fontSize = 9.5.sp, color = NG.Faint, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(value, style = Mono.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold), color = tone, maxLines = 1)
    }
}

/** گیج نیم‌دایره‌ای قدرت سیگنال */
@Composable
private fun SignalGauge(value: Int, label: String, sub: String) {
    val tone = strengthColor(value)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(width = 190.dp, height = 108.dp)) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 14.dp.toPx()
                    val pad = stroke / 2 + 2.dp.toPx()
                    val w = size.width - pad * 2
                    val h = size.height - pad * 2
                    // مسیر پایه (نیم‌دایره)
                    drawArc(
                        color = NG.Line,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = Size(w, h * 2),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    val sweep = (value.coerceIn(0, 100) / 100f) * 180f
                    drawArc(
                        brush = Brush.sweepGradient(
                            listOf(NG.Danger, NG.Amber, NG.Ok, NG.Ok)
                        ),
                        startAngle = 180f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = Size(w, h * 2),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(
                    Modifier.fillMaxSize().padding(top = 54.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("$value", fontWeight = FontWeight.Bold, fontSize = 30.sp, color = tone)
                    Text(label, fontSize = 11.sp, color = NG.Muted)
                }
            }
            if (sub.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(sub, style = Mono.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal), color = NG.Muted)
            }
        }
    }
}

/** نمودار خطی زندهٔ قدرت سیگنال */
@Composable
private fun LiveChart(values: List<Int>) {
    val tone = strengthColor(values.lastOrNull() ?: 0)
    Box(
        Modifier.fillMaxWidth().height(78.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(NG.Void.copy(alpha = 0.45f))
            .border(1.dp, NG.Line, RoundedCornerShape(12.dp))
    ) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val w = size.width
            val h = size.height
            // خطوط راهنما
            for (i in 1..3) {
                val y = h * i / 4f
                drawLine(NG.Line.copy(alpha = 0.5f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }
            if (values.size < 2) return@Canvas
            val step = w / (values.size - 1).toFloat()
            val path = Path()
            val fill = Path()
            values.forEachIndexed { i, v ->
                val x = step * i
                val y = h - (v.coerceIn(0, 100) / 100f) * h
                if (i == 0) {
                    path.moveTo(x, y)
                    fill.moveTo(x, h)
                    fill.lineTo(x, y)
                } else {
                    path.lineTo(x, y)
                    fill.lineTo(x, y)
                }
            }
            fill.lineTo(w, h)
            fill.close()
            drawPath(
                fill,
                brush = Brush.verticalGradient(listOf(tone.copy(alpha = 0.28f), Color.Transparent))
            )
            drawPath(path, color = tone, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            val lastX = step * (values.size - 1)
            val lastY = h - (values.last().coerceIn(0, 100) / 100f) * h
            drawCircle(tone, radius = 3.5.dp.toPx(), center = Offset(lastX, lastY))
        }
    }
}

@Composable
private fun PermissionCard(onAsk: () -> Unit) {
    NgCard(title = tr("اجازهٔ خواندن آنتن", "Signal permission"), icon = Icons.Filled.SignalCellularAlt) {
        Text(
            tr("برای دیدن باند، دکل و قدرت سیگنال، اندروید به مجوز «مکان» و «وضعیت تلفن» نیاز دارد. هیچ مکانی ذخیره یا ارسال نمی‌شود.",
                "Android needs Location and Phone permissions to show band, tower and signal strength. No location is stored or sent."),
            fontSize = 11.sp, color = NG.Muted
        )
        Spacer(Modifier.height(9.dp))
        PrimaryButton(
            text = tr("دادن اجازه", "Grant permission"),
            icon = Icons.Filled.Refresh
        ) { onAsk() }
    }
}
