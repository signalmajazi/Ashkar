package ir.ashkar.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import ir.ashkar.app.BuildConfig
import ir.ashkar.app.core.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val REPO = "signalmajazi/Ashkar"
private const val RELEASES_API = "https://api.github.com/repos/$REPO/releases/latest"
private const val FALLBACK_URL = "https://github.com/$REPO/releases/latest/download/app-release.apk"

data class UpdateInfo(val tag: String, val url: String, val notes: String)

/** بررسی آخرین نسخه در GitHub Releases */
private fun fetchLatest(): UpdateInfo? {
    var conn: HttpURLConnection? = null
    try {
        conn = (URL(RELEASES_API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Ashkar/${BuildConfig.VERSION_NAME}")
        }
        if (conn.responseCode !in 200..299) return null
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val obj = JSONObject(body)
        val tag = obj.optString("tag_name", "").trim()
        val notes = obj.optString("body", "").trim()
        var url = ""
        val assets = obj.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val name = a.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    url = a.optString("browser_download_url", "")
                    if (url.isNotEmpty()) break
                }
            }
        }
        if (url.isEmpty()) url = FALLBACK_URL
        return UpdateInfo(tag, url, notes)
    } catch (_: Exception) {
        return null
    } finally {
        try { conn?.disconnect() } catch (_: Exception) {}
    }
}

private fun isNewer(tag: String): Boolean {
    val t = tag.trim().removePrefix("v").removePrefix("V")
    val cur = BuildConfig.VERSION_NAME
    if (t.isEmpty() || t == cur) return false
    // مقایسهٔ عددی بخش‌های نسخه
    val a = t.split('.').mapNotNull { it.toIntOrNull() }
    val b = cur.split('.').mapNotNull { it.toIntOrNull() }
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

/** دانلود APK به کش و نصب روی نسخهٔ قبلی با همان کلید امضا */
private fun download(ctx: Context, url: String, onProgress: (Int) -> Unit): File? {
    var conn: HttpURLConnection? = null
    try {
        conn = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15000
            readTimeout = 30000
            setRequestProperty("User-Agent", "Ashkar")
        }
        // دنبال‌کردن تغییر مسیرهای GitHub
        var hops = 0
        while (conn.responseCode in 300..399 && hops < 5) {
            val loc = conn.getHeaderField("Location") ?: break
            conn.disconnect()
            conn = (URL(loc).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("User-Agent", "Ashkar")
            }
            hops++
        }
        if (conn.responseCode !in 200..299) return null
        val total = conn.contentLengthLong
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, "ashkar-update.apk")
        conn.inputStream.use { input ->
            out.outputStream().use { os ->
                val buf = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    os.write(buf, 0, n)
                    done += n
                    if (total > 0) onProgress(((done * 100) / total).toInt().coerceIn(0, 100))
                }
            }
        }
        return out
    } catch (_: Exception) {
        return null
    } finally {
        try { conn?.disconnect() } catch (_: Exception) {}
    }
}

private fun installApk(ctx: Context, file: File) {
    val uri: Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
    val i = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    ctx.startActivity(i)
}

@Composable
fun UpdateScreen(state: AppState, scope: CoroutineScope) {
    val ctx = LocalContext.current
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0) }
    var latest by remember { mutableStateOf<UpdateInfo?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var upToDate by remember { mutableStateOf(false) }
    var doneFile by remember { mutableStateOf<File?>(null) }
    var canInstall by remember { mutableStateOf(true) }

    fun check() {
        if (checking) return
        checking = true
        error = null
        upToDate = false
        scope.launch {
            val info = withContext(Dispatchers.IO) { fetchLatest() }
            checking = false
            if (info == null) {
                error = "دسترسی به سرور به‌روزرسانی برقرار نشد. اینترنت را بررسی کنید."
                return@launch
            }
            if (isNewer(info.tag)) {
                latest = info
                Prefs.lastSeenUpdate = 0
            } else {
                latest = null
                upToDate = true
            }
        }
    }

    fun downloadAndInstall(info: UpdateInfo) {
        if (downloading) return
        downloading = true
        progress = 0
        error = null
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                download(ctx, info.url) { p -> progress = p }
            }
            downloading = false
            if (file == null || !file.exists() || file.length() < 100_000L) {
                error = "دانلود نسخهٔ جدید کامل نشد. دوباره تلاش کنید."
                return@launch
            }
            doneFile = file
            try {
                canInstall = ctx.packageManager.canRequestPackageInstalls()
            } catch (_: Exception) {
                canInstall = true
            }
            if (canInstall) {
                try {
                    installApk(ctx, file)
                } catch (_: Exception) {
                    error = "نصب‌کننده باز نشد. مجوز «نصب برنامه از منابع ناشناس» را فعال کنید."
                }
            } else {
                error = "برای نصب به‌روزرسانی، مجوز «نصب برنامه از منابع ناشناس» را برای آشکار فعال کنید."
                openPermSettings(ctx, "install")
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "به‌روزرسانی برنامه",
                subtitle = "نسخهٔ جدید را بگیر و روی نسخهٔ قبلی نصب کن",
                onBack = { state.sub = MoreSub.None }
            ) {
                MiniButton("بررسی", Icons.Rounded.Refresh, NG.Teal) { check() }
            }
        }

        item {
            NgCard(title = "نسخهٔ فعلی", icon = Icons.Rounded.Info, big = true) {
                Row {
                    Text(
                        "v${BuildConfig.VERSION_NAME}",
                        style = Mono.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                        color = NG.Text
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "همهٔ نسخه‌ها با یک کلید امضا می‌شوند؛ نسخهٔ جدید بدون حذف برنامه و بدون از دست رفتن داده‌ها روی نسخهٔ قبل نصب می‌شود.",
                    fontSize = 11.5.sp, color = NG.Muted
                )
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    text = when {
                        checking -> "در حال بررسی…"
                        downloading -> "در حال دانلود… ${progress}٪"
                        latest != null -> "به‌روزرسانی و نصب نسخهٔ ${latest?.tag}"
                        else -> "بررسی و به‌روزرسانی"
                    },
                    icon = Icons.Rounded.SystemUpdate,
                    enabled = !checking && !downloading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (latest != null) downloadAndInstall(latest!!) else check()
                }
                if (downloading) {
                    Spacer(Modifier.height(10.dp))
                    NgProgress(progress)
                }
            }
        }

        when {
            upToDate -> item {
                NgCard(title = "وضعیت", icon = Icons.Rounded.CheckCircle) {
                    StatusChip("برنامه به‌روز است", NG.Ok, Icons.Rounded.CheckCircle)
                }
            }
            latest != null -> item {
                NgCard(title = "نسخهٔ جدید ${latest?.tag}", icon = Icons.Rounded.NewReleases) {
                    Text(
                        if (latest?.notes.isNullOrBlank()) "نسخهٔ جدید با بهبود سرعت و امکانات تازه آماده است."
                        else latest!!.notes,
                        fontSize = 11.5.sp, color = NG.Muted, maxLines = 12,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    if (doneFile != null) {
                        GhostButton(
                            text = "نصب دوبارهٔ فایل دانلودشده",
                            icon = Icons.Rounded.InstallMobile,
                            modifier = Modifier.fillMaxWidth()
                        ) { installApk(ctx, doneFile!!) }
                    }
                }
            }
            error != null -> item {
                NgCard(title = "پیام", icon = Icons.Rounded.ErrorOutline) {
                    Text(error!!, fontSize = 12.sp, color = NG.Amber)
                    Spacer(Modifier.height(8.dp))
                    GhostButton(
                        text = "بازکردن راهنمای مجوز نصب",
                        icon = Icons.Rounded.OpenInNew,
                        modifier = Modifier.fillMaxWidth()
                    ) { openPermSettings(ctx, "install") }
                }
            }
            else -> item {
                NgCard(title = "به‌روزرسانی چیست؟", icon = Icons.Rounded.SystemUpdate) {
                    Text(
                        "با یک لمس، آشکار آخرین نسخه را از صفحهٔ رسمی پروژه بررسی می‌کند؛ اگر نسخهٔ تازه‌تری بود دانلود و مستقیم نصب می‌شود. نیازی به حذف برنامهٔ فعلی نیست.",
                        fontSize = 11.5.sp, color = NG.Muted
                    )
                }
            }
        }
    }
}