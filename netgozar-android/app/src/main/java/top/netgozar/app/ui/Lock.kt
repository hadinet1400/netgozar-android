package top.netgozar.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.runtime.onDispose
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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

    // روش قفل واقعی (روشی که رمزش تنظیم شده است)
    val method = remember { AppLock.activeMethod() }
    // اگر اثر انگشت کار نکرد، پین یا الگو همیشه راه جایگزین است
    val codeMethod = when {
        AppLock.hasPin() -> "pin"
        AppLock.hasPattern() -> "pattern"
        else -> "pin"
    }
    var useCode by remember { mutableStateOf(false) }
    val shown = if (method == "bio" && useCode) codeMethod else method
    // قفل موقت بعد از تلاش‌های ناموفق
    var blocked by remember { mutableStateOf(AppLock.blockedForSeconds()) }
    LaunchedEffect(blocked) {
        if (blocked > 0) {
            while (AppLock.blockedForSeconds() > 0) {
                kotlinx.coroutines.delay(1000)
                blocked = AppLock.blockedForSeconds()
            }
            blocked = 0
            error = ""
        }
    }

    fun submit() {
        if (blocked > 0) {
            error = if (en) "Too many attempts. Wait $blocked s." else "تلاش زیاد؛ $blocked ثانیه صبر کن"
            pin = ""
            return
        }
        if (pin.length < 4) return
        if (AppLock.checkPin(pin)) {
            onUnlocked()
        } else {
            blocked = AppLock.blockedForSeconds()
            error = if (blocked > 0)
                (if (en) "Too many attempts. Wait $blocked s." else "تلاش زیاد؛ $blocked ثانیه صبر کن")
            else (if (en) "Wrong PIN" else "پین اشتباه است")
            pin = ""
        }
    }

    // اثر انگشت خودکار باز می‌شود؛ اگر گوشی پشتیبانی نکند یا لغو شود،
    // کاربر با پین یا الگو وارد می‌شود (در حالت اثر انگشت‌تنها دوباره تلاش می‌کند).
    var bioPrompting by remember { mutableStateOf(false) }
    // درخواست حسگر فقط وقتی برنامه واقعاً جلو و فعال است باز می‌شود؛
    // قبلاً با رفتن به پس‌زمینه دیالوگ باز و بسته می‌شد.
    val lifecycleOwner = ctx as? androidx.lifecycle.LifecycleOwner
    var resumed by remember { mutableStateOf(lifecycleOwner?.lifecycle?.currentState?.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) == true) }
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> resumed = true
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> resumed = false
                else -> { }
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(obs)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(obs) }
    }
    LaunchedEffect(resumed, bioOk) {
        if (bioOk && resumed && !bioPrompting) {
            kotlinx.coroutines.delay(400)
            if (!resumed) return@LaunchedEffect
            bioPrompting = true
            AppLock.promptFingerprint(
                ctx,
                if (en) "Unlock NetGozar" else "باز کردن NetGozar",
                onOk = { onUnlocked() },
                onFail = { bioPrompting = false }
            )
        }
    }

    // ---- حالت اثر انگشت: پین یا الگو به‌عنوان راه جایگزین باقی می‌ماند ----
    if (shown == "bio") {
        Column(
            Modifier.fillMaxSize().background(NG.Void).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier.size(96.dp).clip(CircleShape).background(NG.Teal.copy(alpha = 0.14f))
                    .border(1.5.dp, NG.Teal.copy(alpha = 0.45f), CircleShape)
                    .clickable {
                        if (!bioPrompting) {
                            bioPrompting = true
                            AppLock.promptFingerprint(
                                ctx,
                                if (en) "Unlock NetGozar" else "باز کردن NetGozar",
                                onOk = { onUnlocked() },
                                onFail = { bioPrompting = false }
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Fingerprint, null, tint = NG.Teal, modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(
                if (en) "NetGozar is locked" else "NetGozar قفل است",
                fontSize = 18.sp, fontWeight = FontWeight.Bold, color = NG.Text
            )
            Spacer(Modifier.height(5.dp))
            Text(
                if (en) "Touch the fingerprint sensor to open the app"
                else "برای باز کردن برنامه انگشت را روی حسگر بگذار",
                fontSize = 12.sp, color = NG.Muted
            )
            if (error.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(error, fontSize = 11.5.sp, color = NG.Danger)
            }
            Spacer(Modifier.height(14.dp))
            if (AppLock.hasPin() || AppLock.hasPattern()) {
                GhostButton(
                    if (en) "Use PIN or pattern instead" else "ورود با پین یا الگو",
                    modifier = Modifier.fillMaxWidth()
                ) { useCode = true }
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (!bioOk) {
                    // حسگر حذف شده یا در دسترس نیست؛ راه بازیابی باید روشن باشد
                    if (en) "Fingerprint is not available now. Clear app data to reset the lock."
                    else "اثر انگشت الان در دسترس نیست. برای بازنشانی قفل، دادهٔ برنامه را پاک کن."
                } else {
                    if (en) "Tap the icon to try again" else "برای تلاش دوباره روی آیکون بزن"
                },
                fontSize = 10.5.sp, color = NG.Faint
            )
        }
        return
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
            if (shown == "pattern") (if (en) "Draw your pattern" else "الگو را بکش")
            else if (en) "Enter your PIN" else "پین چهاررقمی را بزن",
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

        if (shown == "pattern") {
            Spacer(Modifier.height(18.dp))
            PatternLock(
                error = error.isNotEmpty(),
                onDone = { seq ->
                    if (blocked > 0) {
                        error = if (en) "Too many attempts. Wait $blocked s." else "تلاش زیاد؛ $blocked ثانیه صبر کن"
                    } else if (AppLock.checkPattern(seq)) {
                        onUnlocked()
                    } else {
                        blocked = AppLock.blockedForSeconds()
                        error = if (blocked > 0)
                            (if (en) "Too many attempts. Wait $blocked s." else "تلاش زیاد؛ $blocked ثانیه صبر کن")
                        else (if (en) "Wrong pattern" else "الگو اشتباه است")
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            if (bioOk) {
                Icon(
                    Icons.Filled.Fingerprint, null, tint = NG.Teal,
                    modifier = Modifier.size(34.dp).clickable {
                        AppLock.promptFingerprint(ctx, if (en) "Unlock" else "باز کردن", onOk = { onUnlocked() })
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (en) "Draw your pattern" else "الگو را بکش",
                fontSize = 11.sp, color = NG.Faint
            )
            Spacer(Modifier.width(1.dp))
        } else {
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
                                        AppLock.promptFingerprint(ctx, if (en) "Unlock" else "باز کردن", onOk = { onUnlocked() })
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
}

/**
 * قفل الگو: با کشیدن انگشت روی ۹ نقطه، الگو ساخته می‌شود.
 * onDone با رشتهٔ نقطه‌ها (مثل "0-1-2-5") صدا زده می‌شود.
 */
@Composable
fun PatternLock(
    onDone: (String) -> Unit,
    error: Boolean
) {
    var selected by remember { mutableStateOf(listOf<Int>()) }
    var drag by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
    val cell = 78.dp
    val gap = 22.dp

    Box(
        Modifier
            .size(cell * 3 + gap * 2 + 20.dp)
            .pointerInput(Unit) {
                fun indexAt(pos: androidx.compose.ui.geometry.Offset): Int? {
                    val stepX = (cell + gap).toPx()
                    val stepY = (cell + gap).toPx()
                    val half = cell.toPx() / 2f
                    for (i in 0..8) {
                        val cx = 10.dp.toPx() + (i % 3) * stepX + half
                        val cy = 10.dp.toPx() + (i / 3) * stepY + half
                        val dx = pos.x - cx
                        val dy = pos.y - cy
                        if (dx * dx + dy * dy <= (half * 1.15f) * (half * 1.15f)) return i
                    }
                    return null
                }
                detectDragGestures(
                    onDragStart = { off ->
                        selected = emptyList()
                        indexAt(off)?.let { selected = listOf(it) }
                    },
                    onDrag = { change, _ ->
                        drag = change.position
                        indexAt(change.position)?.let { i ->
                            if (!selected.contains(i)) selected = selected + i
                        }
                    },
                    onDragEnd = {
                        drag = null
                        if (selected.size >= 4) {
                            val seq = selected.joinToString("-")
                            selected = emptyList()
                            onDone(seq)
                        } else selected = emptyList()
                    },
                    onDragCancel = { drag = null; selected = emptyList() }
                )
            }
    ) {
        Canvas(Modifier.matchParentSize()) {
            val stepX = (cell + gap).toPx()
            val stepY = (cell + gap).toPx()
            val half = cell.toPx() / 2f
            fun center(i: Int) = androidx.compose.ui.geometry.Offset(
                10.dp.toPx() + (i % 3) * stepX + half,
                10.dp.toPx() + (i / 3) * stepY + half
            )
            // خطوط بین نقطه‌های انتخاب‌شده
            for (k in 0 until selected.size - 1) {
                drawLine(
                    color = if (error) NG.Danger else NG.Teal,
                    start = center(selected[k]),
                    end = center(selected[k + 1]),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            // نقطه‌ها
            for (i in 0..8) {
                val c = center(i)
                val on = selected.contains(i)
                drawCircle(
                    color = if (on) (if (error) NG.Danger else NG.Teal) else NG.Surface3,
                    radius = half * 0.36f,
                    center = c
                )
                drawCircle(
                    color = if (on) (if (error) NG.Danger else NG.Teal) else NG.Line2,
                    radius = half * 0.36f,
                    center = c,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                if (on) {
                    drawCircle(color = NG.Void, radius = half * 0.14f, center = c)
                }
            }
        }
    }
}
