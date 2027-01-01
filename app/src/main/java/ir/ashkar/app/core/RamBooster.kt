package ir.ashkar.app.core

import android.app.ActivityManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo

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
    val freedCache: Long,
    val privileged: Boolean = false,
    val forceStopped: Int = 0
) {
    val totalFreed: Long get() = freedRam + freedCache
}

/**
 * افزایش سرعت رم.
 * - اگر Shizuku فعال و مجاز باشد: بستن کامل برنامه‌ها با am force-stop (همان کار
 *   «امنیت شیائومی» که مجوز سیستمی FORCE_STOP_PACKAGES دارد) و در نتیجه آزادشدن واقعی رم.
 * - بدون Shizuku: فقط درخواست بستن پس‌زمینه با killBackgroundProcesses که اندروید
 *   به برنامه‌های عادی اجازهٔ قوی‌تری نمی‌دهد؛ برنامه‌ها ممکن است خودشان دوباره باز شوند.
 * freedRam همیشه تفاضل واقعی رم آزاد قبل و بعد از عملیات است.
 */
object RamBooster {

    /** پنجرهٔ زمانی «همین حالا در پس‌زمینه بوده» */
    private const val RECENT_WINDOW_MS = 30L * 60L * 1000L

    /** برنامه‌های حیاتی که هرگز نباید بسته شوند */
    private val PROTECTED = setOf(
        "android",
        "com.android.systemui",
        "com.android.phone",
        "com.android.bluetooth",
        "com.android.networkstack",
        "com.android.networkstack.process",
        "com.android.settings"
    )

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
        val usedStats = collectRunning(ctx, am, running)

        running.remove(ownPkg)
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
     * برنامه‌های پس‌زمینه را از سه منبع جمع می‌کند:
     * ۱) پردازش‌های واقعاً در حال اجرای سیستم (روی اندروید جدید فقط برنامه‌های خودمان)
     * ۲) رویدادهای اخیر باز/بسته شدن برنامه‌ها (آخرین وضعیت هر برنامه در ۶ ساعت گذشته)
     * ۳) آمار استفادهٔ ۱۵ دقیقهٔ اخیر (اگر دسترسی «آمار استفاده» فعال باشد)
     * خروجی: آیا آمار استفاده در دسترس بود؟
     */
    private fun collectRunning(ctx: Context, am: ActivityManager?, out: MutableSet<String>): Boolean {
        try {
            am?.runningAppProcesses?.forEach { p ->
                if (p.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE) {
                    out.add(p.processName.substringBefore(':'))
                }
            }
        } catch (_: Exception) {
        }

        var usedStats = false
        try {
            val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            if (usm != null) {
                val now = System.currentTimeMillis()
                try {
                    val events = usm.queryEvents(now - 6L * 3600_000L, now)
                    if (events != null) {
                        usedStats = true
                        val lastFg = HashMap<String, Long>()
                        val lastBg = HashMap<String, Long>()
                        val e = UsageEvents.Event()
                        while (events.hasNextEvent()) {
                            events.getNextEvent(e)
                            val pkg = e.packageName ?: continue
                            val ts = e.timeStamp
                            when (e.eventType) {
                                UsageEvents.Event.ACTIVITY_RESUMED -> lastFg[pkg] = ts
                                UsageEvents.Event.ACTIVITY_PAUSED,
                                UsageEvents.Event.ACTIVITY_STOPPED ->
                                    lastBg[pkg] = maxOf(lastBg[pkg] ?: 0L, ts)
                            }
                        }
                        val cutoff = now - RECENT_WINDOW_MS
                        for ((pkg, bg) in lastBg) {
                            if (bg >= cutoff && (lastFg[pkg] ?: 0L) <= bg) out.add(pkg)
                        }
                    }
                } catch (_: Exception) {
                }
                try {
                    val stats = usm.queryUsageStats(
                        UsageStatsManager.INTERVAL_DAILY, now - 24L * 3600_000L, now
                    )
                    if (stats != null) {
                        usedStats = true
                        for (s in stats) {
                            if (s.lastTimeUsed >= now - 15L * 60L * 1000L) out.add(s.packageName)
                        }
                    }
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
        return usedStats
    }

    /**
     * بستن برنامه‌های انتخاب‌شده. با Shizuku بستن کامل (force-stop) انجام می‌شود،
     * در غیر این صورت فقط درخواست بستن پس‌زمینه فرستاده می‌شود.
     */
    fun boost(ctx: Context, packages: List<String>): BoostResult {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val before = availMem(am)
        val targets = stopTargets(ctx, packages)
        val privileged = targets.isNotEmpty() &&
            PrivilegedStop.state(ctx) == PrivilegedStop.State.READY
        var forceStopped = 0
        var requested = 0
        if (privileged) {
            forceStopped = PrivilegedStop.forceStop(ctx, targets)
            for (pkg in targets) {
                try {
                    am?.killBackgroundProcesses(pkg)
                } catch (_: Exception) {
                }
            }
        } else {
            for (pkg in targets) {
                try {
                    am?.killBackgroundProcesses(pkg)
                    requested++
                } catch (_: Exception) {
                }
            }
        }
        // کمی صبر تا سیستم فرصت آزادسازی حافظه را داشته باشد
        try {
            Thread.sleep(if (privileged) 450 else 250)
        } catch (_: Exception) {
        }
        val after = availMem(am)
        val freedRam = if (before > 0L && after > before) after - before else 0L
        val freedCache = try {
            StorageCleaner.clearOwnCache(ctx)
        } catch (_: Exception) {
            0L
        }
        return BoostResult(
            closed = if (privileged) forceStopped else requested,
            freedRam = freedRam,
            freedCache = freedCache,
            privileged = privileged,
            forceStopped = forceStopped
        )
    }

    /** فهرست نهایی برنامه‌هایی که امن است بسته شوند */
    private fun stopTargets(ctx: Context, packages: List<String>): List<String> {
        val ownPkg = ctx.packageName
        val home = homePackages(ctx)
        return packages.distinct().filter { pkg ->
            if (pkg.isBlank() || pkg == ownPkg || pkg in PROTECTED || pkg in home) {
                return@filter false
            }
            if (pkg.startsWith("com.android.providers.")) return@filter false
            try {
                val ai = ctx.packageManager.getApplicationInfo(pkg, 0)
                (ai.flags and ApplicationInfo.FLAG_STOPPED) == 0 &&
                    (ai.flags and ApplicationInfo.FLAG_PERSISTENT) == 0
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun homePackages(ctx: Context): Set<String> {
        return try {
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            ctx.packageManager.queryIntentActivities(i, 0)
                .map { it.activityInfo.packageName }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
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

    /** برنامه‌های سوم‌شخص قابل‌بستن فعلی، بدون نیاز به اسکن کامل (برای ابزارک) */
    fun runningPackages(ctx: Context): List<String> {
        val out = linkedSetOf<String>()
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        collectRunning(ctx, am, out)
        out.remove(ctx.packageName)
        return stopTargets(ctx, out.toList()).filter { pkg ->
            try {
                val ai = ctx.packageManager.getApplicationInfo(pkg, 0)
                (ai.flags and ApplicationInfo.FLAG_SYSTEM) == 0
            } catch (_: Exception) {
                false
            }
        }
    }
}
