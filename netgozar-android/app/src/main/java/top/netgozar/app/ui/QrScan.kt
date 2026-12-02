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
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import top.netgozar.app.core.AppState

/**
 * اسکنر QR/بارکد:
 *  - دوربین عمودی باز می‌شود (صفحه چرخانده نمی‌شود)
 *  - امکان انتخاب عکس از گالری هم هست
 * نتیجه می‌تواند لینک سرور، لینک اشتراک یا متن چندخطی باشد.
 */
@Composable
fun rememberQrScanner(onText: (String) -> Unit): () -> Unit {
    val camera = rememberLauncherForActivityResult(ScanContract()) { result ->
        val text = result?.contents?.trim().orEmpty()
        if (text.isNotEmpty()) onText(text)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val text = decodeQrFromUri(uri)
            if (text.isNullOrBlank()) {
                AppState.toast("در این عکس کد QR پیدا نشد")
            } else {
                onText(text)
            }
        }
    }
    return {
        val opts = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES)
            setPrompt("NetGozar")
            setBeepEnabled(false)
            // دوربین عمودی باز می‌شود؛ قبلاً افقی بود
            setOrientationLocked(false)
            setBarcodeImageEnabled(true)
            setCaptureActivity(CapturePortraitActivity::class.java)
        }
        try {
            camera.launch(opts)
        } catch (t: Throwable) {
            AppState.toast("اسکنر باز نشد")
        }
    }
}

/** اسکن از گالری (دکمهٔ جداگانه) */
@Composable
fun rememberGalleryScanner(onText: (String) -> Unit): () -> Unit {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val text = decodeQrFromUri(uri)
            if (text.isNullOrBlank()) AppState.toast("در این عکس کد QR پیدا نشد") else onText(text)
        }
    }
    return {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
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
