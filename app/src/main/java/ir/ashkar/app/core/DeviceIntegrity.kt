package ir.ashkar.app.core

import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** بررسی سلامت و یکپارچگی خود دستگاه */
object DeviceIntegrity {

    private val ROOT_PATHS = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/system/sd/xbin/su",
        "/system/app/Superuser.apk",
        "/data/local/bin/su",
        "/data/local/xbin/su",
        "/data/local/su"
    )

    fun scan(ctx: Context): List<IntegrityItem> {
        val out = mutableListOf<IntegrityItem>()
        val cr = ctx.contentResolver

        // روت یا رام دست‌کاری‌شده
        val suFound = ROOT_PATHS.any { p ->
            try {
                File(p).exists()
            } catch (_: Exception) {
                false
            }
        }
        val testKeys = (Build.TAGS ?: "").contains("test-keys")
        val rooted = suFound || testKeys
        out.add(
            IntegrityItem(
                title = "وضعیت روت",
                detail = if (rooted) "نشانهٔ روت یا رام دست‌کاری‌شده دیده شد؛ امنیت گوشی کاهش می‌یابد"
                else "نشانه‌ای از روت دیده نشد",
                ok = !rooted
            )
        )

        // شبیه‌ساز
        val fp = Build.FINGERPRINT ?: ""
        val hw = Build.HARDWARE ?: ""
        val model = Build.MODEL ?: ""
        val emulator = fp.startsWith("generic") || fp.contains("emulator") ||
            hw.contains("goldfish") || hw.contains("ranchu") ||
            model.contains("sdk", ignoreCase = true) || model.contains("Emulator", ignoreCase = true)
        out.add(
            IntegrityItem(
                title = "دستگاه واقعی",
                detail = if (emulator) "این دستگاه شبیه‌ساز است" else "در حال اجرا روی دستگاه واقعی",
                ok = !emulator
            )
        )

        // گزینه‌های توسعه‌دهنده
        val dev = try {
            Settings.Global.getInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }
        out.add(
            IntegrityItem(
                title = "گزینه‌های توسعه‌دهنده",
                detail = if (dev) "فعال است؛ بهتر است پس از استفاده خاموش شود" else "خاموش است",
                ok = !dev
            )
        )

        // اشکال‌زدایی USB
        val adb = try {
            Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }
        out.add(
            IntegrityItem(
                title = "اشکال‌زدایی USB (ADB)",
                detail = if (adb) "فعال است؛ هر رایانه‌ای می‌تواند به گوشی متصل شود" else "خاموش است",
                ok = !adb
            )
        )

        // قفل صفحه
        val secureLock = try {
            val km = ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            km.isDeviceSecure
        } catch (_: Exception) {
            false
        }
        out.add(
            IntegrityItem(
                title = "قفل صفحه",
                detail = if (secureLock) "رمز، الگو یا اثر انگشت فعال است" else "قفل صفحه فعال نیست؛ گوشی در معرض دسترسی دیگران است",
                ok = secureLock
            )
        )

        // رمزنگاری حافظه
        val encrypted = try {
            val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val st = dpm.storageEncryptionStatus
            st == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE ||
                st == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_DEFAULT_KEY ||
                st == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER
        } catch (_: Exception) {
            false
        }
        out.add(
            IntegrityItem(
                title = "رمزنگاری حافظه",
                detail = if (encrypted) "حافظهٔ گوشی رمزنگاری شده است" else "وضعیت رمزنگاری نامشخص است",
                ok = encrypted
            )
        )

        // سطح وصلهٔ امنیتی
        val patch = Build.VERSION.SECURITY_PATCH ?: ""
        var oldPatch = false
        var patchDetail = if (patch.isEmpty()) "سطح وصلهٔ امنیتی نامشخص است" else "سطح وصلهٔ امنیتی: $patch"
        if (patch.isNotEmpty()) {
            try {
                val d: Date? = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(patch)
                if (d != null) {
                    val days = (System.currentTimeMillis() - d.time) / 86_400_000L
                    if (days > 365) {
                        oldPatch = true
                        patchDetail = "سطح وصلهٔ امنیتی $patch قدیمی‌تر از یک سال است"
                    }
                }
            } catch (_: Exception) {
            }
        }
        out.add(IntegrityItem("وصلهٔ امنیتی", patchDetail, !oldPatch && patch.isNotEmpty()))

        // تأیید برنامه‌ها (Play Protect)
        val verifier = try {
            Settings.Global.getInt(cr, "package_verifier_enable", 1) == 1
        } catch (_: Exception) {
            true
        }
        out.add(
            IntegrityItem(
                title = "تأیید برنامه‌ها (Play Protect)",
                detail = if (verifier) "فعال است" else "غیرفعال است؛ نصب برنامه‌های آلوده راحت‌تر می‌شود",
                ok = verifier
            )
        )

        // دسترسی‌های ویژهٔ پرخطر
        val sets = try {
            SpecialAccess.detect(ctx, emptyList())
        } catch (_: Exception) {
            SpecialSets()
        }
        out.add(
            IntegrityItem(
                title = "سرویس دسترس‌پذیری",
                detail = if (sets.accessibility.isEmpty()) "هیچ سرویس دسترس‌پذیری فعال نیست"
                else "${sets.accessibility.size} سرویس فعال است؛ این حساس‌ترین دسترسی گوشی است",
                ok = sets.accessibility.isEmpty()
            )
        )
        out.add(
            IntegrityItem(
                title = "مدیر دستگاه",
                detail = if (sets.admin.isEmpty()) "برنامه‌ای مدیر دستگاه نیست"
                else "${sets.admin.size} برنامه مدیر دستگاه هستند؛ می‌توانند قفل یا پاک کنند",
                ok = sets.admin.isEmpty()
            )
        )
        out.add(
            IntegrityItem(
                title = "خواندن اعلان‌ها",
                detail = if (sets.notification.isEmpty()) "برنامه‌ای اعلان‌ها را نمی‌خواند"
                else "${sets.notification.size} برنامه به اعلان‌های گوشی دسترسی دارند",
                ok = sets.notification.isEmpty()
            )
        )

        return out
    }
}
