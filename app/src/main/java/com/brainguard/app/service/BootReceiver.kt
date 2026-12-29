package com.brainguard.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.brainguard.app.BrainGuardApp
import com.brainguard.app.pomodoro.PomodoroManager
import com.brainguard.app.widget.BrainGuardWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            // AccessibilityService auto-rebinds via system without creating an Active Apps FGS entry.
            val pending = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    runCatching { (appCtx as? BrainGuardApp)?.prefs?.reanchorTimers() }
                    runCatching { PomodoroManager.getInstance(appCtx).ensureServiceSynced() }
                    runCatching { BrainGuardWidget.refreshAll(appCtx) }
                    runCatching { (appCtx as? BrainGuardApp)?.friendsSyncManager?.startIfSignedIn() }
                } finally {
                    pending.finish()
                }
            }
        }
    }
}
