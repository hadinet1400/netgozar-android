package top.netgozar.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Server

/** یک متن را به تصویر QR تبدیل می‌کند */
fun qrBitmap(text: String, size: Int = 640): Bitmap? = try {
    val hints = HashMap<EncodeHintType, Any>()
    hints[EncodeHintType.MARGIN] = 1
    hints[EncodeHintType.CHARACTER_SET] = "UTF-8"
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
    val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    for (x in 0 until matrix.width) {
        for (y in 0 until matrix.height) {
            bmp.setPixel(x, y, if (matrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
        }
    }
    bmp
} catch (_: Throwable) {
    null
}

/** متن لینک‌های یک سرور برای اشتراک‌گذاری */
fun shareText(s: Server): String = s.raw.ifBlank {
    // اگر لینک اصلی ذخیره نشده بود، از مشخصات ساخته می‌شود
    when (s.type) {
        "vless" -> "vless://${s.uuid}@${s.address}:${s.port}?security=${s.security}&type=${s.network}&sni=${s.sni}&fp=${s.fp}"
        "trojan" -> "trojan://${s.password.ifBlank { s.uuid }}@${s.address}:${s.port}?security=tls&sni=${s.sni}"
        "ss" -> "ss://${s.method}:${s.password}@${s.address}:${s.port}"
        else -> "${s.type}://${s.address}:${s.port}"
    }
}

/**
 * پنجرهٔ اشتراک‌گذاری سرورها با QR:
 * می‌توان یک سرور یا همهٔ سرورها (یا فقط یک گروه) را انتخاب کرد.
 */
@Composable
fun ShareServersDialog(
    servers: List<Server>,
    groups: List<String>,
    onDismiss: () -> Unit
) {
    val en = Lang.isEn()
    var mode by remember { mutableStateOf("all") }
    var singleId by remember { mutableStateOf(servers.firstOrNull()?.id ?: "") }
    var groupName by remember { mutableStateOf(groups.firstOrNull() ?: "") }

    val chosen: List<Server> = when (mode) {
        "one" -> servers.filter { it.id == singleId }
        "group" -> servers.filter { it.group == groupName }
        else -> servers
    }
    // متن QR: لینک‌ها خط‌به‌خط؛ برنامه با اسکن، همه را می‌خواند
    val payload = remember(mode, singleId, groupName, servers.size) {
        chosen.joinToString("\n") { shareText(it) }
    }
    val bmp = remember(payload) { if (payload.isBlank()) null else qrBitmap(payload, 720) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NG.Surface2,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                tr("اشتراک‌گذاری سرورها با QR", "Share servers via QR"),
                color = NG.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp
            )
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(
                    tr("طرف مقابل با اسکن این کد، همهٔ سرورها را در برنامه‌اش می‌گیرد.",
                        "The other person scans this code and gets the servers in their app."),
                    fontSize = 11.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniButton(tr("همه (${servers.size})", "All (${servers.size})"), null,
                        if (mode == "all") NG.Teal else NG.Muted) { mode = "all" }
                    if (groups.isNotEmpty()) {
                        MiniButton(tr("یک گروه", "One group"), null,
                            if (mode == "group") NG.Teal else NG.Muted) { mode = "group" }
                    }
                    MiniButton(tr("یک سرور", "One server"), null,
                        if (mode == "one") NG.Teal else NG.Muted) { mode = "one" }
                }
                if (mode == "group" && groups.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    groups.forEach { g ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Dot(if (g == groupName) NG.Teal else NG.Faint, 8.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                g, fontSize = 11.5.sp,
                                color = if (g == groupName) NG.Teal else NG.Text,
                                modifier = Modifier.weight(1f), maxLines = 1
                            )
                            MiniButton(tr("انتخاب", "Pick"), null, NG.Muted) { groupName = g }
                        }
                    }
                }
                if (mode == "one" && servers.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    servers.take(30).forEach { s ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Dot(if (s.id == singleId) NG.Teal else NG.Faint, 8.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                s.name.ifBlank { s.address }, fontSize = 11.5.sp,
                                color = if (s.id == singleId) NG.Teal else NG.Text,
                                modifier = Modifier.weight(1f), maxLines = 1
                            )
                            MiniButton(tr("انتخاب", "Pick"), null, NG.Muted) { singleId = s.id }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (bmp != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(androidx.compose.ui.graphics.Color.White)
                            .border(1.dp, NG.Line2, RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.size(230.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr("${chosen.size} سرور در این کد است.", "${chosen.size} servers in this code."),
                        fontSize = 10.5.sp, color = NG.Faint
                    )
                } else {
                    Text(
                        tr("سروری برای ساخت QR انتخاب نشده است.", "No server selected for the QR."),
                        fontSize = 11.5.sp, color = NG.Danger
                    )
                }
            }
        },
        confirmButton = {
            PrimaryButton(tr("کپی لینک‌ها", "Copy links"), icon = Icons.Filled.ContentCopy) {
                val ctx = AppState.context()
                if (ctx != null && payload.isNotBlank()) {
                    AppState.copyText(ctx, payload, tr("لینک‌ها کپی شد", "Links copied"))
                }
                onDismiss()
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("بستن", "Close"), color = NG.Muted) }
        }
    )
}
