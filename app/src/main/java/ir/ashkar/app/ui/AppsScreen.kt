package ir.ashkar.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import ir.ashkar.app.core.AppEntry
import ir.ashkar.app.core.PermLabels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppIcon(app: AppEntry, size: Int = 44) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(
        initialValue = try {
            app.icon?.toBitmap(size * 2, size * 2)?.asImageBitmap()
        } catch (_: Throwable) {
            null
        },
        key1 = app.pkg
    ) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            try {
                val d = app.icon ?: ctx.packageManager.getApplicationIcon(app.pkg)
                d.toBitmap(size * 2, size * 2).asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        }
    }
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(NG.Glass2)
            .border(1.dp, NG.Line2, RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center
    ) {
        val image = bmp
        if (image != null) {
            Image(
                image, contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().padding(6.dp)
            )
        } else {
            Icon(Icons.Rounded.Android, null, tint = NG.Muted, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
fun AppRow(app: AppEntry, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(NG.Surface2.copy(alpha = 0.94f), NG.Surface.copy(alpha = 0.88f))
                )
            )
            .border(1.dp, NG.Line, shape)
            .clickable { onClick() }
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                app.label, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = NG.Text,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                app.pkg, fontSize = 10.5.sp, color = NG.Faint,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (app.flags.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    app.flags.take(4).forEach { f ->
                        NgTag(
                            f,
                            if (f.contains("بدون آیکون") || f.contains("دسترس‌پذیری")) NG.Amber else NG.Cyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppsScreen(state: AppState, scope: CoroutineScope) {
    val scan = state.scan
    val all = scan?.apps.orEmpty()

    val filtered = remember(all, state.appFilter, state.appQuery) {
        val q = state.appQuery.trim()
        all.filter { a ->
            val okQ = q.isEmpty() || a.label.contains(q, true) || a.pkg.contains(q, true)
            val okF = when (state.appFilter) {
                "hidden" -> !a.system && !a.hasLauncher
                "sideload" -> "نصب خارج از استور" in a.flags
                "system" -> a.system
                "user" -> !a.system
                else -> true
            }
            okQ && okF
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "برنامه‌ها",
                subtitle = if (scan == null) "در حال اسکن…" else "${all.size} برنامه نصب‌شده"
            ) {
                MiniButton("اسکن", Icons.Rounded.Refresh, NG.Teal) { state.scanAll(scope) }
            }
        }
        item {
            NgTextField(
                value = state.appQuery,
                onValueChange = { state.appQuery = it },
                placeholder = "جست‌وجوی نام یا بستهٔ برنامه…",
                icon = Icons.Rounded.Search
            )
            Spacer(Modifier.height(10.dp))
            val filters = listOf(
                "all" to "همه",
                "hidden" to "بدون آیکون",
                "sideload" to "خارج از استور",
                "user" to "کاربری",
                "system" to "سیستمی"
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                filters.forEach { (k, label) ->
                    val on = state.appFilter == k
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(
                                if (on) Brush.horizontalGradient(listOf(NG.Teal, NG.Cyan))
                                else Brush.horizontalGradient(listOf(NG.Glass2, NG.Glass))
                            )
                            .border(1.dp, if (on) Color.White.copy(alpha = 0.35f) else NG.Line2, CircleShape)
                            .clickable { state.appFilter = k }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (on) NG.OnAccent else NG.Muted
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (filtered.isEmpty()) {
            item { EmptyBox(if (scan == null) "در حال اسکن برنامه‌ها…" else "برنامه‌ای با این فیلتر پیدا نشد") }
        }
        items(filtered, key = { it.pkg }) { app ->
            AppRow(app) { state.selected = app }
        }
    }
}

@Composable
fun AppDetailScreen(state: AppState, app: AppEntry, scope: CoroutineScope) {
    val ctx = LocalContext.current

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
    ) {
        item {
            AshkarHeader(
                title = app.label,
                subtitle = app.pkg,
                onBack = { state.selected = null }
            )
        }
        item {
            NgCard(big = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app, 58)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            app.label, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                            color = NG.Text, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            app.pkg, fontSize = 11.sp, color = NG.Faint,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        StatusChip(
                            text = if (app.system) "برنامهٔ سیستمی" else "برنامهٔ کاربری",
                            tone = NG.Cyan, compact = true
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                LabelValue("نسخه", app.versionName.ifEmpty { "—" })
                LabelValue("اندروید هدف", "API ${app.targetSdk}")
                LabelValue("منبع نصب", app.installer ?: "نامشخص / نصب مستقیم")
                LabelValue("وضعیت", if (app.enabled) "فعال" else "غیرفعال")
            }
        }
        if (app.flags.isNotEmpty()) {
            item {
                NgCard(title = "نکته‌های قابل توجه", icon = Icons.Rounded.Flag) {
                    app.flags.forEach { f ->
                        Row(
                            Modifier.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Info, null, tint = NG.Cyan, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(f, fontSize = 12.5.sp, color = NG.Text)
                        }
                    }
                }
            }
        }
        if (app.special.isNotEmpty()) {
            item {
                NgCard(title = "دسترسی‌های ویژه", icon = Icons.Rounded.Key) {
                    app.special.forEach { s -> NgTag(PermLabels.special(s), NG.Danger) }
                }
            }
        }
        item {
            NgCard(title = "مجوزهای درخواستی (${app.permissions.size})", icon = Icons.Rounded.Lock) {
                if (app.permissions.isEmpty()) {
                    Text("این برنامه مجوز خاصی درخواست نکرده است", fontSize = 12.sp, color = NG.Muted)
                } else {
                    val sorted = app.permissions.sortedByDescending { it in app.dangerous }
                    sorted.forEach { p ->
                        val danger = p in app.dangerous
                        val granted = p in app.granted
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Dot(if (granted && danger) NG.Amber else NG.Faint, 7.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                PermLabels.label(p),
                                fontSize = 12.5.sp,
                                color = if (danger && granted) NG.Text else NG.Muted,
                                fontWeight = if (danger && granted) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            if (danger) {
                                NgTag(if (granted) "فعال" else "بسته", if (granted) NG.Ok else NG.Muted)
                            }
                        }
                    }
                }
            }
        }
        item {
            NgCard(title = "اقدام‌ها", icon = Icons.Rounded.Bolt) {
                GhostButton(
                    text = "تنظیمات برنامه در گوشی",
                    icon = Icons.Rounded.Settings,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    try {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.pkg))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Exception) {
                    }
                }
                if (app.hasLauncher) {
                    Spacer(Modifier.height(9.dp))
                    GhostButton(
                        text = "باز کردن برنامه",
                        icon = Icons.Rounded.OpenInNew,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        try {
                            ctx.packageManager.getLaunchIntentForPackage(app.pkg)?.let {
                                ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        } catch (_: Exception) {
                        }
                    }
                }
                if (!app.system) {
                    Spacer(Modifier.height(9.dp))
                    GhostButton(
                        text = "حذف برنامه",
                        icon = Icons.Rounded.Delete,
                        danger = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        try {
                            ctx.startActivity(
                                Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.pkg))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        }
    }
}
