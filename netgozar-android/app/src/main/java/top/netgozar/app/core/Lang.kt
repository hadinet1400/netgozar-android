package top.netgozar.app.core

import android.content.Context
import java.util.Locale

/** زبان برنامه با ساخت Context با locale مشخص (بازگشت به صفحه برای اعمال) */
object Lang {
    fun wrap(base: Context): Context {
        val code = Prefs.language
        val loc = Locale(code)
        Locale.setDefault(loc)
        val cfg = android.content.res.Configuration(base.resources.configuration)
        cfg.setLocale(loc)
        cfg.setLayoutDirection(loc)
        return base.createConfigurationContext(cfg)
    }

    fun isEn(): Boolean = Prefs.language == "en"
}
