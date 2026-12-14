package com.example.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AssistantStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SaraBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val snapshot = AssistantStateStore(appContext).getCurrentSnapshot()
                if (snapshot.alwaysActiveEnabled) {
                    runCatching {
                        SaraAlwaysActiveService.start(appContext, snapshot.assistantName)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
