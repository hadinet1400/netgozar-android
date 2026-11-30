package top.netgozar.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.R

/** همان پالت «Signal Room» نسخهٔ ویندوز */
object NG {
    val Void = Color(0xFF03070D)
    val Bg = Color(0xFF04080F)
    val Bg2 = Color(0xFF071120)
    val Surface = Color(0xFF0B1728)
    val Surface2 = Color(0xFF102338)
    val Surface3 = Color(0xFF16304A)

    val Line = Color(0x2178B4E1)   // rgba(120,180,225,.13)
    val Line2 = Color(0x4278B4E1)  // .26
    val Line3 = Color(0x7078B4E1)  // .44

    val Text = Color(0xFFEAF4FF)
    val Warm = Color(0xFFFDF6EC)
    val Muted = Color(0xFF93AEC8)
    val Faint = Color(0xFF5F7C98)

    val Teal = Color(0xFF2DD4BF)
    val Cyan = Color(0xFF22D3EE)
    val Blue = Color(0xFF4D8DFF)
    val Violet = Color(0xFFA879FF)
    val Magenta = Color(0xFFFF4FA3)
    val Amber = Color(0xFFFFB020)
    val Acid = Color(0xFFA3E635)

    val Ok = Color(0xFF31D68A)
    val Danger = Color(0xFFFF5470)

    /** متن روی دکمهٔ گرادیانی */
    val OnAccent = Color(0xFF041820)

    val TealGradient = listOf(Teal, Cyan, Blue)
    val LiveGradient = listOf(Acid, Ok)
    val BusyGradient = listOf(Amber, Color(0xFFFF8A3D))
    val BadGradient = listOf(Danger, Magenta)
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

private val NgScheme = darkColorScheme(
    primary = NG.Teal,
    onPrimary = NG.OnAccent,
    primaryContainer = NG.Surface3,
    onPrimaryContainer = NG.Warm,
    secondary = NG.Cyan,
    onSecondary = NG.OnAccent,
    tertiary = NG.Violet,
    background = NG.Bg,
    onBackground = NG.Text,
    surface = NG.Surface,
    onSurface = NG.Text,
    surfaceVariant = NG.Surface2,
    onSurfaceVariant = NG.Muted,
    outline = NG.Line2,
    outlineVariant = NG.Line,
    error = NG.Danger,
    onError = Color(0xFF2A0000)
)

@Composable
fun NgTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = NgScheme, typography = NgType, shapes = NgShapes, content = content)
}
