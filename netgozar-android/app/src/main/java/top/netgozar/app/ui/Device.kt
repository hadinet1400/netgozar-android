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
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import kotlinx.coroutines.withContext
import top.netgozar.app.core.AppState
import top.netgozar.app.core.DeviceInfo
import top.netgozar.app.core.Lang
import java.util.Locale

/**
 * صفحهٔ «اطلاعات دستگاه»: سخت‌افزار، پردازنده با فرکانس زندهٔ هر هسته،
 * حافظه، فضا، باتری، نمایشگر، سنسورها و مدت روشن‌بودن.
 */
@Composable
fun DeviceScreen() {
    val ctx = LocalContext.current
    val en = Lang.isEn()
    var snap by remember { mutableStateOf<DeviceInfo.Snap?>(null) }

    // پردازنده، حافظه و باتری زنده‌اند؛ هر ۲ ثانیه تازه می‌شوند
    LaunchedEffect(Unit) {
        while (true) {
            val s = withContext(Dispatchers.IO) { runCatching { DeviceInfo.read(ctx) }.getOrNull() }
            if (s != null) snap = s
            delay(2_000)
        }
    }

    val s = snap
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(6.dp))

        if (s == null) {
            NgCard(title = tr("در حال خواندن…", "Reading…"), icon = Icons.Filled.PhoneAndroid) {
                Text(tr("اطلاعات دستگاه خوانده می‌شود.", "Reading device information."), fontSize = 11.5.sp, color = NG.Muted)
            }
            return@Column
        }

        // ---- کارت هویت دستگاه ----
        NgCard(title = tr("دستگاه", "Device"), icon = Icons.Filled.Smartphone) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(NG.Teal.copy(alpha = 0.25f), NG.Cyan.copy(alpha = 0.08f))))
                        .border(1.dp, NG.Teal.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.PhoneAndroid, null, tint = NG.Teal, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "${s.manufacturer} ${s.model}".trim(),
                        fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NG.Text,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${s.android} · ${s.abi}",
                        fontSize = 11.sp, color = NG.Muted, maxLines = 1
                    )
                }
                if (s.rooted) NgTag(tr("روت", "root"), NG.Amber)
            }

            Spacer(Modifier.height(10.dp))
            HLine()
            Spacer(Modifier.height(8.dp))

            SpecRow(tr("برند", "Brand"), s.brand.ifBlank { "—" })
            SpecRow(tr("مدل", "Model"), s.model.ifBlank { "—" })
            SpecRow(tr("نام دستگاه", "Device"), s.device.ifBlank { "—" })
            SpecRow(tr("برد", "Board"), s.board.ifBlank { "—" })
            SpecRow(tr("سخت‌افزار", "Hardware"), s.hardware.ifBlank { "—" })
            SpecRow(tr("اندروید", "Android"), "${s.android} (SDK ${s.sdk})")
            SpecRow(tr("پچ امنیتی", "Security patch"), s.securityPatch.ifBlank { "—" })
            SpecRow(tr("کرنل", "Kernel"), s.kernel.ifBlank { "—" })
            SpecRow(tr("معماری", "Architecture"), s.abi.ifBlank { "—" })
            SpecRow(tr("مدت روشن بودن", "Uptime"), uptimeText(s.uptimeMs, en))
            SpecRow(tr("برنامه‌های نصب‌شده", "Installed apps"), "${s.appCount}")

            Spacer(Modifier.height(10.dp))
            GhostButton(
                text = tr("کپی مشخصات دستگاه", "Copy device details"),
                icon = Icons.Filled.ContentCopy,
                modifier = Modifier.fillMaxWidth()
            ) {
                AppState.copyText(ctx, DeviceInfo.plain(s), tr("مشخصات کپی شد", "Details copied"))
            }
        }

        // ---- پردازنده ----
        NgCard(
            title = tr("پردازنده", "Processor"),
            icon = Icons.Filled.DeveloperBoard,
            action = { NgTag(tr("${s.cores.size} هسته", "${s.cores.size} cores"), NG.Cyan) }
        ) {
            val maxAll = s.cores.maxOfOrNull { it.maxMhz }?.coerceAtLeast(1) ?: 1
            s.cores.forEach { core ->
                val ratio = if (core.maxMhz > 0) core.curMhz.toFloat() / core.maxMhz else 0f
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        tr("هستهٔ ${faDigit(core.index)}", "Core ${core.index}"),
                        fontSize = 10.5.sp, color = NG.Muted,
                        modifier = Modifier.width(64.dp), maxLines = 1
                    )
                    Box(
                        Modifier.weight(1f).height(7.dp).clip(CircleShape)
                            .background(NG.Line)
                    ) {
                        Box(
                            Modifier.fillMaxWidth(ratio.coerceIn(0.02f, 1f)).height(7.dp).clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        if (ratio > 0.85f) listOf(NG.Amber, NG.Danger)
                                        else listOf(NG.Teal, NG.Cyan)
                                    )
                                )
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Text(
                        if (core.curMhz > 0) "${core.curMhz} MHz" else "—",
                        style = Mono.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                        color = NG.Text,
                        modifier = Modifier.width(64.dp),
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                tr("بیشترین فرکانس این پردازنده: $maxAll MHz — مقدار هر هسته لحظه‌ای است.",
                    "Max frequency of this CPU: $maxAll MHz — each core value is live."),
                fontSize = 9.5.sp, color = NG.Faint
            )
        }

        // ---- حافظه ----
        NgCard(title = tr("حافظه", "Memory"), icon = Icons.Filled.Memory) {
            val ram = s.ram
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("رم", "RAM"), fontSize = 12.sp, color = NG.Muted, modifier = Modifier.weight(1f))
                Text(
                    "${ram.percent}%",
                    fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    color = if (ram.percent >= 90) NG.Danger else if (ram.percent >= 75) NG.Amber else NG.Teal
                )
            }
            Spacer(Modifier.height(5.dp))
            NgProgress(ram.percent)
            Spacer(Modifier.height(5.dp))
            Text(
                tr(
                    "استفاده‌شده ${bytesText(ram.used)} از ${bytesText(ram.total)} · آزاد ${bytesText(ram.avail)}",
                    "Used ${bytesText(ram.used)} of ${bytesText(ram.total)} · free ${bytesText(ram.avail)}"
                ),
                fontSize = 10.sp, color = NG.Faint
            )

            Spacer(Modifier.height(12.dp))
            HLine()
            Spacer(Modifier.height(10.dp))

            val st = s.storage
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.SdStorage, null, tint = NG.Violet, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(7.dp))
                Text(tr("فضای داخلی", "Internal storage"), fontSize = 12.sp, color = NG.Muted, modifier = Modifier.weight(1f))
                Text(
                    "${st.percent}%",
                    fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    color = if (st.percent >= 90) NG.Danger else if (st.percent >= 75) NG.Amber else NG.Teal
                )
            }
            Spacer(Modifier.height(5.dp))
            NgProgress(st.percent)
            Spacer(Modifier.height(5.dp))
            Text(
                tr(
                    "استفاده‌شده ${bytesText(st.used)} از ${bytesText(st.total)} · آزاد ${bytesText(st.free)}",
                    "Used ${bytesText(st.used)} of ${bytesText(st.total)} · free ${bytesText(st.free)}"
                ),
                fontSize = 10.sp, color = NG.Faint
            )
        }

        // ---- باتری ----
        NgCard(title = tr("باتری", "Battery"), icon = Icons.Filled.BatteryFull) {
            val b = s.battery
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(58.dp).clip(RoundedCornerShape(17.dp))
                        .background(batteryTone(b.percent).copy(alpha = 0.15f))
                        .border(1.dp, batteryTone(b.percent).copy(alpha = 0.35f), RoundedCornerShape(17.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${b.percent}%",
                            fontWeight = FontWeight.Bold, fontSize = 16.sp, color = batteryTone(b.percent)
                        )
                        Text(
                            if (b.charging) tr("شارژ", "charging") else tr("باتری", "battery"),
                            fontSize = 8.sp, color = NG.Faint, maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Thermostat, null, tint = NG.Amber, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (b.tempC > 0f) String.format(Locale.US, "%.1f °C", b.tempC) else "—",
                            style = Mono.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            color = if (b.tempC >= 43f) NG.Danger else NG.Text
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (b.voltageMv > 0) "${b.voltageMv} mV" else "—",
                            style = Mono.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            color = NG.Text
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        listOf(
                            if (b.health.isNotBlank()) tr("سلامت: ${b.health}", "health: ${b.health}") else "",
                            if (b.technology.isNotBlank()) b.technology else "",
                            if (b.currentMa != 0) "${b.currentMa} mA" else ""
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        fontSize = 10.sp, color = NG.Muted, maxLines = 2
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(NG.Line)
            ) {
                Box(
                    Modifier.fillMaxWidth((b.percent.coerceIn(0, 100)) / 100f)
                        .height(8.dp).clip(CircleShape).background(batteryTone(b.percent))
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                if (b.charging) tr("در حال شارژ از ${b.plugged}", "Charging from ${b.plugged}")
                else tr("روی شارژ نیست", "Not charging"),
                fontSize = 10.sp, color = NG.Faint
            )
        }

        // ---- نمایشگر ----
        NgCard(title = tr("نمایشگر", "Display"), icon = Icons.Filled.PhoneAndroid) {
            SpecRow(tr("رزولوشن", "Resolution"), "${s.display.widthPx} × ${s.display.heightPx}")
            SpecRow(tr("چگالی", "Density"), "${s.display.densityDpi} dpi")
            SpecRow(
                tr("اندازه", "Size"),
                if (s.display.inches > 0f) String.format(Locale.US, "%.2f ″", s.display.inches) else "—"
            )
            SpecRow(
                tr("نرخ نوسازی", "Refresh rate"),
                if (s.display.refreshHz > 0f) String.format(Locale.US, "%.0f Hz", s.display.refreshHz) else "—"
            )
            SpecRow("HDR", if (s.display.hdr) tr("پشتیبانی می‌شود", "supported") else tr("خیر", "no"))
        }

        // ---- سنسورها ----
        if (s.sensors.isNotEmpty()) {
            NgCard(
                title = tr("سنسورها", "Sensors"),
                icon = Icons.Filled.Sensors,
                action = { NgTag("${s.sensors.size}", NG.Teal) }
            ) {
                s.sensors.take(24).forEach { name ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Dot(NG.Teal, 5.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(name, fontSize = 10.5.sp, color = NG.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (s.sensors.size > 24) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr("و ${s.sensors.size - 24} سنسور دیگر", "and ${s.sensors.size - 24} more"),
                        fontSize = 9.5.sp, color = NG.Faint
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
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

private fun batteryTone(percent: Int): Color = when {
    percent <= 15 -> NG.Danger
    percent <= 35 -> NG.Amber
    else -> NG.Ok
}

private fun faDigit(n: Int): String = n.toString()

private fun uptimeText(ms: Long, en: Boolean): String {
    val totalMin = ms / 60_000
    val days = totalMin / 1440
    val hours = (totalMin % 1440) / 60
    val mins = totalMin % 60
    return if (en) {
        buildString {
            if (days > 0) append("${days}d ")
            if (hours > 0 || days > 0) append("${hours}h ")
            append("${mins}m")
        }
    } else {
        buildString {
            if (days > 0) append("$days روز ")
            if (hours > 0 || days > 0) append("$hours ساعت ")
            append("$mins دقیقه")
        }
    }
}
