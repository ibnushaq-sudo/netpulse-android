package com.ibnushaq.netpulse.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ibnushaq.netpulse.data.LocalTrafficStore

/**
 * Restarts safe background monitoring after device boot or app update if the user enabled it.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val store = LocalTrafficStore(context)
            if (store.isBackgroundMonitorEnabled() && store.isAutoStartOnBoot()) {
                TrafficMonitorService.start(context)
            }
        }
    }
}
