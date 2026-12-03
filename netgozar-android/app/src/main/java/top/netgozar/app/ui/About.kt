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

    // نسخهٔ هسته یک فراخوانی بومی است و باید بیرون از ترکیب‌بندی اجرا شود؛
    // صدا زدنش در بدنهٔ صفحه، رشتهٔ اصلی را قفل می‌کرد.
    var xrayVer by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        xrayVer = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try { XrayEngine.version() } catch (_: Throwable) { "" }
        }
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
                    HtmlText(u.notes, fontSize = 11.5.sp, lineHeight = 19.sp, color = NG.Muted)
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
            LabelValue(tr("نسخهٔ Xray", "Xray version"), xrayVer.ifBlank { "—" })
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

        // ---- دربارهٔ ما: متن از پنل سایت، با پشتیبانی از تگ‌های ساده ----
        val en = Lang.isEn()
        val aboutText = (if (en) ui.siteInfo.aboutEn.ifBlank { ui.siteInfo.aboutFa }
                         else ui.siteInfo.aboutFa.ifBlank { ui.siteInfo.aboutEn })
            .ifBlank { LegalTexts.ABOUT_FA }
        NgCard(title = tr("دربارهٔ ما", "About us")) {
            HtmlText(aboutText, fontSize = 12.sp, lineHeight = 20.sp, color = NG.Muted)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NgTag("Android", NG.Blue)
                NgTag("v" + BuildConfig.VERSION_NAME, NG.Teal)
                NgTag("Xray", NG.Violet)
            }
            if (ui.siteInfo.contact.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                HLine()
                Spacer(Modifier.height(8.dp))
                LabelValue(tr("ارتباط با ما", "Contact"), ui.siteInfo.contact)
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
    const val PRIVACY_FA = """حریم خصوصی NetGozar
آخرین بروزرسانی: آذر ۱۴۰۴

NetGozar برای ارائهٔ سرویس فقط داده‌هایی را جمع می‌کند که در همین متن آمده است. هیچ داده‌ای فروخته نمی‌شود و محتوای ترافیک شما ثبت یا بررسی نمی‌شود.

۱) چه اطلاعاتی جمع می‌کنیم
• شناسهٔ ناشناس دستگاه (HWID): رشتهٔ هش‌شده از شناسهٔ نصب و مشخصات فنی دستگاه. فقط برای قفل اشتراک روی دستگاه‌های شما و جلوگیری از استفادهٔ هم‌زمان بیش از حد مجاز.
• شناسهٔ نصب: یک شناسهٔ تصادفی برای شناخت نصب در پنل، ارسال اعلان و پشتیبانی.
• شمارهٔ موبایل: فقط اگر خودتان آن را در خرید، بازیابی سریال یا تیکت وارد کنید.
• سریال اشتراک و وضعیت آن: فعال یا منقضی، تاریخ انقضا و حجم باقی‌مانده.
• حجم مصرفی آپلود و دانلود: فقط برای محاسبهٔ سهمیه. این عدد فقط وقتی ثبت می‌شود که از سرورهای اشتراک استفاده می‌کنید؛ سرورهایی که خودتان اضافه کرده‌اید حجم اشتراک را کم نمی‌کنند.
• مشخصات فنی برای پشتیبانی: نسخهٔ برنامه، مدل دستگاه، نسخهٔ اندروید، معماری پردازنده، زبان، منطقهٔ زمانی و اندازهٔ صفحه.
• تنظیمات اختیاری: وضعیت اتصال، کیل سوئیچ، حالت بازی و تعداد دفعات اجرای برنامه.
• پیام‌های پشتیبانی و گزارش خطا: متن پیام شما و در گزارش خطا، نسخهٔ برنامه و آخرین لاگ فنی برنامه. این‌ها فقط وقتی ارسال می‌شوند که خودتان دکمهٔ ارسال را بزنید.
• عکس رسید پرداخت: فقط اگر خرید انجام دهید و رسید بفرستید.

۲) چه چیزی جمع نمی‌کنیم
• محتوای ترافیک شما (سایت‌ها، پیام‌ها، فایل‌ها، ویدیوها) نه ذخیره می‌شود، نه خوانده می‌شود و نه به کسی نشان داده می‌شود.
• تاریخچهٔ مرور، مخاطبین، پیامک، عکس‌ها و فایل‌های گوشی خوانده نمی‌شود.
• پین، الگو، اثر انگشت و رمز عبور شما هیچ‌گاه به سرور فرستاده نمی‌شود.
• فهرست برنامه‌های نصب‌شده فقط روی همان گوشی و فقط برای انتخاب برنامه‌هایی که باید از تونل عبور کنند استفاده می‌شود و به سرور ارسال نمی‌شود.
• موقعیت مکانی (GPS) و میکروفون استفاده نمی‌شود.

۳) چرا این داده‌ها را جمع می‌کنیم
• ارائه و نگهداری سرویس و برقراری اتصال
• احراز هویت اشتراک و محاسبهٔ دقیق حجم
• پشتیبانی و پاسخ به تیکت‌ها
• جلوگیری از سوءاستفاده، اشتراک‌گذاری غیرمجاز و تقلب
• اطلاع‌رسانی دربارهٔ اعلان‌ها و نسخه‌های جدید

۴) اشتراک‌گذاری داده
• داده‌های شما فروخته، اجاره یا برای تبلیغات به شرکت دیگری داده نمی‌شود.
• فقط در حد لازم با ارائه‌دهندهٔ سرور یا پنل، برای ساخت و مدیریت اشتراک شما.
• در صورت الزام قانونی، فقط با مرجع صلاحیت‌دار و در حد همان الزام.

۵) نگهداری و حذف
• داده‌های اشتراک تا زمانی که اشتراک فعال است و حداکثر تا ۱۲ ماه پس از پایان آن نگه داشته می‌شود.
• عکس رسید پس از بررسی سفارش و حداکثر تا ۹۰ روز نگه داشته می‌شود.
• می‌توانید از پشتیبانی حذف داده‌هایتان را بخواهید. حذف حداکثر تا ۳۰ روز انجام می‌شود، مگر داده‌ای که قانون نگهداری آن را الزام کرده باشد.

۶) امنیت داده
• ارتباط برنامه با سرورها با HTTPS/TLS رمزنگاری می‌شود.
• شناسهٔ دستگاه به‌صورت هش ذخیره می‌شود، نه متن خام.
• دسترسی به داده‌ها محدود به مدیر سرویس است و با رمز و نشست امن انجام می‌شود.

۷) کودکان
• این سرویس برای افراد زیر ۱۳ سال طراحی نشده و اطلاعات آن‌ها را آگاهانه جمع نمی‌کنیم. اگر متوجه شویم چنین داده‌ای ثبت شده، آن را حذف می‌کنیم.

۸) حقوق شما
• اطلاع از داده‌هایی که نگه می‌داریم، اصلاح دادهٔ نادرست، حذف داده و مخالفت با پردازش، تا حدی که با ارائهٔ سرویس سازگار باشد.
• برای هر کدام از این موارد از بخش «پشتیبانی» برنامه یا ربات بله پیام بدهید.

۹) تغییرات این سیاست
• نسخهٔ جدید در همین صفحه و داخل برنامه منتشر می‌شود. ادامهٔ استفاده از برنامه یعنی پذیرش نسخهٔ جدید.

۱۰) تماس
• ربات بله پشتیبانی یا بخش «پشتیبانی» داخل برنامه."""

    const val PRIVACY_EN = """NetGozar Privacy Policy
Last updated: December 2026

NetGozar collects only the data described here. We never sell your data, and the content of your traffic is never logged or inspected.

1) What we collect
• Anonymous device ID (HWID): a hashed string built from the install ID and device details. Used only to bind your subscription to your devices and to prevent simultaneous use beyond your limit.
• Install ID: a random identifier used to recognise this installation for the panel, notifications and support.
• Mobile number: only if you enter it yourself when buying, recovering a serial, or opening a ticket.
• Subscription serial and its status: active or expired, expiry date and remaining traffic.
• Upload and download totals: used only to calculate your quota. This is recorded only while you use subscription servers; servers you added yourself do not use your subscription quota.
• Technical details for support: app version, device model, Android version, CPU architecture, language, time zone and screen size.
• Optional settings: connection state, kill switch, game mode and launch count.
• Support messages and error reports: your message text and, for error reports, the app version and recent technical logs. These are sent only when you press the send button yourself.
• Payment receipt photo: only if you make a purchase and upload a receipt.

2) What we never collect
• The content of your traffic (websites, messages, files, videos) is never stored, read or shown to anyone.
• Browsing history, contacts, SMS, photos and files on your phone are not accessed.
• Your PIN, pattern, fingerprint and password are never sent to any server.
• The list of installed apps is used only on your phone, only to choose which apps should use the tunnel, and is never uploaded.
• Location (GPS) and microphone are not used.

3) Why we collect it
• To provide and maintain the service and keep the connection running
• To authenticate your subscription and calculate traffic accurately
• To provide support and answer tickets
• To prevent abuse, unauthorised sharing and fraud
• To inform you about notices and new versions

4) Data sharing
• Your data is never sold, rented or shared with advertisers.
• Only as much as needed with the server or panel provider that creates and manages your subscription.
• If legally required, only with the competent authority and only to the extent required.

5) Retention and deletion
• Subscription data is kept while the subscription is active and for up to 12 months after it ends.
• Receipt photos are kept after the order is reviewed for up to 90 days.
• You can ask support to delete your data. Deletion is completed within 30 days, except for data we are legally required to keep.

6) Data security
• All communication between the app and our servers is encrypted with HTTPS/TLS.
• The device ID is stored as a hash, not as raw text.
• Access to data is limited to the service administrator and protected by a password and a secure session.

7) Children
• This service is not intended for children under 13 and we do not knowingly collect their data. If we learn that such data was stored, we delete it.

8) Your rights
• To know what data we hold, to correct inaccurate data, to delete data, and to object to processing, as far as this is compatible with providing the service.
• For any of these, message us from the in-app Support section or the Bale bot.

9) Changes to this policy
• A new version is published on this page and inside the app. Continuing to use the app means you accept the new version.

10) Contact
• The Bale support bot or the Support section inside the app."""

    const val TERMS_FA = """شرایط استفاده از NetGozar
آخرین بروزرسانی: آذر ۱۴۰۴

با نصب یا استفاده از برنامه، این شرایط را می‌پذیرید. اگر با آن موافق نیستید، برنامه را نصب یا استفاده نکنید.

۱) توضیح سرویس
NetGozar یک نرم‌افزار دسترسی امن است که ترافیک دستگاه شما را از یک تونل رمزنگاری‌شده عبور می‌دهد. سرویس با سریال، لینک اشتراک یا کد QR سرور فعال می‌شود.

۲) حساب و سریال
• هر سریال فقط برای تعداد محدودی دستگاه است (پیش‌فرض ۳ دستگاه). سقف هر سریال در پنل قابل تغییر است.
• مسئولیت نگهداری و محرمانه بودن سریال با شماست.
• اگر دستگاهتان عوض شد، در ربات بله دستور /reset را بزنید تا جایگاه دستگاه آزاد شود.
• اگر سریال را فراموش کردید، با شمارهٔ موبایل یا ایمیلی که خرید کرده‌اید می‌توانید آن را در برنامه بازیابی کنید.

۳) خرید، پرداخت و فعال‌سازی
• پرداخت به‌صورت کارت‌به‌کارت انجام می‌شود و عکس رسید باید از داخل برنامه ارسال شود.
• سفارش پس از بررسی و تأیید مدیر فعال می‌شود. تا پیش از تأیید، هیچ حجمی فعال نمی‌شود.
• قیمت‌ها به تومان و در صفحهٔ خرید برنامه نمایش داده می‌شوند و ممکن است تغییر کنند. قیمت لحظهٔ ثبت سفارش ملاک است.
• شمارهٔ موبایلی که وارد می‌کنید باید واقعی و در اختیار خودتان باشد؛ برای بازیابی و پشتیبانی از همان استفاده می‌شود.

۴) بازگشت وجه
• خرید پس از فعال‌سازی قابل بازگشت نیست.
• اگر سرویس به دلیل نقص فنی از سمت ما کار نکند و مشکل در مدت معقول حل نشود، می‌توانید درخواست بازگشت وجه بدهید.
• حجم مصرف‌شده در هیچ حالتی قابل بازگشت نیست.

۵) استفادهٔ مجاز و موارد ممنوع
استفاده فقط برای دسترسی شخصی و قانونی مجاز است. موارد زیر ممنوع است و باعث قطع دسترسی بدون بازگشت وجه می‌شود:
• فروش مجدد، توزیع یا اشتراک‌گذاری عمومی سریال و لینک اشتراک
• استفادهٔ تجاری بدون اجازهٔ کتبی
• حمله، اسکن پورت، ارسال هرزنامه، توزیع بدافزار یا هر فعالیت مخرب
• نقض حقوق اشخاص ثالث، نقض حق نشر یا محتوای غیرقانونی
• تلاش برای دور زدن محدودیت حجم، دستگاه یا سرعت

۶) محدودیت‌های سرویس
• سرعت، حجم و تعداد دستگاه طبق پلنی است که خریده‌اید.
• برای حفظ پایداری سرویس، ممکن است سرورها تغییر کنند یا موقتاً محدود شوند.
• سرعت واقعی به شبکهٔ اپراتور، فاصلهٔ جغرافیایی و شرایط کشور بستگی دارد و عدد ثابتی تضمین نمی‌شود.

۷) در دسترس بودن سرویس
• سرویس «همان‌گونه که هست» ارائه می‌شود.
• قطعی شبکهٔ اپراتور، محدودیت‌های کشور، قطعی برق یا خرابی سرور ممکن است پیش بیاید. تلاش می‌کنیم مشکل را در سریع‌ترین زمان حل کنیم، اما در دسترس بودن ۱۰۰٪ تضمین نمی‌شود.

۸) تعلیق و پایان سرویس
• در صورت تخلف از این شرایط، دسترسی شما بدون بازگشت وجه قطع می‌شود.
• می‌توانید در هر زمان استفاده را متوقف کنید؛ توقف استفاده به معنی بازگشت وجه نیست.

۹) مالکیت فکری
• نرم‌افزار، نام و نشان NetGozar متعلق به ارائه‌دهندهٔ سرویس است. استفاده از آن فقط در چارچوب همین شرایط مجاز است.

۱۰) محدودیت مسئولیت
• مسئولیت ما در هر حالت حداکثر تا مبلغی است که برای دورهٔ جاری پرداخت کرده‌اید.
• مسئولیت استفادهٔ غیرقانونی یا نقض این شرایط با خود شماست.

۱۱) تغییر شرایط
• این شرایط ممکن است بروزرسانی شود. نسخهٔ جدید در همین صفحه و داخل برنامه منتشر می‌شود و ادامهٔ استفاده یعنی پذیرش آن.

۱۲) تماس
• برای هر پرسش دربارهٔ این شرایط، از بخش «پشتیبانی» برنامه یا ربات بله پیام بدهید."""

    const val TERMS_EN = """NetGozar Terms of Use
Last updated: December 2026

By installing or using the app you accept these terms. If you do not agree, please do not install or use the app.

1) The service
NetGozar is a secure access app that routes your device traffic through an encrypted tunnel. It is activated with a serial, a subscription link or a server QR code.

2) Account and serial
• Each serial is valid for a limited number of devices (3 by default). The limit can be changed by the service administrator.
• You are responsible for keeping your serial confidential.
• If you change devices, send /reset to the Bale bot to free a device slot.
• If you forget your serial, you can recover it in the app using the mobile number or email you purchased with.

3) Purchase, payment and activation
• Payment is by card-to-card transfer and the receipt photo must be sent from inside the app.
• An order is activated after the administrator reviews and approves it. Nothing is activated before approval.
• Prices are shown in Toman on the in-app purchase page and may change. The price at the moment of ordering applies.
• The mobile number you enter must be real and belong to you; it is used for recovery and support.

4) Refunds
• Purchases are non-refundable once activated.
• If the service does not work because of a technical fault on our side and the problem is not resolved within a reasonable time, you may request a refund.
• Traffic already consumed is never refundable.

5) Acceptable use and prohibited conduct
The service is for personal and lawful access only. The following are prohibited and lead to termination without refund:
• Reselling, redistributing or publicly sharing the serial or subscription link
• Commercial use without written permission
• Attacks, port scanning, spam, malware distribution or any destructive activity
• Infringing third-party rights, copyright infringement or illegal content
• Attempting to bypass traffic, device or speed limits

6) Service limits
• Speed, traffic and device count follow the plan you purchased.
• Servers may change or be temporarily limited to keep the service stable.
• Actual speed depends on your carrier network, distance and country conditions; no fixed number is guaranteed.

7) Availability
• The service is provided "as is".
• Carrier outages, country-level restrictions, power cuts or server failures may happen. We try to resolve them as quickly as possible, but 100% availability is not guaranteed.

8) Suspension and termination
• If you violate these terms, your access is terminated without refund.
• You may stop using the service at any time; stopping does not entitle you to a refund.

9) Intellectual property
• The NetGozar software, name and logo belong to the service provider. Use is permitted only within these terms.

10) Limitation of liability
• Our liability is in any case limited to the amount you paid for the current period.
• You are responsible for any unlawful use or breach of these terms.

11) Changes
• These terms may be updated. The new version is published on this page and inside the app, and continued use means acceptance.

12) Contact
• For any question about these terms, message us from the in-app Support section or the Bale bot."""

    const val SECURITY_FA = """امنیت NetGozar

۱) رمزنگاری اتصال
• اتصال با پروتکل‌های VLESS، VMess، Trojan و Shadowsocks و با لایهٔ امن TLS یا Reality برقرار می‌شود.
• ارتباط برنامه با سرورهای سایت با HTTPS انجام می‌شود.

۲) کلیدها و هویت
• برای هر دستگاه کلید و شناسهٔ جداگانه ساخته می‌شود.
• رمز عبور یا کلید خصوصی شما روی سرور به‌صورت قابل خواندن نگه داشته نمی‌شود.

۳) جلوگیری از نشتی
• سوکت‌های هستهٔ اتصال از خود تونل محافظت می‌شوند تا ترافیک برنامه به بیرون تونل نشت نکند.
• کیل سوئیچ اختیاری است: اگر اتصال قطع شود، می‌توانید عبور ترافیک را متوقف کنید تا بدون محافظت به اینترنت نروید.
• در حالت هوشمند، سایت‌های ایرانی مستقیم و بقیه از تونل عبور می‌کنند؛ می‌توانید همه را از تونل بفرستید.

۴) قفل برنامه
• پین چهاررقمی یا الگوی ۹نقطه‌ای، و اثر انگشت به‌عنوان روش سریع باز کردن؛ اثر انگشت بعد از تنظیم پین یا الگو فعال می‌شود.
• پین و الگو با الگوریتم PBKDF2 و نمک تصادفی ذخیره می‌شوند؛ متن خام رمز هیچ‌جا نگه داشته نمی‌شود.
• بعد از چند تلاش اشتباه، ورود برای مدتی قفل می‌شود تا حدس زدن رمز ممکن نباشد.
• با رفتن برنامه به پس‌زمینه دوباره قفل می‌شود و از عکس‌برداری از صفحه جلوگیری می‌شود.
• اثر انگشت توسط سیستم اندروید بررسی می‌شود و تصویر آن در اختیار برنامه قرار نمی‌گیرد.

۵) دسترسی‌ها
• مجوز VPN فقط برای عبور ترافیک دستگاه استفاده می‌شود.
• دوربین فقط برای اسکن کد QR سرور یا لینک اشتراک استفاده می‌شود و عکسی ذخیره یا ارسال نمی‌کند.
• فهرست برنامه‌ها فقط روی گوشی و فقط برای انتخاب برنامه‌های تونل استفاده می‌شود.
• برنامه به مخاطبین، پیامک، موقعیت مکانی و میکروفون دسترسی ندارد.

۶) لاگ‌ها و گزارش خطا
• گزارش‌های داخلی برنامه فقط روی همان گوشی ذخیره می‌شوند.
• گزارش خطا فقط با فشردن دکمهٔ شما و شامل نسخهٔ برنامه و آخرین لاگ‌های فنی ارسال می‌شود؛ محتوای ترافیک در آن نیست.

۷) بروزرسانی
• نسخهٔ جدید را فقط از منبع رسمی (سایت NetGozar یا فروشگاه‌های معتبر) دریافت کنید.
• برنامه لینک بروزرسانی را از سرور رسمی می‌خواند.

۸) گزارش آسیب‌پذیری
• اگر مشکل امنیتی پیدا کردید، از بخش پشتیبانی به ما اطلاع دهید و پیش از رفع آن، از آن سوءاستفاده نکنید."""

    const val SECURITY_EN = """NetGozar Security

1) Encryption
• Connections use VLESS, VMess, Trojan or Shadowsocks with TLS or Reality.
• Communication between the app and our website servers uses HTTPS.

2) Keys and identity
• Each device gets its own key and identifier.
• Your password or private key is never stored on the server in readable form.

3) Leak prevention
• Core sockets are protected against the tunnel so app traffic cannot leak outside it.
• An optional kill switch stops traffic if the connection drops, so you do not go online unprotected.
• In smart mode, Iranian sites go direct and everything else uses the tunnel; you can also send everything through the tunnel.

4) App lock
• A 4-digit PIN or 9-dot pattern, with fingerprint as the quick way in; fingerprint turns on after a PIN or pattern is set.
• PIN and pattern are stored with PBKDF2 and a random salt; the raw secret is never stored.
• After several wrong attempts, unlocking is blocked for a while so the code cannot be guessed.
• The app re-locks when it goes to the background and blocks screenshots.
• Fingerprint is verified by Android itself; the app never receives your fingerprint image.

5) Permissions
• The VPN permission is used only to route device traffic.
• The camera is used only to scan a server QR code or subscription link and never stores or uploads a photo.
• The installed-apps list is used only on your phone, only to choose which apps use the tunnel.
• The app has no access to contacts, SMS, location or microphone.

6) Logs and error reports
• In-app logs are stored only on this phone.
• An error report is sent only when you press the button, and contains the app version and recent technical logs; it never contains traffic content.

7) Updates
• Get new versions only from the official source (the NetGozar website or trusted stores).
• The app reads the update link from the official server.

8) Reporting vulnerabilities
• If you find a security issue, tell us through the Support section and do not exploit it before it is fixed."""

    const val ABOUT_FA = """دربارهٔ NetGozar

NetGozar یک برنامهٔ دسترسی امن برای کاربران ایرانی است. با یک سریال، لینک اشتراک یا کد QR سرور وصل می‌شوید و همهٔ ترافیک دستگاه از یک تونل رمزنگاری‌شده عبور می‌کند.

چه چیزی به شما می‌دهد
• اتصال سریع با VLESS، VMess، Trojan و Shadowsocks
• هدیهٔ ۱ گیگابایتی برای هر نصب تازه، بدون نیاز به خرید
• مسیریابی هوشمند: سایت‌های ایرانی مستقیم، بقیه از تونل
• «سایت‌های من»: هر سایتی که باز نمی‌شود را اضافه کنید تا از تونل عبور کند
• فهرست سایت‌های تحریمی با تست باز یا بسته بودن
• DNS اختصاصی با انتخاب بهترین سرور به‌صورت خودکار
• حالت بازی برای پینگ پایین‌تر
• انتخاب برنامه‌ها: فقط برنامه‌های دلخواه از تونل عبور کنند
• تست پینگ، جیتر و پکت‌لاس سرورها و DNS
• تست سرعت و کارت پایداری اینترنت
• شبکه‌سنج، بررسی دامنه و دانلود امن
• قفل برنامه با پین، الگو و اثر انگشت
• خرید و تمدید از داخل برنامه، بازیابی سریال با شمارهٔ موبایل یا ایمیل
• پشتیبانی و تیکت از داخل برنامه

چرا NetGozar
• بدون تبلیغ و بدون فروش داده
• محتوای ترافیک شما ثبت نمی‌شود
• پشتیبانی فارسی، از طریق برنامه و ربات بله
• بروزرسانی نسخه از داخل برنامه

پشتیبانی
• بخش «پشتیبانی» در برنامه یا ربات بله. برای پاسخ سریع‌تر، سریال و نسخهٔ برنامه را بنویسید."""

    const val ABOUT_EN = """About NetGozar

NetGozar is a secure access app built for users in Iran. Connect with a serial, a subscription link or a server QR code and all device traffic goes through an encrypted tunnel.

What you get
• Fast connections with VLESS, VMess, Trojan and Shadowsocks
• A 1 GB gift for every fresh install, no purchase needed
• Smart routing: Iranian sites direct, everything else through the tunnel
• "My sites": add any site that does not open so it goes through the tunnel
• A blocked-sites list with open/blocked checks
• Custom DNS with automatic selection of the fastest server
• Game mode for lower ping
• Per-app tunnelling: only the apps you choose use the tunnel
• Ping, jitter and packet-loss tests for servers and DNS
• Speed test and a connection-stability score
• Network check, domain check and safe download
• App lock with PIN, pattern and fingerprint
• In-app purchase and renewal, serial recovery by mobile number or email
• In-app support and tickets

Why NetGozar
• No ads and no selling of your data
• The content of your traffic is never logged
• Persian support through the app and the Bale bot
• Version updates from inside the app

Support
• The Support section in the app or the Bale bot. Include your serial and app version for a faster answer."""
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
                HtmlText(
                    html = body(kind),
                    fontSize = 11.5.sp, lineHeight = 19.sp, color = NG.Muted,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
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
