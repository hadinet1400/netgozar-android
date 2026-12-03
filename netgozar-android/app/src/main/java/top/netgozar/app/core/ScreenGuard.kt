package top.netgozar.app.core

/**
 * اجازهٔ عکس‌برداری از صفحه.
 *
 * برنامه به‌طور پیش‌فرض با FLAG_SECURE از عکس‌برداری و پیش‌نمایش در
 * فهرست برنامه‌ها جلوگیری می‌کند. اما صفحه‌های گزارش و عیب‌یابی برای
 * فرستادن به پشتیبانی ساخته شده‌اند و کاربر باید بتواند از آن‌ها عکس
 * بگیرد؛ پس فقط روی همان صفحه‌ها این محافظت برداشته می‌شود.
 *
 * با رفتن برنامه به پس‌زمینه اجازه لغو می‌شود تا پیش‌نمایش در فهرست
 * برنامه‌ها پنهان بماند، و با برگشت دوباره بر اساس صفحهٔ فعلی برمی‌گردد.
 */
object ScreenGuard {
    /** صفحهٔ فعلی اجازهٔ عکس‌برداری دارد */
    @Volatile
    private var pageAllows: Boolean = false

    /** true یعنی همین حالا عکس‌برداری مجاز است */
    @Volatile
    var captureAllowed: Boolean = false
        private set

    /** از رابط کاربری: صفحهٔ فعلی اجازه می‌دهد یا نه */
    fun setPageAllows(allow: Boolean) {
        pageAllows = allow
        captureAllowed = allow
    }

    fun onBackground() {
        captureAllowed = false
    }

    fun onForeground() {
        captureAllowed = pageAllows
    }
}
