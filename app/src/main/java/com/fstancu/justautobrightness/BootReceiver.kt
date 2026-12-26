package com.fstancu.justautobrightness

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && Settings.System.canWrite(context)) {
            val serviceIntent = Intent(context, BrightnessService::class.java)
            context.startForegroundService(serviceIntent)
        }
    }
}