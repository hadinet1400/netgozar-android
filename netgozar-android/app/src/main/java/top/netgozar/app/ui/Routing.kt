package top.netgozar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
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
import top.netgozar.app.core.SiteRules

@Composable
fun RoutingScreen(ui: AppState.Ui) {
    var smart by remember { mutableStateOf(Prefs.routingMode != "global") }
    var irDirect by remember { mutableStateOf(Prefs.irDirect) }
    var siteInput by remember { mutableStateOf("") }
    var sites by remember { mutableStateOf(SiteRules.parse(Prefs.customSites)) }
    var autoSub by remember { mutableStateOf(Prefs.autoSubdomains) }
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

            NgCard(title = tr("سایت‌های من", "My sites")) {
                Text(
                    tr("لینک سایت را بزن؛ خودش دامنه و زیردامنه‌ها و دامنه‌های وابسته (CDN و ورود) را پیدا می‌کند تا کامل باز شود.",
                        "Paste a site link; the app finds its domain, subdomains and related CDN/login domains so it opens fully."),
                    fontSize = 11.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NgTextField(
                        value = siteInput,
                        onValueChange = { siteInput = it },
                        placeholder = tr("مثلاً instagram.com", "e.g. instagram.com"),
                        modifier = Modifier.weight(1f), mono = true, fontSize = 12.sp
                    )
                    Spacer(Modifier.width(8.dp))
                    MiniButton(tr("افزودن", "Add"), icon = Icons.Filled.Add) {
                        val ok = AppState.addSite(siteInput)
                        if (ok) {
                            sites = SiteRules.parse(Prefs.customSites)
                            siteInput = ""
                            AppState.toast(tr("سایت اضافه شد — دامنه‌های وابسته خودکار پیدا می‌شوند",
                                "Site added — related domains are discovered automatically"))
                        } else {
                            AppState.toast(tr("آدرس معتبر نیست یا از قبل اضافه شده",
                                "Invalid address or already added"))
                        }
                    }
                }
                if (sites.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    sites.forEach { d ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(d, fontSize = 12.sp, color = NG.Text, modifier = Modifier.weight(1f), maxLines = 1)
                            MiniButton(tr("حذف", "Remove"), tint = NG.Danger) {
                                AppState.removeSite(d)
                                sites = SiteRules.parse(Prefs.customSites)
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text(tr("هنوز سایتی اضافه نکردی. هر سایتی که باز نمی‌شود را همین‌جا اضافه کن.",
                        "No sites yet. Add any site that doesn't open right here."),
                        fontSize = 10.5.sp, color = NG.Faint)
                }
                Spacer(Modifier.height(10.dp))
                SwitchRowInline(
                    title = tr("زیردامنه‌ها خودکار دریافت شوند", "Auto-fetch subdomains"),
                    hint = tr("از گواهی‌های عمومی خوانده می‌شود؛ بدون اینترنت هم فهرست محلی کار می‌کند",
                        "Read from public certificates; local list still works offline"),
                    checked = autoSub
                ) {
                    autoSub = it
                    Prefs.autoSubdomains = it
                    if (it) AppState.refreshSiteSubdomains()
                }
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = tr("بروزرسانی دامنه‌های وابسته", "Refresh related domains"),
                    icon = Icons.Filled.Refresh, modifier = Modifier.fillMaxWidth()
                ) { AppState.refreshSiteSubdomains() }
            }
        }

        NgCard(title = tr("قوانین دلخواه", "Custom rules")) {
            Text(
                tr("هر خط یک قاعده: دامنه (مثل example.com یا domain:example.com) یا رنج IP (مثل 1.2.3.0/24).",
                    "One rule per line: a domain (example.com or domain:example.com) or an IP range (1.2.3.0/24)."),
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
