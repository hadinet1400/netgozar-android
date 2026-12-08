package top.netgozar.app.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.CellIdentityNr
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellSignalStrengthNr
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/**
 * اطلاعات آنتن، دکل، سیم‌کارت‌ها و شبکهٔ فعلی گوشی.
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
        val bandwidthMhz: Int
    ) {
        /** قدرت سیگنال ۰ تا ۱۰۰ برای نمودار */
        val strength: Int get() = strengthOf(tech, rsrp, sinr, level)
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
        val cells: List<Cell>
    ) {
        val main: Cell? get() = cells.firstOrNull { it.registered } ?: cells.firstOrNull()
        val strength: Int get() = main?.strength ?: -1
        val title: String get() = "SIM ${slot + 1}"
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
        val main: Cell? get() = cells.firstOrNull { it.registered } ?: cells.firstOrNull()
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
            val subTm = safe { tm?.createForSubscriptionId(subId) }
            val cells = if (cellsOk && subTm != null) readCells(subTm) else emptyList()
            val mcc = if (Build.VERSION.SDK_INT >= 29) safe { info.mccString } else null
            val mnc = if (Build.VERSION.SDK_INT >= 29) safe { info.mncString } else null
            val slot = safeInt { info.simSlotIndex } ?: 0
            out.add(
                Sim(
                    slot = slot,
                    subId = subId,
                    operator = opLabel(mcc, mnc).ifBlank {
                        safe { subTm?.networkOperatorName } ?: ""
                    },
                    carrier = safe { info.carrierName?.toString() } ?: "",
                    display = safe { info.displayName?.toString() } ?: "",
                    number = safe { info.number } ?: "",
                    mccMnc = buildString {
                        if (!mcc.isNullOrBlank()) append(mcc)
                        if (!mnc.isNullOrBlank()) {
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
                    tech = techLabel(safeInt { subTm?.dataNetworkType } ?: 0),
                    cells = cells
                )
            )
        }

        if (out.isEmpty()) {
            // تک‌سیم‌کارت یا نبود دسترسی به فهرست اشتراک‌ها
            val cells = if (cellsOk && tm != null) readCells(tm) else emptyList()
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
                    tech = techLabel(safeInt { tm?.dataNetworkType } ?: 0),
                    cells = cells
                )
            )
        }
        // سیم‌کارت دیتا اول، بعد بر اساس شمارهٔ شیار
        return out.sortedWith(compareByDescending<Sim> { it.isData }.thenBy { it.slot })
    }

    private fun readCells(tm: TelephonyManager): List<Cell> {
        // اندروید مقادیر allCellInfo را تا یک دقیقه کش می‌کند و همان مقدار
        // قدیمی را برمی‌گرداند؛ در نتیجه صفحه «زنده» به نظر نمی‌رسد.
        // اینجا صریحاً خواندن تازه درخواست می‌شود (اندروید ۱۱ به بعد).
        refresh(tm)
        val list = try { tm.allCellInfo } catch (_: Throwable) { null } ?: return emptyList()
        val out = ArrayList<Cell>(list.size)
        for (ci in list) {
            val c = try { mapCell(ci) } catch (_: Throwable) { null }
            if (c != null) out.add(c)
        }
        // ثبت‌شده‌ها اول، بعد بقیه
        return out.sortedByDescending { it.registered }
    }

    @Volatile
    private var lastRefresh = 0L

    /**
     * درخواست تازه‌سازی فوری از مودم.
     *
     * بدون این فراخوانی، `allCellInfo` ممکن است تا ۶۰ ثانیه مقدار قبلی را
     * برگرداند. نتیجهٔ خواندن تازه در `allCellInfo` بعدی می‌آید، پس همین‌جا
     * فقط درخواست می‌دهیم. برای اینکه مودم زیر فشار نیفتد حداکثر هر
     * ۱٫۵ ثانیه یک‌بار اجرا می‌شود.
     */
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun refresh(tm: TelephonyManager) {
        if (Build.VERSION.SDK_INT < 30) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastRefresh < 1_500) return
        lastRefresh = now
        runCatching {
            tm.requestCellInfoUpdate(
                java.util.concurrent.Executor { it.run() },
                object : TelephonyManager.CellInfoCallback() {
                    override fun onCellInfo(cellInfo: MutableList<CellInfo>) = Unit
                }
            )
        }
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
                val earfcn = safeInt { id.earfcn } ?: -1
                val bandNum = lteBandOf(earfcn)
                Cell(
                    tech = "4G LTE",
                    registered = ci.isRegistered,
                    operator = opLabel(safe { id.mccString }, safe { id.mncString }),
                    band = if (bandNum > 0) "B$bandNum" else "—",
                    bandLabel = lteBandFreq(bandNum),
                    earfcn = earfcn,
                    pci = safeInt { id.pci } ?: -1,
                    tac = safeInt { id.tac } ?: -1,
                    cellId = cellIdOf(safeLong { id.ci.toLong() }),
                    rsrp = real(safeInt { s.rsrp } ?: Int.MIN_VALUE),
                    rsrq = real(safeInt { s.rsrq } ?: Int.MIN_VALUE),
                    sinr = real(safeInt { s.rssnr } ?: Int.MIN_VALUE),
                    rssi = real(safeInt { s.rssi } ?: Int.MIN_VALUE),
                    level = safeInt { s.level } ?: 0,
                    bandwidthMhz = (safeInt { id.bandwidth } ?: 0) / 1000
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
                    earfcn = safeInt { id.uarfcn } ?: -1,
                    pci = safeInt { id.psc } ?: -1,
                    tac = -1,
                    cellId = cellIdOf(safeLong { id.cid.toLong() }),
                    rsrp = Int.MIN_VALUE,
                    rsrq = Int.MIN_VALUE,
                    sinr = Int.MIN_VALUE,
                    rssi = real(safeInt { s.dbm } ?: Int.MIN_VALUE),
                    level = safeInt { s.level } ?: 0,
                    bandwidthMhz = 0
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
                    earfcn = safeInt { id.arfcn } ?: -1,
                    pci = -1,
                    tac = safeInt { id.lac } ?: -1,
                    cellId = cellIdOf(safeLong { id.cid.toLong() }),
                    rsrp = Int.MIN_VALUE,
                    rsrq = Int.MIN_VALUE,
                    sinr = Int.MIN_VALUE,
                    rssi = real(safeInt { s.dbm } ?: Int.MIN_VALUE),
                    level = safeInt { s.level } ?: 0,
                    bandwidthMhz = 0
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
        val nrarfcn = if (id != null) (safeInt { id.nrarfcn } ?: -1) else -1
        val bandNum = nrBandOf(nrarfcn)
        return Cell(
            tech = "5G NR",
            registered = n.isRegistered,
            operator = if (id != null) opLabel(safe { id.mccString }, safe { id.mncString }) else "",
            band = if (bandNum > 0) "n$bandNum" else "—",
            bandLabel = nrBandFreq(bandNum),
            earfcn = nrarfcn,
            pci = if (id != null) (safeInt { id.pci } ?: -1) else -1,
            tac = if (id != null) (safeInt { id.tac } ?: -1) else -1,
            cellId = if (id != null) cellIdOf(safeLong { id.nci }) else "—",
            rsrp = real(if (s != null) (safeInt { s.ssRsrp } ?: Int.MAX_VALUE) else Int.MAX_VALUE),
            rsrq = real(if (s != null) (safeInt { s.ssRsrq } ?: Int.MAX_VALUE) else Int.MAX_VALUE),
            sinr = real(if (s != null) (safeInt { s.ssSinr } ?: Int.MAX_VALUE) else Int.MAX_VALUE),
            rssi = Int.MIN_VALUE,
            level = if (s != null) (safeInt { s.level } ?: 0) else 0,
            bandwidthMhz = 0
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

    /** کیفیت کلی ۰ تا ۱۰۰ از روی RSRP و SINR (و در نبودشان، سطح آنتن) */
    fun strengthOf(tech: String, rsrp: Int, sinr: Int, level: Int): Int {
        val validRsrp = rsrp != Int.MAX_VALUE && rsrp != Int.MIN_VALUE && rsrp < -40
        if (!validRsrp) return (level.coerceIn(0, 4) * 25)
        // RSRP: -140..-60  →  0..100
        val base = ((rsrp + 140) * 100 / 80).coerceIn(0, 100)
        val validSinr = sinr != Int.MAX_VALUE && sinr != Int.MIN_VALUE && sinr > -30
        if (!validSinr) return base
        // SINR: -10..25 → 0..100
        val q = ((sinr + 10) * 100 / 35).coerceIn(0, 100)
        return (base * 0.6 + q * 0.4).toInt().coerceIn(0, 100)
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

    private fun lteBandOf(earfcn: Int): Int {
        if (earfcn < 0) return 0
        return when {
            earfcn in 0..599 -> 1
            earfcn in 600..1199 -> 2
            earfcn in 1200..1949 -> 3
            earfcn in 1950..2399 -> 4
            earfcn in 2400..2649 -> 5
            earfcn in 2750..3449 -> 7
            earfcn in 3450..3799 -> 8
            earfcn in 5010..5179 -> 12
            earfcn in 5180..5279 -> 13
            earfcn in 5280..5379 -> 14
            earfcn in 5730..5849 -> 17
            earfcn in 5850..5999 -> 18
            earfcn in 6000..6149 -> 19
            earfcn in 6150..6449 -> 20
            earfcn in 6450..6599 -> 21
            earfcn in 8040..8689 -> 25
            earfcn in 8690..9039 -> 26
            earfcn in 9210..9659 -> 28
            earfcn in 9770..9869 -> 30
            earfcn in 36200..36349 -> 34
            earfcn in 36350..36949 -> 38
            earfcn in 37750..38249 -> 38
            earfcn in 38650..39649 -> 40
            earfcn in 39650..41589 -> 41
            earfcn in 41590..43589 -> 42
            earfcn in 43590..45589 -> 43
            earfcn in 45590..46589 -> 44
            earfcn in 46590..46789 -> 45
            earfcn in 46790..54539 -> 46
            earfcn in 65536..66435 -> 65
            earfcn in 66436..67335 -> 66
            else -> 0
        }
    }

    private fun lteBandFreq(band: Int): String = when (band) {
        1 -> "2100 MHz"; 2 -> "1900 MHz"; 3 -> "1800 MHz"; 4 -> "AWS 1700"
        5 -> "850 MHz"; 7 -> "2600 MHz"; 8 -> "900 MHz"; 12 -> "700 MHz"
        13 -> "700 MHz"; 14 -> "700 MHz"; 17 -> "700 MHz"; 18 -> "850 MHz"
        19 -> "850 MHz"; 20 -> "800 MHz"; 21 -> "1500 MHz"; 25 -> "1900 MHz"
        26 -> "850 MHz"; 28 -> "700 MHz"; 30 -> "2300 MHz"; 34 -> "2000 MHz"
        38 -> "2600 TDD"; 40 -> "2300 TDD"; 41 -> "2500 TDD"; 42 -> "3500 TDD"
        43 -> "3700 TDD"; 44 -> "700 TDD"; 45 -> "1500 TDD"; 46 -> "5200 TDD"
        65 -> "2100 MHz"; 66 -> "2100 MHz"; else -> ""
    }

    private fun nrBandOf(arfcn: Int): Int {
        if (arfcn < 0) return 0
        return when {
            arfcn in 422000..434000 -> 1
            arfcn in 361000..376000 -> 3
            arfcn in 151600..160600 -> 28
            arfcn in 499200..537999 -> 41
            arfcn in 620000..653333 -> 78
            arfcn in 693334..733333 -> 79
            else -> 0
        }
    }

    private fun nrBandFreq(band: Int): String = when (band) {
        1 -> "2100 MHz"; 3 -> "1800 MHz"; 28 -> "700 MHz"
        41 -> "2500 TDD"; 78 -> "3500 TDD"; 79 -> "4700 TDD"
        else -> ""
    }

    /* ---------------- ابزارهای کوچک ---------------- */

    private fun real(v: Int): Int = if (v == Int.MAX_VALUE || v == Int.MIN_VALUE) Int.MIN_VALUE else v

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
            if (c.sinr != Int.MIN_VALUE) append(" · SINR ${c.sinr} dB")
            append(" · ${c.quality}")
        }
    }
}
