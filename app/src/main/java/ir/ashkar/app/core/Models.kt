package ir.ashkar.app.core

import android.graphics.drawable.Drawable

/** یک برنامهٔ نصب‌شده به همراه نتیجهٔ ارزیابی امنیتی */
data class AppEntry(
    val pkg: String,
    val label: String,
    val system: Boolean,
    val enabled: Boolean,
    val installer: String?,
    val hasLauncher: Boolean,
    val versionName: String,
    val targetSdk: Int,
    val permissions: List<String>,
    val dangerous: List<String>,
    val risk: Int,
    val flags: List<String>,
    val uid: Int,
    val special: List<String> = emptyList(),
    /** مجوزهایی که در ظاهر بسته‌اند ولی op سیستمی‌شان هنوز باز است (مسیر پشتی) */
    val hidden: List<String> = emptyList(),
    /** مجوزهایی که همین حالا واقعاً داده شده‌اند (وضعیت زندهٔ سیستم، نه فقط درخواست) */
    val granted: List<String> = emptyList(),
    val icon: Drawable? = null
) {
    val isRisky: Boolean get() = risk >= 50
    val isSuspicious: Boolean get() = risk >= 30 || special.isNotEmpty() || hidden.isNotEmpty()
}

/** دسترسی‌های ویژهٔ سیستمی که مرکز دسترسی‌ها را می‌سازند */
data class AccessItem(
    val key: String,
    val title: String,
    val desc: String,
    val packages: List<String>,
    /** 0 بی‌خطر، 1 اطلاع، 2 هشدار، 3 خطر */
    val level: Int,
    val settingsAction: String?
)

/** نتیجهٔ بررسی سلامت خود دستگاه */
data class IntegrityItem(
    val title: String,
    val detail: String,
    val ok: Boolean
)

/** یک تغییر کشف‌شده بین دو وضعیت ثبت‌شده */
data class Change(
    val kind: String,
    val pkg: String,
    val label: String,
    val detail: String,
    val ts: Long
)
