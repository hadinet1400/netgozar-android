package top.netgozar.app.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.content.ContextCompat
import java.io.File
import kotlin.math.sqrt

/**
 * اطلاعات کامل دستگاه: سخت‌افزار، پردازنده، حافظه، فضا، باتری، نمایشگر،
 * سنسورها و مدت روشن‌بودن.
 *
 * همهٔ خواندن‌ها امن‌اند؛ هر مقداری که روی این گوشی در دسترس نباشد صفر یا
 * خالی برمی‌گردد و برنامه کرش نمی‌کند.
 */
object DeviceInfo {

    data class Core(val index: Int, val curMhz: Int, val maxMhz: Int)

    data class Mem(val total: Long, val avail: Long) {
        val used: Long get() = (total - avail).coerceAtLeast(0)
        val percent: Int get() = if (total <= 0) 0 else ((used * 100) / total).toInt().coerceIn(0, 100)
    }

    data class Storage(val total: Long, val free: Long) {
        val used: Long get() = (total - free).coerceAtLeast(0)
        val percent: Int get() = if (total <= 0) 0 else ((used * 100) / total).toInt().coerceIn(0, 100)
    }

    data class Battery(
        val percent: Int,
        val voltageMv: Int,
        val tempC: Float,
        val health: String,
        val technology: String,
        val charging: Boolean,
        val plugged: String,
        val currentMa: Int
    )

    data class Display(
        val widthPx: Int,
        val heightPx: Int,
        val densityDpi: Int,
        val inches: Float,
        val refreshHz: Float,
        val hdr: Boolean
    )

    data class Snap(
        val manufacturer: String,
        val brand: String,
        val model: String,
        val device: String,
        val board: String,
        val hardware: String,
        val android: String,
        val sdk: Int,
        val securityPatch: String,
        val kernel: String,
        val abi: String,
        val uptimeMs: Long,
        val rooted: Boolean,
        val cores: List<Core>,
        val cpuHardware: String,
        val ram: Mem,
        val storage: Storage,
        val battery: Battery,
        val display: Display,
        val sensors: List<String>,
        val appCount: Int
    )

    fun read(ctx: Context): Snap {
        val am = safe { ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager }
        val mi = ActivityManager.MemoryInfo()
        safe { am?.getMemoryInfo(mi) }
        val ram = Mem(
            total = if (mi.totalMem > 0) mi.totalMem else 0L,
            avail = if (mi.availMem > 0) mi.availMem else 0L
        )

        val stat = try { StatFs(Environment.getDataDirectory().path) } catch (_: Throwable) { null }
        val storage = if (stat != null) Storage(stat.totalBytes, stat.availableBytes) else Storage(0, 0)

        return Snap(
            manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() },
            brand = Build.BRAND.orEmpty().replaceFirstChar { it.uppercase() },
            model = Build.MODEL.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            board = Build.BOARD.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
            android = "Android ${Build.VERSION.RELEASE}",
            sdk = Build.VERSION.SDK_INT,
            securityPatch = if (Build.VERSION.SDK_INT >= 23) Build.VERSION.SECURITY_PATCH.orEmpty() else "",
            kernel = safe { System.getProperty("os.version") }.orEmpty(),
            abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
            uptimeMs = SystemClock.elapsedRealtime(),
            rooted = isRooted(),
            cores = readCores(),
            cpuHardware = safe { System.getProperty("ro.product.cpu.abi") }.orEmpty()
                .ifBlank { Build.SUPPORTED_ABIS.joinToString(", ") },
            ram = ram,
            storage = storage,
            battery = readBattery(ctx),
            display = readDisplay(ctx),
            sensors = readSensors(ctx),
            appCount = countApps(ctx)
        )
    }

    /* ---------------- پردازنده ---------------- */

    private fun readCores(): List<Core> {
        val n = Runtime.getRuntime().availableProcessors().coerceIn(1, 32)
        val out = ArrayList<Core>(n)
        for (i in 0 until n) {
            val cur = readFreq("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")
                ?: readFreq("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_cur_freq")
            val max = readFreq("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")
            out.add(Core(i, cur, max))
        }
        return out
    }

    /** مقدار فایل‌های cpufreq به کیلوهرتز است؛ خروجی مگاهرتز */
    private fun readFreq(path: String): Int = try {
        val f = File(path)
        if (f.exists() && f.canRead()) {
            (f.readText().trim().toLongOrNull() ?: 0L).let { if (it > 0) (it / 1000).toInt() else 0 }
        } else 0
    } catch (_: Throwable) { 0 }

    /* ---------------- باتری ---------------- */

    private fun readBattery(ctx: Context): Battery {
        var percent = -1
        var voltage = 0
        var temp = 0f
        var health = ""
        var tech = ""
        var charging = false
        var plugged = ""

        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val i: Intent? = try {
            ContextCompat.registerReceiver(ctx, null, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                ?: ctx.registerReceiver(null, filter)
        } catch (_: Throwable) {
            try { ctx.registerReceiver(null, filter) } catch (_: Throwable) { null }
        }
        if (i != null) {
            val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level >= 0 && scale > 0) percent = (level * 100 / scale)
            voltage = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
            temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
            health = when (i.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
                BatteryManager.BATTERY_HEALTH_GOOD -> "خوب"
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "داغ"
                BatteryManager.BATTERY_HEALTH_COLD -> "سرد"
                BatteryManager.BATTERY_HEALTH_DEAD -> "خراب"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "ولتاژ بالا"
                else -> "نامشخص"
            }
            tech = i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY).orEmpty()
            val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            plugged = when (i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
                BatteryManager.BATTERY_PLUGGED_AC -> "شارژر"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "بی‌سیم"
                else -> if (charging) "بله" else "خیر"
            }
        }

        val bm = safe { ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager }
        if (percent < 0) percent = safeInt { bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) } ?: 0
        val currentUa = safeInt { bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) } ?: 0

        return Battery(
            percent = percent.coerceIn(0, 100),
            voltageMv = voltage,
            tempC = temp,
            health = health,
            technology = tech,
            charging = charging,
            plugged = plugged,
            currentMa = currentUa / 1000
        )
    }

    /* ---------------- نمایشگر ---------------- */

    @Suppress("DEPRECATION")
    private fun readDisplay(ctx: Context): Display {
        val wm = safe { ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager }
        var w = 0
        var h = 0
        try {
            if (Build.VERSION.SDK_INT >= 30 && wm != null) {
                val b = wm.currentWindowMetrics.bounds
                w = b.width()
                h = b.height()
            } else if (wm != null) {
                val dm = DisplayMetrics()
                wm.defaultDisplay.getRealMetrics(dm)
                w = dm.widthPixels
                h = dm.heightPixels
            }
        } catch (_: Throwable) { }

        val dpi = safeInt { ctx.resources.displayMetrics.densityDpi } ?: 0
        val inches = if (dpi > 0 && w > 0 && h > 0) {
            (sqrt((w * w + h * h).toDouble()) / dpi).toFloat()
        } else 0f

        val hz = try {
            if (Build.VERSION.SDK_INT >= 30) ctx.display?.refreshRate ?: 0f
            else wm?.defaultDisplay?.refreshRate ?: 0f
        } catch (_: Throwable) { 0f }

        val hdr = try {
            if (Build.VERSION.SDK_INT >= 24 && wm != null) {
                wm.defaultDisplay.hdrCapabilities?.supportedHdrTypes?.isNotEmpty() == true
            } else false
        } catch (_: Throwable) { false }

        return Display(w, h, dpi, inches, hz, hdr)
    }

    /* ---------------- سنسورها و برنامه‌ها ---------------- */

    private fun readSensors(ctx: Context): List<String> = try {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as android.hardware.SensorManager
        sm.getSensorList(android.hardware.Sensor.TYPE_ALL).map { it.name }.distinct().take(60)
    } catch (_: Throwable) { emptyList() }

    private fun countApps(ctx: Context): Int = try {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0).size
    } catch (_: Throwable) { 0 }

    /** فقط وجود فایل su بررسی می‌شود؛ هیچ فرمانی اجرا نمی‌شود */
    private fun isRooted(): Boolean {
        val paths = listOf(
            "/system/app/Superuser.apk", "/sbin/su", "/system/bin/su", "/system/xbin/su",
            "/data/local/xbin/su", "/data/local/bin/su", "/system/sd/xbin/su",
            "/system/bin/failsafe/su", "/data/local/su", "/su/bin/su"
        )
        return paths.any { try { File(it).exists() } catch (_: Throwable) { false } }
    }

    /* ---------------- متن آماده برای اشتراک ---------------- */

    fun plain(s: Snap): String = buildString {
        appendLine("${s.manufacturer} ${s.model}")
        appendLine("${s.android} (SDK ${s.sdk}) · ${s.abi}")
        appendLine("Kernel ${s.kernel}")
        appendLine("CPU: ${s.cores.size} cores · " + s.cores.joinToString(" ") { "${it.curMhz}" } + " MHz")
        appendLine("RAM: ${s.ram.percent}% (${s.ram.used / 1024 / 1024} / ${s.ram.total / 1024 / 1024} MB)")
        appendLine("Storage: ${s.storage.percent}% free ${s.storage.free / 1024 / 1024 / 1024} GB")
        appendLine("Battery: ${s.battery.percent}% · ${s.battery.tempC}°C · ${s.battery.voltageMv} mV")
        appendLine("Display: ${s.display.widthPx}x${s.display.heightPx} · ${s.display.refreshHz} Hz")
    }

    private inline fun <T> safe(block: () -> T): T? = try { block() } catch (_: Throwable) { null }
    private inline fun safeInt(block: () -> Int?): Int? = try { block() } catch (_: Throwable) { null }
}
