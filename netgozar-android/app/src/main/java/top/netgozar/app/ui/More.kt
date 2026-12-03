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
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Prefs

@Composable
fun MoreScreen(ui: AppState.Ui, onOpen: (Page) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        // ---- تم روشن/تیره: بالای «بیشتر» ----
        ThemeSwitchCard()

        // ---- حمایت مالی ----
        DonateCard(ui)

        NgCard(title = tr("تنظیمات اتصال", "Connection settings")) {
            MoreRow(Icons.Filled.Dns, tr("DNS", "DNS"),
                tr("انتخاب سرور DNS و نوع استفاده", "Choose DNS servers and how they are used")) {
                onOpen(Page.DNS)
            }
            MoreRow(Icons.Filled.Route, tr("مسیریابی", "Routing"),
                tr("هوشمند، سراسری و قوانین دلخواه", "Smart, global and custom rules")) {
                onOpen(Page.ROUTING)
            }
            MoreRow(Icons.Filled.SportsEsports, tr("حالت بازی", "Game mode"),
                tr("پینگ پایین‌تر برای بازی‌ها", "Lower ping for games")) {
                onOpen(Page.GAME)
            }
            MoreRow(Icons.Filled.Folder, tr("گروه‌ها", "Groups"),
                tr("${ui.groups.size} گروه · ${ui.servers.size} سرور — تست پینگ گروهی، اتصال به سریع‌ترین و جابه‌جایی",
                    "${ui.groups.size} groups · ${ui.servers.size} servers — group ping, fastest and move")) {
                onOpen(Page.GROUPS)
            }
            MoreRow(Icons.Filled.Public, tr("سایت‌های تحریمی", "Blocked sites"),
                tr("فهرست آماده، افزودن دستی و تست دسترسی", "Built-in list, add your own and test access")) {
                onOpen(Page.SANCTION)
            }
            MoreRow(Icons.Filled.Apps, tr("انتخاب برنامه‌ها", "Choose apps"),
                tr("فقط برنامه‌های دلخواه از تونل عبور کنند", "Only chosen apps use the tunnel")) {
                onOpen(Page.APPS)
            }
            MoreRow(Icons.Filled.Public, tr("سایت‌های من", "My sites"),
                tr("افزودن سایت با عنوان و دستهٔ دلخواه", "Add sites with your own title and category")) {
                onOpen(Page.SANCTION)
            }
        }

        NgCard(title = tr("ابزارها", "Tools")) {
            MoreRow(Icons.Filled.BugReport, tr("عیب‌یابی", "Diagnostics"),
                tr("بررسی مرحله‌به‌مرحلهٔ ارتباط", "Step-by-step connection check")) {
                onOpen(Page.TOOLS)
            }
            MoreRow(Icons.Filled.Article, tr("گزارش‌ها", "Logs"),
                tr("آخرین رویدادهای برنامه", "Recent app events")) {
                onOpen(Page.LOGS)
            }
            MoreRow(Icons.Filled.Notifications, tr("اعلان‌ها", "Notices"),
                if (ui.unread > 0) tr("${ui.unread} خوانده‌نشده", "${ui.unread} unread") else tr("همه خوانده شده", "All read")) {
                onOpen(Page.NOTICES)
            }
        }

        NgCard(title = tr("برنامه", "App")) {
            MoreRow(Icons.Filled.Settings, tr("تنظیمات", "Settings"),
                tr("زبان، اتصال خودکار و امنیت", "Language, auto-connect and security")) {
                onOpen(Page.SETTINGS)
            }
            MoreRow(Icons.Filled.Info, tr("درباره و بروزرسانی", "About & update"),
                tr("نسخه، هستهٔ اتصال و بروزرسانی", "Version, core and updates")) {
                onOpen(Page.ABOUT)
            }
            MoreRow(Icons.Filled.PrivacyTip, tr("اطلاعات حقوقی", "Legal"),
                tr("حریم خصوصی، شرایط استفاده و امنیت", "Privacy, terms and security")) {
                onOpen(Page.LEGAL)
            }
            MoreRow(Icons.Filled.SmartToy, tr("پشتیبانی و تیکت", "Support & tickets"),
                tr("پیام بفرست و پاسخ را ببین", "Send a message and see the reply")) {
                onOpen(Page.SUPPORT)
            }
            MoreRow(Icons.Filled.MenuBook, tr("راهنمای برنامه", "App guide"),
                tr("توضیح همهٔ دکمه‌ها و قابلیت‌ها", "Every button and feature explained")) {
                onOpen(Page.HELP)
            }
        }

        Spacer(Modifier.height(18.dp))
    }
}

/** تغییر سریع تم از بالای «بیشتر» */
@Composable
private fun ThemeSwitchCard() {
    var mode by remember { mutableStateOf(Prefs.themeMode) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    NgCard(title = tr("تم برنامه", "App theme"), icon = Icons.Filled.Settings) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple("system", tr("سیستم", "System"), "A"),
                Triple("light", tr("روشن", "Light"), "☀"),
                Triple("dark", tr("تیره", "Dark"), "☾")
            ).forEach { (id, label, symbol) ->
                val on = mode == id
                val shape = RoundedCornerShape(12.dp)
                Row(
                    Modifier.weight(1f)
                        .clip(shape)
                        .background(if (on) NG.Teal.copy(alpha = 0.18f) else NG.Glass)
                        .border(1.dp, if (on) NG.Teal.copy(alpha = 0.45f) else NG.Line2, shape)
                        .clickable {
                            mode = id
                            Prefs.themeMode = id
                            NgThemeState.mode = id
                            (ctx as? android.app.Activity)?.recreate()
                        }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(symbol, fontSize = 13.sp, color = if (on) NG.Teal else NG.Faint)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
                        color = if (on) NG.Warm else NG.Muted, maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(NG.Surface2.copy(alpha = 0.9f), NG.Surface.copy(alpha = 0.6f))))
            .border(1.dp, NG.Line, shape)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(NG.Teal.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = NG.Teal, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NG.Text)
            Text(subtitle, fontSize = 11.sp, color = NG.Muted, maxLines = 1)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = NG.Faint,
            modifier = Modifier.size(18.dp))
    }
}
