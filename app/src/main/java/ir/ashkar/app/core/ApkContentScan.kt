package ir.ashkar.app.core

import java.io.InputStream
import java.util.zip.ZipFile

/**
 * بررسی سبک محتوای فایل APK: نام فایل‌های داخلی و جست‌وجوی محدود عبارت‌ها در
 * dex و فایل‌های متنی. برای جلوگیری از کندی، از هر dex فقط چند مگابایت اول خوانده می‌شود.
 */
object ApkContentScan {

    data class Result(val indicators: List<String>)

    private val RANSOM_EXTS = listOf(
        ".locked", ".enc", ".crypt", ".crypted", ".crypto", ".zepto", ".ryuk", ".locky", ".cerber"
    )

    private val TEXT_EXT = listOf(
        ".txt", ".json", ".xml", ".html", ".htm", ".js", ".properties", ".cfg", ".ini", ".md", ".csv"
    )

    private val RANSOM_KEYS = listOf(
        "your files have been encrypted",
        "your files are encrypted",
        "decrypt your files",
        "how_to_decrypt",
        "how to decrypt",
        "ransomware",
        "ransom note",
        "pay ransom",
        "monero",
        "bitcoin",
        "encrypted files",
        "all your files"
    )

    private const val MAX_DEX = 6
    private const val DEX_BYTES = 3L * 1024 * 1024
    private const val TEXT_BYTES = 200L * 1024
    private const val CHUNK = 256 * 1024

    fun scan(apkPath: String): Result {
        val indicators = mutableSetOf<String>()
        var dexCount = 0
        try {
            ZipFile(apkPath).use { zip ->
                val en = zip.entries()
                var seen = 0
                while (en.hasMoreElements() && seen < 3000) {
                    val e = en.nextElement()
                    seen++
                    val name = e.name.lowercase()
                    if (e.isDirectory) continue

                    if (RANSOM_EXTS.any { name.endsWith(it) } ||
                        name.contains("how_to_decrypt") ||
                        name.contains("ransom")
                    ) {
                        indicators.add("ENTRY:" + e.name.substringAfterLast('/'))
                    }

                    val isDex = (name.startsWith("classes") && name.endsWith(".dex"))
                    if (isDex && dexCount < MAX_DEX) {
                        dexCount++
                        try {
                            zip.getInputStream(e)?.use { ins ->
                                search(ins, DEX_BYTES, indicators)
                            }
                        } catch (_: Exception) {
                        }
                    } else if (!isDex && e.size in 1L..TEXT_BYTES && TEXT_EXT.any { name.endsWith(it) }) {
                        try {
                            zip.getInputStream(e)?.use { ins ->
                                search(ins, TEXT_BYTES, indicators)
                            }
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        val out = indicators.toMutableList()
        val hits = indicators.count { it.startsWith("KEY:") }
        if (hits >= 2) {
            val names = indicators.filter { it.startsWith("KEY:") }.map { it.removePrefix("KEY:") }
            out.add("RANSOM:" + names.joinToString("، "))
        }
        return Result(out)
    }

    /** خواندن حداکثر [limit] بایت جریان و جست‌وجوی کلیدواژه‌های باج‌افزار */
    private fun search(input: InputStream, limit: Long, out: MutableSet<String>) {
        var remaining = limit
        val buf = ByteArray(CHUNK)
        var carry = ByteArray(0)
        while (remaining > 0L) {
            val want = minOf(CHUNK.toLong(), remaining).toInt()
            val n = try {
                input.read(buf, 0, want)
            } catch (_: Exception) {
                -1
            }
            if (n <= 0) break
            remaining -= n
            val joined = ByteArray(carry.size + n)
            System.arraycopy(carry, 0, joined, 0, carry.size)
            System.arraycopy(buf, 0, joined, carry.size, n)
            val text = String(joined, Charsets.ISO_8859_1).lowercase()
            for (k in RANSOM_KEYS) {
                if (k in text) {
                    out.add("KEY:$k")
                    if (out.size > 40) return
                }
            }
            carry = if (joined.size >= 64) joined.copyOfRange(joined.size - 64, joined.size) else joined
        }
    }
}