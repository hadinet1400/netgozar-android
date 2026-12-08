package top.netgozar.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Downloader
import top.netgozar.app.core.Instagram
import top.netgozar.app.core.Lang
import java.util.Locale

/**
 * صفحهٔ «دانلودر»: دانلود هر لینک مستقیم و دانلود پست و ریلز عمومی
 * اینستاگرام، با پیشرفت زنده، ادامهٔ دانلود قطع‌شده و ذخیره در
 * Downloads/NetGozar.
 */
@Composable
fun DownloaderScreen() {
    val ctx = LocalContext.current
    val en = Lang.isEn()
    val scope = rememberCoroutineScope()
    val jobs by Downloader.jobs.collectAsState()

    var tab by remember { mutableStateOf("direct") }
    var link by remember { mutableStateOf("") }
    var resolving by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<Instagram.Item>>(emptyList()) }
    var error by remember { mutableStateOf("") }

    // اندروید ۹ و پایین‌تر برای نوشتن در Downloads به مجوز نیاز دارد
    var storageOk by remember { mutableStateOf(Downloader.hasStoragePermission(ctx)) }
    val storageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { storageOk = it }

    fun startDownload(url: String, name: String? = null) {
        if (!storageOk) {
            storageLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        val id = Downloader.start(url, name)
        if (id == null) {
            AppState.toast(tr("لینک معتبر نیست", "Invalid link"))
        } else {
            AppState.toast(tr("دانلود شروع شد", "Download started"))
        }
    }

    fun resolve() {
        val raw = link.trim()
        if (raw.isEmpty()) {
            AppState.toast(tr("اول لینک را بچسبان", "Paste a link first"))
            return
        }
        resolving = true
        items = emptyList()
        error = ""
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { Instagram.resolve(raw) }
            }
            resolving = false
            result.onSuccess { items = it }
                .onFailure { error = it.message ?: tr("لینک خوانده نشد", "Could not read the link") }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(6.dp))

        // ---- انتخاب نوع دانلود ----
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "direct" to tr("لینک مستقیم", "Direct link"),
                "instagram" to tr("اینستاگرام", "Instagram")
            ).forEach { (id, label) ->
                val on = tab == id
                val shape = RoundedCornerShape(11.dp)
                Box(
                    Modifier.weight(1f)
                        .clip(shape)
                        .background(if (on) NG.Teal.copy(alpha = 0.16f) else NG.Glass)
                        .border(1.dp, if (on) NG.Teal.copy(alpha = 0.45f) else NG.Line2, shape)
                        .clickable { tab = id }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 11.5.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        color = if (on) NG.Teal else NG.Muted
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (tab == "direct") {
            NgCard(title = tr("دانلود از هر لینک", "Download any link"), icon = Icons.Filled.Download) {
                Text(
                    tr("لینک فایل (فیلم، عکس، ZIP، APK و…) را بچسبان. دانلود از داخل برنامه انجام می‌شود، پس با روشن بودن تحریم‌شکن، سایت‌های بسته هم باز می‌شوند.",
                        "Paste a file link (video, image, ZIP, APK…). The download runs inside the app, so blocked sites work while the tunnel is on."),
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        text = tr("دانلود", "Download"),
                        icon = Icons.Filled.Download,
                        enabled = link.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) { startDownload(link.trim()) }
                    GhostButton(
                        text = tr("پاک کردن", "Clear"),
                        enabled = link.isNotBlank(),
                        modifier = Modifier.weight(0.6f)
                    ) { link = "" }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("فایل در پوشهٔ Downloads/NetGozar ذخیره می‌شود. دانلود قطع‌شده تا دو بار خودکار ادامه پیدا می‌کند.",
                        "Files are saved in Downloads/NetGozar. An interrupted download resumes automatically up to two times."),
                    fontSize = 9.5.sp, color = NG.Faint
                )
            }
        } else {
            NgCard(title = tr("دانلود از اینستاگرام", "Download from Instagram"), icon = Icons.Filled.Download) {
                Text(
                    tr("لینک پست یا ریلز عمومی را بچسبان. برنامه رسانهٔ آن را پیدا می‌کند و می‌توانی دانلودش کنی.",
                        "Paste a public post or reel link. The app finds its media so you can download it."),
                    fontSize = 11.5.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                NgTextField(
                    value = link,
                    onValueChange = { link = it },
                    placeholder = "https://www.instagram.com/reel/…",
                    singleLine = false, minLines = 2, mono = true, fontSize = 11.5.sp
                )
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    text = if (resolving) tr("در حال بررسی…", "Checking…")
                    else tr("پیدا کردن رسانه", "Find media"),
                    icon = Icons.Filled.Refresh,
                    enabled = !resolving && link.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { resolve() }

                if (resolving) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = NG.Teal, strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("اینستاگرام بررسی می‌شود…", "Checking Instagram…"), fontSize = 11.sp, color = NG.Muted)
                    }
                }

                if (error.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp))
                            .background(NG.Amber.copy(alpha = 0.10f))
                            .border(1.dp, NG.Amber.copy(alpha = 0.30f), RoundedCornerShape(11.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Filled.Error, null, tint = NG.Amber, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(error, fontSize = 10.5.sp, color = NG.Amber, lineHeight = 16.sp)
                    }
                }

                if (items.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        tr("${items.size} رسانه پیدا شد:", "${items.size} media found:"),
                        fontSize = 11.sp, color = NG.Muted, fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(7.dp))
                    items.forEachIndexed { index, item ->
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 7.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NG.Void.copy(alpha = 0.35f))
                                .border(1.dp, NG.Line, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(32.dp).clip(RoundedCornerShape(9.dp))
                                    .background(NG.Teal.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "${index + 1}", fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold, color = NG.Teal
                                )
                            }
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (item.video) tr("ویدیو (MP4)", "Video (MP4)") else tr("تصویر (JPG)", "Image (JPG)"),
                                    fontSize = 11.5.sp, color = NG.Text, fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    item.name, fontSize = 9.sp, color = NG.Faint, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            MiniButton(tr("دانلود", "Download"), Icons.Filled.Download, NG.Teal) {
                                startDownload(item.url, item.name)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    GhostButton(
                        text = tr("دانلود همه", "Download all"),
                        icon = Icons.Filled.Download,
                        modifier = Modifier.fillMaxWidth()
                    ) { items.forEach { startDownload(it.url, it.name) } }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    tr("فقط پست و ریلز عمومی پشتیبانی می‌شود. استوری و پست خصوصی بدون ورود به حساب باز نمی‌شوند و برنامه رمز حساب را نمی‌گیرد. محتوای دانلودی را با رضایت صاحبش استفاده کن.",
                        "Only public posts and reels are supported. Stories and private posts need a login, and the app never asks for your account. Respect the owner's rights when using downloaded content."),
                    fontSize = 9.5.sp, color = NG.Faint, lineHeight = 14.sp
                )
            }
        }

        // ---- فهرست دانلودها ----
        NgCard(
            title = tr("دانلودها", "Downloads"),
            icon = Icons.Filled.Download,
            action = {
                if (jobs.any { !it.active }) {
                    MiniButton(tr("پاک کردن پایان‌یافته‌ها", "Clear finished"), null, NG.Muted) {
                        Downloader.clearFinished()
                    }
                }
            }
        ) {
            if (jobs.isEmpty()) {
                Text(
                    tr("هنوز دانلودی شروع نشده است.", "No downloads yet."),
                    fontSize = 11.sp, color = NG.Faint
                )
            } else {
                jobs.forEach { job ->
                    DownloadRow(job) { Downloader.cancel(job.id) }
                }
            }
            if (!storageOk) {
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = tr("اجازهٔ ذخیرهٔ فایل", "Allow file storage"),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    storageLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }
        }

        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun DownloadRow(job: Downloader.Job, onCancel: () -> Unit) {
    val ctx = LocalContext.current
    val tone = when (job.state) {
        Downloader.State.DONE -> NG.Ok
        Downloader.State.FAILED -> NG.Danger
        Downloader.State.CANCELLED -> NG.Faint
        Downloader.State.RUNNING -> NG.Teal
    }
    Column(
        Modifier.fillMaxWidth().padding(bottom = 9.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(NG.Void.copy(alpha = 0.32f))
            .border(1.dp, NG.Line, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                when (job.state) {
                    Downloader.State.DONE -> Icons.Filled.CheckCircle
                    Downloader.State.FAILED -> Icons.Filled.Error
                    Downloader.State.CANCELLED -> Icons.Filled.Close
                    Downloader.State.RUNNING -> Icons.Filled.Download
                },
                contentDescription = null,
                tint = tone,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                job.name,
                fontSize = 11.5.sp, color = NG.Text, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            when (job.state) {
                Downloader.State.RUNNING -> {
                    Icon(
                        Icons.Filled.Cancel, null, tint = NG.Danger,
                        modifier = Modifier.size(16.dp).clickable { onCancel() }
                    )
                }
                Downloader.State.DONE -> {
                    MiniButton(tr("باز کردن", "Open"), Icons.Filled.OpenInNew, NG.Teal) {
                        openDownloaded(ctx, job)
                    }
                }
                else -> {
                    Icon(
                        Icons.Filled.Close, null, tint = NG.Faint,
                        modifier = Modifier.size(15.dp).clickable { Downloader.remove(job.id) }
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        NgProgress(job.percent)
        Spacer(Modifier.height(5.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (job.state) {
                    Downloader.State.RUNNING -> buildString {
                        append("${job.percent}%")
                        if (job.total > 0) append(" · ${bytesText(job.done)} / ${bytesText(job.total)}")
                        else append(" · ${bytesText(job.done)}")
                        if (job.speed > 0) append(" · ${bytesText(job.speed)}/s")
                    }
                    Downloader.State.DONE -> tr("ذخیره شد · ${job.name}", "Saved · ${job.name}")
                    Downloader.State.FAILED -> job.error.ifBlank { tr("دانلود نشد", "Download failed") }
                    Downloader.State.CANCELLED -> tr("لغو شد", "Cancelled")
                },
                fontSize = 9.5.sp,
                color = if (job.state == Downloader.State.FAILED) NG.Danger else NG.Faint,
                maxLines = 2,
                modifier = Modifier.weight(1f)
            )
            if (job.state == Downloader.State.FAILED) {
                MiniButton(tr("دوباره", "Retry"), Icons.Filled.Refresh, NG.Teal) {
                    Downloader.remove(job.id)
                    Downloader.start(job.url, job.name)
                }
            }
        }
    }
}

private fun openDownloaded(ctx: android.content.Context, job: Downloader.Job) {
    try {
        val intent = when {
            job.path.startsWith("content:") -> Intent(Intent.ACTION_VIEW, Uri.parse(job.path))
            job.path.isNotBlank() -> {
                val file = java.io.File(job.path)
                val uri = androidx.core.content.FileProvider.getUriForFile(
                    ctx, "${ctx.packageName}.files", file
                )
                Intent(Intent.ACTION_VIEW, uri)
            }
            else -> return
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        intent.setDataAndType(intent.data, Downloader.mimeOf(job.name))
        ctx.startActivity(intent)
    } catch (_: Throwable) {
        AppState.toast(if (Lang.isEn()) "No app can open this file" else "برنامه‌ای برای باز کردن این فایل نیست")
    }
}
