package ir.ashkar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import ir.ashkar.app.core.DnsLog
import ir.ashkar.app.core.Prefs
import ir.ashkar.app.ui.AppState
import ir.ashkar.app.ui.AshkarApp
import ir.ashkar.app.ui.NgTheme
import ir.ashkar.app.ui.ThemeState

class MainActivity : ComponentActivity() {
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
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AshkarApp(state, scope)
                }
            }
        }
    }
}