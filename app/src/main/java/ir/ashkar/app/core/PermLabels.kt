package ir.ashkar.app.core

/** نام فارسی مجوزها برای نمایش به کاربر */
object PermLabels {
    private val map = mapOf(
        "android.permission.CAMERA" to "دوربین",
        "android.permission.RECORD_AUDIO" to "میکروفن",
        "android.permission.ACCESS_FINE_LOCATION" to "موقعیت مکانی دقیق",
        "android.permission.ACCESS_COARSE_LOCATION" to "موقعیت مکانی تقریبی",
        "android.permission.ACCESS_BACKGROUND_LOCATION" to "موقعیت مکانی در پس‌زمینه",
        "android.permission.READ_SMS" to "خواندن پیامک",
        "android.permission.RECEIVE_SMS" to "دریافت پیامک",
        "android.permission.SEND_SMS" to "ارسال پیامک",
        "android.permission.RECEIVE_MMS" to "دریافت MMS",
        "android.permission.READ_CALL_LOG" to "خواندن تاریخچهٔ تماس",
        "android.permission.WRITE_CALL_LOG" to "تغییر تاریخچهٔ تماس",
        "android.permission.CALL_PHONE" to "برقراری تماس",
        "android.permission.PROCESS_OUTGOING_CALLS" to "شنود تماس‌های خروجی",
        "android.permission.READ_CONTACTS" to "خواندن مخاطبین",
        "android.permission.WRITE_CONTACTS" to "تغییر مخاطبین",
        "android.permission.READ_CALENDAR" to "خواندن تقویم",
        "android.permission.WRITE_CALENDAR" to "تغییر تقویم",
        "android.permission.READ_EXTERNAL_STORAGE" to "خواندن حافظه",
        "android.permission.WRITE_EXTERNAL_STORAGE" to "نوشتن روی حافظه",
        "android.permission.READ_MEDIA_IMAGES" to "خواندن تصاویر",
        "android.permission.READ_MEDIA_VIDEO" to "خواندن ویدیوها",
        "android.permission.READ_MEDIA_AUDIO" to "خواندن صداها",
        "android.permission.READ_PHONE_STATE" to "وضعیت گوشی و شناسه",
        "android.permission.READ_PHONE_NUMBERS" to "شمارهٔ تلفن",
        "android.permission.BODY_SENSORS" to "حسگرهای بدن",
        "android.permission.ACTIVITY_RECOGNITION" to "تشخیص فعالیت بدنی",
        "android.permission.POST_NOTIFICATIONS" to "نمایش اعلان",
        "android.permission.SYSTEM_ALERT_WINDOW" to "پنجرهٔ روی برنامه‌ها",
        "android.permission.REQUEST_INSTALL_PACKAGES" to "نصب برنامه",
        "android.permission.BIND_ACCESSIBILITY_SERVICE" to "سرویس دسترس‌پذیری",
        "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE" to "گوش‌دادن به اعلان‌ها",
        "android.permission.BIND_DEVICE_ADMIN" to "مدیر دستگاه",
        "android.permission.PACKAGE_USAGE_STATS" to "آمار استفاده",
        "android.permission.GET_ACCOUNTS" to "حساب‌های کاربری",
        "android.permission.ACCOUNT_MANAGER" to "مدیریت حساب‌ها",
        "android.permission.READ_SOCIAL_STREAM" to "خواندن جریان اجتماعی",
        "android.permission.NEARBY_WIFI_DEVICES" to "دستگاه‌های مجاور وای‌فای",
        "android.permission.BLUETOOTH_SCAN" to "اسکن بلوتوث",
        "android.permission.BLUETOOTH_CONNECT" to "اتصال بلوتوث",
        "android.permission.SEND_SMS" to "ارسال پیامک"
    )

    private val short = mapOf(
        "CAMERA" to "دوربین",
        "RECORD_AUDIO" to "میکروفن",
        "ACCESS_FINE_LOCATION" to "موقعیت دقیق",
        "ACCESS_COARSE_LOCATION" to "موقعیت تقریبی",
        "ACCESS_BACKGROUND_LOCATION" to "موقعیت پس‌زمینه",
        "READ_SMS" to "خواندن پیامک",
        "RECEIVE_SMS" to "دریافت پیامک",
        "SEND_SMS" to "ارسال پیامک",
        "READ_CALL_LOG" to "تاریخچهٔ تماس",
        "CALL_PHONE" to "برقراری تماس",
        "READ_CONTACTS" to "مخاطبین",
        "READ_CALENDAR" to "تقویم",
        "READ_EXTERNAL_STORAGE" to "حافظه",
        "WRITE_EXTERNAL_STORAGE" to "حافظه",
        "READ_MEDIA_IMAGES" to "تصاویر",
        "READ_MEDIA_VIDEO" to "ویدیوها",
        "READ_MEDIA_AUDIO" to "صداها",
        "READ_PHONE_STATE" to "وضعیت گوشی",
        "SYSTEM_ALERT_WINDOW" to "پنجرهٔ روی برنامه‌ها",
        "REQUEST_INSTALL_PACKAGES" to "نصب برنامه",
        "BIND_ACCESSIBILITY_SERVICE" to "دسترس‌پذیری",
        "BIND_NOTIFICATION_LISTENER_SERVICE" to "شنود اعلان‌ها",
        "BIND_DEVICE_ADMIN" to "مدیر دستگاه",
        "PACKAGE_USAGE_STATS" to "آمار استفاده",
        "POST_NOTIFICATIONS" to "اعلان",
        "BODY_SENSORS" to "حسگر بدن",
        "ACTIVITY_RECOGNITION" to "فعالیت بدنی",
        "GET_ACCOUNTS" to "حساب‌های کاربری",
        "BLUETOOTH_SCAN" to "اسکن بلوتوث",
        "BLUETOOTH_CONNECT" to "اتصال بلوتوث",
        "NEARBY_WIFI_DEVICES" to "وای‌فای مجاور"
    )

    fun label(perm: String): String {
        map[perm]?.let { return it }
        val tail = perm.substringAfterLast('.')
        short[tail]?.let { return it }
        return tail.replace('_', ' ').lowercase()
    }

    /** برچسب دسترسی ویژه بر اساس نوع */
    fun special(kind: String): String = when (kind) {
        "accessibility" -> "دسترس‌پذیری"
        "notification" -> "شنود اعلان‌ها"
        "admin" -> "مدیر دستگاه"
        "overlay" -> "پنجرهٔ روی برنامه‌ها"
        "install" -> "نصب برنامه"
        "usage" -> "آمار استفاده"
        else -> kind
    }
}
