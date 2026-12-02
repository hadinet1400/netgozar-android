package top.netgozar.app.core

import android.content.Context
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresApi
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * قفل برنامه: پین چهاررقمی یا الگوی ۹نقطه‌ای، به‌همراه اثر انگشت.
 *
 * امنیت:
 *  • رمز هرگز به‌صورت متن خام ذخیره نمی‌شود؛ PBKDF2-HMAC-SHA256 با نمک
 *    تصادفی و ۱۲۰٬۰۰۰ دور استخراج می‌شود.
 *  • مقایسه در زمان ثابت انجام می‌شود تا از حملات زمان‌سنجی جلوگیری شود.
 *  • بعد از چند تلاش ناموفق، ورود برای مدتی قفل می‌شود (ضد حدس زدن).
 *  • هش قدیمی SHA-256 هنوز خوانده می‌شود و در اولین ورود موفق به‌روز می‌شود.
 */
object AppLock {

    private const val KEY_PIN_HASH = "lock_pin_hash"
    private const val KEY_PATTERN_HASH = "lock_pattern_hash"
    private const val KEY_METHOD = "lock_method"
    private const val KEY_ENABLED = "lock_enabled"
    private const val KEY_BIO = "lock_biometric"
    private const val KEY_FAILS = "lock_fails"
    private const val KEY_BLOCK_UNTIL = "lock_block_until"

    private const val ITERATIONS = 120_000
    private const val MAX_FAILS = 5

    private fun s() = Prefs.raw()

    fun enabled(): Boolean = s().getBoolean(KEY_ENABLED, false)
    fun biometricOn(): Boolean = s().getBoolean(KEY_BIO, false)

    /** روشن/خاموش کردن قفل؛ رمز پاک نمی‌شود تا با روشن کردن دوباره همان کار کند */
    fun setEnabled(v: Boolean) {
        s().edit().putBoolean(KEY_ENABLED, v).apply()
    }

    fun setBiometric(v: Boolean) {
        s().edit().putBoolean(KEY_BIO, v).apply()
    }

    fun hasPin(): Boolean = s().getString(KEY_PIN_HASH, "").orEmpty().isNotEmpty()
    fun hasPattern(): Boolean = s().getString(KEY_PATTERN_HASH, "").orEmpty().isNotEmpty()

    /** روشی که واقعاً رمزش تنظیم شده؛ اگر روش انتخابی خالی بود، دیگری برگردانده می‌شود */
    fun activeMethod(): String {
        val m = s().getString(KEY_METHOD, "").orEmpty()
        if (m == "pattern" && hasPattern()) return "pattern"
        if (m == "pin" && hasPin()) return "pin"
        return when {
            hasPin() -> "pin"
            hasPattern() -> "pattern"
            else -> "pin"
        }
    }

    fun method(): String = activeMethod()

    fun setMethod(m: String) {
        s().edit().putString(KEY_METHOD, if (m == "pattern") "pattern" else "pin").apply()
    }

    fun setPattern(sequence: String) {
        val normalized = sequence.trim()
        s().edit()
            .putString(KEY_PATTERN_HASH, hash(normalized, "pattern"))
            .putString(KEY_METHOD, "pattern")
            .putBoolean(KEY_ENABLED, true)
            .putInt(KEY_FAILS, 0)
            .putLong(KEY_BLOCK_UNTIL, 0L)
            .apply()
    }

    fun checkPattern(sequence: String): Boolean = verify(KEY_PATTERN_HASH, sequence, "pattern")

    fun hasAnyLock(): Boolean = hasPin() || hasPattern()

    fun setPin(pin: String) {
        s().edit()
            .putString(KEY_PIN_HASH, hash(pin, "pin"))
            .putString(KEY_METHOD, "pin")
            .putBoolean(KEY_ENABLED, true)
            .putInt(KEY_FAILS, 0)
            .putLong(KEY_BLOCK_UNTIL, 0L)
            .apply()
    }

    fun clearAll() {
        s().edit()
            .remove(KEY_PIN_HASH).remove(KEY_PATTERN_HASH)
            .putBoolean(KEY_ENABLED, false)
            .putBoolean(KEY_BIO, false)
            .putInt(KEY_FAILS, 0).putLong(KEY_BLOCK_UNTIL, 0L)
            .apply()
    }

    fun checkPin(pin: String): Boolean = verify(KEY_PIN_HASH, pin, "pin")

    /* ---------------- ضد حدس زدن ---------------- */

    /** ثانیه‌های باقی‌ماندهٔ قفل موقت؛ صفر یعنی آزاد */
    fun blockedForSeconds(): Int {
        val until = s().getLong(KEY_BLOCK_UNTIL, 0L)
        val left = until - System.currentTimeMillis()
        return if (left > 0) ((left + 999) / 1000).toInt() else 0
    }

    private fun recordFail() {
        val fails = s().getInt(KEY_FAILS, 0) + 1
        val delayMs = when {
            fails >= 10 -> 5 * 60_000L
            fails >= 7 -> 60_000L
            fails >= MAX_FAILS -> 30_000L
            else -> 0L
        }
        s().edit()
            .putInt(KEY_FAILS, fails)
            .putLong(KEY_BLOCK_UNTIL, if (delayMs > 0) System.currentTimeMillis() + delayMs else 0L)
            .apply()
    }

    private fun recordSuccess() {
        s().edit().putInt(KEY_FAILS, 0).putLong(KEY_BLOCK_UNTIL, 0L).apply()
    }

    private fun verify(key: String, secret: String, kind: String): Boolean {
        if (blockedForSeconds() > 0) return false
        val saved = s().getString(key, "").orEmpty()
        if (saved.isEmpty()) return false
        val ok = if (saved.startsWith("pbkdf2\$")) verifyPbkdf2(saved, secret) else legacyMatch(saved, secret)
        if (ok) {
            recordSuccess()
            // هش قدیمی در اولین ورود موفق به الگوریتم قوی‌تر ارتقا می‌یابد
            if (!saved.startsWith("pbkdf2\$")) {
                s().edit().putString(key, hash(secret, kind)).apply()
            }
        } else {
            recordFail()
        }
        return ok
    }

    /* ---------------- هش ---------------- */

    /**
     * pbkdf2$algo$iter$saltB64$hashB64
     * algo: s = SHA-256 (اندروید ۸ به بالا) و a = SHA-1 (نسخه‌های قدیمی‌تر)
     */
    private fun hash(secret: String, kind: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val (tag, algo) = pbkdf2Algo()
        val digest = pbkdf2(algo, "ng-lock|$kind|$secret", salt, ITERATIONS)
        return "pbkdf2\$$tag\$$ITERATIONS\$" + b64(salt) + "\$" + b64(digest)
    }

    private fun verifyPbkdf2(saved: String, secret: String): Boolean = try {
        val parts = saved.split('$')
        if (parts.size != 5) false else {
            val algo = if (parts[1] == "a") "PBKDF2WithHmacSHA1" else "PBKDF2WithHmacSHA256"
            val iter = parts[2].toInt().coerceIn(1_000, 1_000_000)
            val salt = unb64(parts[3])
            val expected = unb64(parts[4])
            // نوع رمز را از هش نمی‌خوانیم؛ هر دو حالت امتحان می‌شود
            listOf("pin", "pattern").any { k ->
                val d = pbkdf2(algo, "ng-lock|$k|$secret", salt, iter)
                MessageDigest.isEqual(d, expected)
            }
        }
    } catch (_: Throwable) { false }

    /** الگوریتم موجود روی همین دستگاه */
    private fun pbkdf2Algo(): Pair<String, String> = try {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        "s" to "PBKDF2WithHmacSHA256"
    } catch (_: Throwable) {
        "a" to "PBKDF2WithHmacSHA1"
    }

    /** سازگاری با نسخه‌های قبلی: sha256("ng-lock|$secret|netgozar") */
    private fun legacyMatch(saved: String, secret: String): Boolean {
        val md = MessageDigest.getInstance("SHA-256")
        val got = md.digest(("ng-lock|$secret|netgozar").toByteArray())
            .joinToString("") { "%02x".format(it) }
        return MessageDigest.isEqual(saved.toByteArray(), got.toByteArray())
    }

    private fun pbkdf2(algo: String, password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        return SecretKeyFactory.getInstance(algo).generateSecret(spec).encoded
    }

    private fun b64(b: ByteArray): String = android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP)
    private fun unb64(s: String): ByteArray = android.util.Base64.decode(s, android.util.Base64.NO_WRAP)

    /* ---------------- اثر انگشت ---------------- */

    /** آیا گوشی سنسور اثر انگشت دارد و اثر انگشت ثبت شده است؟ */
    fun biometricAvailable(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 23) return false
        return try {
            @Suppress("DEPRECATION")
            val fm = ctx.getSystemService(Context.FINGERPRINT_SERVICE) as? android.hardware.fingerprint.FingerprintManager
            fm != null && fm.isHardwareDetected && fm.hasEnrolledFingerprints()
        } catch (_: Throwable) {
            false
        }
    }

    /** نمایش دیالوگ اثر انگشت؛ onOk فقط با موفقیت صدا زده می‌شود */
    @RequiresApi(Build.VERSION_CODES.P)
    fun promptBiometric(ctx: Context, title: String, onOk: () -> Unit, onFail: () -> Unit = {}) {
        try {
            val activity = ctx as? android.app.Activity
            if (activity == null) { onFail(); return }
            val signal = CancellationSignal()
            val prompt = BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setSubtitle("")
                .setNegativeButton("انصراف", activity.mainExecutor) { _, _ -> onFail() }
                .build()
            prompt.authenticate(
                signal,
                activity.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onOk()
                    }
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onFail()
                    }
                }
            )
        } catch (_: Throwable) {
            onFail()
        }
    }
}
