package top.netgozar.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.style.TextOverflow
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
 * صفحهٔ «سیگنال»: هر دو سیم‌کارت با همهٔ مشخصات، آنتن، دکل، باند، قدرت سیگنال،
 * سرعت و پینگ — با نمودار زنده، مقایسهٔ دو نقطه و مسیر تنظیمات آنتن.
 */
@Composable
fun SignalScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var snap by remember { mutableStateOf<SignalInfo.Snap?>(null) }
    var perm by remember {
        mutableStateOf(SignalInfo.hasPermission(ctx) && SignalInfo.hasPhonePermission(ctx))
    }
    // تاریخچهٔ زندهٔ هر سیم‌کارت جدا نگه داشته می‌شود (کلید = شمارهٔ شیار)
    val simHistory = remember {
        mutableStateMapOf<Int, androidx.compose.runtime.snapshots.SnapshotStateList<Int>>()
    }
    val points = remember { mutableStateListOf<Point>() }

    var measuring by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf<SpeedTest.Result?>(null) }
    var ping by remember { mutableStateOf<NetQuality.Result?>(null) }
    var score by remember { mutableStateOf(-1) }

    // مقایسهٔ «اینجا» با «۱۰ متر جلوتر»
    var here by remember { mutableStateOf<Sample?>(null) }
    var there by remember { mutableStateOf<Sample?>(null) }
    var sampling by remember { mutableStateOf("") }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        perm = SignalInfo.hasPermission(ctx) && SignalInfo.hasPhonePermission(ctx)
    }

    // خواندن هر ۱ ثانیه: هر دو سیم‌کارت هم‌زمان و زنده
    LaunchedEffect(perm) {
        while (true) {
            val s = withContext(Dispatchers.IO) { runCatching { SignalInfo.read(ctx) }.getOrNull() }
            if (s != null) {
                snap = s
                s.sims.forEach { sim ->
                    val list = simHistory.getOrPut(sim.slot) { mutableStateListOf() }
                    val v = sim.strength
                    if (v >= 0) {
                        list.add(v)
                        while (list.size > 60) list.removeAt(0)
                    }
                }
            }
            delay(1000)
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

    /**
     * نمونه‌برداری شش‌ثانیه‌ای از قدرت سیگنال + یک پینگ.
     *
     * یک عدد لحظه‌ای برای مقایسهٔ دو مکان کافی نیست (نوسان زیادی دارد)؛
     * میانگین چند نمونه، تصمیم «کجا بمانم» را قابل‌اعتماد می‌کند.
     */
    fun sample(tag: String, done: (Sample) -> Unit) {
        if (sampling.isNotEmpty()) return
        sampling = tag
        scope.launch {
            try {
                val st = ArrayList<Int>()
                val rs = ArrayList<Int>()
                val si = ArrayList<Int>()
                val end = System.currentTimeMillis() + 6_000L
                while (System.currentTimeMillis() < end) {
                    val s = withContext(Dispatchers.IO) { runCatching { SignalInfo.read(ctx) }.getOrNull() }
                    val m = s?.main
                    if (m != null) {
                        st.add(m.strength)
                        if (m.rsrp != Int.MIN_VALUE) rs.add(m.rsrp)
                        if (m.sinr != Int.MIN_VALUE) si.add(m.sinr)
                    }
                    delay(600)
                }
                val p = withContext(Dispatchers.IO) {
                    runCatching { NetQuality.measure("1.1.1.1", 443, 3, 1500) }.getOrNull()
                }
                done(
                    Sample(
                        strength = if (st.isEmpty()) 0 else st.average().toInt(),
                        rsrp = if (rs.isEmpty()) Int.MIN_VALUE else rs.average().toInt(),
                        sinr = if (si.isEmpty()) Int.MIN_VALUE else si.average().toInt(),
                        pingMs = if (p != null && p.ok) p.avgMs else -1L
                    )
                )
            } finally {
                sampling = ""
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

        // ---- هر دو سیم‌کارت، زنده و در صدر صفحه ----
        if (s != null && s.sims.isNotEmpty()) {
            LiveSimsSection(s.sims, simHistory)
        }

        // ---- کارت خلاصهٔ شبکه ----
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
                            if (s != null && s.sims.size > 1) append(tr(" · دو سیم‌کارت", " · dual SIM"))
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

        // ---- کارت هر سیم‌کارت ----
        s?.sims?.forEach { sim -> SimCard(sim) }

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
                                .background(Brush.horizontalGradient(listOf(NG.Danger, NG.Amber, NG.Ok)))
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

        // ---- کجا آنتن بهتر است؟ ----
        CompareCard(
            here = here,
            there = there,
            sampling = sampling,
            onHere = { sample("here") { here = it } },
            onThere = { sample("there") { there = it } },
            onReset = { here = null; there = null }
        )

        // ---- تنظیمات آنتن و قفل باند ----
        BandCard(sim = s?.dataSim ?: s?.sims?.firstOrNull())

        // ---- مقایسهٔ نقاط ذخیره‌شده ----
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

/* ---------------- دو سیم‌کارت زنده ---------------- */

/**
 * دو کارت زندهٔ سیم‌کارت، کنار هم و در صدر صفحه. هر کارت گیج، نمودار
 * یک‌دقیقه‌ای و مقدارهای RSRP/SINR مخصوص خودش را دارد و هر ثانیه تازه
 * می‌شود؛ سیم‌کارت دیتا اول می‌آید.
 */
@Composable
private fun LiveSimsSection(
    sims: List<SignalInfo.Sim>,
    history: Map<Int, List<Int>>
) {
    val ordered = sims.sortedWith(compareByDescending<SignalInfo.Sim> { it.isData }.thenBy { it.slot })
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ordered.take(2).forEach { sim ->
            LiveSimCard(sim, history[sim.slot] ?: emptyList(), Modifier.weight(1f))
        }
    }
    Spacer(Modifier.height(5.dp))
    Text(
        tr("قدرت هر دو سیم‌کارت هر لحظه از خود مودم خوانده می‌شود.",
            "Both SIM signals are read fresh from the modem every second."),
        fontSize = 9.sp, color = NG.Faint,
        modifier = Modifier.padding(start = 2.dp)
    )
    Spacer(Modifier.height(9.dp))
}

@Composable
private fun LiveSimCard(
    sim: SignalInfo.Sim,
    values: List<Int>,
    modifier: Modifier = Modifier
) {
    val c = sim.main
    val has = sim.strength >= 0
    val v = if (has) sim.strength else 0
    val tone = if (has) strengthColor(v) else NG.Faint
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(NG.Surface2, NG.Surface),
                    start = Offset(0f, 0f), end = Offset(0f, 600f)
                )
            )
            .border(1.dp, if (has) tone.copy(alpha = 0.30f) else NG.Line, shape)
            .padding(11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                tr("سیم‌کارت ${sim.slot + 1}", "SIM ${sim.slot + 1}"),
                fontSize = 9.5.sp, color = NG.Faint, fontWeight = FontWeight.Bold, maxLines = 1
            )
            Spacer(Modifier.weight(1f))
            if (sim.isData) NgTag(tr("دیتا", "Data"), NG.Ok)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            sim.operator.ifBlank { tr("بدون اپراتور", "No carrier") },
            fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(
            listOf(sim.tech, c?.band ?: "", c?.bandLabel ?: "")
                .filter { it.isNotBlank() && it != "—" }
                .joinToString(" · ")
                .ifBlank { tr("شبکه نامشخص", "network unknown") },
            fontSize = 9.sp, color = NG.Muted, maxLines = 1
        )

        Spacer(Modifier.height(6.dp))

        // ---- گیج کوچک ----
        Box(Modifier.fillMaxWidth().height(70.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 9.dp.toPx()
                val pad = stroke / 2 + 1.dp.toPx()
                val w = size.width - pad * 2
                val h = size.height - pad * 2
                drawArc(
                    color = NG.Line,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = Size(w, h * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                if (has) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(NG.Danger, NG.Amber, NG.Ok, NG.Ok)),
                        startAngle = 180f,
                        sweepAngle = (v.coerceIn(0, 100) / 100f) * 180f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = Size(w, h * 2),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
            Column(
                Modifier.padding(top = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (has) "$v" else "—",
                    fontWeight = FontWeight.Bold, fontSize = 23.sp, color = tone, maxLines = 1
                )
                Text(
                    if (has) SignalInfo.qualityLabel(v, Lang.isEn()) else tr("بدون داده", "no data"),
                    fontSize = 8.sp, color = NG.Faint, maxLines = 1
                )
            }
        }

        LiveChart(values, height = 38.dp)
        Spacer(Modifier.height(5.dp))

        Row(Modifier.fillMaxWidth()) {
            MiniSimStat(
                "RSRP",
                if (c != null) dbm(c.rsrp) else "—",
                if (c != null) qualityTone(c.rsrp, true) else NG.Faint,
                Modifier.weight(1f)
            )
            MiniSimStat(
                "RSRQ",
                if (c != null) db(c.rsrq) else "—",
                if (c != null) qualityTone(c.rsrq, false) else NG.Faint,
                Modifier.weight(1f)
            )
            MiniSimStat(
                "SINR",
                if (c != null) db(c.sinr) else "—",
                if (c != null) qualityTone(c.sinr, false) else NG.Faint,
                Modifier.weight(1f)
            )
        }
        if (c == null) {
            Spacer(Modifier.height(3.dp))
            Text(
                tr("دکل این سیم‌کارت خوانده نشد", "No tower data for this SIM"),
                fontSize = 8.sp, color = NG.Faint, maxLines = 1
            )
        }
    }
}

@Composable
private fun MiniSimStat(label: String, value: String, tone: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, fontSize = 8.sp, color = NG.Faint, maxLines = 1)
        Text(
            style = Mono.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            text = value,
            color = tone, maxLines = 1
        )
    }
}

/* ---------------- کارت سیم‌کارت ---------------- */

@Composable
private fun SimCard(sim: SignalInfo.Sim) {
    val c = sim.main
    val strength = if (sim.strength >= 0) sim.strength else 0
    val tone = strengthColor(strength)
    // کشویی: هر سیم‌کارت جدا باز و بسته می‌شود. سیم‌کارت دیتا از اول باز است
    // تا مهم‌ترین اطلاعات جلوی چشم باشد و سیم‌کارت دیگر صفحه را شلوغ نکند.
    var open by remember(sim.subId) { mutableStateOf(sim.isData) }
    NgCard(
        title = tr("سیم‌کارت ${sim.slot + 1}", "SIM ${sim.slot + 1}"),
        icon = Icons.Filled.SimCard,
        action = {
            if (sim.isData) NgTag(tr("دیتا", "Data"), NG.Ok)
            else if (sim.slot == 0) NgTag(tr("شیار ۱", "Slot 1"), NG.Muted)
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier.size(26.dp).clip(CircleShape).clickable { open = !open },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = tr("باز و بسته کردن جزئیات", "Toggle details"),
                    tint = NG.Muted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    sim.operator.ifBlank { tr("اپراتور نامشخص", "Unknown operator") },
                    fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NG.Text, maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    listOf(sim.tech, c?.band ?: "—", c?.bandLabel.orEmpty())
                        .filter { it.isNotBlank() && it != "—" }
                        .joinToString(" · ")
                        .ifBlank { tr("شبکه نامشخص", "network unknown") },
                    fontSize = 11.sp, color = NG.Muted, maxLines = 1
                )
            }
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                    .background(tone.copy(alpha = 0.15f))
                    .border(1.dp, tone.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$strength", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = tone)
                    Text(
                        if (strength > 0) SignalInfo.qualityLabel(strength, Lang.isEn()) else "—",
                        fontSize = 7.5.sp, color = NG.Faint, maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(9.dp))
        HLine()
        Spacer(Modifier.height(8.dp))

        // سه عدد اصلی در هر حالت دیده می‌شوند
        if (c != null) {
            Row(Modifier.fillMaxWidth()) {
                RadioCell("RSRP", dbm(c.rsrp), qualityTone(c.rsrp, true), Modifier.weight(1f))
                RadioCell("RSRQ", db(c.rsrq), qualityTone(c.rsrq, false), Modifier.weight(1f))
                RadioCell("SINR", db(c.sinr), qualityTone(c.sinr, false), Modifier.weight(1f))
            }
        } else {
            Text(
                tr("اطلاعات دکل این سیم‌کارت خوانده نشد (بعضی گوشی‌ها فقط سیم‌کارت دیتا را گزارش می‌کنند).",
                    "No tower data for this SIM (some phones only report the data SIM)."),
                fontSize = 9.5.sp, color = NG.Faint
            )
        }

        if (!open) {
            Spacer(Modifier.height(7.dp))
            Text(
                tr("برای دیدن همهٔ مشخصات و دکل‌ها بزن ▾", "Tap for all details and towers ▾"),
                fontSize = 9.sp, color = NG.Faint
            )
            return@NgCard
        }

        if (c != null) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                RadioCell("RSSI", dbm(c.rssi), qualityTone(c.rssi, true), Modifier.weight(1f))
                RadioCell(
                    tr("سطح آنتن", "Bars"), "${c.level}/4",
                    if (c.level >= 3) NG.Ok else if (c.level >= 2) NG.Amber else NG.Danger,
                    Modifier.weight(1f)
                )
                RadioCell(tr("باند", "Band"), c.band, NG.Teal, Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(9.dp))
        HLine()
        Spacer(Modifier.height(8.dp))

        SpecRow(tr("شماره", "Number"), sim.number.ifBlank { "—" })
        SpecRow(tr("نام سیم‌کارت", "SIM name"), sim.display.ifBlank { "—" })
        SpecRow(tr("اپراتور", "Carrier"), sim.carrier.ifBlank { "—" })
        SpecRow(tr("MCC/MNC", "MCC/MNC"), sim.mccMnc.ifBlank { "—" })
        SpecRow(tr("کشور", "Country"), sim.country.ifBlank { "—" })
        SpecRow(tr("رومینگ", "Roaming"), if (sim.roaming) tr("بله", "Yes") else tr("خیر", "No"))
        SpecRow(tr("دادهٔ موبایل", "Mobile data"), if (sim.dataEnabled) tr("فعال", "On") else tr("غیرفعال", "Off"))
        if (c != null) {
            SpecRow("PLMN", plmnText(c))
            SpecRow(tr("DL", "DL"), freqText(c.dlMhz))
            SpecRow(tr("UL", "UL"), freqText(c.ulMhz))
        }

        if (c != null) {
            Spacer(Modifier.height(9.dp))
            HLine()
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth()) {
                MetricCol("EARFCN", if (c.earfcn > 0) "${c.earfcn}" else "—", Modifier.weight(1f))
                MetricCol("PCI", if (c.pci >= 0) "${c.pci}" else "—", Modifier.weight(1f))
                MetricCol("TAC", if (c.tac >= 0) "${c.tac}" else "—", Modifier.weight(1f))
                MetricCol("ASU", if (c.asu >= 0) "${c.asu}" else "—", Modifier.weight(0.7f))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                MetricCol("Cell ID / ECI", c.cellId, Modifier.weight(1.5f))
                MetricCol(
                    tr("پهنای باند", "Bandwidth"),
                    if (c.bandwidthMhz > 0) "${c.bandwidthMhz} MHz" else "—",
                    Modifier.weight(1f)
                )
                MetricCol(
                    "TA",
                    if (c.ta >= 0) "${c.ta}" else "—",
                    Modifier.weight(0.7f)
                )
            }
            if (!c.identity) {
                Spacer(Modifier.height(7.dp))
                Text(
                    tr("این گوشی شناسهٔ دکل را برای این سیم‌کارت نمی‌دهد؛ عددهای قدرت از خود مودم خوانده شده‌اند.",
                        "This phone hides tower identity for this SIM; power values come from the modem."),
                    fontSize = 9.sp, color = NG.Faint
                )
            }
        }

        val seen = sim.cells
        if (seen.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            HLine()
            Spacer(Modifier.height(7.dp))
            Text(
                tr("دکل‌های دیده‌شده (${seen.size})", "Cells seen (${seen.size})"),
                fontSize = 10.sp, color = NG.Faint
            )
            for (cell in seen.take(8)) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        roleLabel(cell.role),
                        fontSize = 8.5.sp, color = roleTone(cell.role),
                        modifier = Modifier.width(56.dp), maxLines = 1
                    )
                    Text(
                        "${cell.tech} · ${cell.band}",
                        fontSize = 9.5.sp, color = NG.Text,
                        modifier = Modifier.weight(1f), maxLines = 1
                    )
                    Text(
                        "PCI ${if (cell.pci >= 0) "${cell.pci}" else "—"}",
                        fontSize = 8.5.sp, color = NG.Faint
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        dbm(cell.rsrp),
                        style = Mono.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                        color = qualityTone(cell.rsrp, true)
                    )
                }
            }
        }
    }
}

/* ---------------- متن‌های کمکی سیگنال ---------------- */

/** PLMN به شکل ‎432-11‎ */
private fun plmnText(c: SignalInfo.Cell): String =
    if (c.mcc <= 0) "—"
    else if (c.mnc < 0) "${c.mcc}"
    else "${c.mcc}-${c.mnc}"

/** فرکانس دقیق؛ زیر ۱۰۰۰ سه رقم اعشار مثل ۷۰۴٫۰۰۰ نه لازم نیست */
private fun freqText(mhz: Double): String =
    if (mhz <= 0.0) "—"
    else {
        val r = Math.round(mhz * 10.0) / 10.0
        if (r == Math.floor(r)) "${r.toLong()} MHz" else "${r} MHz"
    }

/** نقش دکل با زبان کاربر */
private fun roleLabel(role: String): String = when (role) {
    "primary" -> tr("اصلی", "Serving")
    "secondary" -> tr("فرعی", "CA")
    "neighbor" -> tr("همسایه", "Neighbor")
    else -> "—"
}

private fun roleTone(role: String): Color = when (role) {
    "primary" -> NG.Ok
    "secondary" -> NG.Blue
    "neighbor" -> NG.Faint
    else -> NG.Faint
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 10.5.sp, color = NG.Faint, modifier = Modifier.weight(1f))
        Text(value, fontSize = 11.sp, color = NG.Text, maxLines = 1)
    }
}

/* ---------------- مقایسهٔ دو نقطه ---------------- */

@Composable
private fun CompareCard(
    here: Sample?,
    there: Sample?,
    sampling: String,
    onHere: () -> Unit,
    onThere: () -> Unit,
    onReset: () -> Unit
) {
    NgCard(title = tr("کجا آنتن بهتر است؟", "Where is signal better?"), icon = Icons.Filled.Explore) {
        Text(
            tr("اینجا را اندازه بگیر، بعد حدود ۱۰ متر جلوتر برو و دوباره اندازه بگیر. برنامه می‌گوید کدام نقطه بهتر است.",
                "Measure here, walk about 10 metres, measure again. The app tells you which spot is better."),
            fontSize = 10.5.sp, color = NG.Muted
        )
        Spacer(Modifier.height(10.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SampleCol(tr("اینجا", "Here"), here, Modifier.weight(1f))
            SampleCol(tr("۱۰ متر جلوتر", "10 m ahead"), there, Modifier.weight(1f))
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                here == null -> PrimaryButton(
                    text = if (sampling == "here") tr("در حال اندازه‌گیری…", "Measuring…")
                    else tr("اندازه‌گیری اینجا", "Measure here"),
                    icon = Icons.Filled.Bolt,
                    enabled = sampling.isEmpty(),
                    modifier = Modifier.weight(1f)
                ) { onHere() }

                there == null -> PrimaryButton(
                    text = if (sampling == "there") tr("در حال اندازه‌گیری…", "Measuring…")
                    else tr("۱۰ متر جلوتر رفتم", "I moved 10 m"),
                    icon = Icons.Filled.Bolt,
                    enabled = sampling.isEmpty(),
                    modifier = Modifier.weight(1f)
                ) { onThere() }

                else -> GhostButton(
                    text = tr("از نو", "Again"),
                    icon = Icons.Filled.Refresh,
                    enabled = sampling.isEmpty(),
                    modifier = Modifier.weight(1f)
                ) { onReset() }
            }
        }

        if (here != null && there != null) {
            Spacer(Modifier.height(10.dp))
            val verdict = verdictOf(here, there)
            val tone = if (verdict.betterAhead) NG.Ok else if (verdict.delta == 0) NG.Amber else NG.Cyan
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(verdict.icon, null, tint = tone, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text(verdict.text, fontSize = 11.5.sp, color = tone, fontWeight = FontWeight.Bold)
            }
            if (verdict.hint.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(verdict.hint, fontSize = 9.5.sp, color = NG.Faint)
            }
        }
    }
}

@Composable
private fun SampleCol(label: String, s: Sample?, modifier: Modifier = Modifier) {
    val v = s?.strength ?: 0
    val tone = if (s == null) NG.Faint else strengthColor(v)
    Box(
        modifier.height(92.dp).clip(RoundedCornerShape(13.dp))
            .background(NG.Void.copy(alpha = 0.45f))
            .border(1.dp, if (s == null) NG.Line else tone.copy(alpha = 0.35f), RoundedCornerShape(13.dp))
            .padding(9.dp)
    ) {
        Column {
            Text(label, fontSize = 10.sp, color = NG.Muted, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            if (s == null) {
                Text(tr("اندازه‌گیری نشده", "not measured"), fontSize = 9.5.sp, color = NG.Faint)
            } else {
                Text("$v", fontWeight = FontWeight.Bold, fontSize = 21.sp, color = tone)
                Text(
                    buildString {
                        if (s.rsrp != Int.MIN_VALUE) append("${s.rsrp} dBm")
                        if (s.pingMs > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("${s.pingMs} ms")
                        }
                        if (isEmpty()) append(tr("بدون مقدار", "no value"))
                    },
                    fontSize = 9.sp, color = NG.Muted, maxLines = 1
                )
            }
        }
    }
}

private data class Verdict(
    val betterAhead: Boolean,
    val delta: Int,
    val text: String,
    val hint: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private fun verdictOf(here: Sample, there: Sample): Verdict {
    val a = sampleScore(here)
    val b = sampleScore(there)
    val d = b - a
    val pct = if (a > 0) (d * 100.0 / a).toInt() else d
    return when {
        d >= 8 -> Verdict(
            true, d,
            "۱۰ متر جلوتر بهتر است (${pct.coerceAtLeast(0)}٪ بهتر)",
            "همان‌جا بمان؛ آنتن و اینترنت بهتری داری.",
            Icons.Filled.Explore
        )
        d <= -8 -> Verdict(
            false, d,
            "اینجا بهتر است (${(-pct).coerceAtLeast(0)}٪ بهتر)",
            "به همین نقطه برگرد؛ جلوتر ضعیف‌تر شده.",
            Icons.Filled.Place
        )
        else -> Verdict(
            false, 0,
            "تقریباً برابر است",
            "فرق محسوسی نیست؛ جایی بمان که راحت‌تری.",
            Icons.Filled.SignalCellularAlt
        )
    }
}

/* ---------------- تنظیمات آنتن ---------------- */

@Composable
private fun BandCard(sim: SignalInfo.Sim?) {
    val ctx = LocalContext.current
    val c = sim?.main
    NgCard(title = tr("قفل باند و آنتن قوی‌تر", "Band lock & stronger signal"), icon = Icons.Filled.Tune) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (c != null && c.band != "—") c.band else tr("باند نامشخص", "band unknown"),
                    fontWeight = FontWeight.Bold, fontSize = 20.sp, color = NG.Teal
                )
                Text(
                    c?.let {
                        listOf(it.bandLabel, if (it.bandwidthMhz > 0) "${it.bandwidthMhz} MHz" else "")
                            .filter { x -> x.isNotBlank() }.joinToString(" · ")
                    }.orEmpty().ifBlank { tr("باند فعلی", "current band") },
                    fontSize = 10.sp, color = NG.Muted
                )
            }
            if (c != null) NgTag(c.tech, if (c.tech.startsWith("5G")) NG.Violet else NG.Cyan)
        }

        Spacer(Modifier.height(9.dp))
        Text(
            tr("قفل باند از داخل برنامه ممکن نیست؛ اندروید این کار را فقط با روت یا منوی مهندسی گوشی اجازه می‌دهد و دست‌کاری آن می‌تواند تماس و اینترنت را قطع کند. اما با همین چند تنظیم، آنتن و سرعت بهتر می‌شود:",
                "Band lock can't be done from an app: Android only allows it with root or the phone's engineering menu, and changing it can cut calls and data. These settings do improve signal and speed:"),
            fontSize = 10.5.sp, color = NG.Muted
        )

        Spacer(Modifier.height(9.dp))
        Column {
            TipLine("۱", tr("اگر ۵G ضعیف است، در تنظیمات شبکه حالت «LTE/4G» را انتخاب کن؛ ۵G ضعیف سرعت را کم می‌کند.",
                "If 5G is weak, set the network mode to LTE/4G; weak 5G slows you down."))
            TipLine("۲", tr("در مناطقی که آنتن کم است، اپراتور را دستی انتخاب کن تا روی دکل قوی‌تر بمانی.",
                "In low-signal areas, pick the operator manually to stay on a stronger tower."))
            TipLine("۳", tr("اگر دو سیم‌کارت داری، دیتا را روی سیم‌کارتی بگذار که آنتن قوی‌تری دارد.",
                "With two SIMs, put mobile data on the one with the stronger signal."))
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton(
                text = tr("تنظیمات شبکه", "Network settings"),
                icon = Icons.Filled.Tune,
                modifier = Modifier.weight(1f)
            ) {
                openSettings(
                    ctx,
                    listOf(
                        Settings.ACTION_WIRELESS_SETTINGS,
                        "android.settings.NETWORK_OPERATOR_SETTINGS",
                        Settings.ACTION_SETTINGS
                    )
                )
            }
            GhostButton(
                text = tr("انتخاب اپراتور", "Choose operator"),
                icon = Icons.Filled.SimCard,
                modifier = Modifier.weight(1f)
            ) {
                openSettings(
                    ctx,
                    listOf(
                        Settings.ACTION_NETWORK_OPERATOR_SETTINGS,
                        Settings.ACTION_WIRELESS_SETTINGS,
                        Settings.ACTION_SETTINGS
                    )
                )
            }
        }
    }
}

@Composable
private fun TipLine(num: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Box(
            Modifier.size(17.dp).clip(CircleShape).background(NG.Teal.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Text(num, fontSize = 9.sp, color = NG.Teal, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(7.dp))
        Text(text, fontSize = 10.sp, color = NG.Muted)
    }
}

/** باز کردن اولین صفحهٔ تنظیماتی که روی این گوشی وجود دارد */
private fun openSettings(ctx: Context, actions: List<String>) {
    for (action in actions) {
        try {
            ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: Throwable) { }
    }
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Throwable) {
        AppState.toast("تنظیمات گوشی باز نشد")
    }
}

/* ---------------- مدل‌های صفحه ---------------- */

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

private data class Sample(
    val strength: Int,
    val rsrp: Int,
    val sinr: Int,
    val pingMs: Long
)

private fun sampleScore(s: Sample): Int {
    val pingScore = if (s.pingMs > 0) (100 - s.pingMs / 3).coerceIn(0L, 100L) else 0L
    return (s.strength * 0.65 + pingScore * 0.35).toInt().coerceIn(0, 100)
}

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

/** نمودار خطی زندهٔ قدرت سیگنال */
@Composable
private fun LiveChart(values: List<Int>, height: androidx.compose.ui.unit.Dp = 78.dp) {
    val tone = strengthColor(values.lastOrNull() ?: 0)
    Box(
        Modifier.fillMaxWidth().height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(NG.Void.copy(alpha = 0.45f))
            .border(1.dp, NG.Line, RoundedCornerShape(12.dp))
    ) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val w = size.width
            val h = size.height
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
            tr("برای دیدن باند، دکل، مشخصات هر دو سیم‌کارت و قدرت سیگنال، اندروید به مجوز «مکان» و «وضعیت تلفن» نیاز دارد. هیچ مکانی ذخیره یا ارسال نمی‌شود.",
                "Android needs Location and Phone permissions to show band, tower, both SIMs and signal strength. No location is stored or sent."),
            fontSize = 11.sp, color = NG.Muted
        )
        Spacer(Modifier.height(9.dp))
        PrimaryButton(
            text = tr("دادن اجازه", "Grant permission"),
            icon = Icons.Filled.Refresh
        ) { onAsk() }
    }
}
