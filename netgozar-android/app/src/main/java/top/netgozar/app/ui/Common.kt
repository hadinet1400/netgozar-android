package top.netgozar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/** متن دوزبانه برای بخش‌های تازه؛ در فارسی همان فارسی، در انگلیسی همان انگلیسی */
fun tr(fa: String, en: String): String = if (top.netgozar.app.core.Lang.isEn()) en else fa

fun bytesText(v: Long): String {
    if (v <= 0) return "0"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var x = v.toDouble()
    var i = 0
    while (x >= 1024 && i < units.size - 1) { x /= 1024; i++ }
    return String.format(Locale.US, if (x >= 100 || i == 0) "%.0f %s" else "%.1f %s", x, units[i])
}

/** سرعت لحظه‌ای بر ثانیه؛ وقتی ترافیکی رد نمی‌شود «—» */
fun speedText(perSec: Long): String = if (perSec <= 0) "—" else bytesText(perSec) + "/s"

private val CardShape = RoundedCornerShape(15.dp)
private val BigCardShape = RoundedCornerShape(24.dp)

/** پس‌زمینهٔ «aurora + mesh» نسخهٔ ویندوز */
@Composable
fun AuroraBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .background(NG.Bg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(NG.Cyan.copy(alpha = 0.10f), NG.Violet.copy(alpha = 0.06f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.04f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.12f, size.height * 0.04f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(NG.Teal.copy(alpha = 0.08f), NG.Blue.copy(alpha = 0.05f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.92f),
                        radius = size.width * 0.7f
                    ),
                    radius = size.width * 0.7f,
                    center = Offset(size.width * 0.92f, size.height * 0.92f)
                )
            }
    )
}

/** کارت پایه: گرادیان سطح، قاب نازک، سایهٔ نرم */
@Composable
fun NgCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    big: Boolean = false,
    action: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = if (big) BigCardShape else CardShape
    Column(
        modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .shadow(if (big) 18.dp else 12.dp, shape, ambientColor = NG.Shadow,
                spotColor = NG.Shadow)
            .clip(shape)
            .background(Brush.linearGradient(listOf(NG.Surface2, NG.Surface), start = Offset(0f, 0f), end = Offset(0f, 900f)))
            .border(1.dp, NG.Line, shape)
            .padding(if (big) 20.dp else 16.dp)
    ) {
        if (title != null || action != null) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (title != null) {
                    Box(
                        Modifier
                            .size(width = 4.dp, height = 17.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.verticalGradient(listOf(NG.Teal, NG.Cyan)))
                    )
                    Spacer(Modifier.width(9.dp))
                    if (icon != null) {
                        Icon(icon, contentDescription = null, tint = NG.Teal, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(7.dp))
                    }
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        color = NG.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                action?.invoke(this)
            }
        }
        content()
    }
}

/** دکمهٔ اصلی ویندوز: گرادیان فیروزه‌ای با متن تیره */
@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .height(44.dp)
            .then(if (enabled) Modifier.shadow(14.dp, shape, ambientColor = NG.Cyan.copy(alpha = 0.45f),
                spotColor = NG.Cyan.copy(alpha = 0.45f)) else Modifier)
            .clip(shape)
            .background(
                if (enabled) Brush.linearGradient(NG.TealGradient)
                else Brush.linearGradient(listOf(NG.Surface3, NG.Surface3))
            )
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (enabled) NG.OnAccent else NG.Faint,
                modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) NG.OnAccent else NG.Faint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** دکمهٔ ثانویه: قاب نازک و سطح شیشه‌ای */
@Composable
fun GhostButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val fg = when {
        !enabled -> NG.Faint
        danger -> NG.Danger
        else -> NG.Text
    }
    val bg = when {
        danger -> NG.Danger.copy(alpha = 0.09f)
        else -> NG.Glass
    }
    val border = when {
        danger -> NG.Danger.copy(alpha = 0.36f)
        else -> NG.Line2
    }
    Row(
        modifier
            .height(42.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 15.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

/** دکمهٔ ریز (همان mini-btn) */
@Composable
fun MiniButton(
    text: String,
    icon: ImageVector? = null,
    tint: Color = NG.Muted,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    Row(
        Modifier
            .height(30.dp)
            .clip(shape)
            .background(NG.Glass)
            .border(1.dp, NG.Line2, shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = tint, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

/** چیپ وضعیت بالای صفحه */
@Composable
fun StatusChip(text: String, tone: Color = NG.Muted, icon: ImageVector? = null, compact: Boolean = false) {
    val shape = CircleShape
    Row(
        Modifier
            .height(if (compact) 25.dp else 30.dp)
            .clip(shape)
            .background(tone.copy(alpha = 0.10f))
            .border(1.dp, tone.copy(alpha = 0.36f), shape)
            .padding(horizontal = if (compact) 8.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(if (compact) 11.dp else 13.dp))
            Spacer(Modifier.width(if (compact) 4.dp else 5.dp))
        }
        Text(text, fontSize = if (compact) 10.sp else 11.5.sp, fontWeight = FontWeight.Bold, color = tone, maxLines = 1)
    }
}

/** کارت متریک: آیکون رنگی + برچسب + عدد مونو */
@Composable
fun MetricCard(
    label: String,
    value: String,
    foot: String? = null,
    icon: ImageVector,
    tone: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(15.dp)
    Column(
        modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(NG.Surface2, NG.Surface), start = Offset(0f, 0f), end = Offset(0f, 420f)))
            .border(1.dp, NG.Line, shape)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(tone.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(9.dp))
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NG.Muted, maxLines = 1)
        }
        Spacer(Modifier.height(7.dp))
        Text(
            value,
            style = Mono.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
            color = NG.Text,
            maxLines = 1
        )
        if (foot != null) {
            Spacer(Modifier.height(2.dp))
            Text(foot, fontSize = 10.5.sp, color = NG.Faint, maxLines = 1)
        }
    }
}

/** نوار پیشرفت با گرادیان */
@Composable
fun NgProgress(percent: Int, height: Dp = 8.dp) {
    val p = (percent.coerceIn(0, 100)) / 100f
    val colors = when {
        percent >= 90 -> NG.BadGradient
        percent >= 75 -> NG.BusyGradient
        else -> listOf(NG.Teal, NG.Cyan)
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(NG.Line)
    ) {
        Box(
            Modifier
                .fillMaxWidth(p)
                .height(height)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(colors))
        )
    }
}

/** جعبهٔ خالی با قاب نقطه‌چین */
@Composable
fun EmptyBox(text: String, padding: Dp = 24.dp) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(shape)
            .background(NG.Void.copy(alpha = 0.30f))
            .drawBehind {
                drawRoundRect(
                    color = NG.Line2,
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)
                    ),
                    cornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx()),
                    size = Size(size.width, size.height)
                )
            }
            .padding(padding),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 12.5.sp, color = NG.Faint, textAlign = TextAlign.Center)
    }
}

@Composable
fun Dot(color: Color, size: Dp = 9.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun LabelValue(label: String, value: String, valueColor: Color = NG.Text) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.5.sp, color = NG.Muted)
        Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

/** برچسب کوچک (tag) */
@Composable
fun NgTag(text: String, tone: Color = NG.Muted) {
    val shape = CircleShape
    Box(
        Modifier
            .clip(shape)
            .background(tone.copy(alpha = 0.14f))
            .border(1.dp, tone.copy(alpha = 0.30f), shape)
            .padding(horizontal = 9.dp, vertical = 2.dp)
    ) {
        Text(text, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = tone, maxLines = 1)
    }
}

@Composable
fun HLine() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(NG.Line))
}

/** فیلد ورودی مطابق استایل ویندوز */
@Composable
fun NgTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    mono: Boolean = false,
    centered: Boolean = false,
    fontSize: TextUnit = 13.sp,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions =
        androidx.compose.foundation.text.KeyboardOptions.Default
) {
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, color = NG.Faint, fontSize = fontSize) },
        singleLine = singleLine,
        minLines = minLines,
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = if (mono) NG.Cyan else NG.Text,
            fontFamily = if (mono) MonoFamily else NgFont,
            fontWeight = if (mono) FontWeight.Bold else FontWeight.Normal,
            fontSize = fontSize,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            letterSpacing = if (mono) 1.5.sp else 0.sp
        ),
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(11.dp),
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedContainerColor = NG.Void.copy(alpha = 0.80f),
            unfocusedContainerColor = NG.Void.copy(alpha = 0.58f),
            focusedBorderColor = NG.Cyan,
            unfocusedBorderColor = NG.Line2,
            cursorColor = NG.Cyan
        )
    )
}
