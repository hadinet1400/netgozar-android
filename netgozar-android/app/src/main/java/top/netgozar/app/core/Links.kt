package top.netgozar.app.core

import android.util.Base64
import org.json.JSONObject
import java.net.URLDecoder
import java.util.UUID

/**
 * پارس لینک‌های سرور — همان قواعد نسخهٔ ویندوز.
 *
 * چهار پروتکل اصلی (vmess/vless/trojan/ss) کامل خوانده می‌شوند. بقیهٔ
 * پروتکل‌هایی که هسته پشتیبانی می‌کند (hysteria2/tuic و …) به‌صورت
 * «خام» نگه داشته می‌شوند: خود هسته هنگام اتصال آن‌ها را از لینک
 * می‌سازد، پس کاربر بدون این‌که چیزی از دست بدهد می‌تواند وصل شود.
 */
object Links {
    private val LINK_RE = Regex("^(vmess|vless|trojan|ss|hysteria2|hy2|tuic|wireguard)://", RegexOption.IGNORE_CASE)
    private val FOUND_RE = Regex("(vmess|vless|trojan|ss|hysteria2|hy2|tuic|wireguard)://[^\\s\"'<>]+", RegexOption.IGNORE_CASE)

    fun extract(text: String): List<String> {
        val raw = text.replace("\r", "")
        val lines = raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        val direct = lines.filter { LINK_RE.containsMatchIn(it) }
        if (direct.isNotEmpty()) return direct

        val compact = raw.replace(Regex("\\s+"), "")
        if (compact.length > 16 && Regex("^[A-Za-z0-9+/_=-]+$").matches(compact)) {
            val dec = b64(compact)
            val fromB64 = dec.split('\n').map { it.trim() }.filter { LINK_RE.containsMatchIn(it) }
            if (fromB64.isNotEmpty()) return fromB64
        }
        return FOUND_RE.findAll(raw).map { it.value }.toList()
    }

    fun parse(link: String): Server? = try {
        val raw = link.trim()
        val lower = raw.lowercase()
        val parsed = when {
            lower.startsWith("vmess://") -> parseVmess(raw)
            lower.startsWith("vless://") -> parseVless(raw, false)
            lower.startsWith("trojan://") -> parseVless(raw, true)
            lower.startsWith("ss://") -> parseSs(raw)
            lower.startsWith("hysteria2://") || lower.startsWith("hy2://") ||
                lower.startsWith("tuic://") || lower.startsWith("wireguard://") ->
                parseGeneric(raw)
            else -> null
        }
        parsed?.normalize()
    } catch (_: Exception) { null }

    /**
     * پاک‌سازی لینک خام پیش از دادنش به هسته.
     *
     * پنل‌های اشتراک گاهی پارامتر خالی می‌فرستند — نمونهٔ واقعی:
     * `vless://…?encryption=none&security=&type=tcp`. هسته مقدار خالی را
     * «نوع امنیت ناشناخته» می‌خواند و کل کانفیگ را رد می‌کند. این‌جا
     * پارامترهای خالی حذف و مقدارهای پیش‌فرض معتبر جایگزین می‌شوند تا
     * همان لینک بدون خطا به خروجی معتبر تبدیل شود.
     */
    fun repairLink(raw: String): String {
        val scheme = raw.substringBefore("://").lowercase()
        if (scheme != "vless" && scheme != "trojan") return raw
        val body = raw.substringAfter("://")
        val hashAt = body.indexOf('#')
        val fragment = if (hashAt >= 0) body.substring(hashAt) else ""
        val noHash = if (hashAt >= 0) body.substring(0, hashAt) else body
        val qAt = noHash.indexOf('?')
        if (qAt < 0) return raw
        val authority = noHash.substring(0, qAt)
        val params = LinkedHashMap<String, String>()
        noHash.substring(qAt + 1).split('&').forEach { kv ->
            if (kv.isEmpty()) return@forEach
            val i = kv.indexOf('=')
            val k = if (i < 0) kv else kv.substring(0, i)
            val v = if (i < 0) "" else kv.substring(i + 1)
            if (k.isBlank() || v.isBlank()) return@forEach
            params[k] = v
        }
        fun put(k: String, v: String) { if (params[k].isNullOrBlank()) params[k] = v }
        val sec = params["security"].orEmpty().lowercase()
        if (sec != "tls" && sec != "reality" && sec != "none") {
            params["security"] = if (scheme == "trojan") "tls" else "none"
        }
        if (scheme == "vless") put("encryption", "none")
        put("type", "tcp")
        if (params["type"] != "tcp") params.remove("flow")
        if (params["security"] != "none") put("fp", "chrome")
        val query = params.entries.joinToString("&") { (k, v) -> "$k=$v" }
        return "$scheme://$authority?$query$fragment"
    }

    /**
     * پروتکل‌های دیگر: فقط نام و آدرس برای نمایش خوانده می‌شود؛ ساخت
     * واقعی خروجی را خود هسته از روی لینک خام انجام می‌دهد.
     */
    private fun parseGeneric(raw: String): Server? {
        val scheme = raw.substringBefore("://").lowercase()
        val body = raw.substringAfter("://")
        val hashAt = body.indexOf('#')
        val name = if (hashAt >= 0) dec(body.substring(hashAt + 1)) else ""
        val noHash = if (hashAt >= 0) body.substring(0, hashAt) else body
        val qAt = noHash.indexOf('?')
        val authority = (if (qAt >= 0) noHash.substring(0, qAt) else noHash).trimEnd('/')
        val hostPort = authority.substringAfterLast('@')
        var host = hostPort
        var port = 443
        if (hostPort.startsWith("[")) {
            val close = hostPort.indexOf(']')
            if (close > 0) {
                host = hostPort.substring(1, close)
                port = hostPort.substring(close + 1).trimStart(':').toIntOrNull() ?: port
            }
        } else {
            val colon = hostPort.lastIndexOf(':')
            if (colon > 0) {
                host = hostPort.substring(0, colon)
                port = hostPort.substring(colon + 1).toIntOrNull() ?: port
            }
        }
        if (host.isBlank()) return null
        return Server(
            id = newId(),
            name = name.ifBlank { host },
            type = when (scheme) { "hy2" -> "hysteria2"; else -> scheme },
            address = host,
            port = port,
            network = "tcp",
            security = "none",
            raw = raw
        )
    }

    private fun parseVmess(raw: String): Server? {
        val j = try { JSONObject(b64(raw.substring(8))) } catch (_: Exception) { return null }
        val add = j.optString("add", "")
        val port = j.optString("port", "443").toIntOrNull() ?: 443
        if (add.isEmpty()) return null
        val tls = j.optString("tls", "").lowercase()
        val net = j.optString("net", "tcp").lowercase()
        return Server(
            id = newId(), name = j.optString("ps", add).ifBlank { add }, type = "vmess",
            address = add, port = port,
            uuid = j.optString("id", ""), alterId = j.optString("aid", "0").toIntOrNull() ?: 0,
            network = net,
            security = if (tls == "tls") "tls" else "none",
            sni = j.optString("sni", j.optString("host", "")),
            host = j.optString("host", ""),
            path = j.optString("path", ""),
            fp = j.optString("fp", "chrome"),
            alpn = j.optString("alpn", ""),
            headerType = j.optString("type", ""),
            raw = raw
        )
    }

    private fun parseVless(raw: String, trojan: Boolean): Server? {
        val body = raw.substring(raw.indexOf("://") + 3)
        val hashAt = body.indexOf('#')
        val name = if (hashAt >= 0) dec(body.substring(hashAt + 1)) else ""
        val noHash = if (hashAt >= 0) body.substring(0, hashAt) else body
        val qAt = noHash.indexOf('?')
        val authority = if (qAt >= 0) noHash.substring(0, qAt) else noHash
        val base = if (qAt >= 0) query(noHash.substring(qAt + 1)) else emptyMap<String, String>()
        // بعضی پنل‌ها پارامترهای reality/xhttp را داخل JSON به نام extra می‌فرستند
        val q = HashMap(base)
        val extraRaw = base["extra"].orEmpty()
        if (extraRaw.startsWith("{")) {
            try {
                val j = org.json.JSONObject(extraRaw)
                fun pick(vararg keys: String): String {
                    for (k in keys) if (j.has(k) && !j.isNull(k)) {
                        val v = j.optString(k, "")
                        if (v.isNotBlank()) return v
                    }
                    return ""
                }
                if (q["pbk"].isNullOrEmpty()) pick("publicKey", "pbk").let { if (it.isNotEmpty()) q["pbk"] = it }
                if (q["sid"].isNullOrEmpty()) pick("shortId", "sid").let { if (it.isNotEmpty()) q["sid"] = it }
                if (q["spx"].isNullOrEmpty()) pick("spiderX", "spx").let { if (it.isNotEmpty()) q["spx"] = it }
                if (q["sni"].isNullOrEmpty()) pick("serverName", "sni").let { if (it.isNotEmpty()) q["sni"] = it }
                if (q["path"].isNullOrEmpty()) pick("path").let { if (it.isNotEmpty()) q["path"] = it }
                if (q["host"].isNullOrEmpty()) pick("host").let { if (it.isNotEmpty()) q["host"] = it }
            } catch (_: Exception) { }
        }

        val at = authority.lastIndexOf('@')
        if (at < 0) return null
        val user = authority.substring(0, at)
        val hostPort = authority.substring(at + 1)
        var host: String
        var port: Int
        if (hostPort.startsWith("[")) {
            val close = hostPort.indexOf(']')
            if (close < 0) return null
            host = hostPort.substring(1, close)
            port = hostPort.substring(close + 1).trimStart(':').toIntOrNull() ?: 443
        } else {
            val colon = hostPort.lastIndexOf(':')
            host = if (colon >= 0) hostPort.substring(0, colon) else hostPort
            port = if (colon >= 0) hostPort.substring(colon + 1).toIntOrNull() ?: 443 else 443
        }
        if (host.isEmpty()) return null

        var sec = (q["security"] ?: if (trojan) "tls" else "none").lowercase().trim()
        if (sec != "tls" && sec != "reality" && sec != "none") sec = if (trojan) "tls" else "none"
        var network = (q["type"] ?: "tcp").lowercase().trim().ifBlank { "tcp" }
        val pbk = q["pbk"].orEmpty()
        if (pbk.isNotEmpty()) sec = "reality"
        var path = q["path"].orEmpty()
        if (network == "grpc" && q["serviceName"].isNullOrEmpty().not()) path = q["serviceName"].orEmpty()

        return Server(
            id = newId(), name = name.ifBlank { host },
            type = if (trojan) "trojan" else "vless",
            address = host, port = port,
            uuid = if (trojan) "" else dec(user),
            password = if (trojan) dec(user) else "",
            encryption = q["encryption"]?.trim()?.ifBlank { "none" } ?: "none",
            flow = q["flow"].orEmpty(),
            network = network,
            security = sec,
            sni = q["sni"] ?: q["peer"].orEmpty(),
            host = q["host"].orEmpty(),
            path = path,
            fp = q["fp"] ?: "chrome",
            alpn = q["alpn"].orEmpty(),
            headerType = q["headerType"].orEmpty(),
            mode = q["mode"].orEmpty(),
            pbk = pbk,
            sid = q["sid"].orEmpty(),
            spx = q["spx"].orEmpty(),
            allowInsecure = q["allowInsecure"] == "1" || q["insecure"] == "1",
            raw = raw
        )
    }

    private fun parseSs(raw: String): Server? {
        val body = raw.substring(5)
        val hashAt = body.indexOf('#')
        val name = if (hashAt >= 0) dec(body.substring(hashAt + 1)) else ""
        var rest = if (hashAt >= 0) body.substring(0, hashAt) else body
        val qAt = rest.indexOf('?')
        if (qAt >= 0) rest = rest.substring(0, qAt)

        var method = "aes-256-gcm"
        var password = ""
        var host: String
        var port = 8388
        val at = rest.lastIndexOf('@')
        if (at >= 0) {
            var ui = rest.substring(0, at)
            val hp = rest.substring(at + 1)
            if (!ui.contains(':')) ui = b64(ui)
            val c = ui.indexOf(':')
            if (c >= 0) { method = ui.substring(0, c); password = ui.substring(c + 1) } else password = ui
            val colon = hp.lastIndexOf(':')
            host = if (colon >= 0) hp.substring(0, colon) else hp
            port = if (colon >= 0) hp.substring(colon + 1).toIntOrNull() ?: 8388 else 8388
        } else {
            val d = b64(rest)
            val a = d.lastIndexOf('@')
            if (a < 0) return null
            val ui = d.substring(0, a)
            val hp = d.substring(a + 1)
            val c = ui.indexOf(':')
            method = ui.substring(0, c); password = ui.substring(c + 1)
            val colon = hp.lastIndexOf(':')
            host = hp.substring(0, colon); port = hp.substring(colon + 1).toIntOrNull() ?: 8388
        }
        host = host.removePrefix("[").removeSuffix("]")
        if (host.isEmpty()) return null
        return Server(
            id = newId(), name = name.ifBlank { host }, type = "ss",
            address = host, port = port, method = method, password = password,
            network = "tcp", security = "none", raw = raw
        )
    }

    private fun query(s: String): Map<String, String> {
        val out = HashMap<String, String>()
        s.trimStart('?').split('&').forEach { kv ->
            if (kv.isEmpty()) return@forEach
            val i = kv.indexOf('=')
            val k = if (i < 0) kv else kv.substring(0, i)
            val v = if (i < 0) "" else kv.substring(i + 1)
            out[dec(k)] = dec(v.replace('+', ' '))
        }
        return out
    }

    private fun dec(s: String): String = try { URLDecoder.decode(s, "UTF-8") } catch (_: Exception) { s }

    fun b64(s: String): String {
        val t = s.trim().replace('-', '+').replace('_', '/').replace(Regex("\\s+"), "")
        val pad = (4 - t.length % 4) % 4
        val padded = t + "=".repeat(pad)
        return try {
            String(Base64.decode(padded, Base64.DEFAULT), Charsets.UTF_8)
        } catch (_: Exception) { "" }
    }

    fun newId(): String = "srv-" + UUID.randomUUID().toString().substring(0, 8)
}
