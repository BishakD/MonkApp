package com.brainguard.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.brainguard.app.data.AuthSecureStore
import com.brainguard.app.data.BlockRuleEntity
import com.brainguard.app.data.BrainGuardDatabase
import com.brainguard.app.data.FriendsSyncManager
import com.brainguard.app.data.PreferencesStore
import com.brainguard.app.data.RuleScope
import com.brainguard.app.data.RuleType
import com.brainguard.app.data.SupabaseFriendsClient
import com.brainguard.app.pomodoro.AmbientSoundManager
import com.brainguard.app.pomodoro.PomodoroManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BrainGuardApp : Application() {
    lateinit var database: BrainGuardDatabase
        private set
    val dao get() = database.dao()
    lateinit var prefs: PreferencesStore
        private set
    lateinit var authStore: AuthSecureStore
        private set
    lateinit var friendsClient: SupabaseFriendsClient
        private set
    lateinit var friendsSyncManager: FriendsSyncManager
        private set
    lateinit var pomodoroManager: PomodoroManager
        private set
    lateinit var ambientSoundManager: AmbientSoundManager
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = BrainGuardDatabase.getInstance(this)
        prefs = PreferencesStore(this)
        authStore = AuthSecureStore(this)
        friendsClient = SupabaseFriendsClient(authStore)
        friendsSyncManager = FriendsSyncManager(this, this)
        pomodoroManager = PomodoroManager.getInstance(this)
        ambientSoundManager = AmbientSoundManager.getInstance(this)
        createNotificationChannel()
        seedDefaultRulesIfEmpty()
        friendsSyncManager.startIfSignedIn()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(channel)
    }

    private fun seedDefaultRulesIfEmpty() {
        appScope.launch {
            if (dao.ruleCount() == 0) {
                val limit = prefs.getSettings().dailyLimit
                // Only seed the daily reel limit rule.
                // Sleep Window (12:30 am - 6:30 am) and Timed Strict Mode live as dedicated cards on Blocks;
                // the old 10 am - 6 pm weekdays preset is completely removed.
                dao.insertRule(
                    BlockRuleEntity(
                        label = "Daily reel limit",
                        type = RuleType.REEL_CAP,
                        scope = RuleScope.REELS_ONLY,
                        enabled = true,
                        reelLimit = limit
                    )
                )
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "brainguard_active"

        @Volatile
        var isMainActivityResumed: Boolean = false
    }
}
