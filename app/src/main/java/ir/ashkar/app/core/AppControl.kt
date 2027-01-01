package ir.ashkar.app.core

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Build

/** گیرندهٔ مدیر دستگاه؛ برای کنترل مجوز، تعلیق، مخفی‌سازی و قفل حذف برنامه‌های دیگر */
class AshkarDeviceAdminReceiver : DeviceAdminReceiver() {
    /** هنگام تلاش برای غیرفعال‌کردن مدیر دستگاه، هشدار امنیتی نشان داده می‌شود */
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "با غیرفعال‌کردن مدیر دستگاه، محافظت از آشکار و قفل حذف برنامه‌ها خاموش می‌شود. مطمئنی؟"
    }
}

/** کنترل برنامه‌های دیگر — فقط وقتی آشکار «مدیر دستگاه» باشد واقعاً کار می‌کند */
object AppControl {
    private val ADMIN_ACTIONS = listOf(
        "android.app.action.DEVICE_ADMIN_ENABLED",
        "android.app.action.DEVICE_ADMIN_DISABLED"
    )

    fun admin(ctx: Context): ComponentName =
        ComponentName(ctx, AshkarDeviceAdminReceiver::class.java)

    fun isDeviceOwner(ctx: Context): Boolean = try {
        val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        dpm.isDeviceOwnerApp(ctx.packageName)
    } catch (_: Exception) {
        false
    }

    fun isAdminActive(ctx: Context): Boolean = try {
        val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        dpm.isAdminActive(admin(ctx))
    } catch (_: Exception) {
        false
    }

    /** دستور ADB که کاربر باید یک‌بار روی گوشی خالی اجرا کند */
    fun ownerCommand(ctx: Context): String =
        "adb shell dpm set-device-owner ${ctx.packageName}/${AshkarDeviceAdminReceiver::class.java.name}"

    private fun dpm(ctx: Context): DevicePolicyManager? =
        ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager

    /** مجوزهای خطرناک (قابل نمایش/کنترل) یک برنامه */
    fun runtimePermissions(ctx: Context, pkg: String): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        try {
            val pi = ctx.packageManager.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
            val req = pi.requestedPermissions ?: emptyArray()
            val infos = pi.requestedPermissionsFlags ?: IntArray(0)
            for (i in req.indices) {
                val name = req[i]
                try {
                    val info = ctx.packageManager.getPermissionInfo(name, 0)
                    val level = info.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE
                    if (level == PermissionInfo.PROTECTION_DANGEROUS) {
                        val granted = infos.size > i &&
                            (infos[i] and android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                        out.add(name to if (granted) "granted" else "denied")
                    }
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
        return out.sortedBy { it.first }
    }

    /** دادن یا برداشتن مجوز یک برنامه؛ فقط مدیر دستگاه */
    fun setGrant(ctx: Context, pkg: String, perm: String, grant: Boolean): Boolean {
        if (!isDeviceOwner(ctx)) return false
        val d = dpm(ctx) ?: return false
        return try {
            val state = if (grant) DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED
            else DevicePolicyManager.PERMISSION_GRANT_STATE_DENIED
            val ok: Boolean = d.setPermissionGrantState(admin(ctx), pkg, perm, state)
            ok
        } catch (_: Exception) {
            false
        }
    }

    /** برداشتن و دوباره دادن مجوز (بازنشانی وضعیت به «پرسیدن از کاربر») */
    fun resetGrant(ctx: Context, pkg: String, perm: String): Boolean {
        if (!isDeviceOwner(ctx)) return false
        val d = dpm(ctx) ?: return false
        return try {
            val ok: Boolean = d.setPermissionGrantState(
                admin(ctx), pkg, perm, DevicePolicyManager.PERMISSION_GRANT_STATE_DEFAULT
            )
            ok
        } catch (_: Exception) {
            false
        }
    }

    /** اعلان‌ها را با برداشتن/دوباره دادن مجوز POST_NOTIFICATIONS کنترل می‌کند (اندروید ۱۳+) */
    fun canControlNotifications(): Boolean = Build.VERSION.SDK_INT >= 33

    fun setNotificationsGranted(ctx: Context, pkg: String, grant: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        return setGrant(ctx, pkg, "android.permission.POST_NOTIFICATIONS", grant)
    }

    fun isSuspended(ctx: Context, pkg: String): Boolean = try {
        if (Build.VERSION.SDK_INT < 28) false
        else dpm(ctx)?.isPackageSuspended(admin(ctx), pkg) ?: false
    } catch (_: Exception) {
        false
    }

    fun setSuspended(ctx: Context, pkg: String, suspended: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < 28 || !isDeviceOwner(ctx)) return false
        val d = dpm(ctx) ?: return false
        return try {
            val failed: Array<String>? = d.setPackagesSuspended(admin(ctx), arrayOf(pkg), suspended)
            failed == null
        } catch (_: Exception) {
            false
        }
    }

    fun isHidden(ctx: Context, pkg: String): Boolean = try {
        dpm(ctx)?.isApplicationHidden(admin(ctx), pkg) ?: false
    } catch (_: Exception) {
        false
    }

    fun setHidden(ctx: Context, pkg: String, hidden: Boolean): Boolean {
        if (!isDeviceOwner(ctx)) return false
        val d = dpm(ctx) ?: return false
        return try {
            val ok: Boolean = d.setApplicationHidden(admin(ctx), pkg, hidden)
            ok
        } catch (_: Exception) {
            false
        }
    }

    fun isUninstallBlocked(ctx: Context, pkg: String): Boolean = try {
        dpm(ctx)?.isUninstallBlocked(admin(ctx), pkg) ?: false
    } catch (_: Exception) {
        false
    }

    fun setUninstallBlocked(ctx: Context, pkg: String, blocked: Boolean): Boolean {
        if (!isDeviceOwner(ctx)) return false
        val d = dpm(ctx) ?: return false
        return try {
            d.setUninstallBlocked(admin(ctx), pkg, blocked)
            true
        } catch (_: Exception) {
            false
        }
    }

    /** حفاظت از خود آشکار: با مدیر دستگاه بودن، هیچ برنامه‌ای (حتی گوگل پلی) نمی‌تواند آشکار را حذف کند */
    fun isSelfProtected(ctx: Context): Boolean = isUninstallBlocked(ctx, ctx.packageName)

    fun setSelfProtected(ctx: Context, blocked: Boolean): Boolean =
        setUninstallBlocked(ctx, ctx.packageName, blocked)

    /** برنامه‌های اینترنتی‌مسدودشده در فایروال VPN */
    fun blockedApps(): Set<String> = Prefs.blockedApps

    fun setInternetBlocked(ctx: Context, pkg: String, blocked: Boolean): Set<String> {
        val s = Prefs.blockedApps.toMutableSet()
        if (blocked) s.add(pkg) else s.remove(pkg)
        // حداکثر ۳۰ برنامه برای ماندن در محدودیت‌های VPN اندروید
        val trimmed: Set<String> = if (s.size > 30) s.toList().takeLast(30).toSet() else s.toSet()
        Prefs.blockedApps = trimmed
        return trimmed
    }
}
