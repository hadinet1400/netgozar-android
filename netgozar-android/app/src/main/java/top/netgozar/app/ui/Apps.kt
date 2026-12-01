package top.netgozar.app.ui

import android.content.pm.PackageManager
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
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

/** یک برنامهٔ نصب‌شده برای انتخاب در حالت «فقط برنامه‌های انتخابی» */
data class AppEntry(val pkg: String, val label: String)

fun installedApps(): List<AppEntry> {
    val ctx = AppState.context() ?: return emptyList()
    val pm = ctx.packageManager
    val intent = android.content.Intent(android.content.Intent.ACTION_MAIN)
        .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
    val list = try {
        pm.queryIntentActivities(intent, 0)
    } catch (_: Exception) {
        emptyList()
    }
    return list.mapNotNull { ri ->
        val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
        if (pkg == ctx.packageName) return@mapNotNull null
        val label = try { ri.loadLabel(pm).toString() } catch (_: Exception) { pkg }
        AppEntry(pkg, label)
    }.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
}

/**
 * انتخاب برنامه‌ها: اگر هیچ‌کدام انتخاب نشود همهٔ برنامه‌ها از تونل عبور می‌کنند؛
 * اگر چند برنامه انتخاب شود فقط همان‌ها از تونل می‌روند.
 */
@Composable
fun AppsScreen() {
    val en = Lang.isEn()
    var selected by remember { mutableStateOf(Prefs.allowedApps) }
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf(emptyList<AppEntry>()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        apps = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { installedApps() }
    }
    val shown = apps.filter {
        query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true)
    }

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
            Spacer(Modifier.height(8.dp))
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
            NgTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = tr("جستجوی برنامه…", "Search apps…"),
                fontSize = 12.5.sp
            )
        }
        Spacer(Modifier.height(8.dp))

        if (apps.isEmpty()) {
            EmptyBox(
                if (en) "No installed apps were found."
                else "برنامه‌ای پیدا نشد."
            )
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(shown, key = { it.pkg }) { app ->
                    val checked = selected.contains(app.pkg)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(NG.Surface)
                            .border(1.dp, NG.Line2, RoundedCornerShape(11.dp))
                            .clickable {
                                selected = if (checked) selected - app.pkg else selected + app.pkg
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                selected = if (checked) selected - app.pkg else selected + app.pkg
                            },
                            colors = CheckboxDefaults.colors(checkedColor = NG.Teal, uncheckedColor = NG.Muted)
                        )
                        Spacer(Modifier.width(4.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontSize = 12.5.sp, color = NG.Text, fontWeight = FontWeight.Medium)
                            Text(app.pkg, fontSize = 10.sp, color = NG.Faint)
                        }
                    }
                }
            }
        }
    }
}
