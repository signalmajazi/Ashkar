package ir.ashkar.app.core

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** وضعیت زندهٔ رم و برنامه‌های در حال اجرا */
data class RamSnapshot(
    val total: Long,
    val avail: Long,
    val used: Long,
    val freeable: Long,
    val thirdParty: List<AppEntry>,
    val systemApps: List<AppEntry>,
    val lockedCount: Int,
    val usedUsageStats: Boolean
) {
    val usedPercent: Int get() = if (total <= 0) 0 else ((used * 100) / total).toInt()
    val availPercent: Int get() = if (total <= 0) 0 else ((avail * 100) / total).toInt()
}

/** نتیجهٔ افزایش سرعت */
data class BoostResult(
    val closed: Int,
    val freedRam: Long,
    val freedCache: Long
) {
    val totalFreed: Long get() = freedRam + freedCache
}

/**
 * افزایش سرعت رم: بستن برنامه‌های پس‌زمینه با killBackgroundProcesses (بدون روت)
 * و پاک‌کردن کش خود آشکار. «برنامه‌های در حال اجرا» از دو مسیر واقعی خوانده می‌شوند:
 * فهرست پردازش‌های در حال اجرای سیستم و رویدادهای استفادهٔ اخیر (اگر دسترسی آمار استفاده باشد).
 */
object RamBooster {

    private const val RECENT_WINDOW_MS = 15L * 60L * 1000L

    fun snapshot(ctx: Context, all: List<AppEntry>): RamSnapshot {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        var total = 0L
        var avail = 0L
        var freeable = 0L
        try {
            if (am != null) {
                val mi = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mi)
                total = mi.totalMem
                avail = mi.availMem
                freeable = mi.availMem
            }
        } catch (_: Exception) {
        }

        val byPkg = all.associateBy { it.pkg }
        val ownPkg = ctx.packageName
        val running = linkedSetOf<String>()

        // ۱) پردازش‌های واقعاً در حال اجرا (روی اندروید جدید فقط برنامه‌های خودمان را می‌دهد)
        try {
            am?.runningAppProcesses?.forEach { p ->
                if (p.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE) {
                    running.add(p.processName.substringBefore(':'))
                }
            }
        } catch (_: Exception) {
        }

        // ۲) برنامه‌هایی که در ۱۵ دقیقهٔ گذشته باز شده‌اند (تقریب نزدیک به «در حال اجرا» در MIUI)
        var usedStats = false
        try {
            val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            if (usm != null) {
                val now = System.currentTimeMillis()
                val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 24L * 3600_000L, now)
                if (stats != null) {
                    usedStats = true
                    for (s in stats) {
                        if (s.lastTimeUsed >= now - RECENT_WINDOW_MS) running.add(s.packageName)
                    }
                }
            }
        } catch (_: Exception) {
        }

        running.remove(ownPkg)
        // برنامه‌های خود سیستم مثل لانچر/تنظیمات همیشه در حال اجرا هستند و بستنشان بی‌فایده است
        val candidates = running.mapNotNull { byPkg[it] }
            .filter { it.enabled && it.pkg != ownPkg }
        val third = candidates.filter { !it.system }.sortedBy { it.label }
        val sys = candidates.filter { it.system }.sortedBy { it.label }

        val used = (total - avail).coerceAtLeast(0L)
        return RamSnapshot(
            total = total,
            avail = avail,
            used = used,
            freeable = freeable,
            thirdParty = third,
            systemApps = sys,
            lockedCount = 0,
            usedUsageStats = usedStats
        )
    }

    /**
     * بستن برنامه‌های انتخاب‌شده و پاک‌کردن کش خود برنامه.
     * freedRam تفاضل رم آزاد قبل و بعد است و فقط عدد واقعاً آزادشده برگردانده می‌شود.
     */
    fun boost(ctx: Context, packages: List<String>): BoostResult {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val before = availMem(am)
        var closed = 0
        val ownPkg = ctx.packageName
        for (pkg in packages.distinct()) {
            if (pkg == ownPkg) continue
            try {
                am?.killBackgroundProcesses(pkg)
                closed++
            } catch (_: Exception) {
            }
        }
        // کمی صبر تا سیستم فرصت آزادسازی حافظه را داشته باشد
        try {
            Thread.sleep(250)
        } catch (_: Exception) {
        }
        val after = availMem(am)
        val freedRam = if (before > 0L && after > before) after - before else 0L
        val freedCache = try {
            StorageCleaner.clearOwnCache(ctx)
        } catch (_: Exception) {
            0L
        }
        return BoostResult(closed = closed, freedRam = freedRam, freedCache = freedCache)
    }

    private fun availMem(am: ActivityManager?): Long {
        return try {
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            mi.availMem
        } catch (_: Exception) {
            0L
        }
    }

    /** برنامه‌های قابل‌بستن فعلی را بدون نیاز به اسکن کامل برمی‌گرداند (برای ابزارک) */
    fun runningPackages(ctx: Context): List<String> {
        val out = linkedSetOf<String>()
        try {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.runningAppProcesses?.forEach { p ->
                if (p.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE) {
                    out.add(p.processName.substringBefore(':'))
                }
            }
        } catch (_: Exception) {
        }
        try {
            val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            val now = System.currentTimeMillis()
            usm?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 24L * 3600_000L, now)?.forEach { s ->
                if (s.lastTimeUsed >= now - RECENT_WINDOW_MS) out.add(s.packageName)
            }
        } catch (_: Exception) {
        }
        out.remove(ctx.packageName)
        val pm = ctx.packageManager
        return out.filter { pkg ->
            try {
                val ai = pm.getApplicationInfo(pkg, 0)
                (ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 &&
                    pkg != "android" && pkg != "com.android.systemui"
            } catch (_: Exception) {
                false
            }
        }
    }
}
