package top.netgozar.app.core

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

/**
 * تست پینگ DNS — یک پرس‌وجوی واقعی DNS به همان سرور می‌فرستد و زمان پاسخ را می‌سنجد.
 *
 * نکتهٔ مهم: وقتی VPN وصل است، بسته‌های UDP به پورت ۵۳ داخل تونل می‌افتند و
 * Xray همهٔ آن‌ها را به resolver داخلی خودش می‌دهد؛ نتیجه این می‌شد که همهٔ
 * DNSها عدد یکسان (و گاهی «بی‌پاسخ») نشان می‌دادند. برای همین سوکت تست را
 * با VpnService.protect از تونل بیرون می‌بریم تا هر سرور خودش جواب بدهد.
 */
object DnsPing {

    data class Result(
        val server: String,
        val ms: Long,
        val ok: Boolean,
        val via: String = "",
        val jitterMs: Long = 0,
        val lossPct: Int = 0,
        val samples: Int = 1
    )


    /** نام‌هایی که به‌ترتیب پرسیده می‌شوند؛ اگر اولی فیلتر بود دومی امتحان می‌شود */
    private val QUERY_NAMES = listOf("example.com", "cloudflare.com", "google.com")

    /**
     * پرس‌وجوی UDP با سوکت محافظت‌شده.
     * دو تلاش با دو نام مختلف انجام می‌شود؛ بعضی شبکه‌ها فقط نام خاصی را
     * بلاک می‌کنند و نتیجه «بی‌پاسخ» کاذب می‌شد.
     */
    fun ping(server: String, timeoutMs: Int = 2500): Result {
        val clean = server.trim().removePrefix("[").removeSuffix("]")
        if (clean.isEmpty()) return Result(server, -1, false)

        // DNSهای ایرانی معمولاً UDP پورت ۵۳ را از شبکهٔ موبایل/خانگی می‌بندند؛
        // برای همین اول TCP امتحان می‌شود (که در ایران آزادتر است) و بعد UDP.
        val tcpFirst = pingTcp(clean, timeoutMs)
        if (tcpFirst.ok) return tcpFirst

        for (name in QUERY_NAMES) {
            val r = pingUdp(clean, name, timeoutMs)
            if (r.ok) return r
        }
        return Result(clean, -1, false, "tcp+udp")
    }

    private fun pingUdp(server: String, queryName: String, timeoutMs: Int): Result {
        val t0 = System.nanoTime()
        var sock: DatagramSocket? = null
        return try {
            sock = DatagramSocket()
            // بیرون از تونل: وگرنه پرس‌وجو به resolver داخلی Xray می‌رسد
            val protected = top.netgozar.app.vpn.TunnelService.protectDatagram(sock)
            sock.soTimeout = timeoutMs
            val q = buildQuery(queryName)
            sock.send(DatagramPacket(q, q.size, InetSocketAddress(server, 53)))
            val buf = ByteArray(512)
            val reply = DatagramPacket(buf, buf.size)
            sock.receive(reply)
            val ms = (System.nanoTime() - t0) / 1_000_000
            val ok = reply.length >= 12 && buf[0] == q[0] && buf[1] == q[1]
            Result(server, if (ok) ms else -1, ok, if (protected) "udp" else "udp-direct")
        } catch (_: Exception) {
            Result(server, -1, false, "udp")
        } finally {
            try { sock?.close() } catch (_: Exception) { }
        }
    }

    private fun pingTcp(server: String, timeoutMs: Int): Result {
        val t0 = System.nanoTime()
        return try {
            val q = buildQuery(QUERY_NAMES[0])
            val framed = byteArrayOf(((q.size shr 8) and 0xFF).toByte(), (q.size and 0xFF).toByte()) + q
            val s = Socket()
            top.netgozar.app.vpn.TunnelService.protectSocket(s)
            s.use {
                it.connect(InetSocketAddress(server, 53), timeoutMs)
                it.soTimeout = timeoutMs
                it.getOutputStream().write(framed)
                it.getOutputStream().flush()
                val head = ByteArray(2)
                var read = 0
                while (read < 2) {
                    val n = it.getInputStream().read(head, read, 2 - read)
                    if (n <= 0) break
                    read += n
                }
                if (read < 2) return Result(server, -1, false, "tcp")
                Result(server, (System.nanoTime() - t0) / 1_000_000, true, "tcp")
            }
        } catch (_: Exception) {
            Result(server, -1, false, "tcp")
        }
    }

    /** یک پرس‌وجوی A برای نام داده‌شده می‌سازد (شناسهٔ ثابت و قابل‌مقایسه) */
    private fun buildQuery(name: String): ByteArray {
        val out = ArrayList<Byte>(64)
        out.add(0x4E); out.add(0x47)   // شناسه
        out.add(0x01); out.add(0x00)   // recursion desired
        out.add(0x00); out.add(0x01)   // یک پرس‌وجو
        out.add(0x00); out.add(0x00)
        out.add(0x00); out.add(0x00)
        out.add(0x00); out.add(0x00)
        name.split('.').forEach { part ->
            val b = part.toByteArray(Charsets.US_ASCII)
            out.add(b.size.toByte())
            b.forEach { out.add(it) }
        }
        out.add(0)
        out.add(0x00); out.add(0x01)   // type A
        out.add(0x00); out.add(0x01)   // class IN
        return out.toByteArray()
    }

    /** زمان پیدا کردن آدرس یک دامنه (مثلاً سرور بازی) با DNS فعلی دستگاه */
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

    /**
     * پینگ چند سرور هم‌زمان؛ خروجی به همان ترتیب ورودی برمی‌گردد.
     * از هر سرور چند نمونه گرفته می‌شود تا جیتر و پکت‌لاس هم حساب شود.
     */
    fun pingAll(servers: List<String>, timeoutMs: Int = 2500, samples: Int = 3): List<Result> {
        val list = servers.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (list.isEmpty()) return emptyList()
        val n = samples.coerceIn(1, 5)
        val results = java.util.concurrent.ConcurrentHashMap<String, Result>()
        val threads = list.map { s ->
            Thread {
                val okMs = ArrayList<Long>(n)
                var lost = 0
                repeat(n) {
                    val r = try { ping(s, timeoutMs) } catch (_: Throwable) { Result(s, -1, false) }
                    if (r.ok && r.ms >= 0) okMs.add(r.ms) else lost++
                }
                val avg = if (okMs.isEmpty()) -1L else okMs.sum() / okMs.size
                var jitter = 0L
                if (okMs.size >= 2) {
                    var sum = 0L
                    for (i in 1 until okMs.size) sum += kotlin.math.abs(okMs[i] - okMs[i - 1])
                    jitter = sum / (okMs.size - 1)
                }
                results[s] = Result(
                    server = s, ms = avg, ok = okMs.isNotEmpty(),
                    via = if (okMs.isNotEmpty()) "multi" else "tcp+udp",
                    jitterMs = jitter, lossPct = (lost * 100) / n, samples = n
                )
            }.apply { isDaemon = true; start() }
        }
        threads.forEach { try { it.join((timeoutMs * 2L * n) + 2000L) } catch (_: Exception) { } }
        return list.map { results[it] ?: Result(it, -1, false) }
    }
}
