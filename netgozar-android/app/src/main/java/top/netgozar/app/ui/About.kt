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
import top.netgozar.app.vpn.XrayEngine
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Prefs

@Composable
fun AboutScreen(ui: AppState.Ui) {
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
        NgCard(title = tr("دستگاه و هسته", "Device and core")) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("شناسهٔ دستگاه (HWID)", "Device ID (HWID)"), fontSize = 12.sp, color = NG.Muted)
                    Text(
                        Prefs.machineId,
                        fontSize = 11.sp, color = NG.Text,
                        fontFamily = Mono, maxLines = 1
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
