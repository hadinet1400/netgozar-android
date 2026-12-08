package top.netgozar.app.core

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * دانلودر درون‌برنامه‌ای.
 *
 * دانلود از خود برنامه انجام می‌شود (نه سرویس دانلود سیستم) تا وقتی تونل
 * روشن است، ترافیکش هم از تونل عبور کند و سایت‌های تحریمی باز شوند.
 * فایل نهایی در پوشهٔ Downloads/NetGozar ذخیره می‌شود و دانلود قطع‌شده
 * از همان‌جا ادامه پیدا می‌کند.
 */
object Downloader {

    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

    enum class State { RUNNING, DONE, FAILED, CANCELLED }

    data class Job(
        val id: String,
        val url: String,
        val name: String,
        val total: Long = -1L,
        val done: Long = 0L,
        val state: State = State.RUNNING,
        val error: String = "",
        val path: String = "",
        val speed: Long = 0L,
        val at: Long = System.currentTimeMillis()
    ) {
        val percent: Int
            get() = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else 0
        val active: Boolean get() = state == State.RUNNING
    }

    private val _jobs = MutableStateFlow<List<Job>>(emptyList())
    val jobs: StateFlow<List<Job>> = _jobs

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tasks = ConcurrentHashMap<String, kotlinx.coroutines.Job>()

    /** شروع دانلود؛ شناسهٔ کار برگردانده می‌شود */
    fun start(url: String, name: String? = null): String? {
        val clean = url.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) return null
        val id = UUID.randomUUID().toString()
        val display = sanitize(name?.takeIf { it.isNotBlank() } ?: nameFromUrl(clean))
        _jobs.update { (listOf(Job(id, clean, display)) + it).take(40) }
        val task = scope.launch { run(id, clean, display) }
        tasks[id] = task
        return id
    }

    fun cancel(id: String) {
        tasks[id]?.cancel()
        tasks.remove(id)
        _jobs.update { list -> list.map { if (it.id == id && it.active) it.copy(state = State.CANCELLED, speed = 0) else it } }
    }

    fun remove(id: String) {
        cancel(id)
        _jobs.update { list -> list.filterNot { it.id == id } }
    }

    fun clearFinished() {
        _jobs.update { list -> list.filter { it.active } }
    }

    /* ---------------- اجرای دانلود ---------------- */

    private suspend fun run(id: String, url: String, name: String) {
        try {
            runBody(id, url, name)
        } finally {
            tasks.remove(id)
            // اگر کار به هر دلیلی نیمه‌کاره ماند (لغو در میانهٔ تلاش دوباره)
            // وضعیتش «لغو» می‌شود تا در فهرست همیشه در حال دانلود نماند.
            _jobs.update { list ->
                list.map {
                    if (it.id == id && it.state == State.RUNNING)
                        it.copy(state = State.CANCELLED, speed = 0)
                    else it
                }
            }
        }
    }

    private suspend fun runBody(id: String, url: String, name: String) {
        val ctx = AppState.context()
        if (ctx == null) {
            finish(id, State.FAILED, "برنامه در دسترس نیست")
            return
        }
        val dir = File(ctx.cacheDir, "downloads").apply { runCatching { mkdirs() } }
        val part = File(dir, "$id.part")
        var lastError = ""

        for (attempt in 1..3) {
            try {
                val startAt = if (part.exists()) part.length() else 0L
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", UA)
                    setRequestProperty("Accept", "*/*")
                    if (startAt > 0) setRequestProperty("Range", "bytes=$startAt-")
                }
                val code = conn.responseCode
                if (code == 416) {
                    part.delete()
                    conn.disconnect()
                    continue
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    throw IOException(if (code == 404) "فایل پیدا نشد (404)" else "خطای سرور ($code)")
                }

                val partial = code == 206
                val length = conn.contentLengthLong
                val total = when {
                    partial -> startAt + length
                    length > 0 -> length
                    else -> -1L
                }
                if (!partial && startAt > 0) part.delete()
                val begin = if (partial) startAt else 0L
                var done = begin

                _jobs.update { list -> list.map { if (it.id == id) it.copy(total = total, done = done) else it } }

                FileOutputStream(part, partial && startAt > 0).use { out ->
                    conn.inputStream.use { input ->
                        val buf = ByteArray(64 * 1024)
                        var tick = System.currentTimeMillis()
                        var tickBytes = done
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            val now = System.currentTimeMillis()
                            if (now - tick >= 250) {
                                val sp = ((done - tickBytes) * 1000L) / (now - tick).coerceAtLeast(1)
                                _jobs.update { list ->
                                    list.map { if (it.id == id) it.copy(done = done, speed = sp) else it }
                                }
                                tick = now
                                tickBytes = done
                            }
                        }
                    }
                    out.flush()
                }
                conn.disconnect()

                val saved = publish(ctx, part, name)
                part.delete()
                _jobs.update { list ->
                    list.map {
                        if (it.id == id) it.copy(
                            done = done,
                            total = if (total > 0) total else done,
                            state = State.DONE,
                            path = saved,
                            speed = 0
                        ) else it
                    }
                }
                tasks.remove(id)
                return
            } catch (c: CancellationException) {
                _jobs.update { list ->
                    list.map { if (it.id == id) it.copy(state = State.CANCELLED, speed = 0) else it }
                }
                tasks.remove(id)
                throw c
            } catch (t: Throwable) {
                lastError = t.message?.takeIf { it.isNotBlank() } ?: "اتصال قطع شد"
                if (attempt < 3) delay(1_500)
            }
        }
        finish(id, State.FAILED, lastError)
    }

    private fun finish(id: String, state: State, error: String) {
        tasks.remove(id)
        _jobs.update { list ->
            list.map { if (it.id == id) it.copy(state = state, error = error, speed = 0) else it }
        }
    }

    /* ---------------- ذخیره در Downloads ---------------- */

    @Suppress("DEPRECATION")
    private fun publish(ctx: Context, part: File, name: String): String {
        val mime = mimeOf(name)
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/NetGozar")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = ctx.contentResolver
            val uri: Uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("پوشهٔ Downloads در دسترس نیست")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    part.inputStream().use { it.copyTo(out, 64 * 1024) }
                } ?: throw IOException("نوشتن فایل ممکن نشد")
                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
            // نشانی قابل‌بازکردن؛ نام فایل جدا در Job.name نگه داشته می‌شود
            return uri.toString()
        }

        // اندروید ۹ و پایین‌تر: پوشهٔ عمومی Downloads؛ اگر مجوز نبود، پوشهٔ خود برنامه
        val publicDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "NetGozar")
        val canWrite = ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
        val target = if (canWrite) {
            runCatching { if (!publicDir.exists()) publicDir.mkdirs() }
            File(publicDir, name)
        } else {
            val appDir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ctx.filesDir
            runCatching { if (!appDir.exists()) appDir.mkdirs() }
            File(appDir, name)
        }
        part.copyTo(target, overwrite = true)
        runCatching { MediaScannerConnection.scanFile(ctx, arrayOf(target.absolutePath), arrayOf(mime), null) }
        return target.absolutePath
    }

    fun needsStoragePermission(): Boolean = Build.VERSION.SDK_INT < 29

    fun hasStoragePermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT >= 29 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED

    /* ---------------- نام و نوع فایل ---------------- */

    fun nameFromUrl(url: String): String {
        val path = try { Uri.parse(url).lastPathSegment } catch (_: Throwable) { null }
        val raw = path?.substringBefore('?')?.takeIf { it.isNotBlank() } ?: "file"
        val decoded = try { Uri.decode(raw) } catch (_: Throwable) { raw }
        return sanitize(decoded)
    }

    fun sanitize(name: String): String {
        val cleaned = name
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .trim('.')
            .take(120)
        return cleaned.ifBlank { "file_${System.currentTimeMillis()}" }
    }

    fun mimeOf(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "mp4", "m4v", "mov" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "pdf" -> "application/pdf"
        "zip" -> "application/zip"
        "apk" -> "application/vnd.android.package-archive"
        else -> "application/octet-stream"
    }
}

/**
 * استخراج لینک رسانهٔ پست/ریلز عمومی اینستاگرام.
 *
 * فقط محتوای عمومی و بدون ورود به حساب کاربری خوانده می‌شود. استوری و
 * پست خصوصی بدون حساب باز نمی‌شوند و برنامه همین را صادقانه می‌گوید.
 */
object Instagram {

    data class Item(val url: String, val video: Boolean, val name: String)

    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

    private val shortcode = Regex("""/(?:p|reel|reels|tv)/([A-Za-z0-9_-]{5,})""")

    fun isInstagram(link: String): Boolean =
        link.contains("instagram.com/", true) || link.contains("instagr.am/", true)

    fun shortcodeOf(link: String): String? {
        shortcode.find(link)?.let { return it.groupValues[1] }
        // اگر کاربر فقط کد پست را چسبانده باشد
        val raw = link.trim()
        if (Regex("""^[A-Za-z0-9_-]{8,15}$""").matches(raw)) return raw
        return null
    }

    suspend fun resolve(link: String): List<Item> = withContext(Dispatchers.IO) {
        if (link.contains("/stories/", true)) {
            throw IOException("استوری اینستاگرام فقط با ورود به حساب باز می‌شود؛ پست و ریلز عمومی پشتیبانی می‌شوند.")
        }
        val code = shortcodeOf(link)
            ?: throw IOException("لینک اینستاگرام شناسایی نشد. لینک پست یا ریلز را بچسبان.")

        // مسیر اول: پاسخ JSON عمومی (کامل‌تر است و کاروسل را هم می‌دهد)
        runCatching { fromJson(code) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return@withContext it }

        // مسیر دوم: صفحهٔ embed که بدون ورود باز می‌شود
        fromEmbed(code).takeIf { it.isNotEmpty() }?.let { return@withContext it }

        throw IOException(
            "رسانه‌ای پیدا نشد. پست خصوصی است یا اینستاگرام دسترسی بدون ورود را بسته است."
        )
    }

    private fun fromJson(code: String): List<Item> {
        val text = fetch("https://www.instagram.com/p/$code/?__a=1&__d=dis")
        val root = JSONObject(text)
        val items = root.optJSONArray("items") ?: return emptyList()
        val out = ArrayList<Item>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val carousel = item.optJSONArray("carousel_media")
            if (carousel != null) {
                for (j in 0 until carousel.length()) {
                    carousel.optJSONObject(j)?.let { collect(it, code, out) }
                }
            } else {
                collect(item, code, out)
            }
        }
        return out.distinctBy { it.url }
    }

    private fun collect(item: JSONObject, code: String, out: MutableList<Item>) {
        val video = item.optJSONArray("video_versions")
        if (video != null && video.length() > 0) {
            val url = video.optJSONObject(0)?.optString("url").orEmpty()
            if (url.isNotBlank()) {
                out.add(Item(url, true, "instagram_${code}_${out.size + 1}.mp4"))
                return
            }
        }
        val image = item.optJSONObject("image_versions2")?.optJSONArray("candidates")
        val url = if (image != null && image.length() > 0) image.optJSONObject(0)?.optString("url").orEmpty() else ""
        if (url.isNotBlank()) out.add(Item(url, false, "instagram_${code}_${out.size + 1}.jpg"))
    }

    private fun fromEmbed(code: String): List<Item> {
        val html = fetch("https://www.instagram.com/p/$code/embed/captioned/")
        val videos = Regex(""""video_url":"(.*?)"""").findAll(html)
            .map { unescape(it.groupValues[1]) }
            .filter { it.startsWith("http") }
            .toList()
            .distinct()
        if (videos.isNotEmpty()) {
            return videos.mapIndexed { i, u -> Item(u, true, "instagram_${code}_${i + 1}.mp4") }
        }
        val images = Regex(""""display_url":"(.*?)"""").findAll(html)
            .map { unescape(it.groupValues[1]) }
            .filter { it.startsWith("http") }
            .toList()
            .distinct()
        return images.mapIndexed { i, u -> Item(u, false, "instagram_${code}_${i + 1}.jpg") }
    }

    private fun unescape(s: String): String = s
        .replace("\\/", "/")
        .replace("\\u0026", "&")
        .replace("\\u003C", "<")
        .replace("\\u003E", ">")
        .replace("\\u002F", "/")
        .replace("&amp;", "&")

    private fun fetch(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept", "*/*")
            setRequestProperty("X-IG-App-ID", "936619743392459")
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("اینستاگرام پاسخ $code داد")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
