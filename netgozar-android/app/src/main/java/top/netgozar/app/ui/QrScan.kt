package top.netgozar.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import top.netgozar.app.core.AppState

/**
 * خواندن کد QR از روی عکس.
 *
 * برنامه به دوربین دسترسی ندارد: کاربر عکسی را که از قبل دارد (اسکرین‌شات
 * لینک سرور یا عکس کد QR) انتخاب می‌کند و متن داخل آن خوانده می‌شود.
 * انتخاب عکس با انتخابگر سیستم انجام می‌شود و هیچ مجوز ذخیره‌سازی یا
 * دوربینی لازم ندارد.
 *
 * نتیجه می‌تواند لینک سرور، لینک اشتراک یا متن چندخطی باشد.
 */
@Composable
fun rememberQrScanner(onText: (String) -> Unit): () -> Unit =
    rememberGalleryScanner(onText)

/** انتخاب عکس و خواندن QR داخل آن */
@Composable
fun rememberGalleryScanner(onText: (String) -> Unit): () -> Unit {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val text = decodeQrFromUri(uri)
            if (text.isNullOrBlank()) AppState.toast("در این عکس کد QR پیدا نشد") else onText(text)
        }
    }
    return {
        try {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (t: Throwable) {
            AppState.toast("انتخاب عکس باز نشد")
        }
    }
}

/** خواندن QR از یک تصویر گالری */
fun decodeQrFromUri(uri: Uri): String? {
    val ctx = AppState.context() ?: return null
    return try {
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        decodeQrFromBitmap(bmp)
    } catch (_: Throwable) {
        null
    }
}

fun decodeQrFromBitmap(bmp: Bitmap): String? {
    return try {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val source = RGBLuminanceSource(w, h, pixels)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        MultiFormatReader().decodeWithState(bitmap).text
    } catch (_: Throwable) {
        null
    }
}
