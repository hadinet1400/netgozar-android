package top.netgozar.app.ui

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.Intents

/**
 * صفحهٔ دوربین اسکنر:
 *  • همیشه عمودی باز می‌شود.
 *  • پایین صفحه دکمهٔ «گالری» دارد تا کاربر بدون دوربین هم بتواند
 *    عکس QR را از گوشی انتخاب کند.
 */
class CapturePortraitActivity : CaptureActivity() {

    private var picking = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        addGalleryButton()
    }

    private fun addGalleryButton() {
        try {
            val root = findViewById<ViewGroup>(android.R.id.content) ?: return
            val density = resources.displayMetrics.density
            val btn = Button(this).apply {
                text = "گالری"
                textSize = 15f
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    cornerRadius = 26f * density
                    setColor(Color.parseColor("#D91E3A4F"))
                    setStroke((1 * density).toInt(), Color.parseColor("#664FD1C5"))
                }
                setOnClickListener { pickFromGallery() }
            }
            val lp = FrameLayout.LayoutParams(
                (140 * density).toInt(),
                (48 * density).toInt(),
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            )
            lp.bottomMargin = (46 * density).toInt()
            root.addView(btn, lp)
        } catch (_: Throwable) {
            // اگر چیزی غیرمنتظره بود، اسکنر بدون دکمهٔ گالری کار می‌کند
        }
    }

    private fun pickFromGallery() {
        if (picking) return
        picking = true
        try {
            val intent = if (Build.VERSION.SDK_INT >= 33) {
                Intent(android.provider.MediaStore.ACTION_PICK_IMAGES).apply {
                    type = "image/*"
                }
            } else {
                Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "image/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                }
            }
            startActivityForResult(intent, REQ_GALLERY)
        } catch (_: Throwable) {
            picking = false
            finish()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_GALLERY) return
        picking = false
        if (resultCode != Activity.RESULT_OK) return
        val uri = data?.data ?: return
        val text = decodeQrFromUri(uri)
        if (text.isNullOrBlank()) {
            top.netgozar.app.core.AppState.toast("در این عکس کد QR پیدا نشد")
            return
        }
        val out = Intent().apply { putExtra(Intents.Scan.RESULT, text) }
        setResult(Activity.RESULT_OK, out)
        finish()
    }

    private companion object {
        const val REQ_GALLERY = 7311
    }
}
