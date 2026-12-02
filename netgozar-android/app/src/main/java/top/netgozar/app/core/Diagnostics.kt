package top.netgozar.app.core

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import javax.net.ssl.SSLSocket

/**
 * عیب‌یابی مرحله‌ای — همان مراحل نسخهٔ ویندوز ولی با پیام‌های کاربری.
 * هیچ آدرس، IP، نام فایل یا نام صادرکنندهٔ گواهی به کاربر نشان داده نمی‌شود.
 */
object Diagnostics {
    data class Step(val title: String, val ok: Boolean, val detail: String)
    data class Report(val ok: Boolean, val summary: String, val steps: List<Step>)

    fun run(): Report = try { runInner() } catch (t: Throwable) {
        Report(false, "بررسی کامل نشد", listOf(Step("اجرای بررسی", false, "خطا")))
    }

    private fun runInner(): Report {
        val steps = mutableListOf<Step>()
        val base = Api.base()
        val host: String
        val port: Int
        try {
            val u = URL(base)
            host = u.host
            port = if (u.port > 0) u.port else if (u.protocol == "https") 443 else 80
        } catch (_: Exception) {
            return Report(false, "آدرس سرویس تنظیم نشده است", listOf(Step("آدرس سرویس", false, "نامعتبر")))
        }

        // ۱) DNS — با سقف زمانی تا بررسی هیچ‌وقت معطل نماند
        val addr: InetAddress? = try {
            val task = java.util.concurrent.FutureTask<InetAddress> { InetAddress.getByName(host) }
            val th = Thread(task).apply { isDaemon = true; start() }
            th.join(6000)
            if (th.isAlive) null else task.get()
        } catch (_: Throwable) { null }
        if (addr != null) steps.add(Step("پیدا کردن آدرس سایت", true, "انجام شد"))
        else steps.add(Step("پیدا کردن آدرس سایت", false, "پیدا نشد"))

        // ۲) اتصال
        if (addr != null) {
            val connected = try {
                Socket().use { it.connect(InetSocketAddress(addr, port), 8000) }
                steps.add(Step("اتصال به سرور", true, "برقرار"))
                true
            } catch (e: Exception) {
                steps.add(Step("اتصال به سرور", false, "برقرار نشد"))
                false
            }

            // ۳) امنیت اتصال (دست‌دادن واقعی TLS؛ نام صادرکننده به کاربر نشان داده نمی‌شود)
            if (connected) {
                try {
                    val factory = javax.net.ssl.SSLSocketFactory.getDefault() as javax.net.ssl.SSLSocketFactory
                    val ssl = factory.createSocket() as javax.net.ssl.SSLSocket
                    ssl.connect(InetSocketAddress(addr, port), 8000)
                    ssl.use {
                        it.startHandshake()
                        val session = it.session
                        if (session != null && session.protocol.isNotEmpty()) {
                            steps.add(Step("اعتبار امنیتی سایت", true, "معتبر"))
                        } else {
                            steps.add(Step("اعتبار امنیتی سایت", false, "تأیید نشد"))
                        }
                    }
                } catch (_: Exception) {
                    steps.add(Step("اعتبار امنیتی سایت", false, "تأیید نشد"))
                }
            }
        }

        // ۴) پاسخ سرویس
        if (steps.all { it.ok }) {
            val r = Net.call(Api.route("site.php?action=catalog"), "GET", null, 12000)
            steps.add(if (r.error.isEmpty() && r.status in 200..299)
                Step("پاسخ سرویس", true, "دریافت شد")
            else Step("پاسخ سرویس", false, "پاسخ نداد"))
        }

        val ok = steps.isNotEmpty() && steps.all { it.ok }
        val firstFail = steps.firstOrNull { !it.ok }
        val summary = if (ok) "همه‌چیز درست است" else (firstFail?.title?.let { "مشکل در: $it" } ?: "بررسی نشد")
        return Report(ok, summary, steps)
    }

    /** متن قابل‌کپی برای پشتیبانی — بدون هیچ جزئیات فنی حساس */
    fun plain(rep: Report): String = buildString {
        appendLine("NetGozar — گزارش عیب‌یابی")
        appendLine("نتیجه: " + (if (rep.ok) "سالم" else "مشکل‌دار"))
        rep.steps.forEach { appendLine((if (it.ok) "✔ " else "✘ ") + it.title + " — " + it.detail) }
    }
}
