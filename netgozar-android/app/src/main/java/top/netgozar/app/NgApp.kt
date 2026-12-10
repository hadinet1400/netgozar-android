package top.netgozar.app

import android.app.Application
import top.netgozar.app.core.InstallStats
import top.netgozar.app.core.LogBook
import top.netgozar.app.core.Prefs

class NgApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Prefs.ensureIdentity(this)

        // آمار ناشناس نصب: بی‌صدا، روی رشتهٔ پس‌زمینه، حداکثر هر ۱۲ ساعت یک بار.
        InstallStats.track(this)

        // خطاهای کشنده در لاگ برنامه ثبت می‌شوند تا در «گزارش خطا» دیده شوند.
        // رفتار پیش‌فرض اندروید دست نمی‌خورد؛ فقط ثبت اضافه می‌شود.
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                LogBook.error("crash: ${e.javaClass.simpleName}: ${e.message}")
            } catch (_: Throwable) { }
            prev?.uncaughtException(t, e)
        }
    }
}
