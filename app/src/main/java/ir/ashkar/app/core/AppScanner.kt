package ir.ashkar.app.core

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build

/** نتیجهٔ یک اسکن کامل از برنامه‌های نصب‌شده */
data class ScanResult(
    val apps: List<AppEntry>,
    val sets: SpecialSets,
    val packages: List<Pair<Int, String>>
)

/** اسکن برنامه‌های نصب‌شده و امتیازدهی ریسک بر پایهٔ مجوزها و نشانه‌های رفتاری */
object AppScanner {

    private val STORES = setOf(
        "com.android.vending",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.sec.android.app.samsungapps",
        "com.huawei.appmarket",
        "com.xiaomi.market",
        "com.heytap.market",
        "com.oppo.market",
        "com.bbk.appstore",
        "com.tencent.android.qqdownloader",
        "com.amazon.venezia",
        "com.farsitel.bazaar",
        "ir.mservices.market"
    )

    private val DANGEROUS = setOf(
        "android.permission.CAMERA",
        "android.permission.RECORD_AUDIO",
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.ACCESS_COARSE_LOCATION",
        "android.permission.ACCESS_BACKGROUND_LOCATION",
        "android.permission.READ_SMS",
        "android.permission.RECEIVE_SMS",
        "android.permission.SEND_SMS",
        "android.permission.RECEIVE_MMS",
        "android.permission.READ_CALL_LOG",
        "android.permission.WRITE_CALL_LOG",
        "android.permission.CALL_PHONE",
        "android.permission.PROCESS_OUTGOING_CALLS",
        "android.permission.ANSWER_PHONE_CALLS",
        "android.permission.READ_CONTACTS",
        "android.permission.WRITE_CONTACTS",
        "android.permission.GET_ACCOUNTS",
        "android.permission.READ_CALENDAR",
        "android.permission.WRITE_CALENDAR",
        "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.WRITE_EXTERNAL_STORAGE",
        "android.permission.READ_MEDIA_IMAGES",
        "android.permission.READ_MEDIA_VIDEO",
        "android.permission.READ_MEDIA_AUDIO",
        "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
        "android.permission.READ_PHONE_STATE",
        "android.permission.READ_PHONE_NUMBERS",
        "android.permission.BODY_SENSORS",
        "android.permission.ACTIVITY_RECOGNITION",
        "android.permission.BLUETOOTH_SCAN",
        "android.permission.BLUETOOTH_CONNECT",
        "android.permission.NEARBY_WIFI_DEVICES",
        "android.permission.POST_NOTIFICATIONS"
    )

    fun scan(ctx: Context): ScanResult {
        val pm = ctx.packageManager
        val infos: List<PackageInfo> = try {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getInstalledPackages(
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            }
        } catch (_: Exception) {
            emptyList()
        }

        val packages: List<Pair<Int, String>> = infos.mapNotNull { pi ->
            val ai = pi.applicationInfo ?: return@mapNotNull null
            ai.uid to pi.packageName
        }
        val sets = SpecialAccess.detect(ctx, packages)
        val apps = infos.mapNotNull { pi ->
            val ai = pi.applicationInfo ?: return@mapNotNull null
            build(ctx, pm, pi, ai, sets)
        }
        return ScanResult(
            apps = apps.sortedWith(compareByDescending<AppEntry> { it.risk }.thenBy { it.label }),
            sets = sets,
            packages = packages
        )
    }

    private fun installSource(pm: PackageManager, pi: PackageInfo, pkg: String): String? {
        return try {
            if (Build.VERSION.SDK_INT >= 30) {
                pm.getInstallSourceInfo(pkg).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(pkg)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun build(
        ctx: Context,
        pm: PackageManager,
        pi: PackageInfo,
        ai: ApplicationInfo,
        sets: SpecialSets
    ): AppEntry? {
        val pkg = pi.packageName
        val perms = (pi.requestedPermissions ?: emptyArray()).toList()
        val system = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val debuggable = (ai.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val installer = installSource(pm, pi, pkg)
        val sideloaded = !system && (installer == null || installer !in STORES)
        val hasLauncher = try {
            pm.getLaunchIntentForPackage(pkg) != null
        } catch (_: Exception) {
            false
        }
        val label = try {
            pm.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            pkg
        }
        val dangerous = perms.filter { it in DANGEROUS }
        val special = buildList {
            if (pkg in sets.accessibility) add("accessibility")
            if (pkg in sets.notification) add("notification")
            if (pkg in sets.admin) add("admin")
            if (pkg in sets.overlay) add("overlay")
            if (pkg in sets.installUnknown) add("install")
        }

        val flags = mutableListOf<String>()
        if (!hasLauncher && !system) flags.add("بدون آیکون")
        if (sideloaded) flags.add("نصب خارج از استور")
        if (debuggable) flags.add("قابل دیباگ")
        if (ai.targetSdkVersion < 23) flags.add("هدف اندروید قدیمی")
        val smsInet = perms.contains("android.permission.READ_SMS") &&
            perms.contains("android.permission.INTERNET")
        val micInet = perms.contains("android.permission.RECORD_AUDIO") &&
            perms.contains("android.permission.INTERNET")
        val camMic = perms.contains("android.permission.CAMERA") &&
            perms.contains("android.permission.RECORD_AUDIO")
        if (smsInet) flags.add("خواندن پیامک + اینترنت")
        if (micInet) flags.add("میکروفن + اینترنت")
        if (camMic) flags.add("دوربین + میکروفن")
        if ("accessibility" in special) flags.add("سرویس دسترس‌پذیری")
        if ("notification" in special) flags.add("شنود اعلان‌ها")
        if ("admin" in special) flags.add("مدیر دستگاه")
        if ("overlay" in special) flags.add("پنجرهٔ روی برنامه‌ها")
        if ("install" in special) flags.add("اجازهٔ نصب برنامه")
        if (perms.contains("android.permission.PACKAGE_USAGE_STATS")) flags.add("آمار استفاده")

        var risk = 0
        if (dangerous.size >= 3) risk += 8
        if (dangerous.size >= 6) risk += 8
        if (dangerous.size >= 10) risk += 8
        if (perms.contains("android.permission.SYSTEM_ALERT_WINDOW")) risk += 6
        if ("overlay" in special) risk += 8
        if ("accessibility" in special) risk += 25
        if ("notification" in special) risk += 8
        if ("admin" in special) risk += 15
        if ("install" in special) risk += 6
        if (!hasLauncher && !system) risk += 25
        if (sideloaded) risk += 10
        if (debuggable) risk += 10
        if (ai.targetSdkVersion < 23) risk += 8
        if (smsInet) risk += 18
        if (micInet) risk += 10
        if (camMic) risk += 6
        if (perms.any {
                it == "android.permission.READ_CALL_LOG" ||
                    it == "android.permission.PROCESS_OUTGOING_CALLS"
            }
        ) risk += 6
        if (perms.any { it == "android.permission.ACCESS_BACKGROUND_LOCATION" }) risk += 6
        if (perms.any { it == "android.permission.READ_CONTACTS" } &&
            perms.any { it == "android.permission.INTERNET" }
        ) risk += 3
        risk = risk.coerceIn(0, 100)

        // آیکون‌ها عمداً در اسکن خوانده نمی‌شوند؛ هر برنامه فقط وقتی در فهرست دیده شود
        // آیکونش با تأخیر و روی رشتهٔ پس‌زمینه بارگذاری می‌شود (سرعت باز شدن و اسکن)
        val icon: Drawable? = null

        return AppEntry(
            pkg = pkg,
            label = label,
            system = system,
            enabled = ai.enabled,
            installer = installer,
            hasLauncher = hasLauncher,
            versionName = pi.versionName ?: "",
            targetSdk = ai.targetSdkVersion,
            permissions = perms,
            dangerous = dangerous,
            risk = risk,
            flags = flags,
            uid = ai.uid,
            special = special,
            icon = icon
        )
    }
}
