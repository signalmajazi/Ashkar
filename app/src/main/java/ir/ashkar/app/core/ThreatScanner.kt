package ir.ashkar.app.core

import android.content.Context
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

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
    private const val INSTALL = "android.permission.REQUEST_INSTALL_PACKAGES"

    fun scan(
        ctx: Context,
        res: ScanResult,
        onProgress: ((label: String, index: Int, total: Int) -> Unit)? = null
    ): ThreatReport {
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

        var scanIdx = 0
        for (a in apps) {
            scanIdx++
            if (a.system) continue
            try {
                onProgress?.invoke(a.label, scanIdx, apps.size)
            } catch (_: Exception) {
            }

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
            val canInstall = "install" in a.special || INSTALL in a.permissions
            val sendsSms = SMS_SEND in a.permissions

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

            // امضای آزمایشی اندروید: برنامه‌های فروشگاهی هرگز با کلید دیباگ امضا نمی‌شوند
            if (isDebugSigned(ctx, a.pkg)) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "امضای آزمایشی توسعه‌دهنده",
                        "این برنامه با کلید آزمایشی اندروید (Android Debug) امضا شده است؛ برنامه‌های رسمی فروشگاه‌ها هرگز این کلید را ندارند و معمولاً نسخهٔ دست‌کاری‌شده یا ناشناس است.",
                        2,
                        "نسخهٔ رسمی را از فروشگاه نصب کنید و این برنامه را حذف کنید."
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

            // باج‌افزار قفل‌کننده: مدیر دستگاه پنهان بدون آیکون و صفحهٔ بازکردن
            if (admin && noIcon) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "مدیر دستگاه پنهان",
                        "این برنامه آیکون و صفحهٔ بازکردن ندارد ولی مدیر دستگاه است؛ چنین برنامه‌ای می‌تواند صفحه را قفل یا داده را پاک کند.",
                        3,
                        "مدیر دستگاه را لغو و برنامه را حذف کنید."
                    )
                )
            }

            // درآور (Dropper): اجازهٔ نصب برنامه همراه با دسترس‌پذیری یا پنهان‌بودن
            if (canInstall && (acc || admin)) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "نشانهٔ درآور بدافزار",
                        "این برنامه می‌تواند بی‌اجازه برنامهٔ تازه نصب کند و هم‌زمان ${if (acc) "دسترسی دسترس‌پذیری" else "مدیر دستگاه"} دارد — راه رایج نصب باج‌افزار و بانک‌افزار جعلی.",
                        3,
                        "برنامه را حذف کنید و اجازهٔ نصب برنامه‌های ناشناس را ببندید."
                    )
                )
            } else if (canInstall && (noIcon || overlay || hiddenPerm)) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "اجازهٔ نصب برنامهٔ پنهان",
                        "این برنامه اجازهٔ نصب بسته‌های تازه را دارد و ${buildList {
                            if (noIcon) add("آیکونی ندارد")
                            if (overlay) add("روی برنامه‌ها پنجره می‌کشد")
                            if (hiddenPerm) add("مسیر پشتی مجوز دارد")
                        }.joinToString(" و ")}.",
                        2,
                        "اگر برای به‌روزرسانی یا نصب برنامه لازمش ندارید، حذفش کنید."
                    )
                )
            }

            // سرقت رمز یک‌بارمصرف: شنود اعلان‌ها همراه با پیامک و اینترنت
            if (listener && hasSms && hasNet) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "شنود اعلان‌ها همراه با پیامک",
                        "این برنامه اعلان‌های همهٔ برنامه‌ها (از جمله پیامک بانکی و رمز یک‌بارمصرف) را می‌خواند و به پیامک‌ها و اینترنت هم دسترسی دارد.",
                        2,
                        "دسترسی شنود اعلان‌ها را خاموش کنید؛ اگر ناشناس است حذفش کنید."
                    )
                )
            }

            // پنجرهٔ فیشینگ روی برنامه‌ها همراه با پیامک
            if (overlay && hasSms && !acc) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "پنجره روی برنامه‌ها همراه با پیامک",
                        "این برنامه می‌تواند روی صفحهٔ برنامه‌های دیگر پنجرهٔ جعلی بکشد و هم‌زمان پیامک‌ها را می‌بیند.",
                        2,
                        "دسترسی «نمایش روی برنامه‌های دیگر» را ببندید."
                    )
                )
            }

            // پیامک پولی: ارسال پیامک همراه با اینترنت و بدون صفحهٔ کاربر
            if (sendsSms && hasNet && (noIcon || hiddenPerm)) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "ارسال پیامک پنهان",
                        "این برنامه بی‌آنکه آیکون یا صفحهٔ بازکردن داشته باشد می‌تواند پیامک بفرستد و به اینترنت وصل شود؛ نشانهٔ کلاهبرداری با پیامک پولی است.",
                        3,
                        "این برنامه را فوراً حذف کنید و صورت‌حساب پیامک را ببینید."
                    )
                )
            }

            // دسترس‌پذیری همراه با مسیر پشتی مجوز
            if (hiddenPerm && acc) {
                out.add(
                    ThreatFinding(
                        a.pkg, a.label,
                        "مسیر پشتی مجوز کنار دسترس‌پذیری",
                        "این برنامه دسترسی دسترس‌پذیری دارد و هم‌زمان مجوزهایی را در پشت صحنه باز نگه داشته است؛ نمونهٔ رایج ماندگاری بدافزار.",
                        3,
                        "دسترس‌پذیری را خاموش و برنامه را حذف کنید."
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
        val deepFindings = runBlocking {
            val gate = Semaphore(4)
            candidates.map { a ->
                async(Dispatchers.IO) {
                  try {
                    val dir = try {
                        ctx.packageManager.getApplicationInfo(a.pkg, 0).sourceDir
                    } catch (_: Exception) {
                        null
                    } ?: return@async emptyList<ThreatFinding>()
                    val res2 = gate.withPermit { ApkContentScan.scan(dir) }
                    val list = mutableListOf<ThreatFinding>()
                    for (ind in res2.indicators) {
                        when {
                            ind.startsWith("RANSOM:") -> list.add(
                                ThreatFinding(
                                    a.pkg, a.label,
                                    "نشانهٔ باج‌افزار در فایل برنامه",
                                    "در محتوای فایل این برنامه عبارت‌های مرتبط با قفل‌کردن فایل‌ها دیده شد (${ind.removePrefix("RANSOM:")}).",
                                    3,
                                    "این برنامه را باز نکنید و از گوشی حذف کنید؛ اگر فایل‌های شما از دسترس خارج شدند، از پشتیبان برگردانید."
                                )
                            )
                            ind.startsWith("ENTRY:") -> list.add(
                                ThreatFinding(
                                    a.pkg, a.label,
                                    "فایل‌های مشکوک داخل برنامه",
                                    "فایل‌هایی با نام مشکوک درون بستهٔ برنامه هست (${ind.removePrefix("ENTRY:")}).",
                                    2,
                                    "برنامه را بررسی و در صورت ناشناس بودن حذف کنید."
                                )
                            )
                            ind.startsWith("BANKSUM:") -> list.add(
                                ThreatFinding(
                                    a.pkg, a.label,
                                    "نشانه‌های بدافزار بانکی در فایل برنامه",
                                    "در کد این برنامه دسترسی دسترس‌پذیری، مدیر دستگاه و پنجرهٔ روی برنامه‌ها با هم دیده شد؛ ترکیب رایج سرقت رمز و پیامک بانکی.",
                                    3,
                                    "این برنامه را باز نکنید و حذفش کنید؛ رمزها و پیامک‌های بانکی را بررسی کنید."
                                )
                            )
                            ind.startsWith("EVASION:") && ind.contains("request_install_packages") -> list.add(
                                ThreatFinding(
                                    a.pkg, a.label,
                                    "نصب برنامه از داخل خودش",
                                    "کد برنامه می‌تواند بستهٔ نصبی تازه نصب یا خودش را پنهان کند.",
                                    2,
                                    "اگر برنامه ناشناس است حذفش کنید."
                                )
                            )
                        }
                    }
                    list
                  } catch (_: Throwable) {
                    emptyList()
                  }
                }
            }.awaitAll().flatten()
        }
        deep = candidates.size
        out.addAll(deepFindings)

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

    /** آیا این برنامه با کلید آزمایشی (Android Debug) امضا شده است؟ */
    private fun isDebugSigned(ctx: Context, pkg: String): Boolean {
        return try {
            @Suppress("DEPRECATION")
            val pi = ctx.packageManager.getPackageInfo(pkg, android.content.pm.PackageManager.GET_SIGNATURES)
            val sigs = pi.signatures ?: return false
            sigs.any { sig ->
                try {
                    val cf = java.security.cert.CertificateFactory.getInstance("X.509")
                    val cert = cf.generateCertificate(
                        java.io.ByteArrayInputStream(sig.toByteArray())
                    ) as java.security.cert.X509Certificate
                    cert.subjectDN?.name?.contains("Android Debug", ignoreCase = true) == true
                } catch (_: Exception) {
                    false
                }
            }
        } catch (_: Exception) {
            false
        }
    }
}