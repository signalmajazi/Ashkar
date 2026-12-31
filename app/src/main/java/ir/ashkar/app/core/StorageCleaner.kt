package ir.ashkar.app.core

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import java.io.File

/** خلاصهٔ حافظهٔ دستگاه */
data class StorageInfo(
    val total: Long,
    val free: Long,
    val used: Long
) {
    val usedPercent: Int get() = if (total <= 0) 0 else ((used * 100) / total).toInt()
}

/** مصرف حافظهٔ یک برنامه */
data class AppStorage(
    val pkg: String,
    val label: String,
    val codeBytes: Long,
    val dataBytes: Long,
    val cacheBytes: Long
) {
    val total: Long get() = codeBytes + dataBytes + cacheBytes
}

/** تحلیل حافظه و امکان پاک‌سازی — بدون روت فقط کش خود آشکار پاک می‌شود */
object StorageCleaner {

    fun overview(): StorageInfo {
        return try {
            val path = Environment.getDataDirectory()
            val stat = StatFs(path.path)
            val total = stat.blockCountLong * stat.blockSizeLong
            val free = stat.availableBlocksLong * stat.blockSizeLong
            StorageInfo(total, free, total - free)
        } catch (_: Exception) {
            StorageInfo(0, 0, 0)
        }
    }

    /** مصرف حافظهٔ برنامه‌ها؛ نیازمند دسترسی «آمار استفاده» است */
    fun perApp(ctx: Context, apps: List<AppEntry>): List<AppStorage> {
        val out = mutableListOf<AppStorage>()
        if (Build.VERSION.SDK_INT < 26) return out
        val sm = ctx.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager ?: return out
        val volume = try {
            (ctx.getSystemService(Context.STORAGE_SERVICE) as StorageManager).getStorageVolume(
                Environment.getDataDirectory()
            )?.uuid ?: StorageManager.UUID_DEFAULT
        } catch (_: Exception) {
            StorageManager.UUID_DEFAULT
        }
        val seenUid = mutableSetOf<Int>()
        for (app in apps) {
            if (app.pkg == ctx.packageName) continue
            if (app.uid in seenUid) continue
            seenUid.add(app.uid)
            try {
                val stats = sm.queryStatsForUid(volume, app.uid)
                val s = AppStorage(
                    pkg = app.pkg,
                    label = app.label,
                    codeBytes = if (Build.VERSION.SDK_INT >= 34) stats.appBytes else stats.codeBytes,
                    dataBytes = stats.dataBytes,
                    cacheBytes = stats.cacheBytes
                )
                if (s.total > 0) out.add(s)
            } catch (_: Exception) {
            }
        }
        return out.sortedByDescending { it.total }
    }

    /** پاک کردن کش خود برنامه (بدون نیاز به دسترسی ویژه) */
    fun clearOwnCache(ctx: Context): Long {
        var freed = 0L
        for (dir in listOf(ctx.cacheDir, ctx.codeCacheDir)) {
            try {
                dir?.let { d ->
                    val size = dirSize(d)
                    d.listFiles()?.forEach { it.deleteRecursively() }
                    freed += size
                }
            } catch (_: Exception) {
            }
        }
        return freed
    }

    private fun dirSize(f: File): Long {
        return try {
            if (f.isFile) f.length()
            else (f.listFiles()?.sumOf { dirSize(it) } ?: 0L)
        } catch (_: Exception) {
            0L
        }
    }
}
