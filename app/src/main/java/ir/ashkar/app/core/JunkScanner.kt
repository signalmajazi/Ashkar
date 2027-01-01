package ir.ashkar.app.core

import android.content.Context
import android.os.Environment
import java.io.File

/** یک گروه از فایل‌های قابل پاک‌سازی */
data class JunkGroup(
    val key: String,
    val title: String,
    val note: String,
    val bytes: Long,
    val count: Int
)

/** پیدا کردن و پاک کردن فایل‌های زائد — بدون روت، فقط فایل‌های بی‌خطر */
object JunkScanner {

    private val OLD_EXT = setOf(
        "tmp", "temp", "log", "bak", "old", "part", "crdownload", "download", "dump"
    )

    private const val OLD_AGE_MS = 14L * 24 * 60 * 60 * 1000

    fun scan(ctx: Context): List<JunkGroup> {
        val cache = ownCacheSize(ctx)
        val roots = externalRoots()
        val apks = mutableListOf<File>()
        val olds = mutableListOf<File>()
        val now = System.currentTimeMillis()
        for (root in roots) {
            if (!root.exists() || !root.canRead()) continue
            walk(root) { f ->
                if (!f.isFile) return@walk
                val name = f.name.lowercase()
                when {
                    name.endsWith(".apk") -> apks.add(f)
                    isOldJunk(name, f, now) -> olds.add(f)
                }
            }
        }
        val remnants = emptyDirs(roots)
        return listOf(
            JunkGroup("cache", "فایل‌های حافظه پنهان", "کش خود آشکار", cache, 0),
            JunkGroup("old", "فایل‌های قدیمی", "فایل‌های موقت و پشتیبان قدیمی", olds.sumOf { it.length() }, olds.size),
            JunkGroup("apk", "بسته‌ها", "فایل‌های نصب APK", apks.sumOf { it.length() }, apks.size),
            JunkGroup("remnant", "باقی‌مانده‌ها", "پوشه‌های خالی", 0L, remnants.size)
        )
    }

    /** حذف گروه‌های انتخاب‌شده و برگرداندن حجم آزادشده */
    fun clean(ctx: Context, keys: Set<String>): Long {
        var freed = 0L
        if ("cache" in keys) freed += StorageCleaner.clearOwnCache(ctx)
        val roots = externalRoots()
        val now = System.currentTimeMillis()
        if ("apk" in keys) {
            for (root in roots) {
                if (!root.exists() || !root.canRead()) continue
                walk(root) { f ->
                    if (f.isFile && f.name.lowercase().endsWith(".apk")) {
                        val len = f.length()
                        if (f.delete()) freed += len
                    }
                }
            }
        }
        if ("old" in keys) {
            for (root in roots) {
                if (!root.exists() || !root.canRead()) continue
                walk(root) { f ->
                    if (f.isFile && isOldJunkInternal(f, now)) {
                        val len = f.length()
                        if (f.delete()) freed += len
                    }
                }
            }
        }
        if ("remnant" in keys) {
            for (root in roots) {
                if (!root.exists() || !root.canRead()) continue
                deleteEmptyDirs(root)
            }
        }
        return freed
    }

    private fun isOldJunkInternal(f: File, now: Long): Boolean {
        val n = f.name.lowercase()
        if (n.endsWith(".apk")) return false
        val ext = n.substringAfterLast('.', "")
        if (ext !in OLD_EXT) return false
        return now - f.lastModified() > OLD_AGE_MS
    }

    private fun isOldJunk(name: String, f: File, now: Long): Boolean {
        val ext = name.substringAfterLast('.', "")
        if (ext !in OLD_EXT) return false
        return now - f.lastModified() > OLD_AGE_MS
    }

    private fun ownCacheSize(ctx: Context): Long {
        var sum = 0L
        for (d in listOf(ctx.cacheDir, ctx.codeCacheDir, ctx.externalCacheDir)) {
            try {
                d?.let { sum += dirSize(it) }
            } catch (_: Exception) {
            }
        }
        return sum
    }

    private fun dirSize(f: File): Long {
        return try {
            if (f.isFile) f.length() else (f.listFiles()?.sumOf { dirSize(it) } ?: 0L)
        } catch (_: Exception) {
            0L
        }
    }

    private fun externalRoots(): List<File> {
        val out = mutableListOf<File>()
        try {
            val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (dl != null) out.add(dl)
            val docs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            if (docs != null) out.add(docs)
        } catch (_: Exception) {
        }
        return out.distinct()
    }

    private fun walk(dir: File, onFile: (File) -> Unit, depth: Int = 0) {
        if (depth > 8) return
        try {
            val kids = dir.listFiles() ?: return
            for (k in kids) {
                if (k.isDirectory) walk(k, onFile, depth + 1) else onFile(k)
            }
        } catch (_: Exception) {
        }
    }

    private fun emptyDirs(roots: List<File>): List<File> {
        val out = mutableListOf<File>()
        fun rec(d: File, depth: Int): Boolean {
            if (depth > 8) return false
            val kids = try {
                d.listFiles()
            } catch (_: Exception) {
                null
            } ?: return false
            var hasFile = false
            for (k in kids) {
                if (k.isDirectory) {
                    if (!rec(k, depth + 1)) hasFile = true
                } else {
                    hasFile = true
                }
            }
            if (!hasFile && d != roots.find { it == d }) out.add(d)
            return !hasFile
        }
        for (r in roots) {
            if (r.exists() && r.canRead()) rec(r, 0)
        }
        return out
    }

    private fun deleteEmptyDirs(root: File) {
        val dirs = emptyDirs(listOf(root))
        for (d in dirs.sortedByDescending { it.path.length }) {
            try {
                d.delete()
            } catch (_: Exception) {
            }
        }
    }
}
