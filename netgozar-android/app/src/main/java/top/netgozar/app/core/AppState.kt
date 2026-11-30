package top.netgozar.app.core

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.InetSocketAddress
import java.net.Socket

/** وضعیت مشترک برنامه؛ همهٔ درخواست‌های شبکه روی Dispatchers.IO اجرا می‌شوند */
object AppState {
    data class Ui(
        val servers: List<Server> = emptyList(),
        val selectedId: String = "",
        val plan: PlanState = PlanState(),
        val notices: List<Notice> = emptyList(),
        val unread: Int = 0,
        val noticesError: String = "",
        val noticesAt: Long = 0,
        val lang: String = "fa",
        val pings: Map<String, Long> = emptyMap(),
        val pinging: Boolean = false,
        val busy: String = "",
        val loadingPlan: Boolean = false,
        val loadingSub: Boolean = false,
        val coreReady: Boolean = false,
        val siteInfo: Api.SiteInfo = Api.SiteInfo()
    )

    val flow = MutableStateFlow(Ui())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var appCtx: Context? = null
    private var booted = false

    fun attach(ctx: Context) {
        if (appCtx == null) {
            appCtx = ctx.applicationContext
            Prefs.init(ctx)
        }
    }

    private fun upd(block: (Ui) -> Ui) { flow.value = block(flow.value) }

    fun toast(msg: String) = upd { it.copy(busy = msg) }
    fun clearToast() = upd { it.copy(busy = "") }

    /* ---------------- راه‌اندازی ---------------- */

    fun boot() {
        if (booted) return
        booted = true
        val list = Prefs.servers()
        val sel = Prefs.selected()?.id ?: list.firstOrNull()?.id ?: ""
        upd {
            it.copy(
                servers = list, selectedId = sel, lang = Prefs.language,
                notices = visibleNotices(Prefs.noticeCache(), Prefs.hasSerial),
                noticesAt = Prefs.notesAt,
                coreReady = top.netgozar.app.vpn.XrayEngine.available()
            )
        }
        recountUnread()
        refreshPlan(quiet = true)
        refreshNotices(manual = false)
        scope.launch {
            val info = Api.siteInfo()
            upd { it.copy(siteInfo = info) }
        }
    }

    /* ---------------- زبان ---------------- */

    fun setLang(code: String) {
        Prefs.language = code
        upd { it.copy(lang = Prefs.language) }
    }

    /* ---------------- سریال و اشتراک ---------------- */

    fun activate(raw: String) {
        val serial = raw.trim().uppercase().replace(" ", "")
        if (!Prefs.SERIAL_RE.matches(serial)) {
            toast(Lang.isEn() ? "Serial format is not valid (NG-XXXX-XXXX-XXXX)" : "فرمت سریال درست نیست (نمونه: NG-A1B2-C3D4-E5F6)")
            return
        }
        upd { it.copy(loadingPlan = true) }
        scope.launch {
            try {
                Api.activate(serial, Prefs.machineId)
                Prefs.serial = serial
                val plan = Api.status(serial, Prefs.machineId)
                upd { it.copy(plan = plan, loadingPlan = false) }
                toast(Lang.isEn() ? "Serial activated" : "سریال با موفقیت فعال شد")
                refreshSub()
                refreshNotices(manual = false)
            } catch (e: Exception) {
                upd { it.copy(loadingPlan = false, plan = PlanState(active = false, serial = serial, reason = e.message.orEmpty())) }
                toast(e.message ?: "خطا")
            }
        }
    }

    fun refreshPlan(quiet: Boolean = false) {
        val serial = Prefs.serial
        if (!Prefs.SERIAL_RE.matches(serial)) {
            upd { it.copy(plan = PlanState(active = false)) }
            return
        }
        if (!quiet) upd { it.copy(loadingPlan = true) }
        scope.launch {
            try {
                val plan = Api.status(serial, Prefs.machineId)
                upd { it.copy(plan = plan, loadingPlan = false) }
            } catch (e: Exception) {
                val cached = flow.value.plan
                upd {
                    it.copy(
                        loadingPlan = false,
                        plan = if (cached.active) cached.copy(offline = true)
                        else PlanState(active = false, serial = serial, reason = e.message.orEmpty())
                    )
                }
            }
        }
    }

    fun refreshSub(silent: Boolean = false) {
        val serial = Prefs.serial
        if (!Prefs.SERIAL_RE.matches(serial)) {
            if (!silent) toast(Lang.isEn() ? "Activate a serial first" : "اول سریال را فعال کن")
            return
        }
        upd { it.copy(loadingSub = true) }
        scope.launch {
            try {
                val sub = Api.subscription(serial, Prefs.machineId)
                if (sub.links.isEmpty()) {
                    upd { it.copy(loadingSub = false) }
                    toast(sub.note.ifBlank { Lang.isEn().let { en -> if (en) "No servers in subscription" else "سروری در اشتراک نیست" } })
                    return@launch
                }
                val old = Prefs.servers()
                val favKeys = old.filter { it.favorite }.map { it.key() }.toSet()
                val groupByKey = old.associate { it.key() to it.group }
                val merged = mutableListOf<Server>()
                sub.links.forEach { link ->
                    val s = Links.parse(link) ?: return@forEach
                    val k = s.key()
                    val prev = old.firstOrNull { it.key() == k }
                    s.id = prev?.id ?: s.id
                    s.favorite = prev?.favorite ?: favKeys.contains(k)
                    s.group = prev?.group ?: groupByKey[k].orEmpty()
                    merged.add(s)
                }
                Prefs.saveServers(merged)
                val sel = Prefs.selectedId.takeIf { id -> merged.any { it.id == id } } ?: merged.firstOrNull()?.id.orEmpty()
                Prefs.selectedId = sel
                upd { it.copy(servers = merged, selectedId = sel, loadingSub = false) }
            } catch (e: Exception) {
                upd { it.copy(loadingSub = false) }
                toast(e.message ?: "خطا")
            }
        }
    }

    fun addLinks(text: String) {
        val found = Links.extract(text)
        if (found.isEmpty()) {
            toast(Lang.isEn() ? "No valid link found" : "لینک معتبری پیدا نشد")
            return
        }
        val list = Prefs.servers().toMutableList()
        var added = 0
        found.forEach { link ->
            val s = Links.parse(link) ?: return@forEach
            if (list.any { it.key() == s.key() }) return@forEach
            list.add(s); added++
        }
        if (added == 0) {
            toast(Lang.isEn() ? "These servers already exist" : "این سرورها قبلاً اضافه شده‌اند")
            return
        }
        Prefs.saveServers(list)
        val sel = Prefs.selectedId.ifBlank { list.firstOrNull()?.id.orEmpty() }
        Prefs.selectedId = sel
        upd { it.copy(servers = list, selectedId = sel) }
        toast(if (Lang.isEn()) "$added server(s) added" else "$added سرور اضافه شد")
    }

    fun deleteServer(id: String) {
        val list = Prefs.servers().filter { it.id != id }
        Prefs.saveServers(list)
        val sel = if (Prefs.selectedId == id) (list.firstOrNull()?.id ?: "") else Prefs.selectedId
        Prefs.selectedId = sel
        upd { it.copy(servers = list, selectedId = sel) }
    }

    fun toggleFavorite(id: String) {
        val list = Prefs.servers()
        val s = list.firstOrNull { it.id == id } ?: return
        s.favorite = !s.favorite
        Prefs.saveServers(list)
        upd { it.copy(servers = list.toList()) }
    }

    fun select(id: String) {
        Prefs.selectedId = id
        upd { it.copy(selectedId = id) }
    }

    fun selected(): Server? = flow.value.servers.firstOrNull { it.id == flow.value.selectedId }
        ?: flow.value.servers.firstOrNull()

    /* ---------------- پینگ ---------------- */

    fun pingAll() {
        if (flow.value.pinging) return
        upd { it.copy(pinging = true) }
        scope.launch {
            val list = flow.value.servers
            val results = HashMap<String, Long>()
            list.forEach { s ->
                val ms = ping(s)
                if (ms != null) results[s.id] = ms
                upd { it.copy(pings = it.pings + (s.id to (ms ?: -1L))) }
            }
            upd { it.copy(pinging = false) }
        }
    }

    private fun ping(s: Server): Long? = try {
        val t0 = System.nanoTime()
        Socket().use { it.connect(InetSocketAddress(s.address, s.port), 3000) }
        (System.nanoTime() - t0) / 1_000_000
    } catch (_: Exception) { null }

    /* ---------------- اعلان‌ها ---------------- */

    private fun visibleNotices(list: List<Notice>, licensed: Boolean): List<Notice> {
        val now = System.currentTimeMillis()
        return list.filter { it.visible(now, licensed) }
            .sortedWith(compareByDescending<Notice> { if (it.pinned) 1 else 0 }.thenByDescending { it.createdAt })
    }

    private fun recountUnread() {
        val read = Prefs.readIds()
        val unread = flow.value.notices.count { read.indexOf(it.id) < 0 }
        upd { it.copy(unread = unread) }
    }

    fun refreshNotices(manual: Boolean = false) {
        scope.launch {
            try {
                val arr = Api.notices()
                if (arr == null) {
                    if (manual) toast(Lang.isEn() ? "Could not refresh notices" : "دریافت اعلان‌ها ناموفق بود")
                    upd { it.copy(noticesError = Lang.isEn().let { en -> if (en) "Could not reach the server" else "ارتباط با سرور برقرار نشد" }) }
                    return@launch
                }
                Prefs.saveNoticeCache(arr)
                val parsed = mutableListOf<Notice>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { Notice.fromJson(it)?.let { n -> parsed.add(n) } }
                }
                Prefs.notesAt = System.currentTimeMillis()
                val prevIds = flow.value.notices.map { it.id }.toSet()
                val vis = visibleNotices(parsed, Prefs.hasSerial)
                val fresh = vis.filter { !prevIds.contains(it.id) && !Prefs.readIds().contains(it.id) }
                upd { it.copy(notices = vis, noticesError = "", noticesAt = System.currentTimeMillis()) }
                recountUnread()
                if (fresh.isNotEmpty() && prevIds.isNotEmpty() && Prefs.notifyNew) notifyNew(fresh.size, fresh.first())
                if (manual) toast(Lang.isEn() ? "Notices updated" : "اعلان‌ها به‌روز شد")
            } catch (e: Exception) {
                Log.w("NG", e.message.orEmpty())
                upd { it.copy(noticesError = e.message.orEmpty()) }
                if (manual) toast(e.message ?: "خطا")
            }
        }
    }

    fun markRead(id: Int) {
        Prefs.markRead(id)
        recountUnread()
    }

    fun markAllRead() {
        Prefs.markAllRead(flow.value.notices.map { it.id })
        recountUnread()
    }

    /** اعلان اندرویدی برای اعلان‌های تازهٔ سایت */
    private fun notifyNew(count: Int, first: Notice) {
        val ctx = appCtx ?: return
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return
            val channel = "ng_notices"
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                if (nm.getNotificationChannel(channel) == null) {
                    nm.createNotificationChannel(
                        android.app.NotificationChannel(
                            channel,
                            if (Lang.isEn()) "Site notices" else "اعلان‌های سایت",
                            android.app.NotificationManager.IMPORTANCE_DEFAULT
                        )
                    )
                }
            }
            val intent = android.content.Intent(ctx, top.netgozar.app.MainActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pi = android.app.PendingIntent.getActivity(
                ctx, 2, intent,
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
            )
            val en = Lang.isEn()
            val n = androidx.core.app.NotificationCompat.Builder(ctx, channel)
                .setSmallIcon(top.netgozar.app.R.drawable.ic_notification)
                .setContentTitle(
                    if (en) "NetGozar — $count new notice" + (if (count > 1) "s" else "")
                    else "NetGozar — $count اعلان جدید"
                )
                .setContentText(first.title(en))
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            nm.notify(2300, n)
        } catch (_: Throwable) { }
    }

    /* ---------------- عیب‌یابی ---------------- */

    fun checkSite() {
        scope.launch {
            val r = Net.call(Api.route("site.php?action=catalog"), "GET", null, 12000)
            val ok = r.error.isEmpty() && r.status in 200..299
            toast(
                when {
                    ok && Lang.isEn() -> "Connection to site is OK"
                    ok -> "ارتباط با سایت برقرار است"
                    Lang.isEn() -> "Connection failed: ${r.error.ifBlank { "HTTP ${r.status}" }}"
                    else -> "ارتباط برقرار نشد: ${r.error.ifBlank { "HTTP ${r.status}" }}"
                }
            )
        }
    }

    fun copyDeviceId(ctx: Context) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager ?: return
        cm.setPrimaryClip(android.content.ClipData.newPlainText("device", Prefs.machineId))
        toast(Lang.isEn() ? "Copied" : "کپی شد")
    }

    suspend fun withIo(block: suspend () -> Unit) = withContext(Dispatchers.IO) { block() }
}
