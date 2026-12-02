package top.netgozar.app.core

import android.content.Context
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresApi

/**
 * قفل برنامه: پین چهاررقمی + اثر انگشت (اگر گوشی داشته باشد).
 * رمز فقط به شکل هش ذخیره می‌شود، نه متن خام.
 */
object AppLock {

    private const val KEY_PIN_HASH = "lock_pin_hash"
    private const val KEY_PATTERN_HASH = "lock_pattern_hash"
    private const val KEY_METHOD = "lock_method"
    private const val KEY_ENABLED = "lock_enabled"
    private const val KEY_BIO = "lock_biometric"

    private fun s() = Prefs.raw()

    fun enabled(): Boolean = s().getBoolean(KEY_ENABLED, false)
    fun biometricOn(): Boolean = s().getBoolean(KEY_BIO, false)

    fun setEnabled(v: Boolean) {
        s().edit().putBoolean(KEY_ENABLED, v).apply()
        if (!v) clearPin()
    }

    fun setBiometric(v: Boolean) {
        s().edit().putBoolean(KEY_BIO, v).apply()
    }

    fun hasPin(): Boolean = s().getString(KEY_PIN_HASH, "").orEmpty().isNotEmpty()

    fun hasPattern(): Boolean = s().getString(KEY_PATTERN_HASH, "").orEmpty().isNotEmpty()

    /** pin | pattern */
    fun method(): String = s().getString(KEY_METHOD, if (hasPin()) "pin" else "pattern").orEmpty()

    fun setMethod(m: String) {
        s().edit().putString(KEY_METHOD, if (m == "pattern") "pattern" else "pin").apply()
    }

    fun setPattern(sequence: String) {
        s().edit()
            .putString(KEY_PATTERN_HASH, hash("pattern|$sequence"))
            .putString(KEY_METHOD, "pattern")
            .putBoolean(KEY_ENABLED, true)
            .apply()
    }

    fun checkPattern(sequence: String): Boolean {
        val saved = s().getString(KEY_PATTERN_HASH, "").orEmpty()
        return saved.isNotEmpty() && saved == hash("pattern|$sequence")
    }

    fun hasAnyLock(): Boolean = hasPin() || hasPattern()

    private fun hash(pin: String): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        return md.digest(("ng-lock|$pin|netgozar").toByteArray()).joinToString("") { "%02x".format(it) }
    }

    fun setPin(pin: String) {
        s().edit().putString(KEY_PIN_HASH, hash(pin)).putBoolean(KEY_ENABLED, true).apply()
    }

    fun clearPin() {
        s().edit().remove(KEY_PIN_HASH).remove(KEY_PATTERN_HASH).putBoolean(KEY_BIO, false).apply()
    }

    fun checkPin(pin: String): Boolean {
        val saved = s().getString(KEY_PIN_HASH, "").orEmpty()
        return saved.isNotEmpty() && saved == hash(pin)
    }

    /** آیا گوشی اثر انگشت/چهره دارد و ثبت شده است؟ */
    fun biometricAvailable(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 23) return false
        return try {
            val mm = if (Build.VERSION.SDK_INT >= 29) {
                ctx.getSystemService(android.hardware.fingerprint.FingerprintManager::class.java)
                    ?.isHardwareDetected == true
            } else {
                @Suppress("DEPRECATION")
                (ctx.getSystemService(Context.FINGERPRINT_SERVICE) as? android.hardware.fingerprint.FingerprintManager)
                    ?.isHardwareDetected == true
            }
            mm
        } catch (_: Throwable) {
            false
        }
    }

    /** نمایش دیالوگ اثر انگشت؛ onOk با موفقیت صدا زده می‌شود */
    @RequiresApi(Build.VERSION_CODES.P)
    fun promptBiometric(ctx: Context, title: String, onOk: () -> Unit) {
        try {
            val signal = CancellationSignal()
            val prompt = BiometricPrompt.Builder(ctx)
                .setTitle(title)
                .setNegativeButton("انصراف", ctx.mainExecutor) { _, _ -> }
                .build()
            prompt.authenticate(
                signal,
                ctx.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onOk()
                    }
                }
            )
        } catch (_: Throwable) {
        }
    }
}
