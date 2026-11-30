package top.netgozar.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.BuildConfig
import top.netgozar.app.R
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Prefs

private fun Context.activity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

@Composable
fun SettingsScreen(ui: AppState.Ui) {
    val ctx = LocalContext.current
    val en = Lang.isEn()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        // ---- زبان ----
        NgCard(title = stringResource(R.string.language), icon = Icons.Filled.Language) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LangPill(stringResource(R.string.persian), "فا", ui.lang == "fa", Modifier.weight(1f)) {
                    if (ui.lang != "fa") {
                        AppState.setLang("fa")
                        ctx.activity()?.recreate()
                    }
                }
                LangPill(stringResource(R.string.english), "EN", ui.lang == "en", Modifier.weight(1f)) {
                    if (ui.lang != "en") {
                        AppState.setLang("en")
                        ctx.activity()?.recreate()
                    }
                }
            }
        }

        // ---- تنظیمات اتصال ----
        NgCard(title = if (en) "Connection" else "اتصال", icon = Icons.Filled.Security) {
            var autoC by remember { mutableStateOf(Prefs.autoConnect) }
            var killS by remember { mutableStateOf(Prefs.killSwitch) }
            var notifyN by remember { mutableStateOf(Prefs.notifyNew) }
            SwitchRow(stringResource(R.string.auto_connect), autoC) { autoC = it; Prefs.autoConnect = it }
            Spacer(Modifier.height(8.dp))
            SwitchRow(stringResource(R.string.kill_switch), killS) { killS = it; Prefs.killSwitch = it }
            Spacer(Modifier.height(8.dp))
            SwitchRow(stringResource(R.string.notifications), notifyN) { notifyN = it; Prefs.notifyNew = it }
        }

        // ---- عیب‌یابی ----
        NgCard(title = if (en) "Diagnostics" else "عیب‌یابی", icon = Icons.Filled.Cloud) {
            Text(
                if (en) "Check whether the app can reach the subscription server."
                else "بررسی کن که برنامه به سرور اشتراک دسترسی دارد یا نه.",
                fontSize = 11.5.sp, color = NG.Muted
            )
            Spacer(Modifier.height(10.dp))
            GhostButton(
                text = stringResource(R.string.check_site),
                icon = Icons.Filled.Cloud,
                modifier = Modifier.fillMaxWidth()
            ) { AppState.checkSite() }
        }

        // ---- درباره ----
        NgCard(title = stringResource(R.string.about), icon = Icons.Filled.CheckCircle) {
            LabelValue(stringResource(R.string.version), "v" + BuildConfig.VERSION_NAME)
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (en) "Connection core" else "هستهٔ اتصال", fontSize = 12.5.sp, color = NG.Muted)
                Spacer(Modifier.weight(1f))
                NgTag(
                    if (ui.coreReady) (if (en) "READY" else "نصب است") else (if (en) "MISSING" else "نصب نیست"),
                    if (ui.coreReady) NG.Ok else NG.Danger
                )
            }
            if (!ui.coreReady) {
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(NG.Amber.copy(alpha = 0.11f))
                        .border(1.dp, NG.Amber.copy(alpha = 0.34f), RoundedCornerShape(11.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = NG.Amber,
                        modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.core_missing), fontSize = 11.sp, color = NG.Amber)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(
                    text = if (en) "Website" else "سایت",
                    icon = Icons.Filled.Cloud,
                    modifier = Modifier.weight(1f)
                ) { openUrl(ctx, Prefs.siteUrl.ifBlank { "https://netgozar.top" }) }
                GhostButton(
                    text = stringResource(R.string.help_bot),
                    icon = Icons.Filled.SmartToy,
                    modifier = Modifier.weight(1f)
                ) { openUrl(ctx, ui.siteInfo.botLink.ifBlank { "https://ble.ir/" }) }
            }
            if (ui.siteInfo.supportLink.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = stringResource(R.string.support),
                    modifier = Modifier.fillMaxWidth()
                ) { openUrl(ctx, ui.siteInfo.supportLink) }
            }
        }

        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun LangPill(label: String, code: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .height(44.dp)
            .clip(shape)
            .background(
                if (selected) Brush.horizontalGradient(listOf(NG.Teal.copy(alpha = 0.22f), NG.Cyan.copy(alpha = 0.06f)))
                else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.02f), Color.White.copy(alpha = 0.02f)))
            )
            .border(1.dp, if (selected) NG.Teal.copy(alpha = 0.42f) else NG.Line2, shape)
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (selected) NG.Teal.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.05f)),
            contentAlignment = Alignment.Center
        ) {
            Text(code, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                color = if (selected) NG.Teal else NG.Faint)
        }
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
            color = if (selected) NG.Warm else NG.Muted)
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.02f))
            .border(1.dp, NG.Line, shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = NG.Text,
            modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = NG.OnAccent,
                checkedTrackColor = NG.Teal,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = NG.Muted,
                uncheckedTrackColor = Color(0xFF78B4E1).copy(alpha = 0.18f),
                uncheckedBorderColor = NG.Line2
            )
        )
    }
}

private fun openUrl(ctx: Context, url: String) {
    try {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) { }
}
