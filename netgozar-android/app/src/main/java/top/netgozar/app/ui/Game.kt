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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppState
import top.netgozar.app.core.GameCatalog
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Prefs

@Composable
fun GameScreen(ui: AppState.Ui) {
    var enabled by remember { mutableStateOf(Prefs.gameMode) }
    var gameId by remember { mutableStateOf(Prefs.gameId) }
    var extra by remember { mutableStateOf(Prefs.gameExtra) }
    val en = Lang.isEn()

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

        NgCard(title = tr("بازی‌ها", "Games")) {
            val chunks = GameCatalog.all.chunked(2)
            chunks.forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    pair.forEach { g ->
                        GameTile(
                            emoji = g.emoji,
                            name = if (en) g.en else g.fa,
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

        PrimaryButton(
            tr("ذخیره", "Save"),
            modifier = Modifier.fillMaxWidth()
        ) {
            Prefs.gameMode = enabled
            Prefs.gameId = gameId
            Prefs.gameExtra = extra
            AppState.toast(tr("ذخیره شد — برای اعمال دوباره وصل شو", "Saved — reconnect to apply"))
        }

        Spacer(Modifier.height(18.dp))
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
