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

    /**
     * اثر انگشت به‌تنهایی و بدون رمز جایگزین خطرناک است: اگر حسگر از کار
     * بیفتد یا انگشت ثبت‌شده پاک شود، کاربر قفل نمی‌شود یا دسترسی‌اش را
     * از دست می‌دهد. پس اثر انگشت فقط وقتی روش قفل اصلی است که پین یا
     * الگو هم تنظیم شده باشد.
     */
    fun bioOnly(): Boolean =
        s().getString(KEY_METHOD, "").orEmpty() == "bio" && biometricOn() && (hasPin() || hasPattern())

    /** روشی که واقعاً رمزش تنظیم شده؛ اگر روش انتخابی خالی بود، دیگری برگردانده می‌شود */
    fun activeMethod(): String {
        val m = s().getString(KEY_METHOD, "").orEmpty()
        if (m == "bio" && bioOnly()) return "bio"
        if (m == "pattern" && hasPattern()) return "pattern"
        if (m == "pin" && hasPin()) return "pin"
        return when {
            hasPin() -> "pin"
            hasPattern() -> "pattern"
            bioOnly() -> "bio"
            else -> "pin"
        }
    }

    fun method(): String = activeMethod()

    fun setMethod(m: String) {
        val v = when (m) {
            "pattern" -> "pattern"
            "bio" -> "bio"
            else -> "pin"
        }
        s().edit().putString(KEY_METHOD, v).apply()
    }

    /**
     * قفل فقط با اثر انگشت: پین و الگو لازم نیست و ورود تنها با
     * حسگر گوشی انجام می‌شود. برای این کار باید حسگر واقعاً در دسترس باشد.
     */
    fun setBioOnly(ctx: Context, force: Boolean = false): Boolean {
        // پیش‌نیاز: پین یا الگو باید از قبل تنظیم شده باشد
        if (!hasPin() && !hasPattern()) return false
        if (!force && !biometricAvailable(ctx)) return false
        s().edit()
            .putString(KEY_METHOD, "bio")
            .putBoolean(KEY_BIO, true)
            .putBoolean(KEY_ENABLED, true)
            .putInt(KEY_FAILS, 0)
            .putLong(KEY_BLOCK_UNTIL, 0L)
            .apply()
        return true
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

    fun hasAnyLock(): Boolean = hasPin() || hasPattern() || bioOnly()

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
            .remove(KEY_PIN_HASH).remove(KEY_PATTERN_HASH).remove(KEY_METHOD)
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

    /** وضعیت بیومتریک دستگاه — برای پیام دقیق در تنظیمات */
    enum class BioStatus { READY, NO_HARDWARE, NOT_ENROLLED, NO_LOCK, UNSUPPORTED }

    /**
     * آیا بیومتریک (اثر انگشت) قابل استفاده است؟
     * ابتدا BiometricManager جدید (اندروید ۱۰+) و بعد FingerprintManager قدیمی
     * بررسی می‌شود؛ روی گوشی‌های با سنسور زیر نمایشگر، روش قدیمی «ندارد»
     * برمی‌گرداند و همین باعث پیام اشتباه «این گوشی حسگر ندارد» می‌شد.
     */
    fun biometricStatus(ctx: Context): BioStatus {
        if (Build.VERSION.SDK_INT < 23) return BioStatus.UNSUPPORTED
        // بدون قفل صفحهٔ گوشی، بیومتریک قابل استفاده نیست
        try {
            val km = ctx.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
            if (km != null && !km.isDeviceSecure) return BioStatus.NO_LOCK
        } catch (_: Throwable) { }

        var bmResult: BioStatus? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val bm = ctx.getSystemService(android.hardware.biometrics.BiometricManager::class.java)
                if (bm != null) {
                    // مقادیر عددی ثابت‌های BIOMETRIC_STRONG/WEAK؛ کلاس Authenticators
                    // فقط از اندروید ۱۱ هست و روی ۱۰ خطا می‌داد.
                    val strong = bm.canAuthenticate(0x000F)
                    if (strong == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS) {
                        return BioStatus.READY
                    }
                    val weak = bm.canAuthenticate(0x00FF)
                    if (weak == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS) {
                        return BioStatus.READY
                    }
                    bmResult = when {
                        strong == android.hardware.biometrics.BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE &&
                            weak == android.hardware.biometrics.BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                            BioStatus.NO_HARDWARE
                        strong == android.hardware.biometrics.BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ||
                            weak == android.hardware.biometrics.BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                            BioStatus.NOT_ENROLLED
                        else -> BioStatus.UNSUPPORTED
                    }
                }
            } catch (_: Throwable) {
                // به مسیر قدیمی می‌افتیم
            }
        }

        // روی بعضی گوشی‌ها (خصوصاً سنسور زیر نمایشگر و اندروید ۱۰) مدیر
        // بیومتریک جدید «در دسترس نیست» می‌گوید در حالی که حسگر کار می‌کند.
        // پس اگر نتیجه قطعی «سخت‌افزار نیست» نبود، روش قدیمی را هم می‌پرسیم.
        val legacy: BioStatus = try {
            @Suppress("DEPRECATION")
            val fm = ctx.getSystemService(Context.FINGERPRINT_SERVICE) as? android.hardware.fingerprint.FingerprintManager
            when {
                fm == null || !fm.isHardwareDetected -> BioStatus.NO_HARDWARE
                !fm.hasEnrolledFingerprints() -> BioStatus.NOT_ENROLLED
                else -> BioStatus.READY
            }
        } catch (_: Throwable) {
            BioStatus.UNSUPPORTED
        }
        if (legacy == BioStatus.READY) return BioStatus.READY
        // نتیجهٔ «ثبت نشده» دقیق‌تر از «پشتیبانی نمی‌شود» است
        return when {
            bmResult == BioStatus.NOT_ENROLLED || legacy == BioStatus.NOT_ENROLLED -> BioStatus.NOT_ENROLLED
            bmResult == BioStatus.NO_HARDWARE && legacy == BioStatus.NO_HARDWARE -> BioStatus.NO_HARDWARE
            bmResult == BioStatus.NO_HARDWARE || legacy == BioStatus.NO_HARDWARE -> BioStatus.NO_HARDWARE
            else -> bmResult ?: legacy
        }
    }

    fun biometricAvailable(ctx: Context): Boolean = biometricStatus(ctx) == BioStatus.READY

    /**
     * یک‌بار پس از آپدیت: نسخه‌های قدیمی روی گوشی‌های با سنسور زیر نمایشگر
     * اشتباه «حسگر ندارد» می‌گفتند و گزینهٔ اثر انگشت خاموش می‌ماند.
     * اگر کاربر قفل دارد و قبلاً هرگز انتخابی ثبت نشده، اثر انگشت را روشن کن.
     */
    /**
     * نسخه‌های ۳٫۲ و ۳٫۳ اجازه می‌دادند قفل فقط با اثر انگشت و بدون هیچ
     * رمز جایگزینی روشن شود. از این نسخه، اثر انگشت بدون پین یا الگو
     * معتبر نیست؛ برای اینکه آن کاربران بیرون از برنامه قفل نشوند، قفلشان
     * یک‌بار برداشته می‌شود تا خودشان با پین/الگو از نو تنظیم کنند.
     */
    fun migrateLegacyBioOnly() {
        try {
            val m = s().getString(KEY_METHOD, "").orEmpty()
            if (m == "bio" && !hasPin() && !hasPattern()) {
                clearAll()
            }
        } catch (_: Throwable) { }
    }

    fun migrateBiometricDefault(ctx: Context) {
        try {
            if (!s().contains(KEY_BIO) && enabled() && hasAnyLock() && biometricAvailable(ctx)) {
                setBiometric(true)
            }
        } catch (_: Throwable) { }
    }

    /** نمایش دیالوگ اثر انگشت سیستمی (اندروید ۹+)؛ onOk فقط با موفقیت صدا زده می‌شود */
    @RequiresApi(Build.VERSION_CODES.P)
    fun promptBiometric(ctx: Context, title: String, onOk: () -> Unit, onFail: () -> Unit = {}) {
        try {
            val activity = ctx as? android.app.Activity
            if (activity == null) { onFail(); return }
            val signal = CancellationSignal()
            val prompt = BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setSubtitle("")
                .setNegativeButton(if (Prefs.language == "en") "Cancel" else "انصراف", activity.mainExecutor) { _, _ -> onFail() }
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

    /**
     * اثر انگشت روی همهٔ نسخه‌ها: اندروید ۹ به بالا با دیالوگ سیستمی و
     * اندروید ۶ تا ۸ با حسگر قدیمی (FingerprintManager). قبلاً روی گوشی‌های
     * اندروید ۷ و ۸ گزینه نمایش داده می‌شد ولی دکمه هیچ کاری نمی‌کرد.
     */
    fun promptFingerprint(ctx: Context, title: String, onOk: () -> Unit, onFail: () -> Unit = {}) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            promptBiometric(ctx, title, onOk, onFail)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            promptLegacyFingerprint(ctx, title, onOk, onFail)
        } else {
            onFail()
        }
    }

    @RequiresApi(Build.VERSION_CODES.M)
    private fun promptLegacyFingerprint(ctx: Context, title: String, onOk: () -> Unit, onFail: () -> Unit) {
        val activity = ctx as? android.app.Activity
        if (activity == null) { onFail(); return }
        try {
            @Suppress("DEPRECATION")
            val fm = ctx.getSystemService(Context.FINGERPRINT_SERVICE)
                as? android.hardware.fingerprint.FingerprintManager
            if (fm == null) { onFail(); return }

            val signal = CancellationSignal()
            var done = false
            val en = Prefs.language == "en"

            @Suppress("DEPRECATION")
            val dialog = android.app.AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(if (en) "Touch the fingerprint sensor" else "انگشت خود را روی حسگر بگذارید")
                .setNegativeButton(if (en) "Cancel" else "انصراف") { d, _ ->
                    d.dismiss()
                    try { signal.cancel() } catch (_: Throwable) { }
                    if (!done) { done = true; onFail() }
                }
                .setOnCancelListener {
                    try { signal.cancel() } catch (_: Throwable) { }
                    if (!done) { done = true; onFail() }
                }
                .create()

            fm.authenticate(
                null,
                signal,
                0,
                object : android.hardware.fingerprint.FingerprintManager.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: android.hardware.fingerprint.FingerprintManager.AuthenticationResult?) {
                        if (done) return
                        done = true
                        try { dialog.dismiss() } catch (_: Throwable) { }
                        onOk()
                    }

                    override fun onAuthenticationError(errMsgId: Int, errString: CharSequence?) {
                        if (done) return
                        done = true
                        try { dialog.dismiss() } catch (_: Throwable) { }
                        onFail()
                    }
                },
                null
            )
            dialog.show()
        } catch (_: Throwable) {
            onFail()
        }
    }
}
