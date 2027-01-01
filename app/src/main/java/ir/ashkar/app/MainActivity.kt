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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ir.ashkar.app.core.DnsLog
import ir.ashkar.app.core.Prefs
import ir.ashkar.app.net.AshkarVpnService
import ir.ashkar.app.ui.AppState
import ir.ashkar.app.ui.AshkarApp
import ir.ashkar.app.ui.LockScreen
import ir.ashkar.app.ui.NgTheme
import ir.ashkar.app.ui.ThemeState

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Prefs.init(this)
        DnsLog.init(this)
        ThemeState.mode = Prefs.themeMode
        setContent {
            NgTheme {
                val state = remember { AppState(applicationContext) }
                val scope = rememberCoroutineScope()
                val lifecycleOwner = LocalLifecycleOwner.current
                val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
                var stopAt by remember { mutableLongStateOf(0L) }

                fun lockDelayMs(): Long = when (Prefs.lockDelay) {
                    "1min" -> 60_000L
                    "5min" -> 300_000L
                    "15min" -> 900_000L
                    else -> 0L
                }

                fun applySecureFlag() {
                    val w = window
                    if (Prefs.lockEnabled && Prefs.lockSecure) {
                        w.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }

                // بازگشت به برنامه: بازبینی فوری مجوزها/دسترسی‌ها و قفل خودکار پس از خروج از برنامه
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_STOP -> {
                                if (Prefs.lockEnabled) {
                                    stopAt = System.currentTimeMillis()
                                    if (lockDelayMs() <= 0L) state.locked = true
                                }
                            }
                            Lifecycle.Event.ON_RESUME -> {
                                applySecureFlag()
                                state.vpnOn = AshkarVpnService.running
                                state.markResumed()
                                state.refreshAccess(scope)
                                if (Prefs.lockEnabled && stopAt > 0L) {
                                    val delayMs = lockDelayMs()
                                    val left = System.currentTimeMillis() - stopAt
                                    if (delayMs <= 0L || left >= delayMs) state.locked = true
                                }
                                stopAt = 0L
                            }
                            else -> {}
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                // خاموش‌شدن صفحه: اگر قفل روی خاموش‌شدن صفحه روشن باشد، فوراً قفل می‌شود
                DisposableEffect(appContext) {
                    val screenReceiver = object : BroadcastReceiver() {
                        override fun onReceive(c: Context?, intent: Intent?) {
                            if (intent?.action == Intent.ACTION_SCREEN_OFF && Prefs.lockEnabled) {
                                stopAt = System.currentTimeMillis()
                                if (Prefs.lockOnScreenOff) state.locked = true
                            }
                        }
                    }
                    try {
                        appContext.registerReceiver(screenReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
                    } catch (_: Exception) {
                    }
                    onDispose {
                        try { appContext.unregisterReceiver(screenReceiver) } catch (_: Exception) {}
                    }
                }

                // در باز شدن تازهٔ برنامه، اگر قفل فعال است ابتدا قفل نمایش داده می‌شود
                LaunchedEffect(Unit) {
                    if (Prefs.lockEnabled) state.locked = true
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    if (Prefs.lockEnabled && state.locked) {
                        LockScreen { state.locked = false }
                    } else {
                        AshkarApp(state, scope)
                    }
                }
            }
        }
    }
}
