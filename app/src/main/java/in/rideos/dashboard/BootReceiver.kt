package `in`.rideos.dashboard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver: BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if(intent.action!=Intent.ACTION_BOOT_COMPLETED)return
        HomeSwitcher.clear(context)
        if(context.getSharedPreferences("rideos",0).getBoolean("automation",false) || HomeSwitcher.prefs(context).getBoolean("enabled",false))
            context.startForegroundService(Intent(context,RideService::class.java))
    }
}
