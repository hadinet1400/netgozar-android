package top.netgozar.app.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.SystemClock
import android.telephony.CellIdentityNr
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.SignalStrength
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

/**
 * اطلاعات آنتن، دکل، سیم‌کارت‌ها و شبکهٔ فعلی گوشی.
 *
 * دو نکتهٔ مهم که باعث می‌شد عددها با برنامه‌های دیگر فرق کند و اینجا حل شده‌اند:
 *
 * ۱) `allCellInfo` تا حدود یک دقیقه مقدار قبلی را کش می‌کند. اینجا با
 *    `requestCellInfoUpdate` خواندن تازه از مودم گرفته می‌شود و همان جواب
 *    (نه کش) نمایش داده می‌شود؛ در نتیجه عددها لحظه‌ای‌اند.
 * ۲) در حالت تجمیع حامل (CA) چند دکل هم‌زمان «ثبت‌شده» گزارش می‌شوند و
 *    برداشتن اولین آن‌ها باند را اشتباه نشان می‌داد. حالا دکل اصلیِ
 *    سرویس‌دهنده با تطبیق MCC/MNC همان سیم‌کارت و RSRP رسمیِ خود مودم
 *    انتخاب می‌شود.
 *
 * همهٔ خواندن‌ها محافظه‌کارانه‌اند: روی هر ROM یا هر نسخهٔ اندروید ممکن است
 * یک فیلد وجود نداشته باشد یا مجوز نداشته باشیم؛ در آن حالت «—» نمایش داده
 * می‌شود و برنامه خطا نمی‌دهد.
 */
object SignalInfo {

    data class Cell(
        val tech: String,          // LTE / 5G NR / 3G / 2G
        val registered: Boolean,
        val operator: String,
        val band: String,          // B3 / n78 / —
        val bandLabel: String,     // 1800 MHz
        val earfcn: Int,
        val pci: Int,
        val tac: Int,
        val cellId: String,
        val rsrp: Int,             // dBm
        val rsrq: Int,             // dB
        val sinr: Int,             // dB
        val rssi: Int,             // dBm
        val level: Int,            // 0..4
        val bandwidthMhz: Int,
        val ta: Int = -1,          // Timing Advance
        val mcc: Int = -1,
        val mnc: Int = -1
    ) {
        /** قدرت سیگنال ۰ تا ۱۰۰ برای نمودار */
        val strength: Int get() = strengthOf(tech, rsrp, rsrq, sinr, level)
        val quality: String get() = qualityLabel(strength)
    }

    /** یک سیم‌کارت با همهٔ مشخصات خواندنی‌اش */
    data class Sim(
        val slot: Int,             // 0 = سیم‌کارت ۱
        val subId: Int,
        val operator: String,      // MCI / Irancell / …
        val carrier: String,       // نام اپراتور از خود سیم‌کارت
        val display: String,       // نامی که کاربر گذاشته
        val number: String,        // شمارهٔ سیم‌کارت (اگر اپراتور داده باشد)
        val mccMnc: String,        // 432-35
        val country: String,       // ir
        val roaming: Boolean,
        val dataEnabled: Boolean,
        val isData: Boolean,       // سیم‌کارت دیتای فعال
        val tech: String,          // نوع شبکهٔ همین سیم‌کارت
        val cells: List<Cell>,
        val serving: Cell? = null  // دکلی که همین حالا به آن وصل است
    ) {
        val main: Cell? get() = serving ?: cells.firstOrNull { it.registered } ?: cells.firstOrNull()
        val strength: Int get() = main?.strength ?: -1
        val title: String get() = "SIM ${slot + 1}"

        /** تعداد حامل‌های هم‌زمان (تجمیع حامل) */
        val carriers: Int get() = cells.count { it.registered }

        /** مجموع پهنای باند حامل‌های فعال */
        val aggregateMhz: Int get() = cells.filter { it.registered }.sumOf { it.bandwidthMhz }
    }

    data class Snap(
        val hasPermission: Boolean,
        val operator: String,
        val simOperator: String,
        val tech: String,
        val simCount: Int,
        val sims: List<Sim>,
        val cells: List<Cell>,
        val downKbps: Int,
        val upKbps: Int,
        val iface: String,
        val ipv4: String,
        val dns: List<String>,
        val metered: Boolean,
        val wifi: Boolean
    ) {
        val main: Cell? get() = dataSim?.main
            ?: cells.firstOrNull { it.registered } ?: cells.firstOrNull()
        val dataSim: Sim? get() = sims.firstOrNull { it.isData } ?: sims.firstOrNull()
    }

    fun hasPermission(ctx: Context): Boolean {
        // اندروید ۱۰ به بعد برای خواندن فهرست دکل‌ها «مکان دقیق» می‌خواهد؛
        // مجوز وضعیت تلفن فقط برای نوع شبکه و نام اپراتور کمک می‌کند.
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    /** برای خواندن فهرست سیم‌کارت‌ها و نوع شبکهٔ هر کدام */
    fun hasPhonePermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    fun read(ctx: Context): Snap {
        val tm = try { ctx.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager } catch (_: Throwable) { null }
        val cm = try { ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager } catch (_: Throwable) { null }

        val operator = (safe { tm?.networkOperatorName } ?: "")
            .ifBlank { safe { tm?.simOperatorName } ?: "" }
        val simOperator = safe { tm?.simOperatorName } ?: ""
        val allowed = hasPermission(ctx)
        // مشخصات سیم‌کارت‌ها به مجوز «وضعیت تلفن» نیاز دارد، نه به مکان.
        val phoneOk = hasPhonePermission(ctx)

        val sims = readSims(ctx, tm, phoneOk, allowed)
        val dataSim = sims.firstOrNull { it.isData } ?: sims.firstOrNull()
        val cells = dataSim?.cells ?: emptyList()

        var down = 0
        var up = 0
        var metered = false
        var wifi = false
        var iface = ""
        var ipv4 = ""
        val dns = mutableListOf<String>()
        try {
            val active = cm?.activeNetwork
            val caps = if (active != null) cm?.getNetworkCapabilities(active) else null
            if (caps != null) {
                down = caps.linkDownstreamBandwidthKbps
                up = caps.linkUpstreamBandwidthKbps
                metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                val lp = cm?.getLinkProperties(active)
                if (lp != null) {
                    iface = lp.interfaceName.orEmpty()
                    ipv4 = lp.linkAddresses.firstOrNull { it.address is java.net.Inet4Address }
                        ?.address?.hostAddress.orEmpty()
                    dns.addAll(lp.dnsServers.mapNotNull { it.hostAddress })
                }
            }
        } catch (_: Throwable) { }

        return Snap(
            hasPermission = allowed,
            operator = dataSim?.operator?.ifBlank { operator } ?: operator,
            simOperator = simOperator,
            tech = dataSim?.tech ?: techLabel(safeInt { tm?.dataNetworkType } ?: 0),
            simCount = if (sims.isNotEmpty()) sims.size else (safeInt { tm?.phoneCount } ?: 1),
            sims = sims,
            cells = cells,
            downKbps = down,
            upKbps = up,
            iface = iface,
            ipv4 = ipv4,
            dns = dns,
            metered = metered,
            wifi = wifi
        )
    }

    /* ---------------- سیم‌کارت‌ها ---------------- */

    /**
     * فهرست سیم‌کارت‌های فعال با مشخصات کامل.
     *
     * فهرست اشتراک‌ها روی اندروید ۱۰ به بعد مجوز «وضعیت تلفن» می‌خواهد؛ اگر
     * نبود یا گوشی تک‌سیم‌کارت بود، یک سیم‌کارت از خود TelephonyManager
     * ساخته می‌شود تا صفحه خالی نماند.
     */
    private fun readSims(
        ctx: Context,
        tm: TelephonyManager?,
        phoneOk: Boolean,
        cellsOk: Boolean
    ): List<Sim> {
        val out = ArrayList<Sim>(2)
        val sm = safe { ctx.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager }
        val dataSub = if (phoneOk) {
            safeInt { SubscriptionManager.getDefaultDataSubscriptionId() } ?: -1
        } else -1
        val list: List<SubscriptionInfo> =
            if (phoneOk) (safe { sm?.activeSubscriptionInfoList } ?: emptyList()) else emptyList()

        for (info in list) {
            val subId = safeInt { info.subscriptionId } ?: -1
            val subTm = if (subId >= 0) safe { tm?.createForSubscriptionId(subId) } ?: tm else tm
            val netType = safeInt { subTm?.dataNetworkType } ?: 0
            val raw = if (cellsOk && subTm != null) readCells(subTm, subId) else emptyList()
            val mccS = if (Build.VERSION.SDK_INT >= 29) safe { info.mccString } else null
            val mncS = if (Build.VERSION.SDK_INT >= 29) safe { info.mncString } else null
            val mcc = mccS?.toIntOrNull() ?: -1
            val mnc = mncS?.toIntOrNull() ?: -1
            val carrier = safe { info.carrierName?.toString() } ?: ""
            val auth = if (Build.VERSION.SDK_INT >= 29) authStrength(subTm, netType) else null
            val cells = ownCells(raw, mcc, mnc)
            val slot = safeInt { info.simSlotIndex } ?: 0
            out.add(
                Sim(
                    slot = slot,
                    subId = subId,
                    // نام واقعی سیم‌کارت از خود اپراتور دقیق‌تر از جدول MCC/MNC است
                    operator = carrier.ifBlank {
                        opLabel(mccS, mncS).ifBlank { safe { subTm?.networkOperatorName } ?: "" }
                    },
                    carrier = carrier,
                    display = safe { info.displayName?.toString() } ?: "",
                    number = safe { info.number } ?: "",
                    mccMnc = buildString {
                        if (mcc >= 0) append(mcc)
                        if (mnc >= 0) {
                            if (isNotEmpty()) append("-")
                            append(mnc)
                        }
                    },
                    country = if (Build.VERSION.SDK_INT >= 28) (safe { info.countryIso } ?: "") else "",
                    roaming = safe { subTm?.isNetworkRoaming } ?: false,
                    dataEnabled = if (Build.VERSION.SDK_INT >= 26) {
                        safe { subTm?.isDataEnabled } ?: false
                    } else true,
                    isData = subId == dataSub,
                    tech = techLabel(netType),
                    cells = cells,
                    serving = pickServing(cells, mcc, mnc, netType, auth)
                )
            )
        }

        if (out.isEmpty()) {
            // تک‌سیم‌کارت یا نبود دسترسی به فهرست اشتراک‌ها
            val netType = safeInt { tm?.dataNetworkType } ?: 0
            val raw = if (cellsOk && tm != null) readCells(tm, -1) else emptyList()
            val auth = if (Build.VERSION.SDK_INT >= 29) authStrength(tm, netType) else null
            val op = (safe { tm?.networkOperatorName } ?: "")
                .ifBlank { safe { tm?.simOperatorName } ?: "" }
            out.add(
                Sim(
                    slot = 0,
                    subId = -1,
                    operator = op,
                    carrier = safe { tm?.simOperatorName } ?: "",
                    display = "",
                    number = "",
                    mccMnc = safe { tm?.simOperator } ?: "",
                    country = safe { tm?.networkCountryIso } ?: "",
                    roaming = safe { tm?.isNetworkRoaming } ?: false,
                    dataEnabled = true,
                    isData = true,
                    tech = techLabel(netType),
                    cells = raw,
                    serving = pickServing(raw, -1, -1, netType, auth)
                )
            )
        }
        // سیم‌کارت دیتا اول، بعد بر اساس شمارهٔ شیار
        return out.sortedWith(compareByDescending<Sim> { it.isData }.thenBy { it.slot })
    }

    /**
     * دکل‌های مربوط به همین سیم‌کارت.
     *
     * بعضی گوشی‌ها برای هر دو شیار همان فهرست سیم‌کارت دیتا را برمی‌گردانند؛
     * اگر MCC/MNC سیم‌کارت معلوم باشد و دکلی با آن مطابق باشد، بقیه کنار
     * گذاشته می‌شوند تا باند و قدرتِ سیم‌کارت دیگر نمایش داده نشود.
     */
    private fun ownCells(cells: List<Cell>, mcc: Int, mnc: Int): List<Cell> {
        if (mcc < 0 || cells.isEmpty()) return cells
        val known = cells.filter { it.mcc > 0 }
        // اگر مودم برای دکل‌ها MCC نمی‌دهد، همین فهرست بهترین چیزی است که داریم
        if (known.isEmpty()) return cells
        // اگر هیچ دکلی مال این سیم‌کارت نبود، یعنی گوشی دکل سیم‌کارت دیگر را
        // برگردانده؛ نمایش ندادن بهتر از نمایش عدد اشتباه است.
        return known.filter { it.mcc == mcc && (mnc < 0 || it.mnc == mnc) }
    }

    /* ---------------- خواندن تازه از مودم ---------------- */

    private class Fresh(val at: Long, val list: List<CellInfo>)

    /** آخرین جواب تازهٔ مودم برای هر اشتراک */
    private val fresh = ConcurrentHashMap<Int, Fresh>()

    /** برای انتظار کوتاه تا رسیدن جواب تازه */
    private val gates = ConcurrentHashMap<Int, CountDownLatch>()

    /** آیا گوشی به requestCellInfoUpdate جواب می‌دهد؟ (null = هنوز معلوم نیست) */
    private val supported = ConcurrentHashMap<Int, Boolean>()

    private fun readCells(tm: TelephonyManager, subId: Int): List<Cell> {
        val raw = rawCells(tm, subId)
        val out = ArrayList<Cell>(raw.size)
        for (ci in raw) {
            val c = try { mapCell(ci) } catch (_: Throwable) { null }
            if (c != null) out.add(c)
        }
        // ثبت‌شده‌ها اول، بعد بقیه
        return out.sortedByDescending { it.registered }
    }

    /**
     * فهرست دکل‌ها از مودم، تازه و نه از کش.
     *
     * `requestCellInfoUpdate` نتیجه را غیرهم‌زمان در callback می‌دهد؛ پس
     * همان‌جا ذخیره می‌شود و این تابع حداکثر چند صد میلی‌ثانیه منتظر آن
     * می‌ماند. اگر گوشی جواب نداد، `allCellInfo` استفاده می‌شود.
     */
    private fun rawCells(tm: TelephonyManager, subId: Int): List<CellInfo> {
        if (Build.VERSION.SDK_INT >= 30) {
            requestFresh(tm, subId)
            if (supported[subId] != false) {
                runCatching { gates[subId]?.await(150, TimeUnit.MILLISECONDS) }
            }
            val f = fresh[subId]
            if (f != null && f.list.isNotEmpty() &&
                SystemClock.elapsedRealtime() - f.at < 6_000
            ) return f.list
        }
        return safe { tm.allCellInfo } ?: emptyList()
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun requestFresh(tm: TelephonyManager, subId: Int) {
        val now = SystemClock.elapsedRealtime()
        val prev = fresh[subId]
        if (prev != null && now - prev.at < 800) return
        val gate = CountDownLatch(1)
        gates[subId] = gate
        val ok = runCatching {
            tm.requestCellInfoUpdate(
                Executor { it.run() },
                object : TelephonyManager.CellInfoCallback() {
                    override fun onCellInfo(cellInfo: MutableList<CellInfo>) {
                        fresh[subId] = Fresh(SystemClock.elapsedRealtime(), ArrayList(cellInfo))
                        supported[subId] = true
                        gate.countDown()
                    }

                    override fun onError(errorCode: Int, detail: Throwable?) {
                        // خطای موقت مودم دلیل بر پشتیبانی‌نکردن گوشی نیست؛
                        // فقط همین نوبت از کش استفاده می‌شود.
                        gate.countDown()
                    }
                }
            )
        }.isSuccess
        if (!ok) {
            supported[subId] = false
            gate.countDown()
        }
    }

    /**
     * قدرت رسمی دکل سرویس‌دهنده از خود مودم (اندروید ۱۰ به بعد).
     * برای تشخیص دکل اصلی در حالت تجمیع حامل استفاده می‌شود.
     */
    private data class Auth(val rsrp: Int, val rsrq: Int, val sinr: Int, val level: Int)

    @androidx.annotation.RequiresApi(29)
    private fun authStrength(tm: TelephonyManager?, netType: Int): Auth? {
        val ss: SignalStrength = safe { tm?.signalStrength } ?: return null
        val list = safe { ss.cellSignalStrengths } ?: return null
        if (list.isEmpty()) return null
        val wantNr = netType == TelephonyManager.NETWORK_TYPE_NR
        val pick = list.firstOrNull {
            if (wantNr) it is CellSignalStrengthNr else it is CellSignalStrengthLte
        } ?: list.firstOrNull()
        return when (pick) {
            is CellSignalStrengthLte -> Auth(
                valid(pick.rsrp), valid(pick.rsrq), valid(pick.rssnr), pick.level
            )
            is CellSignalStrengthNr -> Auth(
                valid(pick.ssRsrp), valid(pick.ssRsrq), valid(pick.ssSinr), pick.level
            )
            else -> null
        }
    }

    /**
     * دکل اصلی سرویس‌دهنده را انتخاب می‌کند.
     *
     * در تجمیع حامل چند دکل «ثبت‌شده» گزارش می‌شوند و اولین آن‌ها لزوماً
     * دکل اصلی نیست؛ به همین دلیل RSRP رسمی مودم ملاک قرار می‌گیرد.
     */
    private fun pickServing(
        cells: List<Cell>,
        mcc: Int,
        mnc: Int,
        netType: Int,
        auth: Auth?
    ): Cell? {
        if (cells.isEmpty()) return null
        var pool = cells.filter { it.registered }
        if (pool.isEmpty()) pool = cells

        if (mcc >= 0) {
            val own = pool.filter { it.mcc == mcc && (mnc < 0 || it.mnc == mnc) }
            if (own.isNotEmpty()) pool = own
        }

        val wantNr = netType == TelephonyManager.NETWORK_TYPE_NR
        val sameTech = pool.filter { if (wantNr) it.tech == "5G NR" else it.tech != "5G NR" }
        if (sameTech.isNotEmpty()) pool = sameTech

        // Timing Advance فقط برای دکل اصلی (PCell) گزارش می‌شود؛ اگر تنها یک
        // دکل آن را داشته باشد، همان دکل سرویس‌دهنده است.
        val ta = pool.filter { it.ta >= 0 }
        if (ta.size == 1) return ta.first()

        if (auth != null && auth.rsrp != Int.MIN_VALUE) {
            val near = pool.filter { it.rsrp != Int.MIN_VALUE }
                .minByOrNull { kotlin.math.abs(it.rsrp - auth.rsrp) }
            if (near != null && kotlin.math.abs(near.rsrp - auth.rsrp) <= 3) {
                return near.copy(
                    rsrq = if (near.rsrq != Int.MIN_VALUE) near.rsrq else auth.rsrq,
                    sinr = if (near.sinr != Int.MIN_VALUE) near.sinr else auth.sinr
                )
            }
        }

        return pool.maxWithOrNull(
            compareBy<Cell> { it.level }
                .thenBy { if (it.rsrp == Int.MIN_VALUE) -999 else it.rsrp }
        )
    }

    private fun mapCell(ci: CellInfo): Cell? {
        // کلاس‌های 5G فقط از اندروید ۱۰ وجود دارند؛ روی نسخه‌های قدیمی‌تر
        // هرگز به آن‌ها دست نمی‌زنیم.
        if (Build.VERSION.SDK_INT >= 29) {
            mapNr(ci)?.let { return it }
        }
        return when (ci) {
            is CellInfoLte -> {
                val id = ci.cellIdentity
                val s = ci.cellSignalStrength
                val earfcn = intOr(safeInt { id.earfcn }, -1)
                val bandNum = lteBandOf(earfcn)
                val bw = intOr(safeInt { id.bandwidth }, -1)
                Cell(
                    tech = "4G LTE",
                    registered = ci.isRegistered,
                    operator = opLabel(safe { id.mccString }, safe { id.mncString }),
                    band = if (bandNum > 0) "B$bandNum" else "—",
                    bandLabel = lteBandFreq(bandNum),
                    earfcn = earfcn,
                    pci = intOr(safeInt { id.pci }, -1),
                    tac = intOr(safeInt { id.tac }, -1),
                    cellId = cellIdOf(safeLong { id.ci.toLong() }),
                    rsrp = valid(safeInt { s.rsrp } ?: Int.MIN_VALUE),
                    rsrq = valid(safeInt { s.rsrq } ?: Int.MIN_VALUE),
                    sinr = valid(safeInt { s.rssnr } ?: Int.MIN_VALUE),
                    rssi = valid(safeInt { s.rssi } ?: Int.MIN_VALUE),
                    level = safeInt { s.level } ?: 0,
                    bandwidthMhz = if (bw in 1_400..100_000) bw / 1000 else 0,
                    ta = if (Build.VERSION.SDK_INT >= 29) intOr(safeInt { s.timingAdvance }, -1) else -1,
                    mcc = safe { id.mccString }?.toIntOrNull() ?: -1,
                    mnc = safe { id.mncString }?.toIntOrNull() ?: -1
                )
            }
            is CellInfoWcdma -> {
                val id = ci.cellIdentity
                val s = ci.cellSignalStrength
                Cell(
                    tech = "3G",
                    registered = ci.isRegistered,
                    operator = opLabel(safe { id.mccString }, safe { id.mncString }),
                    band = "—", bandLabel = "",
                    earfcn = intOr(safeInt { id.uarfcn }, -1),
                    pci = intOr(safeInt { id.psc }, -1),
                    tac = -1,
                    cellId = cellIdOf(safeLong { id.cid.toLong() }),
                    rsrp = Int.MIN_VALUE,
                    rsrq = Int.MIN_VALUE,
                    sinr = Int.MIN_VALUE,
                    rssi = valid(safeInt { s.dbm } ?: Int.MIN_VALUE),
                    level = safeInt { s.level } ?: 0,
                    bandwidthMhz = 0,
                    mcc = safe { id.mccString }?.toIntOrNull() ?: -1,
                    mnc = safe { id.mncString }?.toIntOrNull() ?: -1
                )
            }
            is CellInfoGsm -> {
                val id = ci.cellIdentity
                val s = ci.cellSignalStrength
                Cell(
                    tech = "2G",
                    registered = ci.isRegistered,
                    operator = opLabel(safe { id.mccString }, safe { id.mncString }),
                    band = "—", bandLabel = "",
                    earfcn = intOr(safeInt { id.arfcn }, -1),
                    pci = -1,
                    tac = intOr(safeInt { id.lac }, -1),
                    cellId = cellIdOf(safeLong { id.cid.toLong() }),
                    rsrp = Int.MIN_VALUE,
                    rsrq = Int.MIN_VALUE,
                    sinr = Int.MIN_VALUE,
                    rssi = valid(safeInt { s.dbm } ?: Int.MIN_VALUE),
                    level = safeInt { s.level } ?: 0,
                    bandwidthMhz = 0,
                    mcc = safe { id.mccString }?.toIntOrNull() ?: -1,
                    mnc = safe { id.mncString }?.toIntOrNull() ?: -1
                )
            }
            else -> null
        }
    }

    @androidx.annotation.RequiresApi(29)
    private fun mapNr(ci: CellInfo): Cell? {
        val n = ci as? CellInfoNr ?: return null
        val id = n.cellIdentity as? CellIdentityNr
        val s = n.cellSignalStrength as? CellSignalStrengthNr
        val nrarfcn = if (id != null) intOr(safeInt { id.nrarfcn }, -1) else -1
        val bandNum = nrBandOf(nrarfcn)
        return Cell(
            tech = "5G NR",
            registered = n.isRegistered,
            operator = if (id != null) opLabel(safe { id.mccString }, safe { id.mncString }) else "",
            band = if (bandNum > 0) "n$bandNum" else "—",
            bandLabel = nrBandFreq(bandNum),
            earfcn = nrarfcn,
            pci = if (id != null) intOr(safeInt { id.pci }, -1) else -1,
            tac = if (id != null) intOr(safeInt { id.tac }, -1) else -1,
            cellId = if (id != null) cellIdOf(safeLong { id.nci }) else "—",
            rsrp = if (s != null) valid(safeInt { s.ssRsrp } ?: Int.MIN_VALUE) else Int.MIN_VALUE,
            rsrq = if (s != null) valid(safeInt { s.ssRsrq } ?: Int.MIN_VALUE) else Int.MIN_VALUE,
            sinr = if (s != null) valid(safeInt { s.ssSinr } ?: Int.MIN_VALUE) else Int.MIN_VALUE,
            rssi = Int.MIN_VALUE,
            level = if (s != null) (safeInt { s.level } ?: 0) else 0,
            bandwidthMhz = 0,
            mcc = if (id != null) (safe { id.mccString }?.toIntOrNull() ?: -1) else -1,
            mnc = if (id != null) (safe { id.mncString }?.toIntOrNull() ?: -1) else -1
        )
    }

    /* ---------------- برچسب‌ها ---------------- */

    fun techLabel(t: Int): String = when (t) {
        TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
        TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
        TelephonyManager.NETWORK_TYPE_HSPAP, TelephonyManager.NETWORK_TYPE_HSPA,
        TelephonyManager.NETWORK_TYPE_HSDPA, TelephonyManager.NETWORK_TYPE_HSUPA,
        TelephonyManager.NETWORK_TYPE_UMTS, TelephonyManager.NETWORK_TYPE_EVDO_0,
        TelephonyManager.NETWORK_TYPE_EVDO_A, TelephonyManager.NETWORK_TYPE_EVDO_B,
        TelephonyManager.NETWORK_TYPE_EHRPD, TelephonyManager.NETWORK_TYPE_TD_SCDMA -> "3G"
        TelephonyManager.NETWORK_TYPE_EDGE, TelephonyManager.NETWORK_TYPE_GPRS,
        TelephonyManager.NETWORK_TYPE_CDMA, TelephonyManager.NETWORK_TYPE_1xRTT,
        TelephonyManager.NETWORK_TYPE_IDEN, TelephonyManager.NETWORK_TYPE_GSM -> "2G"
        else -> "—"
    }

    /**
     * کیفیت کلی ۰ تا ۱۰۰ از روی RSRP و کیفیت (SINR و در نبودش RSRQ).
     * اگر هیچ‌کدام نبود، از سطح آنتن استفاده می‌شود.
     */
    fun strengthOf(tech: String, rsrp: Int, rsrq: Int, sinr: Int, level: Int): Int {
        val hasRsrp = rsrp != Int.MAX_VALUE && rsrp != Int.MIN_VALUE && rsrp < -40
        if (!hasRsrp) return level.coerceIn(0, 4) * 25
        // RSRP: -140..-60  →  0..100
        val base = ((rsrp + 140) * 100 / 80).coerceIn(0, 100)
        val hasSinr = sinr != Int.MAX_VALUE && sinr != Int.MIN_VALUE && sinr > -30
        if (hasSinr) {
            // SINR: -10..25 → 0..100
            val q = ((sinr + 10) * 100 / 35).coerceIn(0, 100)
            return (base * 0.6 + q * 0.4).toInt().coerceIn(0, 100)
        }
        val hasRsrq = rsrq != Int.MAX_VALUE && rsrq != Int.MIN_VALUE && rsrq in -30..0
        if (hasRsrq) {
            // RSRQ: -20..-3 → 0..100
            val q = ((rsrq + 20) * 100 / 17).coerceIn(0, 100)
            return (base * 0.65 + q * 0.35).toInt().coerceIn(0, 100)
        }
        return base
    }

    fun qualityLabel(strength: Int): String = when {
        strength >= 80 -> "عالی"
        strength >= 60 -> "خوب"
        strength >= 40 -> "متوسط"
        strength >= 20 -> "ضعیف"
        else -> "خیلی ضعیف"
    }

    /** برچسب انگلیسی برای حالت دو‌زبانه */
    fun qualityLabel(strength: Int, en: Boolean): String = if (!en) qualityLabel(strength) else when {
        strength >= 80 -> "Excellent"
        strength >= 60 -> "Good"
        strength >= 40 -> "Fair"
        strength >= 20 -> "Weak"
        else -> "Very weak"
    }

    /* ---------------- باند از EARFCN/ARFCN ---------------- */

    /** جدول کامل محدودهٔ EARFCN باندهای LTE (۳GPP TS 36.101) */
    private fun lteBandOf(earfcn: Int): Int {
        if (earfcn < 0) return 0
        return when {
            earfcn in 0..599 -> 1
            earfcn in 600..1199 -> 2
            earfcn in 1200..1949 -> 3
            earfcn in 1950..2399 -> 4
            earfcn in 2400..2649 -> 5
            earfcn in 2650..2749 -> 6
            earfcn in 2750..3449 -> 7
            earfcn in 3450..3799 -> 8
            earfcn in 3800..4149 -> 9
            earfcn in 4150..4749 -> 10
            earfcn in 4750..4949 -> 11
            earfcn in 5010..5179 -> 12
            earfcn in 5180..5279 -> 13
            earfcn in 5280..5379 -> 14
            earfcn in 5380..5739 -> 15
            earfcn in 5740..5849 -> 16
            earfcn in 5850..5999 -> 17
            earfcn in 6000..6149 -> 18
            earfcn in 6150..6449 -> 19
            earfcn in 6450..6599 -> 20
            earfcn in 6600..7399 -> 21
            earfcn in 7400..7699 -> 22
            earfcn in 7700..8039 -> 23
            earfcn in 8040..8689 -> 24
            earfcn in 8690..9039 -> 25
            earfcn in 9040..9209 -> 26
            earfcn in 9210..9659 -> 27
            earfcn in 9660..9769 -> 28
            earfcn in 9770..9869 -> 29
            earfcn in 9870..9919 -> 30
            earfcn in 9920..10359 -> 31
            earfcn in 36000..36199 -> 33
            earfcn in 36200..36349 -> 34
            earfcn in 36350..36949 -> 35
            earfcn in 36950..37549 -> 36
            earfcn in 37550..37749 -> 37
            earfcn in 37750..38249 -> 38
            earfcn in 38250..38649 -> 39
            earfcn in 38650..39649 -> 40
            earfcn in 39650..41589 -> 41
            earfcn in 41590..43589 -> 42
            earfcn in 43590..45589 -> 43
            earfcn in 45590..46589 -> 44
            earfcn in 46590..46789 -> 45
            earfcn in 46790..54539 -> 46
            earfcn in 54540..55239 -> 47
            earfcn in 55240..56739 -> 48
            earfcn in 56740..58239 -> 49
            earfcn in 58240..59089 -> 50
            earfcn in 59090..59139 -> 51
            earfcn in 59140..60139 -> 52
            earfcn in 60140..60254 -> 53
            earfcn in 65536..66435 -> 65
            earfcn in 66436..67335 -> 66
            earfcn in 67336..67535 -> 67
            earfcn in 67536..67835 -> 68
            earfcn in 67836..68335 -> 69
            earfcn in 68336..68585 -> 70
            earfcn in 68586..68935 -> 71
            earfcn in 68936..68985 -> 72
            earfcn in 68986..69035 -> 73
            earfcn in 69036..69465 -> 74
            earfcn in 69466..70315 -> 75
            earfcn in 70316..70365 -> 76
            earfcn in 70366..70545 -> 85
            else -> 0
        }
    }

    private fun lteBandFreq(band: Int): String = when (band) {
        1 -> "2100 MHz"; 2 -> "1900 MHz"; 3 -> "1800 MHz"; 4 -> "AWS 1700"
        5 -> "850 MHz"; 6 -> "850 MHz"; 7 -> "2600 MHz"; 8 -> "900 MHz"
        9 -> "1800 MHz"; 10 -> "AWS 1700"; 11 -> "1500 MHz"; 12 -> "700 MHz"
        13 -> "700 MHz"; 14 -> "700 MHz"; 15 -> "1900 MHz"; 16 -> "1900 MHz"
        17 -> "700 MHz"; 18 -> "850 MHz"; 19 -> "850 MHz"; 20 -> "800 MHz"
        21 -> "1500 MHz"; 22 -> "3500 TDD"; 23 -> "2000 MHz"; 24 -> "1600 MHz"
        25 -> "1900 MHz"; 26 -> "850 MHz"; 27 -> "850 MHz"; 28 -> "700 MHz"
        29 -> "700 MHz"; 30 -> "2300 MHz"; 31 -> "450 MHz"; 32 -> "1500 MHz"
        33 -> "1900 TDD"; 34 -> "2000 TDD"; 35 -> "1900 TDD"; 36 -> "1900 TDD"
        37 -> "1900 TDD"; 38 -> "2600 TDD"; 39 -> "1900 TDD"; 40 -> "2300 TDD"
        41 -> "2500 TDD"; 42 -> "3500 TDD"; 43 -> "3700 TDD"; 44 -> "700 TDD"
        45 -> "1500 TDD"; 46 -> "5200 TDD"; 47 -> "5900 TDD"; 48 -> "3500 TDD"
        49 -> "3500 TDD"; 50 -> "1500 TDD"; 51 -> "1500 TDD"; 52 -> "3300 TDD"
        65 -> "2100 MHz"; 66 -> "AWS 1700"; 67 -> "700 MHz"; 68 -> "700 MHz"
        69 -> "2500 TDD"; 70 -> "AWS 1700"; 71 -> "600 MHz"
        85 -> "700 MHz"
        else -> ""
    }

    /** محدودهٔ NR-ARFCN باندهای ۵G (۳GPP TS 38.104) */
    private fun nrBandOf(arfcn: Int): Int {
        if (arfcn < 0) return 0
        return when {
            arfcn in 151600..160600 -> 28
            arfcn in 158200..164200 -> 20
            arfcn in 173800..178800 -> 5
            arfcn in 185000..192000 -> 8
            arfcn in 361000..376000 -> 3
            arfcn in 386000..398000 -> 2
            arfcn in 422000..434000 -> 1
            arfcn in 460000..480000 -> 40
            arfcn in 499200..537999 -> 41
            arfcn in 524000..538000 -> 7
            arfcn in 620000..653333 -> 78
            arfcn in 653334..680000 -> 77
            arfcn in 693334..733333 -> 79
            arfcn in 2016667..2070832 -> 258
            arfcn in 2070833..2084999 -> 261
            arfcn in 2229166..2279169 -> 260
            else -> 0
        }
    }

    private fun nrBandFreq(band: Int): String = when (band) {
        1 -> "2100 MHz"; 2 -> "1900 MHz"; 3 -> "1800 MHz"; 5 -> "850 MHz"
        7 -> "2600 MHz"; 8 -> "900 MHz"; 20 -> "800 MHz"; 28 -> "700 MHz"
        40 -> "2300 TDD"; 41 -> "2500 TDD"; 77 -> "3700 TDD"; 78 -> "3500 TDD"
        79 -> "4700 TDD"; 258 -> "26 GHz"; 260 -> "39 GHz"; 261 -> "28 GHz"
        else -> ""
    }

    /* ---------------- ابزارهای کوچک ---------------- */

    /** مقدارهای «ناموجود» اندروید (Int.MAX_VALUE) را به MIN_VALUE تبدیل می‌کند */
    private fun valid(v: Int): Int =
        if (v == Int.MAX_VALUE || v == Int.MIN_VALUE) Int.MIN_VALUE else v

    private fun intOr(v: Int?, fallback: Int): Int =
        if (v == null || v == Int.MAX_VALUE || v == Int.MIN_VALUE) fallback else v

    private fun cellIdOf(v: Long?): String = when {
        v == null || v < 0 -> "—"
        else -> v.toString()
    }

    /**
     * نام اپراتور از MCC/MNC. `mccString` روی کلاس پایه نیست و فقط روی
     * نوع مشخص هر دکل وجود دارد؛ همین‌جا از رشته‌ها استفاده می‌شود.
     */
    private fun opLabel(mccS: String?, mncS: String?): String {
        val mcc = mccS?.toIntOrNull() ?: -1
        val mnc = mncS?.toIntOrNull() ?: -1
        return when {
            mcc == 432 && mnc == 11 -> "MCI"
            mcc == 432 && mnc == 35 -> "Irancell"
            mcc == 432 && mnc == 20 -> "Rightel"
            mcc == 432 && mnc == 32 -> "Taliya"
            mcc == 432 && mnc == 14 -> "Shatel"
            mcc == 432 -> "432-$mnc"
            mcc > 0 -> "$mcc-$mnc"
            else -> ""
        }
    }

    private inline fun <T> safe(block: () -> T): T? = try { block() } catch (_: Throwable) { null }
    private inline fun safeInt(block: () -> Int?): Int? = try { block() } catch (_: Throwable) { null }
    private inline fun safeLong(block: () -> Long?): Long? = try { block() } catch (_: Throwable) { null }

    /** نسخهٔ خلاصه برای گزارش و اشتراک‌گذاری */
    fun summary(ctx: Context): String {
        val s = read(ctx)
        val c = s.main ?: return "No cell information"
        return buildString {
            append("${s.operator} · ${s.tech}")
            append(" · ${c.band} ${c.bandLabel}")
            if (c.rsrp != Int.MIN_VALUE) append(" · RSRP ${c.rsrp} dBm")
            if (c.rsrq != Int.MIN_VALUE) append(" · RSRQ ${c.rsrq} dB")
            if (c.sinr != Int.MIN_VALUE) append(" · SINR ${c.sinr} dB")
            append(" · ${c.quality}")
        }
    }
}
