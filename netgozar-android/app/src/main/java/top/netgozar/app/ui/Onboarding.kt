package top.netgozar.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.R
import top.netgozar.app.core.AppLock
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Prefs

/**
 * خوش‌آمدگویی اولین اجرا: چهار قدم کوتاه پیش از ورود به برنامه.
 *
 * ۱) برنامه چه می‌کند  ۲) انتخاب زبان  ۳) انتخاب تم  ۴) راهنمای قدم‌به‌قدم
 * هیچ‌کدام اجباری نیست و همه بعداً از تنظیمات هم قابل تغییر است.
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    var step by remember { mutableStateOf(0) }
    var lang by remember { mutableStateOf(if (Prefs.language == "en") "en" else "fa") }
    var theme by remember { mutableStateOf(Prefs.themeMode) }
    val en = lang == "en"

    fun finish() {
        Prefs.onboarded = true
        (ctx as? Activity)?.recreate() ?: onDone()
    }

    Box(Modifier.fillMaxSize().background(NG.Void)) {
        AuroraBackdrop()
        Column(
            Modifier.fillMaxSize().padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(46.dp))

            // نشان برنامه
            Box(
                Modifier.size(78.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(NG.Teal, NG.Cyan, NG.Blue))),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.logo),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(Modifier.height(12.dp))
            Text("NetGozar", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = NG.Text)
            Text(
                if (en) "Secure, fast access — one tap" else "دسترسی امن و سریع — با یک ضربه",
                fontSize = 11.5.sp, color = NG.Muted
            )

            Spacer(Modifier.height(16.dp))

            // نقطه‌های مرحله
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(4) { i ->
                    Box(
                        Modifier
                            .height(4.dp)
                            .width(if (i == step) 26.dp else 10.dp)
                            .clip(CircleShape)
                            .background(if (i <= step) NG.Teal else NG.Surface3)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (step) {
                    0 -> WelcomeStep(en)
                    1 -> LanguageStep(en, lang) { lang = it; Prefs.language = it; AppState.setLang(it) }
                    2 -> ThemeStep(en, theme) { theme = it; Prefs.themeMode = it; NgThemeState.mode = it }
                    else -> TourStep(en)
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (step > 0) {
                    GhostButton(
                        if (en) "Back" else "قبلی",
                        modifier = Modifier.weight(1f)
                    ) { step -= 1 }
                }
                PrimaryButton(
                    text = when {
                        step == 3 -> if (en) "Start using NetGozar" else "شروع استفاده از NetGozar"
                        step == 0 -> if (en) "Let's go" else "شروع"
                        else -> if (en) "Next" else "بعدی"
                    },
                    modifier = Modifier.weight(if (step > 0) 1.6f else 1f)
                ) {
                    if (step == 3) finish() else step += 1
                }
            }
            Text(
                if (en) "You can change language and theme later in Settings."
                else "زبان و تم را بعداً از تنظیمات هم می‌توانی عوض کنی.",
                fontSize = 9.5.sp, color = NG.Faint, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun WelcomeStep(en: Boolean) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            if (en) "Welcome to NetGozar" else "به NetGozar خوش آمدی",
            fontSize = 17.sp, fontWeight = FontWeight.Bold, color = NG.Text
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (en) "A fast, secure way to reach the sites and apps that are blocked for users in Iran."
            else "راهی سریع و امن برای باز کردن سایت‌ها و برنامه‌هایی که برای کاربران ایران بسته شده‌اند.",
            fontSize = 12.sp, color = NG.Muted, lineHeight = 20.sp
        )
        Spacer(Modifier.height(14.dp))
        listOf(
            Triple(
                Icons.Filled.PowerSettingsNew,
                if (en) "One tap to connect" else "اتصال با یک ضربه",
                if (en) "The big button on Home connects you through an encrypted tunnel."
                else "دکمهٔ بزرگ صفحهٔ خانه تو را از یک تونل رمزنگاری‌شده وصل می‌کند."
            ),
            Triple(
                Icons.Filled.VpnKey,
                if (en) "No account, no subscription" else "بدون حساب و بدون اشتراک",
                if (en) "Nothing to buy or activate. Add your server link or QR code and connect."
                else "چیزی برای خرید یا فعال‌سازی نیست؛ لینک یا کد QR سرورت را اضافه کن و وصل شو."
            ),
            Triple(
                Icons.Filled.Shield,
                if (en) "Your traffic is never logged" else "ترافیک تو ثبت نمی‌شود",
                if (en) "No ads, no data selling, no content inspection."
                else "بدون تبلیغ، بدون فروش داده و بدون بررسی محتوای ترافیک."
            )
        ).forEach { (icon, title, body) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                        .background(NG.Teal.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) { Icon(icon, null, tint = NG.Teal, modifier = Modifier.size(17.dp)) }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                    Text(body, fontSize = 11.sp, color = NG.Muted, lineHeight = 17.sp)
                }
            }
        }
    }
}

@Composable
private fun LanguageStep(en: Boolean, lang: String, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text(
            if (en) "Choose your language" else "زبان برنامه را انتخاب کن",
            fontSize = 17.sp, fontWeight = FontWeight.Bold, color = NG.Text
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (en) "You can switch at any time from the top bar."
            else "هر وقت خواستی از نوار بالا هم می‌توانی عوض کنی.",
            fontSize = 11.5.sp, color = NG.Muted
        )
        Spacer(Modifier.height(16.dp))
        PickCard("فارسی", "Persian", "فا", lang == "fa") { onPick("fa") }
        Spacer(Modifier.height(9.dp))
        PickCard("English", "انگلیسی", "EN", lang == "en") { onPick("en") }
    }
}

@Composable
private fun ThemeStep(en: Boolean, theme: String, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text(
            if (en) "Choose the app theme" else "تم برنامه را انتخاب کن",
            fontSize = 17.sp, fontWeight = FontWeight.Bold, color = NG.Text
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (en) "System follows your phone's light or dark setting."
            else "«سیستم» از حالت روشن یا تیرهٔ گوشی پیروی می‌کند.",
            fontSize = 11.5.sp, color = NG.Muted
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeBox(if (en) "System" else "سیستم", "A", theme == "system", Modifier.weight(1f)) { onPick("system") }
            ThemeBox(if (en) "Light" else "روشن", "☀", theme == "light", Modifier.weight(1f)) { onPick("light") }
            ThemeBox(if (en) "Dark" else "تیره", "☾", theme == "dark", Modifier.weight(1f)) { onPick("dark") }
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Palette, null, tint = NG.Cyan, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                if (en) "The change is applied right away." else "تغییر همین لحظه اعمال می‌شود.",
                fontSize = 11.sp, color = NG.Muted
            )
        }
    }
}

private data class TourItem(val icon: ImageVector, val fa: String, val en: String, val bodyFa: String, val bodyEn: String)

@Composable
private fun TourStep(en: Boolean) {
    val items = listOf(
        TourItem(
            Icons.Filled.PowerSettingsNew,
            "۱) اتصال و قطع", "1) Connect",
            "در خانه دکمهٔ بزرگ را بزن. پایینش IP تونل و کشور خروجی را می‌بینی. کارت «پایداری» کیفیت اتصال را نشان می‌دهد.",
            "Tap the big button on Home. Below it you see the tunnel IP and exit country. The stability card scores your connection."
        ),
        TourItem(
            Icons.Filled.Dns,
            "۲) سرورها", "2) Servers",
            "سرورها را از لینک، QR یا لینک اشتراک اضافه کن. «تست همه» پینگ می‌گیرد و سریع‌ترین را انتخاب می‌کند. ستاره‌دارها بالای فهرست می‌آیند.",
            "Add servers by link, QR or subscription. Test all pings and picks the fastest. Starred servers appear at the top."
        ),
        TourItem(
            Icons.Filled.Security,
            "۳) بدون اشتراک", "3) No subscription",
            "برنامه حساب و سریال ندارد. سرورها را خودت با لینک یا QR اضافه می‌کنی و همه‌چیز روی گوشی خودت می‌ماند.",
            "The app has no account or serial. You add servers by link or QR and everything stays on your phone."
        ),
        TourItem(
            Icons.Filled.Speed,
            "۴) ابزارها", "4) Tools",
            "سنجش کامل شبکه، تست دسترسی سایت‌ها، بهترین DNS، بررسی پورت و دانلود امن همه در تب «ابزارها» هستند.",
            "Full network check, site reachability, best DNS, port test and safe download are all in Tools."
        ),
        TourItem(
            Icons.Filled.Widgets,
            "۵) ویجت و اتصال سریع", "5) Widget & quick toggle",
            "ویجت NetGozar را روی صفحهٔ خانه بگذار یا کاشی آن را به تنظیمات سریع اضافه کن تا بدون باز کردن برنامه وصل شوی.",
            "Add the NetGozar widget to your home screen or its tile to Quick Settings to connect without opening the app."
        ),
        TourItem(
            Icons.Filled.Fingerprint,
            "۶) قفل و امنیت", "6) Lock & security",
            "در تنظیمات اول پین یا الگو بگذار، بعد دکمهٔ اثر انگشت را بزن تا فعال شود. با رفتن به پس‌زمینه دوباره قفل می‌شود.",
            "In Settings set a PIN or pattern first, then tap Fingerprint to turn it on. It re-locks when the app goes to the background."
        )
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            if (en) "A quick tour of every feature" else "راهنمای سریع همهٔ قابلیت‌ها",
            fontSize = 17.sp, fontWeight = FontWeight.Bold, color = NG.Text
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (en) "Six steps to get the most out of NetGozar."
            else "شش قدم تا بهترین استفاده از NetGozar.",
            fontSize = 11.5.sp, color = NG.Muted
        )
        Spacer(Modifier.height(12.dp))
        items.forEach { item ->
            Row(
                Modifier.fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NG.Surface.copy(alpha = 0.6f))
                    .border(1.dp, NG.Line2, RoundedCornerShape(12.dp))
                    .padding(11.dp)
            ) {
                Box(
                    Modifier.size(32.dp).clip(RoundedCornerShape(9.dp))
                        .background(NG.Cyan.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) { Icon(item.icon, null, tint = NG.Cyan, modifier = Modifier.size(16.dp)) }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(if (en) item.en else item.fa, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                    Spacer(Modifier.height(2.dp))
                    Text(if (en) item.bodyEn else item.bodyFa, fontSize = 10.8.sp, color = NG.Muted, lineHeight = 16.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val ctx = LocalContext.current
        val bioReady = remember { AppLock.biometricAvailable(ctx) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (bioReady) Icons.Filled.CheckCircle else Icons.Filled.Fingerprint,
                null,
                tint = if (bioReady) NG.Ok else NG.Faint,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                if (en) {
                    if (bioReady) "Fingerprint lock is ready on this phone"
                    else "Fingerprint lock is not available on this phone"
                } else {
                    if (bioReady) "قفل اثر انگشت روی این گوشی آماده است"
                    else "قفل اثر انگشت روی این گوشی در دسترس نیست"
                },
                fontSize = 10.5.sp, color = NG.Faint
            )
        }
    }
}

@Composable
private fun PickCard(title: String, subtitle: String, badge: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(if (selected) NG.Teal.copy(alpha = 0.14f) else NG.Surface)
            .border(1.dp, if (selected) NG.Teal.copy(alpha = 0.6f) else NG.Line2, shape)
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(11.dp))
                .background(if (selected) NG.Teal.copy(alpha = 0.25f) else NG.Surface2),
            contentAlignment = Alignment.Center
        ) {
            Text(badge, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (selected) NG.Teal else NG.Muted)
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NG.Text)
            Text(subtitle, fontSize = 10.5.sp, color = NG.Muted)
        }
        if (selected) Icon(Icons.Filled.CheckCircle, null, tint = NG.Teal, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ThemeBox(label: String, symbol: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (selected) NG.Teal.copy(alpha = 0.14f) else NG.Surface)
            .border(1.dp, if (selected) NG.Teal.copy(alpha = 0.6f) else NG.Line2, shape)
            .clickable { onClick() }
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(symbol, fontSize = 22.sp, color = if (selected) NG.Teal else NG.Muted)
        Spacer(Modifier.height(5.dp))
        Text(label, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (selected) NG.Teal else NG.Muted)
    }
}
