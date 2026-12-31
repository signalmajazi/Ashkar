package ir.ashkar.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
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

    LaunchedEffect(Unit) {
        if (state.scan != null && state.storage.isEmpty()) state.loadStorage(scope)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "پاک‌ساز حافظه",
                subtitle = "نمای حافظه و پاک‌سازی مجاز",
                onBack = { state.sub = MoreSub.None }
            ) {
                MiniButton("تازه‌سازی", Icons.Rounded.Refresh, NG.Teal) { state.loadStorage(scope) }
            }
        }

        item {
            NgCard(title = "حافظهٔ داخلی", icon = Icons.Rounded.Storage, big = true) {
                if (info.total <= 0L) {
                    Text("اطلاعات حافظه در دسترس نیست", fontSize = 12.5.sp, color = NG.Muted)
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "${info.usedPercent}٪",
                            style = Mono.copy(fontSize = 27.sp, fontWeight = FontWeight.Bold),
                            color = NG.Text
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "از ${bytesText(info.total)} استفاده شده",
                            fontSize = 11.5.sp, color = NG.Muted,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    NgProgress(info.usedPercent)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Text("خالی: ${bytesText(info.free)}", fontSize = 12.sp, color = NG.Ok)
                        Text("پرشده: ${bytesText(info.used)}", fontSize = 12.sp, color = NG.Amber)
                    }
                }
            }
        }

        item {
            NgCard(title = "پاک‌کردن کش آشکار", icon = Icons.Rounded.CleaningServices) {
                Text(
                    "آشکار کش موقت خودش را می‌تواند مستقیم پاک کند. کش برنامه‌های دیگر بدون روت با یک لمس پاک نمی‌شود؛ برای آن‌ها به صفحهٔ تنظیمات برنامه می‌رویم.",
                    fontSize = 11.5.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    text = if (busy) "در حال پاک‌کردن…" else "پاک‌کردن کش آشکار",
                    icon = Icons.Rounded.AutoDelete,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    busy = true
                    scope.launch {
                        val freed = withContext(Dispatchers.IO) { StorageCleaner.clearOwnCache(ctx) }
                        state.lastFreed = freed
                        busy = false
                        state.loadStorage(scope)
                    }
                }
                if (state.lastFreed >= 0L) {
                    Spacer(Modifier.height(8.dp))
                    StatusChip(
                        text = "آزاد شد: ${bytesText(state.lastFreed)}",
                        tone = NG.Ok,
                        icon = Icons.Rounded.CheckCircle
                    )
                }
            }
        }

        item {
            NgCard(title = "مصرف حافظهٔ برنامه‌ها", icon = Icons.Rounded.PieChart) {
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
                    val max = state.storage.first().total.coerceAtLeast(1L)
                    state.storage.take(20).forEach { s ->
                        Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    s.label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                                    color = NG.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(bytesText(s.total), fontSize = 11.5.sp, color = NG.Cyan)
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
                            NgProgress(((s.total * 100) / max).toInt(), 6.dp)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "کد ${bytesText(s.codeBytes)} • داده ${bytesText(s.dataBytes)} • کش ${bytesText(s.cacheBytes)}",
                                fontSize = 10.sp, color = NG.Faint, maxLines = 1
                            )
                        }
                    }
                    if (state.storage.size > 20) {
                        Text(
                            "و ${state.storage.size - 20} برنامهٔ دیگر",
                            fontSize = 10.5.sp, color = NG.Faint
                        )
                    }
                }
            }
        }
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