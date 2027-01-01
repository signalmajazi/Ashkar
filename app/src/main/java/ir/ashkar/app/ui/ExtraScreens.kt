package ir.ashkar.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.ashkar.app.core.DnsLog
import ir.ashkar.app.core.Prefs
import ir.ashkar.app.core.SnapshotStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** صفحهٔ حریم خصوصی: شفاف‌سازی اینکه برنامه چه می‌کند، چه چیزی ذخیره می‌شود و چه چیزی بیرون نمی‌رود */
@Composable
fun PrivacyScreen(state: AppState) {
    val ctx = LocalContext.current
    val dnsCount = remember { DnsLog.load().size }
    val snapCount = remember { SnapshotStore.load().size }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
    ) {
        item {
            AshkarHeader(
                title = "حریم خصوصی",
                subtitle = "برنامه چه می‌کند و داده‌هایت کجا هستند",
                onBack = { state.sub = MoreSub.None }
            )
            Text(
                "این صفحه در دی ۱۴۰۵ به‌روز شده است",
                fontSize = 11.5.sp,
                color = NG.Muted,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
            )
        }

        item {
            NgCard(title = "آشکار چه کاری انجام می‌دهد", icon = Icons.Rounded.Security) {
                Text(
                    "آشکار یک ابزار مدیریت و امنیت گوشی است که همهٔ کارهایش را روی خود دستگاه انجام می‌دهد و برای کار کردن به اینترنت یا حساب کاربری نیاز ندارد. کارهای اصلی آن:",
                    fontSize = 12.5.sp, color = NG.Text
                )
                Spacer(Modifier.height(8.dp))
                LabelValue("بررسی امنیتی", "اسکن برنامه‌های نصب‌شده و فایل‌های APK برای پیدا کردن برنامه‌های مشکوک")
                LabelValue("مدیریت حافظه", "نمایش حجم فایل‌های موقت، فایل‌های قدیمی، بسته‌های APK و باقی‌مانده‌ها")
                LabelValue("افزایش سرعت", "آزادکردن رم با بستن برنامه‌های درحال اجرا در پس‌زمینه")
                LabelValue("کنترل اینترنت", "قطع اینترنت برنامه‌های انتخابی و مسدودکردن دامنه‌های تبلیغاتی و ردیاب با VPN محلی")
                LabelValue("کنترل برنامه‌ها", "مدیریت مجوزها، اعلان‌ها، تعلیق و حذف برنامه‌های نصب‌شده")
                LabelValue("گزارش مصرف", "نمایش مصرف باتری، اینترنت و فضای ذخیره‌سازی برنامه‌ها")
            }
        }

        item {
            NgCard(title = "داده‌هایت کجا ذخیره می‌شود", icon = Icons.Rounded.Storage) {
                Text(
                    "همهٔ اطلاعات در حافظهٔ خصوصی برنامه روی همین گوشی می‌ماند و هیچ بخشی از آن به سرور یا شخص دیگری فرستاده نمی‌شود. این اطلاعات فقط برای نمایش در خود آشکار استفاده می‌شود:",
                    fontSize = 12.sp, color = NG.Muted
                )
                Spacer(Modifier.height(8.dp))
                LabelValue("تنظیمات", "تم، زبان، قفل صفحه، رمز عبور به‌صورت هش‌شده")
                LabelValue("فهرست برنامه‌های مسدود", "فقط نام بستهٔ برنامه‌هایی که خودت اینترنتشان را قطع کرده‌ای")
                LabelValue("گزارش DNS", "$dnsCount مورد (فقط دامنه و زمان)")
                LabelValue("عکس‌های وضعیت مجوزها", "$snapCount مورد")
                LabelValue("تاریخچهٔ پاک‌سازی", "فقط حجم آزادشده و زمان")
                LabelValue("میزبان‌های مسدودشده", "فهرست دامنه‌های تبلیغاتی و ردیاب")
            }
        }

        item {
            NgCard(title = "چه چیزی ذخیره یا ارسال نمی‌شود", icon = Icons.Rounded.VisibilityOff) {
                Text(
                    "برنامه هیچ‌وقت محتوای شخصی تو را نمی‌خواند، ذخیره نمی‌کند و نمی‌فرستد:",
                    fontSize = 12.sp, color = NG.Muted
                )
                Spacer(Modifier.height(8.dp))
                LabelValue("عکس‌ها و ویدیوها", "خوانده نمی‌شوند")
                LabelValue("پیام‌ها و مخاطبان", "دسترسی ندارد")
                LabelValue("محتوای ترافیک شبکه", "خوانده نمی‌شود")
                LabelValue("موقعیت مکانی", "درخواست نمی‌شود")
                LabelValue("شناسهٔ دستگاه یا حساب", "جمع‌آوری نمی‌شود")
                LabelValue("ارسال گزارش به سرور", "هیچ‌وقت")
                LabelValue("تبلیغات و ردیاب", "ندارد")
            }
        }

        item {
            NgCard(title = "دسترسی‌هایی که می‌گیریم و چرا", icon = Icons.Rounded.Security) {
                Text(
                    "فهرست برنامه‌ها: برای بررسی بدافزار، کنترل مجوز و حذف برنامه.\n" +
                        "دسترسی به همهٔ فایل‌ها: فقط برای پیدا کردن و حذف فایل‌های APK و محاسبهٔ حجم حافظه.\n" +
                        "سرویس VPN محلی: فقط برای قطع اینترنت برنامه‌های انتخابی و مسدودکردن دامنه‌های ردیاب؛ ترافیک ذخیره یا ارسال نمی‌شود.\n" +
                        "آمار استفاده: فقط اگر خودت فعال کنی، برای نمایش مصرف باتری و اینترنت.\n" +
                        "مدیر دستگاه: فقط اگر خودت فعال کنی، برای تعلیق و مخفی‌سازی برنامه‌ها.",
                    fontSize = 11.5.sp, color = NG.Muted
                )
            }
        }

        item {
            NgCard(title = "کنترل کامل دست خودت", icon = Icons.Rounded.DeleteSweep) {
                Text(
                    "هر زمان بخواهی می‌توانی داده‌هایی که ذخیره شده را پاک کنی یا برنامه را حذف کنی. با حذف برنامه همهٔ این داده‌ها هم از گوشی پاک می‌شوند.",
                    fontSize = 12.sp, color = NG.Muted
                )
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = "پاک‌کردن گزارش DNS",
                    icon = Icons.Rounded.DeleteSweep,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DnsLog.clear()
                    state.refreshDns()
                    state.message = "گزارش DNS پاک شد"
                }
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = "حذف عکس‌های وضعیت",
                    icon = Icons.Rounded.Delete,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Prefs.snapshotsJson = "[]"
                    state.message = "عکس‌های وضعیت پاک شد"
                }
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = "تنظیمات مجوزهای برنامه در گوشی",
                    icon = Icons.Rounded.Settings,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    try {
                        ctx.startActivity(
                            Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + ctx.packageName)
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }
}

/** حذف سریع برنامه‌های نصب‌شده (فقط برنامه‌های کاربر، نه سیستمی) */
@Composable
fun UninstallScreen(state: AppState, scope: CoroutineScope) {
    val ctx = LocalContext.current
    var removed by remember { mutableStateOf(setOf<String>()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        // پس از برگشت از صفحهٔ حذف سیستم، فقط برنامه‌های واقعاً نصب‌مانده در فهرست می‌مانند
        val pm = ctx.packageManager
        removed = removed.filter { p ->
            try {
                pm.getPackageInfo(p, 0)
                true
            } catch (_: Exception) {
                false
            }
        }.toSet()
        state.scanAll(scope)
    }

    LaunchedEffect(state.scan == null) {
        if (state.scan == null && !state.scanning) state.scanAll(scope)
    }

    val apps = (state.scan?.apps ?: emptyList())
        .filter { !it.system && it.pkg !in removed && it.pkg != ctx.packageName }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
    ) {
        item {
            AshkarHeader(
                title = "حذف برنامه‌ها",
                subtitle = "برنامهٔ ناخواسته را بدون گشتن در تنظیمات حذف کن",
                onBack = { state.sub = MoreSub.None }
            ) {
                MiniButton(
                    text = if (state.scanning) "در حال خواندن…" else "تازه‌سازی",
                    icon = Icons.Rounded.Refresh,
                    tint = NG.Teal
                ) { state.scanAll(scope) }
            }
        }

        item {
            NgCard(title = "راهنما", icon = Icons.Rounded.Info) {
                Text(
                    "با زدن «حذف»، پنجرهٔ حذف خود سیستم باز می‌شود و حذف نهایی را خودت تأیید می‌کنی. برنامه‌های سیستمی برای امنیت گوشی در این فهرست نیستند.",
                    fontSize = 11.5.sp, color = NG.Muted
                )
            }
        }

        if (state.scan == null) {
            item { EmptyBox("در حال خواندن فهرست برنامه‌ها…") }
        } else if (apps.isEmpty()) {
            item { EmptyBox("برنامهٔ قابل حذفی پیدا نشد") }
        } else {
            item {
                Text(
                    "${apps.size} برنامهٔ قابل حذف",
                    fontSize = 11.5.sp, color = NG.Muted,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
            items(apps, key = { it.pkg }) { app ->
                NgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(app, 42)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NG.Text, maxLines = 1)
                            Text(app.pkg, fontSize = 10.sp, color = NG.Faint, maxLines = 1)
                        }
                        Spacer(Modifier.width(8.dp))
                        MiniButton("حذف", Icons.Rounded.Delete, NG.Danger) {
                            try {
                                removed = removed + app.pkg
                                launcher.launch(
                                    Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.pkg))
                                )
                            } catch (_: Exception) {
                                state.message = "پنجرهٔ حذف برای این برنامه باز نشد"
                            }
                        }
                    }
                }
            }
        }
    }
}

/** یک فایل نصبی APK پیدا‌شده روی حافظه */
private data class ApkFile(
    val name: String,
    val path: String,
    val size: Long,
    val uri: Uri?
)

/** خلاصهٔ نظر امنیتی محتوای فایل APK؛ null یعنی نشانهٔ مشکوکی نبود */
private fun verdictOf(indicators: List<String>): String? {
    val parts = ArrayList<String>()
    if (indicators.any { it.startsWith("RANSOM:") }) parts.add("نشانهٔ باج‌افزار")
    if (indicators.any { it.startsWith("BANKSUM:") }) parts.add("نشانهٔ بدافزار بانکی")
    if (indicators.any { it.startsWith("EVASION:") }) parts.add("کد پنهان‌کار یا نصب‌کنندهٔ درون‌برنامه")
    if (indicators.any { it.startsWith("ENTRY:") && it.endsWith(".apk") }) parts.add("بستهٔ APK جاسازی‌شده")
    return if (parts.isEmpty()) null else parts.joinToString("، ")
}

private fun scanApkFiles(): List<ApkFile> {
    val out = ArrayList<ApkFile>()
    val seen = HashSet<String>()
    fun add(f: File) {
        val p = try { f.absolutePath } catch (_: Exception) { return }
        if (!seen.add(p)) return
        out.add(
            ApkFile(
                name = f.name,
                path = p,
                size = try { f.length() } catch (_: Exception) { 0L },
                uri = null
            )
        )
    }
    // پیمایش حافظهٔ مشترک با محدودیت عمق و تعداد تا اسکن سریع بماند
    val roots = listOf(
        Environment.getExternalStorageDirectory(),
        File("/storage/emulated/0/Download"),
        File("/storage/emulated/0/Android/data"),
        File("/storage/emulated/0/Telegram"),
        File("/storage/emulated/0/WhatsApp")
    )
    val queue = ArrayDeque<Pair<File, Int>>()
    roots.forEach { r -> try { if (r.exists()) queue.add(r to 0) } catch (_: Exception) {} }
    var visited = 0
    while (queue.isNotEmpty() && visited < 6000 && out.size < 400) {
        val (dir, depth) = queue.removeFirst()
        visited++
        val kids = try { dir.listFiles() } catch (_: Exception) { null } ?: continue
        for (k in kids) {
            try {
                if (k.isDirectory) {
                    val n = k.name
                    if (depth < 6 && n != ".thumbnails" && n != "cache" && n != "obb") {
                        queue.add(k to depth + 1)
                    }
                } else if (k.name.endsWith(".apk", ignoreCase = true)) {
                    add(k)
                }
            } catch (_: Exception) {
            }
        }
    }
    return out.sortedByDescending { it.size }
}

/** شناسایی و حذف فایل‌های APK روی حافظهٔ گوشی */
@Composable
fun ApkFilesScreen(state: AppState, scope: CoroutineScope) {
    val ctx = LocalContext.current
    val hasAll = Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager()
    var files by remember { mutableStateOf<List<ApkFile>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var checking by remember { mutableStateOf(false) }
    var verdicts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val uiScope = rememberCoroutineScope()

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { tick++ }

    LaunchedEffect(tick) {
        loading = true
        files = withContext(Dispatchers.IO) {
            try {
                if (hasAll) scanApkFiles() else scanApkFilesViaMedia(ctx)
            } catch (_: Exception) {
                emptyList()
            }
        }
        loading = false
    }

    fun deleteItems(items: List<ApkFile>) {
        if (items.isEmpty()) return
        if (hasAll) {
            var ok = 0
            items.forEach { it ->
                try {
                    if (File(it.path).delete()) ok++
                } catch (_: Exception) {
                }
            }
            state.message = if (ok > 0) "$ok فایل APK حذف شد" else "حذف فایل ناموفق بود"
            tick++
        } else {
            val uris = items.mapNotNull { it.uri }
            if (uris.isEmpty() || Build.VERSION.SDK_INT < 30) {
                state.message = "برای حذف، دسترسی به همهٔ فایل‌ها لازم است"
                return
            }
            try {
                val sender = MediaStore.createDeleteRequest(ctx.contentResolver, uris).intentSender
                deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
            } catch (_: Exception) {
                state.message = "پنجرهٔ حذف باز نشد"
            }
        }
    }

    fun checkApks() {
        if (checking || files.isEmpty()) return
        checking = true
        uiScope.launch {
            val found = withContext(Dispatchers.IO) {
                val m = HashMap<String, String>()
                files.take(120).forEach { f ->
                    if (f.path.isNotEmpty()) {
                        try {
                            verdictOf(ir.ashkar.app.core.ApkContentScan.scan(f.path).indicators)
                                ?.let { m[f.path] = it }
                        } catch (_: Exception) {
                        }
                    }
                }
                m
            }
            verdicts = found
            checking = false
            state.message = if (found.isEmpty()) "در فایل‌های بررسی‌شده نشانهٔ مشکوکی نبود"
            else "${found.size} فایل مشکوک پیدا شد"
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
    ) {
        item {
            AshkarHeader(
                title = "فایل‌های APK",
                subtitle = "فایل‌های نصبی را پیدا و در صورت نیاز حذف کن",
                onBack = { state.sub = MoreSub.None }
            ) {
                MiniButton("تازه‌سازی", Icons.Rounded.Refresh, NG.Teal) { tick++ }
            }
        }

        if (!hasAll) {
            item {
                NgCard(title = "دسترسی به فایل‌ها", icon = Icons.Rounded.Folder) {
                    Text(
                        "برای دیدن همهٔ فایل‌های APK روی حافظه، به آشکار اجازهٔ «همهٔ فایل‌ها» بده. بدون این اجازه فقط فایل‌های قابل‌نمایش به سیستم دیده می‌شوند.",
                        fontSize = 11.5.sp, color = NG.Muted
                    )
                    Spacer(Modifier.height(8.dp))
                    GhostButton(
                        text = "باز کردن تنظیمات دسترسی فایل‌ها",
                        icon = Icons.Rounded.Settings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        try {
                            ctx.startActivity(
                                Intent(
                                    android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:" + ctx.packageName)
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Exception) {
                            try {
                                ctx.startActivity(
                                    Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            }
        }

        item {
            NgCard(title = "خلاصه", icon = Icons.Rounded.Android) {
                val total = files.sumOf { it.size }
                LabelValue("تعداد فایل APK", if (loading) "در حال جست‌وجو…" else "${files.size} فایل")
                LabelValue("حجم کل", if (loading) "—" else bytesText(total))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(
                        text = "جست‌وجوی دوباره",
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.weight(1f)
                    ) { tick++ }
                    if (files.isNotEmpty()) {
                        GhostButton(
                            text = "حذف همه",
                            icon = Icons.Rounded.Delete,
                            danger = true,
                            modifier = Modifier.weight(1f)
                        ) { deleteItems(files) }
                    }
                }
                if (files.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    GhostButton(
                        text = if (checking) "در حال بررسی محتوا…" else "بررسی امنیتی محتوای فایل‌ها",
                        icon = Icons.Rounded.Security,
                        enabled = !checking,
                        modifier = Modifier.fillMaxWidth()
                    ) { checkApks() }
                    if (!checking && verdicts.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        StatusChip("${verdicts.size} فایل مشکوک", NG.Danger)
                    }
                }
            }
        }

        if (loading) {
            item { EmptyBox("در حال جست‌وجوی فایل‌های APK…") }
        } else if (files.isEmpty()) {
            item { EmptyBox("فایل APK روی حافظه پیدا نشد") }
        } else {
            items(files) { f ->
                NgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(f.name, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text, maxLines = 1)
                            Text(f.path, fontSize = 10.sp, color = NG.Faint, maxLines = 2)
                            Spacer(Modifier.height(2.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusChip(bytesText(f.size), NG.Teal, compact = true)
                                val v = verdicts[f.path]
                                if (v != null) {
                                    StatusChip("مشکوک", NG.Danger, compact = true)
                                }
                            }
                            val v = verdicts[f.path]
                            if (v != null) {
                                Spacer(Modifier.height(3.dp))
                                Text(v, fontSize = 10.5.sp, color = NG.Danger, maxLines = 2)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        MiniButton("حذف", Icons.Rounded.Delete, NG.Danger) { deleteItems(listOf(f)) }
                    }
                }
            }
        }
    }
}

/** جست‌وجوی APK از طریق MediaStore برای وقتی که دسترسی همهٔ فایل‌ها داده نشده */
private fun scanApkFilesViaMedia(ctx: android.content.Context): List<ApkFile> {
    val out = ArrayList<ApkFile>()
    val uri = MediaStore.Files.getContentUri("external")
    val cols = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.Files.FileColumns.DISPLAY_NAME,
        MediaStore.Files.FileColumns.SIZE,
        MediaStore.Files.FileColumns.DATA
    )
    try {
        ctx.contentResolver.query(
            uri, cols,
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?",
            arrayOf("%.apk"), null
        )?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val iName = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
            val iSize = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
            val iData = c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
            while (c.moveToNext() && out.size < 400) {
                val id = c.getLong(iId)
                val name = c.getString(iName) ?: "file.apk"
                val size = c.getLong(iSize)
                val path = if (iData >= 0) (c.getString(iData) ?: "") else ""
                out.add(
                    ApkFile(
                        name = name,
                        path = path,
                        size = size,
                        uri = android.content.ContentUris.withAppendedId(uri, id)
                    )
                )
            }
        }
    } catch (_: Exception) {
    }
    return out.sortedByDescending { it.size }
}
