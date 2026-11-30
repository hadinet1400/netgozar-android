package top.netgozar.app.core

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * ذخیره‌سازی محلی. عمداً از DataStore استفاده نشده تا بیلد سبک و بدون
 * وابستگی اضافه بماند و همین یک فایل تنها منبع تنظیمات باشد.
 */
object Prefs {
    private const val FILE = "netgozar"
    private lateinit var sp: SharedPreferences
    private var cachedMachineId: String? = null

    fun init(ctx: Context) {
        if (!::sp.isInitialized) sp = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    private fun s(): SharedPreferences = sp

    /* ---------------- سریال و دستگاه ---------------- */
    var serial: String
        get() = s().getString("serial", "").orEmpty()
        set(v) { s().edit().putString("serial", v.trim().uppercase()).apply() }

    val hasSerial: Boolean get() = SERIAL_RE.matches(serial)

    val machineId: String
        get() {
            cachedMachineId?.let { return it }
            val saved = s().getString("machine_id", "").orEmpty()
            if (saved.length == 32) { cachedMachineId = saved; return saved }
            val raw = buildString {
                append(s().getString("android_id", "").orEmpty())
                append('|'); append(android.os.Build.MANUFACTURER)
                append('|'); append(android.os.Build.MODEL)
                append('|'); append(s().getString("install_salt", "").orEmpty())
                append("|netgozar")
            }
            val md = MessageDigest.getInstance("SHA-256")
            val hex = md.digest(raw.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)
            cachedMachineId = hex
            s().edit().putString("machine_id", hex).apply()
            return hex
        }

    fun ensureIdentity(ctx: Context) {
        val e = s().edit()
        if (s().getString("android_id", "").isNullOrEmpty()) {
            val id = try {
                Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
            } catch (e: Exception) { "" }
            e.putString("android_id", id)
        }
        if (s().getString("install_salt", "").isNullOrEmpty()) {
            e.putString("install_salt", java.util.UUID.randomUUID().toString())
        }
        e.apply()
    }

    /* ---------------- آدرس‌ها ---------------- */
    var apiBase: String
        get() = s().getString("api_base", Api.DEFAULT_API).orEmpty()
        set(v) { s().edit().putString("api_base", v).apply() }

    var siteUrl: String
        get() = s().getString("site_url", Api.DEFAULT_SITE).orEmpty()
        set(v) { s().edit().putString("site_url", v).apply() }

    /* ---------------- تنظیمات کاربر ---------------- */
    var language: String
        get() = s().getString("language", "fa").orEmpty()
        set(v) { s().edit().putString("language", if (v == "en") "en" else "fa").apply() }

    var autoConnect: Boolean
        get() = s().getBoolean("auto_connect", false)
        set(v) = s().edit().putBoolean("auto_connect", v).apply()

    var killSwitch: Boolean
        get() = s().getBoolean("kill_switch", false)
        set(v) = s().edit().putBoolean("kill_switch", v).apply()

    var notifyNew: Boolean
        get() = s().getBoolean("notify_new", true)
        set(v) = s().edit().putBoolean("notify_new", v).apply()

    /* ---------------- سرورها ---------------- */
    fun servers(): MutableList<Server> {
        val out = mutableListOf<Server>()
        try {
            val arr = JSONArray(s().getString("servers", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val sv = Server.fromJson(o)
                if (sv.address.isNotEmpty()) out.add(sv)
            }
        } catch (_: Exception) { }
        return out
    }

    fun saveServers(list: List<Server>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        s().edit().putString("servers", arr.toString()).apply()
    }

    var selectedId: String
        get() = s().getString("selected_id", "").orEmpty()
        set(v) { s().edit().putString("selected_id", v).apply() }

    fun selected(): Server? {
        val id = selectedId
        val list = servers()
        return list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }

    /* ---------------- اعلان‌ها ---------------- */
    fun noticeCache(): List<Notice> {
        val out = mutableListOf<Notice>()
        try {
            val arr = JSONArray(s().getString("notices", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                Notice.fromJson(o)?.let { out.add(it) }
            }
        } catch (_: Exception) { }
        return out
    }

    fun saveNoticeCache(raw: JSONArray) {
        s().edit().putString("notices", raw.toString()).apply()
    }

    fun readIds(): MutableSet<Int> =
        s().getString("notices_read", "").orEmpty()
            .split(',').mapNotNull { it.trim().toIntOrNull() }.toMutableSet()

    fun markRead(id: Int) {
        val set = readIds(); set.add(id)
        s().edit().putString("notices_read", set.joinToString(",")).apply()
    }

    fun markAllRead(ids: List<Int>) {
        val set = readIds(); set.addAll(ids)
        s().edit().putString("notices_read", set.joinToString(",")).apply()
    }

    var notesAt: Long
        get() = s().getLong("notices_at", 0L)
        set(v) { s().edit().putLong("notices_at", v).apply() }

    fun wipe() {
        s().edit().clear().apply()
        cachedMachineId = null
    }

    val SERIAL_RE = Regex("^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$")
}
