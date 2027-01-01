package ir.ashkar.app.ui

import android.app.admin.DevicePolicyManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.ashkar.app.core.AppControl
import ir.ashkar.app.core.AppEntry
import ir.ashkar.app.core.PermLabels
import ir.ashkar.app.core.SpecialAccess
import ir.ashkar.app.net.AshkarVpnService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** کنترل برنامه‌های دیگر: فایروال اینترنت، تعلیق، مخفی‌سازی، قفل حذف و مجوزها */
@Composable
fun ControlScreen(state: AppState, scope: CoroutineScope, onStartVpn: () -> Unit = {}) {
    val ctx = LocalContext.current
    var owner by remember { mutableStateOf(AppControl.isDeviceOwner(ctx)) }
    var admin by remember { mutableStateOf(AppControl.isAdminActive(ctx)) }
    var query by remember { mutableStateOf("") }
    var blocked by remember { mutableStateOf(AppControl.blockedApps()) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var vpnOn by remember { mutableStateOf(AshkarVpnService.running) }

    LaunchedEffect(Unit) {
        while (true) {
            vpnOn = AshkarVpnService.running
            delay(1500)
        }
    }

    val allApps = state.scan?.apps ?: emptyList()
    val apps = remember(allApps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allApps
        else allApps.filter { it.label.lowercase().contains(q) || it.pkg.lowercase().contains(q) }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "کنترل برنامه‌ها",
                subtitle = "محدودکردن اینترنت، مجوزها و اعلان‌های برنامه‌های دیگر",
                onBack = { state.sub = MoreSub.None }
            ) {
                MiniButton("تازه‌سازی", Icons.Rounded.Refresh, NG.Teal) {
                    admin = AppControl.isAdminActive(ctx)
                    owner = AppControl.isDeviceOwner(ctx)
                    vpnOn = AshkarVpnService.running
                }
            }
        }

        item {
            NgCard(title = "وضعیت کنترل", icon = Icons.Rounded.AdminPanelSettings) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(if (owner) NG.Ok else NG.Amber)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (owner) "آشکار مدیر دستگاه است — کنترل کامل فعال"
                        else "کنترل محدود — مدیر دستگاه فعال نیست",
                        fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "قطع اینترنت برنامه‌ها و قفل حذف با فایروال VPN همیشه کار می‌کند. برای برداشتن/دوباره دادن مجوزها، تعلیق، مخفی‌سازی و کنترل اعلان‌ها آشکار باید «مدیر دستگاه» باشد.",
                    fontSize = 11.5.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                if (!admin) {
                    GhostButton(
                        text = "فعال‌کردن مدیر دستگاه",
                        icon = Icons.Rounded.Shield,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        try {
                            val i = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, AppControl.admin(ctx))
                                .putExtra(
                                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                    "برای کنترل مجوز، اعلان و تعلیق برنامه‌های دیگر"
                                )
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            ctx.startActivity(i)
                        } catch (_: Exception) {
                            SpecialAccess.openSettings(ctx, "admin")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Text("برای کنترل کامل (برداشتن/دوباره دادن مجوزها) این دستور را یک‌بار با ADB روی گوشی اجرا کنید:", fontSize = 11.sp, color = NG.Muted)
                Spacer(Modifier.height(6.dp))
                val cmd = remember { AppControl.ownerCommand(ctx) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        cmd, fontSize = 10.sp, color = NG.Teal,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    MiniButton("کپی", Icons.Rounded.ContentCopy, NG.Teal) {
                        try {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("ashkar", cmd))
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        }

        item {
            NgCard(title = "فایروال اینترنت", icon = Icons.Rounded.WifiTetheringOff) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(if (vpnOn && blocked.isNotEmpty()) NG.Ok else NG.Muted)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            blocked.isEmpty() -> "هیچ برنامه‌ای مسدود نشده"
                            vpnOn -> "${blocked.size} برنامه از اینترنت مسدود است"
                            else -> "${blocked.size} برنامه انتخاب شده — VPN روشن نیست"
                        },
                        fontSize = 12.5.sp, color = NG.Text, fontWeight = FontWeight.Bold
                    )
                }
                if (blocked.isNotEmpty() && !vpnOn) {
                    Spacer(Modifier.height(8.dp))
                    GhostButton(
                        text = "روشن‌کردن فایروال",
                        icon = Icons.Rounded.VpnKey,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (AshkarVpnService.running) AshkarVpnService.reload(ctx) else onStartVpn()
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("اگر پنجرهٔ اجازهٔ VPN آمد تأیید کنید.", fontSize = 11.sp, color = NG.Muted)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "تا وقتی فایروال روشن است، پایش DNS موقتاً متوقف می‌ماند و بعد از برداشتن برنامه‌ها دوباره خودکار برمی‌گردد.",
                        fontSize = 10.5.sp, color = NG.Muted
                    )
                }
            }
        }

        item {
            NgTextField(
                value = query, onValueChange = { query = it },
                placeholder = "جست‌وجوی برنامه…", icon = Icons.Rounded.Search
            )
            Spacer(Modifier.height(8.dp))
        }

        if (apps.isEmpty()) {
            item { EmptyBox("برنامه‌ای پیدا نشد. اول یک اسکن بگیرید.") }
        }

        items(apps, key = { it.pkg }) { app ->
            ControlAppRow(
                app = app,
                blocked = blocked.contains(app.pkg),
                expanded = expanded == app.pkg,
                onToggleExpand = { expanded = if (expanded == app.pkg) null else app.pkg },
                owner = owner,
                onBlock = { want ->
                    blocked = AppControl.setInternetBlocked(ctx, app.pkg, want)
                    vpnOn = try {
                        if (AshkarVpnService.running) AshkarVpnService.reload(ctx)
                        AshkarVpnService.running
                    } catch (_: Exception) {
                        AshkarVpnService.running
                    }
                }
            )
        }
    }
}

@Composable
private fun ControlAppRow(
    app: AppEntry,
    blocked: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    owner: Boolean,
    onBlock: (Boolean) -> Unit
) {
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    var suspended by remember(app.pkg) { mutableStateOf(AppControl.isSuspended(ctx, app.pkg)) }
    var hidden by remember(app.pkg) { mutableStateOf(AppControl.isHidden(ctx, app.pkg)) }
    var uninstallBlocked by remember(app.pkg) { mutableStateOf(AppControl.isUninstallBlocked(ctx, app.pkg)) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(shape)
            .background(NG.Surface2.copy(alpha = 0.92f))
            .border(1.dp, if (blocked) NG.Danger.copy(alpha = 0.45f) else NG.Line, shape)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onToggleExpand() }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(app, 40)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(app.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NG.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(app.pkg, fontSize = 10.sp, color = NG.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (blocked) StatusChip("بدون اینترنت", NG.Danger, Icons.Rounded.WifiOff, compact = true)
            Spacer(Modifier.width(6.dp))
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null, tint = NG.Faint, modifier = Modifier.size(20.dp)
            )
        }

        if (expanded) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                HLine()
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("قطع اینترنت این برنامه", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                        Text("از طریق فایروال VPN — بدون روت", fontSize = 10.5.sp, color = NG.Muted)
                    }
                    GlassSwitch(checked = blocked, onCheckedChange = onBlock)
                }
                Spacer(Modifier.height(10.dp))

                if (!owner) {
                    Text(
                        "تعلیق، مخفی‌سازی، قفل حذف و کنترل مجوز فقط در حالت «مدیر دستگاه» کار می‌کند.",
                        fontSize = 11.sp, color = NG.Amber
                    )
                }

                ControlSwitchRow(
                    title = "تعلیق برنامه",
                    desc = "برنامه از کار می‌افتد و از صفحهٔ اصلی پنهان می‌شود",
                    checked = suspended, enabled = owner
                ) { want ->
                    suspended = if (AppControl.setSuspended(ctx, app.pkg, want)) want else suspended
                }
                ControlSwitchRow(
                    title = "مخفی‌سازی برنامه",
                    desc = "برنامه از فهرست برنامه‌ها ناپدید می‌شود",
                    checked = hidden, enabled = owner
                ) { want ->
                    hidden = if (AppControl.setHidden(ctx, app.pkg, want)) want else hidden
                }
                ControlSwitchRow(
                    title = "قفل حذف",
                    desc = "کاربر نمی‌تواند برنامه را حذف کند",
                    checked = uninstallBlocked, enabled = owner
                ) { want ->
                    uninstallBlocked = if (AppControl.setUninstallBlocked(ctx, app.pkg, want)) want else uninstallBlocked
                }

                Spacer(Modifier.height(6.dp))
                Text("مجوزهای حساس", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                Spacer(Modifier.height(4.dp))

                // فهرست مجوزهای خطرناک به‌صورت تنبل و بیرون از رشتهٔ اصلی بارگذاری می‌شود
                val perms by produceState<List<Pair<String, String>>>(initialValue = emptyList(), key1 = app.pkg) {
                    value = withContext(Dispatchers.IO) { AppControl.runtimePermissions(ctx, app.pkg) }
                }
                if (perms.isEmpty()) {
                    Text("مجوز حساسی درخواست نشده", fontSize = 11.sp, color = NG.Muted)
                } else {
                    perms.forEach { (perm, _) ->
                        PermissionControlRow(ctx, app.pkg, perm, owner)
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlSwitchRow(
    title: String,
    desc: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (enabled) NG.Text else NG.Muted)
            Text(desc, fontSize = 10.5.sp, color = NG.Muted)
        }
        GlassSwitch(checked = checked, onCheckedChange = { if (enabled) onChange(it) })
    }
}

@Composable
private fun PermissionControlRow(
    ctx: Context,
    pkg: String,
    perm: String,
    owner: Boolean
) {
    var granted by remember(pkg, perm) { mutableStateOf(isGranted(ctx, pkg, perm)) }
    var refresh by remember(pkg, perm) { mutableStateOf(0) }
    LaunchedEffect(refresh) {
        granted = isGranted(ctx, pkg, perm)
    }

    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(PermLabels.label(perm), fontSize = 11.5.sp, color = NG.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(perm.substringAfterLast('.'), fontSize = 9.5.sp, color = NG.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (owner) {
            MiniButton(if (granted) "برداشتن" else "دادن", tint = if (granted) NG.Amber else NG.Teal) {
                val ok = AppControl.setGrant(ctx, pkg, perm, !granted)
                if (ok) granted = !granted
                refresh++
            }
            Spacer(Modifier.width(4.dp))
            MiniButton("بازنشانی", tint = NG.Muted) {
                AppControl.resetGrant(ctx, pkg, perm)
                refresh++
            }
        } else {
            StatusChip(if (granted) "فعال" else "بسته", if (granted) NG.Ok else NG.Muted, compact = true)
        }
    }
}

private fun isGranted(ctx: Context, pkg: String, perm: String): Boolean {
    return try {
        val pi = ctx.packageManager.getPackageInfo(pkg, android.content.pm.PackageManager.GET_PERMISSIONS)
        val req = pi.requestedPermissions ?: return false
        val flags = pi.requestedPermissionsFlags ?: return false
        val i = req.indexOf(perm)
        i >= 0 && (flags[i] and android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
    } catch (_: Exception) {
        false
    }
}