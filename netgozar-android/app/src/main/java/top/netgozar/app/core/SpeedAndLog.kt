package top.netgozar.app.core

import java.io.BufferedInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

/**
 * تست سرعت ساده و امن: یک فایل آزمایشی از CDN عمومی دانلود می‌کند و
 * سرعت واقعی مسیر فعلی (با تونل یا بدون آن) را اندازه می‌گیرد.
 * هیچ داده‌ای از کاربر ارسال نمی‌شود.
 */
object SpeedTest {
    private fun testUrl(bytes: Long) = "https://speed.cloudflare.com/__down?bytes=$bytes"

    data class Result(val mbps: Double, val seconds: Double, val bytes: Long, val ok: Boolean, val error: String = "")

    fun run(
        cancel: AtomicBoolean = AtomicBoolean(false),
        progress: (Long) -> Unit = {},
        bytes: Long = 10_000_000L
    ): Result {
        var conn: HttpURLConnection? = null
        val maxBytes = bytes.coerceIn(500_000L, 20_000_000L)
        return try {
            val start = System.nanoTime()
            conn = (URL(testUrl(maxBytes)).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 15000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "NetGozar/1.6.5 (Android)")
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = conn.responseCode
            if (code !in 200..299) return Result(0.0, 0.0, 0, false, "سرور تست پاسخ نداد")
            val total = conn.contentLengthLong.takeIf { it > 0 }?.coerceAtMost(maxBytes) ?: maxBytes
            val buf = ByteArray(64 * 1024)
            var got = 0L
            BufferedInputStream(conn.inputStream, 64 * 1024).use { input ->
                while (got < total) {
                    if (cancel.get()) break
                    val n = input.read(buf)
                    if (n <= 0) break
                    got += n
                    progress(got)
                }
            }
            val secs = (System.nanoTime() - start) / 1_000_000_000.0
            val mbps = if (secs > 0) (got * 8.0 / 1_000_000.0) / secs else 0.0
            Result(mbps, secs, got, got > 0, if (got <= 0) "دانلود انجام نشد" else "")
        } catch (e: Exception) {
            Result(0.0, 0.0, 0, false, Net.friendly(e))
        } finally {
            try { conn?.disconnect() } catch (_: Exception) { }
        }
    }
}

/** دفترچهٔ لاگ درون‌برنامه‌ای — آخرین ۳۰۰ رویداد در حافظه و روی دیسک */
object LogBook {
    data class Entry(val at: Long, val level: String, val text: String)

    private const val MAX = 300
    private const val FILE = "ng.log"
    private val items = ArrayDeque<Entry>()

    @Synchronized
    fun add(level: String, text: String) {
        val e = Entry(System.currentTimeMillis(), level, text)
        items.addLast(e)
        while (items.size > MAX) items.removeFirst()
        val ctx = AppState.context()
        if (ctx != null) {
            try {
                ctx.openFileOutput(FILE, android.content.Context.MODE_APPEND).use {
                    it.write(("${e.at}|${e.level}|${e.text}\n").toByteArray())
                }
            } catch (_: Exception) { }
        }
    }

    fun info(t: String) = add("info", t)
    fun warn(t: String) = add("warn", t)
    fun error(t: String) = add("error", t)

    @Synchronized
    fun list(): List<Entry> = items.toList()

    @Synchronized
    fun clear() {
        items.clear()
        try { AppState.context()?.openFileOutput(FILE, android.content.Context.MODE_PRIVATE)?.close() } catch (_: Exception) { }
    }

    fun text(): String = list().joinToString("\n") {
        val d = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
        "${d.format(java.util.Date(it.at))}  ${it.level.uppercase().take(4)}  ${it.text}"
    }
}
