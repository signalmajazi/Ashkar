package ir.ashkar.app.ui

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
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
import ir.ashkar.app.core.AppEntry
import ir.ashkar.app.core.AppNet
import ir.ashkar.app.core.NetworkMonitor
import ir.ashkar.app.core.SpecialAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** اطلاعات باتری دستگاه در همین لحظه */
data class BatterySnapshot(
    val level: Int,
    val charging: Boolean,
    val temperatureC: Float,
    val health: String,
    val voltageMv: Int
)

fun batterySnapshot(ctx: Context): BatterySnapshot {
    val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0
    val intent = try {
        ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    } catch (_: Exception) {
        null
    }
    val temp = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
    val volt = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val health = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "سالم"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "داغ"
        BatteryManager.BATTERY_HEALTH_DEAD -> "خراب"
        BatteryManager.BATTERY_HEALTH_COLD -> "سرد"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "ولتاژ بالا"
        else -> "نامشخص"
    }
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL
    return BatterySnapshot(level.coerceIn(0, 100), charging, temp, health, volt)
}

/** مدت استفادهٔ پیش‌زمینهٔ هر بسته در بازهٔ گذشته (میلی‌ثانیه) */
private fun foregroundTimes(ctx: Context, days: Int): Map<String, Long> {
    val out = mutableMapOf<String, Long>()
    try {
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return out
        val end = System.currentTimeMillis()
        val start = end - days * 24L * 60L * 60L * 1000L
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end) ?: return out
        for (s in stats) {
            if (s.totalTimeInForeground > 0) {
                out[s.packageName] = (out[s.packageName] ?: 0L) + s.totalTimeInForeground
            }
        }
    } catch (_: Exception) {
    }
    return out
}

private fun minutesText(ms: Long): String {
    val m = ms / 60000L
    return when {
        m < 1 -> "کمتر از یک دقیقه"
        m < 60 -> "$m دقیقه"
        else -> "${m / 60} ساعت و ${m % 60} دقیقه"
    }
}

@Composable
fun BatteryScreen(state: AppState, scope: CoroutineScope) {
    val ctx = LocalContext.current
    var days by remember { mutableStateOf(1) }
    var snap by remember { mutableStateOf(batterySnapshot(ctx)) }
    var rows by remember { mutableStateOf<List<Pair<AppEntry, Long>>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(days, state.resumeTick) {
        snap = batterySnapshot(ctx)
        if (!state.hasUsage) {
            rows = emptyList()
            return@LaunchedEffect
        }
        loading = true
        val apps = state.scan?.apps ?: emptyList()
        val ft = withContext(Dispatchers.IO) { foregroundTimes(ctx, days) }
        rows = apps.mapNotNull { a -> ft[a.pkg]?.let { a to it } }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(25)
        loading = false
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "مصرف باتری",
                subtitle = "وضعیت باتری و مدت استفادهٔ برنامه‌ها",
                onBack = { state.sub = MoreSub.None }
            ) {
                MiniButton("تازه‌سازی", Icons.Rounded.Refresh, NG.Teal) { state.markResumed() }
            }
        }

        item {
            NgCard(title = "باتری گوشی", icon = Icons.Rounded.BatteryChargingFull, big = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(NG.Ok.copy(alpha = 0.14f))
                            .border(1.dp, NG.Ok.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${snap.level}٪", fontSize = 20.sp, fontWeight = FontWeight.Black, color = NG.Text)
                            Text(
                                if (snap.charging) "در حال شارژ" else "روی باتری",
                                fontSize = 8.5.sp, color = NG.Muted
                            )
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        LabelValue("سلامت باتری", snap.health)
                        Spacer(Modifier.height(5.dp))
                        LabelValue("دما", "${"%.1f".format(snap.temperatureC)} درجهٔ سلسیوس")
                        Spacer(Modifier.height(5.dp))
                        LabelValue("ولتاژ", "${snap.voltageMv} میلی‌ولت")
                    }
                }
                Spacer(Modifier.height(12.dp))
                NgProgress(snap.level, 8.dp)
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectChip("۲۴ ساعت", days == 1) { days = 1 }
                SelectChip("۷ روز", days == 7) { days = 7 }
                SelectChip("۳۰ روز", days == 30) { days = 30 }
            }
        }

        if (!state.hasUsage) {
            item {
                NgCard(title = "دسترسی لازم", icon = Icons.Rounded.BarChart) {
                    Text(
                        "برای دیدن مدت استفادهٔ هر برنامه، دسترسی «آمار استفاده» لازم است. این آمار فقط روی خود گوشی خوانده می‌شود.",
                        fontSize = 12.sp, color = NG.Muted
                    )
                    Spacer(Modifier.height(10.dp))
                    GhostButton(
                        text = "فعال کردن آمار استفاده",
                        icon = Icons.Rounded.Settings,
                        modifier = Modifier.fillMaxWidth()
                    ) { SpecialAccess.openSettings(ctx, "usage") }
                }
            }
        } else if (state.scan == null) {
            item { EmptyBox("ابتدا یک اسکن انجام دهید") }
        } else if (loading) {
            item { Text("در حال محاسبه…", fontSize = 12.sp, color = NG.Muted) }
        } else if (rows.isEmpty()) {
            item { EmptyBox("در این بازه استفاده‌ای ثبت نشده") }
        } else {
            item {
                Text(
                    "برآورد مصرف باتری بر اساس مدت استفادهٔ برنامه در پیش‌زمینه است؛ آمار دقیق مصرف باتری هر برنامه در اندروید بدون دسترسی سیستمی در دسترس نیست.",
                    fontSize = 11.sp, color = NG.Muted
                )
                Spacer(Modifier.height(8.dp))
            }
            val max = rows.first().second.coerceAtLeast(1L)
            items(rows.size) { idx ->
                val (app, ms) = rows[idx]
                NgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(9.dp)
                                .clip(CircleShape).background(NG.Teal)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            app.label, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            color = NG.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(minutesText(ms), fontSize = 11.5.sp, color = NG.Cyan)
                    }
                    Spacer(Modifier.height(6.dp))
                    NgProgress(((ms * 100) / max).toInt().coerceIn(2, 100), 6.dp)
                    if (idx < rows.size - 1) Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
fun InternetUsageScreen(state: AppState, scope: CoroutineScope) {
    val ctx = LocalContext.current
    var days by remember { mutableStateOf(7) }
    var rows by remember { mutableStateOf<List<AppNet>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var boot by remember { mutableStateOf(NetworkMonitor.totalsSinceBoot()) }

    LaunchedEffect(days, state.resumeTick) {
        boot = NetworkMonitor.totalsSinceBoot()
        if (!state.hasUsage) {
            rows = emptyList()
            return@LaunchedEffect
        }
        loading = true
        val apps = state.scan?.apps ?: emptyList()
        rows = withContext(Dispatchers.IO) { NetworkMonitor.perApp(ctx, apps, days) }.take(30)
        loading = false
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "مصرف اینترنت",
                subtitle = "وای‌فای و دادهٔ همراه هر برنامه",
                onBack = { state.sub = MoreSub.None }
            ) {
                MiniButton("تازه‌سازی", Icons.Rounded.Refresh, NG.Teal) { state.markResumed() }
            }
        }

        item {
            NgCard(title = "از روشن شدن گوشی", icon = Icons.Rounded.DataUsage, big = true) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricCard(
                        label = "دریافت",
                        value = bytesText(boot.rx),
                        tone = NG.Cyan,
                        icon = Icons.Rounded.Download,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = "ارسال",
                        value = bytesText(boot.tx),
                        tone = NG.Teal,
                        icon = Icons.Rounded.Upload,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                LabelValue("مجموع", bytesText(boot.rx + boot.tx))
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectChip("۱ روز", days == 1) { days = 1 }
                SelectChip("۷ روز", days == 7) { days = 7 }
                SelectChip("۳۰ روز", days == 30) { days = 30 }
            }
        }

        if (!state.hasUsage) {
            item {
                NgCard(title = "دسترسی لازم", icon = Icons.Rounded.BarChart) {
                    Text(
                        "برای دیدن مصرف اینترنت هر برنامه، دسترسی «آمار استفاده» لازم است. همهٔ آمار روی خود گوشی خوانده می‌شود.",
                        fontSize = 12.sp, color = NG.Muted
                    )
                    Spacer(Modifier.height(10.dp))
                    GhostButton(
                        text = "فعال کردن آمار استفاده",
                        icon = Icons.Rounded.Settings,
                        modifier = Modifier.fillMaxWidth()
                    ) { SpecialAccess.openSettings(ctx, "usage") }
                }
            }
        } else if (state.scan == null) {
            item { EmptyBox("ابتدا یک اسکن انجام دهید") }
        } else if (loading) {
            item { Text("در حال محاسبه…", fontSize = 12.sp, color = NG.Muted) }
        } else if (rows.isEmpty()) {
            item { EmptyBox("مصرف اینترنتی در این بازه ثبت نشده") }
        } else {
            val max = rows.first().total.coerceAtLeast(1L)
            items(rows.size) { idx ->
                val r = rows[idx]
                NgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            r.label, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            color = NG.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(bytesText(r.total), fontSize = 12.sp, color = NG.Cyan)
                    }
                    Spacer(Modifier.height(6.dp))
                    NgProgress(((r.total * 100) / max).toInt().coerceIn(2, 100), 6.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "وای‌فای ${bytesText(r.wifiRx + r.wifiTx)} • همراه ${bytesText(r.mobileRx + r.mobileTx)}",
                        fontSize = 10.5.sp, color = NG.Faint
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniButton("تنظیمات برنامه", Icons.Rounded.OpenInNew, NG.Muted) {
                            try {
                                ctx.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${r.pkg}")
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            }
        }
    }
}

/** کلید قطع اینترنت یک برنامه از همین صفحه (کنترل برنامه‌ها) — بدون روت نیازمند VPN است */
@Suppress("unused")
private fun openControl(state: AppState) {
    state.tab = Tab.More
    state.sub = MoreSub.Control
}