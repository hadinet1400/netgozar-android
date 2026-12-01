package top.netgozar.app.ui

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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Prefs
import top.netgozar.app.core.RoutingPresets

@Composable
fun RoutingScreen(ui: AppState.Ui) {
    var smart by remember { mutableStateOf(Prefs.routingMode != "global") }
    var irDirect by remember { mutableStateOf(Prefs.irDirect) }
    var tg by remember { mutableStateOf(Prefs.presetTelegram) }
    var yt by remember { mutableStateOf(Prefs.presetYoutube) }
    var ig by remember { mutableStateOf(Prefs.presetInstagram) }
    var ads by remember { mutableStateOf(Prefs.presetAds) }
    var rulesDirect by remember { mutableStateOf(Prefs.rulesDirect) }
    var rulesProxy by remember { mutableStateOf(Prefs.rulesProxy) }
    var rulesBlock by remember { mutableStateOf(Prefs.rulesBlock) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        NgCard(title = tr("حالت مسیریابی", "Routing mode"), icon = Icons.Filled.Route) {
            ModeRow(
                title = tr("هوشمند (پیشنهادی)", "Smart (recommended)"),
                hint = tr("سایت‌های ایرانی مستقیم، بقیه از تونل",
                    "Iranian sites direct, everything else through the tunnel"),
                selected = smart
            ) {
                smart = true
                Prefs.routingMode = "smart"
            }
            Spacer(Modifier.height(7.dp))
            ModeRow(
                title = tr("سراسری", "Global"),
                hint = tr("همهٔ ترافیک از تونل عبور می‌کند", "All traffic goes through the tunnel"),
                selected = !smart
            ) {
                smart = false
                Prefs.routingMode = "global"
            }
        }

        if (smart) {
            NgCard(title = tr("سایت‌های ایرانی", "Iranian sites")) {
                SwitchRowInline(
                    title = tr("دامنه‌های .ir مستقیم بروند", ".ir domains go direct"),
                    hint = tr("سرعت سایت‌های داخلی بیشتر می‌شود", "Faster local sites"),
                    checked = irDirect
                ) { irDirect = it; Prefs.irDirect = it }
            }

            NgCard(title = tr("پریست‌ها", "Presets")) {
                Text(
                    tr("این سرویس‌ها همیشه از تونل عبور می‌کنند.",
                        "These services always go through the tunnel."),
                    fontSize = 11.sp, color = NG.Muted
                )
                Spacer(Modifier.height(8.dp))
                PresetRow(tr("تلگرام", "Telegram"), RoutingPresets.telegram.size, tg) { tg = it; Prefs.presetTelegram = it }
                PresetRow(tr("یوتیوب", "YouTube"), RoutingPresets.youtube.size, yt) { yt = it; Prefs.presetYoutube = it }
                PresetRow(tr("اینستاگرام", "Instagram"), RoutingPresets.instagram.size, ig) { ig = it; Prefs.presetInstagram = it }
                PresetRow(tr("مسدودسازی تبلیغات", "Block ads"), RoutingPresets.ads.size, ads) { ads = it; Prefs.presetAds = it }
            }
        }

        NgCard(title = tr("قوانین دلخواه", "Custom rules")) {
            Text(
                tr("هر خط یک قاعده: دامنه (مثل example.com یا domain:example.com)، رنج IP (مثل 1.2.3.0/24) یا geosite:name.",
                    "One rule per line: a domain (example.com or domain:example.com), an IP range (1.2.3.0/24) or geosite:name."),
                fontSize = 10.5.sp, color = NG.Faint
            )
            Spacer(Modifier.height(10.dp))
            RuleField(tr("مستقیم (بدون تونل)", "Direct (no tunnel)"), rulesDirect) {
                rulesDirect = it; Prefs.rulesDirect = it
            }
            Spacer(Modifier.height(10.dp))
            RuleField(tr("از تونل", "Through tunnel"), rulesProxy) {
                rulesProxy = it; Prefs.rulesProxy = it
            }
            Spacer(Modifier.height(10.dp))
            RuleField(tr("مسدود", "Blocked"), rulesBlock) {
                rulesBlock = it; Prefs.rulesBlock = it
            }
        }

        PrimaryButton(
            tr("ذخیره و اتصال دوباره", "Save & reconnect"),
            icon = Icons.Filled.Check,
            modifier = Modifier.fillMaxWidth()
        ) {
            AppState.toast(tr("ذخیره شد — اتصال را دوباره برقرار کن", "Saved — reconnect to apply"))
        }

        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun PresetRow(title: String, count: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onChange,
            colors = CheckboxDefaults.colors(
                checkedColor = NG.Teal, uncheckedColor = NG.Line3, checkmarkColor = NG.OnAccent
            )
        )
        Spacer(Modifier.width(4.dp))
        Text(title, fontSize = 12.5.sp, color = NG.Text, modifier = Modifier.weight(1f))
        NgTag("$count", NG.Muted)
    }
}

@Composable
private fun RuleField(label: String, value: String, onChange: (String) -> Unit) {
    Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = NG.Muted)
    Spacer(Modifier.height(5.dp))
    NgTextField(
        value = value,
        onValueChange = onChange,
        placeholder = tr("هر خط یک قاعده", "One rule per line"),
        singleLine = false, minLines = 3, mono = true, fontSize = 11.sp
    )
}

@Composable
fun SwitchRowInline(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = NG.Text)
            Text(hint, fontSize = 10.5.sp, color = NG.Muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = NG.OnAccent, checkedTrackColor = NG.Teal,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = NG.Muted,
                uncheckedTrackColor = Color(0xFF78B4E1).copy(alpha = 0.18f),
                uncheckedBorderColor = NG.Line2
            )
        )
    }
}
