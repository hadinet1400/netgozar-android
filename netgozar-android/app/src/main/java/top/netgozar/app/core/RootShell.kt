package top.netgozar.app.core

import java.util.concurrent.TimeUnit

/**
 * اجرای دستورهای سیستمی با دسترسی روت (`su`).
 *
 * فقط برای «حالت روت» استفاده می‌شود. همهٔ فراخوانی‌ها مسدودکننده‌اند و
 * باید روی رشتهٔ کارگر اجرا شوند، نه رشتهٔ اصلی.
 */
object RootShell {

    data class Out(val code: Int, val text: String) {
        val ok: Boolean get() = code == 0
    }

    /** نتیجهٔ بررسی روت؛ null یعنی هنوز بررسی نشده */
    @Volatile private var cached: Boolean? = null

    /**
     * آیا `su` روی این گوشی کار می‌کند؟
     *
     * اولین بار ممکن است مدیر روت (مثلاً Magisk) پنجرهٔ اجازه باز کند؛
     * برای همین مهلت این بررسی کمی بلندتر است.
     */
    fun available(): Boolean {
        cached?.let { return it }
        val out = exec("id -u", 20_000)
        val ok = out.ok && out.text.trim() == "0"
        cached = ok
        return ok
    }

    /** پس از اعطا/لغو روت، دوباره بررسی شود */
    fun forget() {
        cached = null
    }

    /** اجرای یک دستور در پوستهٔ روت؛ خروجی ترکیبی stdout و stderr */
    fun exec(command: String, timeoutMs: Int = 15_000): Out {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            // خواندن تا بسته‌شدن جریان، خروجی دستورهای بلند را قطع نمی‌کند
            val text = process.inputStream.bufferedReader().use { it.readText() }
            val finished = process.waitFor(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            if (!finished) {
                try { process.destroyForcibly() } catch (_: Throwable) { }
                Out(-1, "timeout")
            } else {
                Out(process.exitValue(), text.take(8000))
            }
        } catch (t: Throwable) {
            try { process?.destroyForcibly() } catch (_: Throwable) { }
            Out(-1, t.message ?: t.javaClass.simpleName)
        }
    }

    /** چند دستور پشت سر هم؛ اولی که خطا بدهد اجرا متوقف نمی‌شود (خود دستور تصمیم می‌گیرد) */
    fun script(vararg lines: String, timeoutMs: Int = 20_000): Out =
        exec(lines.joinToString("\n"), timeoutMs)
}
