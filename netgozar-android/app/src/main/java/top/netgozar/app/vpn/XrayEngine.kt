package top.netgozar.app.vpn

import android.util.Log
import org.json.JSONObject
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy

/**
 * پل به هستهٔ بومی Xray (فایل libxray.aar در app/libs).
 *
 * کتابخانه با بازتاب صدا زده می‌شود تا نبودن aar، برنامه را از کار نیندازد؛
 * در آن حالت کاربر پیام روشن «هسته نصب نشده» می‌بیند.
 * API نسخهٔ ۳: LibXray.invoke({"apiVersion":3,"method":"runXray","payload":{...}})
 * API قدیمی (به‌عنوان پشتیبان): LibXray.RunXrayFromJSON(json) / StopXray()
 */
object XrayEngine {
    private const val TAG = "NG-Xray"
    private const val CLASS_NAME = "libXray.LibXray"

    @Volatile private var klass: Class<*>? = null
    @Volatile private var probed = false
    @Volatile private var usingLegacy = false

    fun available(): Boolean = clazz() != null

    private fun clazz(): Class<*>? {
        if (probed) return klass
        synchronized(this) {
            if (probed) return klass
            klass = try {
                Class.forName(CLASS_NAME)
            } catch (t: Throwable) {
                Log.w(TAG, "core not found: ${t.message}")
                null
            }
            probed = true
            return klass
        }
    }

    fun version(): String {
        val c = clazz() ?: return ""
        return try {
            invoke(c, "xrayVersion", JSONObject())?.optJSONObject("data")?.optString("version", "") ?: ""
        } catch (_: Throwable) { "" }
    }

    /** ثبت محافظ سوکت (protect) تا ترافیک خود هسته داخل تونل نیفتد */
    fun registerProtector(protect: (Int) -> Boolean): Boolean {
        val c = clazz() ?: return false
        return try {
            val dc = Class.forName("libXray.DialerController")
            val handler = InvocationHandler { proxy, method, args ->
                when (method.name) {
                    "protectFd" -> {
                        val fd = (args?.firstOrNull() as? Number)?.toInt() ?: -1
                        fd < 0 || protect(fd)
                    }
                    "equals" -> proxy === args?.firstOrNull()
                    "hashCode" -> System.identityHashCode(proxy)
                    "toString" -> "NetGozarDialerController"
                    else -> null
                }
            }
            val controller = Proxy.newProxyInstance(dc.classLoader, arrayOf(dc), handler)
            c.getMethod("registerDialerController", dc).invoke(null, controller)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "protector not registered: ${t.message}")
            false
        }
    }

    /** اجرای هسته؛ در صورت خطا پیام فارسی برمی‌گرداند */
    fun start(xrayJson: String): String? {
        val c = clazz() ?: return "هستهٔ اتصال نصب نشده است"
        return try {
            val method = c.declaredMethods.firstOrNull { it.name == "invoke" && it.parameterTypes.size == 1 }
            if (method != null) {
                invoke(c, "runXray", JSONObject().put("xrayJson", xrayJson))
                null
            } else {
                usingLegacy = true
                val legacy = c.getMethod("RunXrayFromJSON", String::class.java)
                val out = legacy.invoke(null, xrayJson) as? String ?: ""
                if (out.isBlank() || out == "{}") null else out.take(300)
            }
        } catch (t: Throwable) {
            val cause = (t as? java.lang.reflect.InvocationTargetException)?.targetException ?: t
            cause.message ?: cause.javaClass.simpleName
        }
    }

    fun stop() {
        val c = clazz() ?: return
        try {
            if (!usingLegacy) invoke(c, "stopXray", JSONObject())
            else c.getMethod("StopXray").invoke(null)
        } catch (t: Throwable) {
            Log.w(TAG, "stop failed: ${t.message}")
        }
    }

    fun running(): Boolean {
        val c = clazz() ?: return false
        return try {
            val r = invoke(c, "getXrayState", JSONObject()) ?: return false
            r.optJSONObject("data")?.optBoolean("running", false) ?: false
        } catch (_: Throwable) { false }
    }

    private fun invoke(c: Class<*>, method: String, payload: JSONObject): JSONObject? {
        val req = JSONObject()
            .put("apiVersion", 3)
            .put("method", method)
            .put("payload", payload)
        val m = c.getMethod("invoke", String::class.java)
        val raw = m.invoke(null, req.toString()) as? String ?: return null
        val o = JSONObject(raw)
        if (!o.optBoolean("success", false)) {
            throw IllegalStateException(o.optString("error", "خطای هسته"))
        }
        return o
    }
}
