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
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.netgozar.app.core.Api
import top.netgozar.app.core.AppState
import top.netgozar.app.core.IpInfo
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Prefs
import top.netgozar.app.core.Support

private fun openBrowser(url: String) {
    val ctx = AppState.context() ?: return
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {}
}

/* ==================== بررسی دامنه ==================== */

@Composable
fun DomainScreen(ui: AppState.Ui, onToggleVpn: () -> Unit = {}) {
    val en = Lang.isEn()
    val vpn by top.netgozar.app.vpn.VpnState.flow.collectAsState()
    var input by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<Boolean?>(null) }
    var domain by remember { mutableStateOf("") }
    var added by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun check() {
        val d = top.netgozar.app.core.SiteRules.normalize(input)
        if (d == null) {
            AppState.toast(tr("آدرس معتبر بزن", "Enter a valid address"))
            return
        }
        domain = d
        added = false
        running = true
        open = null
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                try { IpInfo.reachable(d, 8000) } catch (_: Exception) { false }
            }
            open = r
            running = false
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))
        NgCard(title = tr("بررسی دامنه", "Domain check"), icon = Icons.Filled.Public) {
            Text(
                tr("نام سایت را بزن تا ببینیم از مسیر فعلی باز می‌شود یا نه. برای بهترین نتیجه، اول تحریم‌شکن را روشن کن.",
                    "Enter a site to see whether it opens on the current route. For the best result, turn the tunnel on first."),
                fontSize = 11.5.sp, color = NG.Muted
            )
            Spacer(Modifier.height(10.dp))
            NgTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = tr("مثلاً openai.com", "e.g. openai.com"),
                mono = true
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                text = if (running) tr("در حال بررسی…", "Checking…") else tr("بررسی", "Check"),
                modifier = Modifier.fillMaxWidth(),
                enabled = !running
            ) { check() }
            if (!vpn.running) {
                Spacer(Modifier.height(7.dp))
                Text(
                    tr("تحریم‌شکن خاموش است؛ نتیجهٔ «بسته» ممکن است به‌خاطر همین باشد.",
                        "The tunnel is off; a blocked result may be because of that."),
                    fontSize = 10.sp, color = NG.Amber
                )
            }
        }

        if (domain.isNotBlank() && !running) {
            NgCard(title = domain, icon = Icons.Filled.CheckCircle) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (vpn.running) tr("از داخل تونل", "Through the tunnel")
                        else tr("اتصال مستقیم", "Direct"),
                        fontSize = 12.5.sp, color = NG.Text, modifier = Modifier.weight(1f)
                    )
                    when (open) {
                        null -> Text("—", fontSize = 12.sp, color = NG.Faint)
                        true -> Text(tr("باز", "open"), fontSize = 12.sp, color = NG.Ok, fontWeight = FontWeight.Bold)
                        false -> Text(tr("بسته", "blocked"), fontSize = 12.sp, color = NG.Danger, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        open == true && vpn.running -> tr("این سایت از تونل باز می‌شود.", "This site opens through the tunnel.")
                        open == true -> tr("این سایت مستقیم باز می‌شود؛ تحریم نیست.", "This site opens directly; it is not blocked.")
                        open == false && !vpn.running -> tr("مستقیم بسته است. اول تحریم‌شکن را روشن کن و دوباره بررسی کن.", "Blocked directly. Turn the tunnel on and check again.")
                        else -> tr("حتی از تونل هم باز نشد؛ سرور یا مسیر را عوض کن.", "It did not open even through the tunnel; try another server.")
                    },
                    fontSize = 11.5.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!vpn.running) {
                        PrimaryButton(
                            text = tr("روشن کردن تحریم‌شکن", "Turn tunnel on"),
                            modifier = Modifier.weight(1f)
                        ) { onToggleVpn() }
                    } else if (!added) {
                        PrimaryButton(
                            text = tr("از تونل عبور کند", "Always via tunnel"),
                            modifier = Modifier.weight(1f)
                        ) {
                            AppState.addSite(domain)
                            added = true
                            AppState.toast(tr("اضافه شد — دوباره وصل شو", "Added — reconnect to apply"))
                        }
                    }
                    GhostButton(
                        text = tr("باز کردن", "Open"),
                        icon = Icons.Filled.OpenInNew,
                        modifier = Modifier.weight(1f)
                    ) { openBrowser("https://$domain/") }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

/* ==================== دانلود از سایت تحریمی ==================== */

@Composable
fun DownloadScreen(ui: AppState.Ui, onToggleVpn: () -> Unit = {}) {
    val ctx = LocalContext.current
    val vpn by top.netgozar.app.vpn.VpnState.flow.collectAsState()
    var link by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))
        NgCard(title = tr("دانلود از سایت تحریمی", "Download from a blocked site"), icon = Icons.Filled.Download) {
            Text(
                tr("لینک دانلود (یا هر آدرسی که باز نمی‌شود) را بگذار. اول تحریم‌شکن را روشن کن تا لینک از مسیر امن باز شود و دانلود ادامه پیدا کند.",
                    "Paste a download link (or any address that doesn't open). Turn the tunnel on first so the link opens through the safe route and the download continues."),
                fontSize = 11.5.sp, color = NG.Muted
            )
            Spacer(Modifier.height(10.dp))
            NgTextField(
                value = link,
                onValueChange = { link = it },
                placeholder = "https://example.com/file.zip",
                singleLine = false, minLines = 2, mono = true, fontSize = 11.5.sp
            )
            Spacer(Modifier.height(10.dp))

            // مرحله ۱: تحریم‌شکن روشن باشد
            if (!vpn.running) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(NG.Amber.copy(alpha = 0.10f))
                        .border(1.dp, NG.Amber.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Error, null, tint = NG.Amber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        tr("اول تحریم‌شکن را روشن کن، بعد لینک را باز کن.",
                            "Turn the tunnel on first, then open the link."),
                        fontSize = 11.sp, color = NG.Amber, modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    text = tr("روشن کردن تحریم‌شکن", "Turn tunnel on"),
                    modifier = Modifier.fillMaxWidth()
                ) { onToggleVpn() }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        text = tr("باز کردن لینک", "Open link"),
                        icon = Icons.Filled.OpenInNew,
                        modifier = Modifier.weight(1f),
                        enabled = link.isNotBlank()
                    ) {
                        val target = link.trim()
                        val url = if (target.startsWith("http")) target else "https://$target"
                        openBrowser(url)
                    }
                    GhostButton(
                        text = tr("کپی لینک", "Copy link"),
                        icon = Icons.Filled.ContentCopy,
                        modifier = Modifier.weight(1f),
                        enabled = link.isNotBlank()
                    ) {
                        if (link.isNotBlank()) {
                            AppState.copyText(ctx, link.trim(), tr("کپی شد", "Copied"))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("اگر لینک بزرگ است، آن را در برنامهٔ دانلود مدیریت‌کننده باز کن تا ادامه پیدا کند.",
                        "For large files, open the link in your download manager so it can continue."),
                    fontSize = 10.sp, color = NG.Faint
                )
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

/* ==================== پشتیبانی ==================== */

@Composable
fun SupportScreen(ui: AppState.Ui) {
    val ctx = LocalContext.current
    val en = Lang.isEn()
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var openReply by remember { mutableStateOf(0) }
    var replyText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { AppState.loadTickets() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        NgCard(title = tr("پشتیبانی", "Support"), icon = Icons.Filled.SupportAgent) {
            Text(
                tr("برای گفتگوی سریع، ربات تلگرام یا بله را باز کن. تیکت داخل برنامه هم همین‌جا ثبت می‌شود و پاسخش در همین صفحه می‌آید.",
                    "For a quick chat open the Telegram or Bale bot. A ticket sent here is answered on this page too."),
                fontSize = 11.5.sp, color = NG.Muted
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                text = tr("پشتیبانی در تلگرام", "Support on Telegram"),
                icon = Icons.Filled.Send,
                modifier = Modifier.fillMaxWidth()
            ) { openBrowser(Support.telegram(ui.siteInfo)) }
            Spacer(Modifier.height(8.dp))
            GhostButton(
                text = tr("پشتیبانی در بله", "Support on Bale"),
                icon = Icons.Filled.SupportAgent,
                modifier = Modifier.fillMaxWidth()
            ) { openBrowser(Support.bale(ui.siteInfo)) }
            Spacer(Modifier.height(6.dp))
            Text(
                tr("ربات تلگرام: @${Support.TELEGRAM_USER}", "Telegram bot: @${Support.TELEGRAM_USER}"),
                fontSize = 10.sp, color = NG.Faint
            )
            Spacer(Modifier.height(12.dp))
            NgTextField(
                value = subject,
                onValueChange = { subject = it },
                placeholder = tr("موضوع (اختیاری)", "Subject (optional)")
            )
            Spacer(Modifier.height(8.dp))
            NgTextField(
                value = message,
                onValueChange = { message = it },
                placeholder = tr("مشکل یا سؤالت را بنویس…", "Describe your issue or question…"),
                singleLine = false, minLines = 4
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                text = if (ui.ticketBusy) tr("در حال ارسال…", "Sending…") else tr("ارسال تیکت", "Send ticket"),
                icon = Icons.Filled.Send,
                modifier = Modifier.fillMaxWidth(),
                enabled = !ui.ticketBusy
            ) {
                AppState.sendTicket(subject, message)
                subject = ""
                message = ""
            }
        }

        NgCard(title = tr("تیکت‌های من", "My tickets")) {
            if (ui.ticketsLoading && ui.tickets.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = NG.Teal, strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr("در حال دریافت…", "Loading…"), fontSize = 12.sp, color = NG.Muted)
                }
            } else if (ui.tickets.isEmpty()) {
                Text(tr("هنوز تیکتی نفرستادی.", "No tickets yet."), fontSize = 12.sp, color = NG.Faint)
            } else {
                ui.tickets.forEach { t ->
                    val shape = RoundedCornerShape(13.dp)
                    Column(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(shape)
                            .background(NG.Void.copy(alpha = 0.45f))
                            .border(1.dp, NG.Line, shape).padding(11.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("#${t.id}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NG.Text)
                            Spacer(Modifier.width(6.dp))
                            NgTag(
                                if (t.kind == "error") tr("خطا", "error") else tr("تیکت", "ticket"),
                                if (t.kind == "error") NG.Danger else NG.Blue
                            )
                            Spacer(Modifier.width(4.dp))
                            NgTag(
                                if (t.status == "open") tr("باز", "open") else tr("بسته", "closed"),
                                if (t.status == "open") NG.Ok else NG.Faint
                            )
                            Spacer(Modifier.weight(1f))
                            if (t.unread) NgTag(tr("پاسخ جدید", "new reply"), NG.Amber)
                        }
                        if (t.subject.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(t.subject, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(t.message, fontSize = 11.5.sp, color = NG.Muted)
                        t.replies.forEach { r ->
                            Spacer(Modifier.height(6.dp))
                            Text(
                                (if (r.admin) tr("پشتیبانی: ", "Support: ") else tr("شما: ", "You: ")) + r.text,
                                fontSize = 11.5.sp, color = if (r.admin) NG.Cyan else NG.Muted
                            )
                        }
                        if (t.status == "open") {
                            Spacer(Modifier.height(8.dp))
                            if (openReply == t.id) {
                                NgTextField(
                                    value = replyText,
                                    onValueChange = { replyText = it },
                                    placeholder = tr("پاسخ خودت را بنویس…", "Write your reply…"),
                                    singleLine = false, minLines = 2
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PrimaryButton(
                                        text = tr("ارسال", "Send"),
                                        enabled = !ui.ticketBusy,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        AppState.replyTicket(t.id, replyText)
                                        replyText = ""
                                        openReply = 0
                                    }
                                    GhostButton(
                                        text = tr("انصراف", "Cancel"),
                                        modifier = Modifier.weight(1f)
                                    ) { openReply = 0; replyText = "" }
                                }
                            } else {
                                MiniButton(tr("پاسخ دادن", "Reply"), Icons.Filled.Send) {
                                    openReply = t.id
                                    replyText = ""
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

/* ==================== راهنما ==================== */

@Composable
fun HelpScreen(ui: AppState.Ui) {
    val sections = listOf(
        tr("شروع سریع", "Quick start") to tr(
            "۱) برنامه را باز کن و اجازه‌های لازم را بده. ۲) از تب «سرورها» یک سرور اضافه کن (لینک، لینک اشتراک یا QR). ۳) به «خانه» برگرد و دکمهٔ بزرگ را بزن. وقتی IP بالای دکمه با IP تونل فرق داشت، اتصال برقرار است. ۴) اگر سایتی باز نشد، از «ابزارها ← بررسی دسترسی» امتحانش کن.",
            "1) Open the app and grant the permissions. 2) Add a server from Servers (link, subscription or QR). 3) Go back to Home and tap the big button. When the IP above it differs from the tunnel IP, you are connected. 4) If a site does not open, test it in Tools → Access check."
        ),
        tr("خانه", "Home") to tr(
            "دکمهٔ بزرگ وسط، اتصال و قطع اتصال است. بالای آن IP فعلی و IP تونل را می‌بینی؛ اگر یکی نباشند یعنی تونل کار می‌کند. کارت «پایداری اینترنت» کیفیت اتصال را با یک عدد ۰ تا ۱۰۰ نشان می‌دهد.",
            "The big button connects and disconnects. Above it you see the current and tunnel IP; if they differ, the tunnel is working. The stability card scores your connection from 0 to 100."
        ),
        tr("سرورها", "Servers") to tr(
            "«افزودن سرور» برای لینک vless/vmess/trojan و «لینک اشتراک» برای آدرس اشتراک است. «از عکس QR» عکسی را که از قبل دارید (اسکرین‌شات لینک یا عکس کد QR) انتخاب می‌کند و متن داخل آن را می‌خواند. «تست همه» پینگ همه را می‌گیرد و سریع‌ترین را انتخاب می‌کند.",
            "Add server for vless/vmess/trojan links, Subscription link for a sub URL. QR image reads a code from a picture you already have (a link screenshot or a QR photo). Test all pings every server and picks the fastest."
        ),
        tr("بدون اشتراک", "No subscription") to tr(
            "این نسخه حساب، سریال و خرید ندارد. سرورها را از تب «سرورها» با لینک، لینک اشتراک یا کد QR اضافه کن؛ برای اتصال امروز فقط همین کافی است.",
            "This version has no account, serial or checkout. Add servers from the Servers tab by link, subscription link or QR code; that is all you need to connect."
        ),
        tr("سیگنال (دو سیم‌کارت)", "Signal (dual SIM)") to tr(
            "بالای صفحه، دو کارت زنده برای هر دو سیم‌کارت هست: عدد قدرت ۰ تا ۱۰۰، نمودار یک‌دقیقه‌ای، RSRP، RSRQ و SINR. هر لحظه از خود مودم خوانده می‌شوند و سیم‌کارت دیتا اول می‌آید. پایین‌تر مشخصات کامل هر سیم‌کارت (شماره، اپراتور، باند، EARFCN، PCI، TAC، Cell ID) و بعد سنجش سرعت و پینگ، مقایسهٔ «اینجا / ۱۰ متر جلوتر» و راهنمای قفل باند آمده است.",
            "At the top, two live cards show both SIMs: a 0–100 strength score, a one-minute chart, RSRP, RSRQ and SINR. They are read fresh from the modem every second with the data SIM first. Below are full details of each SIM (number, carrier, band, EARFCN, PCI, TAC, Cell ID), then speed and ping, the Here / 10 m ahead comparison and the band-lock guide."
        ),
        tr("ابزارها", "Tools") to tr(
            "چهار بخش دارد: شبکه (سنجش کامل شبکه، بررسی دسترسی سایت‌ها و پورت‌ها، بهترین DNS)، دستگاه (آنالیز وای‌فای و اطلاعات دستگاه)، دانلود (دانلودر، دانلود از سایت تحریمی، فهرست سایت‌های تحریمی) و امنیت (وضعیت قفل، DNS، تونل و پاک‌کردن رد پا).",
            "It has four sections: Network (full network check, site and port access, best DNS), Device (Wi-Fi analyzer and device info), Download (downloader, blocked-site download, blocked-site list) and Security (lock, DNS, tunnel status and clearing traces)."
        ),
        tr("آنالیز وای‌فای", "Wi-Fi analyzer") to tr(
            "شبکهٔ متصل را با SSID، BSSID، باند (۲٫۴/۵/۶ گیگاهرتز)، فرکانس دقیق، کانال، پهنای کانال، امنیت، سرعت لینک، IP، دروازه و DNS نشان می‌دهد. پایین‌تر همهٔ شبکه‌های اطراف را به ترتیب قدرت می‌بینی و نمودار شلوغی کانال‌ها خلوت‌ترین کانال را پیشنهاد می‌دهد. اندروید اسکن پس‌زمینه را محدود می‌کند؛ برای فهرست تازه دکمهٔ «اسکن» را بزن.",
            "It shows the connected network with SSID, BSSID, band (2.4/5/6 GHz), exact frequency, channel, channel width, security, link speed, IP, gateway and DNS. Below, every nearby network is listed by signal strength, and the channel congestion chart suggests the least crowded channel. Android limits background scans; tap Scan for a fresh list."
        ),
        tr("اطلاعات دستگاه", "Device info") to tr(
            "مدل، برند، اندروید، پچ امنیتی، کرنل، معماری، مدت روشن‌بودن و روت؛ پردازنده با فرکانس لحظه‌ای هر هسته؛ رم و فضای داخلی؛ باتری با درصد، دما، ولتاژ و سلامت؛ نمایشگر با رزولوشن، اینچ و نرخ نوسازی؛ فهرست سنسورها و تعداد برنامه‌ها. با دکمهٔ کپی می‌توانی همه را برای پشتیبانی بفرستی.",
            "Model, brand, Android, security patch, kernel, architecture, uptime and root; CPU with live frequency per core; RAM and internal storage; battery percentage, temperature, voltage and health; display resolution, inches and refresh rate; sensor list and app count. The copy button gives you all of it for support."
        ),
        tr("دانلودر", "Downloader") to tr(
            "در «لینک مستقیم» هر آدرس فایل را بچسبان؛ پیشرفت زنده، سرعت و ادامهٔ خودکار در صورت قطعی دارد و فایل در Downloads/NetGozar ذخیره می‌شود. در «اینستاگرام» لینک پست یا ریلز عمومی را بچسبان و «پیدا کردن رسانه» را بزن؛ سپس ویدیو یا عکس را دانلود کن. استوری و پست خصوصی بدون ورود به حساب باز نمی‌شوند و برنامه رمز حساب را نمی‌گیرد.",
            "In Direct link, paste any file URL; you get live progress, speed and automatic resume, saved to Downloads/NetGozar. In Instagram, paste a public post or reel link and tap Find media, then download the video or image. Stories and private posts need a login, and the app never asks for your account."
        ),
        tr("مسیریابی و DNS", "Routing & DNS") to tr(
            "در «بیشتر» می‌توانی DNS را عوض کنی، سایت‌های ایرانی را مستقیم بفرستی و سایت‌های خودت را اضافه کنی. «سایت‌های من» هر دامنه‌ای را که باز نمی‌شود از تونل عبور می‌دهد.",
            "In More you can change DNS, send Iranian sites direct and add your own sites. My sites routes any site that doesn't open through the tunnel."
        ),
        tr("ویجت و وصل سریع", "Widget & quick toggle") to tr(
            "از صفحهٔ خانه، ویجت NetGozar را اضافه کن تا با یک ضربه وصل یا قطع شوی. در تنظیمات سریع گوشی هم کاشی NetGozar را اضافه کن؛ بدون باز کردن برنامه کار می‌کند.",
            "Add the NetGozar widget to your home screen to connect or disconnect with one tap. Also add the NetGozar tile to Quick Settings; it works without opening the app."
        ),
        tr("حالت بدون سرور", "Server-free mode") to tr(
            "در خانه کارت «بدون سرور» را روشن کن؛ فقط DNS از مسیر تحریم‌شکن می‌رود و سایت‌هایی که با DNS باز می‌شوند بدون خرید سرور کار می‌کنند. برای همهٔ سایت‌ها و سرعت ثابت، همان اتصال معمولی بهتر است.",
            "Turn on the Server-free card on Home; only DNS goes through the anti-sanction route, so sites that open with DNS work without a server. For all sites and steady speed, the normal connection is better."
        ),
        tr("قفل و امنیت", "Lock & security") to tr(
            "در تنظیمات پین یا الگو بگذار؛ با اثر انگشت هم باز می‌شود. با رفتن به پس‌زمینه دوباره قفل می‌شود. «محافظت از صفحه» عکس‌برداری را می‌بندد و پیش‌نمایش برنامه را در فهرست برنامه‌ها پنهان می‌کند.",
            "Set a PIN or pattern in Settings; fingerprint also unlocks. It re-locks when the app goes to the background. Screen protection blocks screenshots and hides the app preview in the recents list."
        ),
        tr("پشتیبانی، دانلود و نگهداری", "Support, downloads & maintenance") to tr(
            "پشتیبانی یک جای مشخص دارد: «بیشتر ← پشتیبانی»؛ آنجا دکمهٔ ربات تلگرام و بله و فرم تیکت هست. «بیشتر ← درباره و بروزرسانی» نسخهٔ ویندوز و اندروید را با دکمهٔ دانلود مستقیم نشان می‌دهد. در «تنظیمات ← نگهداری و گزارش» هم راهنما، گزارش‌ها، ارسال گزارش شبکه یا خطا و پشتیبان‌گیری و بازیابی تنظیمات است. پشتیبان فقط روی گوشی خودت می‌ماند.",
            "Support has one place: More → Support, with the Telegram and Bale bot buttons and the ticket form. More → About & update shows the Windows and Android versions with direct download buttons. Settings → Maintenance & reports holds the guide, logs, network or error reports and backup/restore. The backup stays on your phone."
        ),
        tr("عیب‌یابی سریع", "Quick fixes") to tr(
            "اینترنت قطع است: اول سرور دیگری را انتخاب کن و «تست همه» را بزن؛ اگر همه قرمز بودند، شبکهٔ خودت را عوض کن. وصل می‌شود ولی سایت باز نمی‌شود: در «ابزارها» سنجش شبکه را بزن و اگر DNS کند بود «بهترین DNS» را انتخاب کن. کند است: سرور نزدیک‌تر انتخاب کن و جیتر را در «کیفیت اتصال» ببین. دانلود اینستاگرام نشد: اول تحریم‌شکن را روشن کن و دوباره امتحان کن.",
            "No internet: pick another server and tap Test all; if every server fails, switch your network. Connects but sites do not open: run the network check in Tools and pick the best DNS if DNS is slow. Slow: choose a closer server and check jitter in Connection quality. Instagram download failed: turn the tunnel on and try again."
        ),
        tr("معنی اصطلاح‌ها", "Glossary") to tr(
            "RSRP: قدرت سیگنال (هرچه به صفر نزدیک‌تر، بهتر؛ -۸۰ خوب و -۱۱۰ ضعیف است). SINR: کیفیت سیگنال نسبت به نویز؛ بالای ۱۳ عالی است. باند: محدودهٔ فرکانسی اپراتور (مثل B3 یا n78). کانال: شمارهٔ کانال وای‌فای. DNS: سرویسی که نام سایت را به IP تبدیل می‌کند. تونل: مسیر رمزنگاری‌شده‌ای که ترافیک از آن عبور می‌کند. پینگ: زمان رفت‌وبرگشت بسته (کمتر بهتر). جیتر: نوسان پینگ (کمتر بهتر).",
            "RSRP: signal power (closer to zero is better; -80 is good, -110 is weak). SINR: signal quality versus noise; above 13 is excellent. Band: the carrier's frequency range (e.g. B3 or n78). Channel: the Wi-Fi channel number. DNS: turns a site name into an IP. Tunnel: the encrypted path your traffic takes. Ping: round-trip time (lower is better). Jitter: ping variation (lower is better)."
        )
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))
        NgCard(title = tr("راهنمای برنامه", "App guide"), icon = Icons.Filled.SupportAgent) {
            Text(
                tr("هر بخش برنامه و دکمه‌هایش را اینجا توضیح دادیم. اگر تازه نصب کردی، از «شروع سریع» بخوان.",
                    "Every section of the app and its buttons is explained here. If you just installed it, start with Quick start."),
                fontSize = 11.5.sp, color = NG.Muted
            )
        }
        sections.forEach { (title, body) ->
            NgCard(title = title) {
                Text(body, fontSize = 12.sp, color = NG.Text, lineHeight = 20.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

/* ==================== حمایت مالی ==================== */

@Composable
fun DonateCard(ui: AppState.Ui) {
    val ctx = LocalContext.current
    val d = ui.siteInfo
    if (!d.donateEnabled) return
    NgCard(title = d.donateTitle.ifBlank { tr("حمایت از برنامه", "Support the app") }, icon = Icons.Filled.CardGiftcard) {
        if (d.donateText.isNotBlank()) {
            Text(d.donateText, fontSize = 11.5.sp, color = NG.Muted)
            Spacer(Modifier.height(10.dp))
        }
        if (d.donateCard.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp))
                    .background(NG.Void.copy(alpha = 0.60f))
                    .border(1.dp, NG.Line2, RoundedCornerShape(11.dp)).padding(11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(tr("شماره کارت", "Card number"), fontSize = 10.5.sp, color = NG.Faint)
                    Text(d.donateCard, style = Mono.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = NG.Cyan)
                    if (d.donateHolder.isNotBlank()) Text(d.donateHolder, fontSize = 11.sp, color = NG.Muted)
                }
                Icon(
                    Icons.Filled.ContentCopy, null, tint = NG.Teal,
                    modifier = Modifier.size(18.dp).clickable {
                        AppState.copyText(ctx, d.donateCard, tr("شماره کارت کپی شد", "Card number copied"))
                    }
                )
            }
        }
        if (d.donateLink.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            GhostButton(
                text = tr("حمایت آنلاین", "Support online"),
                icon = Icons.Filled.OpenInNew,
                modifier = Modifier.fillMaxWidth()
            ) { openBrowser(d.donateLink) }
        }
    }
}
