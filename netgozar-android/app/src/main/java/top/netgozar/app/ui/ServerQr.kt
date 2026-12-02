package top.netgozar.app.ui

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Server

/** ذخیرهٔ تصویر QR در گالری گوشی */
fun saveQrToGallery(bmp: Bitmap, name: String): Boolean {
    val ctx = AppState.context() ?: return false
    return try {
        val fileName = "$name-${System.currentTimeMillis()}.png"
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NetGozar")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            true
        } else {
            @Suppress("DEPRECATION")
            val dir = java.io.File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "NetGozar")
            if (!dir.exists()) dir.mkdirs()
            val f = java.io.File(dir, fileName)
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            true
        }
    } catch (_: Throwable) {
        false
    }
}

/**
 * صفحهٔ QR یک سرور: کد بزرگ روی صفحه، دانلود در گالری و کپی لینک.
 */
@Composable
fun ServerQrScreen(server: Server) {
    val en = Lang.isEn()
    val link = remember(server.id) { shareText(server) }
    val bmp = remember(link) { qrBitmap(link, 900) }
    var saved by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        NgCard(big = true) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    server.name.ifBlank { server.address },
                    fontSize = 16.sp, fontWeight = FontWeight.Bold, color = NG.Text, maxLines = 2
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${server.type.uppercase()} · ${server.address}:${server.port}",
                    fontSize = 11.sp, color = NG.Muted
                )
                Spacer(Modifier.height(14.dp))
                if (bmp != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
                            .border(1.dp, NG.Line2, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.size(270.dp)
                        )
                    }
                } else {
                    Text(
                        if (en) "Could not build the QR code." else "ساخت کد QR ممکن نشد.",
                        fontSize = 12.sp, color = NG.Danger
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        text = if (saved) tr("ذخیره شد", "Saved") else tr("دانلود در گالری", "Save to gallery"),
                        icon = Icons.Filled.Download,
                        modifier = Modifier.weight(1f),
                        enabled = bmp != null
                    ) {
                        val ctx = AppState.context()
                        if (bmp != null && ctx != null) {
                            val ok = saveQrToGallery(bmp, "netgozar-${server.address.replace('.', '-')}")
                            saved = ok
                            AppState.toast(
                                when {
                                    ok && en -> "Saved to gallery (Pictures/NetGozar)"
                                    ok -> "در گالری ذخیره شد (Pictures/NetGozar)"
                                    en -> "Could not save the image"
                                    else -> "ذخیره در گالری ممکن نشد"
                                }
                            )
                        }
                    }
                    GhostButton(
                        text = tr("کپی لینک", "Copy link"),
                        icon = Icons.Filled.ContentCopy,
                        modifier = Modifier.weight(1f)
                    ) {
                        val ctx = AppState.context()
                        if (ctx != null) AppState.copyText(ctx, link, tr("لینک سرور کپی شد", "Server link copied"))
                    }
                }
            }
        }

        NgCard(title = tr("لینک سرور", "Server link")) {
            Text(
                link,
                fontSize = 10.5.sp, color = NG.Muted,
                style = Mono.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Normal)
            )
        }

        Spacer(Modifier.height(18.dp))
    }
}
