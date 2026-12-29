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
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class BrainGuardApp : Application() {
    lateinit var database: BrainGuardDatabase
        private set
    val dao get() = database.dao()
    lateinit var prefs: PreferencesStore
        private set
    lateinit var baseHttpClient: OkHttpClient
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
        baseHttpClient = OkHttpClient.Builder()
            .cache(Cache(File(cacheDir, "http_cache"), HTTP_CACHE_SIZE_BYTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
        authStore = AuthSecureStore(this)
        friendsClient = SupabaseFriendsClient(authStore, baseHttpClient = baseHttpClient)
        friendsSyncManager = FriendsSyncManager(this, this)
        pomodoroManager = PomodoroManager.getInstance(this)
        ambientSoundManager = AmbientSoundManager.getInstance(this)
        createNotificationChannel()
        seedDefaultRulesIfEmpty()
        appScope.launch {
            authStore.awaitLoaded()
            friendsSyncManager.startIfSignedIn()
        }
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
        private const val HTTP_CACHE_SIZE_BYTES = 10L * 1024L * 1024L

        @Volatile
        var isMainActivityResumed: Boolean = false
    }
}
