package ir.ashkar.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import ir.ashkar.app.core.DnsLog
import ir.ashkar.app.core.Prefs
import ir.ashkar.app.net.AshkarVpnService
import ir.ashkar.app.ui.AppState
import ir.ashkar.app.ui.AshkarApp
import ir.ashkar.app.ui.LockScreen
import ir.ashkar.app.ui.NgTheme
import ir.ashkar.app.ui.ThemeState

/**
 * تنها Activity برنامه. منطق قفل بر پایهٔ نشانگرهای ماندگار Prefs است
 * (lockActive و lockBgAt) تا بسته‌شدن، کشته‌شدن فرایند یا خاموش‌شدن صفحه قفل را از بین نبرد.
 *
 * رویدادهای چرخهٔ حیات مستقیم در خود Activity گرفته می‌شوند (نه در Compose) تا هیچ
 * حالت میانی یا پرچم گیرکرده‌ای نتواند «قفل بعد از پس‌زمینه» یا «اثر انگشت خودکار» را خنثی کند.
 */
class MainActivity : FragmentActivity() {

    private lateinit var state: AppState

    /** دریافت خاموش‌شدن صفحه برای قفل فوری (وقتی تنظیمش روشن است) */
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_SCREEN_OFF) return
            if (!Prefs.lockEnabled) return
            Prefs.lockBgAt = System.currentTimeMillis()
            if (Prefs.lockOnScreenOff) {
                Prefs.lockActive = true
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Prefs.init(this)
        DnsLog.init(this)
        ThemeState.mode = Prefs.themeMode

        // «شروع تازه» یعنی اولین Activity این فرایند (بعد از باز کردن برنامه یا کشته‌شدن قبلی).
        // چرخش صفحه یا بازسازی معمولی Activity دوباره قفل نمی‌خواهد.
        if (!processStarted) {
            processStarted = true
            if (Prefs.lockEnabled && !Prefs.lockActive) {
                val bgAt = Prefs.lockBgAt
                if (bgAt > 0L) {
                    // برنامه در پس‌زمینه بوده: اگر از تأخیر انتخابی گذشته، قفل لازم است
                    evaluateLock(bgAt)
                } else {
                    // شروع تازهٔ فرایند بدون سابقهٔ پس‌زمینه: برای اطمینان احراز هویت بخواه
                    Prefs.lockActive = true
                }
            }
        }
        if (!Prefs.lockEnabled) {
            Prefs.lockActive = false
            Prefs.lockBgAt = 0L
        }
        applySecureFlag()

        try {
            ContextCompat.registerReceiver(
                applicationContext, screenReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Exception) {
            try {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                applicationContext.registerReceiver(screenReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
            } catch (_: Exception) {
            }
        }

        state = AppState(applicationContext).also {
            it.locked = Prefs.lockEnabled && Prefs.lockActive
        }

        setContent {
            NgTheme {
                val scope = rememberCoroutineScope()
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    if (Prefs.lockEnabled && state.locked) {
                        LockScreen {
                            // فقط با باز کردن موفق، نشانگر قفل پاک می‌شود
                            Prefs.lockActive = false
                            Prefs.lockBgAt = 0L
                            state.locked = false
                        }
                    } else {
                        AshkarApp(state, scope)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applySecureFlag()
        if (Prefs.lockEnabled) {
            val bgAt = Prefs.lockBgAt
            if (bgAt > 0L && !Prefs.lockActive) {
                evaluateLock(bgAt)
            }
        } else {
            Prefs.lockActive = false
            Prefs.lockBgAt = 0L
        }
        if (::state.isInitialized) {
            state.vpnOn = AshkarVpnService.isActive()
            state.markResumed()
            state.locked = Prefs.lockEnabled && Prefs.lockActive
            if (state.scan != null) state.refreshAccess(lifecycleScope)
        }
    }

    override fun onStop() {
        // پنجرهٔ اثر انگشت/تأیید هویتِ سیستم روی خود Activity باز می‌شود ولی اگر دستگاه آن را
        // به‌صورت یک Activity دیگر نشان دهد، قفل کردنِ اضافه بی‌خطر است چون باز کردن موفق
        // هر دو نشانگر را پاک می‌کند.
        if (!isFinishing && !isChangingConfigurations && Prefs.lockEnabled) {
            Prefs.lockBgAt = System.currentTimeMillis()
            if (delayMs() <= 0L) {
                Prefs.lockActive = true
            }
        }
        super.onStop()
    }

    override fun onDestroy() {
        try {
            applicationContext.unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        }
        // خروج کامل از برنامه (بازگشت با Back) هم مثل رفتن به پس‌زمینه زمان قفل را ثبت می‌کند
        if (isFinishing) {
            if (Prefs.lockEnabled && Prefs.lockBgAt == 0L) {
                Prefs.lockBgAt = System.currentTimeMillis()
                if (delayMs() <= 0L) {
                    Prefs.lockActive = true
                }
            }
            processStarted = false
        }
        super.onDestroy()
    }

    private fun applySecureFlag() {
        if (Prefs.lockEnabled && Prefs.lockSecure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    /** ارزیابی قانون تأخیر برای زمانی که برنامه در پس‌زمینه بوده است */
    private fun evaluateLock(bgAt: Long) {
        val d = delayMs()
        if (d <= 0L || System.currentTimeMillis() - bgAt >= d) {
            Prefs.lockActive = true
        } else {
            // هنوز داخل بازهٔ تأخیر برگشته‌ایم؛ قفل لازم نیست
            Prefs.lockBgAt = 0L
        }
    }

    companion object {
        /** آیا یک Activity از برنامه در همین فرایند ساخته شده است */
        private var processStarted = false

        fun delayMs(): Long = when (Prefs.lockDelay) {
            "1min" -> 60_000L
            "5min" -> 300_000L
            "15min" -> 900_000L
            else -> 0L
        }
    }
}