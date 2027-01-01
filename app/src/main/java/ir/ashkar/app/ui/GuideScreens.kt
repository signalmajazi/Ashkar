package ir.ashkar.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.ashkar.app.core.AppControl
import ir.ashkar.app.core.Prefs
import ir.ashkar.app.core.SpecialAccess
import ir.ashkar.app.net.AshkarVpnService
import kotlinx.coroutines.CoroutineScope

/** وضعیت یک مجوز مورد نیاز آشکار */
data class PermNeed(
    val key: String,
    val title: String,
    val why: String,
    val icon: ImageVector,
    val tone: Color,
    val granted: Boolean
)

fun permNeeds(ctx: Context, vpnOn: Boolean): List<PermNeed> {
    val usage = try { SpecialAccess.hasUsageAccess(ctx) } catch (_: Exception) { false }
    val allFiles = if (Build.VERSION.SDK_INT >= 30) {
        try { Environment.isExternalStorageManager() } catch (_: Exception) { false }
    } else true
    val notif = androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()
    val battery = try {
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(ctx.packageName)
    } catch (_: Exception) { false }
    val admin = AppControl.isAdminActive(ctx)
    val install = try {
        if (Build.VERSION.SDK_INT >= 26) ctx.packageManager.canRequestPackageInstalls() else true
    } catch (_: Exception) { false }

    return listOf(
        PermNeed("usage", "آمار استفاده از برنامه‌ها", "برای دیدن حافظه، مصرف اینترنت و تغییرهای برنامه‌ها", Icons.Rounded.BarChart, NG.Teal, usage),
        PermNeed("all_files", "دسترسی به همهٔ فایل‌ها", "برای اسکن سریع و دقیق کش و حافظهٔ گوشی", Icons.Rounded.Folder, NG.Cyan, allFiles),
        PermNeed("notif", "اجازهٔ اعلان", "برای نمایش هشدارها و اینکه پایش در پس‌زمینه زنده بماند", Icons.Rounded.Notifications, NG.Amber, notif),
        PermNeed("vpn", "پایش شبکه (VPN محلی)", "برای دیدن دامنه‌ها، مسدودکردن ردیاب‌ها و قطع اینترنت برنامه‌ها", Icons.Rounded.VpnKey, NG.Ok, vpnOn),
        PermNeed("battery", "معاف از بهینه‌سازی باتری", "تا پایش و اسکن پس‌زمینه توسط گوشی متوقف نشود", Icons.Rounded.BatteryFull, NG.Amber, battery),
        PermNeed("admin", "مدیر دستگاه", "برای برداشتن/دوباره دادن مجوزها، تعلیق و قفل حذف برنامه‌ها (اختیاری)", Icons.Rounded.AdminPanelSettings, NG.Violet, admin),
        PermNeed("install", "نصب به‌روزرسانی", "برای نصب نسخهٔ جدید از داخل خود برنامه", Icons.Rounded.SystemUpdate, NG.Teal, install)
    )
}

/** باز کردن صفحهٔ تنظیمات مربوط به هر مجوز */
fun openPermSettings(ctx: Context, key: String) {
    try {
        val i: android.content.Intent? = when (key) {
            "all_files" -> if (Build.VERSION.SDK_INT >= 30) {
                android.content.Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + ctx.packageName)
                )
            } else {
                android.content.Intent(
                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:" + ctx.packageName)
                )
            }
            "notif" -> android.content.Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            "vpn" -> android.content.Intent(Settings.ACTION_VPN_SETTINGS)
            "install" -> android.content.Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + ctx.packageName)
            )
            else -> null
        }
        if (i != null) {
            ctx.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } else {
            SpecialAccess.openSettings(ctx, key)
        }
    } catch (_: Exception) {
        SpecialAccess.openSettings(ctx, key)
    }
}

@Composable
private fun PermCard(
    need: PermNeed,
    actionLabel: String,
    onAction: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(shape)
            .background(NG.Surface2.copy(alpha = 0.94f))
            .border(1.dp, if (need.granted) NG.Ok.copy(alpha = 0.4f) else NG.Line, shape)
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(need.tone.copy(alpha = 0.15f))
                .border(1.dp, need.tone.copy(alpha = 0.32f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(need.icon, contentDescription = null, tint = need.tone, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(need.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NG.Text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Icon(
                    if (need.granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (need.granted) NG.Ok else NG.Muted,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(need.why, fontSize = 11.sp, color = NG.Muted)
            if (!need.granted) {
                Spacer(Modifier.height(8.dp))
                MiniButton(actionLabel, Icons.Rounded.OpenInNew, need.tone) { onAction() }
            }
        }
    }
}

/** صفحهٔ «راهنمای مجوزها» در بخش بیشتر */
@Composable
fun PermissionGuideScreen(state: AppState, onToggleVpn: () -> Unit) {
    val ctx = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    val vpn = remember(state.vpnOn, refresh, state.resumeTick) { AshkarVpnService.isActive() || state.vpnOn }
    val needs = remember(state.vpnOn, refresh, state.resumeTick) { permNeeds(ctx, vpn) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "راهنمای مجوزها",
                subtitle = "هر مجوز برای چه کاری است و چطور فعال می‌شود",
                onBack = { state.sub = MoreSub.None }
            ) {
                MiniButton("بررسی", Icons.Rounded.Refresh, NG.Teal) { refresh++ }
            }
        }
        item {
            Text(
                "آشکار برای کار کامل به این دسترسی‌ها نیاز دارد. هر مورد فقط برای همان کاری است که نوشته شده و چیزی از گوشی به اینترنت فرستاده نمی‌شود.",
                fontSize = 11.5.sp, color = NG.Muted
            )
            Spacer(Modifier.height(10.dp))
        }
        items(needs.size) { idx ->
            val n = needs[idx]
            PermCard(
                need = n,
                actionLabel = when (n.key) {
                    "notif" -> "اجازهٔ اعلان"
                    "vpn" -> if (state.vpnOn) "بررسی VPN" else "روشن‌کردن پایش"
                    else -> "فعال‌سازی"
                }
            ) {
                when (n.key) {
                    "notif" -> state.askNotifications()
                    "vpn" -> {
                        onToggleVpn()
                        refresh++
                    }
                    else -> openPermSettings(ctx, n.key)
                }
            }
        }
    }
}

/** راهنمای اولیه؛ اولین بار که برنامه باز می‌شود نمایش داده می‌شود */
@Composable
fun OnboardingScreen(state: AppState, onToggleVpn: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    var step by remember { mutableStateOf(0) }
    val needs = remember(state.vpnOn, refresh, state.resumeTick) { permNeeds(ctx, state.vpnOn) }

    Box(
        Modifier
            .fillMaxSize()
            .background(NG.Bg)
            .systemBarsPadding()
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 16.dp)
        ) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .size(74.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(NG.Teal.copy(alpha = 0.16f))
                            .border(1.dp, NG.Teal.copy(alpha = 0.4f), RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Shield, null, tint = NG.Teal, modifier = Modifier.size(38.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("به آشکار خوش آمدید", fontSize = 20.sp, fontWeight = FontWeight.Black, color = NG.Text)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "برای اینکه آشکار همه چیز را ببیند و درست کار کند، این مجوزها را فعال کنید. هر کدام را جدا توضیح داده‌ایم.",
                        fontSize = 12.sp, color = NG.Muted, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
            items(needs.size) { idx ->
                val n = needs[idx]
                PermCard(
                    need = n,
                    actionLabel = when (n.key) {
                        "notif" -> "اجازهٔ اعلان"
                        "vpn" -> if (state.vpnOn) "بررسی VPN" else "روشن‌کردن پایش"
                        else -> "فعال‌سازی"
                    }
                ) {
                    when (n.key) {
                        "notif" -> state.askNotifications()
                        "vpn" -> { onToggleVpn(); refresh++ }
                        else -> openPermSettings(ctx, n.key)
                    }
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                PrimaryButton(
                    text = "شروع استفاده از آشکار",
                    icon = Icons.Rounded.Check,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Prefs.onboardingDone = true
                    state.showOnboarding = false
                    onDone()
                }
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = "رد کردن و ورود به برنامه",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Prefs.onboardingDone = true
                    state.showOnboarding = false
                    onDone()
                }
            }
        }
    }
}