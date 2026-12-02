package top.netgozar.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VpnKey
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Order
import top.netgozar.app.core.Orders
import top.netgozar.app.core.Plan
import top.netgozar.app.core.Prefs

@Composable
fun ShopScreen(ui: AppState.Ui) {
    val ctx = LocalContext.current
    val catalog = ui.catalog
    var gbText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        AppState.loadCatalog()
        AppState.loadOrders()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        if (!Prefs.hasSerial) {
            // خرید بدون سریال: شمارهٔ موبایل در فرم خرید کافی است
            NgCard(title = tr("خرید بدون سریال", "Buy without a serial"), icon = Icons.Filled.VpnKey) {
                Text(
                    tr("برای خرید لازم نیست اول سریال بسازی. پلن را انتخاب کن، شمارهٔ موبایلت را بزن و عکس رسید را بفرست؛ پس از تأیید مدیر، حجم روی همان شماره فعال می‌شود.",
                        "You don't need a serial first. Pick a plan, enter your mobile number and send the receipt; after admin approval the traffic is added to that number."),
                    fontSize = 11.5.sp, color = NG.Muted
                )
            }
        }

        // ---- کارت اشتراک فعلی ----
        val plan = ui.plan
        if (Prefs.hasSerial) NgCard(title = tr("وضعیت فعلی", "Current plan"), icon = Icons.Filled.ShoppingCart) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (plan.active) tr("فعال", "Active") else tr("غیرفعال", "Inactive"),
                    fontWeight = FontWeight.Bold,
                    color = if (plan.active) NG.Ok else NG.Muted
                )
                Spacer(Modifier.weight(1f))
                Text(plan.serial, style = Mono.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal), color = NG.Cyan)
            }
            if (plan.active) {
                Spacer(Modifier.height(8.dp))
                NgProgress(plan.percent)
                Spacer(Modifier.height(8.dp))
                LabelValue(
                    tr("باقی‌مانده", "Remaining"),
                    if (plan.total > 0) bytesText(plan.remain) else tr("نامحدود", "Unlimited"), NG.Cyan
                )
                if (plan.daysLeft >= 0) LabelValue(tr("روز مانده", "Days left"), plan.daysLeft.toString(), NG.Acid)
            }
        }

        // ---- پلن‌ها ----
        NgCard(
            title = tr("پلن‌ها", "Plans"),
            icon = Icons.Filled.ShoppingCart,
            action = {
                MiniButton(tr("بروزرسانی", "Refresh"), Icons.Filled.Refresh) { AppState.loadCatalog(true) }
            }
        ) {
            if (catalog.plans.isEmpty()) {
                if (ui.loadingCatalog) {
                    Text(tr("در حال دریافت پلن‌ها…", "Loading plans…"), fontSize = 12.sp, color = NG.Muted)
                } else {
                    Text(tr("پلنی برای نمایش نیست.", "No plans available."), fontSize = 12.sp, color = NG.Faint)
                }
            } else {
                catalog.plans.forEach { p ->
                    PlanRow(p, busy = ui.loadingCatalog)
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        // ---- حجم دلخواه ----
        if (catalog.pricePerGb > 0) {
            NgCard(title = tr("حجم دلخواه", "Custom traffic"), icon = Icons.Filled.ShoppingCart) {
                Text(
                    tr(
                        "هر گیگ ${Orders.money(catalog.pricePerGb)} تومان · حداقل ${catalog.minGb.toInt()} گیگ",
                        "${Orders.money(catalog.pricePerGb)} Toman per GB · minimum ${catalog.minGb.toInt()} GB"
                    ),
                    fontSize = 11.5.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        NgTextField(
                            value = gbText,
                            onValueChange = { gbText = it.filter(Char::isDigit) },
                            placeholder = tr("مثلاً ۲۵", "e.g. 25"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    PrimaryButton(
                        text = tr("خرید", "Buy"),
                        enabled = gbText.toDoubleOrNull() != null && !ui.loadingCatalog
                    ) {
                        val gb = gbText.toDoubleOrNull() ?: return@PrimaryButton
                        AppState.buyCustom(gb)
                    }
                }
                val amount = (gbText.toDoubleOrNull() ?: 0.0) * catalog.pricePerGb
                if (amount > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr("مبلغ: ${Orders.money(amount.toInt())} تومان", "Amount: ${Orders.money(amount.toInt())} Toman"),
                        fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NG.Cyan
                    )
                }
            }
        }

        // ---- سفارش فعال / پرداخت + رسید ----
        ui.activeOrder?.let { o ->
            NgCard(title = tr("پرداخت سفارش", "Pay order"), icon = Icons.Filled.Upload) {
                LabelValue(tr("شماره سفارش", "Order"), "#${o.orderId}", NG.Text)
                LabelValue(tr("کد پیگیری", "Tracking code"), o.code, NG.Cyan)
                LabelValue(tr("مبلغ", "Amount"), "${Orders.money(o.amount)} ${tr("تومان", "Toman")}", NG.Acid)
                if (o.gb > 0) LabelValue(tr("حجم", "Traffic"), "${o.gb.toInt()} GB")
                if (o.days > 0) LabelValue(tr("مدت", "Duration"), tr("${o.days} روز", "${o.days} days"))

                val card = o.card.ifBlank { catalog.card }
                val holder = o.holder.ifBlank { catalog.holder }
                if (card.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(NG.Void.copy(alpha = 0.60f))
                            .border(1.dp, NG.Line2, RoundedCornerShape(11.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("شماره کارت", "Card number"), fontSize = 10.5.sp, color = NG.Faint)
                            Text(
                                card,
                                style = Mono.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                color = NG.Cyan
                            )
                            if (holder.isNotBlank()) {
                                Text(holder, fontSize = 11.sp, color = NG.Muted)
                            }
                        }
                        Icon(
                            Icons.Filled.ContentCopy, contentDescription = null, tint = NG.Teal,
                            modifier = Modifier.size(18.dp).clickable {
                                AppState.copyText(ctx, card, tr("شماره کارت کپی شد", "Card number copied"))
                            }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                ReceiptPicker(busy = ui.sendingReceipt, enabled = o.orderId > 0) { bytes, note ->
                    AppState.sendReceipt(o.orderId, bytes, note)
                }
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = tr("أنصراف", "Dismiss"),
                    modifier = Modifier.fillMaxWidth()
                ) { AppState.closePay() }
            }
        }

        // ---- سفارش‌ها ----
        NgCard(
            title = tr("سفارش‌های من", "My orders"),
            icon = Icons.Filled.ShoppingCart,
            action = {
                MiniButton(tr("بروزرسانی", "Refresh"), Icons.Filled.Refresh) { AppState.loadOrders() }
            }
        ) {
            if (ui.loadingOrders && ui.orders.isEmpty()) {
                Text(tr("در حال دریافت…", "Loading…"), fontSize = 12.sp, color = NG.Muted)
            } else if (ui.orders.isEmpty()) {
                Text(tr("سفارشی ثبت نشده است.", "No orders yet."), fontSize = 12.sp, color = NG.Faint)
            } else {
                ui.orders.forEach { o ->
                    OrderRow(o)
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        if (catalog.note.isNotBlank()) {
            Text(catalog.note, fontSize = 11.sp, color = NG.Faint, modifier = Modifier.padding(top = 4.dp))
        }

        Spacer(Modifier.height(18.dp))
    }

    CheckoutDialog(ui)
}

/** فرم خرید: شمارهٔ موبایل + کارت + رسید. هیچ چیزی پیش از تأیید مدیر فعال نمی‌شود. */
@Composable
private fun CheckoutDialog(ui: AppState.Ui) {
    val c = ui.checkout ?: return
    val ctx = LocalContext.current
    val en = Lang.isEn()
    var phone by remember(c) { mutableStateOf(Prefs.phone.ifBlank { "" }) }
    var note by remember(c) { mutableStateOf("") }
    var picked by remember(c) { mutableStateOf<ByteArray?>(null) }
    var pickedName by remember(c) { mutableStateOf("") }
    var localError by remember(c) { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
            when {
                bytes.size < 200 -> localError = tr("فایل معتبر نیست", "Invalid file")
                bytes.size > 8 * 1024 * 1024 -> localError = tr("حجم عکس باید کمتر از ۸ مگابایت باشد", "Image must be under 8 MB")
                !isImage(bytes) -> localError = tr("فقط تصویر JPG، PNG یا WEBP", "Only JPG, PNG or WEBP")
                else -> {
                    picked = bytes
                    pickedName = "${bytes.size / 1024} KB"
                    localError = ""
                }
            }
        } catch (_: Exception) {
            localError = tr("خواندن فایل ناموفق بود", "Could not read the file")
        }
    }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = { if (!ui.checkoutBusy) AppState.closeCheckout() },
        containerColor = NG.Surface2,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                tr("خرید ${c.title}", "Buy ${c.title}"),
                color = NG.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LabelValue(tr("حجم", "Traffic"), if (c.gb > 0) "${fmtGb(c.gb)} GB" else "—", NG.Text)
                LabelValue(tr("مدت", "Duration"), tr("${c.days} روز", "${c.days} days"), NG.Text)
                LabelValue(tr("مبلغ", "Amount"), "${Orders.money(c.amount)} ${tr("تومان", "Toman")}", NG.Acid)

                val card = ui.catalog.card
                val holder = ui.catalog.holder
                if (card.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp))
                            .background(NG.Void.copy(alpha = 0.60f))
                            .border(1.dp, NG.Line2, RoundedCornerShape(11.dp)).padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("شماره کارت", "Card number"), fontSize = 10.5.sp, color = NG.Faint)
                            Text(card, style = Mono.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = NG.Cyan)
                            if (holder.isNotBlank()) Text(holder, fontSize = 11.sp, color = NG.Muted)
                        }
                        Icon(
                            Icons.Filled.ContentCopy, null, tint = NG.Teal,
                            modifier = Modifier.size(18.dp).clickable {
                                AppState.copyText(ctx, card, tr("شماره کارت کپی شد", "Card number copied"))
                            }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(tr("شمارهٔ موبایل", "Mobile number"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = NG.Muted)
                Spacer(Modifier.height(5.dp))
                NgTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' } },
                    placeholder = "09123456789",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    mono = true
                )
                Spacer(Modifier.height(12.dp))
                Text(tr("عکس رسید پرداخت", "Payment receipt photo"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = NG.Muted)
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(
                        text = if (picked == null) tr("انتخاب عکس", "Choose image") else tr("تغییر عکس", "Change image"),
                        icon = Icons.Filled.Upload,
                        modifier = Modifier.weight(1f),
                        enabled = !ui.checkoutBusy
                    ) { picker.launch("image/*") }
                    if (picked != null) {
                        Text(pickedName, fontSize = 11.sp, color = NG.Ok, modifier = Modifier.align(Alignment.CenterVertically))
                    }
                }
                Spacer(Modifier.height(8.dp))
                NgTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = tr("توضیح (اختیاری)", "Note (optional)")
                )

                val err = ui.checkoutError.ifBlank { localError }
                if (err.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(err, fontSize = 11.5.sp, color = NG.Danger)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("پس از تأیید مدیر، حجم به اشتراک همین شماره اضافه می‌شود.",
                        "After admin approval, the traffic is added to this number's subscription."),
                    fontSize = 10.5.sp, color = NG.Faint
                )
            }
        },
        confirmButton = {
            PrimaryButton(
                text = if (ui.checkoutBusy) tr("در حال ثبت…", "Sending…") else tr("ثبت سفارش و ارسال رسید", "Submit & send receipt"),
                enabled = !ui.checkoutBusy
            ) { AppState.submitCheckout(phone, picked, note) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = { AppState.closeCheckout() }) {
                Text(tr("انصراف", "Cancel"), color = NG.Muted)
            }
        }
    )
}

@Composable
private fun PlanRow(p: Plan, busy: Boolean) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(NG.Surface2, NG.Surface.copy(alpha = 0.70f))))
            .border(1.dp, NG.Line, shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(p.name, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = NG.Text)
            Spacer(Modifier.height(2.dp))
            Text(
                tr("${fmtGb(p.gb)} گیگ · ${p.days} روز", "${fmtGb(p.gb)} GB · ${p.days} days"),
                fontSize = 11.sp, color = NG.Muted
            )
            Text(
                "${Orders.money(p.price)} ${tr("تومان", "Toman")}",
                style = Mono.copy(fontSize = 12.sp), color = NG.Acid
            )
        }
        PrimaryButton(text = tr("خرید", "Buy"), enabled = !busy) { AppState.buyPlan(p) }
    }
}

private fun fmtGb(v: Double): String =
    if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)

@Composable
private fun OrderRow(o: Order) {
    val (tone, label) = when (o.status) {
        "approved" -> NG.Ok to tr("تأیید شده", "Approved")
        "rejected" -> NG.Danger to tr("رد شده", "Rejected")
        else -> NG.Amber to tr("در انتظار بررسی", "Pending")
    }
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NG.Void.copy(alpha = 0.45f))
            .border(1.dp, NG.Line, shape)
            .padding(11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("#${o.id}", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = NG.Text)
            Spacer(Modifier.width(6.dp))
            NgTag(label, tone)
            Spacer(Modifier.weight(1f))
            if (o.hasReceipt) NgTag(tr("رسید ثبت شده", "receipt sent"), NG.Blue)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            tr(
                "${fmtGb(o.gb)} گیگ · ${o.days} روز · ${Orders.money(o.amount)} تومان",
                "${fmtGb(o.gb)} GB · ${o.days} days · ${Orders.money(o.amount)} Toman"
            ),
            fontSize = 11.5.sp, color = NG.Muted
        )
        if (o.note.isNotBlank()) {
            Text(o.note, fontSize = 11.sp, color = NG.Amber)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                tr("کد: ${o.code}", "Code: ${o.code}"),
                style = Mono.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Normal), color = NG.Faint
            )
            Spacer(Modifier.weight(1f))
            if (o.pending) {
                MiniButton(if (o.hasReceipt) tr("رسید جدید", "New receipt") else tr("ارسال رسید", "Send receipt"),
                    Icons.Filled.Upload) { AppState.openPayFor(o) }
            } else {
                MiniButton(tr("کپی", "Copy"), Icons.Filled.ContentCopy) {
                    AppState.copyText(ctx, o.code, tr("کد کپی شد", "Code copied"))
                }
            }
        }
    }
}

/** انتخاب عکس رسید از گالری و ارسال آن */
@Composable
private fun ReceiptPicker(
    busy: Boolean,
    enabled: Boolean,
    onSend: (ByteArray, String) -> Unit
) {
    val ctx = LocalContext.current
    var note by remember { mutableStateOf("") }
    var pickedName by remember { mutableStateOf("") }
    var pickedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var error by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
            when {
                bytes.size < 200 -> error = tr("فایل معتبر نیست", "Invalid file")
                bytes.size > 8 * 1024 * 1024 -> error = tr("حجم عکس باید کمتر از ۸ مگابایت باشد", "Image must be under 8 MB")
                !isImage(bytes) -> error = tr("فقط تصویر JPG، PNG یا WEBP", "Only JPG, PNG or WEBP")
                else -> {
                    pickedBytes = bytes
                    pickedName = "${bytes.size / 1024} KB"
                    error = ""
                }
            }
        } catch (e: Exception) {
            error = tr("خواندن فایل ناموفق بود", "Could not read the file")
        }
    }

    Text(
        tr("بعد از کارت‌به‌کارت، عکس رسید را اینجا بفرست.",
            "After the transfer, send a photo of the receipt here."),
        fontSize = 11.5.sp, color = NG.Muted
    )
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GhostButton(
            text = if (pickedBytes == null) tr("انتخاب عکس", "Choose image") else tr("تغییر عکس", "Change image"),
            icon = Icons.Filled.Upload,
            modifier = Modifier.weight(1f),
            enabled = enabled && !busy
        ) { picker.launch("image/*") }
        PrimaryButton(
            text = if (busy) tr("در حال ارسال…", "Sending…") else tr("ارسال رسید", "Send receipt"),
            modifier = Modifier.weight(1f),
            enabled = pickedBytes != null && !busy
        ) {
            pickedBytes?.let { onSend(it, note) }
        }
    }
    if (pickedName.isNotBlank()) {
        Spacer(Modifier.height(6.dp))
        Text(tr("انتخاب شد: $pickedName", "Selected: $pickedName"), fontSize = 11.sp, color = NG.Ok)
    }
    if (error.isNotBlank()) {
        Spacer(Modifier.height(6.dp))
        Text(error, fontSize = 11.sp, color = NG.Danger)
    }
    Spacer(Modifier.height(8.dp))
    NgTextField(value = note, onValueChange = { note = it }, placeholder = tr("توضیح (اختیاری)", "Note (optional)"))
}

private fun isImage(b: ByteArray): Boolean {
    if (b.size < 12) return false
    val png = b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte()
    val jpg = b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte()
    val gif = b[0] == 'G'.code.toByte() && b[1] == 'I'.code.toByte()
    val webp = b[0] == 'R'.code.toByte() && b[8] == 'W'.code.toByte()
    return png || jpg || gif || webp
}
