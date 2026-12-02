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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VpnKey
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.R
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Prefs

@Composable
fun AccountScreen(ui: AppState.Ui, onOpen: (Page) -> Unit = {}) {
    val ctx = LocalContext.current
    val en = Lang.isEn()
    var serial by remember { mutableStateOf(Prefs.serial) }
    var phone by remember { mutableStateOf(Prefs.phone) }
    val plan = ui.plan

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        // ---- کارت سریال ----
        val serialShape = RoundedCornerShape(15.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .clip(serialShape)
                .background(Brush.linearGradient(listOf(NG.Teal.copy(alpha = 0.10f), NG.Surface)))
                .border(1.dp, NG.Teal.copy(alpha = 0.30f), serialShape)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.VpnKey, contentDescription = null, tint = NG.Teal,
                    modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.serial), fontWeight = FontWeight.Bold, fontSize = 13.5.sp,
                    color = NG.Text)
                Spacer(Modifier.weight(1f))
                NgTag(
                    when {
                        plan.active -> if (en) "ACTIVE" else "فعال"
                        Prefs.hasSerial -> if (en) "PENDING" else "در انتظار"
                        else -> if (en) "GUEST" else "مهمان"
                    },
                    if (plan.active) NG.Ok else NG.Faint
                )
            }
            Spacer(Modifier.height(12.dp))
            NgTextField(
                value = serial,
                onValueChange = { serial = it.uppercase() },
                placeholder = stringResource(R.string.serial_hint),
                mono = true,
                centered = true,
                fontSize = 16.sp,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done
                )
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = stringResource(R.string.activate),
                    modifier = Modifier.weight(1f),
                    enabled = !ui.loadingPlan
                ) { AppState.activate(serial) }
                GhostButton(
                    text = if (en) "Fetch servers" else "دریافت سرورها",
                    icon = Icons.Filled.CloudDownload,
                    modifier = Modifier.weight(1f),
                    enabled = !ui.loadingSub
                ) { AppState.refreshSub() }
            }
        }

        // ---- وضعیت اشتراک ----
        NgCard(title = if (en) "Status" else "وضعیت", icon = Icons.Filled.VpnKey) {
            LabelValue(
                if (en) "State" else "وضعیت",
                when {
                    plan.active && !plan.exhausted -> if (en) "Active" else "فعال"
                    plan.active && plan.exhausted -> if (en) "Traffic finished" else "حجم تمام شده"
                    ui.loadingPlan -> if (en) "Checking…" else "در حال بررسی…"
                    else -> if (en) "Inactive" else "غیرفعال"
                },
                if (plan.active) NG.Ok else NG.Muted
            )
            if (plan.expiresAt.isNotBlank()) {
                LabelValue(stringResource(R.string.expires), plan.expiresAt.take(10))
            }
            if (plan.active && plan.daysLeft >= 0) {
                LabelValue(stringResource(R.string.days_left), plan.daysLeft.toString(), NG.Acid)
            }
            if (plan.active) {
                Spacer(Modifier.height(9.dp))
                NgProgress(plan.percent)
                Spacer(Modifier.height(9.dp))
                LabelValue(
                    stringResource(R.string.usage),
                    if (plan.total > 0) "${bytesText(plan.used)} / ${bytesText(plan.total)}"
                    else (if (en) "Unlimited" else "نامحدود")
                )
                LabelValue(stringResource(R.string.remaining), bytesText(plan.remain), NG.Cyan)
            }
            if (!plan.active && plan.reason.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(plan.reason, fontSize = 11.5.sp, color = NG.Amber)
            }
        }

        // ---- بازیابی سریال با شمارهٔ موبایل ----
        NgCard(title = tr("سریال را فراموش کردی؟", "Forgot your serial?"), icon = Icons.Filled.VpnKey) {
            Text(
                tr("شمارهٔ موبایلی که با آن خرید کرده‌ای را بزن؛ سریال دوباره روی همین دستگاه فعال می‌شود.",
                    "Enter the mobile number you bought with; the serial is reactivated on this device."),
                fontSize = 11.5.sp, color = NG.Muted
            )
            Spacer(Modifier.height(10.dp))
            NgTextField(
                value = phone,
                onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' } },
                placeholder = "09123456789",
                keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone),
                mono = true
            )
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                text = if (ui.recoverBusy) tr("در حال بازیابی…", "Recovering…") else tr("بازیابی سریال", "Recover serial"),
                modifier = Modifier.fillMaxWidth(),
                enabled = !ui.recoverBusy
            ) {
                AppState.recoverSerial(phone)
                serial = Prefs.serial
            }
        }

        // ---- مصرف ----
        NgCard(title = tr("مصرف من", "My usage")) {
            LabelValue(
                tr("کسر شده از اشتراک", "Deducted from subscription"),
                bytesText(Prefs.usageSubBytes), NG.Cyan
            )
            LabelValue(
                tr("سرورهای خودم (کسر نمی‌شود)", "My own servers (not deducted)"),
                bytesText(Prefs.usageOtherBytes), NG.Muted
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tr("فقط وقتی از سرورهای اشتراک استفاده می‌کنی از حجم کم می‌شود؛ سرورهایی که خودت اضافه کرده‌ای حجم اشتراک را مصرف نمی‌کنند.",
                    "Only subscription servers use your quota; servers you added yourself do not."),
                fontSize = 10.5.sp, color = NG.Faint
            )
        }

        // ---- خرید و تمدید ----
        PlansSection(ui)
        OrdersSection(ui)

        // ---- حمایت مالی ----
        DonateCard(ui)

        // ---- پشتیبانی ----
        NgCard(title = tr("پشتیبانی", "Support"), icon = Icons.Filled.SupportAgent) {
            Text(
                tr("تیکت بفرست و پاسخ را ببین.", "Open a ticket and see the reply."),
                fontSize = 11.5.sp, color = NG.Muted
            )
            Spacer(Modifier.height(8.dp))
            GhostButton(
                text = tr("صفحهٔ پشتیبانی", "Support page"),
                modifier = Modifier.fillMaxWidth()
            ) { onOpen(Page.SUPPORT) }
        }

        Spacer(Modifier.height(12.dp))

        // ---- شناسهٔ دستگاه ----
        NgCard(title = stringResource(R.string.device_id)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(NG.Void.copy(alpha = 0.58f))
                        .border(1.dp, NG.Line, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        Prefs.machineId,
                        style = Mono.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                        color = NG.Muted, maxLines = 1
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(NG.Teal.copy(alpha = 0.12f))
                        .border(1.dp, NG.Teal.copy(alpha = 0.36f), RoundedCornerShape(10.dp))
                        .clickable { AppState.copyDeviceId(ctx) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copy),
                        tint = NG.Teal, modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(
                if (en) "Send this ID to support only if they ask for it."
                else "این شناسه را فقط اگر پشتیبانی خواست بفرست.",
                fontSize = 10.5.sp, color = NG.Faint
            )
        }

        Spacer(Modifier.height(18.dp))
    }

    CheckoutDialog(ui)
}
