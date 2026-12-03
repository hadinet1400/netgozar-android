package top.netgozar.app.core

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

/**
 * عیب‌یابی مرحله‌ای — همان مراحل نسخهٔ ویندوز ولی با پیام‌های کاربری.
 * هیچ آدرس، IP، نام فایل یا نام صادرکنندهٔ گواهی به کاربر نشان داده نمی‌شود.
 *
 * هر مرحله مستقل اجرا می‌شود: شکست یک مرحله بقیه را متوقف نمی‌کند تا
 * گزارش دقیقاً بگوید کجای مسیر مشکل دارد.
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

        // ۰) وضعیت تونل و هسته — روی خود بررسی اثر دارد
        val vpnOn = try { top.netgozar.app.vpn.VpnState.flow.value.running } catch (_: Throwable) { false }
        val coreOk = try { top.netgozar.app.vpn.XrayEngine.available() } catch (_: Throwable) { false }
        steps.add(
            Step(
                "وضعیت اتصال",
                true,
                when {
                    vpnOn && coreOk -> "تونل روشن است"
                    vpnOn -> "تونل روشن، هسته در حال آماده‌سازی"
                    else -> "تونل خاموش (اتصال مستقیم)"
                }
            )
        )

        // ۰٫۵) خود هسته — نسخه و آمادگی تست پینگ
        val coreVersion = try { top.netgozar.app.vpn.XrayEngine.version() } catch (_: Throwable) { "" }
        val laneBusy = try { top.netgozar.app.vpn.NativeLane.busy() } catch (_: Throwable) { false }
        steps.add(
            when {
                laneBusy -> Step(
                    "هستهٔ اتصال", false,
                    if (Prefs.language == "en") "Busy — try again in a few seconds"
                    else "مشغول است — چند ثانیه بعد دوباره امتحان کن"
                )
                coreOk -> Step(
                    "هستهٔ اتصال", true,
                    if (coreVersion.isNotBlank()) "نسخهٔ $coreVersion" else "بارگذاری شد"
                )
                else -> Step("هستهٔ اتصال", false, "بارگذاری نشد — برنامه را دوباره نصب کن")
            }
        )

        // ۱) DNS — با سقف زمانی تا بررسی هیچ‌وقت معطل نماند
        val t0 = System.currentTimeMillis()
        val addr: InetAddress? = try {
            val task = java.util.concurrent.FutureTask<InetAddress> { InetAddress.getByName(host) }
            val th = Thread(task).apply { isDaemon = true; start() }
            th.join(8000)
            if (th.isAlive) null else task.get()
        } catch (_: Throwable) { null }
        if (addr != null) {
            steps.add(Step("پیدا کردن آدرس سایت", true, "${System.currentTimeMillis() - t0} میلی‌ثانیه"))
        } else {
            steps.add(Step("پیدا کردن آدرس سایت", false, "پیدا نشد — DNS یا اینترنت را بررسی کن"))
        }

        // ۲) اتصال TCP
        var connected = false
        if (addr != null) {
            val t1 = System.currentTimeMillis()
            connected = try {
                Socket().use { it.connect(InetSocketAddress(addr, port), 10000) }
                steps.add(Step("اتصال به سرور", true, "${System.currentTimeMillis() - t1} میلی‌ثانیه"))
                true
            } catch (e: Exception) {
                steps.add(Step("اتصال به سرور", false, "برقرار نشد — پورت بسته یا فیلتر است"))
                false
            }
        }

        // ۳) امنیت اتصال (دست‌دادن واقعی TLS؛ نام صادرکننده به کاربر نشان داده نمی‌شود)
        if (connected && addr != null) {
            try {
                val factory = javax.net.ssl.SSLSocketFactory.getDefault() as javax.net.ssl.SSLSocketFactory
                val ssl = factory.createSocket() as javax.net.ssl.SSLSocket
                ssl.connect(InetSocketAddress(addr, port), 10000)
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
                steps.add(Step("اعتبار امنیتی سایت", false, "تأیید نشد — گواهی یا واسطهٔ شبکه"))
            }
        }

        // ۴) پاسخ سرویس — مستقل از نتیجهٔ مراحل قبل
        val t2 = System.currentTimeMillis()
        val r = try { Net.call(Api.route("app-config.php?action=build"), "GET", null, 15000) } catch (_: Throwable) { null }
        val serviceOk = r != null && r.error.isEmpty() && r.status in 200..299
        steps.add(
            if (serviceOk) Step("پاسخ سرویس", true, "${System.currentTimeMillis() - t2} میلی‌ثانیه")
            else Step("پاسخ سرویس", false, "پاسخ نداد — آدرس سرویس یا فیلتر را بررسی کن")
        )

        // ۵) سرور انتخاب‌شده — اتصال مستقیم و بیرون از تونل
        val srv = try { Prefs.selected() } catch (_: Throwable) { null }
        if (srv != null && srv.address.isNotBlank()) {
            val t3 = System.currentTimeMillis()
            val srvOk = try {
                Socket().use { s ->
                    // اگر تونل روشن است، سوکت از تونل بیرون برود تا
                    // «سرور جواب داد یا نه» واقعاً دربارهٔ خود سرور باشد
                    if (vpnOn) {
                        try { top.netgozar.app.vpn.TunnelService.protectSocket(s) } catch (_: Throwable) { }
                    }
                    s.connect(InetSocketAddress(srv.address, srv.port.coerceAtLeast(1)), 8000)
                }
                true
            } catch (_: Exception) { false }
            steps.add(
                if (srvOk) Step("سرور انتخاب‌شده", true, "${System.currentTimeMillis() - t3} میلی‌ثانیه")
                else Step("سرور انتخاب‌شده", false, "پاسخ نداد — سرور دیگری امتحان کن")
            )
        }

        // ۶) لینک اشتراک — اگر سریال ذخیره شده باشد
        val en = Prefs.language == "en"
        if (Prefs.serial.isNotBlank()) {
            var detail = if (en) "Not received — reactivate the serial" else "دریافت نشد — سریال را دوباره فعال کن"
            var viaFallback = false
            var count = 0
            val subOk = try {
                val sub = Api.subscription(Prefs.serial, Prefs.machineId)
                count = sub.links.size
                if (sub.links.isEmpty()) {
                    // همان مسیری که برنامه موقع بروزرسانی اشتراک طی می‌کند:
                    // اگر سرور برای این سریال سروری نداشت، سرورهای پیش‌فرض سایت.
                    val fallback = try { Api.defaultServers() } catch (_: Throwable) { emptyList() }
                    if (fallback.isNotEmpty()) {
                        count = fallback.size
                        viaFallback = true
                    } else if (sub.note.isNotBlank()) {
                        detail = sub.note
                    } else {
                        detail = if (en) "The server returned no servers for this serial"
                                 else "سرور برای این سریال سروری برنگرداند"
                    }
                }
                count > 0
            } catch (e: Throwable) {
                if (!e.message.isNullOrBlank()) detail = e.message!!
                false
            }
            val title = if (en) "Subscription link" else "لینک اشتراک"
            steps.add(
                if (subOk) Step(
                    title, true,
                    if (viaFallback) {
                        if (en) "$count default servers received" else "$count سرور پیش‌فرض دریافت شد"
                    } else {
                        if (en) "$count servers received" else "$count سرور دریافت شد"
                    }
                ) else Step(title, false, detail)
            )

            // لینک کوتاه اشتراک (همان چیزی که در «اشتراک من» کپی می‌شود)
            val short = try { Api.shortSubscriptionLink(Prefs.serial, Prefs.machineId) } catch (_: Throwable) { "" }
            steps.add(
                if (short.isNotBlank())
                    Step(if (en) "Short subscription link" else "لینک کوتاه اشتراک", true,
                        if (en) "Ready to copy" else "آمادهٔ کپی")
                else
                    Step(if (en) "Short subscription link" else "لینک کوتاه اشتراک", false,
                        if (en) "Not created — the long link is used" else "ساخته نشد — لینک بلند استفاده می‌شود")
            )
        } else {
            steps.add(
                Step(
                    if (en) "Serial" else "سریال", false,
                    if (en) "No serial saved — activate one in My plan"
                    else "سریالی ثبت نشده — از «اشتراک من» فعال کن"
                )
            )
        }

        val ok = steps.isNotEmpty() && steps.all { it.ok }
        val firstFail = steps.firstOrNull { !it.ok }
        // جمع‌بندی باید به سؤال «مشکل از اینترنت من است یا از سرور؟» جواب بدهد
        val summary = when {
            ok -> "همه‌چیز درست است"
            firstFail == null -> "بررسی نشد"
            firstFail.title == "پیدا کردن آدرس سایت" -> "اینترنت یا DNS مشکل دارد"
            firstFail.title == "اتصال به سرور" || firstFail.title == "پاسخ سرویس" ->
                "اینترنت به سایت نمی‌رسد — فیلتر یا قطعی"
            firstFail.title == "هستهٔ اتصال" -> "هستهٔ برنامه درست بارگذاری نشده"
            firstFail.title == "سرور انتخاب‌شده" -> "اینترنت سالم است؛ سرور جواب نمی‌دهد"
            else -> "مشکل در: ${firstFail.title}"
        }
        return Report(ok, summary, steps)
    }

    /** متن قابل‌کپی برای پشتیبانی — بدون هیچ جزئیات فنی حساس */
    fun plain(rep: Report): String = buildString {
        appendLine("NetGozar — گزارش عیب‌یابی")
        appendLine("نسخه: " + top.netgozar.app.BuildConfig.VERSION_NAME)
        appendLine("نتیجه: " + (if (rep.ok) "سالم" else "مشکل‌دار"))
        appendLine("خلاصه: " + rep.summary)
        rep.steps.forEach { appendLine((if (it.ok) "✔ " else "✘ ") + it.title + " — " + it.detail) }
    }
}
