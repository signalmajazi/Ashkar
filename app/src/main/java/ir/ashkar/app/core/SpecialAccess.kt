package ir.ashkar.app.core

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.telecom.TelecomManager
import android.provider.Telephony
import android.view.inputmethod.InputMethodManager

/** مجموعهٔ برنامه‌هایی که دسترسی ویژه دارند */
data class SpecialSets(
    val accessibility: Set<String> = emptySet(),
    val notification: Set<String> = emptySet(),
    val admin: Set<String> = emptySet(),
    val overlay: Set<String> = emptySet(),
    val installUnknown: Set<String> = emptySet(),
    val usage: Set<String> = emptySet()
)

/** کشف و گزارش دسترسی‌های ویژهٔ گوشی */
object SpecialAccess {

    /** رشتهٔ op نصب از منابع ناشناس (در SDK به‌صورت ثابت عمومی نیست) */
    private const val OPSTR_REQUEST_INSTALL_PACKAGES = "android:request_install_packages"

    fun accessibilityPackages(ctx: Context): Set<String> {
        val out = mutableSetOf<String>()
        try {
            val enabled = Settings.Secure.getInt(
                ctx.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0
            )
            if (enabled == 1) {
                val list = Settings.Secure.getString(
                    ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: ""
                list.split(':').forEach { flat ->
                    val comp = ComponentName.unflattenFromString(flat)
                    if (comp != null) out.add(comp.packageName)
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun notificationListenerPackages(ctx: Context): Set<String> {
        val out = mutableSetOf<String>()
        try {
            val list = Settings.Secure.getString(
                ctx.contentResolver, "enabled_notification_listeners"
            ) ?: ""
            list.split(':').forEach { flat ->
                val comp = ComponentName.unflattenFromString(flat)
                if (comp != null) out.add(comp.packageName)
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun deviceAdminPackages(ctx: Context): Set<String> {
        val out = mutableSetOf<String>()
        try {
            val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            dpm.activeAdmins?.forEach { out.add(it.packageName) }
        } catch (_: Exception) {
        }
        return out
    }

    private fun checkOp(ctx: Context, op: String, uid: Int, pkg: String): Boolean {
        return try {
            val appOps = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= 29) {
                appOps.unsafeCheckOpNoThrow(op, uid, pkg)
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(op, uid, pkg)
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    /** آیا عملیات سیستمی (AppOps) برای این بسته باز است؟ برای مقایسه با وضعیت ظاهری مجوز */
    fun opAllowed(ctx: Context, op: String, uid: Int, pkg: String): Boolean =
        checkOp(ctx, op, uid, pkg)

    fun hasUsageAccess(ctx: Context): Boolean {
        return checkOp(ctx, AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
    }

    /** یک بار روی فهرست (uid, package) همهٔ دسترسی‌های ویژه را استخراج می‌کند */
    fun detect(ctx: Context, packages: List<Pair<Int, String>>): SpecialSets {
        val overlay = mutableSetOf<String>()
        val install = mutableSetOf<String>()
        val usage = mutableSetOf<String>()
        for ((uid, pkg) in packages) {
            if (pkg == ctx.packageName) continue
            if (checkOp(ctx, AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, uid, pkg)) overlay.add(pkg)
            if (checkOp(ctx, OPSTR_REQUEST_INSTALL_PACKAGES, uid, pkg)) install.add(pkg)
            if (checkOp(ctx, AppOpsManager.OPSTR_GET_USAGE_STATS, uid, pkg)) usage.add(pkg)
        }
        return SpecialSets(
            accessibility = accessibilityPackages(ctx),
            notification = notificationListenerPackages(ctx),
            admin = deviceAdminPackages(ctx),
            overlay = overlay,
            installUnknown = install,
            usage = usage
        )
    }

    fun openSettings(ctx: Context, key: String) {
        val intent = when (key) {
            "accessibility" -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            "notification" -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            "admin" -> Intent(Settings.ACTION_SECURITY_SETTINGS)
            "overlay" -> Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + ctx.packageName)
            )
            "install" -> Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + ctx.packageName)
            )
            "usage" -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            "battery" -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            "vpn" -> Intent(Settings.ACTION_VPN_SETTINGS)
            "default_apps" -> Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
            "input" -> Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
            "apps" -> Intent(Settings.ACTION_APPLICATION_SETTINGS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }
        try {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            try {
                ctx.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
        }
    }

    /** ساخت فهرست کارت‌های «دسترسی‌های ویژه» */
    fun build(ctx: Context, sets: SpecialSets, packages: List<Pair<Int, String>>): List<AccessItem> {
        val out = mutableListOf<AccessItem>()

        out.add(
            AccessItem(
                key = "accessibility",
                title = "سرویس‌های دسترس‌پذیری",
                desc = "می‌توانند صفحهٔ گوشی را بخوانند و روی آن کلیک کنند؛ حساس‌ترین دسترسی گوشی",
                packages = sets.accessibility.toList(),
                level = if (sets.accessibility.isEmpty()) 0 else 3,
                settingsAction = "accessibility"
            )
        )
        out.add(
            AccessItem(
                key = "notification",
                title = "شنود اعلان‌ها",
                desc = "همهٔ اعلان‌ها و کدهای پیامک را می‌خوانند",
                packages = sets.notification.toList(),
                level = if (sets.notification.isEmpty()) 0 else 2,
                settingsAction = "notification"
            )
        )
        out.add(
            AccessItem(
                key = "admin",
                title = "مدیر دستگاه",
                desc = "می‌توانند گوشی را قفل یا پاک کنند و قوانین امنیتی بگذارند",
                packages = sets.admin.toList(),
                level = if (sets.admin.isEmpty()) 0 else 3,
                settingsAction = "admin"
            )
        )
        out.add(
            AccessItem(
                key = "overlay",
                title = "پنجرهٔ روی برنامه‌ها",
                desc = "پنجره‌ای روی صفحهٔ برنامه‌ها نمایش می‌دهند؛ برای کلاهبرداری و پوشاندن صفحه استفاده می‌شود",
                packages = sets.overlay.toList(),
                level = if (sets.overlay.isEmpty()) 0 else 2,
                settingsAction = "overlay"
            )
        )
        out.add(
            AccessItem(
                key = "install",
                title = "نصب برنامه از منابع ناشناس",
                desc = "اجازهٔ نصب برنامهٔ تازه بدون تأیید فروشگاه",
                packages = sets.installUnknown.toList(),
                level = if (sets.installUnknown.isEmpty()) 0 else 2,
                settingsAction = "install"
            )
        )

        val usagePkgs = (sets.usage + listOf(ctx.packageName)).distinct()
        out.add(
            AccessItem(
                key = "usage",
                title = "آمار استفاده از برنامه‌ها",
                desc = "برنامه‌هایی که می‌توانند ببینند چه زمانی کدام برنامه باز شده است",
                packages = usagePkgs,
                level = if (sets.usage.isEmpty()) 0 else 2,
                settingsAction = "usage"
            )
        )

        val battery = mutableListOf<String>()
        try {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            for ((_, pkg) in packages) {
                if (pm.isIgnoringBatteryOptimizations(pkg)) battery.add(pkg)
            }
        } catch (_: Exception) {
        }
        out.add(
            AccessItem(
                key = "battery",
                title = "معاف از بهینه‌سازی باتری",
                desc = "در پس‌زمینه بی‌محدودیت اجرا می‌شوند و کمتر از باتری خرج می‌کنند",
                packages = battery.distinct(),
                level = if (battery.isEmpty()) 0 else 1,
                settingsAction = "battery"
            )
        )

        var vpnActive = false
        try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            vpnActive = caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) == true
        } catch (_: Exception) {
        }
        out.add(
            AccessItem(
                key = "vpn",
                title = "VPN فعال",
                desc = if (vpnActive) "در حال حاضر یک VPN فعال است و ترافیک از آن عبور می‌کند"
                else "VPN فعالی روی گوشی نیست",
                packages = if (vpnActive) listOf("vpn") else emptyList(),
                level = if (vpnActive) 1 else 0,
                settingsAction = "vpn"
            )
        )

        val sms = mutableListOf<String>()
        try {
            Telephony.Sms.getDefaultSmsPackage(ctx)?.let { sms.add(it) }
        } catch (_: Exception) {
        }
        out.add(
            AccessItem(
                key = "default_sms",
                title = "برنامهٔ پیامک پیش‌فرض",
                desc = "تنها برنامه‌ای که می‌تواند پیامک شما را بخواند و ارسال کند",
                packages = sms,
                level = if (sms.isEmpty()) 0 else 1,
                settingsAction = "default_apps"
            )
        )

        val dialer = mutableListOf<String>()
        try {
            val tm = ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            tm.defaultDialerPackage?.let { dialer.add(it) }
        } catch (_: Exception) {
        }
        out.add(
            AccessItem(
                key = "dialer",
                title = "برنامهٔ تماس پیش‌فرض",
                desc = "تنها برنامه‌ای که تماس‌ها را برقرار می‌کند",
                packages = dialer,
                level = if (dialer.isEmpty()) 0 else 1,
                settingsAction = "default_apps"
            )
        )

        val keyboards = mutableListOf<String>()
        try {
            val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.enabledInputMethodList.forEach { keyboards.add(it.packageName) }
        } catch (_: Exception) {
        }
        out.add(
            AccessItem(
                key = "input",
                title = "کیبوردهای فعال",
                desc = "کیبوردها هر چه تایپ می‌کنید می‌بینند",
                packages = keyboards.distinct(),
                level = if (keyboards.isEmpty()) 0 else 1,
                settingsAction = "input"
            )
        )

        // بسته‌های تعریف‌شده در مانیفست که دوست داریم در کنارشان نمایش داده شوند
        val selfOverlay = try {
            Settings.canDrawOverlays(ctx)
        } catch (_: Exception) {
            false
        }
        val selfItemKey = if (selfOverlay) "self_overlay" else null
        if (selfItemKey != null) {
            out.add(
                AccessItem(
                    key = "self_overlay",
                    title = "پنجرهٔ روی برنامه‌ها (خود آشکار)",
                    desc = "دسترسی نمایش روی سایر برنامه‌ها برای خود آشکار فعال است",
                    packages = listOf(ctx.packageName),
                    level = 1,
                    settingsAction = "overlay"
                )
            )
        }
        return out
    }
}
