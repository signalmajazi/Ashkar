package ir.ashkar.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.Environment
import ir.ashkar.app.core.JunkGroup
import ir.ashkar.app.core.JunkScanner
import ir.ashkar.app.core.SpecialAccess
import ir.ashkar.app.core.StorageCleaner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CleanerScreen(state: AppState, scope: CoroutineScope) {
    val ctx = LocalContext.current
    val info = state.storageInfo
    var busy by remember { mutableStateOf(false) }
    var listMode by remember { mutableStateOf("cache") }
    var groups by remember { mutableStateOf<List<JunkGroup>>(emptyList()) }
    var selected by remember { mutableStateOf(setOf("cache", "old", "apk", "remnant")) }
    var scanned by remember { mutableStateOf(false) }
    var freedNow by remember { mutableLongStateOf(-1L) }
    var hasAllFiles by remember { mutableStateOf(true) }

    fun rescan() {
        scope.launch {
            val g = withContext(Dispatchers.IO) { JunkScanner.scan(ctx) }
            groups = g
            scanned = true
            selected = selected.filter { k -> g.any { it.key == k } }.toSet()
        }
    }

    LaunchedEffect(Unit) {
        try {
            hasAllFiles = android.os.Build.VERSION.SDK_INT < 30 ||
                Environment.isExternalStorageManager()
        } catch (_: Exception) {
            hasAllFiles = true
        }
        if (state.storage.isEmpty()) state.loadStorage(scope)
        rescan()
    }

    val cacheTotal = remember(state.storage) { state.storage.sumOf { it.cacheBytes } }
    val dataTotal = remember(state.storage) { state.storage.sumOf { it.dataBytes } }
    val codeTotal = remember(state.storage) { state.storage.sumOf { it.codeBytes } }
    val selectedBytes = remember(groups, selected) { groups.filter { it.key in selected }.sumOf { it.bytes } }
    val totalJunk = remember(groups) { groups.sumOf { it.bytes } }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "پاک‌ساز حافظه",
                subtitle = "پیدا کردن و پاک‌کردن فایل‌های زائد",
                onBack = { state.sub = MoreSub.None }
            ) {
                MiniButton("تازه‌سازی", Icons.Rounded.Refresh, NG.Teal) {
                    state.loadStorage(scope)
                    rescan()
                }
            }
        }

        item {
            NgCard(big = true) {
                Box(
                    Modifier.fillMaxWidth().height(210.dp),
                    contentAlignment = Alignment.Center
                ) {
                    JunkRing(
                        groups = groups,
                        selected = selected,
                        selectedBytes = selectedBytes,
                        modifier = Modifier.size(196.dp)
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (!scanned) "در حال بررسی…" else if (selectedBytes > 0) sizeFa(selectedBytes) else "پاک است",
                            fontSize = if (selectedBytes >= 1_000_000_000L) 25.sp else 27.sp,
                            fontWeight = FontWeight.Black,
                            color = NG.Text
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "اندازه زباله",
                            fontSize = 12.sp,
                            color = NG.Muted
                        )
                        if (totalJunk > 0L) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "از ${sizeFa(totalJunk)} • ${groups.count { it.key in selected && (it.bytes > 0 || it.count > 0) }} دسته انتخاب شده",
                                fontSize = 10.sp,
                                color = NG.Faint
                            )
                        }
                    }
                }
            }
        }

        item {
            NgCard {
                groups.forEach { g ->
                    JunkRow(
                        title = g.title,
                        note = if (g.key == "remnant") "${g.count} پوشه" else "${g.count} فایل",
                        size = if (g.key == "remnant") "" else sizeFa(g.bytes),
                        checked = g.key in selected,
                        tone = junkTone(g.key)
                    ) {
                        selected = if (g.key in selected) selected - g.key else selected + g.key
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (scanned && groups.all { it.bytes == 0L && it.count == 0 }) {
                    Text(
                        "موردی برای پاک‌کردن پیدا نشد.",
                        fontSize = 12.sp, color = NG.Muted
                    )
                }
                if (!hasAllFiles) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "برای دیدن فایل‌های قدیمی و بسته‌های APK، به دسترسی «همهٔ فایل‌ها» نیاز است.",
                        fontSize = 11.sp, color = NG.Amber
                    )
                    Spacer(Modifier.height(6.dp))
                    GhostButton(
                        text = "دادن دسترسی همهٔ فایل‌ها",
                        icon = Icons.Rounded.FolderOpen,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        try {
                            ctx.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:" + ctx.packageName)
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            PrimaryButton(
                text = when {
                    busy -> "در حال پاک‌سازی…"
                    selectedBytes <= 0L && groups.none { it.key in selected && it.count > 0 } -> "چیزی برای پاک‌کردن نیست"
                    else -> "پاک‌سازی ${sizeFa(selectedBytes)}"
                },
                icon = Icons.Rounded.CleaningServices,
                enabled = !busy && (selectedBytes > 0L || groups.any { it.key in selected && it.count > 0 }),
                modifier = Modifier.fillMaxWidth()
            ) {
                busy = true
                val keys = selected
                scope.launch {
                    val freed = withContext(Dispatchers.IO) { JunkScanner.clean(ctx, keys) }
                    freedNow = freed
                    state.lastFreed = freed
                    busy = false
                    state.loadStorage(scope)
                    rescan()
                    state.message = "پاک‌سازی انجام شد: ${sizeFa(freed)}"
                }
            }
            if (freedNow >= 0L && !busy) {
                Spacer(Modifier.height(10.dp))
                StatusChip(
                    text = "آزاد شد: ${sizeFa(freedNow)}",
                    tone = NG.Ok,
                    icon = Icons.Rounded.CheckCircle
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "فقط فایل‌های موقت و زائد پاک می‌شوند. عکس‌ها، ویدیوها، پیام‌ها، دادهٔ برنامه‌ها و خود برنامه‌ها دست‌نخورده می‌مانند.",
                fontSize = 10.5.sp, color = NG.Faint
            )
        }

        item {
            Spacer(Modifier.height(10.dp))
            NgCard(title = "حافظهٔ داخلی", icon = Icons.Rounded.Storage) {
                if (info.total <= 0L) {
                    Text("اطلاعات حافظه در دسترس نیست", fontSize = 12.5.sp, color = NG.Muted)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = { info.usedPercent / 100f },
                                modifier = Modifier.fillMaxSize(),
                                color = when {
                                    info.usedPercent >= 90 -> NG.Danger
                                    info.usedPercent >= 75 -> NG.Amber
                                    else -> NG.Teal
                                },
                                trackColor = NG.Line,
                                strokeWidth = 8.dp
                            )
                            Text(
                                faDigits(info.usedPercent.toString()) + "٪",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = NG.Text
                            )
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            LabelValue("کل حافظه", sizeFa(info.total))
                            LabelValue("استفاده‌شده", sizeFa(info.used), NG.Amber)
                            LabelValue("خالی", sizeFa(info.free), NG.Ok)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    NgProgress(info.usedPercent, 7.dp)
                }
            }
        }

        item {
            NgCard(title = "کش برنامه‌های دیگر", icon = Icons.Rounded.PieChart) {
                Text(
                    "کش برنامه‌های دیگر ${sizeFa(cacheTotal)} است. اندروید اجازهٔ پاک‌کردن مستقیم کش برنامه‌های دیگر را به اپ‌های معمولی نمی‌دهد؛ از فهرست زیر «تنظیمات» هر برنامه را باز کن و در بخش حافظه «پاک‌کردن کش» را بزن.",
                    fontSize = 11.5.sp, color = NG.Muted
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CleanerCat(
                        title = "کش",
                        value = sizeFa(cacheTotal),
                        note = "قابل پاک‌شدن",
                        icon = Icons.Rounded.CleaningServices,
                        tone = NG.Ok,
                        modifier = Modifier.weight(1f)
                    )
                    CleanerCat(
                        title = "داده",
                        value = sizeFa(dataTotal),
                        note = "حفظ می‌شود",
                        icon = Icons.Rounded.Folder,
                        tone = NG.Cyan,
                        modifier = Modifier.weight(1f)
                    )
                    CleanerCat(
                        title = "برنامه",
                        value = sizeFa(codeTotal),
                        note = "حذف نمی‌شود",
                        icon = Icons.Rounded.Apps,
                        tone = NG.Violet,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (!state.hasUsage) {
                    Text(
                        "برای دیدن حافظهٔ هر برنامه، دسترسی «آمار استفاده» لازم است.",
                        fontSize = 12.sp, color = NG.Muted
                    )
                    Spacer(Modifier.height(8.dp))
                    GhostButton(
                        text = "فعال کردن آمار استفاده",
                        icon = Icons.Rounded.Settings,
                        modifier = Modifier.fillMaxWidth()
                    ) { SpecialAccess.openSettings(ctx, "usage") }
                } else if (state.loadingStorage) {
                    Text("در حال محاسبهٔ مصرف حافظه…", fontSize = 12.sp, color = NG.Muted)
                } else if (state.storage.isEmpty()) {
                    Text("داده‌ای برای نمایش نیست", fontSize = 12.sp, color = NG.Muted)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip("بیشترین کش", listMode == "cache") { listMode = "cache" }
                        SelectChip("بیشترین حجم", listMode == "total") { listMode = "total" }
                    }
                    Spacer(Modifier.height(10.dp))
                    val sorted = if (listMode == "cache") {
                        state.storage.sortedByDescending { it.cacheBytes }
                    } else state.storage
                    val max = (if (listMode == "cache") sorted.firstOrNull()?.cacheBytes else sorted.firstOrNull()?.total)
                        ?.coerceAtLeast(1L) ?: 1L
                    sorted.take(12).forEach { s ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NG.Surface2)
                                .border(1.dp, NG.Line, RoundedCornerShape(14.dp))
                                .padding(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    s.label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                                    color = NG.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (listMode == "cache") "کش ${sizeFa(s.cacheBytes)}" else sizeFa(s.total),
                                    fontSize = 11.5.sp, color = if (listMode == "cache") NG.Ok else NG.Cyan
                                )
                                Spacer(Modifier.width(8.dp))
                                MiniButton("تنظیمات", Icons.Rounded.OpenInNew, NG.Muted) {
                                    try {
                                        ctx.startActivity(
                                            Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.parse("package:${s.pkg}")
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    } catch (_: Exception) {
                                    }
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            val value = if (listMode == "cache") s.cacheBytes else s.total
                            NgProgress(((value * 100) / max).toInt().coerceIn(2, 100), 6.dp)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "کد ${sizeFa(s.codeBytes)} • داده ${sizeFa(s.dataBytes)} • کش ${sizeFa(s.cacheBytes)}",
                                fontSize = 10.5.sp, color = NG.Muted, maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "همهٔ ${faDigits(state.storage.size.toString())} برنامه بررسی شد",
                        fontSize = 10.5.sp, color = NG.Muted
                    )
                }
            }
        }
    }
}

private fun junkTone(key: String): androidx.compose.ui.graphics.Color = when (key) {
    "cache" -> NG.Teal
    "old" -> NG.Amber
    "apk" -> NG.Violet
    else -> NG.Cyan
}

private fun faDigits(s: String): String =
    s.map { if (it in '0'..'9') (it.code + 0x660 - '0'.code).toChar() else it }.joinToString("")

private fun sizeFa(v: Long): String {
    if (v <= 0) return "۰ بایت"
    val parts = bytesText(v).split(" ")
    val num = faDigits(parts.getOrElse(0) { "0" })
    val unit = when (parts.getOrNull(1)) {
        "KB" -> "کیلوبایت"
        "MB" -> "مگابایت"
        "GB" -> "گیگابایت"
        "TB" -> "ترابایت"
        else -> "بایت"
    }
    return "$num $unit"
}

@Composable
private fun JunkRing(
    groups: List<JunkGroup>,
    selected: Set<String>,
    selectedBytes: Long,
    modifier: Modifier = Modifier
) {
    val line = NG.Line
    val tones = mapOf(
        "cache" to NG.Teal,
        "old" to NG.Amber,
        "apk" to NG.Violet,
        "remnant" to NG.Cyan
    )
    Canvas(modifier) {
        val stroke = 14.dp.toPx()
        val inset = stroke / 2
        val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
        val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
        drawArc(
            color = line,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        val base = groups.filter { it.key in selected }
            .sumOf { if (it.bytes > 0) it.bytes else if (it.count > 0) 1_000_000L else 0L }
        if (base <= 0L) return@Canvas
        var start = -90f
        for (g in baseGroups(groups, selected)) {
            val weight = if (g.bytes > 0) g.bytes.toDouble() else 1_000_000.0
            val sweep = (weight / base * 360.0).toFloat()
            drawArc(
                color = tones[g.key] ?: NG.Teal,
                startAngle = start,
                sweepAngle = (sweep - 3f).coerceAtLeast(2f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            start += sweep
        }
    }
}

private fun baseGroups(groups: List<JunkGroup>, selected: Set<String>): List<JunkGroup> =
    groups.filter { it.key in selected && (it.bytes > 0 || it.count > 0) }

@Composable
private fun JunkRow(
    title: String,
    note: String,
    size: String,
    checked: Boolean,
    tone: androidx.compose.ui.graphics.Color,
    onToggle: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (checked) tone.copy(alpha = 0.08f) else NG.Surface2)
            .border(1.dp, if (checked) tone.copy(alpha = 0.35f) else NG.Line, shape)
            .clickable { onToggle() }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(50))
                .background(if (checked) tone else androidx.compose.ui.graphics.Color.Transparent)
                .border(1.5.dp, if (checked) tone else NG.Line3, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NG.Text)
            if (note.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(note, fontSize = 10.5.sp, color = NG.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (size.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(size, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = if (checked) tone else NG.Muted)
        }
    }
}

@Composable
private fun CleanerCat(
    title: String,
    value: String,
    note: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tone: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .background(NG.Surface2.copy(alpha = 0.94f))
            .border(1.dp, tone.copy(alpha = 0.3f), shape)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(tone.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(title, fontSize = 10.sp, color = NG.Muted, maxLines = 1)
        Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text, maxLines = 1)
        Text(note, fontSize = 8.5.sp, color = tone, maxLines = 1)
    }
}

@Composable
fun IntegrityScreen(state: AppState, scope: CoroutineScope) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "سلامت دستگاه",
                subtitle = "یکپارچگی و تنظیمات امنیتی گوشی",
                onBack = { state.sub = MoreSub.None }
            ) {
                MiniButton("اسکن", Icons.Rounded.Refresh, NG.Teal) { state.scanAll(scope) }
            }
        }

        item {
            NgCard(title = "بررسی‌های امنیتی", icon = Icons.Rounded.VerifiedUser) {
                if (state.scan == null) {
                    Text("در حال بررسی دستگاه…", fontSize = 12.sp, color = NG.Muted)
                } else if (state.integrity.isEmpty()) {
                    Text("موردی برای گزارش نیست", fontSize = 12.sp, color = NG.Muted)
                } else {
                    val bad = state.integrity.count { !it.ok }
                    StatusChip(
                        text = if (bad == 0) "همهٔ بررسی‌ها سالم است" else "$bad مورد نیاز به توجه دارد",
                        tone = if (bad == 0) NG.Ok else NG.Amber,
                        icon = if (bad == 0) Icons.Rounded.CheckCircle else Icons.Rounded.Warning
                    )
                }
            }
        }

        items(state.integrity) { it ->
            NgCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusChip(
                        text = if (it.ok) "سالم" else "هشدار",
                        tone = if (it.ok) NG.Ok else NG.Amber,
                        icon = if (it.ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                        compact = true
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        it.title, fontSize = 13.5.sp, fontWeight = FontWeight.Bold,
                        color = NG.Text, modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(it.detail, fontSize = 11.5.sp, color = NG.Muted)
            }
        }

        item {
            NgCard(title = "توضیح", icon = Icons.Rounded.Info) {
                Text(
                    "این بررسی‌ها نشانه‌هایی مثل روت، کلید تست، قفل صفحه، رمزنگاری و به‌روزرسانی امنیتی را روی خود دستگاه می‌بینند. همهٔ نتیجه‌ها تخمینی و محلی هستند و جای بررسی تخصصی را نمی‌گیرند.",
                    fontSize = 11.5.sp, color = NG.Muted
                )
            }
        }
    }
}