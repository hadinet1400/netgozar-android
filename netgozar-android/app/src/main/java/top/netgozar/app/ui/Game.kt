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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsEsports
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.netgozar.app.core.AppState
import top.netgozar.app.core.DnsCatalog
import top.netgozar.app.core.DnsPing
import top.netgozar.app.core.GameCatalog
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Prefs

@Composable
fun GameScreen(ui: AppState.Ui) {
    var enabled by remember { mutableStateOf(Prefs.gameMode) }
    var gameId by remember { mutableStateOf(Prefs.gameId) }
    var extra by remember { mutableStateOf(Prefs.gameExtra) }
    var dnsId by remember { mutableStateOf(Prefs.gameDnsId) }
    var pings by remember { mutableStateOf(mapOf<String, Long>()) }
    var checking by remember { mutableStateOf(false) }
    var installedIds by remember { mutableStateOf(emptySet<String>()) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val en = Lang.isEn()

    androidx.compose.runtime.LaunchedEffect(Unit) {
        installedIds = withContext(Dispatchers.IO) { GameCatalog.installed().map { it.id }.toSet() }
    }

    val installed = GameCatalog.all.filter { installedIds.contains(it.id) }
    val others = GameCatalog.all.filter { !installedIds.contains(it.id) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        NgCard(title = tr("حالت بازی", "Game mode"), icon = Icons.Filled.SportsEsports) {
            SwitchRowInline(
                title = if (enabled) tr("فعال است", "Enabled") else tr("غیرفعال است", "Disabled"),
                hint = tr("ترافیک بازی‌ها مستقیم می‌رود تا پینگ کم بماند",
                    "Game traffic goes direct so ping stays low"),
                checked = enabled
            ) { enabled = it; Prefs.gameMode = it }

            Spacer(Modifier.height(8.dp))
            Text(
                tr("نکته: اگر سرور بازی در ایران بسته باشد، حالت بازی می‌تواند اتصال را قطع کند؛ در آن صورت خاموشش کن.",
                    "Note: if the game blocks Iranian IPs, game mode may break it; turn it off then."),
                fontSize = 10.5.sp, color = NG.Faint
            )
        }

        // ---- بازی‌های نصب‌شده ----
        if (installed.isNotEmpty()) {
            NgCard(title = tr("بازی‌های این گوشی (${installed.size})", "Games on this phone (${installed.size})")) {
                installed.forEach { g ->
                    GameRow(
                        emoji = g.emoji,
                        name = g.en,
                        selected = gameId == g.id,
                        ping = pings[g.id],
                        onPing = {
                            scope.launch(Dispatchers.IO) {
                                val host = g.domains.firstOrNull()
                                    ?.removePrefix("domain:") ?: return@launch
                                val r = DnsPing.pingHost(host, 2500)
                                withContext(Dispatchers.Main) {
                                    pings = pings + (g.id to (if (r) 1L else -1L))
                                }
                            }
                        }
                    ) {
                        gameId = if (gameId == g.id) "" else g.id
                        Prefs.gameId = gameId
                    }
                }
            }
        }

        // ---- پینگ بازی‌ها ----
        NgCard(title = tr("تست پینگ بازی‌ها", "Game ping test")) {
            Text(
                tr("زمان پاسخ سرور بازی از مسیر فعلی اندازه‌گیری می‌شود؛ عدد کمتر یعنی بازی روان‌تر.",
                    "Measures how fast the game servers answer right now; lower is smoother."),
                fontSize = 10.5.sp, color = NG.Faint
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                if (checking) tr("در حال تست…", "Testing…") else tr("تست همهٔ بازی‌ها", "Test all games"),
                modifier = Modifier.fillMaxWidth(),
                enabled = !checking
            ) {
                checking = true
                scope.launch(Dispatchers.IO) {
                    val out = HashMap<String, Long>()
                    val list = (installed + others.take(8)).distinctBy { it.id }
                    try {
                        list.forEach { g ->
                            val host = g.domains.firstOrNull()?.removePrefix("domain:") ?: return@forEach
                            val ok = try { DnsPing.pingHost(host, 2500) } catch (_: Throwable) { false }
                            synchronized(out) { out[g.id] = if (ok) 1L else -1L }
                        }
                    } catch (_: Throwable) {
                    } finally {
                        // دکمه هیچ‌وقت در حالت «در حال تست» گیر نمی‌کند
                        withContext(Dispatchers.Main) {
                            pings = out
                            checking = false
                            val okCount = out.count { it.value > 0 }
                            AppState.toast(
                                if (en) "$okCount games answered" else "$okCount بازی پاسخ داد"
                            )
                        }
                    }
                }
            }
            if (pings.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                GameCatalog.all.filter { pings.containsKey(it.id) }.forEach { g ->
                    val v = pings[g.id] ?: 0L
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Dot(if (v > 0) NG.Ok else NG.Danger)
                        Spacer(Modifier.width(8.dp))
                        Text(g.en, fontSize = 12.sp, color = NG.Text, modifier = Modifier.weight(1f))
                        Text(
                            if (v > 0) tr("در دسترس", "reachable") else tr("بی‌پاسخ", "no reply"),
                            fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                            color = if (v > 0) NG.Ok else NG.Danger
                        )
                    }
                }
            }
        }

        // ---- DNS بازی ----
        NgCard(title = tr("DNS بازی", "Game DNS")) {
            Text(
                tr("DNS مناسب بازی پینگ را پایین می‌آورد. یکی را انتخاب کن و دکمهٔ پینگ را بزن.",
                    "A good DNS lowers game ping. Pick one and tap ping."),
                fontSize = 10.5.sp, color = NG.Faint
            )
            Spacer(Modifier.height(8.dp))
            DnsCatalog.all.filter { it.category == "gaming" || it.category == "sanction" }
                .take(10)
                .forEach { p ->
                    val sel = dnsId == p.id
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (sel) NG.Teal.copy(alpha = 0.12f) else NG.Surface2)
                            .border(1.dp, if (sel) NG.Teal.copy(alpha = 0.4f) else NG.Line2, RoundedCornerShape(11.dp))
                            .clickable {
                                dnsId = if (sel) "" else p.id
                                Prefs.gameDnsId = dnsId
                                if (dnsId.isNotEmpty()) {
                                    Prefs.dnsProviderId = dnsId
                                    Prefs.dnsPrimary = p.primary
                                    Prefs.dnsSecondary = p.secondary
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontSize = 12.sp, color = NG.Text, fontWeight = FontWeight.Bold)
                            Text(p.primary, fontSize = 10.sp, color = NG.Faint, style = Mono.copy(fontSize = 10.sp))
                        }
                        val ms = ui.dnsPings.firstOrNull { it.server == p.primary }
                        Text(
                            when {
                                ms == null -> tr("پینگ نشده", "not tested")
                                !ms.ok -> tr("بی‌پاسخ", "no reply")
                                else -> "${ms.ms} ms"
                            },
                            fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            color = when {
                                ms == null -> NG.Faint
                                !ms.ok -> NG.Danger
                                ms.ms < 80 -> NG.Ok
                                ms.ms < 180 -> NG.Amber
                                else -> NG.Muted
                            }
                        )
                    }
                }
            GhostButton(tr("تست پینگ این DNSها", "Ping these DNS servers"), modifier = Modifier.fillMaxWidth()) {
                AppState.pingDns(
                    DnsCatalog.all.filter { it.category == "gaming" || it.category == "sanction" }
                        .take(10).map { it.primary }
                )
            }
        }

        // ---- سایر بازی‌ها ----
        NgCard(title = tr("همهٔ بازی‌ها", "All games")) {
            val chunks = others.chunked(2)
            chunks.forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    pair.forEach { g ->
                        GameTile(
                            emoji = g.emoji,
                            name = g.en,
                            selected = gameId == g.id,
                            modifier = Modifier.weight(1f)
                        ) {
                            gameId = if (gameId == g.id) "" else g.id
                            Prefs.gameId = gameId
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        NgCard(title = tr("دامنه‌های دلخواه", "Custom domains")) {
            Text(
                tr("اگر بازی‌ات در فهرست نیست، دامنه‌هایش را خط‌به‌خط بنویس تا مستقیم بروند.",
                    "If your game is not listed, add its domains one per line to route them direct."),
                fontSize = 10.5.sp, color = NG.Faint
            )
            Spacer(Modifier.height(8.dp))
            NgTextField(
                value = extra,
                onValueChange = { extra = it; Prefs.gameExtra = it },
                placeholder = tr("مثلاً mygame.com", "e.g. mygame.com"),
                singleLine = false, minLines = 3, mono = true, fontSize = 11.sp
            )
        }

        PrimaryButton(tr("ذخیره", "Save"), modifier = Modifier.fillMaxWidth()) {
            Prefs.gameMode = enabled
            Prefs.gameId = gameId
            Prefs.gameExtra = extra
            Prefs.gameDnsId = dnsId
            AppState.toast(tr("ذخیره شد — برای اعمال دوباره وصل شو", "Saved — reconnect to apply"))
        }

        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun GameRow(
    emoji: String,
    name: String,
    selected: Boolean,
    ping: Long?,
    onPing: () -> Unit,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) NG.Teal.copy(alpha = 0.12f) else NG.Surface2)
            .border(1.dp, if (selected) NG.Teal.copy(alpha = 0.4f) else NG.Line2, RoundedCornerShape(11.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 18.sp)
        Spacer(Modifier.width(9.dp))
        Text(name, fontSize = 12.5.sp, color = if (selected) NG.Teal else NG.Text,
            fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .clip(RoundedCornerShape(9.dp))
                .background(
                    when {
                        ping == null -> NG.Surface3
                        ping > 0 -> NG.Ok.copy(alpha = 0.16f)
                        else -> NG.Danger.copy(alpha = 0.16f)
                    }
                )
                .clickable { onPing() }
                .padding(horizontal = 9.dp, vertical = 5.dp)
        ) {
            Text(
                when {
                    ping == null -> tr("پینگ", "ping")
                    ping > 0 -> tr("در دسترس", "up")
                    else -> tr("بی‌پاسخ", "down")
                },
                fontSize = 10.sp, fontWeight = FontWeight.Bold,
                color = when {
                    ping == null -> NG.Muted
                    ping > 0 -> NG.Ok
                    else -> NG.Danger
                }
            )
        }
    }
}

@Composable
private fun GameTile(emoji: String, name: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    Column(
        modifier
            .clip(shape)
            .background(
                if (selected) Brush.linearGradient(listOf(NG.Teal.copy(alpha = 0.20f), NG.Cyan.copy(alpha = 0.04f)))
                else Brush.linearGradient(listOf(NG.Surface2.copy(alpha = 0.9f), NG.Surface.copy(alpha = 0.6f)))
            )
            .border(1.dp, if (selected) NG.Teal.copy(alpha = 0.45f) else NG.Line, shape)
            .clickable { onClick() }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 22.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            name, fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
            color = if (selected) NG.Teal else NG.Text, maxLines = 1
        )
    }
}
