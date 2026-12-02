package top.netgozar.app.vpn

import kotlinx.coroutines.flow.MutableStateFlow

/** وضعیت تونل — سرویس می‌نویسد، رابط کاربری می‌خواند */
object VpnState {
    data class Snapshot(
        val running: Boolean = false,
        val connecting: Boolean = false,
        val serverId: String = "",
        val serverName: String = "",
        val error: String = "",
        val up: Long = 0,
        val down: Long = 0,
        val upSpeed: Long = 0,
        val downSpeed: Long = 0,
        val since: Long = 0,
        /** حالت «بدون سرور»: فقط DNS از تونل عبور می‌کند */
        val dnsOnly: Boolean = false
    )

    val flow = MutableStateFlow(Snapshot())

    fun update(block: (Snapshot) -> Snapshot) {
        flow.value = block(flow.value)
    }

    fun setConnecting(serverId: String, serverName: String) {
        update { it.copy(connecting = true, running = false, serverId = serverId, serverName = serverName, error = "", up = 0, down = 0) }
    }

    fun setRunning() {
        update { it.copy(connecting = false, running = true, dnsOnly = false, error = "", since = System.currentTimeMillis()) }
    }

    /** حالت بدون سرور روشن شد */
    fun setDnsRunning() {
        update {
            it.copy(
                connecting = false, running = true, dnsOnly = true, error = "",
                serverId = "__dns__", serverName = "DNS", since = System.currentTimeMillis()
            )
        }
    }

    fun setStopped() {
        update { Snapshot() }
    }

    fun setError(msg: String) {
        update { it.copy(connecting = false, running = false, error = msg) }
    }

    fun traffic(up: Long, down: Long) {
        update { if (it.running) it.copy(up = up, down = down) else it }
    }

    fun speeds(up: Long, down: Long) {
        update { if (it.running) it.copy(upSpeed = up, downSpeed = down) else it }
    }
}
