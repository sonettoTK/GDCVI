package com.keran.pocketlog.data.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

class CheckInReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "com.keran.pocketlog.ACTION_CHECK_IN") {
            Log.d("CheckInReceiver", "Received check-in alarm")
            
            val serviceIntent = Intent(context, AutoCheckInService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        }
    }
}
