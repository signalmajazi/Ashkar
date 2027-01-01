package ir.ashkar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Context
import ir.ashkar.app.core.Change
import ir.ashkar.app.core.PermLabels
import ir.ashkar.app.core.SnapshotStore
import ir.ashkar.app.core.SpecialAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun timeAgo(ts: Long): String {
    if (ts <= 0L) return "—"
    val d = System.currentTimeMillis() - ts
    return when {
        d < 60_000 -> "همین حالا"
        d < 3_600_000 -> "${d / 60_000} دقیقه پیش"
        d < 86_400_000 -> "${d / 3_600_000} ساعت پیش"
        else -> "${d / 86_400_000} روز پیش"
    }
}

fun fullTime(ts: Long): String =
    SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(Date(ts))

@Composable
fun DashboardScreen(state: AppState, scope: CoroutineScope, onToggleVpn: () -> Unit) {
    val scan = state.scan

    // کش و حافظه در پس‌زمینه و فقط یک‌بار بارگذاری می‌شود تا صفحهٔ اول روان باز شود
    LaunchedEffect(state.scan != null) {
        if (state.scan != null && state.storage.isEmpty() && !state.loadingStorage) {
            state.loadStorage(scope)
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
    ) {
        item {
            AshkarHeader(
                title = "آشکار",
                subtitle = "گوشی‌ات را سالم و سریع نگه دار"
            ) {
                MiniButton(
                    text = if (state.scanning) "در حال اسکن…" else "اسکن سریع",
                    icon = Icons.Rounded.Bolt,
                    tint = NG.Teal
                ) { state.scanAll(scope) }
            }
        }

        if (state.message != null) {
            // پیام کوتاه داخل برنامه بعد از چند ثانیه خودکار بسته می‌شود (در AppState)
            item {
                NgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, null, tint = NG.Amber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            state.message ?: "",
                            fontSize = 12.sp,
                            color = NG.Muted,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Rounded.Close, "بستن", tint = NG.Faint,
                            modifier = Modifier.size(18.dp).clickable { state.message = null }
                        )
                    }
                }
            }
        }

        item { HeroCard(state, scope) }

        val hiddenApps = remember(scan) {
            scan?.apps?.filter { it.hidden.isNotEmpty() } ?: emptyList()
        }
        if (state.scan != null) {
            item {
                NgCard(title = "دسترسی پنهان (مسیر پشتی)", icon = Icons.Rounded.VisibilityOff) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Dot(if (hiddenApps.isEmpty()) NG.Ok else NG.Danger)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (hiddenApps.isEmpty())
                                "هیچ برنامه‌ای مجوزِ ظاهراً بسته را از در پشتی استفاده نمی‌کند"
                            else "${hiddenApps.size} برنامه مجوز ظاهراً بسته دارند ولی از در پشتی باز است",
                            fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NG.Text
                        )
                    }
                    if (hiddenApps.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        hiddenApps.take(4).forEach { a ->
                            Text(
                                "• ${a.label} — ${a.hidden.joinToString("، ") { PermLabels.label(it) }}",
                                fontSize = 11.sp, color = NG.Muted,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        GhostButton(
                            text = "دیدن همه در فهرست برنامه‌ها",
                            icon = Icons.Rounded.VisibilityOff,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            state.appFilter = "backdoor"
                            state.tab = Tab.Apps
                        }
                    }
                }
            }
        }

        item { CacheCard(state, scope) }

        item {
            SectionTitle("دسترسی سریع")
            QuickTiles(state, scope, onToggleVpn)
        }

        item { Spacer(Modifier.height(6.dp)) }

        item {
            NgCard(title = "گزارش هفتگی", icon = Icons.Rounded.DateRange) {
                Text(
                    SnapshotStore.weeklySummary(),
                    fontSize = 12.5.sp,
                    color = NG.Text,
                    fontWeight = FontWeight.Medium
                )
                if (state.weekly.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    state.weekly.take(3).forEach { c -> ChangeRow(c) }
                }
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = "دیدن همهٔ تغییرها",
                    icon = Icons.Rounded.History,
                    modifier = Modifier.fillMaxWidth()
                ) { state.sub = MoreSub.History }
            }
        }

        val risky = remember(scan) { scan?.apps?.filter { it.isRisky }?.take(4).orEmpty() }
        if (risky.isNotEmpty()) {
            item { SectionTitle("بیشترین ریسک") }
            items(risky, key = { it.pkg }) { app ->
                AppRow(app) { state.selected = app }
            }
        }

        item { SectionTitle("سلامت دستگاه") }
        val integ = state.integrity
        if (integ.isEmpty()) {
            item { EmptyBox("در حال بررسی سلامت دستگاه…") }
        } else {
            items(integ.take(4), key = { it.title }) { it ->
                NgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    (if (it.ok) NG.Ok else NG.Amber).copy(alpha = 0.15f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (it.ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = if (it.ok) NG.Ok else NG.Amber,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(it.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                            Text(it.detail, fontSize = 11.sp, color = NG.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (integ.size > 4) {
                item {
                    GhostButton(
                        text = "همهٔ ${integ.size} بررسی سلامت",
                        icon = Icons.Rounded.HealthAndSafety,
                        modifier = Modifier.fillMaxWidth()
                    ) { state.sub = MoreSub.Integrity }
                }
            }
        }
    }
}

/** کارت اصلی: امتیاز امنیتی به‌صورت حلقهٔ درصدی به سبک پاک‌سازهای گوشی */
@Composable
fun HeroCard(state: AppState, scope: CoroutineScope) {
    val shape = RoundedCornerShape(26.dp)
    val tone = state.scoreTone
    val ready = state.scan != null
    val pct = if (ready) state.score.coerceIn(0, 100) else 0
    val ringPct = if (state.scanning) state.scanPercent else pct
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(tone.copy(alpha = 0.20f), NG.Surface.copy(alpha = 0.95f), NG.Surface2.copy(alpha = 0.92f))
                )
            )
            .border(1.dp, Brush.linearGradient(listOf(tone.copy(alpha = 0.5f), NG.Line)), shape)
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(98.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { ringPct / 100f },
                    modifier = Modifier.fillMaxSize(),
                    color = if (state.scanning) NG.Teal else tone,
                    trackColor = NG.Line,
                    strokeWidth = 8.dp
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when {
                            state.scanning -> "${state.scanPercent}٪"
                            ready -> "$pct"
                            else -> "—"
                        },
                        fontSize = if (state.scanning) 22.sp else 30.sp,
                        fontWeight = FontWeight.Black,
                        color = NG.Text
                    )
                    Text(
                        if (state.scanning) "در حال اسکن" else "از ۱۰۰",
                        fontSize = 9.5.sp, color = NG.Muted
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (ready) state.scoreLabel else if (state.scanning) "در حال اسکن…" else "آماده برای اسکن",
                    fontSize = 16.sp, fontWeight = FontWeight.Bold, color = NG.Text
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    when {
                        state.scanning -> state.scanStage.ifEmpty { "در حال اسکن همهٔ بخش‌های گوشی…" }
                        ready -> "${state.riskyCount} برنامهٔ پرخطر • ${state.suspiciousCount} مشکوک • ${state.scan?.apps?.size ?: 0} برنامه"
                        else -> "برای دیدن وضعیت گوشی یک اسکن سریع بزنید"
                    },
                    fontSize = 11.sp, color = NG.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                if (state.scanning) {
                    Spacer(Modifier.height(6.dp))
                    NgProgress(state.scanPercent, 6.dp)
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusChip(
                        text = if (state.vpnOn) "پایش شبکه فعال" else "پایش شبکه خاموش",
                        tone = if (state.vpnOn) NG.Ok else NG.Muted,
                        icon = Icons.Rounded.VpnLock,
                        compact = true
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(
                text = if (state.scanning) "در حال اسکن…" else "اسکن سریع",
                icon = Icons.Rounded.Bolt,
                enabled = !state.scanning,
                modifier = Modifier.weight(1f)
            ) { state.scanAll(scope) }
            GhostButton(
                text = "ثبت وضعیت",
                icon = Icons.Rounded.PhotoCamera,
                modifier = Modifier.weight(1f)
            ) {
                state.scanAll(scope = scope, record = true)
                state.message = "وضعیت تازه ثبت شد"
            }
        }
    }
}

/** کارت کش و حافظه به سبک پاک‌ساز MIUI */
@Composable
fun CacheCard(state: AppState, scope: CoroutineScope) {
    val shape = RoundedCornerShape(22.dp)
    val info = state.storageInfo
    val cache = state.totalCache
    val usedPct = if (info.total > 0L) info.usedPercent else 0
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(shape)
            .background(NG.Surface.copy(alpha = 0.94f))
            .border(1.dp, NG.Line, shape)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(NG.Cyan.copy(alpha = 0.15f))
                    .border(1.dp, NG.Cyan.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.CleaningServices, null, tint = NG.Cyan, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text("کش و حافظهٔ گوشی", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                Text(
                    when {
                        state.loadingStorage -> "در حال اسکن کش برنامه‌ها…"
                        cache > 0L -> "کش قابل پاک‌سازی: ${bytesText(cache)}"
                        state.storage.isEmpty() -> "برای دیدن کش برنامه‌ها اسکن کنید"
                        else -> "کش برنامه‌ها: ${bytesText(cache)}"
                    },
                    fontSize = 11.sp, color = NG.Muted
                )
            }
            MiniButton("تازه‌سازی", Icons.Rounded.Refresh, NG.Teal) { state.loadStorage(scope) }
        }
        if (info.total > 0L) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$usedPct٪", fontSize = 24.sp, fontWeight = FontWeight.Black, color = NG.Text)
                Spacer(Modifier.width(6.dp))
                Text(
                    "فضای استفاده‌شده • ${bytesText(info.used)} از ${bytesText(info.total)}",
                    fontSize = 11.sp, color = NG.Muted, modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            NgProgress(usedPct, 9.dp)
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = if (cache > 0L) "پاک‌سازی کش (${bytesText(cache)})" else "باز کردن پاک‌ساز",
            icon = Icons.Rounded.AutoDelete,
            modifier = Modifier.fillMaxWidth()
        ) { state.sub = MoreSub.Cleaner }
    }
}

/** دسترسی سریع: کاشی‌های گرد به سبک میان‌برهای گوشی */
@Composable
fun QuickTiles(state: AppState, scope: CoroutineScope, onToggleVpn: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val toggleRef = rememberUpdatedState(onToggleVpn)
    val vpnOn = state.vpnOn
    val tiles = remember(vpnOn, scope, ctx) {
        listOf(
        QuickTileData("اسکن سریع", "همهٔ برنامه‌ها", Icons.Rounded.Bolt, NG.Teal) { state.scanAll(scope) },
        QuickTileData("پاک‌سازی کش", "حافظه و کش", Icons.Rounded.CleaningServices, NG.Cyan) { state.sub = MoreSub.Cleaner },
        QuickTileData("افزایش سرعت رم", "بستن برنامه‌های پس‌زمینه", Icons.Rounded.Memory, NG.Violet) { state.sub = MoreSub.Ram },
        QuickTileData(
            if (vpnOn) "پایش روشن" else "پایش شبکه",
            if (vpnOn) "برای خاموش‌کردن بزنید" else "ردیاب و فایروال",
            Icons.Rounded.VpnLock,
            if (vpnOn) NG.Ok else NG.Blue
        ) { toggleRef.value() },
        QuickTileData("کنترل برنامه‌ها", "اینترنت و مجوز", Icons.Rounded.AdminPanelSettings, NG.Violet) { state.sub = MoreSub.Control },
        QuickTileData("مصرف باتری", "کدام برنامه", Icons.Rounded.BatteryChargingFull, NG.Ok) { state.sub = MoreSub.Battery },
        QuickTileData("مصرف اینترنت", "داده و وای‌فای", Icons.Rounded.DataUsage, NG.Blue) { state.sub = MoreSub.Internet },
        QuickTileData("بستن مجوزها", "فهرست خود برنامه‌ها", Icons.Rounded.Tune, NG.Amber) {
            SpecialAccess.openSettings(ctx, "apps")
        },
        QuickTileData("دسترس‌پذیری", "خطرناک‌ترین دسترسی", Icons.Rounded.Accessibility, NG.Danger) {
            SpecialAccess.openSettings(ctx, "accessibility")
        },
        QuickTileData("دسترسی اعلان", "خواندن اعلان‌ها", Icons.Rounded.NotificationsActive, NG.Amber) {
            SpecialAccess.openSettings(ctx, "notification")
        },
        QuickTileData("مصرف داده", "دسترسی شمارش", Icons.Rounded.QueryStats, NG.Cyan) {
            SpecialAccess.openSettings(ctx, "usage")
        },
        QuickTileData("راهنمای مجوزها", "چه چیزی لازم است", Icons.Rounded.FactCheck, NG.Violet) { state.sub = MoreSub.Permissions },
        QuickTileData("نمایش روی برنامه", "پنجرهٔ روی صفحه", Icons.Rounded.Layers, NG.Teal) {
            SpecialAccess.openSettings(ctx, "overlay")
        }
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { t ->
                    QuickTile(t, Modifier.weight(1f))
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

data class QuickTileData(
    val title: String,
    val desc: String,
    val icon: ImageVector,
    val tone: Color,
    val onClick: () -> Unit
)

@Composable
private fun QuickTile(t: QuickTileData, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .background(NG.Surface2.copy(alpha = 0.94f))
            .border(1.dp, NG.Line, shape)
            .clickable { t.onClick() }
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(t.tone.copy(alpha = 0.16f))
                .border(1.dp, t.tone.copy(alpha = 0.34f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(t.icon, null, tint = t.tone, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.height(7.dp))
        Text(
            t.title, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = NG.Text,
            textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(
            t.desc, fontSize = 9.5.sp, color = NG.Muted,
            textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ChangeRow(c: Change) {
    val tone = when (c.kind) {
        "perm_added", "special_added", "app_new" -> NG.Amber
        "perm_removed", "special_removed", "app_removed" -> NG.Ok
        else -> NG.Cyan
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Dot(tone, 8.dp)
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(c.label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text, maxLines = 1)
            Text(c.detail, fontSize = 11.5.sp, color = NG.Muted, maxLines = 2)
        }
        Text(timeAgo(c.ts), fontSize = 10.sp, color = NG.Faint)
    }
}
