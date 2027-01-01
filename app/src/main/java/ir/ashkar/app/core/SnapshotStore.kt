package ir.ashkar.app.core

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** یک اسنپ‌شات از وضعیت برنامه‌ها در یک لحظه */
data class Snapshot(
    val ts: Long,
    /** pkg -> (label, perms, special, version, risk) */
    val apps: Map<String, SnapApp>
)

data class SnapApp(
    val label: String,
    val perms: Set<String>,
    val special: Set<String>,
    val version: String,
    val risk: Int
)

/** ذخیره، مقایسه و گزارش هفتگی تغییرات — همه روی خود دستگاه */
object SnapshotStore {
    private const val MAX_ITEMS = 12

    // کش در حافظه: صفحهٔ اصلی هر بار ترکیب می‌شود و نباید JSON را از دیسک بخواند
    private var cachedRaw: String? = null
    private var cachedList: List<Snapshot> = emptyList()

    fun load(): List<Snapshot> {
        val raw = try {
            Prefs.snapshotsJson
        } catch (_: Exception) {
            ""
        }
        if (raw == cachedRaw) return cachedList
        val out = mutableListOf<Snapshot>()
        try {
            val arr = JSONArray(Prefs.snapshotsJson)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val ts = o.optLong("ts", 0L)
                val map = mutableMapOf<String, SnapApp>()
                val apps = o.optJSONObject("apps")
                if (apps != null) {
                    val keys = apps.keys()
                    while (keys.hasNext()) {
                        val pkg = keys.next()
                        val a = apps.optJSONObject(pkg) ?: continue
                        map[pkg] = SnapApp(
                            label = a.optString("label", pkg),
                            perms = toStringSet(a.optJSONArray("perms")),
                            special = toStringSet(a.optJSONArray("special")),
                            version = a.optString("version", ""),
                            risk = a.optInt("risk", 0)
                        )
                    }
                }
                out.add(Snapshot(ts, map))
            }
        } catch (_: Exception) {
        }
        val sorted = out.sortedByDescending { it.ts }
        cachedRaw = raw
        cachedList = sorted
        return sorted
    }

    private fun toStringSet(a: JSONArray?): Set<String> {
        if (a == null) return emptySet()
        val s = mutableSetOf<String>()
        for (i in 0 until a.length()) s.add(a.optString(i))
        return s
    }

    private fun jsonArray(set: Set<String>): JSONArray {
        val a = JSONArray()
        set.forEach { a.put(it) }
        return a
    }

    /** ثبت وضعیت فعلی به عنوان اسنپ‌شات تازه و برگرداندن تغییرات نسبت به قبلی */
    fun record(result: ScanResult): List<Change> {
        val now = System.currentTimeMillis()
        val old = load()
        val prev = old.firstOrNull()
        val apps = linkedMapOf<String, SnapApp>()
        result.apps.forEach { a ->
            apps[a.pkg] = SnapApp(
                label = a.label,
                perms = a.permissions.toSet(),
                special = a.special.toSet(),
                version = a.versionName,
                risk = a.risk
            )
        }
        val changes = if (prev != null) diff(prev, apps, now) else emptyList()
        val list = (listOf(Snapshot(now, apps)) + old).take(MAX_ITEMS)
        save(list)
        return changes
    }

    private fun save(list: List<Snapshot>) {
        try {
            val arr = JSONArray()
            list.forEach { s ->
                val o = JSONObject()
                o.put("ts", s.ts)
                val apps = JSONObject()
                s.apps.forEach { (pkg, a) ->
                    val ao = JSONObject()
                    ao.put("label", a.label)
                    ao.put("perms", jsonArray(a.perms))
                    ao.put("special", jsonArray(a.special))
                    ao.put("version", a.version)
                    ao.put("risk", a.risk)
                    apps.put(pkg, ao)
                }
                o.put("apps", apps)
                arr.put(o)
            }
            Prefs.snapshotsJson = arr.toString()
            cachedRaw = null
            cachedList = emptyList()
        } catch (_: Exception) {
        }
    }

    private fun diff(prev: Snapshot, now: Map<String, SnapApp>, ts: Long): List<Change> {
        val out = mutableListOf<Change>()
        now.forEach { (pkg, cur) ->
            val old = prev.apps[pkg]
            if (old == null) {
                out.add(Change("app_new", pkg, cur.label, "برنامهٔ تازه نصب شد", ts))
                return@forEach
            }
            val addedPerm = cur.perms - old.perms
            val removedPerm = old.perms - cur.perms
            addedPerm.forEach { p ->
                out.add(Change("perm_added", pkg, cur.label, "دسترسی تازه: " + PermLabels.label(p), ts))
            }
            removedPerm.forEach { p ->
                out.add(Change("perm_removed", pkg, cur.label, "دسترسی حذف شد: " + PermLabels.label(p), ts))
            }
            val addedSpecial = cur.special - old.special
            val removedSpecial = old.special - cur.special
            addedSpecial.forEach { s ->
                out.add(Change("special_added", pkg, cur.label, "دسترسی ویژهٔ تازه: " + PermLabels.special(s), ts))
            }
            removedSpecial.forEach { s ->
                out.add(Change("special_removed", pkg, cur.label, "دسترسی ویژه حذف شد: " + PermLabels.special(s), ts))
            }
            if (cur.version.isNotEmpty() && old.version.isNotEmpty() && cur.version != old.version) {
                out.add(Change("version", pkg, cur.label, "نسخه از ${old.version} به ${cur.version} تغییر کرد", ts))
            }
        }
        prev.apps.forEach { (pkg, old) ->
            if (!now.containsKey(pkg)) {
                out.add(Change("app_removed", pkg, old.label, "برنامه حذف شد", ts))
            }
        }
        return out
    }

    /** تغییرات هفتهٔ گذشته روی همهٔ اسنپ‌شات‌های ذخیره‌شده */
    fun weeklyChanges(): List<Change> {
        val list = load()
        if (list.size < 2) return emptyList()
        val weekAgo = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7)
        val out = mutableListOf<Change>()
        for (i in 0 until list.size - 1) {
            val newer = list[i]
            val older = list[i + 1]
            if (newer.ts < weekAgo) break
            out.addAll(diff(older, newer.apps, newer.ts))
        }
        return out
    }

    /** جمع‌بندی تعداد تغییرها برای کارت خلاصه */
    fun weeklySummary(): String {
        val c = weeklyChanges()
        if (c.isEmpty()) return "تغییر مهمی در هفتهٔ گذشته ثبت نشده است"
        val perms = c.count { it.kind == "perm_added" || it.kind == "special_added" }
        val appsNew = c.count { it.kind == "app_new" }
        return "در هفتهٔ گذشته $perms دسترسی تازه و $appsNew برنامهٔ تازه ثبت شد"
    }
}
