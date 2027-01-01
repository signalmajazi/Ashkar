package ir.ashkar.app.core

import androidx.annotation.Keep
import ir.ashkar.app.IForceStopService
import java.util.concurrent.TimeUnit

/**
 * سرویس کاربری Shizuku که با uid پوستهٔ ADB (۲۰۰۰) اجرا می‌شود.
 * چون پوستهٔ ADB مجوز FORCE_STOP_PACKAGES دارد، این سرویس می‌تواند
 * ActivityManager.forceStopPackage را همان‌طور که «امنیت شیائومی» صدا می‌زند
 * اجرا کند و برنامه‌ها را کامل ببندد. اگر فراخوانی مستقیم نشد،
 * دستور «am force-stop» را اجرا می‌کند.
 *
 * Shizuku این کلاس را خودش از APK آشکار می‌سازد؛ سازندهٔ بدون پارامتر لازم است.
 */
class ForceStopUserService : IForceStopService.Stub {

    @Keep
    constructor() : super()

    private val pkgRegex = Regex("^[A-Za-z0-9_.]+$")

    override fun forceStop(packages: Array<out String>?): Int {
        val list: Array<out String> = packages ?: return 0
        var closed = 0
        for (i in list.indices) {
            val pkg: String = try {
                list[i] as String?
            } catch (_: Throwable) {
                null
            } ?: continue
            if (!pkgRegex.matches(pkg)) continue
            if (stopDirect(pkg)) {
                closed++
            } else if (stopViaShell(pkg)) {
                closed++
            }
        }
        return closed
    }

    /**
     * فراخوانی مستقیم ActivityManager.forceStopPackage (همان مسیر امنیت شیائومی).
     * در فرایند سرویس کاربری محدودیت APIهای غیرعمومی اعمال نمی‌شود.
     */
    private fun stopDirect(pkg: String): Boolean {
        return try {
            val amClass = Class.forName("android.app.ActivityManager")
            val service = amClass.getMethod("getService").invoke(null) ?: return false
            val userId = try {
                val uh = Class.forName("android.os.UserHandle")
                uh.getMethod("myUserId").invoke(null) as Int
            } catch (_: Throwable) {
                0
            }
            val method = service.javaClass.getMethod(
                "forceStopPackage",
                String::class.java,
                Int::class.javaPrimitiveType
            )
            method.invoke(service, pkg, userId)
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** پشتیبان: اجرای «am force-stop» با uid پوسته */
    private fun stopViaShell(pkg: String): Boolean {
        return try {
            val pb = ProcessBuilder("/system/bin/am", "force-stop", pkg)
            pb.redirectErrorStream(true)
            val proc = pb.start()
            val finished = proc.waitFor(6, TimeUnit.SECONDS)
            if (!finished) {
                try {
                    proc.destroy()
                } catch (_: Throwable) {
                }
                return false
            }
            try {
                while (proc.inputStream.available() > 0) proc.inputStream.read()
            } catch (_: Throwable) {
            }
            proc.exitValue() == 0
        } catch (_: Throwable) {
            false
        }
    }

    override fun destroy() {
        exit()
    }

    override fun exit() {
        try {
            System.exit(0)
        } catch (_: Throwable) {
        }
    }
}
