package ir.ashkar.app.core

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build

/** مصرف شبکهٔ یک برنامه در بازهٔ انتخابی */
data class AppNet(
    val pkg: String,
    val label: String,
    val uid: Int,
    val wifiRx: Long,
    val wifiTx: Long,
    val mobileRx: Long,
    val mobileTx: Long
) {
    val total: Long get() = wifiRx + wifiTx + mobileRx + mobileTx
}

/** خلاصهٔ کل ترافیک */
data class TrafficTotals(val rx: Long, val tx: Long)

/** آمار مصرف شبکهٔ برنامه‌ها؛ نیازمند دسترسی «آمار استفاده» است */
object NetworkMonitor {

    private const val DAY = 24L * 60L * 60L * 1000L

    fun totalsSinceBoot(): TrafficTotals {
        val rx = try { android.net.TrafficStats.getTotalRxBytes() } catch (_: Exception) { -1L }
        val tx = try { android.net.TrafficStats.getTotalTxBytes() } catch (_: Exception) { -1L }
        return TrafficTotals(if (rx > 0) rx else 0L, if (tx > 0) tx else 0L)
    }

    private fun aggregate(ctx: Context, type: Int, start: Long, end: Long): Map<Int, LongArray> {
        val out = mutableMapOf<Int, LongArray>()
        if (Build.VERSION.SDK_INT < 23) return out
        try {
            val nsm = ctx.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
                ?: return out
            val stats: NetworkStats = nsm.querySummary(type, null, start, end)
            try {
                val bucket = NetworkStats.Bucket()
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    val uid = bucket.uid
                    val arr = out.getOrPut(uid) { longArrayOf(0L, 0L) }
                    arr[0] += bucket.rxBytes
                    arr[1] += bucket.txBytes
                }
            } finally {
                try {
                    stats.close()
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    /**
     * مصرف هر برنامه در [days] روز گذشته.
     * اگر دسترسی آمار استفاده نباشد، نقشه‌های خالی برمی‌گردد و رابط کاربر پیام راهنما نشان می‌دهد.
     */
    fun perApp(ctx: Context, apps: List<AppEntry>, days: Int = 7): List<AppNet> {
        val end = System.currentTimeMillis()
        val start = end - days * DAY
        val wifi = aggregate(ctx, ConnectivityManager.TYPE_WIFI, start, end)
        val mobile = aggregate(ctx, ConnectivityManager.TYPE_MOBILE, start, end)

        val byUid = apps.groupBy { it.uid }
        val out = mutableListOf<AppNet>()
        val uids = (wifi.keys + mobile.keys).toSet()
        for (uid in uids) {
            val list = byUid[uid]
            if (list.isNullOrEmpty()) continue
            val app = list.firstOrNull { it.pkg == ctx.packageName } ?: list.first()
            val w = wifi[uid] ?: longArrayOf(0L, 0L)
            val m = mobile[uid] ?: longArrayOf(0L, 0L)
            val item = AppNet(
                pkg = app.pkg,
                label = app.label,
                uid = uid,
                wifiRx = w[0], wifiTx = w[1],
                mobileRx = m[0], mobileTx = m[1]
            )
            if (item.total > 0) out.add(item)
        }
        return out.sortedByDescending { it.total }
    }
}
