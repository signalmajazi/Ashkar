package ir.ashkar.app.widget

import android.app.ActivityManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import ir.ashkar.app.MainActivity
import ir.ashkar.app.R
import ir.ashkar.app.core.RamBooster
import ir.ashkar.app.core.StorageCleaner
import java.util.Locale

/**
 * ابزارک صفحهٔ اصلی آشکار: خالی‌کردن کش و آزادسازی رم با یک لمس.
 * کارها واقعی هستند: کش با StorageCleaner.clearOwnCache و رم با RamBooster.boost
 * (با Shizuku بستن کامل، در غیر این صورت killBackgroundProcesses) پاک می‌شوند.
 */
class RamWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { id -> update(ctx, mgr, id) }
    }

    override fun onReceive(ctx: Context, intent: Intent?) {
        super.onReceive(ctx, intent)
        when (intent?.action) {
            ACTION_CACHE, ACTION_RAM -> {
                val isRam = intent.action == ACTION_RAM
                val pending = goAsync()
                Thread {
                    try {
                        if (isRam) {
                            val pkgs = RamBooster.runningPackages(ctx)
                            val res = RamBooster.boost(ctx, pkgs)
                            val msg = when {
                                res.privileged && res.forceStopped > 0 ->
                                    "«${sizeShort(res.totalFreed)}» آزاد شد • ${fa(res.forceStopped.toString())} برنامه به‌طور کامل بسته شد"
                                res.totalFreed > 0L ->
                                    "«${sizeShort(res.totalFreed)}» آزاد شد • ${fa(res.closed.toString())} برنامه از پس‌زمینه بسته شد"
                                else ->
                                    "رم همین حالا خالی است • ${fa(res.closed.toString())} برنامه بررسی شد"
                            }
                            saveMsg(ctx, msg)
                        } else {
                            val freed = StorageCleaner.clearOwnCache(ctx)
                            saveMsg(
                                ctx,
                                if (freed > 0L) "«${sizeShort(freed)}» کش پاک شد"
                                else "کش آشکار همین حالا خالی است"
                            )
                        }
                    } catch (_: Exception) {
                        saveMsg(ctx, "انجام نشد؛ دوباره امتحان کن")
                    } finally {
                        updateAll(ctx)
                        pending.finish()
                    }
                }.start()
            }
        }
    }

    companion object {
        const val ACTION_CACHE = "ir.ashkar.app.widget.ACTION_CACHE"
        const val ACTION_RAM = "ir.ashkar.app.widget.ACTION_RAM"
        private const val PREFS = "ashkar_widget"
        private const val KEY_MSG = "last_msg"

        private fun updateAll(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx)
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, RamWidgetProvider::class.java))
                ids.forEach { id -> update(ctx, mgr, id) }
            } catch (_: Exception) {
            }
        }

        private fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            try {
                val rv = RemoteViews(ctx.packageName, R.layout.widget_ram)
                val msg = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY_MSG, null)
                rv.setTextViewText(
                    R.id.widget_status,
                    msg ?: "با یک لمس، کش و رم گوشی را خالی کن"
                )
                rv.setTextViewText(R.id.widget_ram_label, ramLabel(ctx))

                val open = Intent(ctx, MainActivity::class.java)
                open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                rv.setOnClickPendingIntent(
                    R.id.widget_title,
                    PendingIntent.getActivity(
                        ctx, 1, open,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )

                val cache = Intent(ctx, RamWidgetProvider::class.java).setAction(ACTION_CACHE)
                rv.setOnClickPendingIntent(
                    R.id.widget_cache,
                    PendingIntent.getBroadcast(
                        ctx, 2, cache,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
                val ram = Intent(ctx, RamWidgetProvider::class.java).setAction(ACTION_RAM)
                rv.setOnClickPendingIntent(
                    R.id.widget_boost,
                    PendingIntent.getBroadcast(
                        ctx, 3, ram,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
                mgr.updateAppWidget(id, rv)
            } catch (_: Exception) {
            }
        }

        private fun ramLabel(ctx: Context): String {
            return try {
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val mi = ActivityManager.MemoryInfo()
                am?.getMemoryInfo(mi)
                "${sizeShort(mi.availMem)} آزاد"
            } catch (_: Exception) {
                "رم"
            }
        }

        private fun saveMsg(ctx: Context, msg: String) {
            try {
                ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_MSG, msg).apply()
            } catch (_: Exception) {
            }
        }

        private fun fa(s: String): String =
            s.map { if (it in '0'..'9') (it.code + 0x660 - '0'.code).toChar() else it }.joinToString("")

        private fun sizeShort(v: Long): String {
            if (v <= 0L) return "۰"
            val mb = v / (1024.0 * 1024.0)
            return if (mb >= 1024.0) {
                fa(String.format(Locale.US, "%.1f", mb / 1024.0)) + " گیگ"
            } else {
                fa(String.format(Locale.US, "%.0f", mb)) + " مگ"
            }
        }
    }
}
