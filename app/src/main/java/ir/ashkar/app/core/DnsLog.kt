package ir.ashkar.app.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** یک پرس‌وجوی DNS که از تونل آشکار گذشته است */
data class DnsEntry(
    val ts: Long,
    val host: String,
    val blocked: Boolean
)

/** فهرست دامنه‌های شناخته‌شدهٔ ردیاب/تبلیغاتی و ثبت پرس‌وجوهای DNS */
object DnsLog {
    private const val MAX = 400

    /** دامنه‌های تبلیغاتی و ردیاب؛ اگر دامنه به یکی از این‌ها ختم شود مسدود می‌شود */
    val BLOCKLIST: List<String> = listOf(
        "doubleclick.net",
        "google-analytics.com",
        "googletagmanager.com",
        "googletagservices.com",
        "googleadservices.com",
        "app-measurement.com",
        "analytics.google.com",
        "graph.facebook.com",
        "an.facebook.com",
        "facebook.com/tr",
        "appsflyer.com",
        "adjust.com",
        "adjust.io",
        "kochava.com",
        "branch.io",
        "applovin.com",
        "applvn.com",
        "unityads.unity3d.com",
        "unity3d.com",
        "ironsrc.com",
        "supersonicads.com",
        "adaptv.advertising.com",
        "adsrvr.org",
        "adnxs.com",
        "ads.twitter.com",
        "ads.yahoo.com",
        "advertising.com",
        "adcolony.com",
        "chartboost.com",
        "inmobi.com",
        "mopub.com",
        "vungle.com",
        "tapjoy.com",
        "startappservice.com",
        "mintegral.com",
        "mobvista.com",
        "criteo.com",
        "criteo.net",
        "taboola.com",
        "outbrain.com",
        "scorecardresearch.com",
        "qualtrics.com",
        "mixpanel.com",
        "amplitude.com",
        "segment.io",
        "segment.com",
        "braze.com",
        "onesignal.com",
        "pushwoosh.com",
        "clevertap.com",
        "yandex.com/metrika",
        "appmetrica.yandex.com",
        "umeng.com",
        "miui.com/ad",
        "ads.mi.com",
        "ad.xiaomi.com",
        "tracking.miui.com",
        "samsungads.com",
        "ad.samsungadhub.com"
    )

    private var cache: MutableList<DnsEntry>? = null
    private var sp: android.content.SharedPreferences? = null

    fun init(ctx: Context) {
        if (sp == null) {
            sp = ctx.applicationContext.getSharedPreferences("ashkar_dns", Context.MODE_PRIVATE)
        }
    }

    fun matchesBlocklist(host: String): Boolean {
        val h = host.lowercase().trimEnd('.')
        return BLOCKLIST.any { d ->
            if (d.contains('/')) h == d else (h == d || h.endsWith(".$d"))
        }
    }

    fun load(): List<DnsEntry> {
        cache?.let { return it.toList() }
        val out = mutableListOf<DnsEntry>()
        try {
            val arr = JSONArray(sp?.getString("log", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    DnsEntry(
                        ts = o.optLong("ts"),
                        host = o.optString("host"),
                        blocked = o.optBoolean("blocked")
                    )
                )
            }
        } catch (_: Exception) {
        }
        cache = out
        return out.toList()
    }

    fun add(host: String, blocked: Boolean) {
        val list = (cache ?: load()).toMutableList()
        list.add(0, DnsEntry(System.currentTimeMillis(), host, blocked))
        val trimmed = list.take(MAX)
        cache = trimmed.toMutableList()
        save(trimmed)
    }

    fun clear() {
        cache = mutableListOf()
        save(emptyList())
    }

    private fun save(list: List<DnsEntry>) {
        try {
            val arr = JSONArray()
            list.forEach { e ->
                val o = JSONObject()
                o.put("ts", e.ts)
                o.put("host", e.host)
                o.put("blocked", e.blocked)
                arr.put(o)
            }
            sp?.edit()?.putString("log", arr.toString())?.apply()
        } catch (_: Exception) {
        }
    }
}
