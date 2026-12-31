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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.ashkar.app.core.Change
import ir.ashkar.app.core.DeviceIntegrity
import ir.ashkar.app.core.SnapshotStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "آشکار",
                subtitle = "هر چه در گوشی پنهان است، می‌بینم"
            ) {
                MiniButton(
                    text = if (state.scanning) "در حال اسکن…" else "اسکن دوباره",
                    icon = Icons.Rounded.Refresh,
                    tint = NG.Teal
                ) { state.scanAll(scope) }
            }
        }

        if (state.message != null) {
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

        item {
            ScoreCard(state)
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(
                    label = "برنامه‌های خطرناک",
                    value = "${state.riskyCount}",
                    foot = "امتیاز ریسک ۵۰ به بالا",
                    icon = Icons.Rounded.Warning,
                    tone = if (state.riskyCount > 0) NG.Danger else NG.Ok,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    label = "مشکوک یا پنهان",
                    value = "${state.suspiciousCount}",
                    foot = "${state.hiddenCount} برنامه بدون آیکون",
                    icon = Icons.Rounded.VisibilityOff,
                    tone = if (state.suspiciousCount > 0) NG.Amber else NG.Ok,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val bad = state.integrity.count { !it.ok }
                MetricCard(
                    label = "سلامت دستگاه",
                    value = "${state.integrity.size - bad}/${state.integrity.size}",
                    foot = if (bad == 0) "همه چیز مرتب است" else "$bad مورد نیاز به بررسی",
                    icon = Icons.Rounded.HealthAndSafety,
                    tone = if (bad == 0) NG.Ok else NG.Amber,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    label = "کل برنامه‌ها",
                    value = "${scan?.apps?.size ?: 0}",
                    foot = "آخرین اسکن: ${timeAgo(state.lastScan)}",
                    icon = Icons.Rounded.Apps,
                    tone = NG.Blue,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }

        item {
            NgCard(title = "اقدام‌های سریع", icon = Icons.Rounded.Bolt) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(
                        text = if (state.vpnOn) "پایش شبکه روشن است" else "روشن کردن پایش شبکه",
                        icon = Icons.Rounded.VpnLock,
                        modifier = Modifier.weight(1f)
                    ) { onToggleVpn() }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton(
                        text = "ثبت وضعیت و بررسی تغییرها",
                        icon = Icons.Rounded.PhotoCamera,
                        modifier = Modifier.weight(1f)
                    ) {
                        state.scanAll(scope, record = true)
                        state.message = "وضعیت تازه ثبت شد؛ تغییرها در بخش تاریخچه دیده می‌شود"
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton(
                        text = "پاک‌ساز",
                        icon = Icons.Rounded.CleaningServices,
                        modifier = Modifier.weight(1f)
                    ) { state.sub = MoreSub.Cleaner }
                    GhostButton(
                        text = "تاریخچه",
                        icon = Icons.Rounded.History,
                        modifier = Modifier.weight(1f)
                    ) { state.sub = MoreSub.History }
                }
            }
        }

        item {
            NgCard(title = "گزارش هفتگی", icon = Icons.Rounded.DateRange) {
                Text(
                    SnapshotStore.weeklySummary(),
                    fontSize = 13.sp,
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

        val risky = scan?.apps?.filter { it.isRisky }?.take(4).orEmpty()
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
            items(integ, key = { it.title }) { it ->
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
                            Text(it.detail, fontSize = 11.5.sp, color = NG.Muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScoreCard(state: AppState) {
    val shape = RoundedCornerShape(24.dp)
    val tone = state.scoreTone
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(tone.copy(alpha = 0.22f), NG.Surface2.copy(alpha = 0.92f), NG.Surface.copy(alpha = 0.9f))
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(listOf(tone.copy(alpha = 0.55f), NG.Line)),
                shape
            )
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("امتیاز امنیتی گوشی", fontSize = 12.5.sp, color = NG.Muted, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        if (state.scan == null) "—" else "${state.score}",
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Bold,
                        color = NG.Text
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "از ۱۰۰",
                        fontSize = 12.sp,
                        color = NG.Muted,
                        modifier = Modifier.padding(bottom = 9.dp)
                    )
                }
                StatusChip(
                    text = if (state.scan == null) "در حال بررسی" else state.scoreLabel,
                    tone = if (state.scan == null) NG.Muted else tone,
                    icon = Icons.Rounded.Security
                )
            }
            if (state.scanning) {
                androidx.compose.material3.CircularProgressIndicator(
                    color = NG.Teal,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(38.dp)
                )
            } else {
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(tone.copy(alpha = 0.16f))
                        .border(1.dp, tone.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Shield, null, tint = tone, modifier = Modifier.size(32.dp))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        NgProgress(percent = 100 - state.score, height = 10.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            "هر چه نوار پرتر باشد، ریسک بیشتری در گوشی دیده شده است",
            fontSize = 10.5.sp,
            color = NG.Faint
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
