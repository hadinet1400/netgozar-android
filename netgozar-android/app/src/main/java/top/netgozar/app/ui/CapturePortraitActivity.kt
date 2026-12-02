package top.netgozar.app.ui

import android.content.pm.ActivityInfo
import android.os.Bundle
import com.journeyapps.barcodescanner.CaptureActivity

/**
 * صفحهٔ دوربین اسکنر — همیشه عمودی باز می‌شود.
 * قبلاً دوربین افقی می‌آمد و کاربر باید گوشی را می‌چرخاند.
 */
class CapturePortraitActivity : CaptureActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
}
