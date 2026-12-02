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
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Prefs
import top.netgozar.app.core.SanctionSites

/** صفحهٔ سایت‌های تحریمی: فهرست پایه + فهرست سایت + افزودن دستی + تست دسترسی */
@Composable
fun SanctionScreen(ui: AppState.Ui) {
    val en = Lang.isEn()
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(Prefs.sanctionMode) }
    var manual by remember { mutableStateOf("") }
    var page by remember { mutableStateOf(1) }
    // با تغییر جستجو یا دسته، از صفحهٔ اول شروع شود
    androidx.compose.runtime.LaunchedEffect(query, cat) { page = 1 }

    // فهرست پایه + فهرستی که از سایت آمده + دستی‌های کاربر (بدون تکرار)
    val list = (SanctionSites.all(Prefs.sanctionCustomList()) + ui.sanctionSiteList)
        .distinctBy { it.domain }
    val shown = list.filter { s ->
        (cat.isBlank() || s.cat == cat) && (
            query.isBlank() ||
                s.nameFa.contains(query, true) || s.nameEn.contains(query, true) ||
                s.domain.contains(query, true)
            )
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        NgCard(title = tr("از تونل عبور کنند", "Route through the tunnel"), icon = Icons.Filled.Public) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        tr("سایت‌های زیر همیشه از پروکسی باز می‌شوند",
                            "The sites below always open through the proxy"),
                        fontSize = 11.5.sp, color = NG.Muted
                    )
                }
                androidx.compose.material3.Switch(
                    checked = mode,
                    onCheckedChange = { mode = it; Prefs.sanctionMode = it },
                    colors = androidx.compose.material3.SwitchDefaults.colors(
                        checkedThumbColor = NG.OnAccent, checkedTrackColor = NG.Teal
                    )
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    if (ui.sanctionChecking) tr("در حال بررسی…", "Checking…") else tr("تست دسترسی", "Test access"),
                    modifier = Modifier.weight(1f),
                    enabled = !ui.sanctionChecking
                ) { AppState.checkSanction(shown.map { it.domain }) }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(
                    tr("بررسی همهٔ ${list.size} سایت", "Check all ${list.size} sites"),
                    modifier = Modifier.weight(1f),
                    enabled = !ui.sanctionChecking
                ) { AppState.checkSanction(list.map { it.domain }) }
                GhostButton(tr("بروزرسانی از سایت", "Refresh from site"), modifier = Modifier.weight(1f)) {
                    AppState.loadSanctionSites()
                }
            }
            if (ui.sanctionChecking) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = NG.Teal, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr("در حال بررسی سایت‌ها…", "Checking sites…"), fontSize = 11.sp, color = NG.Muted)
                }
            }
        }

        NgCard(title = tr("افزودن دستی", "Add manually")) {
            Text(
                tr("دامنه یا لینک را خط‌به‌خط اضافه کن؛ مثلاً chat.openai.com",
                    "Add a domain or link per line, e.g. chat.openai.com"),
                fontSize = 11.sp, color = NG.Faint
            )
            Spacer(Modifier.height(8.dp))
            NgTextField(
                value = manual,
                onValueChange = { manual = it },
                placeholder = tr("مثلاً example.com", "e.g. example.com"),
                mono = true
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(tr("افزودن", "Add"), modifier = Modifier.weight(1f)) {
                    val add = manual.split('\n', ',', ';').map { it.trim() }.filter { it.contains('.') }
                    if (add.isEmpty()) {
                        AppState.toast(tr("دامنهٔ معتبر وارد کن", "Enter a valid domain"))
                    } else {
                        Prefs.sanctionCustom = (Prefs.sanctionCustomList() + add).distinct().joinToString("\n")
                        manual = ""
                        AppState.toast(tr("اضافه شد — دوباره وصل شو", "Added — reconnect to apply"))
                    }
                }
                GhostButton(tr("پاک کردن دستی‌ها", "Clear custom"), modifier = Modifier.weight(1f)) {
                    Prefs.sanctionCustom = ""
                    AppState.toast(tr("پاک شد", "Cleared"))
                }
            }
        }

        NgCard(title = tr("جستجو و دسته", "Search and category")) {
            NgTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = tr("جستجوی سایت…", "Search sites…"),
                fontSize = 12.5.sp
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(tr("همه", "All"), cat.isBlank()) { cat = "" }
                Chip(tr("شبکه‌ها", "Social"), cat == "social") { cat = "social" }
                Chip(tr("هوش مصنوعی", "AI"), cat == "ai") { cat = "ai" }
                Chip(tr("توسعه", "Dev"), cat == "dev") { cat = "dev" }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(tr("استریم", "Stream"), cat == "stream") { cat = "stream" }
                Chip(tr("بازی", "Game"), cat == "game") { cat = "game" }
                Chip(tr("پرداخت", "Pay"), cat == "pay") { cat = "pay" }
                Chip(tr("ابزار", "Tools"), cat == "work") { cat = "work" }
            }
        }

        // صفحه‌بندی: هر صفحه ۲۰ سایت، چون فهرست بلند است
        val pageSize = 20
        val pageCount = if (shown.isEmpty()) 1 else (shown.size + pageSize - 1) / pageSize
        if (page > pageCount) page = pageCount
        val pageItems = shown.drop((page - 1) * pageSize).take(pageSize)

        NgCard(title = tr("${shown.size} سایت · صفحهٔ $page از $pageCount",
            "${shown.size} sites · page $page of $pageCount")) {
            pageItems.forEach { s ->
                val status = ui.sanctionStatus[s.domain]
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Dot(
                        when (status) {
                            true -> NG.Ok
                            false -> NG.Danger
                            null -> NG.Faint
                        }
                    )
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (en) s.nameEn else s.nameFa, fontSize = 12.5.sp, color = NG.Text)
                        Text(s.domain, fontSize = 10.5.sp, color = NG.Faint)
                    }
                    when (status) {
                        true -> Text(tr("باز", "open"), fontSize = 10.5.sp, color = NG.Ok, fontWeight = FontWeight.Bold)
                        false -> Text(tr("بسته", "blocked"), fontSize = 10.5.sp, color = NG.Danger, fontWeight = FontWeight.Bold)
                        null -> Text("—", fontSize = 10.5.sp, color = NG.Faint)
                    }
                }
            }
            if (pageCount > 1) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniButton(tr("قبلی", "Previous"), null, if (page > 1) NG.Teal else NG.Faint) {
                        if (page > 1) page--
                    }
                    Spacer(Modifier.weight(1f))
                    MiniButton(tr("بعدی", "Next"), null, if (page < pageCount) NG.Teal else NG.Faint) {
                        if (page < pageCount) page++
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Chip(text: String, active: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        Modifier
            .clip(shape)
            .background(if (active) NG.Teal.copy(alpha = 0.16f) else NG.Surface2)
            .border(1.dp, if (active) NG.Teal.copy(alpha = 0.5f) else NG.Line2, shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text, fontSize = 10.5.sp,
            color = if (active) NG.Teal else NG.Muted,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
        )
    }
}
