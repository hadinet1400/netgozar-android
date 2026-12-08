package top.netgozar.app.vpn

import android.util.Log
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger

/**
 * تنها مسیر صدا زدن هستهٔ بومی.
 *
 * چرا لازم است: `pingBatch` و `testXray` می‌توانند چند ثانیه تا چند دقیقه
 * طول بکشند و روی بعضی دستگاه‌ها هیچ‌وقت برنگردند. اگر همان رشته‌ای که
 * «وضعیت هسته»، «اتصال» و «عیب‌یابی» را صدا می‌زند درگیر تست پینگ شود،
 * کل برنامه به‌نظر هنگ می‌کند: وضعیت عوض نمی‌شود، «وصل» کار نمی‌کند و
 * گزارش هیچ‌وقت نمی‌آید.
 *
 * راه‌حل: دو مسیر جدا
 *  - **کنترل** ([call]): بارگذاری کتابخانه، اجرا/توقف هسته، وضعیت و نسخه.
 *    همیشه آزاد است و هیچ‌وقت پشت تست پینگ صف نمی‌شود.
 *  - **سنجش** ([probe]): تست پینگ دسته‌ای و تست تک‌سرور. اگر گیر کند، فقط
 *    همین مسیر «مشغول» علامت می‌خورد و بقیهٔ برنامه فوراً سراغ جایگزین
 *    (TCP) می‌رود.
 *
 * هر فراخوانی سقف زمانی سخت دارد؛ پس هیچ‌جا انتظار بی‌پایان وجود ندارد.
 */
object NativeLane {
    private const val TAG = "NG-Lane"

    /** پس از این مدت، مسیر سنجش دوباره امتحان می‌شود */
    private const val COOLDOWN_MS = 15_000L

    /** حداکثر فراخوانی در صف هر مسیر؛ از رشد بی‌نهایت صف جلوگیری می‌کند */
    private const val MAX_IN_FLIGHT = 3

    private fun lane(name: String): ExecutorService =
        Executors.newSingleThreadExecutor { r -> Thread(r, name).apply { isDaemon = true } }

    private val control = lane("ng-core-ctl")
    private val probeLane = lane("ng-core-probe")

    private val controlInFlight = AtomicInteger(0)
    private val probeInFlight = AtomicInteger(0)

    @Volatile private var busyUntil = 0L
    @Volatile private var lastCallAt = 0L
    @Volatile private var lastTimeoutLabel = ""

    /** آیا مسیر سنجش الان مشغول/قفل است؟ */
    fun busy(): Boolean = System.currentTimeMillis() < busyUntil

    /** چند فراخوانی سنجش هنوز در حال اجراست (حتی اگر از سقف زمانی گذشته باشد) */
    fun probeRunning(): Boolean = probeInFlight.get() > 0

    /**
     * صبر تا آزادشدن مسیر سنجش.
     *
     * هستهٔ Xray هم‌زمان دو کار سنگین را تحمل نمی‌کند: اگر `pingBatch`
     * هنوز داخل کتابخانهٔ بومی باشد و همان لحظه `runXray` صدا زده شود،
     * پردازه ممکن است به‌طور کامل بسته شود (کرش بدون پیام). «اتصال
     * هوشمند» دقیقاً همین ترتیب را دارد: اول تست، بعد اتصال. این تابع
     * بین آن دو، فاصلهٔ امن می‌سازد.
     */
    fun awaitProbeIdle(timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (probeInFlight.get() > 0) {
            if (System.currentTimeMillis() >= deadline) return false
            try { Thread.sleep(100) } catch (_: InterruptedException) {
                return probeInFlight.get() == 0
            }
        }
        return true
    }

    /** چه مدت از آخرین فراخوانی گذشته است */
    fun idleFor(): Long = System.currentTimeMillis() - lastCallAt

    /** نام آخرین فراخوانی که از سقف زمانی گذشت (برای گزارش) */
    fun lastTimeout(): String = lastTimeoutLabel

    /** فراخوانی روی مسیر کنترل — هرگز پشت تست پینگ صف نمی‌شود */
    fun <T> call(label: String, timeoutMs: Long, block: () -> T): T? =
        run(control, controlInFlight, label, timeoutMs, block, marksBusy = false)

    /** فراخوانی روی مسیر سنجش — اگر مشغول باشد فوراً `null` می‌دهد */
    fun <T> probe(label: String, timeoutMs: Long, block: () -> T): T? {
        if (busy()) {
            Log.w(TAG, "$label skipped: probe lane busy")
            return null
        }
        // از همان لحظهٔ شروع «مشغول» علامت می‌خورد. قبلاً فقط پس از گذشتن
        // سقف زمانی علامت می‌خورد و در این فاصله درخواست دوم هم روی همان
        // مسیر تک‌رشته‌ای صف می‌شد؛ دو تست هم‌زمان داخل کتابخانهٔ بومی یکی
        // از دلایل بسته‌شدن بی‌پیام برنامه بود.
        busyUntil = System.currentTimeMillis() + timeoutMs + 5_000L
        return run(probeLane, probeInFlight, label, timeoutMs, block, marksBusy = true)
    }

    private fun <T> run(
        exec: ExecutorService,
        inFlight: AtomicInteger,
        label: String,
        timeoutMs: Long,
        block: () -> T,
        marksBusy: Boolean
    ): T? {
        if (inFlight.get() >= MAX_IN_FLIGHT) {
            Log.w(TAG, "$label skipped: too many in flight")
            return null
        }
        inFlight.incrementAndGet()
        val fut = try {
            exec.submit(Callable {
                try {
                    block()
                } finally {
                    inFlight.decrementAndGet()
                    // فراخوانی تمام شد؛ مسیر سنجش فوراً آزاد می‌شود
                    if (marksBusy) busyUntil = 0L
                }
            })
        } catch (t: Throwable) {
            inFlight.decrementAndGet()
            Log.w(TAG, "$label submit failed: ${t.message}")
            return null
        }
        return try {
            val v = fut.get(timeoutMs, TimeUnit.MILLISECONDS)
            lastCallAt = System.currentTimeMillis()
            v
        } catch (_: TimeoutException) {
            // رشته را نمی‌کشیم: فراخوانی بومی با interrupt رها نمی‌شود.
            // فقط دیگر منتظرش نمی‌مانیم؛ اگر سنجش بود، مسیر مدتی مشغول می‌ماند.
            if (marksBusy) busyUntil = System.currentTimeMillis() + COOLDOWN_MS
            lastCallAt = System.currentTimeMillis()
            lastTimeoutLabel = label
            Log.w(TAG, "$label timed out (${timeoutMs}ms)")
            try { top.netgozar.app.core.LogBook.warn("core call timed out: $label") } catch (_: Throwable) { }
            null
        } catch (t: Throwable) {
            lastCallAt = System.currentTimeMillis()
            Log.w(TAG, "$label failed: ${t.message}")
            null
        }
    }
}
