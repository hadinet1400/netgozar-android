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

private fun openBrowser(url: String) {
    val ctx = AppState.context() ?: return
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {}
}

/* ==================== بررسی دامنه ==================== */

@Composable
fun DomainScreen(ui: AppState.Ui) {
    val ctx = LocalContext.current
    val en = Lang.isEn()
    var input by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var direct by remember { mutableStateOf<Boolean?>(null) }
    var viaWorker by remember { mutableStateOf<Boolean?>(null) }
    var domain by remember { mutableStateOf("") }
    var added by remember { mutableStateOf(false) }
    val worker = remember { Prefs.workerUrl }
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
        direct = null
        viaWorker = null
        scope.launch {
            val dr = withContext(Dispatchers.IO) { try { IpInfo.reachable(d, 8000) } catch (_: Exception) { false } }
            var wr: Boolean? = null
            if (worker.isNotBlank()) {
                wr = withContext(Dispatchers.IO) {
                    try {
                        val u = worker.trimEnd('/') + "?url=" + java.net.URLEncoder.encode("https://$d/", "UTF-8")
                        val r = top.netgozar.app.core.Net.call(u, "GET", null, 12000, "Mozilla/5.0 NetGozar")
                        r.error.isEmpty() && r.status in 200..499
                    } catch (_: Exception) { false }
                }
            }
            direct = dr
            viaWorker = wr
            running = false
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))
        NgCard(title = tr("بررسی دامنه", "Domain check"), icon = Icons.Filled.Public) {
            Text(
                tr("نام سایت را بزن تا ببینیم مستقیم باز می‌شود یا تحریم است.",
                    "Enter a site and see whether it opens directly or is blocked."),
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
        }

        if (domain.isNotBlank() && !running) {
            NgCard(title = domain, icon = Icons.Filled.CheckCircle) {
                ResultRow(tr("اتصال مستقیم", "Direct"), direct)
                if (worker.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    ResultRow(tr("از مسیر Worker", "Via worker"), viaWorker)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    when {
                        direct == true -> tr("این سایت مستقیم باز می‌شود؛ تحریم نیست.", "This site opens directly; it is not blocked.")
                        direct == false && viaWorker == true -> tr("مستقیم بسته است ولی از مسیر Worker باز می‌شود.", "Blocked directly, but it opens through the worker.")
                        direct == false -> tr("این سایت از داخل ایران باز نمی‌شود؛ از تونل یا Worker استفاده کن.", "This site does not open from Iran; use the tunnel or the worker.")
                        else -> ""
                    },
                    fontSize = 11.5.sp, color = NG.Muted
                )
                if (direct == false) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!added) {
                            PrimaryButton(
                                text = tr("از تونل باز شود", "Route through tunnel"),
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
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun ResultRow(label: String, ok: Boolean?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.5.sp, color = NG.Text, modifier = Modifier.weight(1f))
        when (ok) {
            null -> Text("—", fontSize = 12.sp, color = NG.Faint)
            true -> Text(tr("باز", "open"), fontSize = 12.sp, color = NG.Ok, fontWeight = FontWeight.Bold)
            false -> Text(tr("بسته", "blocked"), fontSize = 12.sp, color = NG.Danger, fontWeight = FontWeight.Bold)
        }
    }
}

/* ==================== دانلود از سایت تحریمی ==================== */

@Composable
fun DownloadScreen(ui: AppState.Ui) {
    val ctx = LocalContext.current
    var link by remember { mutableStateOf("") }
    val worker = remember { Prefs.workerUrl }

    fun proxied(raw: String): String {
        val w = worker.trimEnd('/')
        val target = if (raw.startsWith("http")) raw else "https://$raw"
        return "$w?url=" + java.net.URLEncoder.encode(target, "UTF-8")
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))
        NgCard(title = tr("دانلود از سایت تحریمی", "Download from a blocked site"), icon = Icons.Filled.Download) {
            Text(
                tr("لینک دانلود (یا هر آدرسی که باز نمی‌شود) را بگذار؛ از مسیر امن Worker بازش می‌کنیم تا دانلود ادامه پیدا کند.",
                    "Paste a download link (or any address that doesn't open); we open it through the worker so the download can continue."),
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
            if (worker.isBlank()) {
                Text(
                    tr("اول در «تحریم‌شکن کلادفلر» آدرس Worker خودت را ثبت کن.",
                        "First register your worker address in the Cloudflare proxy page."),
                    fontSize = 11.sp, color = NG.Amber
                )
            } else {
                val url = if (link.isBlank()) "" else proxied(link.trim())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        text = tr("باز کردن", "Open"),
                        icon = Icons.Filled.OpenInNew,
                        modifier = Modifier.weight(1f),
                        enabled = url.isNotBlank()
                    ) { openBrowser(url) }
                    GhostButton(
                        text = tr("کپی لینک", "Copy link"),
                        icon = Icons.Filled.ContentCopy,
                        modifier = Modifier.weight(1f),
                        enabled = url.isNotBlank()
                    ) { if (url.isNotBlank()) AppState.copyText(ctx, url, tr("کپی شد", "Copied")) }
                }
                if (url.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(url, fontSize = 9.5.sp, color = NG.Faint, maxLines = 3)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("اگر لینک بزرگ است، آن را در برنامهٔ دانلود مدیریت‌کننده باز کن.",
                        "For large files, open the link in your download manager."),
                    fontSize = 10.sp, color = NG.Faint
                )
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

/* ==================== تحریم‌شکن کلادفلر (Worker) ==================== */

private val WORKER_CODE = """
export default {
  async fetch(request) {
    const u = new URL(request.url);
    let target = u.searchParams.get("url") || "";
    if (!target) target = decodeURIComponent(u.pathname.slice(1)) + u.search;
    if (!target) return new Response("NetGozar Worker is running", { status: 200 });
    if (!/^https?:\/\//i.test(target)) target = "https://" + target;
    const init = { method: request.method, headers: request.headers, redirect: "follow" };
    if (request.method !== "GET" && request.method !== "HEAD") init.body = request.body;
    const res = await fetch(target, init);
    const h = new Headers(res.headers);
    h.set("access-control-allow-origin", "*");
    return new Response(res.body, { status: res.status, headers: h });
  }
};
""".trimIndent()

@Composable
fun WorkerScreen(ui: AppState.Ui) {
    val ctx = LocalContext.current
    var url by remember { mutableStateOf(Prefs.workerUrl) }
    var testing by remember { mutableStateOf(false) }
    var testOk by remember { mutableStateOf<Boolean?>(null) }
    var showCode by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))
        NgCard(title = tr("تحریم‌شکن کلادفلر (Worker)", "Cloudflare worker proxy"), icon = Icons.Filled.Public) {
            Text(
                tr("با یک Worker رایگان کلادفلر می‌توانی سایت‌های تحریمی را باز کنی؛ بدون خرید اشتراک. کد آماده است و فقط باید در سایت کلادفلر بچسبانی.",
                    "A free Cloudflare worker lets you open blocked sites without a subscription. The code is ready; just paste it on Cloudflare."),
                fontSize = 11.5.sp, color = NG.Muted
            )
            Spacer(Modifier.height(12.dp))
            Text(tr("مراحل", "Steps"), fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = NG.Text)
            Spacer(Modifier.height(6.dp))
            listOf(
                tr("۱) وارد dash.cloudflare.com شو و رایگان ثبت‌نام کن.",
                    "1) Sign in to dash.cloudflare.com for free."),
                tr("۲) بخش Workers & Pages ← Create ← Worker.",
                    "2) Workers & Pages → Create → Worker."),
                tr("۳) کد زیر را جای کد پیش‌فرض بگذار و Deploy بزن.",
                    "3) Replace the default code with the code below and Deploy."),
                tr("۴) آدرس Worker (مثل your-name.workers.dev) را اینجا ثبت کن.",
                    "4) Register the worker address (e.g. your-name.workers.dev) here.")
            ).forEach {
                Text(it, fontSize = 11.5.sp, color = NG.Muted, modifier = Modifier.padding(bottom = 4.dp))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(
                    text = if (showCode) tr("بستن کد", "Hide code") else tr("نمایش کد", "Show code"),
                    modifier = Modifier.weight(1f)
                ) { showCode = !showCode }
                PrimaryButton(
                    text = tr("کپی کد", "Copy code"),
                    icon = Icons.Filled.ContentCopy,
                    modifier = Modifier.weight(1f)
                ) { AppState.copyText(ctx, WORKER_CODE, tr("کد Worker کپی شد", "Worker code copied")) }
            }
            if (showCode) {
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(NG.Void.copy(alpha = 0.75f))
                        .border(1.dp, NG.Line2, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text(WORKER_CODE, fontSize = 9.sp, color = NG.Muted,
                        style = Mono.copy(fontSize = 9.sp, fontWeight = FontWeight.Normal))
                }
            }
        }

        NgCard(title = tr("آدرس Worker من", "My worker address"), icon = Icons.Filled.Public) {
            NgTextField(
                value = url,
                onValueChange = { url = it },
                placeholder = "https://your-name.workers.dev",
                mono = true, fontSize = 11.5.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = tr("ذخیره", "Save"),
                    modifier = Modifier.weight(1f)
                ) {
                    Prefs.workerUrl = url
                    AppState.toast(tr("ذخیره شد", "Saved"))
                }
                GhostButton(
                    text = if (testing) tr("در حال تست…", "Testing…") else tr("تست", "Test"),
                    modifier = Modifier.weight(1f),
                    enabled = !testing
                ) {
                    val u = url.trim()
                    if (u.isBlank()) {
                        AppState.toast(tr("آدرس Worker را بزن", "Enter the worker address"))
                        return@GhostButton
                    }
                    testing = true
                    testOk = null
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            try {
                                val r = top.netgozar.app.core.Net.call(
                                    u.trimEnd('/') + "?url=" + java.net.URLEncoder.encode("https://example.com/", "UTF-8"),
                                    "GET", null, 15000, "Mozilla/5.0 NetGozar"
                                )
                                r.error.isEmpty() && r.status in 200..499
                            } catch (_: Exception) { false }
                        }
                        testOk = ok
                        testing = false
                        if (ok) Prefs.workerUrl = u
                    }
                }
            }
            if (testOk != null) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (testOk == true) Icons.Filled.CheckCircle else Icons.Filled.Error,
                        null,
                        tint = if (testOk == true) NG.Ok else NG.Danger,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (testOk == true) tr("Worker درست کار می‌کند", "Worker works")
                        else tr("Worker جواب نداد؛ کد و آدرس را بررسی کن", "Worker did not answer; check the code and address"),
                        fontSize = 11.5.sp, color = if (testOk == true) NG.Ok else NG.Danger
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                tr("این روش برای باز کردن صفحه و دانلود سبک است. برای اتصال کامل و امن از اشتراک برنامه استفاده کن.",
                    "This is for opening pages and light downloads. For a full secure tunnel use the app subscription."),
                fontSize = 10.sp, color = NG.Faint
            )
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
                tr("سؤالت را همین‌جا بنویس؛ پاسخ از ربات بله هم برایت می‌آید و در همین صفحه دیده می‌شود.",
                    "Write your question here; the answer also arrives via the Bale bot and appears on this page."),
                fontSize = 11.5.sp, color = NG.Muted
            )
            if (ui.siteInfo.supportLink.isNotBlank() || ui.siteInfo.botLink.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                GhostButton(
                    text = tr("گفتگوی مستقیم در بله", "Open Bale chat"),
                    icon = Icons.Filled.OpenInNew,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val link = ui.siteInfo.supportLink.ifBlank { ui.siteInfo.botLink }
                    openBrowser(link)
                }
            }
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
        tr("خانه", "Home") to tr(
            "دکمهٔ بزرگ وسط، اتصال و قطع اتصال است. بالای آن IP فعلی و IP تونل را می‌بینی؛ اگر یکی نباشند یعنی تونل کار می‌کند. کارت «پایداری اینترنت» کیفیت اتصال را با یک عدد ۰ تا ۱۰۰ نشان می‌دهد.",
            "The big button connects and disconnects. Above it you see the current and tunnel IP; if they differ, the tunnel is working. The stability card scores your connection from 0 to 100."
        ),
        tr("سرورها", "Servers") to tr(
            "«افزودن سرور» برای لینک vless/vmess/trojan و «لینک اشتراک» برای آدرس اشتراک است. «ورود QR» دوربین را باز می‌کند و پایین آن دکمهٔ گالری دارد. «تست همه» پینگ همه را می‌گیرد و سریع‌ترین را انتخاب می‌کند.",
            "Add server for vless/vmess/trojan links, Subscription link for a sub URL. Add QR opens the camera with a gallery button at the bottom. Test all pings every server and picks the fastest."
        ),
        tr("اشتراک من", "My plan") to tr(
            "سریال را اینجا وارد یا بازیابی کن (با شمارهٔ موبایل). خرید و تمدید هم همین‌جاست: پلن را انتخاب کن، شمارهٔ موبایل و عکس رسید را بفرست. تا مدیر تأیید نکند حجمی فعال نمی‌شود.",
            "Enter or recover your serial here (by phone). Buy and renew are here too: pick a plan, enter your mobile number and send the receipt photo. Nothing activates before the admin approves."
        ),
        tr("ابزارها", "Tools") to tr(
            "رادار شبکه، بررسی دامنه، دانلود از سایت تحریمی، تحریم‌شکن کلادفلر، عیب‌یابی و پشتیبانی همه در این تب هستند.",
            "Network radar, domain check, blocked-site download, Cloudflare worker proxy, diagnostics and support are all in this tab."
        ),
        tr("مسیریابی و DNS", "Routing & DNS") to tr(
            "در «بیشتر» می‌توانی DNS را عوض کنی، سایت‌های ایرانی را مستقیم بفرستی و سایت‌های خودت را اضافه کنی. «سایت‌های من» هر دامنه‌ای را که باز نمی‌شود از تونل عبور می‌دهد.",
            "In More you can change DNS, send Iranian sites direct and add your own sites. My sites routes any site that doesn't open through the tunnel."
        ),
        tr("قفل و امنیت", "Lock & security") to tr(
            "در تنظیمات پین یا الگو بگذار؛ با اثر انگشت هم باز می‌شود. با رفتن به پس‌زمینه دوباره قفل می‌شود.",
            "Set a PIN or pattern in Settings; fingerprint also unlocks. It re-locks when the app goes to the background."
        ),
        tr("پشتیبانی و گزارش خطا", "Support & error report") to tr(
            "در تب «ابزارها» تیکت بفرست. در تنظیمات هم «ارسال گزارش خطا» هست که مشخصات دستگاه و آخرین لاگ‌ها را برای مدیر می‌فرستد.",
            "Send a ticket from Tools. Settings also has Send error report which sends device details and recent logs to the admin."
        )
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))
        NgCard(title = tr("راهنمای برنامه", "App guide"), icon = Icons.Filled.SupportAgent) {
            Text(
                tr("هر بخش برنامه و دکمه‌هایش را اینجا توضیح دادیم.",
                    "Every section of the app and its buttons is explained here."),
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
