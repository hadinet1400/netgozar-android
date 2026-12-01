package top.netgozar.app.core

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

/**
 * تست پینگ DNS — یک پرس‌وجوی واقعی DNS می‌فرستد و زمان پاسخ را می‌سنجد.
 * هیچ سرور یا سرویس بیرونی لازم نیست؛ هر DNS استاندارد جواب می‌دهد.
 */
object DnsPing {

    data class Result(val server: String, val ms: Long, val ok: Boolean)

    /** نامی که تست می‌شود — عمداً یک نام ساده و جهانی */
    private const val QUERY_NAME = "example.com"

    /** پرس‌وجوی DNS روی UDP؛ زمان رفت‌وبرگشت به میلی‌ثانیه */
    fun ping(server: String, timeoutMs: Int = 2500): Result {
        val clean = server.trim().removePrefix("[").removeSuffix("]")
        val t0 = System.nanoTime()
        return try {
            val sock = DatagramSocket()
            sock.soTimeout = timeoutMs
            val q = buildQuery(QUERY_NAME)
            sock.send(DatagramPacket(q, q.size, InetSocketAddress(clean, 53)))
            val buf = ByteArray(512)
            val reply = DatagramPacket(buf, buf.size)
            sock.receive(reply)
            sock.close()
            val ms = (System.nanoTime() - t0) / 1_000_000
            // پاسخ معتبر باید شناسهٔ همان پرس‌وجو را داشته باشد
            val ok = reply.length >= 12 && buf[0] == q[0] && buf[1] == q[1]
            Result(clean, if (ok) ms else -1, ok)
        } catch (_: Exception) {
            // UDP بسته شده بود؛ روی TCP هم امتحان می‌شود
            pingTcp(clean, timeoutMs, t0)
        }
    }

    private fun pingTcp(server: String, timeoutMs: Int, t0: Long): Result {
        return try {
            val q = buildQuery(QUERY_NAME)
            val framed = byteArrayOf(((q.size shr 8) and 0xFF).toByte(), (q.size and 0xFF).toByte()) + q
            Socket().use { s ->
                s.connect(InetSocketAddress(server, 53), timeoutMs)
                s.soTimeout = timeoutMs
                s.getOutputStream().write(framed)
                s.getOutputStream().flush()
                val head = ByteArray(2)
                var read = 0
                while (read < 2) {
                    val n = s.getInputStream().read(head, read, 2 - read)
                    if (n <= 0) break
                    read += n
                }
                if (read < 2) return Result(server, -1, false)
                val ms = (System.nanoTime() - t0) / 1_000_000
                Result(server, ms, true)
            }
        } catch (_: Exception) {
            Result(server, -1, false)
        }
    }

    /** یک پرس‌وجوی A برای نام داده‌شده می‌سازد (شناسهٔ ثابت و قابل‌مقایسه) */
    private fun buildQuery(name: String): ByteArray {
        val out = ArrayList<Byte>(64)
        // شناسه
        out.add(0x4E); out.add(0x47)
        // flags: recursion desired
        out.add(0x01); out.add(0x00)
        // counts: 1 question
        out.add(0x00); out.add(0x01)
        out.add(0x00); out.add(0x00)
        out.add(0x00); out.add(0x00)
        out.add(0x00); out.add(0x00)
        name.split('.').forEach { part ->
            val b = part.toByteArray(Charsets.US_ASCII)
            out.add(b.size.toByte())
            b.forEach { out.add(it) }
        }
        out.add(0)          // پایان نام
        out.add(0x00); out.add(0x01)  // type A
        out.add(0x00); out.add(0x01)  // class IN
        return out.toByteArray()
    }

    /**
     * زمان پیدا کردن آدرس یک دامنه (مثلاً سرور بازی) با DNS فعلی دستگاه.
     * true یعنی دامنه جواب داد.
     */
    fun pingHost(host: String, timeoutMs: Int = 2500): Boolean {
        val h = host.trim().removePrefix("domain:").substringBefore('/')
        if (h.isEmpty()) return false
        return try {
            val job = java.util.concurrent.FutureTask { InetAddress.getByName(h) != null }
            val t = Thread(job).apply { isDaemon = true; start() }
            t.join(timeoutMs.toLong())
            if (t.isAlive) return false
            job.get()
        } catch (_: Exception) {
            false
        }
    }

    /** پینگ چند سرور به‌صورت هم‌زمان؛ سریع‌ترین اول برمی‌گردد */
    fun pingAll(servers: List<String>, timeoutMs: Int = 2500): List<Result> {
        val list = servers.filter { it.isNotBlank() }.distinct().take(12)
        val threads = list.map { s ->
            Thread {
                val r = ping(s, timeoutMs)
                synchronized(results) { results[s] = r }
            }.apply { isDaemon = true; start() }
        }
        threads.forEach { try { it.join((timeoutMs + 800).toLong()) } catch (_: Exception) { } }
        return list.map { results[it] ?: Result(it, -1, false) }
    }

    private val results = HashMap<String, Result>()
}
