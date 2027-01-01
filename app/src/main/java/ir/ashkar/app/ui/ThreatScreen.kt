package ir.ashkar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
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
                NgCard(title = "در حال اسکن", icon = Icons.Rounded.Search, big = true) {
                    Text(state.threatStage, fontSize = 12.5.sp, color = NG.Muted)
                    Spacer(Modifier.height(10.dp))
                    NgProgress(state.threatProgress, 9.dp)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${state.threatProgress}٪",
                            fontSize = 22.sp, fontWeight = FontWeight.Black, color = NG.Text
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "بررسی مجوزها، دسترسی‌های ویژه و محتوای فایل برنامه‌ها",
                            fontSize = 11.sp, color = NG.Muted
                        )
                    }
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