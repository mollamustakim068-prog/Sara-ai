package com.example.device

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

class SaraDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Sara AI is protected in Android Settings. Deactivating Device Admin removes screen-lock control and permits disabling or uninstalling the assistant."
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
    }
}
