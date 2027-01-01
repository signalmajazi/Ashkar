package ir.ashkar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.ashkar.app.core.ThreatFinding
import kotlinx.coroutines.CoroutineScope

@Composable
fun ThreatScreen(state: AppState, scope: CoroutineScope) {
    val rep = state.threat

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "اسکن بدافزار و باج‌افزار",
                subtitle = "بدافزار، جاسوس‌افزار و برنامه‌های مشکوک روی گوشی",
                onBack = { state.sub = MoreSub.None }
            ) {
                MiniButton("اسکن دوباره", Icons.Rounded.Refresh, NG.Teal) {
                    state.scanThreats(scope)
                }
            }
        }

        if (state.threatScanning) {
            item {
                NgCard(big = true) {
                    Box(
                        Modifier.fillMaxWidth().height(226.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ScanSweepRing(
                            progress = state.threatProgress / 100f,
                            modifier = Modifier.size(188.dp)
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                faNumT(state.threatProgress.toString()) + "٪",
                                fontSize = 30.sp, fontWeight = FontWeight.Black, color = NG.Text
                            )
                            Spacer(Modifier.height(2.dp))
                            Text("در حال اسکن", fontSize = 12.sp, color = NG.Muted)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                state.threatStage,
                                fontSize = 10.5.sp, color = NG.Teal, maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 132.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusChip(
                            text = "${faNumT(state.threatScanIndex.toString())} از ${faNumT(state.threatScanTotal.toString())} برنامه",
                            tone = NG.Teal,
                            icon = Icons.Rounded.Apps,
                            compact = true
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "بررسی مجوزها، دسترسی‌ها و فایل برنامه‌ها",
                            fontSize = 10.5.sp, color = NG.Muted
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    val scanList = state.threatScanList
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(196.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(NG.Surface2)
                            .border(1.dp, NG.Line, RoundedCornerShape(16.dp))
                    ) {
                        if (scanList.isEmpty()) {
                            Text(
                                "آماده‌سازی…",
                                fontSize = 12.sp, color = NG.Muted,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            val lst = rememberLazyListState()
                            LaunchedEffect(scanList.size) {
                                if (scanList.isNotEmpty()) lst.animateScrollToItem(scanList.size - 1)
                            }
                            LazyColumn(
                                state = lst,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(8.dp)
                            ) {
                                itemsIndexed(scanList) { idx, name ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle, contentDescription = null,
                                            tint = NG.Ok, modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            name, fontSize = 12.sp, color = NG.Text,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            faNumT((idx + 1).toString()),
                                            fontSize = 10.sp, color = NG.Faint
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "همهٔ برنامه‌های نصب‌شده یکی‌یکی بررسی می‌شوند؛ نتیجه پس از پایان نمایش داده می‌شود.",
                        fontSize = 10.5.sp, color = NG.Faint
                    )
                }
            }
        }

        if (rep == null && !state.threatScanning) {
            item {
                NgCard(title = "شروع بررسی", icon = Icons.Rounded.Security, big = true) {
                    Text(
                        "آشکار برنامه‌های نصب‌شده را از نظر ترکیب خطرناک دسترسی‌ها، مدیر دستگاه، دسترس‌پذیری، برنامه‌های پنهان و نشانه‌های باج‌افزار در فایل برنامه بررسی می‌کند. همه‌چیز روی خود گوشی و بدون اینترنت انجام می‌شود.",
                        fontSize = 12.sp, color = NG.Muted
                    )
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(
                        text = "شروع اسکن بدافزار",
                        icon = Icons.Rounded.Search,
                        modifier = Modifier.fillMaxWidth()
                    ) { state.scanThreats(scope) }
                }
            }
        }

        if (rep != null) {
            val tone = when (rep.riskLevel) {
                3 -> NG.Danger
                2 -> NG.Amber
                1 -> NG.Amber
                else -> NG.Ok
            }
            val headline = when (rep.riskLevel) {
                3 -> "خطر بحرانی: نشانهٔ بدافزار یا باج‌افزار پیدا شد"
                2 -> "مورد پرخطر پیدا شد؛ بررسی کنید"
                1 -> "چند هشدار امنیتی وجود دارد"
                else -> "پاک است؛ نشانه‌ای از بدافزار پیدا نشد"
            }
            item {
                NgCard(title = "نتیجهٔ اسکن", icon = Icons.Rounded.HealthAndSafety, big = true) {
                    StatusChip(
                        text = headline,
                        tone = tone,
                        icon = if (rep.riskLevel == 0) Icons.Rounded.CheckCircle else Icons.Rounded.Warning
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ThreatCount("بحرانی", rep.critical, NG.Danger, Modifier.weight(1f))
                        ThreatCount("پرخطر", rep.high, NG.Amber, Modifier.weight(1f))
                        ThreatCount("هشدار", rep.warning, NG.Cyan, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    LabelValue("برنامه‌های بررسی‌شده", rep.scannedApps.toString())
                    LabelValue("فایل‌های APK بررسی‌شده", rep.deepApks.toString())
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton(
                        text = "اسکن دوباره",
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.fillMaxWidth()
                    ) { state.scanThreats(scope) }
                }
            }
        }

        val list = rep?.findings ?: emptyList()
        if (rep != null && list.isEmpty()) {
            item {
                NgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusChip(
                            text = "نشانه‌ای پیدا نشد",
                            tone = NG.Ok,
                            icon = Icons.Rounded.CheckCircle,
                            compact = true
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            "برنامه‌ها و دستگاه شما در بررسی‌های محلی سالم به نظر می‌رسند",
                            fontSize = 12.sp, color = NG.Muted
                        )
                    }
                }
            }
        }

        items(list) { f ->
            FindingCard(f) {
                if (f.pkg != null) {
                    val app = state.scan?.apps?.firstOrNull { it.pkg == f.pkg }
                    if (app != null) state.selected = app
                }
            }
        }

        item {
            NgCard(title = "این اسکن چه چیزی را می‌بیند؟", icon = Icons.Rounded.Info) {
                Text(
                    "۱) ترکیب‌های خطرناک: دسترس‌پذیری همراه با پیامک یا اعلان‌ها، مدیر دستگاه همراه با دسترس‌پذیری (نشانهٔ باج‌افزار)، برنامهٔ بدون آیکون با دسترسی خطرناک، مسیر پشتی مجوزها و نصب خارج از فروشگاه.\n۲) بررسی محدود محتوای فایل برنامه‌های مشکوک برای نام‌ها و عبارت‌های مرتبط با قفل‌کردن فایل‌ها و باج‌افزار.\n۳) تنظیمات خود دستگاه: دیباگ USB، نصب از منبع ناشناس، سرویس‌های دسترس‌پذیری و مدیر دستگاه.\nهمهٔ نتیجه‌ها تخمینی و محلی هستند و جای آنتی‌ویروس تخصصی را نمی‌گیرند.",
                    fontSize = 11.5.sp, color = NG.Muted
                )
            }
        }
    }
}

@Composable
private fun ThreatCount(label: String, count: Int, tone: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(tone.copy(alpha = 0.10f))
            .border(1.dp, tone.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(count.toString(), fontSize = 18.sp, fontWeight = FontWeight.Black, color = tone)
        Text(label, fontSize = 10.sp, color = NG.Muted)
    }
}

@Composable
private fun FindingCard(f: ThreatFinding, onClick: () -> Unit) {
    val tone = when (f.level) {
        3 -> NG.Danger
        2 -> NG.Amber
        else -> NG.Cyan
    }
    val tag = when (f.level) {
        3 -> "بحرانی"
        2 -> "پرخطر"
        else -> "هشدار"
    }
    NgCard(Modifier.clickable { onClick() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip(tag, tone = tone, compact = true, icon = Icons.Rounded.Warning)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    f.label,
                    fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NG.Text,
                    maxLines = 1
                )
                if (f.pkg != null) {
                    Text(
                        f.pkg,
                        fontSize = 9.5.sp, color = NG.Muted,
                        maxLines = 1
                    )
                }
            }
            if (f.pkg != null) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = null,
                    tint = NG.Muted, modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(f.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = tone)
        Spacer(Modifier.height(5.dp))
        Text(f.detail, fontSize = 11.5.sp, color = NG.Muted)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                Icons.Rounded.Info, contentDescription = null,
                tint = NG.Teal, modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(f.advice, fontSize = 11.sp, color = NG.Teal)
        }
    }
}

private fun faNumT(s: String): String =
    s.map { if (it in '0'..'9') (it.code + 0x660 - '0'.code).toChar() else it }.joinToString("")

@Composable
private fun ScanSweepRing(progress: Float, modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "scan")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle"
    )
    val line = NG.Line
    val teal = NG.Teal
    val cyan = NG.Cyan
    Canvas(modifier) {
        val stroke = 13.dp.toPx()
        val inset = stroke / 2
        val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
        val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
        drawArc(
            color = line,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = teal.copy(alpha = 0.22f),
            startAngle = -90f,
            sweepAngle = (progress.coerceIn(0f, 1f) * 360f),
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        rotate(angle, pivot = center) {
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color.Transparent,
                        teal.copy(alpha = 0.15f),
                        teal,
                        cyan,
                        Color.Transparent
                    ),
                    center = center
                ),
                startAngle = -90f,
                sweepAngle = 130f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}
