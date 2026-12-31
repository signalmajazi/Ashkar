package ir.ashkar.app.core

import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile

/** جست‌وجوی SDKهای ردیاب و تبلیغاتی داخل APK برنامه‌ها (روی خود دستگاه) */
object TrackerScanner {

    private val SIGNATURES = listOf(
        "com/google/firebase/analytics" to "Firebase Analytics",
        "com/google/firebase/perf" to "Firebase Performance",
        "com/google/firebase/crashlytics" to "Crashlytics",
        "com/google/android/gms/ads" to "Google Mobile Ads",
        "com/google/android/ump" to "Google UMP",
        "com/facebook/ads" to "Facebook Ads",
        "com/facebook/appevents" to "Facebook Analytics",
        "com/appsflyer" to "AppsFlyer",
        "com/adjust/sdk" to "Adjust",
        "com/onesignal" to "OneSignal",
        "com/mixpanel" to "Mixpanel",
        "com/amplitude" to "Amplitude",
        "com/braze" to "Braze",
        "com/sentry/android" to "Sentry",
        "io/branch" to "Branch",
        "com/kochava" to "Kochava",
        "com/applovin" to "AppLovin",
        "com/unity3d/ads" to "Unity Ads",
        "com/ironsource" to "ironSource",
        "com/bytedance/sdk" to "ByteDance SDK",
        "com/huawei/hms/ads" to "Huawei Ads",
        "com/segment" to "Segment",
        "com/mopub" to "MoPub",
        "com/vungle" to "Vungle",
        "com/chartboost" to "Chartboost",
        "com/inmobi" to "InMobi",
        "com/yandex/metrica" to "AppMetrica",
        "com/pushwoosh" to "Pushwoosh",
        "com/clevertap" to "CleverTap",
        "com/adcolony" to "AdColony",
        "com/startapp" to "StartApp",
        "com/tapjoy" to "Tapjoy",
        "com/mobvista" to "Mobvista",
        "com/mintegral" to "Mintegral",
        "com/umeng" to "Umeng"
    )

    private val cache = ConcurrentHashMap<String, List<String>>()

    fun cached(pkg: String): List<String>? = cache[pkg]

    fun scanApk(pkg: String, path: String): List<String> {
        cache[pkg]?.let { return it }
        val found = linkedSetOf<String>()
        try {
            ZipFile(path).use { zip ->
                var budget = 24L * 1024 * 1024
                val entries = zip.entries()
                while (entries.hasMoreElements() && budget > 0 && found.size < SIGNATURES.size) {
                    val e = entries.nextElement()
                    if (!e.name.endsWith(".dex")) continue
                    try {
                        zip.getInputStream(e).use { ins ->
                            val buf = ByteArray(1 shl 20)
                            var carry = ByteArray(0)
                            while (budget > 0) {
                                val r = ins.read(buf)
                                if (r <= 0) break
                                budget -= r
                                val chunk = ByteArray(carry.size + r)
                                System.arraycopy(carry, 0, chunk, 0, carry.size)
                                System.arraycopy(buf, 0, chunk, carry.size, r)
                                val s = String(chunk, Charsets.ISO_8859_1)
                                for ((sig, name) in SIGNATURES) {
                                    if (name !in found && s.contains(sig)) found.add(name)
                                }
                                if (found.size >= SIGNATURES.size) break
                                val keep = minOf(96, chunk.size)
                                carry = chunk.copyOfRange(chunk.size - keep, chunk.size)
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        } catch (_: Throwable) {
        }
        val list = found.toList()
        cache[pkg] = list
        return list
    }
}
