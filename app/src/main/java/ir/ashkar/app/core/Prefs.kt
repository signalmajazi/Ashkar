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
}
