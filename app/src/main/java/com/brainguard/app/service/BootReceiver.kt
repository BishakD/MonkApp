package com.brainguard.app.service

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.brainguard.app.BrainGuardApp
import com.brainguard.app.pomodoro.PomodoroManager
import com.brainguard.app.widget.BrainGuardWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val isExactAlarmPermissionChange = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        if (isExactAlarmPermissionChange) {
            val pending = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    runCatching {
                        val pm = PomodoroManager.getInstance(appCtx)
                        pm.store.awaitLoaded()
                        pm.ensureServiceSynced()
                    }
                } finally {
                    pending.finish()
                }
            }
            return
        }

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            // AccessibilityService auto-rebinds via system without creating an Active Apps FGS entry.
            val pending = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    runCatching { (appCtx as? BrainGuardApp)?.prefs?.reanchorTimers() }
                    runCatching {
                        val pm = PomodoroManager.getInstance(appCtx)
                        pm.store.awaitLoaded()
                        pm.ensureServiceSynced()
                    }
                    runCatching { BrainGuardWidget.refreshAll(appCtx) }
                    runCatching { (appCtx as? BrainGuardApp)?.friendsSyncManager?.startIfSignedIn() }
                } finally {
                    pending.finish()
                }
            }
        }
    }
}
