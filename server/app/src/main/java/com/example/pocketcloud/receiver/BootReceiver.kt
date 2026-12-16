package com.example.pocketcloud.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.pocketcloud.data.PreferencesManager
import com.example.pocketcloud.service.ServerService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val preferencesManager = PreferencesManager(context)
            if (preferencesManager.isStartOnBootEnabled()) {
                ServerService.start(context)
            }
        }
    }
}
