package ir.ashkar.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    var listMode by remember { mutableStateOf("cache") }

    LaunchedEffect(Unit) {
        if (state.scan != null && state.storage.isEmpty()) state.loadStorage(scope)
    }

    val cacheTotal = remember(state.storage) { state.storage.sumOf { it.cacheBytes } }
    val dataTotal = remember(state.storage) { state.storage.sumOf { it.dataBytes } }
    val codeTotal = remember(state.storage) { state.storage.sumOf { it.codeBytes } }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "پاک‌ساز حافظه",
                subtitle = "نمای حافظه و پاک‌کردن فقط کش برنامه‌ها",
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(122.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = { info.usedPercent / 100f },
                                modifier = Modifier.fillMaxSize(),
                                color = when {
                                    info.usedPercent >= 90 -> NG.Danger
                                    info.usedPercent >= 75 -> NG.Amber
                                    else -> NG.Teal
                                },
                                trackColor = NG.Line,
                                strokeWidth = 9.dp
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "${info.usedPercent}٪",
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.Black,
                                    color = NG.Text
                                )
                                Text("پرشده", fontSize = 9.sp, color = NG.Muted)
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            LabelValue("کل حافظه", bytesText(info.total))
                            LabelValue("استفاده‌شده", bytesText(info.used), NG.Amber)
                            LabelValue("خالی", bytesText(info.free), NG.Ok)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    NgProgress(info.usedPercent, 7.dp)
                }
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CleanerCat(
                    title = "کش برنامه‌ها",
                    value = bytesText(cacheTotal),
                    note = "قابل پاک‌شدن",
                    icon = Icons.Rounded.CleaningServices,
                    tone = NG.Ok,
                    modifier = Modifier.weight(1f)
                )
                CleanerCat(
                    title = "دادهٔ برنامه‌ها",
                    value = bytesText(dataTotal),
                    note = "حفظ می‌شود",
                    icon = Icons.Rounded.Folder,
                    tone = NG.Cyan,
                    modifier = Modifier.weight(1f)
                )
                CleanerCat(
                    title = "خود برنامه‌ها",
                    value = bytesText(codeTotal),
                    note = "حذف نمی‌شود",
                    icon = Icons.Rounded.Apps,
                    tone = NG.Violet,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            NgCard(title = "پاک‌کردن کش", icon = Icons.Rounded.AutoDelete) {
                Text(
                    "فقط فایل‌های کش موقت برنامه‌ها پاک می‌شوند. عکس‌ها و ویدیوهای گالری، پیام‌ها، داده‌های برنامه‌ها، فایل‌های دانلودی و خود برنامه‌ها دست‌نخورده می‌مانند.",
                    fontSize = 11.5.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    text = if (busy) "در حال پاک‌کردن…" else "پاک‌کردن کش آشکار",
                    icon = Icons.Rounded.CleaningServices,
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
                Spacer(Modifier.height(8.dp))
                Text(
                    "برای پاک‌کردن کش هر برنامهٔ دیگر، «تنظیمات برنامه» را در فهرست پایین باز کنید و در بخش حافظه «پاک‌کردن کش» را بزنید. اندروید بدون روت اجازهٔ پاک‌کردن مستقیم کش برنامه‌های دیگر را به هیچ برنامه‌ای نمی‌دهد.",
                    fontSize = 10.5.sp, color = NG.Faint
                )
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip("بیشترین کش", listMode == "cache") { listMode = "cache" }
                        SelectChip("بیشترین حجم", listMode == "total") { listMode = "total" }
                    }
                    Spacer(Modifier.height(10.dp))
                    val sorted = if (listMode == "cache") {
                        state.storage.sortedByDescending { it.cacheBytes }
                    } else state.storage
                    val max = (if (listMode == "cache") sorted.firstOrNull()?.cacheBytes else sorted.firstOrNull()?.total)
                        ?.coerceAtLeast(1L) ?: 1L
                    sorted.forEach { s ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NG.Surface2)
                                .border(1.dp, NG.Line, RoundedCornerShape(14.dp))
                                .padding(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    s.label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                                    color = NG.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (listMode == "cache") "کش ${bytesText(s.cacheBytes)}" else bytesText(s.total),
                                    fontSize = 11.5.sp, color = if (listMode == "cache") NG.Ok else NG.Cyan
                                )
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
                            val value = if (listMode == "cache") s.cacheBytes else s.total
                            NgProgress(((value * 100) / max).toInt().coerceIn(2, 100), 6.dp)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "کد ${bytesText(s.codeBytes)} • داده ${bytesText(s.dataBytes)} • کش ${bytesText(s.cacheBytes)}",
                                fontSize = 10.5.sp, color = NG.Muted, maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "همهٔ ${sorted.size} برنامه نمایش داده شد",
                        fontSize = 10.5.sp, color = NG.Muted
                    )
                }
            }
        }
    }
}

@Composable
private fun CleanerCat(
    title: String,
    value: String,
    note: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tone: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .background(NG.Surface2.copy(alpha = 0.94f))
            .border(1.dp, tone.copy(alpha = 0.3f), shape)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(tone.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(title, fontSize = 10.sp, color = NG.Muted, maxLines = 1)
        Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text, maxLines = 1)
        Text(note, fontSize = 8.5.sp, color = tone, maxLines = 1)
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