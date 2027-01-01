package ir.ashkar.app.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.ashkar.app.core.AppControl
import ir.ashkar.app.core.DnsEntry
import ir.ashkar.app.core.DnsLog
import ir.ashkar.app.core.Prefs
import ir.ashkar.app.core.SpecialAccess
import ir.ashkar.app.net.AshkarVpnService
import kotlinx.coroutines.CoroutineScope

@Composable
fun NetworkScreen(state: AppState, scope: CoroutineScope, onToggleVpn: () -> Unit) {
    val ctx = LocalContext.current
    var blockTrackers by remember { mutableStateOf(Prefs.blockTrackers) }
    var dnsOnlyBlocked by remember { mutableStateOf(false) }
    var blockedNow by remember { mutableStateOf(AppControl.blockedApps()) }

    LaunchedEffect(state.tab) {
        if (state.scan != null) state.loadNet(scope)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "شبکه",
                subtitle = "پایش DNS و مصرف دادهٔ برنامه‌ها"
            ) {
                MiniButton("تازه‌سازی", Icons.Rounded.Refresh, NG.Teal) {
                    state.refreshDns()
                    state.loadNet(scope)
                }
            }
        }

        item {
            NgCard(title = "پایشگر شبکهٔ آشکار", icon = Icons.Rounded.VpnLock, big = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (state.vpnOn) "فعال است" else "خاموش است",
                            fontSize = 17.sp, fontWeight = FontWeight.Bold,
                            color = if (state.vpnOn) NG.Ok else NG.Muted
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "پرس‌وجوهای DNS برنامه‌ها روی خود گوشی ثبت می‌شوند و دامنه‌های ردیاب مسدود می‌شوند. هیچ داده‌ای به سرور بیرونی فرستاده نمی‌شود.",
                            fontSize = 11.5.sp, color = NG.Muted
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    GlassSwitch(checked = state.vpnOn) { onToggleVpn() }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("مسدودکردن دامنه‌های ردیاب و تبلیغاتی", fontSize = 12.5.sp, color = NG.Text)
                        Text("فهرست داخلی از دامنه‌های شناخته‌شده", fontSize = 10.5.sp, color = NG.Faint)
                    }
                    GlassSwitch(checked = blockTrackers) {
                        blockTrackers = it
                        Prefs.blockTrackers = it
                        state.message = if (it) "مسدودسازی ردیاب‌ها روشن شد" else "مسدودسازی ردیاب‌ها خاموش شد"
                    }
                }
                Spacer(Modifier.height(10.dp))
                HLine()
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Info, null, tint = NG.Faint, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "پایش شبکه فقط پرس‌وجوهای DNS را می‌بیند؛ محتوای رمزنگاری‌شدهٔ سایت‌ها خوانده نمی‌شود.",
                        fontSize = 10.5.sp, color = NG.Faint, modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            NgCard(title = "قطع اینترنت برنامه‌ها", icon = Icons.Rounded.WifiTetheringOff) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                blockedNow.isEmpty() -> "هیچ برنامه‌ای مسدود نشده"
                                state.vpnOn -> "${blockedNow.size} برنامه بدون اینترنت است"
                                else -> "${blockedNow.size} برنامه انتخاب شده — فایروال خاموش است"
                            },
                            fontSize = 13.5.sp, fontWeight = FontWeight.Bold,
                            color = if (blockedNow.isNotEmpty() && state.vpnOn) NG.Ok else NG.Text
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "هر برنامه‌ای را که انتخاب کنی، بدون روت از اینترنت و وای‌فای قطع می‌شود؛ بقیهٔ برنامه‌ها مثل همیشه به اینترنت دسترسی دارند.",
                            fontSize = 11.sp, color = NG.Muted
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        faNumN(blockedNow.size.toString()),
                        fontSize = 26.sp, fontWeight = FontWeight.Black,
                        color = if (blockedNow.isNotEmpty()) NG.Danger else NG.Faint
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(
                        text = "انتخاب برنامه‌ها",
                        icon = Icons.Rounded.AdminPanelSettings,
                        modifier = Modifier.weight(1f)
                    ) {
                        state.sub = MoreSub.Control
                    }
                    if (blockedNow.isNotEmpty() && !state.vpnOn) {
                        PrimaryButton(
                            text = "روشن‌کردن فایروال",
                            icon = Icons.Rounded.VpnKey,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (AshkarVpnService.isActive()) AshkarVpnService.reload(ctx) else onToggleVpn()
                        }
                    } else if (blockedNow.isNotEmpty() && state.vpnOn) {
                        GhostButton(
                            text = "خاموش‌کردن",
                            icon = Icons.Rounded.WifiOff,
                            modifier = Modifier.weight(1f)
                        ) {
                            onToggleVpn()
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Info, null, tint = NG.Faint, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "حداکثر ۳۰ برنامه هم‌زمان قابل قطع است. تا وقتی فایروال روشن است، پایش DNS موقتاً متوقف می‌ماند.",
                        fontSize = 10.sp, color = NG.Faint, modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(
                    label = "دریافتی از روشن شدن",
                    value = bytesText(state.totals.rx),
                    icon = Icons.Rounded.Download,
                    tone = NG.Cyan,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    label = "ارسالی از روشن شدن",
                    value = bytesText(state.totals.tx),
                    icon = Icons.Rounded.Upload,
                    tone = NG.Violet,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        item {
            NgCard(title = "مصرف دادهٔ برنامه‌ها", icon = Icons.Rounded.BarChart) {
                val days = listOf(1 to "۲۴ ساعت", 7 to "۷ روز", 30 to "۳۰ روز")
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    days.forEach { (d, label) ->
                        SelectChip(label, state.netDays == d) {
                            state.netDays = d
                            state.loadNet(scope)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (!SpecialAccess.hasUsageAccess(ctx)) {
                    Text(
                        "برای دیدن مصرف دادهٔ هر برنامه، دسترسی «آمار استفاده» لازم است.",
                        fontSize = 12.sp, color = NG.Muted
                    )
                    Spacer(Modifier.height(8.dp))
                    GhostButton(
                        text = "فعال کردن آمار استفاده",
                        icon = Icons.Rounded.Settings,
                        modifier = Modifier.fillMaxWidth()
                    ) { SpecialAccess.openSettings(ctx, "usage") }
                } else if (state.loadingNet) {
                    Text("در حال محاسبهٔ مصرف داده…", fontSize = 12.sp, color = NG.Muted)
                } else if (state.netApps.isEmpty()) {
                    Text("در این بازه مصرف داده‌ای ثبت نشده است", fontSize = 12.sp, color = NG.Muted)
                } else {
                    state.netApps.take(15).forEach { n ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    n.label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                                    color = NG.Text, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "وای‌فای ${bytesText(n.wifiRx + n.wifiTx)} • همراه ${bytesText(n.mobileRx + n.mobileTx)}",
                                    fontSize = 10.5.sp, color = NG.Faint
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                bytesText(n.total), fontSize = 12.sp,
                                fontWeight = FontWeight.Bold, color = NG.Cyan
                            )
                        }
                    }
                    if (state.netApps.size > 15) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "و ${state.netApps.size - 15} برنامهٔ دیگر با مصرف کمتر",
                            fontSize = 10.5.sp, color = NG.Faint
                        )
                    }
                }
            }
        }

        item {
            NgCard(
                title = "پرس‌وجوهای DNS اخیر",
                icon = Icons.Rounded.Dns,
                action = {
                    MiniButton("بازنشانی", Icons.Rounded.DeleteSweep, NG.Muted) {
                        DnsLog.clear()
                        state.refreshDns()
                    }
                }
            ) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    SelectChip("همه", !dnsOnlyBlocked) { dnsOnlyBlocked = false }
                    SelectChip("مسدودشده", dnsOnlyBlocked) { dnsOnlyBlocked = true }
                }
                Spacer(Modifier.height(8.dp))
                val list: List<DnsEntry> =
                    if (dnsOnlyBlocked) state.dns.filter { it.blocked } else state.dns
                if (!state.vpnOn && state.dns.isEmpty()) {
                    Text(
                        "پایش شبکه خاموش است؛ با روشن کردن آن، پرس‌وجوهای DNS اینجا ثبت می‌شوند.",
                        fontSize = 12.sp, color = NG.Muted
                    )
                } else if (list.isEmpty()) {
                    Text(
                        if (dnsOnlyBlocked) "هنوز دامنهٔ مسدودشده‌ای ثبت نشده" else "هنوز پرس‌وجویی ثبت نشده",
                        fontSize = 12.sp, color = NG.Muted
                    )
                } else {
                    list.take(60).forEach { e -> DnsRow(e) }
                    if (list.size > 60) {
                        Text(
                            "و ${list.size - 60} مورد قدیمی‌تر در گزارش",
                            fontSize = 10.5.sp, color = NG.Faint, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DnsRow(e: DnsEntry) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusChip(
            text = if (e.blocked) "مسدود" else "عبور",
            tone = if (e.blocked) NG.Danger else NG.Ok,
            compact = true
        )
        Spacer(Modifier.width(8.dp))
        Text(
            e.host, fontSize = 12.sp, color = NG.Text,
            modifier = Modifier.weight(1f),
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(6.dp))
        Text(timeAgo(e.ts), fontSize = 10.sp, color = NG.Faint)
    }
}

private fun faNumN(s: String): String =
    s.map { if (it in '0'..'9') (it.code + 0x660 - '0'.code).toChar() else it }.joinToString("")
