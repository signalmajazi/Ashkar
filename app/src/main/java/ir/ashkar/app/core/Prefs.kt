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

    /** dark | light | system */
    var themeMode: String
        get() = sp.getString("theme_mode", "dark") ?: "dark"
        set(v) { sp.edit().putString("theme_mode", v).apply() }

    var blockTrackers: Boolean
        get() = sp.getBoolean("block_trackers", true)
        set(v) { sp.edit().putBoolean("block_trackers", v).apply() }

    var snapshotsJson: String
        get() = sp.getString("snapshots_json", "[]") ?: "[]"
        set(v) { sp.edit().putString("snapshots_json", v).apply() }
}
