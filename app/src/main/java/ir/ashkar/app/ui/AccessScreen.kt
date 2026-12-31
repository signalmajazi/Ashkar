package ir.ashkar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.ashkar.app.core.AccessItem
import ir.ashkar.app.core.AppEntry
import ir.ashkar.app.core.PermLabels
import ir.ashkar.app.core.SpecialAccess
import kotlinx.coroutines.CoroutineScope

private fun levelTone(level: Int): Color = when (level) {
    3 -> NG.Danger
    2 -> NG.Amber
    1 -> NG.Cyan
    else -> NG.Ok
}

private fun levelText(level: Int): String = when (level) {
    3 -> "پرخطر"
    2 -> "هشدار"
    1 -> "اطلاع"
    else -> "بی‌خطر"
}

@Composable
fun AccessScreen(state: AppState, scope: CoroutineScope) {
    val ctx = LocalContext.current
    val scan = state.scan
    var view by remember { mutableStateOf("special") }
    val labelOf = remember(scan) {
        scan?.apps?.associate { it.pkg to it.label } ?: emptyMap()
    }
    val items = remember(scan) {
        if (scan == null) emptyList()
        else SpecialAccess.build(ctx, scan.sets, scan.packages)
    }
    val dangerous = remember(scan) {
        if (scan == null) emptyList()
        else {
            val map = mutableMapOf<String, MutableList<AppEntry>>()
            for (a in scan.apps) {
                for (p in a.dangerous) {
                    map.getOrPut(p) { mutableListOf() }.add(a)
                }
            }
            map.entries.sortedByDescending { it.value.size }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "دسترسی‌ها",
                subtitle = if (scan == null) "در حال بررسی…" else "دسترسی‌های ویژه و مجوزهای برنامه‌ها"
            ) {
                MiniButton("اسکن", Icons.Rounded.Refresh, NG.Teal) { state.scanAll(scope) }
            }
        }
        item {
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectChip("دسترسی‌های ویژه", view == "special") { view = "special" }
                SelectChip("ماتریس مجوزها", view == "matrix") { view = "matrix" }
            }
        }

        if (scan == null) {
            item { EmptyBox("در حال بررسی دسترسی‌های گوشی…") }
        } else if (view == "special") {
            if (items.isEmpty()) {
                item { EmptyBox("دسترسی ویژه‌ای پیدا نشد") }
            }
            items(items, key = { it.key }) { it ->
                SpecialCard(it, labelOf) { pkg ->
                    state.selected = scan.apps.firstOrNull { a -> a.pkg == pkg }
                }
            }
        } else {
            if (dangerous.isEmpty()) {
                item { EmptyBox("هیچ برنامه‌ای مجوز حساس درخواست نکرده است") }
            }
            items(dangerous, key = { it.key }) { (perm, apps) ->
                var open by remember(perm) { mutableStateOf(false) }
                val shape = RoundedCornerShape(18.dp)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(shape)
                        .background(
                            Brush.linearGradient(listOf(NG.Surface2.copy(alpha = 0.94f), NG.Surface.copy(alpha = 0.88f)))
                        )
                        .border(1.dp, NG.Line, shape)
                        .clickable { open = !open }
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(NG.Amber.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Lock, null, tint = NG.Amber, modifier = Modifier.size(17.dp))
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                PermLabels.label(perm), fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold, color = NG.Text,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${apps.size} برنامه این مجوز را دارند",
                                fontSize = 11.sp, color = NG.Muted
                            )
                        }
                        Icon(
                            if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (open) "بستن" else "باز کردن",
                            tint = NG.Muted,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    if (open) {
                        Spacer(Modifier.height(8.dp))
                        apps.take(40).forEach { a ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { state.selected = a }
                                    .padding(vertical = 5.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Dot(if (a.risk >= 50) NG.Danger else NG.Cyan, 7.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    a.label, fontSize = 12.5.sp, color = NG.Text,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text("ریسک ${a.risk}", fontSize = 10.5.sp, color = NG.Faint)
                            }
                        }
                        if (apps.size > 40) {
                            Text(
                                "و ${apps.size - 40} برنامهٔ دیگر", fontSize = 10.5.sp, color = NG.Faint
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecialCard(item: AccessItem, labelOf: Map<String, String>, onApp: (String) -> Unit) {
    val ctx = LocalContext.current
    val tone = levelTone(item.level)
    NgCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tone.copy(alpha = 0.15f))
                    .border(1.dp, tone.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    when (item.key) {
                        "accessibility" -> Icons.Rounded.Accessibility
                        "notification" -> Icons.Rounded.NotificationsActive
                        "admin" -> Icons.Rounded.Security
                        "overlay" -> Icons.Rounded.Layers
                        "install" -> Icons.Rounded.Download
                        "usage" -> Icons.Rounded.BarChart
                        "battery" -> Icons.Rounded.BatteryFull
                        "vpn" -> Icons.Rounded.VpnLock
                        "default_sms", "dialer" -> Icons.Rounded.Phone
                        "input" -> Icons.Rounded.Keyboard
                        else -> Icons.Rounded.Key
                    },
                    contentDescription = null,
                    tint = tone,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                Text(item.desc, fontSize = 11.sp, color = NG.Muted, maxLines = 2)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip(text = levelText(item.level), tone = tone, compact = true)
            Spacer(Modifier.width(7.dp))
            Text(
                if (item.packages.isEmpty()) "هیچ برنامه‌ای" else "${item.packages.size} مورد",
                fontSize = 11.sp, color = NG.Faint, modifier = Modifier.weight(1f)
            )
            if (item.settingsAction != null) {
                MiniButton("تنظیمات گوشی", Icons.Rounded.Settings, NG.Teal) {
                    item.settingsAction?.let { SpecialAccess.openSettings(ctx, it) }
                }
            }
        }
        if (item.packages.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            HLine()
            Spacer(Modifier.height(8.dp))
            item.packages.take(12).forEach { pkg ->
                val label = if (pkg == "vpn") "VPN فعال" else labelOf[pkg] ?: pkg
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(enabled = pkg != "vpn") { onApp(pkg) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Dot(tone, 6.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        label, fontSize = 12.sp, color = NG.Text,
                        modifier = Modifier.weight(1f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    if (pkg != "vpn") {
                        Text("جزئیات", fontSize = 10.sp, color = NG.Faint)
                    }
                }
            }
            if (item.packages.size > 12) {
                Text(
                    "و ${item.packages.size - 12} مورد دیگر",
                    fontSize = 10.5.sp, color = NG.Faint, modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}