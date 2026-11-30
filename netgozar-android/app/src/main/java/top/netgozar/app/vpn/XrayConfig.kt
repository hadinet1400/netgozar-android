package top.netgozar.app.vpn

import org.json.JSONArray
import org.json.JSONObject
import top.netgozar.app.core.Server

/**
 * تولید کانفیگ Xray برای اندروید.
 * ترافیک از TUN می‌آید؛ فایل‌دیسکریپتور TUN با «xray.tun.fd» به هسته داده می‌شود
 * (روش رسمی Xray-core روی اندروید).
 */
object XrayConfig {

    fun build(s: Server, tunFd: Int, smart: Boolean = true): String {
        val cfg = JSONObject()

        cfg.put("env", JSONObject().put("xray.tun.fd", tunFd.toString()))
        cfg.put("log", JSONObject().put("loglevel", "warning"))

        val inbound = JSONObject()
            .put("tag", "tun-in")
            .put("protocol", "tun")
            .put("settings", JSONObject().put("name", "tun0").put("mtu", 1500))
            .put("sniffing", JSONObject()
                .put("enabled", true)
                .put("destOverride", JSONArray().put("http").put("tls").put("quic")))
        cfg.put("inbounds", JSONArray().put(inbound))

        val outs = JSONArray()
        outs.put(proxyOutbound(s))
        outs.put(JSONObject().put("tag", "direct").put("protocol", "freedom"))
        outs.put(JSONObject().put("tag", "block").put("protocol", "blackhole"))
        outs.put(JSONObject().put("tag", "dns-out").put("protocol", "dns")
            .put("settings", JSONObject().put("address", "1.1.1.1").put("network", "udp")))
        cfg.put("outbounds", outs)

        cfg.put("dns", JSONObject()
            .put("servers", JSONArray().put("1.1.1.1").put("8.8.8.8"))
            .put("queryStrategy", "UseIPv4"))

        val rules = JSONArray()
        rules.put(JSONObject().put("type", "field").put("inboundTag", JSONArray().put("tun-in"))
            .put("port", 53).put("outboundTag", "dns-out"))
        rules.put(JSONObject().put("type", "field")
            .put("ip", JSONArray().put("10.0.0.0/8").put("172.16.0.0/12")
                .put("192.168.0.0/16").put("169.254.0.0/16"))
            .put("outboundTag", "direct"))
        if (smart) {
            rules.put(JSONObject().put("type", "field")
                .put("domain", JSONArray().put("regexp:\\.ir$"))
                .put("outboundTag", "direct"))
        }
        rules.put(JSONObject().put("type", "field")
            .put("network", "tcp,udp").put("outboundTag", "proxy"))

        cfg.put("routing", JSONObject()
            .put("domainStrategy", "IPIfNonMatch")
            .put("rules", rules))

        return cfg.toString()
    }

    /** خروجی اتصال مطابق همان ساختاری که نسخهٔ ویندوز برای Xray می‌سازد */
    private fun proxyOutbound(s: Server): JSONObject {
        var nw = s.network.lowercase().ifBlank { "tcp" }
        var sec = s.security.lowercase().ifBlank { "none" }
        if (s.pbk.isNotEmpty()) sec = "reality"

        val st = JSONObject().put("network", nw).put("security", sec)
        when (sec) {
            "tls" -> {
                val tls = JSONObject()
                    .put("serverName", s.sni.ifBlank { s.host.ifBlank { s.address } })
                    .put("allowInsecure", s.allowInsecure)
                    .put("fingerprint", s.fp.ifBlank { "chrome" })
                if (s.alpn.isNotBlank()) {
                    tls.put("alpn", JSONArray(s.alpn.split(',').map { it.trim() }.filter { it.isNotEmpty() }))
                }
                st.put("tlsSettings", tls)
            }
            "reality" -> st.put("realitySettings", JSONObject()
                .put("serverName", s.sni.ifBlank { s.address })
                .put("fingerprint", s.fp.ifBlank { "chrome" })
                .put("publicKey", s.pbk)
                .put("shortId", s.sid)
                .put("spiderX", s.spx))
        }

        when (nw) {
            "tcp" -> if (s.headerType == "http") {
                val req = JSONObject().put("path", JSONArray().put(s.path.ifBlank { "/" }))
                if (s.host.isNotBlank()) req.put("headers", JSONObject().put("Host", JSONArray().put(s.host)))
                st.put("tcpSettings", JSONObject().put("header", JSONObject().put("type", "http").put("request", req)))
            }
            "ws" -> {
                val ws = JSONObject().put("path", s.path.ifBlank { "/" })
                if (s.host.isNotBlank()) ws.put("headers", JSONObject().put("Host", s.host))
                st.put("wsSettings", ws)
            }
            "grpc" -> st.put("grpcSettings", JSONObject()
                .put("serviceName", s.path).put("multiMode", s.mode == "multi"))
            "httpupgrade" -> st.put("httpupgradeSettings", JSONObject()
                .put("path", s.path.ifBlank { "/" }).put("host", s.host))
            "xhttp", "splithttp" -> {
                st.put("network", "xhttp")
                st.put("xhttpSettings", JSONObject()
                    .put("path", s.path.ifBlank { "/" })
                    .put("host", s.host)
                    .put("mode", s.mode.ifBlank { "auto" }))
            }
            "h2", "http" -> {
                st.put("network", "h2")
                val hosts = if (s.host.isBlank()) JSONArray() else JSONArray().put(s.host)
                st.put("httpSettings", JSONObject().put("path", s.path.ifBlank { "/" }).put("host", hosts))
            }
        }

        val out = JSONObject().put("tag", "proxy")
        when (s.type) {
            "vless" -> out.put("protocol", "vless").put("settings", JSONObject().put("vnext",
                JSONArray().put(JSONObject()
                    .put("address", s.address).put("port", s.port)
                    .put("users", JSONArray().put(JSONObject()
                        .put("id", s.uuid)
                        .put("encryption", s.encryption.ifBlank { "none" })
                        .put("flow", s.flow)
                        .put("email", "user@ng"))))))
            "vmess" -> out.put("protocol", "vmess").put("settings", JSONObject().put("vnext",
                JSONArray().put(JSONObject()
                    .put("address", s.address).put("port", s.port)
                    .put("users", JSONArray().put(JSONObject()
                        .put("id", s.uuid)
                        .put("alterId", s.alterId)
                        .put("security", "auto")
                        .put("email", "user@ng"))))))
            "trojan" -> {
                if (sec == "none") {
                    st.put("security", "tls")
                    st.put("tlsSettings", JSONObject()
                        .put("serverName", s.sni.ifBlank { s.address })
                        .put("allowInsecure", s.allowInsecure)
                        .put("fingerprint", s.fp.ifBlank { "chrome" }))
                }
                out.put("protocol", "trojan").put("settings", JSONObject().put("servers",
                    JSONArray().put(JSONObject()
                        .put("address", s.address).put("port", s.port)
                        .put("password", s.password.ifBlank { s.uuid })
                        .put("email", "user@ng"))))
            }
            "ss" -> out.put("protocol", "shadowsocks").put("settings", JSONObject().put("servers",
                JSONArray().put(JSONObject()
                    .put("address", s.address).put("port", s.port)
                    .put("method", s.method.ifBlank { "aes-256-gcm" })
                    .put("password", s.password))))
            else -> throw IllegalArgumentException("protocol")
        }
        out.put("streamSettings", st)
        return out
    }
}
