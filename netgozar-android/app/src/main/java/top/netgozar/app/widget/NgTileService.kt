package top.netgozar.app.widget

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import top.netgozar.app.R
import top.netgozar.app.core.Lang
import top.netgozar.app.vpn.VpnState

/**
 * کاشی «NetGozar» در تنظیمات سریع گوشی: یک ضربه وصل، یک ضربه قطع.
 * بعد از باز کردن برنامه و دادن اجازهٔ VPN هم کار می‌کند.
 */
@RequiresApi(Build.VERSION_CODES.N)
class NgTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        paint()
    }

    override fun onClick() {
        super.onClick()
        try { VpnToggle.toggleQuick(this) } catch (_: Throwable) { }
        paint()
    }

    private fun paint() {
        val tile: Tile = qsTile ?: return
        val en = Lang.isEn()
        val st = VpnState.flow.value
        tile.state = when {
            st.connecting -> Tile.STATE_UNAVAILABLE
            st.running -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.label = if (st.running && st.dnsOnly) {
            if (en) "NetGozar DNS" else "نت‌گذر DNS"
        } else "NetGozar"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                st.connecting -> if (en) "Connecting…" else "در حال اتصال…"
                st.running && st.dnsOnly -> if (en) "Server-free" else "بدون سرور"
                st.running -> if (en) "Connected" else "وصل"
                else -> if (en) "Disconnected" else "قطع"
            }
        }
        try {
            tile.icon = Icon.createWithResource(this, R.drawable.ic_notification)
        } catch (_: Throwable) { }
        tile.updateTile()
    }
}
