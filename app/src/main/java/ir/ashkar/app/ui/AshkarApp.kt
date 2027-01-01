package ir.ashkar.app.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import ir.ashkar.app.core.*
import ir.ashkar.app.net.AshkarVpnService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Security

enum class Tab(val label: String, val icon: ImageVector) {
    Dash("خانه", Icons.Rounded.Home),
    Apps("برنامه‌ها", Icons.Rounded.Apps),
    Access("دسترسی‌ها", Icons.Rounded.Shield),
    Net("شبکه", Icons.Rounded.Public),
    More("بیشتر", Icons.Rounded.MoreHoriz)
}

enum class MoreSub(val title: String, val icon: ImageVector) {
    None("", Icons.Rounded.MoreHoriz),
    Cleaner("پاک‌ساز حافظه", Icons.Rounded.CleaningServices),
    Ram("افزایش سرعت رم", Icons.Rounded.Bolt),
    Control("کنترل برنامه‌ها", Icons.Rounded.AdminPanelSettings),
    Permissions("راهنمای مجوزها", Icons.Rounded.VerifiedUser),
    Update("به‌روزرسانی برنامه", Icons.Rounded.SystemUpdate),
    History("تاریخچه و تغییرها", Icons.Rounded.History),
    Settings("تنظیمات", Icons.Rounded.Settings),
    Integrity("سلامت دستگاه", Icons.Rounded.Lock),
    Battery("مصرف باتری", Icons.Rounded.BatteryChargingFull),
    Internet("مصرف اینترنت", Icons.Rounded.DataUsage),
    Threat("اسکن بدافزار و باج‌افزار", Icons.Rounded.Security),
    Privacy("حریم خصوصی", Icons.Rounded.Lock),
    ApkFiles("فایل‌های APK", Icons.Rounded.Android),
    Uninstall("حذف برنامه‌ها", Icons.Rounded.Delete)
}

/** وضعیت مشترک رابط کاربری؛ همهٔ کارهای سنگین بیرون از رشتهٔ اصلی اجرا می‌شوند */
class AppState(val ctx: Context) {
    var tab by mutableStateOf(Tab.Dash)
    var sub by mutableStateOf(MoreSub.None)

    var scanning by mutableStateOf(false)
    var scanPercent by mutableStateOf(0)
    var scanStage by mutableStateOf("")
    var resumeTick by mutableIntStateOf(0)
    var locked by mutableStateOf(false)
    var scan by mutableStateOf<ScanResult?>(null)
    var integrity by mutableStateOf<List<IntegrityItem>>(emptyList())
    var changes by mutableStateOf<List<Change>>(emptyList())
    var weekly by mutableStateOf<List<Change>>(emptyList())
    var lastScan by mutableStateOf(0L)
    var hasUsage by mutableStateOf(false)

    var vpnOn by mutableStateOf(AshkarVpnService.isActive())
    var dns by mutableStateOf<List<DnsEntry>>(emptyList())

    var threat by mutableStateOf<ThreatReport?>(null)
    var threatScanning by mutableStateOf(false)
    var threatProgress by mutableStateOf(0)
    var threatStage by mutableStateOf("")
    var threatScanList by mutableStateOf(listOf<String>())
    var threatScanIndex by mutableStateOf(0)
    var threatScanTotal by mutableStateOf(0)

    var selected by mutableStateOf<AppEntry?>(null)
    var permFocus by mutableStateOf<String?>(null)

    var storage by mutableStateOf<List<AppStorage>>(emptyList())
    var storageInfo by mutableStateOf(StorageInfo(0, 0, 0))
    var loadingStorage by mutableStateOf(false)
    var lastFreed by mutableStateOf(-1L)

    var netDays by mutableStateOf(7)
    var netApps by mutableStateOf<List<AppNet>>(emptyList())
    var loadingNet by mutableStateOf(false)
    var totals by mutableStateOf(TrafficTotals(0, 0))

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var msgGen by mutableIntStateOf(0)

    /** پیام کوتاه درون‌برنامه‌ای: هر پیامی که گذاشته شود بعد از چند ثانیه خودکار پاک می‌شود */
    private val messageState = mutableStateOf<String?>(null)
    var message: String?
        get() = messageState.value
        set(value) {
            messageState.value = value
            msgGen++
            val gen = msgGen
            if (value != null) {
                mainHandler.postDelayed({
                    if (msgGen == gen && messageState.value == value) messageState.value = null
                }, 3_500L)
            }
        }

    var appFilter by mutableStateOf("all")
    var appQuery by mutableStateOf("")

    /** راهنمای مجوزهای اولیه تا وقتی کاربر کاملش نکند نمایش داده می‌شود */
    var showOnboarding by mutableStateOf(!Prefs.onboardingDone)

    /** لانچر مجوز اعلان از لایهٔ UI در اینجا ثبت می‌شود */
    var askNotif: (() -> Unit)? = null
    fun askNotifications() {
        askNotif?.invoke()
    }

    fun scanAll(scope: CoroutineScope, record: Boolean = false) {
        if (scanning) return
        scanning = true
        scanPercent = 3
        scanStage = "آماده‌سازی اسکن…"
        scope.launch {
            // اسکن مرحله‌به‌مرحله با نمایش پیشرفت ۰ تا ۱۰۰ در همهٔ بخش‌های گوشی
            delay(120)
            scanPercent = 12
            scanStage = "خواندن فهرست برنامه‌های نصب‌شده…"
            val res = withContext(Dispatchers.IO) { AppScanner.scan(ctx) }
            scanPercent = 40
            scanStage = "بررسی ${res.apps.size} برنامه و دسترسی‌های ویژه…"
            delay(160)

            val integDef = scope.async(Dispatchers.IO) { DeviceIntegrity.scan(ctx) }
            val usageDef = scope.async(Dispatchers.IO) { SpecialAccess.hasUsageAccess(ctx) }
            scanPercent = 58
            scanStage = "بررسی سلامت دستگاه، روت و رمزنگاری…"
            val integ = integDef.await()
            scanPercent = 72
            scanStage = "بررسی آمار استفاده و مجوزها…"
            val usage = usageDef.await()
            scanPercent = 82
            scanStage = "مقایسه با وضعیت قبلی گوشی…"
            val hadSnap = withContext(Dispatchers.IO) { SnapshotStore.load().isNotEmpty() }
            val ch = if (record || !hadSnap) {
                withContext(Dispatchers.IO) { SnapshotStore.record(res) }
            } else emptyList()
            val wk = withContext(Dispatchers.IO) { SnapshotStore.weeklyChanges() }
            delay(140)
            scanPercent = 94
            scanStage = "نهایی‌سازی گزارش اسکن…"
            scan = res
            integrity = integ
            hasUsage = usage
            changes = ch
            weekly = wk
            lastScan = System.currentTimeMillis()
            scanPercent = 100
            scanStage = "اسکن کامل شد ✓"
            delay(650)
            scanStage = ""
            scanPercent = 0
            scanning = false
        }
    }

    /** بازبینی کامل و بی‌صدا هنگام برگشت به برنامه: وضعیت زندهٔ مجوزها، مسیرهای پشتی و دسترسی‌های ویژه */
    fun refreshAccess(scope: CoroutineScope) {
        val cur = scan
        scope.launch {
            val usage = withContext(Dispatchers.IO) { SpecialAccess.hasUsageAccess(ctx) }
            hasUsage = usage
            if (cur != null && !scanning) {
                val fresh = withContext(Dispatchers.IO) {
                    try { AppScanner.scan(ctx) } catch (_: Exception) { null }
                }
                if (fresh != null) {
                    scan = fresh
                    // برنامهٔ بازِ جزئیات هم باید نسخهٔ تازه را نشان دهد
                    selected = selected?.let { s -> fresh.apps.firstOrNull { it.pkg == s.pkg } ?: s }
                }
            }
        }
    }

    /** اسکن بدافزار/باج‌افزار با پیشرفت ۰ تا ۱۰۰؛ محلی و بدون اینترنت */
    fun scanThreats(scope: CoroutineScope) {
        if (threatScanning) return
        threatScanning = true
        threatProgress = 2
        threatStage = "آماده‌سازی بررسی…"
        scope.launch {
            delay(80)
            threatProgress = 10
            threatStage = "خواندن فهرست برنامه‌ها و دسترسی‌ها…"
            val cur = scan ?: withContext(Dispatchers.IO) {
                try { AppScanner.scan(ctx) } catch (_: Exception) { null }
            }
            if (cur == null) {
                threatStage = "خواندن فهرست برنامه‌ها ناموفق بود"
                delay(900)
                threatStage = ""
                threatProgress = 0
                threatScanning = false
                return@launch
            }
            scan = cur
            threatProgress = 35
            threatStage = "بررسی ترکیب‌های خطرناک مجوزها و دسترسی‌های ویژه…"
            delay(120)
            threatProgress = 35
            threatScanList = emptyList()
            threatScanIndex = 0
            threatScanTotal = cur.apps.size
            threatStage = "در حال اسکن برنامه‌ها…"
            val main = android.os.Handler(android.os.Looper.getMainLooper())
            val rep = withContext(Dispatchers.IO) {
                ThreatScanner.scan(ctx, cur) { label, i, total ->
                    main.post {
                        threatScanList = threatScanList + label
                        threatScanIndex = i
                        threatScanTotal = total
                        threatProgress = 35 + (i * 55) / total.coerceAtLeast(1)
                        threatStage = "در حال اسکن $label"
                    }
                }
            }
            threatProgress = 92
            threatStage = "مرتب‌سازی یافته‌ها و ساخت گزارش…"
            delay(120)
            threat = rep
            threatProgress = 100
            threatStage = if (rep.findings.isEmpty()) "پاک است ✓" else "${rep.findings.size} یافته ثبت شد"
            delay(550)
            threatStage = ""
            threatProgress = 0
            threatScanning = false
        }
    }

    /** ثبت یک اسکن سبک پس از تغییر مجوزها */
    fun markResumed() {
        resumeTick++
    }

    fun loadStorage(scope: CoroutineScope) {
        val apps = scan?.apps ?: return
        loadingStorage = true
        scope.launch {
            val pair = withContext(Dispatchers.IO) {
                coroutineScope {
                    val a = async { StorageCleaner.overview() }
                    val b = async { StorageCleaner.perApp(ctx, apps) }
                    a.await() to b.await()
                }
            }
            storageInfo = pair.first
            storage = pair.second
            loadingStorage = false
        }
    }

    fun loadNet(scope: CoroutineScope) {
        val apps = scan?.apps ?: return
        loadingNet = true
        scope.launch {
            val pair = withContext(Dispatchers.IO) {
                coroutineScope {
                    val a = async { NetworkMonitor.totalsSinceBoot() }
                    val b = async { NetworkMonitor.perApp(ctx, apps, netDays) }
                    a.await() to b.await()
                }
            }
            totals = pair.first
            netApps = pair.second
            loadingNet = false
        }
    }

    fun refreshDns() {
        dns = DnsLog.load()
    }

    /** مجموع کش دیده‌شدهٔ همهٔ برنامه‌ها */
    val totalCache: Long get() = storage.sumOf { it.cacheBytes }

    // محاسبه‌های سنگین با derivedStateOf کش می‌شوند و فقط با تغییر اسکن/سلامت/تهدید تازه می‌شوند
    private val scoreCache = derivedStateOf { computeScore(scan, integrity, threat) }
    private val riskyCache = derivedStateOf { scan?.apps?.count { it.isRisky } ?: 0 }
    private val suspiciousCache = derivedStateOf { scan?.apps?.count { it.isSuspicious } ?: 0 }
    private val hiddenCache = derivedStateOf { scan?.apps?.count { !it.system && !it.hasLauncher } ?: 0 }
    private val labelCache = derivedStateOf {
        when {
            scoreCache.value >= 85 -> "خیلی خوب"
            scoreCache.value >= 70 -> "قابل قبول"
            scoreCache.value >= 50 -> "نیاز به توجه"
            else -> "خطرناک"
        }
    }
    private val toneCache = derivedStateOf {
        when {
            scoreCache.value >= 85 -> NG.Ok
            scoreCache.value >= 70 -> NG.Cyan
            scoreCache.value >= 50 -> NG.Amber
            else -> NG.Danger
        }
    }

    val riskyCount: Int get() = riskyCache.value
    val suspiciousCount: Int get() = suspiciousCache.value
    val hiddenCount: Int get() = hiddenCache.value

    val score: Int get() = scoreCache.value

    val scoreLabel: String get() = labelCache.value

    val scoreTone: Color get() = toneCache.value
}

fun computeScore(scan: ScanResult?, integrity: List<IntegrityItem>, threat: ThreatReport? = null): Int {
    if (scan == null) return 0
    var v = 100
    val apps = scan.apps
    v -= apps.count { it.risk >= 70 } * 7
    v -= apps.count { it.risk in 50..69 } * 3
    v -= apps.count { it.risk in 30..49 } * 1
    if (scan.sets.accessibility.isNotEmpty()) v -= 15
    if (scan.sets.admin.isNotEmpty()) v -= 8
    if (scan.sets.notification.isNotEmpty()) v -= 6
    if (scan.sets.overlay.isNotEmpty()) v -= 8
    if (scan.sets.installUnknown.isNotEmpty()) v -= 4
    val hidden = apps.count { !it.system && !it.hasLauncher }
    v -= minOf(hidden, 4) * 3
    val sideload = apps.count { "نصب خارج از استور" in it.flags }
    v -= minOf(sideload, 6) * 2
    v -= integrity.count { !it.ok } * 4
    if (threat != null) {
        v -= minOf(threat.critical * 10, 30)
        v -= minOf(threat.high * 4, 20)
        v -= minOf(threat.warning * 1, 8)
    }
    return v.coerceIn(0, 100)
}

fun startVpn(ctx: Context) {
    try {
        val intent = Intent(ctx, AshkarVpnService::class.java)
            .setAction(AshkarVpnService.ACTION_START)
        ContextCompat.startForegroundService(ctx, intent)
    } catch (_: Exception) {
    }
}

@Composable
fun AshkarApp(state: AppState, scope: CoroutineScope) {
    val ctx = LocalContext.current
    val vpnLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) startVpn(ctx)
        else state.message = "اجازهٔ ساخت VPN داده نشد؛ پایش شبکه خاموش ماند"
    }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { startVpn(ctx) }
    state.askNotif = {
        if (Build.VERSION.SDK_INT >= 33) {
            notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            SpecialAccess.openSettings(ctx, "notification")
        }
    }

    fun beginVpn() {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                ctx, android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        startVpn(ctx)
    }

    fun toggleVpn() {
        if (AshkarVpnService.isActive()) {
            AshkarVpnService.stop(ctx)
            state.vpnOn = false
        } else {
            val prep = try {
                VpnService.prepare(ctx)
            } catch (_: Exception) {
                null
            }
            if (prep != null) vpnLauncher.launch(prep) else beginVpn()
        }
    }

    LaunchedEffect(Unit) {
        state.vpnOn = AshkarVpnService.isActive()
        state.scanAll(scope)
    }
    LaunchedEffect(state.tab) {
        while (true) {
            state.vpnOn = AshkarVpnService.isActive()
            if (state.tab == Tab.Net) state.refreshDns()
            delay(2500)
        }
    }

    if (state.showOnboarding) {
        OnboardingScreen(state, onToggleVpn = { toggleVpn() }) { state.showOnboarding = false }
        return
    }

    // بازگشت: اول بستن صفحهٔ باز، بعد زیرصفحه، بعد برگشت به خانه؛ خروج فقط با دو بار پشت سر هم
    var lastBack by remember { mutableLongStateOf(0L) }
    BackHandler {
        when {
            state.selected != null -> state.selected = null
            state.sub != MoreSub.None -> state.sub = MoreSub.None
            state.tab != Tab.Dash -> state.tab = Tab.Dash
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBack in 0..2000L) {
                    lastBack = 0L
                    try {
                        (ctx as? Activity)?.finish()
                    } catch (_: Exception) {
                    }
                } else {
                    lastBack = now
                    Toast.makeText(ctx.applicationContext, "برای خروج دوباره بزنید", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        AuroraBackdrop()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.weight(1f)) {
                val app = state.selected
                val sub = state.sub
                when {
                    app != null -> AppDetailScreen(state, app, scope)
                    sub == MoreSub.Cleaner -> CleanerScreen(state, scope)
                    sub == MoreSub.Ram -> RamScreen(state, scope)
                    sub == MoreSub.Control -> ControlScreen(state, scope) { toggleVpn() }
                    sub == MoreSub.Permissions -> PermissionGuideScreen(state, onToggleVpn = { toggleVpn() })
                    sub == MoreSub.Update -> UpdateScreen(state, scope)
                    sub == MoreSub.History -> HistoryScreen(state, scope)
                    sub == MoreSub.Settings -> SettingsScreen(state, scope)
                    sub == MoreSub.Integrity -> IntegrityScreen(state, scope)
                    sub == MoreSub.Battery -> BatteryScreen(state, scope)
                    sub == MoreSub.Internet -> InternetUsageScreen(state, scope)
                    sub == MoreSub.Threat -> ThreatScreen(state, scope)
                    sub == MoreSub.Privacy -> PrivacyScreen(state)
                    sub == MoreSub.ApkFiles -> ApkFilesScreen(state, scope)
                    sub == MoreSub.Uninstall -> UninstallScreen(state, scope)
                    state.tab == Tab.Dash -> DashboardScreen(state, scope, onToggleVpn = { toggleVpn() })
                    state.tab == Tab.Apps -> AppsScreen(state, scope)
                    state.tab == Tab.Access -> AccessScreen(state, scope)
                    state.tab == Tab.Net -> NetworkScreen(state, scope, onToggleVpn = { toggleVpn() })
                    else -> MoreScreen(state)
                }
            }
            if (state.selected == null && state.sub == MoreSub.None) {
                GlassBottomBar(state)
            }
        }
    }
}

@Composable
private fun GlassBottomBar(state: AppState) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(NG.Surface2.copy(alpha = 0.96f), NG.Surface.copy(alpha = 0.92f))
                )
            )
            .border(
                1.dp,
                Brush.verticalGradient(listOf(NG.Line3.copy(alpha = 0.6f), NG.Line)),
                shape
            )
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Tab.values().forEach { t ->
            val on = state.tab == t
            val tint = if (on) NG.Teal else NG.Muted
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (on) Brush.verticalGradient(
                            listOf(NG.Teal.copy(alpha = 0.22f), NG.Teal.copy(alpha = 0.06f))
                        ) else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                    )
                    .clickable {
                        state.sub = MoreSub.None
                        state.selected = null
                        state.tab = t
                    }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(t.icon, contentDescription = t.label, tint = tint, modifier = Modifier.size(21.dp))
                Spacer(Modifier.height(3.dp))
                Text(
                    t.label,
                    fontSize = 10.5.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    color = tint,
                    maxLines = 1
                )
            }
        }
    }
}

/** سرصفحهٔ اصلی با نشان شیشه‌ای */
@Composable
fun AshkarHeader(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)? = null,
    action: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(NG.Glass3, NG.Glass)))
                    .border(1.dp, NG.Line2, CircleShape)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "بازگشت",
                    tint = NG.Text,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(11.dp))
        } else {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .border(1.dp, NG.Line, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painterResource(ir.ashkar.app.R.drawable.ic_brand),
                    contentDescription = "نشان آشکار",
                    modifier = Modifier.fillMaxSize().padding(3.dp)
                )
            }
            Spacer(Modifier.width(11.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = NG.Text, maxLines = 1)
            Text(subtitle, fontSize = 11.5.sp, color = NG.Muted, maxLines = 1)
        }
        action?.invoke(this)
    }
}
