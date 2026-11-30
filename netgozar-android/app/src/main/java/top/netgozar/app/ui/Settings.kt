package top.netgozar.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.settings), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        SectionCard(title = stringResource(R.string.language)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = ui.lang == "fa",
                    onClick = {
                        if (ui.lang != "fa") {
                            AppState.setLang("fa")
                            ctx.activity()?.recreate()
                        }
                    },
                    label = { Text(stringResource(R.string.persian)) }
                )
                FilterChip(
                    selected = ui.lang == "en",
                    onClick = {
                        if (ui.lang != "en") {
                            AppState.setLang("en")
                            ctx.activity()?.recreate()
                        }
                    },
                    label = { Text(stringResource(R.string.english)) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        SectionCard {
            var autoC by remember { mutableStateOf(Prefs.autoConnect) }
            var killS by remember { mutableStateOf(Prefs.killSwitch) }
            var notifyN by remember { mutableStateOf(Prefs.notifyNew) }
            SwitchRow(
                title = stringResource(R.string.auto_connect),
                checked = autoC,
                onChange = { autoC = it; Prefs.autoConnect = it }
            )
            SwitchRow(
                title = stringResource(R.string.kill_switch),
                checked = killS,
                onChange = { killS = it; Prefs.killSwitch = it }
            )
            SwitchRow(
                title = stringResource(R.string.notifications),
                checked = notifyN,
                onChange = { notifyN = it; Prefs.notifyNew = it }
            )
        }

        Spacer(Modifier.height(12.dp))

        SectionCard(title = stringResource(R.string.check_site)) {
            Button(
                onClick = { AppState.checkSite() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (en) "Test connection to site" else "آزمایش ارتباط با سایت",
                    fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(12.dp))

        SectionCard(title = stringResource(R.string.about)) {
            LabelValue(stringResource(R.string.version), BuildConfig.VERSION_NAME)
            LabelValue(
                if (en) "Connection core" else "هستهٔ اتصال",
                if (ui.coreReady) (if (en) "Ready" else "نصب است") else (if (en) "Not installed" else "نصب نیست"),
                if (ui.coreReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { openUrl(ctx, Prefs.siteUrl.ifBlank { "https://netgozar.top" }) },
                    modifier = Modifier.weight(1f)) {
                    Text(if (en) "Website" else "سایت", fontSize = 13.sp)
                }
                Button(onClick = {
                    val bot = ui.siteInfo.botLink.ifBlank { "https://ble.ir/" }
                    openUrl(ctx, bot)
                }, modifier = Modifier.weight(1f)) {
                    Text(if (en) "Bale bot" else "ربات بله", fontSize = 13.sp)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun openUrl(ctx: Context, url: String) {
    try {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
    } catch (_: Exception) { }
}
