package ir.ashkar.app.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.IBinder
import ir.ashkar.app.IForceStopService
import rikka.shizuku.Shizuku
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * بستن کامل برنامه‌های دیگر (مثل «امنیت شیائومی») از راه Shizuku.
 *
 * چرا لازم است: امنیت شیائومی یک برنامهٔ سیستمی است و مجوز ویژهٔ
 * android.permission.FORCE_STOP_PACKAGES را دارد و با آن
 * ActivityManager.forceStopPackage را صدا می‌زند. اندروید این مجوز
 * (signature|privileged) را به برنامه‌های عادی نمی‌دهد؛ فقط پوستهٔ ADB
 * (uid 2000) آن را دارد. آشکار با Shizuku همان پوسته را در اختیار می‌گیرد:
 * یک «سرویس کاربری» (ForceStopUserService) با uid پوسته اجرا می‌شود و
 * دستور «am force-stop» را برای برنامه‌ها اجرا می‌کند — بدون روت.
 */
object PrivilegedStop {

    const val REQ_CODE = 4211
    private const val SHIZUKU_PKG = "moe.shizuku.privileged.api"

    enum class State { NOT_INSTALLED, NOT_RUNNING, NO_PERMISSION, READY }

    private val lock = Any()

    @Volatile
    private var service: IForceStopService? = null

    @Volatile
    private var waiter: CountDownLatch? = null

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            var s: IForceStopService? = null
            try {
                if (binder != null && binder.pingBinder()) {
                    s = IForceStopService.Stub.asInterface(binder)
                }
            } catch (_: Throwable) {
                s = null
            }
            service = s
            waiter?.countDown()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
        }
    }

    /** آیا برنامهٔ Shizuku روی گوشی نصب است؟ */
    fun isInstalled(ctx: Context): Boolean {
        return try {
            @Suppress("DEPRECATION")
            ctx.packageManager.getPackageInfo(SHIZUKU_PKG, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    /** وضعیت فعلی Shizuku برای نمایش در صفحهٔ رم */
    fun state(ctx: Context): State {
        if (!isInstalled(ctx)) return State.NOT_INSTALLED
        return try {
            if (!Shizuku.pingBinder()) return State.NOT_RUNNING
            val granted = if (Shizuku.isPreV11()) {
                true
            } else {
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }
            if (granted) State.READY else State.NO_PERMISSION
        } catch (_: Throwable) {
            State.NOT_RUNNING
        }
    }

    /** درخواست اجازه از Shizuku (باید از نخ اصلی صدا زده شود) */
    fun requestPermission() {
        try {
            Shizuku.requestPermission(REQ_CODE)
        } catch (_: Throwable) {
        }
    }

    fun addListener(l: Shizuku.OnRequestPermissionResultListener) {
        try {
            Shizuku.addRequestPermissionResultListener(l)
        } catch (_: Throwable) {
        }
    }

    fun removeListener(l: Shizuku.OnRequestPermissionResultListener) {
        try {
            Shizuku.removeRequestPermissionResultListener(l)
        } catch (_: Throwable) {
        }
    }

    private fun ready(): Boolean {
        return try {
            if (!Shizuku.pingBinder()) return false
            Shizuku.isPreV11() || Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    private fun buildArgs(ctx: Context): Shizuku.UserServiceArgs {
        val versionCode = try {
            @Suppress("DEPRECATION")
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionCode
        } catch (_: Exception) {
            1
        }
        val debuggable = try {
            (ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        } catch (_: Exception) {
            false
        }
        return Shizuku.UserServiceArgs(
            ComponentName(ctx.packageName, ForceStopUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("service")
            .debuggable(debuggable)
            .version(versionCode)
            .tag("ashkar-force-stop")
    }

    /** اتصال به سرویس کاربری (با uid پوسته)؛ در صورت موفقیت سرویس را برمی‌گرداند */
    private fun ensureService(ctx: Context): IForceStopService? {
        service?.let { return it }
        synchronized(lock) {
            service?.let { return it }
            if (!ready()) return null
            try {
                if (Shizuku.getVersion() < 10) return null
            } catch (_: Throwable) {
                return null
            }
            val latch = CountDownLatch(1)
            waiter = latch
            try {
                Shizuku.bindUserService(buildArgs(ctx), connection)
                latch.await(8, TimeUnit.SECONDS)
            } catch (_: Throwable) {
            } finally {
                waiter = null
            }
            return service
        }
    }

    /**
     * بستن کامل برنامه‌ها با «am force-stop» که با uid پوستهٔ ADB اجرا می‌شود.
     * خروجی: تعداد برنامه‌هایی که با موفقیت بسته شدند.
     */
    fun forceStop(ctx: Context, packages: List<String>): Int {
        if (packages.isEmpty() || !ready()) return 0
        val safe = packages.filter { Regex("^[A-Za-z0-9_.]+$").matches(it) }
        if (safe.isEmpty()) return 0
        val array = safe.toTypedArray()
        try {
            val svc = ensureService(ctx) ?: return 0
            val first = svc.forceStop(array)
            if (first > 0) return first
            // شاید سرویس قدیمی از بین رفته باشد؛ یک بار اتصال تازه
            service = null
            val again = ensureService(ctx) ?: return first
            return again.forceStop(array)
        } catch (_: Throwable) {
            service = null
            return try {
                ensureService(ctx)?.forceStop(array) ?: 0
            } catch (_: Throwable) {
                0
            }
        }
    }

    /** باز کردن برنامهٔ Shizuku */
    fun openShizuku(ctx: Context) {
        try {
            val i = ctx.packageManager.getLaunchIntentForPackage(SHIZUKU_PKG) ?: return
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        } catch (_: Exception) {
        }
    }

    /** باز کردن صفحهٔ راهنمای Shizuku در مرورگر گوشی */
    fun openWebsite(ctx: Context) {
        try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/"))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        } catch (_: Exception) {
        }
    }
}
