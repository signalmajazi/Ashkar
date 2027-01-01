package ir.ashkar.app

import android.os.Bundle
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
                var stopAt by remember { mutableLongStateOf(0L) }

                // بازگشت به برنامه: بازبینی فوری مجوزها/دسترسی‌ها و قفل خودکار پس از خروج از برنامه
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_STOP -> {
                                if (Prefs.lockEnabled) stopAt = System.currentTimeMillis()
                            }
                            Lifecycle.Event.ON_RESUME -> {
                                state.vpnOn = AshkarVpnService.running
                                state.markResumed()
                                state.refreshAccess(scope)
                                if (Prefs.lockEnabled) {
                                    val left = System.currentTimeMillis() - stopAt
                                    if (stopAt > 0L && left > 8_000L) state.locked = true
                                }
                            }
                            else -> {}
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
