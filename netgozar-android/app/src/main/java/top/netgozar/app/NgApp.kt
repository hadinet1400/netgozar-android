package top.netgozar.app

import android.app.Application
import top.netgozar.app.core.Prefs

class NgApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Prefs.ensureIdentity(this)
    }
}
