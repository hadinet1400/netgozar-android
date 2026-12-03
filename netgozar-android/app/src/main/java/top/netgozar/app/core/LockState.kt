package top.netgozar.app.core

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * وضعیت قفل بین Activity و رابط کاربری.
 * با رفتن برنامه به پس‌زمینه، دوباره قفل می‌شود تا کسی نتواند از
 * فهرست برنامه‌ها یا پس از بازگشت، محتوای برنامه را ببیند.
 */
object LockState {
    /** true یعنی صفحهٔ قفل باید نمایش داده شود */
    val locked = MutableStateFlow(false)

    /** وقتی برنامه به پس‌زمینه رفت */
    var backgroundAt: Long = 0L
        private set

    /**
     * رفتن به پس‌زمینه فقط زمان را ثبت می‌کند.
     *
     * قبلاً همین‌جا قفل فعال می‌شد و چون صفحهٔ قفل بلافاصله دیالوگ
     * اثر انگشت را باز می‌کرد، کاربر می‌دید «اثر انگشت می‌آید و می‌رود»
     * در حالی که برنامه پشت صفحه بود. حالا قفل فقط هنگام برگشت
     * اعمال می‌شود و درخواست حسگر هم فقط وقتی برنامه واقعاً جلوست.
     */
    fun onBackground() {
        backgroundAt = System.currentTimeMillis()
    }

    fun onForeground() {
        // هر خروج از برنامه دوباره قفل می‌کند؛ تنها وقفهٔ کوتاه برای
        // چرخش صفحه و باز شدن دیالوگ سیستمی نادیده گرفته می‌شود.
        if (AppLock.enabled() && AppLock.hasAnyLock() && backgroundAt > 0 &&
            System.currentTimeMillis() - backgroundAt > 1_500L
        ) {
            locked.value = true
        }
    }

    fun lockNow() {
        if (AppLock.enabled() && AppLock.hasAnyLock()) locked.value = true
    }

    fun unlock() {
        locked.value = false
    }
}
