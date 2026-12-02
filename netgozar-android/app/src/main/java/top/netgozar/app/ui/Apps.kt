package top.netgozar.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Prefs

/** یک برنامهٔ نصب‌شده برای انتخاب در حالت «فقط برنامه‌های انتخابی» */
data class AppEntry(val pkg: String, val label: String, val icon: Bitmap?)

/**
 * کش فهرست برنامه‌ها.
 *
 * خواندن آیکون همهٔ برنامه‌ها گران است؛ یک بار انجام می‌شود و نتیجه
 * در حافظه می‌ماند تا بار بعد فهرست فوری باز شود. آیکون‌ها به ۹۶ پیکسل
 * کوچک می‌شوند تا حافظهٔ برنامه بالا نرود و برنامه کرش نکند.
 */
object AppsCache {
    @Volatile var list: List<AppEntry> = emptyList()
    @Volatile var loading = false
    private const val ICON_PX = 96

    fun ensureLoaded() {
        if (list.isNotEmpty() || loading) return
        loading = true
    }

    fun load(): List<AppEntry> {
        if (list.isNotEmpty()) return list
        val ctx = AppState.context() ?: return emptyList()
        val pm = ctx.packageManager
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        val found = try { pm.queryIntentActivities(intent, 0) } catch (_: Exception) { emptyList() }
        val out = ArrayList<AppEntry>(found.size)
        for (ri in found) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == ctx.packageName) continue
            val label = try { ri.loadLabel(pm).toString() } catch (_: Exception) { pkg }
            val bmp = try {
                val d = ri.loadIcon(pm)
                val w = if (d.intrinsicWidth > 0) d.intrinsicWidth else ICON_PX
                val h = if (d.intrinsicHeight > 0) d.intrinsicHeight else ICON_PX
                val b = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
                val c = Canvas(b)
                d.setBounds(0, 0, ICON_PX, ICON_PX)
                d.draw(c)
                b
            } catch (_: Throwable) { null }
            out.add(AppEntry(pkg, label, bmp))
        }
        val sorted = out.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
        list = sorted
        loading = false
        return sorted
    }
}

/** فهرست برنامه‌های نصب‌شده (سازگاری با فراخوانی قبلی) */
fun installedApps(): List<AppEntry> = AppsCache.load()

/**
 * انتخاب برنامه‌ها: اگر هیچ‌کدام انتخاب نشود همهٔ برنامه‌ها از تونل عبور می‌کنند؛
 * اگر چند برنامه انتخاب شود فقط همان‌ها از تونل می‌روند.
 * برنامه‌های تیک‌خورده همیشه بالای فهرست می‌آیند.
 */
@Composable
fun AppsScreen() {
    val en = Lang.isEn()
    var selected by remember { mutableStateOf(Prefs.allowedApps) }
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf(AppsCache.list) }
    var loading by remember { mutableStateOf(AppsCache.list.isEmpty()) }

    LaunchedEffect(Unit) {
        if (AppsCache.list.isNotEmpty()) {
            apps = AppsCache.list
            loading = false
            return@LaunchedEffect
        }
        loading = true
        apps = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { AppsCache.load() }
        loading = false
    }

    fun toggle(pkg: String) {
        selected = if (selected.contains(pkg)) selected - pkg else selected + pkg
        Prefs.allowedApps = selected
    }

    // جستجو + برنامه‌های انتخاب‌شده اول، بعد بقیه بر اساس نام
    val shown = apps
        .filter { query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true) }
        .sortedWith(compareBy({ !selected.contains(it.pkg) }, { it.label.lowercase() }))
    val chosen = apps.filter { selected.contains(it.pkg) }.sortedBy { it.label.lowercase() }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))
        NgCard(title = tr("برنامه‌های انتخابی", "Selected apps"), icon = Icons.Filled.Apps) {
            Text(
                if (selected.isEmpty())
                    tr("همهٔ برنامه‌ها از تونل عبور می‌کنند. برای محدود کردن، برنامه‌ها را تیک بزن.",
                        "All apps go through the tunnel. Tick apps to limit it.")
                else
                    tr("فقط ${selected.size} برنامهٔ تیک‌خورده از تونل عبور می‌کنند.",
                        "Only the ${selected.size} ticked apps go through the tunnel."),
                fontSize = 11.5.sp, color = NG.Muted
            )

            // فهرست برنامه‌های انتخاب‌شده، به‌صورت چیپ با حذف سریع
            if (chosen.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    chosen.forEach { app ->
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .background(NG.Teal.copy(alpha = 0.14f))
                                .border(1.dp, NG.Teal.copy(alpha = 0.40f), CircleShape)
                                .padding(start = 8.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                app.label, fontSize = 10.5.sp, color = NG.Teal,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(96.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Box(
                                Modifier.size(16.dp).clip(CircleShape).clickable { toggle(app.pkg) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Close, null, tint = NG.Teal, modifier = Modifier.size(11.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(tr("ذخیره و اتصال", "Save & connect"), modifier = Modifier.weight(1f)) {
                    Prefs.allowedApps = selected
                    AppState.toast(tr("ذخیره شد — دوباره وصل شو", "Saved — reconnect to apply"))
                }
                GhostButton(tr("همه", "All"), modifier = Modifier.weight(1f)) {
                    selected = emptySet()
                    Prefs.allowedApps = emptySet()
                    AppState.toast(tr("همهٔ برنامه‌ها انتخاب شدند", "All apps selected"))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniButton(tr("انتخاب همه", "Select all"), null, NG.Teal) {
                    selected = shown.map { it.pkg }.toSet()
                    Prefs.allowedApps = selected
                }
                MiniButton(tr("هیچ‌کدام", "Select none"), null, NG.Muted) {
                    selected = emptySet()
                    Prefs.allowedApps = emptySet()
                }
                MiniButton(tr("معکوس", "Invert"), null, NG.Muted) {
                    val set = selected.toMutableSet()
                    shown.forEach { if (!set.add(it.pkg)) set.remove(it.pkg) }
                    selected = set
                    Prefs.allowedApps = selected
                }
            }
            Spacer(Modifier.height(8.dp))
            NgTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = tr("جستجوی برنامه…", "Search apps…"),
                fontSize = 12.5.sp
            )
        }
        Spacer(Modifier.height(8.dp))

        when {
            loading -> {
                // حالت بارگذاری، جدا از «چیزی پیدا نشد»
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = NG.Teal, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(tr("در حال بارگذاری برنامه‌ها…", "Loading apps…"), fontSize = 12.sp, color = NG.Muted)
                }
            }
            apps.isEmpty() -> {
                EmptyBox(if (en) "No installed apps were found." else "برنامه‌ای روی گوشی پیدا نشد.")
            }
            shown.isEmpty() -> {
                EmptyBox(
                    if (en) "No app matches this search." else "برنامه‌ای با این جستجو پیدا نشد."
                )
            }
            else -> {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Search, null, tint = NG.Faint, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        if (selected.isEmpty())
                            tr("${shown.size} برنامه", "${shown.size} apps")
                        else tr("${selected.size} انتخاب‌شده · ${shown.size} برنامه", "${selected.size} selected · ${shown.size} apps"),
                        fontSize = 10.5.sp, color = NG.Faint
                    )
                }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 18.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(shown, key = { it.pkg }) { app ->
                        val checked = selected.contains(app.pkg)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (checked) NG.Teal.copy(alpha = 0.10f) else NG.Surface)
                                .border(
                                    1.dp,
                                    if (checked) NG.Teal.copy(alpha = 0.45f) else NG.Line2,
                                    RoundedCornerShape(11.dp)
                                )
                                .clickable { toggle(app.pkg) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.Checkbox(
                                checked = checked,
                                onCheckedChange = { toggle(app.pkg) },
                                colors = androidx.compose.material3.CheckboxDefaults.colors(
                                    checkedColor = NG.Teal, uncheckedColor = NG.Muted
                                )
                            )
                            Spacer(Modifier.width(2.dp))
                            val icon = app.icon
                            if (icon != null) {
                                Image(
                                    bitmap = icon.asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Box(
                                    Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                                        .background(NG.Surface3)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    app.label, fontSize = 12.5.sp,
                                    color = if (checked) NG.Text else NG.Text,
                                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text(app.pkg, fontSize = 10.sp, color = NG.Faint, maxLines = 1)
                            }
                            if (checked) {
                                NgTag(tr("انتخاب", "on"), NG.Teal)
                            }
                        }
                    }
                }
            }
        }
    }
}
