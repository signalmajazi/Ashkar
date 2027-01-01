package ir.ashkar.app.ui

import android.os.Build
import ir.ashkar.app.BuildConfig
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MoreScreen(state: AppState) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "بیشتر",
                subtitle = "ابزارها، سلامت دستگاه و تنظیمات آشکار"
            )
        }

        item {
            val entries = listOf(
                Triple(MoreSub.Uninstall, "حذف برنامه‌ها", "حذف سریع برنامه‌های کاربر از روی گوشی"),
                Triple(MoreSub.ApkFiles, "فایل‌های APK", "شناسایی و حذف فایل‌های نصبی روی حافظه"),
                Triple(MoreSub.Control, "کنترل برنامه‌ها", "قطع اینترنت، تعلیق، مخفی‌سازی و کنترل مجوز برنامه‌ها"),
                Triple(MoreSub.Threat, "اسکن بدافزار و باج‌افزار", "بررسی برنامه‌ها و گوشی برای بدافزار، جاسوس‌افزار و باج‌افزار"),
                Triple(MoreSub.Cleaner, "پاک‌ساز حافظه", "نمای حافظه و پاک‌کردن فقط کش برنامه‌ها"),
                Triple(MoreSub.Ram, "افزایش سرعت رم", "بستن برنامه‌های در حال اجرا و آزادکردن حافظه"),
                Triple(MoreSub.Battery, "مصرف باتری", "کدام برنامه بیشتر باتری گوشی را مصرف می‌کند"),
                Triple(MoreSub.Internet, "مصرف اینترنت", "مصرف وای‌فای و دادهٔ همراه هر برنامه"),
                Triple(MoreSub.History, "تاریخچه و تغییرها", "چه برنامه‌ای چه دسترسی‌ای را تازه گرفت"),
                Triple(MoreSub.Permissions, "راهنمای مجوزها", "هر مجوز برای چه کاری است و چطور فعال شود"),
                Triple(MoreSub.Update, "به‌روزرسانی برنامه", "گرفتن نسخهٔ جدید و نصب روی نسخهٔ قبلی"),
                Triple(MoreSub.Integrity, "سلامت دستگاه", "روت، قفل صفحه، رمزنگاری و به‌روزرسانی"),
                Triple(MoreSub.Privacy, "حریم خصوصی", "چه داده‌ای ذخیره می‌شود و چه چیزی بیرون نمی‌رود"),
                Triple(MoreSub.Settings, "تنظیمات", "تم، اعلان، دادهٔ محلی و حریم خصوصی")
            )
            entries.forEach { (sub, title, desc) ->
                MenuRow(sub.icon, title, desc, NG.Teal) { state.sub = sub }
            }
        }

        item {
            NgCard(title = "دربارهٔ آشکار", icon = Icons.Rounded.Shield) {
                Text(
                    "آشکار یک ابزار حریم خصوصی و امنیت برای گوشی شماست. همهٔ بررسی‌ها روی خود دستگاه انجام می‌شود و چیزی به اینترنت فرستاده نمی‌شود.",
                    fontSize = 12.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                LabelValue("نسخهٔ برنامه", "v${BuildConfig.VERSION_NAME}")
                Spacer(Modifier.height(4.dp))
                LabelValue("کد نسخه", BuildConfig.VERSION_CODE.toString())
                Spacer(Modifier.height(4.dp))
                LabelValue("اندرویدِ برنامه", "نسخهٔ ۸.۰ تا ۱۵ (SDK 26–35)")
                Spacer(Modifier.height(4.dp))
                LabelValue("اندرویدِ گوشی", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                Spacer(Modifier.height(4.dp))
                LabelValue("مدل گوشی", "${Build.MANUFACTURER} ${Build.MODEL}")
                Spacer(Modifier.height(4.dp))
                LabelValue("روی دستگاه", "بدون ابر، بدون حساب کاربری")
                Spacer(Modifier.height(6.dp))
                LabelValue("محدودیت واقعی", "بدون روت، مجوز برنامه‌ها خودکار لغو نمی‌شود")
            }
        }

        item {
            Text(
                "ساخته شده با ❤️ توسط سیگنال مجازی",
                fontSize = 12.sp,
                color = NG.Muted,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 10.dp)
            )
        }
    }
}

@Composable
fun MenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String,
    tone: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(listOf(NG.Surface2.copy(alpha = 0.94f), NG.Surface.copy(alpha = 0.88f)))
            )
            .border(1.dp, NG.Line, shape)
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tone.copy(alpha = 0.15f))
                .border(1.dp, tone.copy(alpha = 0.32f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = NG.Text)
            Text(desc, fontSize = 11.sp, color = NG.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = null, tint = NG.Faint, modifier = Modifier.size(20.dp))
    }
}