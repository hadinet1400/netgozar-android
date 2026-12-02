package top.netgozar.app.core

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

/** یک پلن خرید */
data class Plan(val id: Int, val name: String, val gb: Double, val days: Int, val price: Int, val perGb: Int)

/** کاتالوگ فروشگاه (از همان API برنامهٔ ویندوز) */
data class Catalog(
    val plans: List<Plan> = emptyList(),
    val pricePerGb: Int = 0,
    val minGb: Double = 1.0,
    val card: String = "",
    val holder: String = "",
    val note: String = "",
    val botLink: String = ""
)

/** سفارش ثبت‌شده */
data class Order(
    val id: Int,
    val code: String,
    val status: String,
    val type: String,
    val gb: Double,
    val days: Int,
    val amount: Int,
    val note: String,
    val hasReceipt: Boolean,
    val createdAt: String
) {
    val pending: Boolean get() = status == "pending"
}

/**
 * خرید و ارسال رسید از داخل خود برنامه — دقیقاً روی همان اکشن‌های
 * routes/app-order.php که نسخهٔ ویندوز استفاده می‌کند.
 */
object Orders {

    /** کاتالوگ پلن‌ها؛ نیازی به سریال ندارد */
    fun catalog(): Catalog {
        val (res, obj) = Api.callRoute("app-order.php?action=catalog", "GET", null, 15000)
        if (res.error.isNotEmpty() || obj == null) throw ApiError(res.error.ifBlank { "دریافت پلن‌ها ناموفق بود" })
        if (obj.optBoolean("ok", false) == false) throw ApiError(obj.optString("error", "دریافت پلن‌ها ناموفق بود"))

        val plans = mutableListOf<Plan>()
        obj.optJSONArray("plans")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                val id = p.optInt("id", 0)
                if (id <= 0) continue
                plans.add(
                    Plan(
                        id = id,
                        name = p.optString("name", "پلن"),
                        gb = p.optDouble("traffic_gb", 0.0),
                        days = p.optInt("days", 30),
                        price = p.optInt("price_toman", 0),
                        perGb = p.optInt("per_gb", 0)
                    )
                )
            }
        }
        return Catalog(
            plans = plans,
            pricePerGb = obj.optInt("price_per_gb", 0),
            minGb = obj.optDouble("min_custom_gb", 1.0),
            card = obj.optString("card", ""),
            holder = obj.optString("holder", ""),
            note = obj.optString("note", ""),
            botLink = obj.optString("bot_link", "")
        )
    }

    data class Created(
        val orderId: Int,
        val code: String,
        val amount: Int,
        val gb: Double,
        val days: Int,
        val type: String,
        val title: String,
        val card: String,
        val holder: String,
        val message: String,
        val serial: String = ""
    )

    /**
     * سفارش‌ها با سریال به حساب بسته می‌شوند؛ ولی خرید اول لازم نیست سریال داشته باشد.
     * در آن حالت فقط شناسهٔ دستگاه فرستاده می‌شود و سرور سفارش مهمان می‌سازد.
     */
    private fun auth(): JSONObject {
        val serial = Prefs.serial
        val body = JSONObject().put("machine_id", Prefs.machineId)
        if (Prefs.SERIAL_RE.matches(serial)) body.put("serial", serial)
        if (Prefs.phone.isNotBlank()) body.put("phone", Prefs.phone)
        return body
    }

    private fun post(action: String, body: JSONObject): JSONObject {
        val (res, obj) = Api.callRoute("app-order.php?action=$action", "POST", body.toString(), 30000)
        if (res.error.isNotEmpty() && obj == null) throw ApiError(res.error)
        if (obj == null) throw ApiError("پاسخ سرور نامعتبر بود")
        if (obj.optBoolean("ok", false) == false) {
            val msg = obj.optString("error", "درخواست ناموفق بود")
            val code = obj.optString("code", "")
            throw ApiError(when (code) {
                "NO_SERIAL" -> "سریال پیدا نشد. ابتدا در بخش «اشتراک من» فعالش کن."
                "BAD_DEVICE" -> "این سریال روی دستگاه دیگری فعال شده است."
                "TOO_MANY_PENDING" -> "سه سفارش در انتظار داری؛ تا بررسی شوند سفارش تازه ثبت نمی‌شود."
                "BANNED" -> "این حساب مسدود است. با پشتیبانی تماس بگیر."
                else -> msg
            })
        }
        return obj
    }

    /** سفارش از مسیر عمومی سایت؛ همان که فرم خرید سایت استفاده می‌کند */
    private fun sitePost(action: String, body: JSONObject): JSONObject {
        val (res, obj) = Api.callRoute("site.php?action=$action", "POST", body.toString(), 30000)
        if (res.error.isNotEmpty() && obj == null) throw ApiError(res.error)
        if (obj == null) throw ApiError("پاسخ سرور نامعتبر بود")
        if (obj.optBoolean("ok", false) == false) {
            throw ApiError(obj.optString("error", "درخواست ناموفق بود"))
        }
        return obj
    }

    /**
     * ساخت سریال رایگان با شمارهٔ موبایل (همان مسیری که سایت استفاده می‌کند).
     * بعد از ساخت، سریال در برنامه ذخیره می‌شود.
     */
    fun createSerial(phone: String, name: String = ""): String {
        val body = JSONObject().put("phone", phone.trim())
        if (name.isNotBlank()) body.put("name", name.trim())
        val o = sitePost("serial", body)
        val serial = o.optString("serial", "").trim()
        if (!Prefs.SERIAL_RE.matches(serial)) throw ApiError("سرور سریال معتبر برنگرداند")
        return serial
    }

    fun create(planId: Int = 0, gb: Double = 0.0, phone: String = "", email: String = ""): Created {
        val body = auth()
        if (phone.isNotBlank()) body.put("phone", phone.trim())
        if (email.isNotBlank()) body.put("email", email.trim().lowercase())
        if (planId > 0) body.put("plan_id", planId) else body.put("gb", gb)
        val o = try {
            post("create", body)
        } catch (e: ApiError) {
            // اگر سرور نسخهٔ قدیمی باشد و سفارش بدون سریال نپذیرد، از مسیر سایت امتحان می‌شود
            val serial = Prefs.serial
            if (!Prefs.SERIAL_RE.matches(serial)) throw e
            val fb = JSONObject().put("serial", serial)
            if (planId > 0) fb.put("plan_id", planId) else fb.put("gb", gb)
            sitePost("order", fb)
        }
        return Created(
            orderId = o.optInt("order_id", 0),
            code = o.optString("code", ""),
            amount = o.optInt("amount", 0),
            gb = o.optDouble("gb", 0.0),
            days = o.optInt("days", 30),
            type = o.optString("type", "buy"),
            title = o.optString("title", ""),
            card = o.optString("card", ""),
            holder = o.optString("holder", ""),
            message = o.optString("message", ""),
            serial = o.optString("serial", "")
        )
    }

    /**
     * ارسال رسید. تصویر به base64 تبدیل می‌شود؛ همین قالبی که سرور می‌پذیرد.
     * maxBytes پیش از ارسال بررسی می‌شود تا مصرف اینترنت کاربر هدر نرود.
     */
    fun sendReceipt(orderId: Int, imageBytes: ByteArray, note: String = ""): JSONObject {
        if (imageBytes.size > 8 * 1024 * 1024) throw ApiError("حجم تصویر باید کمتر از ۸ مگابایت باشد")
        val encoded = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
        val body = auth()
            .put("order_id", orderId)
            .put("data", "data:image/jpeg;base64,$encoded")
            .put("note", note)
        return try {
            post("receipt", body)
        } catch (e: ApiError) {
            // مسیر پشتیبان: آپلود رسید با کد پیگیری از مسیر عمومی سایت
            val serial = Prefs.serial
            if (!Prefs.SERIAL_RE.matches(serial)) throw e
            val code = orderCode(orderId)
            val fb = JSONObject()
                .put("serial", serial)
                .put("order_id", orderId)
                .put("data", "data:image/jpeg;base64,$encoded")
            if (code.isNotBlank()) fb.put("code", code)
            sitePost("receipt", fb)
        }
    }

    /** کد پیگیری یک سفارش از فهرست همین دستگاه */
    fun orderCode(orderId: Int): String =
        try { list().firstOrNull { it.id == orderId }?.code.orEmpty() } catch (_: Exception) { "" }

    fun list(): List<Order> {
        val serial = Prefs.serial
        // خرید بدون سریال هم ممکن است؛ در آن حالت شمارهٔ موبایل کافی است
        if (!Prefs.SERIAL_RE.matches(serial) && Prefs.phone.isBlank()) return emptyList()
        val path = "app-order.php?action=list&serial=" + java.net.URLEncoder.encode(serial, "UTF-8") +
            "&machine_id=" + java.net.URLEncoder.encode(Prefs.machineId, "UTF-8") +
            "&phone=" + java.net.URLEncoder.encode(Prefs.phone, "UTF-8")
        val (res, obj) = Api.callRoute(path, "GET", null, 15000)
        if (res.error.isNotEmpty() || obj == null || obj.optBoolean("ok", false) == false) return emptyList()
        val out = mutableListOf<Order>()
        obj.optJSONArray("orders")?.let { arr: JSONArray ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(
                    Order(
                        id = o.optInt("id", 0),
                        code = o.optString("code", ""),
                        status = o.optString("status", "pending"),
                        type = o.optString("type", "buy"),
                        gb = o.optDouble("gb", 0.0),
                        days = o.optInt("days", 30),
                        amount = o.optInt("amount", 0),
                        note = o.optString("note", ""),
                        hasReceipt = o.optBoolean("has_receipt", false),
                        createdAt = o.optString("created_at", "")
                    )
                )
            }
        }
        return out
    }

    fun money(v: Int): String = String.format(java.util.Locale.US, "%,d", v).replace(',', '٬')
}
