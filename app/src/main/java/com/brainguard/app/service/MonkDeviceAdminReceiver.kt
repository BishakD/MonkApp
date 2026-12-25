package com.brainguard.app.service

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/**
 * Minimal Device Admin receiver that prevents silent drag-to-uninstall (e.g., MIUI 12.5 launcher)
 * and standard uninstalls while active. No lock, wipe, or password policies are requested.
 */
class MonkDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Disable uninstall lock only when Monk Mode is off."
    }
}
