package top.netgozar.app.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.BuildConfig
import top.netgozar.app.R
import top.netgozar.app.core.Prefs
import top.netgozar.app.core.Lang
import top.netgozar.app.core.AppState
import top.netgozar.app.vpn.XrayEngine

@Composable
fun AboutScreen(ui: AppState.Ui, onOpen: (Page) -> Unit = {}) {
    val ctx = LocalContext.current

    LaunchedEffect(Unit) {
        if (ui.update == null) AppState.checkUpdate()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        NgCard(title = tr("بروزرسانی", "Update"), icon = Icons.Filled.Download) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        tr("نسخهٔ نصب‌شده: v${BuildConfig.VERSION_NAME}", "Installed: v${BuildConfig.VERSION_NAME}"),
                        fontSize = 12.5.sp, color = NG.Text, fontWeight = FontWeight.Bold
                    )
                    val u = ui.update
                    Text(
                        when {
                            ui.checkingUpdate -> tr("در حال بررسی…", "Checking…")
                            u == null -> tr("بررسی نشده", "Not checked")
                            u.available -> tr("نسخهٔ تازه موجود است: ${u.version}", "New version available: ${u.version}")
                            else -> tr("بروز هستی", "You are up to date")
                        },
                        fontSize = 11.sp,
                        color = when {
                            ui.checkingUpdate -> NG.Muted
                            u?.available == true -> NG.Amber
                            u != null -> NG.Ok
                            else -> NG.Faint
                        }
                    )
                }
                MiniButton(tr("بررسی", "Check"), Icons.Filled.Refresh) { AppState.checkUpdate() }
            }

            val u = ui.update
            if (u != null && u.available) {
                Spacer(Modifier.height(10.dp))
                if (u.notes.isNotBlank()) {
                    Text(u.notes, fontSize = 11.5.sp, color = NG.Muted)
                    Spacer(Modifier.height(8.dp))
                }
                PrimaryButton(
                    tr("دریافت نسخهٔ تازه", "Get the new version"),
                    icon = Icons.Filled.Download,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val url = u.url.ifBlank { Prefs.siteUrl.ifBlank { "https://netgozar.top" } }
                    openUrl(ctx, url)
                }
            }
        }

        // ---- شناسهٔ دستگاه و اطلاعات فنی ----
        // ---- متن‌های حقوقی و امنیتی (قابل تنظیم از سایت) ----
        LegalCard(ui.siteInfo, onOpen)

        NgCard(title = tr("دستگاه و هسته", "Device and core")) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("شناسهٔ دستگاه (HWID)", "Device ID (HWID)"), fontSize = 12.sp, color = NG.Muted)
                    Text(
                        Prefs.machineId,
                        fontSize = 11.sp, color = NG.Text,
                        fontFamily = MonoFamily, maxLines = 1
                    )
                }
                MiniButton(tr("کپی", "Copy"), Icons.Filled.ContentCopy) {
                    AppState.copyText(ctx, Prefs.machineId, tr("شناسهٔ دستگاه کپی شد", "Device ID copied"))
                }
            }
            Spacer(Modifier.height(8.dp))
            HLine()
            Spacer(Modifier.height(8.dp))
            LabelValue(tr("نسخهٔ Xray", "Xray version"), XrayEngine.version().ifBlank { "—" })
            Spacer(Modifier.height(6.dp))
            LabelValue(tr("اندروید", "Android"), android.os.Build.VERSION.RELEASE ?: "—")
            Spacer(Modifier.height(6.dp))
            LabelValue(tr("مدل دستگاه", "Device model"), "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        }

        NgCard(title = tr("هستهٔ اتصال", "Connection core"), icon = Icons.Filled.CheckCircle) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("وضعیت", "Status"), fontSize = 12.5.sp, color = NG.Muted)
                Spacer(Modifier.weight(1f))
                NgTag(
                    if (ui.coreReady) tr("آماده", "READY") else tr("نصب نیست", "MISSING"),
                    if (ui.coreReady) NG.Ok else NG.Danger
                )
            }
            if (!ui.coreReady) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(NG.Amber.copy(alpha = 0.11f))
                        .border(1.dp, NG.Amber.copy(alpha = 0.34f), RoundedCornerShape(11.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = NG.Amber,
                        modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr("هستهٔ اتصال با این دستگاه سازگار نیست. این نسخه برای گوشی‌های اندرویدی است.",
                        "The core is not compatible with this device. This build is for Android phones."),
                        fontSize = 11.sp, color = NG.Amber)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(
                    text = tr("سایت", "Website"),
                    icon = Icons.Filled.Cloud,
                    modifier = Modifier.weight(1f)
                ) { openUrl(ctx, Prefs.siteUrl.ifBlank { "https://netgozar.top" }) }
                GhostButton(
                    text = tr("ربات بله", "Bale bot"),
                    icon = Icons.Filled.SmartToy,
                    modifier = Modifier.weight(1f)
                ) { openUrl(ctx, ui.siteInfo.botLink.ifBlank { "https://ble.ir/" }) }
            }
            if (ui.siteInfo.supportLink.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = tr("پشتیبانی", "Support"),
                    modifier = Modifier.fillMaxWidth()
                ) { openUrl(ctx, ui.siteInfo.supportLink) }
            }
        }

        NgCard(title = tr("درباره", "About")) {
            Text(
                tr("NetGozar — اینترنت آزاد، ساده و بهینه با ظاهری یکسان در ویندوز و اندروید.",
                    "NetGozar — free, simple and fast internet with the same look on Windows and Android."),
                fontSize = 12.sp, color = NG.Muted
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NgTag("Android", NG.Blue)
                NgTag("v" + BuildConfig.VERSION_NAME, NG.Teal)
                NgTag("Xray", NG.Violet)
            }
        }

        Spacer(Modifier.height(18.dp))
    }
}

private fun openUrl(ctx: android.content.Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) { }
}

/** متن‌های حقوقی: از سایت می‌آیند و اگر نبودند، متن پیش‌فرض آماده برای استورها */
internal object LegalTexts {
    const val PRIVACY_FA = """حریم خصوصی

NetGozar برای ارائهٔ سرویس فقط این اطلاعات را جمع می‌کند:
• شناسهٔ ناشناس دستگاه (HWID) برای قفل اشتراک روی دستگاه‌های شما
• حجم مصرفی آپلود و دانلود برای محاسبهٔ سهمیه
• نسخهٔ برنامه، مدل دستگاه و نسخهٔ اندروید برای پشتیبانی

ترافیک شما رمزنگاری می‌شود و محتوای آن ثبت یا بررسی نمی‌شود.
هیچ داده‌ای به شرکت ثالث فروخته یا به اشتراک گذاشته نمی‌شود.
برای حذف اطلاعات، در ربات پشتیبانی پیام بدهید."""

    const val PRIVACY_EN = """Privacy policy

NetGozar collects only what the service needs:
• An anonymous device ID (HWID) to bind your subscription to your devices
• Upload and download totals to calculate your quota
• App version, device model and Android version for support

Your traffic is encrypted and its content is never logged or inspected.
No data is sold or shared with third parties.
To delete your data, message us in the support bot."""

    const val TERMS_FA = """شرایط استفاده

• استفاده از سرویس فقط برای دسترسی شخصی و قانونی مجاز است.
• هر سریال برای تعداد محدودی دستگاه است؛ اشتراک‌گذاری عمومی مجاز نیست.
• بازفروش یا توزیع سرویس بدون اجازهٔ کتبی ممنوع است.
• در صورت استفادهٔ غیرمجاز، دسترسی بدون بازگشت وجه قطع می‌شود.
• سرویس «همان‌گونه که هست» ارائه می‌شود؛ برای قطعی‌های شبکهٔ اپراتور یا کشور تضمینی نیست."""

    const val TERMS_EN = """Terms of use

• The service is for personal, lawful access only.
• Each serial is limited to a set number of devices; public sharing is not allowed.
• Resale or redistribution without written permission is prohibited.
• Abuse leads to immediate termination without refund.
• The service is provided "as is"; outages caused by your carrier or country are not guaranteed against."""

    const val SECURITY_FA = """امنیت

• اتصال با پروتکل‌های VLESS، VMess، Trojan و Shadowsocks با TLS/Reality رمزنگاری می‌شود.
• کلیدهای هر دستگاه جدا ساخته می‌شود؛ رمز عبور شما روی سرور نگهداری نمی‌شود.
• سوکت‌های هسته از خود تونل محافظت می‌شوند تا نشتی (leak) رخ ندهد.
• قفل برنامه (پین، الگو و اثر انگشت) محلی است و هیچ‌جا ارسال نمی‌شود.
• گزارش‌های داخلی فقط روی همین گوشی ذخیره می‌شوند و با هیچ سروری به اشتراک گذاشته نمی‌شوند."""

    const val SECURITY_EN = """Security

• Traffic is encrypted with VLESS, VMess, Trojan or Shadowsocks over TLS/Reality.
• Keys are unique per device; your password is never stored on the server.
• Core sockets are protected against the tunnel to prevent leaks.
• The app lock (PIN, pattern, fingerprint) stays on your device and is never sent anywhere.
• In-app logs are stored only on this phone and are never shared."""

    const val ABOUT_FA = """دربارهٔ NetGozar

NetGozar یک برنامهٔ دسترسی امن برای کاربران ایرانی است. با سریال، لینک اشتراک یا QR سرور وصل می‌شوید و همهٔ ترافیک دستگاه از تونل رمزنگاری‌شده عبور می‌کند.
امکانات: مسیریابی هوشمند، مستقیم‌سازی سایت‌های ایرانی، سایت‌های تحریمی، DNS اختصاصی، حالت بازی، انتخاب برنامه‌ها، تست پینگ و سرعت."""

    const val ABOUT_EN = """About NetGozar

NetGozar is a secure access app built for users in Iran. Connect with a serial, a subscription link or a server QR and all device traffic goes through an encrypted tunnel.
Features: smart routing, direct routing for Iranian sites, blocked-site list, custom DNS, game mode, per-app tunneling, ping and speed tests."""
}

@Composable
private fun LegalCard(info: top.netgozar.app.core.Api.SiteInfo, onOpen: (Page) -> Unit) {
    val en = Lang.isEn()
    var open by remember { mutableStateOf("") }

    fun body(kind: String): String = when (kind) {
        "privacy" -> (if (en) info.privacyEn.ifBlank { LegalTexts.PRIVACY_EN } else info.privacyFa.ifBlank { LegalTexts.PRIVACY_FA })
        "terms" -> (if (en) info.termsEn.ifBlank { LegalTexts.TERMS_EN } else info.termsFa.ifBlank { LegalTexts.TERMS_FA })
        "security" -> (if (en) info.securityEn.ifBlank { LegalTexts.SECURITY_EN } else info.securityFa.ifBlank { LegalTexts.SECURITY_FA })
        else -> (if (en) info.aboutEn.ifBlank { LegalTexts.ABOUT_EN } else info.aboutFa.ifBlank { LegalTexts.ABOUT_FA })
    }

    NgCard(title = tr("اطلاعات حقوقی", "Legal information")) {
        Text(
            tr("این متن‌ها از پنل مدیریت سایت قابل ویرایش‌اند.",
                "These texts can be edited from the site admin panel."),
            fontSize = 10.5.sp, color = NG.Faint
        )
        Spacer(Modifier.height(6.dp))
        listOf(
            "about" to tr("دربارهٔ ما", "About us"),
            "privacy" to tr("حریم خصوصی", "Privacy policy"),
            "terms" to tr("شرایط استفاده", "Terms of use"),
            "security" to tr("امنیت", "Security")
        ).forEach { (kind, label) ->
            val isOpen = open == kind
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { open = if (isOpen) "" else kind },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, fontSize = 12.5.sp, color = NG.Text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(if (isOpen) "−" else "+", fontSize = 16.sp, color = NG.Teal)
            }
            if (isOpen) {
                Text(body(kind), fontSize = 11.5.sp, color = NG.Muted, modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        if (info.contact.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            HLine()
            Spacer(Modifier.height(6.dp))
            LabelValue(tr("پشتیبانی", "Support"), info.contact)
        }
        Spacer(Modifier.height(8.dp))
        GhostButton(
            text = tr("نمایش صفحهٔ کامل", "Open full page"),
            modifier = Modifier.fillMaxWidth()
        ) { onOpen(Page.LEGAL) }
    }
}
