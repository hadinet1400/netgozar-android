package top.netgozar.app.ui

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.R
import top.netgozar.app.core.Prefs

/**
 * حالت تم: «system» از تنظیمات گوشی پیروی می‌کند، «light» روشن و «dark» تیره.
 * انتخاب کاربر در Preferences ذخیره می‌شود و بین اجراها می‌ماند.
 */
object NgThemeState {
    /** system | light | dark */
    var mode by mutableStateOf("system")

    val isDark: Boolean get() = darkNow
}

/** وضعیت واقعی تیره/روشن؛ با تغییر تم، همهٔ رنگ‌های NG دوباره خوانده می‌شوند */
private var darkNow by mutableStateOf(true)

/** رنگ واقعی را از حالت انتخاب‌شده و تنظیمات گوشی حساب می‌کند */
fun resolveDark(ctx: Context): Boolean {
    val sys = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    return when (Prefs.themeMode) {
        "light" -> false
        "dark" -> true
        else -> sys
    }
}

/** همان پالت «Signal Room» نسخهٔ ویندوز — حالا دو نسخهٔ تیره و روشن */
object NG {
    private val d: Boolean get() = darkNow

    /* ---------- سطوح ---------- */
    val Void: Color get() = if (d) Color(0xFF03070D) else Color(0xFFF0F5FB)
    val Bg: Color get() = if (d) Color(0xFF04080F) else Color(0xFFF3F7FC)
    val Bg2: Color get() = if (d) Color(0xFF071120) else Color(0xFFE7EFF9)
    val Surface: Color get() = if (d) Color(0xFF0B1728) else Color(0xFFFFFFFF)
    val Surface2: Color get() = if (d) Color(0xFF102338) else Color(0xFFF7FAFE)
    val Surface3: Color get() = if (d) Color(0xFF16304A) else Color(0xFFE5EEF8)

    /* ---------- خط‌ها و شیشه ---------- */
    val Line: Color get() = if (d) Color(0x2178B4E1) else Color(0x1A2E5A85)
    val Line2: Color get() = if (d) Color(0x4278B4E1) else Color(0x332E5A85)
    val Line3: Color get() = if (d) Color(0x7078B4E1) else Color(0x552E5A85)
    /** پرکنندهٔ بسیار ملایم روی سطح (جای Color.White.copy در تم تیره) */
    val Glass: Color get() = if (d) Color(0x08FFFFFF) else Color(0x0B2B5B8A)
    val Glass2: Color get() = if (d) Color(0x12FFFFFF) else Color(0x142B5B8A)
    val Shadow: Color get() = if (d) Color(0x8C000000) else Color(0x1F1E3A5C)

    /* ---------- متن ---------- */
    val Text: Color get() = if (d) Color(0xFFEAF4FF) else Color(0xFF0C1B2A)
    val Warm: Color get() = if (d) Color(0xFFFDF6EC) else Color(0xFF12202F)
    val Muted: Color get() = if (d) Color(0xFF93AEC8) else Color(0xFF51687E)
    val Faint: Color get() = if (d) Color(0xFF5F7C98) else Color(0xFF8BA0B5)

    /* ---------- رنگ‌های تأکیدی ---------- */
    val Teal: Color get() = if (d) Color(0xFF2DD4BF) else Color(0xFF0E9A8E)
    val Cyan: Color get() = if (d) Color(0xFF22D3EE) else Color(0xFF0A87A6)
    val Blue: Color get() = if (d) Color(0xFF4D8DFF) else Color(0xFF2F6FEB)
    val Violet: Color get() = if (d) Color(0xFFA879FF) else Color(0xFF7448D8)
    val Magenta: Color get() = if (d) Color(0xFFFF4FA3) else Color(0xFFD4357A)
    val Amber: Color get() = if (d) Color(0xFFFFB020) else Color(0xFFBE7503)
    val Acid: Color get() = if (d) Color(0xFFA3E635) else Color(0xFF5B9410)

    val Ok: Color get() = if (d) Color(0xFF31D68A) else Color(0xFF0D9468)
    val Danger: Color get() = if (d) Color(0xFFFF5470) else Color(0xFFD32E4B)

    /** متن روی دکمهٔ گرادیانی */
    val OnAccent: Color get() = if (d) Color(0xFF041820) else Color(0xFFFFFFFF)

    val TealGradient: List<Color> get() = listOf(Teal, Cyan, Blue)
    val LiveGradient: List<Color> get() = listOf(Acid, Ok)
    val BusyGradient: List<Color> get() = listOf(Amber, Color(0xFFFF8A3D))
    val BadGradient: List<Color> get() = listOf(Danger, Magenta)
}

val NgFont = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

val MonoFamily = FontFamily.Monospace

/** عدد و آدرس و شمارنده‌ها با فونت دوطولی (مثل Consolas در نسخهٔ ویندوز) */
val Mono = TextStyle(fontFamily = MonoFamily, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp)

private val NgType = Typography(
    displaySmall = TextStyle(fontFamily = NgFont, fontWeight = FontWeight.Bold, fontSize = 30.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = NgFont, fontWeight = FontWeight.Bold, fontSize = 23.sp),
    headlineSmall = TextStyle(fontFamily = NgFont, fontWeight = FontWeight.Bold, fontSize = 21.sp),
    titleLarge = TextStyle(fontFamily = NgFont, fontWeight = FontWeight.Bold, fontSize = 19.sp),
    titleMedium = TextStyle(fontFamily = NgFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    titleSmall = TextStyle(fontFamily = NgFont, fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
    bodyLarge = TextStyle(fontFamily = NgFont, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    bodyMedium = TextStyle(fontFamily = NgFont, fontWeight = FontWeight.Normal, fontSize = 13.5.sp),
    bodySmall = TextStyle(fontFamily = NgFont, fontWeight = FontWeight.Normal, fontSize = 12.sp),
    labelLarge = TextStyle(fontFamily = NgFont, fontWeight = FontWeight.Bold, fontSize = 13.sp),
    labelMedium = TextStyle(fontFamily = NgFont, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
    labelSmall = TextStyle(fontFamily = NgFont, fontWeight = FontWeight.Medium, fontSize = 10.5.sp, letterSpacing = 0.3.sp)
)

private val NgShapes = Shapes(
    extraSmall = RoundedCornerShape(9.dp),
    small = RoundedCornerShape(11.dp),
    medium = RoundedCornerShape(15.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val NgDarkScheme = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF041820),
    primaryContainer = Color(0xFF16304A),
    onPrimaryContainer = Color(0xFFFDF6EC),
    secondary = Color(0xFF22D3EE),
    onSecondary = Color(0xFF041820),
    tertiary = Color(0xFFA879FF),
    background = Color(0xFF04080F),
    onBackground = Color(0xFFEAF4FF),
    surface = Color(0xFF0B1728),
    onSurface = Color(0xFFEAF4FF),
    surfaceVariant = Color(0xFF102338),
    onSurfaceVariant = Color(0xFF93AEC8),
    outline = Color(0x4278B4E1),
    outlineVariant = Color(0x2178B4E1),
    error = Color(0xFFFF5470),
    onError = Color(0xFF2A0000)
)

private val NgLightScheme = lightColorScheme(
    primary = Color(0xFF0E9A8E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF5F1),
    onPrimaryContainer = Color(0xFF06302C),
    secondary = Color(0xFF0A87A6),
    onSecondary = Color.White,
    tertiary = Color(0xFF7448D8),
    background = Color(0xFFF3F7FC),
    onBackground = Color(0xFF0C1B2A),
    surface = Color.White,
    onSurface = Color(0xFF0C1B2A),
    surfaceVariant = Color(0xFFF7FAFE),
    onSurfaceVariant = Color(0xFF51687E),
    outline = Color(0x332E5A85),
    outlineVariant = Color(0x1A2E5A85),
    error = Color(0xFFD32E4B),
    onError = Color.White
)

@Composable
fun NgTheme(content: @Composable () -> Unit) {
    val sys = isSystemInDarkTheme()
    val dark = when (NgThemeState.mode) {
        "light" -> false
        "dark" -> true
        else -> sys
    }
    // پیش از ترکیب محتوا مقدار واقعی تنظیم می‌شود تا رنگ‌ها از فریم اول درست باشند
    if (darkNow != dark) darkNow = dark

    MaterialTheme(
        colorScheme = if (dark) NgDarkScheme else NgLightScheme,
        typography = NgType,
        shapes = NgShapes,
        content = content
    )
}
