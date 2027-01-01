package ir.ashkar.app.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.ashkar.app.core.PrivilegedStop
import ir.ashkar.app.core.RamBooster
import ir.ashkar.app.core.RamSnapshot
import ir.ashkar.app.core.SpecialAccess
import rikka.shizuku.Shizuku
import ir.ashkar.app.widget.RamWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private fun ramFa(s: String): String =
    s.map { if (it in '0'..'9') (it.code + 0x660 - '0'.code).toChar() else it }.joinToString("")

private fun ramSize(v: Long): String {
    if (v <= 0L) return "۰ مگابایت"
    val mb = v / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        ramFa(String.format(Locale.US, "%.1f", mb / 1024.0)) + " گیگابایت"
    } else {
        ramFa(String.format(Locale.US, "%.0f", mb)) + " مگابایت"
    }
}

private fun ramSizeShort(v: Long): String {
    if (v <= 0L) return "۰"
    val mb = v / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        ramFa(String.format(Locale.US, "%.1f", mb / 1024.0)) + " گیگ"
    } else {
        ramFa(String.format(Locale.US, "%.0f", mb)) + " مگ"
    }
}

@Composable
fun RamScreen(state: AppState, scope: CoroutineScope) {
    val ctx = LocalContext.current
    var snap by remember { mutableStateOf<RamSnapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    var boosting by remember { mutableStateOf(false) }
    var includeThird by remember { mutableStateOf(true) }
    var includeSystem by remember { mutableStateOf(true) }
    var resultText by remember { mutableStateOf<String?>(null) }
    var boostTick by remember { mutableIntStateOf(0) }
    var privState by remember { mutableStateOf(PrivilegedStop.State.NOT_INSTALLED) }
    var privTick by remember { mutableIntStateOf(0) }

    val privListener = remember {
        Shizuku.OnRequestPermissionResultListener { req, _ ->
            if (req == PrivilegedStop.REQ_CODE) privTick++
        }
    }
    DisposableEffect(Unit) {
        PrivilegedStop.addListener(privListener)
        onDispose { PrivilegedStop.removeListener(privListener) }
    }
    LaunchedEffect(state.resumeTick, privTick) {
        privState = withContext(Dispatchers.IO) { PrivilegedStop.state(ctx) }
    }

    val apps = state.scan?.apps
    LaunchedEffect(apps, boostTick, state.resumeTick) {
        loading = true
        val s = withContext(Dispatchers.IO) {
            RamBooster.snapshot(ctx, apps ?: emptyList())
        }
        snap = s
        loading = false
    }

    val s = snap
    val freeable = s?.avail ?: 0L
    val third = s?.thirdParty.orEmpty()
    val system = s?.systemApps.orEmpty()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
    ) {
        item {
            AshkarHeader(
                title = "افزایش سرعت رم",
                subtitle = "بستن برنامه‌های در حال اجرا و آزادکردن حافظه",
                onBack = { state.sub = MoreSub.None }
            )
        }

        if (loading && s == null) {
            item { EmptyBox("در حال خواندن حافظهٔ گوشی…") }
            return@LazyColumn
        }

        // کارت حلقه‌ای به سبک «افزایش سرعت» MIUI
        item {
            val shape = RoundedCornerShape(26.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            listOf(NG.Blue.copy(alpha = 0.16f), NG.Surface.copy(alpha = 0.96f), NG.Surface2.copy(alpha = 0.92f))
                        )
                    )
                    .border(1.dp, NG.Blue.copy(alpha = 0.35f), shape)
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                    val availPct = (s?.availPercent ?: 0).coerceIn(0, 100)
                    RamRing(availPct)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            ramSizeShort(freeable),
                            fontSize = 38.sp, fontWeight = FontWeight.Black, color = NG.Text
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "رم قابل آزادسازی",
                            fontSize = 12.sp, color = NG.Muted, fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(6.dp))
                        StatusChip(
                            text = "آزاد: ${ramSizeShort(s?.avail ?: 0)} از ${ramSizeShort(s?.total ?: 0)}",
                            tone = NG.Blue, compact = true
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (boosting) "در حال بستن برنامه‌ها و آزادکردن حافظه…" else (resultText ?: "برنامه‌های در حال اجرا را ببند تا رم گوشی خالی شود"),
                    fontSize = 12.5.sp,
                    color = if (resultText != null) NG.Ok else NG.Muted,
                    fontWeight = if (resultText != null) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center
                )
            }
        }

        // ردیف‌های برنامه‌های در حال اجرا
        item {
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(shape)
                    .background(NG.Surface.copy(alpha = 0.94f))
                    .border(1.dp, NG.Line, shape)
                    .padding(vertical = 4.dp)
            ) {
                RamCheckRow(
                    icon = Icons.Rounded.Apps,
                    title = "برنامه‌های سوم‌شخص در پس‌زمینه",
                    count = third.size,
                    checked = includeThird && third.isNotEmpty(),
                    enabled = third.isNotEmpty() && !boosting,
                    onToggle = { includeThird = !includeThird }
                )
                HLine()
                RamCheckRow(
                    icon = Icons.Rounded.SettingsSuggest,
                    title = "برنامه‌های سیستمی در پس‌زمینه",
                    count = system.size,
                    checked = includeSystem && system.isNotEmpty(),
                    enabled = system.isNotEmpty() && !boosting,
                    onToggle = { includeSystem = !includeSystem }
                )
                HLine()
                RamCheckRow(
                    icon = Icons.Rounded.Lock,
                    title = "برنامه‌های در حال اجرای قفل‌شده",
                    count = s?.lockedCount ?: 0,
                    checked = false,
                    enabled = false,
                    onToggle = {}
                )
            }
        }

        // دکمهٔ اصلی آبی مثل اسکرین‌شات
        item {
            val shape = RoundedCornerShape(16.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 12.dp)
                    .height(52.dp)
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            if (boosting) listOf(NG.Muted.copy(alpha = 0.4f), NG.Muted.copy(alpha = 0.25f))
                            else listOf(NG.Blue, NG.Teal)
                        )
                    )
                    .clickable(enabled = !boosting) {
                        boosting = true
                        resultText = null
                        scope.launch {
                            val targets = ArrayList<String>()
                            if (includeThird) targets.addAll(third.map { it.pkg })
                            if (includeSystem) targets.addAll(system.map { it.pkg })
                            val res = withContext(Dispatchers.IO) {
                                RamBooster.boost(ctx, targets)
                            }
                            resultText = if (res.privileged)
                                "«${ramSizeShort(res.totalFreed)}» آزاد شد • ${ramFa(res.forceStopped.toString())} برنامه به‌طور کامل بسته شد"
                            else
                                "«${ramSizeShort(res.totalFreed)}» آزاد شد • ${ramFa(res.closed.toString())} برنامه از پس‌زمینه بسته شد"
                            state.message = resultText
                            boosting = false
                            boostTick++
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bolt, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (boosting) "در حال افزایش سرعت…" else "افزایش سرعت",
                        fontSize = 15.sp, fontWeight = FontWeight.Black, color = Color.White
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Shield, null, tint = NG.Faint, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    if (privState == PrivilegedStop.State.READY)
                        "بدون روت • بستن کامل برنامه‌ها با Shizuku فعال است"
                    else
                        "بدون روت • برای بستن کامل، Shizuku را در پایین فعال کنید",
                    fontSize = 10.sp, color = NG.Faint,
                    textAlign = TextAlign.Center
                )
            }
        }

        // اگر دسترسی آمار استفاده نبود، راهنما
        if (s != null && !s.usedUsageStats) {
            item {
                NgCard(title = "دقت فهرست برنامه‌ها", icon = Icons.Rounded.QueryStats) {
                    Text(
                        "برای دیدن همهٔ برنامه‌هایی که همین حالا در حال اجرا هستند، دسترسی «آمار استفاده» را روشن کنید.",
                        fontSize = 11.5.sp, color = NG.Muted
                    )
                    Spacer(Modifier.height(10.dp))
                    GhostButton(
                        text = "روشن‌کردن آمار استفاده",
                        icon = Icons.Rounded.Tune,
                        modifier = Modifier.fillMaxWidth()
                    ) { SpecialAccess.openSettings(ctx, "usage") }
                }
            }
        }

        // فهرست برنامه‌های در حال اجرا
        val list = buildList {
            if (includeThird) addAll(third)
            if (includeSystem) addAll(system)
        }
        if (list.isNotEmpty()) {
            item { SectionTitle("برنامه‌های پس‌زمینه (${ramFa(list.size.toString())})") }
            items(list.size) { i ->
                val a = list[i]
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(NG.Blue.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Memory, null, tint = NG.Blue, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text, maxLines = 1)
                        Text(
                            if (a.system) "برنامهٔ سیستمی" else "برنامهٔ نصب‌شده",
                            fontSize = 10.sp, color = NG.Muted, maxLines = 1
                        )
                    }
                }
            }
        }

        // بستن کامل برنامه‌ها مثل «امنیت شیائومی» با Shizuku
        item {
            NgCard(title = "بستن کامل مثل امنیت شیائومی", icon = Icons.Rounded.Security) {
                Text(
                    "امنیت شیائومی یک برنامهٔ سیستمی است و با مجوز ویژهٔ FORCE_STOP_PACKAGES برنامه‌ها را از راه ActivityManager.forceStopPackage کامل می‌بندد. اندروید این مجوز را به برنامه‌های عادی نمی‌دهد و فقط پوستهٔ ADB آن را دارد. آشکار با Shizuku (برنامهٔ متن‌باز) همین مجوز ADB را می‌گیرد تا برنامه‌ها را کامل ببندد و رم را واقعاً خالی کند — بدون روت.",
                    fontSize = 11.5.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                when (privState) {
                    PrivilegedStop.State.READY -> Text(
                        "Shizuku فعال و مجاز است • برنامه‌ها به‌طور کامل بسته می‌شوند",
                        fontSize = 11.5.sp, color = NG.Ok, fontWeight = FontWeight.Bold
                    )
                    PrivilegedStop.State.NO_PERMISSION -> {
                        Text(
                            "Shizuku در حال اجراست ولی اجازهٔ آشکار داده نشده است.",
                            fontSize = 11.5.sp, color = NG.Muted
                        )
                        Spacer(Modifier.height(10.dp))
                        GhostButton(
                            text = "دادن اجازه به آشکار",
                            icon = Icons.Rounded.Key,
                            modifier = Modifier.fillMaxWidth()
                        ) { PrivilegedStop.requestPermission() }
                    }
                    PrivilegedStop.State.NOT_RUNNING -> {
                        Text(
                            "Shizuku نصب است ولی سرویس آن روشن نیست. Shizuku را باز کنید و با «Wireless debugging» یا ADB شروع کنید.",
                            fontSize = 11.5.sp, color = NG.Muted
                        )
                        Spacer(Modifier.height(10.dp))
                        GhostButton(
                            text = "باز کردن Shizuku",
                            icon = Icons.Rounded.OpenInNew,
                            modifier = Modifier.fillMaxWidth()
                        ) { PrivilegedStop.openShizuku(ctx) }
                    }
                    PrivilegedStop.State.NOT_INSTALLED -> {
                        Text(
                            "برای بستن کامل برنامه‌ها، برنامهٔ Shizuku را از shizuku.rikka.app نصب و روشن کنید، سپس به آشکار اجازه بدهید.",
                            fontSize = 11.5.sp, color = NG.Muted
                        )
                        Spacer(Modifier.height(10.dp))
                        GhostButton(
                            text = "راهنمای Shizuku",
                            icon = Icons.Rounded.OpenInNew,
                            modifier = Modifier.fillMaxWidth()
                        ) { PrivilegedStop.openWebsite(ctx) }
                    }
                }
            }
        }

        // ابزارک صفحهٔ اصلی
        item {
            Spacer(Modifier.height(8.dp))
            NgCard(title = "ابزارک صفحهٔ اصلی", icon = Icons.Rounded.Widgets) {
                Text(
                    "ابزارک آشکار روی صفحهٔ اصلی گوشی، با یک لمس کش و رم را خالی می‌کند.",
                    fontSize = 11.5.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                GhostButton(
                    text = "افزودن ابزارک به صفحهٔ اصلی",
                    icon = Icons.Rounded.AddToHomeScreen,
                    modifier = Modifier.fillMaxWidth()
                ) { requestPinRamWidget(ctx) }
            }
        }
    }
}

@Composable
private fun RamRing(percent: Int) {
    Canvas(Modifier.fillMaxSize()) {
        val stroke = 14.dp.toPx()
        val inset = stroke / 2
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(
            color = NG.Line,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        val sweep = 360f * (percent.coerceIn(0, 100) / 100f)
        if (sweep > 0f) {
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(NG.Blue, NG.Teal, NG.Cyan, NG.Blue),
                    center = center
                ),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun RamCheckRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    count: Int,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onToggle() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background((if (enabled) NG.Blue else NG.Muted).copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = if (enabled) NG.Blue else NG.Faint, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 13.sp, fontWeight = FontWeight.Bold,
                color = if (enabled || count > 0) NG.Text else NG.Faint,
                maxLines = 1
            )
            Text(
                "${ramFa(count.toString())} برنامه",
                fontSize = 11.sp, color = if (count > 0) NG.Muted else NG.Faint
            )
        }
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (checked) NG.Blue else Color.Transparent)
                .border(1.5.dp, if (checked) NG.Blue else NG.Line2, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
            }
        }
    }
}

/** درخواست ساخت ابزارک روی صفحهٔ اصلی (اندروید ۸ به بالا) */
fun requestPinRamWidget(ctx: Context): Boolean {
    return try {
        val mgr = AppWidgetManager.getInstance(ctx)
        val provider = ComponentName(ctx, RamWidgetProvider::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && mgr.isRequestPinAppWidgetSupported) {
            mgr.requestPinAppWidget(provider, null, null)
        } else {
            false
        }
    } catch (_: Exception) {
        false
    }
}
