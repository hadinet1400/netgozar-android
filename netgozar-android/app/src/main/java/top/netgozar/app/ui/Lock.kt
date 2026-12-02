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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppLock
import top.netgozar.app.core.Lang

/**
 * صفحهٔ قفل برنامه: پین چهاررقمی و دکمهٔ اثر انگشت.
 * با باز شدن برنامه نمایش داده می‌شود اگر کاربر قفل را روشن کرده باشد.
 */
@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val ctx = LocalContext.current
    val en = Lang.isEn()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val bioOk = remember { AppLock.biometricOn() && AppLock.biometricAvailable(ctx) }

    fun submit() {
        if (pin.length < 4) return
        if (AppLock.checkPin(pin)) {
            onUnlocked()
        } else {
            error = if (en) "Wrong PIN" else "پین اشتباه است"
            pin = ""
        }
    }

    LaunchedEffect(Unit) {
        if (bioOk) {
            try {
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    AppLock.promptBiometric(ctx, if (en) "Unlock NetGozar" else "باز کردن NetGozar") { onUnlocked() }
                }
            } catch (_: Throwable) { }
        }
    }

    Column(
        Modifier.fillMaxSize().background(NG.Void).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(60.dp))
        Box(
            Modifier.size(74.dp).clip(CircleShape).background(NG.Teal.copy(alpha = 0.14f))
                .border(1.5.dp, NG.Teal.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Lock, null, tint = NG.Teal, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            if (en) "NetGozar is locked" else "NetGozar قفل است",
            fontSize = 18.sp, fontWeight = FontWeight.Bold, color = NG.Text
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (en) "Enter your PIN" else "پین چهاررقمی را بزن",
            fontSize = 12.sp, color = NG.Muted
        )
        Spacer(Modifier.height(18.dp))

        // نقطه‌های پین
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(4) { i ->
                Box(
                    Modifier.size(14.dp).clip(CircleShape)
                        .background(if (i < pin.length) NG.Teal else NG.Surface3)
                        .border(1.dp, NG.Line2, CircleShape)
                )
            }
        }
        if (error.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(error, fontSize = 11.5.sp, color = NG.Danger)
        }

        Spacer(Modifier.height(28.dp))
        // صفحه‌کلید عددی
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "bio", "0", "del")
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                row.forEach { k ->
                    when (k) {
                        "bio" -> Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                            if (bioOk) {
                                Icon(
                                    Icons.Filled.Fingerprint, null, tint = NG.Teal,
                                    modifier = Modifier.size(30.dp).clickable {
                                        if (android.os.Build.VERSION.SDK_INT >= 28) {
                                            AppLock.promptBiometric(ctx, if (en) "Unlock" else "باز کردن") { onUnlocked() }
                                        }
                                    }
                                )
                            }
                        }
                        "del" -> Box(
                            Modifier.size(68.dp).clip(CircleShape).clickable {
                                if (pin.isNotEmpty()) pin = pin.dropLast(1)
                            },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Backspace, null, tint = NG.Muted, modifier = Modifier.size(24.dp)) }
                        else -> Box(
                            Modifier.size(68.dp).clip(CircleShape)
                                .background(NG.Surface2)
                                .border(1.dp, NG.Line2, CircleShape)
                                .clickable {
                                    error = ""
                                    if (pin.length < 4) pin += k
                                    if (pin.length == 4) submit()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(k, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (en) "Forgot your PIN? Clear app data to reset it." else "پین را فراموش کردی؟ دادهٔ برنامه را پاک کن تا بازنشانی شود.",
            fontSize = 10.sp, color = NG.Faint
        )
        Spacer(Modifier.width(1.dp))
    }
}
