package top.netgozar.app.core

import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

/** لایهٔ شبکهٔ خام. همهٔ فراخوانی‌ها روی رشتهٔ IO اجرا می‌شوند (نه روی رشتهٔ اصلی) */
object Net {
    data class Res(val status: Int, val body: String, val headers: Map<String, String>, val error: String = "") {
        val ok: Boolean get() = error.isEmpty() && status in 200..299
    }

    private const val UA = "NetGozar/1.6.5 (Android)"

    fun call(
        url: String,
        method: String = "GET",
        body: String? = null,
        timeoutMs: Int = 20000,
        userAgent: String = UA
    ): Res {
        var conn: HttpURLConnection? = null
        return try {
            val u = URL(url)
            conn = (u.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                useCaches = false
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "application/json, */*")
                setRequestProperty("Cache-Control", "no-cache")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    val bytes = body.toByteArray(Charsets.UTF_8)
                    setFixedLengthStreamingMode(bytes.size)
                    outputStream.use { it.write(bytes) }
                }
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
            val headers = HashMap<String, String>()
            conn.headerFields.forEach { (k, v) -> if (k != null && v != null && v.isNotEmpty()) headers[k.lowercase()] = v[0] }
            Res(status, text, headers)
        } catch (e: Exception) {
            Res(0, "", emptyMap(), friendly(e))
        } finally {
            try { conn?.disconnect() } catch (_: Exception) { }
        }
    }

    /**
     * درخواست از مسیر یک پروکسی SOCKS محلی.
     *
     * در «حالت روت» ترافیک خود برنامه با iptables مستثنی است (وگرنه خروجی
     * هسته دوباره وارد تونل می‌شد)؛ پس برای اینکه برنامه بفهمد IP داخل
     * تونل چیست، همان درخواست را صریحاً از پورت SOCKS هسته می‌فرستد.
     */
    fun callSocks(
        port: Int,
        url: String,
        method: String = "GET",
        body: String? = null,
        timeoutMs: Int = 8000,
        userAgent: String = UA
    ): Res {
        var conn: HttpURLConnection? = null
        return try {
            val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", port))
            val u = URL(url)
            conn = (u.openConnection(proxy) as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                useCaches = false
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "application/json, */*")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    val bytes = body.toByteArray(Charsets.UTF_8)
                    setFixedLengthStreamingMode(bytes.size)
                    outputStream.use { it.write(bytes) }
                }
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
            Res(status, text, emptyMap())
        } catch (e: Exception) {
            Res(0, "", emptyMap(), friendly(e))
        } finally {
            try { conn?.disconnect() } catch (_: Exception) { }
        }
    }

    fun friendly(e: Throwable): String {
        val c = e.javaClass.simpleName + ":" + (e.message ?: "")
        return when {
            c.contains("UnknownHost") || c.contains("EAI_") -> "آدرس سایت پیدا نشد"
            c.contains("ConnectException") || c.contains("ECONNREFUSED") -> "سرور اتصال را رد کرد"
            c.contains("SocketTimeout") || c.contains("timeout", true) -> "زمان پاسخ سرور تمام شد"
            c.contains("SSL") || c.contains("Cert") -> "خطای گواهی امنیتی سایت"
            c.contains("SocketException") -> "اتصال قطع شد"
            else -> e.message?.take(80) ?: "خطای شبکه"
        }
    }
}
