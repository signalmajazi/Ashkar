package ir.ashkar.app.core

import android.content.Context
import android.content.SharedPreferences

/** تنظیمات سبک و ماندگار آشکار (فقط روی خود دستگاه) */
object Prefs {
    private const val FILE = "ashkar_prefs"
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        if (!::sp.isInitialized) {
            sp = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        }
    }

    /** dark | light | system — پیش‌فرض روشن است */
    var themeMode: String
        get() = sp.getString("theme_mode_v2", "light") ?: "light"
        set(v) { sp.edit().putString("theme_mode_v2", v).apply() }

    var blockTrackers: Boolean
        get() = sp.getBoolean("block_trackers", true)
        set(v) { sp.edit().putBoolean("block_trackers", v).apply() }

    var snapshotsJson: String
        get() = sp.getString("snapshots_json", "[]") ?: "[]"
        set(v) { sp.edit().putString("snapshots_json", v).apply() }

    /** آیا راهنمای اولیهٔ مجوزها یک بار دیده شده است */
    var onboardingDone: Boolean
        get() = sp.getBoolean("onboarding_done", false)
        set(v) { sp.edit().putBoolean("onboarding_done", v).apply() }

    /** برنامه‌هایی که اینترنتشان با فایروال VPN قطع شده است */
    var blockedApps: Set<String>
        get() = sp.getStringSet("blocked_apps", emptySet())?.toSet() ?: emptySet()
        set(v) { sp.edit().putStringSet("blocked_apps", v).apply() }

    /** آخرین نسخه‌ای که کاربر برایش به‌روزرسانی دیده است */
    var lastSeenUpdate: Int
        get() = sp.getInt("last_seen_update", 0)
        set(v) { sp.edit().putInt("last_seen_update", v).apply() }

    /** آیا کاربر پایشگر شبکه را روشن خواسته است (جلوگیری از روشن‌شدن ناخواسته پس از پایان سرویس) */
    var vpnWanted: Boolean
        get() = sp.getBoolean("vpn_wanted", false)
        set(v) { sp.edit().putBoolean("vpn_wanted", v).apply() }

    /** قفل برنامه: قفل با اثر انگشت و/یا رمز عددی */
    var lockEnabled: Boolean
        get() = sp.getBoolean("lock_enabled", false)
        set(v) { sp.edit().putBoolean("lock_enabled", v).apply() }

    var lockBiometric: Boolean
        get() = sp.getBoolean("lock_biometric", true)
        set(v) { sp.edit().putBoolean("lock_biometric", v).apply() }

    /** هش رمز عددی؛ خود رمز ذخیره نمی‌شود */
    var lockPinHash: String
        get() = sp.getString("lock_pin_hash", "") ?: ""
        set(v) { sp.edit().putString("lock_pin_hash", v).apply() }

    /** زمان قفل‌شدن پس از رفتن به پس‌زمینه: immediate | 1min | 5min | 15min */
    var lockDelay: String
        get() = sp.getString("lock_delay", "immediate") ?: "immediate"
        set(v) { sp.edit().putString("lock_delay", v).apply() }

    /** جلوگیری از عکس‌گرفتن و پیش‌نمایش در فهرست برنامه‌های اخیر (FLAG_SECURE) */
    var lockSecure: Boolean
        get() = sp.getBoolean("lock_secure", false)
        set(v) { sp.edit().putBoolean("lock_secure", v).apply() }

    /** قفل‌شدن با خاموش‌شدن صفحه یا رفتن به پس‌زمینهٔ کامل */
    var lockOnScreenOff: Boolean
        get() = sp.getBoolean("lock_on_screen_off", true)
        set(v) { sp.edit().putBoolean("lock_on_screen_off", v).apply() }

    /** زمانی که برنامه به پس‌زمینه رفت یا صفحه خاموش شد؛ ۰ یعنی در پیش‌زمینه و باز است */
    var lockBgAt: Long
        get() = sp.getLong("lock_bg_at", 0L)
        set(v) { sp.edit().putLong("lock_bg_at", v).apply() }

    /** قفل صفحه باید همین حالا نمایش داده شود (ماندگار؛ فقط با بازکردن پاک می‌شود) */
    var lockActive: Boolean
        get() = sp.getBoolean("lock_active", false)
        set(v) { sp.edit().putBoolean("lock_active", v).apply() }
}
