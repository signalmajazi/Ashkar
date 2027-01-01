package ir.ashkar.app.core

import android.content.Context
import android.provider.Settings

/** یک یافتهٔ اسکن بدافزار/باج‌افزار؛ pkg خالی یعنی مربوط به خود دستگاه */
data class ThreatFinding(
    val pkg: String?,
    val label: String,
    val title: String,
    val detail: String,
    /** 1 هشدار، 2 پرخطر، 3 بحرانی */
    val level: Int,
    val advice: String
)

data class ThreatReport(
    val findings: List<ThreatFinding>,
    val scannedApps: Int,
    val deepApks: Int,
    val ts: Long
) {
    val critical: Int get() = findings.count { it.level >= 3 }
    val high: Int get() = findings.count { it.level == 2 }
    val warning: Int get() = findings.count { it.level == 1 }
    val riskLevel: Int get() = when {
        critical > 0 -> 3
        high > 0 -> 2
        warning > 0 -> 1
        else -> 0
    }
}

/**
 * تشخیص بدافزار، جاسوس‌افزار و باج‌افزار بر پایهٔ ترکیب مجوزها و دسترسی‌های ویژه
 * به‌همراه بررسی محتوای فایل APK برنامه‌های مشکوک. همه‌چیز محلی و بدون اینترنت است.
 */
object ThreatScanner {

    private const val SMS_READ = "android.permission.READ_SMS"
    private const val SMS_RECV = "android.permission.RECEIVE_SMS"
    private const val SMS_SEND = "android.permission.SEND_SMS"
    private const val INTERNET = "android.permission.INTERNET"
    private const val MIC = "android.permission.RECORD_AUDIO"
    private const val CAM = "android.permission.CAMERA"
    private const val LOC_BG = "android.permission.ACCESS_BACKGROUND_LOCATION"
    private const val CONTACTS = "android.permission.READ_CONTACTS"

    fun scan(ctx: Context, res: ScanResult): ThreatReport {
        val out = mutableListOf<ThreatFinding>()
        val apps = res.apps
        val sets = res.sets

        val smsApps = apps.filter {
            !it.system && (SMS_READ in it.permissions || SMS_RECV in it.permissions || SMS_SEND in it.permissions)
        }
        val accApps = apps.filter { !it.system && "accessibility" in it.special }
        val adminApps = apps.filter { !it.system && "admin" in it.special }
        val notifApps = apps.filter { !it.system && "notification" in it.special }
        val overlayApps = apps.filter { !it.system && "overlay" in it.special }
        val noIconApps = apps.filter { !it.system && !it.hasLauncher }

        for (a in apps) {
            if (a.system) continue

            val hasSms = SMS_READ in a.permissions || SMS_RECV in a.permissions || SMS_SEND in a.permissions
            val hasNet = INTERNET in a.permissions
            val hasMic = MIC in a.permissions
            val hasCam = CAM in a.permissions
            val hasBgLoc = LOC_BG in a.permissions
            val hasContact = CONTACTS in a.permissions
            val acc = "accessibility" in a.special
            val admin = "admin" in a.special
            val overlay = "overlay" in a.special
            val listener = "notification" in a.special
            val hiddenPerm = a.hidden.isNotEmpty()
            val noIcon = !a.hasLauncher
            val sideloaded = "نصب خارج از استور" in a.flags

            // باج‌افزار: مدیر دستگاه + دسترس‌پذیری یا پیامک، یا برنامهٔ پنهان با کنترل کامل
            if (admin && (acc || hasSms)) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "نشانهٔ باج‌افزار / کنترل دستگاه",
                        "این برنامه هم مدیر دستگاه است و هم ${if (acc) "دسترسی دسترس‌پذیری" else "به پیامک‌ها"} دارد؛ ترکیب رایج باج‌افزار و قفل‌کردن گوشی است.",
                        3,
                        "مدیر دستگاه و دسترس‌پذیری را از تنظیمات لغو و برنامه را حذف کنید."
                    )
                )
            }

            // بدافزار بانکی/جاسوس: دسترس‌پذیری + پیامک/اعلان/پنجرهٔ روی برنامه
            if (acc && (hasSms || listener || overlay)) {
                val parts = buildList {
                    if (hasSms) add("پیامک")
                    if (listener) add("خواندن اعلان‌ها")
                    if (overlay) add("پنجره روی برنامه‌ها")
                }.joinToString("، ")
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "نشانهٔ بدافزار بانکی یا جاسوس‌افزار",
                        "دسترسی دسترس‌پذیری همراه با $parts می‌تواند رمز، پیامک بانکی و صفحهٔ برنامه‌ها را بخواند.",
                        3,
                        "دسترس‌پذیری این برنامه را خاموش و آن را حذف کنید."
                    )
                )
            } else if (acc && (hasMic || hasCam || hasBgLoc) && hasNet) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "دسترس‌پذیری + ضبط و اینترنت",
                        "این برنامه دسترسی دسترس‌پذیری را با میکروفن/دوربین یا موقعیت مکانی پس‌زمینه و اینترنت ترکیب کرده است.",
                        2,
                        "اگر کاربر خودتان این ترکیب را نمی‌خواهید، دسترس‌پذیری را خاموش کنید."
                    )
                )
            }

            // برنامهٔ پنهان بدون آیکون با دسترسی خطرناک
            if (noIcon && (admin || acc || (hasSms && hasNet) || hiddenPerm)) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "برنامهٔ پنهان با دسترسی خطرناک",
                        "این برنامه آیکون و صفحهٔ بازکردن ندارد ولی ${buildList {
                            if (admin) add("مدیر دستگاه")
                            if (acc) add("دسترس‌پذیری")
                            if (hasSms && hasNet) add("پیامک و اینترنت")
                            if (hiddenPerm) add("مسیر پشتی مجوز")
                        }.joinToString("، ")} دارد.",
                        3,
                        "اگر خودتان نصبش نکرده‌اید، از تنظیمات برنامه‌ها حذفش کنید."
                    )
                )
            } else if (hiddenPerm) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "مسیر پشتی مجوز",
                        "مجوزهای ${a.hidden.joinToString("، ") { it.substringAfterLast('.') }} در ظاهر بسته‌اند ولی عملیات سیستمی‌شان هنوز باز است.",
                        2,
                        "برنامه را ببندید و مجوزهایش را دوباره بررسی کنید."
                    )
                )
            }

            // جمع‌آوری پیامک و مخاطب و ارسال به اینترنت
            if (hasSms && hasNet && (hasContact || hasMic || hasBgLoc)) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "خواندن پیامک و ارسال به اینترنت",
                        "ترکیب دسترسی به پیامک‌ها با اینترنت و ${if (hasContact) "مخاطبان" else if (hasMic) "میکروفن" else "موقعیت مکانی"} نشانهٔ سرقت داده است.",
                        2,
                        "اگر برنامه ضروری نیست، حذف کنید؛ در غیر این صورت مجوزها را ببندید."
                    )
                )
            }

            if (sideloaded && (admin || acc || hiddenPerm)) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "نصب خارج از استور با دسترسی حساس",
                        "این برنامه از فروشگاه رسمی نصب نشده و دسترسی خطرناک دارد.",
                        2,
                        "نسخهٔ رسمی را از فروشگاه نصب کنید و این نسخه را حذف کنید."
                    )
                )
            }

            // جاسوس‌افزار: میکروفن/دوربین/موقعیت پس‌زمینه با اینترنت
            val spyCount = listOf(hasMic, hasCam, hasBgLoc, hasContact).count { it }
            if (spyCount >= 2 && hasNet && a.dangerous.size >= 5 && a.risk >= 30) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "دسترسی‌های گستردهٔ جاسوسی",
                        "این برنامه ${a.dangerous.size} مجوز حساس دارد و بی‌دلیل به میکروفن/دوربین/موقعیت/مخاطبان دسترسی می‌خواهد.",
                        2,
                        "مجوزهای غیرضروری را از تنظیمات برنامه خاموش کنید."
                    )
                )
            }
        }

        // بررسی عمیق محتوای APK برنامه‌های مشکوک (زمان‌برتر، محدود به موارد اولویت‌دار)
        val candidates = apps
            .filter { !it.system && (it.risk >= 30 || it.special.isNotEmpty() || it.hidden.isNotEmpty() || "نصب خارج از استور" in it.flags) }
            .sortedByDescending { it.risk }
            .take(60)

        var deep = 0
        for (a in candidates) {
            val dir = try {
                ctx.packageManager.getApplicationInfo(a.pkg, 0).sourceDir
            } catch (_: Exception) {
                null
            }
            if (dir == null) continue
            deep++
            val res2 = ApkContentScan.scan(dir)
            for (ind in res2.indicators) {
                if (ind.startsWith("RANSOM:")) {
                    out.add(
                        ThreatFinding(
                            a.pkg, a.label,
                            "نشانهٔ باج‌افزار در فایل برنامه",
                            "در محتوای فایل این برنامه عبارت‌های مرتبط با قفل‌کردن فایل‌ها دیده شد (${ind.removePrefix("RANSOM:")}).",
                            3,
                            "این برنامه را باز نکنید و از گوشی حذف کنید؛ اگر فایل‌های شما از دسترس خارج شدند، از پشتیبان برگردانید."
                        )
                    )
                } else if (ind.startsWith("ENTRY:")) {
                    out.add(
                        ThreatFinding(
                            a.pkg, a.label,
                            "فایل‌های مشکوک داخل برنامه",
                            "فایل‌هایی با نام مشکوک درون بستهٔ برنامه هست (${ind.removePrefix("ENTRY:")}).",
                            2,
                            "برنامه را بررسی و در صورت ناشناس بودن حذف کنید."
                        )
                    )
                }
            }
        }

        // بررسی‌های سطح دستگاه
        val adbOn = runCatching {
            Settings.Global.getInt(ctx.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)
        if (adbOn) {
            out.add(
                ThreatFinding(
                    null, "دستگاه",
                    "دیباگ USB روشن است",
                    "با روشن بودن دیباگ USB، هر رایانه‌ای که به گوشی وصل شود می‌تواند از برنامه‌ها و داده‌ها اطلاعات بگیرد یا برنامه نصب کند.",
                    2,
                    "اگر به آن نیاز ندارید، در گزینه‌های توسعه‌دهنده خاموشش کنید."
                )
            )
        }
        if (sets.installUnknown.isNotEmpty()) {
            out.add(
                ThreatFinding(
                    null, "دستگاه",
                    "اجازهٔ نصب از منبع ناشناس فعال است",
                    "${sets.installUnknown.size} برنامه می‌توانند بی‌اجازه از فروشگاه، برنامهٔ تازه نصب کنند؛ این راه ورود باج‌افزار است.",
                    2,
                    "در تنظیمات، نصب برنامه‌های ناشناس را ببندید."
                )
            )
        }
        if (sets.accessibility.isNotEmpty()) {
            out.add(
                ThreatFinding(
                    null, "دستگاه",
                    "سرویس دسترس‌پذیری فعال است",
                    "${sets.accessibility.size} سرویس دسترس‌پذیری روی گوشی فعال است؛ این حساس‌ترین دسترسی گوشی است و فقط باید برای برنامه‌های شناخته‌شده باز باشد.",
                    1,
                    "فهرست سرویس‌های فعال را ببینید و ناشناس‌ها را خاموش کنید."
                )
            )
        }
        if (sets.admin.isNotEmpty()) {
            out.add(
                ThreatFinding(
                    null, "دستگاه",
                    "برنامه‌های مدیر دستگاه",
                    "${sets.admin.size} برنامه مدیر دستگاه هستند و می‌توانند قفل صفحه، حذف داده یا دوربین را کنترل کنند.",
                    1,
                    "مدیر دستگاه‌های ناشناس را لغو کنید."
                )
            )
        }

        return ThreatReport(
            findings = out.sortedByDescending { it.level },
            scannedApps = apps.count { !it.system },
            deepApks = deep,
            ts = System.currentTimeMillis()
        )
    }
}