package top.netgozar.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import top.netgozar.app.core.AppState

/**
 * اسکنر QR/بارکد: نتیجه می‌تواند لینک سرور (vmess/vless/trojan/ss)،
 * لینک اشتراک (http) یا متن چندخطی باشد. AppState.addLinks همه را می‌فهمد.
 */
@Composable
fun rememberQrScanner(onText: (String) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val text = result?.contents?.trim().orEmpty()
        if (text.isNotEmpty()) onText(text)
    }
    return {
        val opts = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES)
            setPrompt("NetGozar")
            setBeepEnabled(false)
            setOrientationLocked(false)
        }
        try {
            launcher.launch(opts)
        } catch (t: Throwable) {
            AppState.toast("اسکنر باز نشد")
        }
    }
}
