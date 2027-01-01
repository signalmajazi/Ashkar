package ir.ashkar.app.net

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** دکمهٔ «توقف» روی اعلان پایشگر شبکه؛ سرویس را واقعاً خاموش می‌کند */
class VpnActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        if (intent.action == AshkarVpnService.ACTION_STOP) {
            AshkarVpnService.stop(context.applicationContext)
        }
    }
}