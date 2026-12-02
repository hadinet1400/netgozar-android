package top.netgozar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.MySite
import top.netgozar.app.core.Prefs
import top.netgozar.app.core.SanctionSites

/** صفحهٔ سایت‌های تحریمی: فهرست پایه + سایت‌های من + افزودن دستی + تست دسترسی */
@Composable
fun SanctionScreen(ui: AppState.Ui) {
    val en = Lang.isEn()
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(Prefs.sanctionMode) }
    var manual by remember { mutableStateOf("") }
    var page by remember { mutableStateOf(1) }

    // ---- سایت‌های من ----
    var myDomain by remember { mutableStateOf("") }
    var myTitle by remember { mutableStateOf("") }
    var myCat by remember { mutableStateOf("") }
    var newCat by remember { mutableStateOf("") }
    var catMenu by remember { mutableStateOf(false) }
    var onlyMine by remember { mutableStateOf(false) }
    var mySites by remember { mutableStateOf(Prefs.mySites()) }
    var myCats by remember { mutableStateOf(Prefs.siteCats()) }

    // با تغییر جستجو یا دسته، از صفحهٔ اول شروع شود
    LaunchedEffect(query, cat, onlyMine) { page = 1 }

    // فهرست پایه + فهرستی که از سایت آمده + دستی‌های کاربر (بدون تکرار)
    val baseList = (SanctionSites.all(Prefs.sanctionCustomList()) + ui.sanctionSiteList)
        .distinctBy { it.domain }
    val allCats = (SanctionSites.categories.map { it.first } + myCats).distinct()
    val myDomainSet = mySites.map { it.domain }.toSet()
    val shown = baseList.filter { s ->
        (!onlyMine || myDomainSet.contains(s.domain)) &&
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
                    tr("بررسی همهٔ ${baseList.size} سایت", "Check all ${baseList.size} sites"),
                    modifier = Modifier.weight(1f),
                    enabled = !ui.sanctionChecking
                ) { AppState.checkSanction(baseList.map { it.domain }) }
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

        // ---- سایت‌های من: عنوان فارسی + دستهٔ دلخواه ----
        NgCard(title = tr("سایت‌های من", "My sites"), icon = Icons.Filled.Add) {
            Text(
                tr("سایتی که می‌خواهی باز شود را با یک عنوان فارسی و دسته اضافه کن. اگر دسته‌ات نبود، خودت بساز.",
                    "Add a site you want unblocked, with a Persian title and a category. If the category is missing, create it."),
                fontSize = 11.sp, color = NG.Faint
            )
            Spacer(Modifier.height(9.dp))
            NgTextField(
                value = myDomain,
                onValueChange = { myDomain = it },
                placeholder = tr("آدرس سایت، مثلاً chat.openai.com", "Site address, e.g. chat.openai.com"),
                mono = true, fontSize = 11.5.sp
            )
            Spacer(Modifier.height(7.dp))
            NgTextField(
                value = myTitle,
                onValueChange = { myTitle = it },
                placeholder = tr("عنوان فارسی، مثلاً «چت‌جی‌پی‌تی»", "Persian title, e.g. ChatGPT"),
                fontSize = 11.5.sp
            )
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // انتخاب دستهٔ موجود
                Box(Modifier.weight(1f)) {
                    val label = myCat.ifBlank { tr("انتخاب دسته", "Choose a category") }
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(NG.Void.copy(alpha = 0.55f))
                            .border(1.dp, NG.Line2, RoundedCornerShape(11.dp))
                            .clickable { catMenu = true }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            label, fontSize = 12.sp,
                            color = if (myCat.isBlank()) NG.Faint else NG.Text,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text("▾", fontSize = 12.sp, color = NG.Muted)
                    }
                    DropdownMenu(
                        expanded = catMenu,
                        onDismissRequest = { catMenu = false },
                        containerColor = NG.Surface3
                    ) {
                        allCats.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(siteCatLabel(c, en), color = NG.Text, fontSize = 12.5.sp) },
                                onClick = { myCat = c; catMenu = false }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(tr("بدون دسته", "No category"), color = NG.Muted, fontSize = 12.5.sp) },
                            onClick = { myCat = ""; catMenu = false }
                        )
                    }
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    NgTextField(
                        value = newCat,
                        onValueChange = { newCat = it },
                        placeholder = tr("دستهٔ جدید، مثلاً «دانلود»", "New category, e.g. Downloads"),
                        fontSize = 11.5.sp
                    )
                }
                Spacer(Modifier.width(7.dp))
                MiniButton(tr("ساخت دسته", "Add category"), null, NG.Teal) {
                    val n = newCat.trim()
                    if (n.isEmpty()) {
                        AppState.toast(tr("نام دسته را بنویس", "Type a category name"))
                    } else {
                        Prefs.addSiteCat(n)
                        myCats = Prefs.siteCats()
                        myCat = n
                        newCat = ""
                        AppState.toast(tr("دسته ساخته شد", "Category created"))
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
            PrimaryButton(
                text = tr("افزودن سایت", "Add site"),
                modifier = Modifier.fillMaxWidth(),
                enabled = myDomain.isNotBlank()
            ) {
                val d = myDomain.trim().removePrefix("https://").removePrefix("http://").substringBefore('/')
                if (!d.contains('.')) {
                    AppState.toast(tr("آدرس معتبر بزن", "Enter a valid address"))
                } else {
                    Prefs.addMySite(d, myTitle.ifBlank { d }, myCat)
                    mySites = Prefs.mySites()
                    myCats = Prefs.siteCats()
                    myDomain = ""; myTitle = ""; myCat = ""
                    AppState.toast(tr("اضافه شد — دوباره وصل شو", "Added — reconnect to apply"))
                }
            }

            if (mySites.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                HLine()
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("${mySites.size} سایت اضافه‌شده", "${mySites.size} added sites"),
                    fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NG.Muted
                )
                Spacer(Modifier.height(4.dp))
                mySites.forEach { m ->
                    val status = ui.sanctionStatus[m.domain]
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Dot(
                            when (status) {
                                true -> NG.Ok
                                false -> NG.Danger
                                null -> NG.Faint
                            }, 7.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.title, fontSize = 12.sp, color = NG.Text, fontWeight = FontWeight.Medium, maxLines = 1)
                            Text(
                                m.domain + if (m.cat.isNotBlank()) "  ·  " + siteCatLabel(m.cat, en) else "",
                                fontSize = 10.sp, color = NG.Faint, maxLines = 1
                            )
                        }
                        when (status) {
                            true -> Text(tr("باز", "open"), fontSize = 10.sp, color = NG.Ok, fontWeight = FontWeight.Bold)
                            false -> Text(tr("بسته", "blocked"), fontSize = 10.sp, color = NG.Danger, fontWeight = FontWeight.Bold)
                            null -> {}
                        }
                        Spacer(Modifier.width(6.dp))
                        Box(
                            Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).clickable {
                                Prefs.removeMySite(m.domain)
                                mySites = Prefs.mySites()
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Delete, null, tint = NG.Danger, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }

            if (myCats.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(tr("دسته‌های من", "My categories"), fontSize = 10.5.sp, color = NG.Faint)
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    myCats.forEach { c ->
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(NG.Surface2)
                                .border(1.dp, NG.Line2, RoundedCornerShape(9.dp))
                                .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(c, fontSize = 10.sp, color = NG.Muted, maxLines = 1)
                            Spacer(Modifier.width(4.dp))
                            Box(
                                Modifier.size(15.dp).clip(RoundedCornerShape(5.dp)).clickable {
                                    Prefs.removeSiteCat(c)
                                    myCats = Prefs.siteCats()
                                },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("×", fontSize = 11.sp, color = NG.Faint)
                            }
                        }
                    }
                }
            }
        }

        NgCard(title = tr("افزودن دستی سریع", "Quick add")) {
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
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Chip(tr("همه", "All"), cat.isBlank() && !onlyMine) { cat = ""; onlyMine = false }
                Chip(tr("سایت‌های من", "My sites"), onlyMine) { onlyMine = !onlyMine }
                allCats.forEach { c ->
                    Chip(siteCatLabel(c, en), cat == c && !onlyMine) { cat = c; onlyMine = false }
                }
            }
        }

        // صفحه‌بندی: هر صفحه ۲۰ سایت، چون فهرست بلند است
        val pageSize = 20
        val pageCount = if (shown.isEmpty()) 1 else (shown.size + pageSize - 1) / pageSize
        if (page > pageCount) page = pageCount
        val pageItems = shown.drop((page - 1) * pageSize).take(pageSize)

        NgCard(title = tr("${shown.size} سایت · صفحهٔ $page از $pageCount",
            "${shown.size} sites · page $page of $pageCount")) {
            if (shown.isEmpty()) {
                Text(tr("سایتی با این فیلتر نیست.", "No site matches this filter."), fontSize = 11.5.sp, color = NG.Faint)
            }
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
                        Text(
                            if (en) s.nameEn else s.nameFa,
                            fontSize = 12.5.sp, color = NG.Text,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            s.domain + "  ·  " + siteCatLabel(s.cat, en),
                            fontSize = 10.5.sp, color = NG.Faint, maxLines = 1
                        )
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

/** برچسب فارسی دسته؛ دسته‌های ساختهٔ کاربر همان نام خودشان را دارند */
private fun siteCatLabel(id: String, en: Boolean): String {
    val known = SanctionSites.categories.firstOrNull { it.first == id }
    return known?.second ?: id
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
