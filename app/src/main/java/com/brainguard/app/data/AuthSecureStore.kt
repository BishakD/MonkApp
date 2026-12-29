package com.brainguard.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.security.KeyStore
import java.security.KeyStoreException
import java.security.UnrecoverableKeyException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface SessionStore {
    fun getSession(): AuthSession?
    fun saveSession(session: AuthSession)
    fun updateProfile(profile: FriendProfile)
    fun saveLastSyncedAt(epochMillis: Long)
    fun saveDashboardCache(dashboard: FriendsDashboard)
    fun clearSession()
    suspend fun awaitLoaded() {}
}

/**
 * Hardware-backed encrypted session store using AndroidKeyStore AES-256-GCM.
 * Hydrates asynchronously on Dispatchers.IO so cold start performs zero KeyStore
 * Binder IPC on the main thread, binds AAD to preference keys, caches the
 * SecretKey in memory, and skips redundant encrypt/write ops for unchanged data.
 * Excluded from Android Auto Backup in res/xml/backup_rules.xml.
 */
class AuthSecureStore(context: Context) : SessionStore {
    private val appContext = context.applicationContext
    private val prefs by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val gson = Gson()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val keyLock = Any()
    @Volatile
    private var cachedKey: SecretKey? = null

    private val stateLock = Any()
    private var sessionMutated = false
    private var sessionVersion = 0L
    private var dashboardMutated = false
    private var dashboardVersion = 0L
    private var lastSyncMutated = false

    private val _sessionFlow = MutableStateFlow<AuthSession?>(null)
    val sessionFlow: StateFlow<AuthSession?> = _sessionFlow.asStateFlow()

    private val _lastSyncedAtFlow = MutableStateFlow(0L)
    val lastSyncedAtFlow: StateFlow<Long> = _lastSyncedAtFlow.asStateFlow()

    private val _cachedDashboardFlow = MutableStateFlow<FriendsDashboard?>(null)
    val cachedDashboardFlow: StateFlow<FriendsDashboard?> = _cachedDashboardFlow.asStateFlow()

    private val _isLoadedFlow = MutableStateFlow(false)
    val isLoadedFlow: StateFlow<Boolean> = _isLoadedFlow.asStateFlow()

    private val hydrateJob: Job = ioScope.launch {
        try {
            val loadedLastSync = runCatching { prefs.getLong(KEY_LAST_SYNC, 0L) }.getOrDefault(0L)
            synchronized(stateLock) {
                if (!lastSyncMutated) {
                    _lastSyncedAtFlow.value = loadedLastSync
                }
            }

            val sessionVer = synchronized(stateLock) { sessionVersion }
            val loadedSession = readSession(expectedVersion = sessionVer)
            synchronized(stateLock) {
                if (!sessionMutated && sessionVersion == sessionVer) {
                    _sessionFlow.value = loadedSession
                }
            }

            val dashboardVer = synchronized(stateLock) { dashboardVersion }
            val loadedDashboard = readCachedDashboard(expectedVersion = dashboardVer)
            synchronized(stateLock) {
                if (!dashboardMutated && dashboardVersion == dashboardVer) {
                    _cachedDashboardFlow.value = loadedDashboard
                }
            }
        } finally {
            _isLoadedFlow.value = true
        }
    }

    override suspend fun awaitLoaded() {
        hydrateJob.join()
    }

    override fun getSession(): AuthSession? = _sessionFlow.value

    override fun saveSession(session: AuthSession) {
        val ver = synchronized(stateLock) {
            sessionMutated = true
            _sessionFlow.value = session
            ++sessionVersion
        }
        runCatching {
            val raw = gson.toJson(session)
            val encrypted = encrypt(raw, KEY_SESSION_ENC)
            synchronized(stateLock) {
                if (sessionVersion == ver) {
                    prefs.edit().putString(KEY_SESSION_ENC, encrypted).apply()
                }
            }
        }.onFailure { err ->
            clearCachedKeyIfInvalid(err)
        }
    }

    override fun updateProfile(profile: FriendProfile) {
        val current = _sessionFlow.value ?: return
        if (current.profile == profile) return
        saveSession(current.copy(profile = profile))
    }

    override fun saveLastSyncedAt(epochMillis: Long) {
        synchronized(stateLock) {
            lastSyncMutated = true
            _lastSyncedAtFlow.value = epochMillis
        }
        prefs.edit().putLong(KEY_LAST_SYNC, epochMillis).apply()
    }

    override fun saveDashboardCache(dashboard: FriendsDashboard) {
        val existing = _cachedDashboardFlow.value
        if (existing != null &&
            existing.copy(fetchedAtMillis = 0L) == dashboard.copy(fetchedAtMillis = 0L)
        ) {
            return
        }
        val ver = synchronized(stateLock) {
            dashboardMutated = true
            _cachedDashboardFlow.value = dashboard
            ++dashboardVersion
        }
        runCatching {
            val encrypted = encrypt(gson.toJson(dashboard), KEY_DASHBOARD_ENC)
            synchronized(stateLock) {
                if (dashboardVersion == ver) {
                    prefs.edit().putString(KEY_DASHBOARD_ENC, encrypted).apply()
                }
            }
        }.onFailure { err ->
            clearCachedKeyIfInvalid(err)
        }
    }

    override fun clearSession() {
        synchronized(stateLock) {
            sessionMutated = true
            dashboardMutated = true
            lastSyncMutated = true
            sessionVersion++
            dashboardVersion++
            _sessionFlow.value = null
            _cachedDashboardFlow.value = null
            _lastSyncedAtFlow.value = 0L
        }
        prefs.edit()
            .remove(KEY_SESSION_ENC)
            .remove(KEY_DASHBOARD_ENC)
            .remove(KEY_LAST_SYNC)
            .apply()
    }

    private fun readSession(expectedVersion: Long): AuthSession? {
        val enc = runCatching { prefs.getString(KEY_SESSION_ENC, null) }.getOrNull() ?: return null
        return runCatching {
            val (dec, needsMigration) = decryptWithMigration(enc, KEY_SESSION_ENC)
            val parsed = gson.fromJson(dec, AuthSession::class.java)
            if (needsMigration && parsed != null) {
                migrateEncryptedValue(KEY_SESSION_ENC, dec, expectedVersion, isSession = true)
            }
            parsed
        }.onFailure { err ->
            clearCachedKeyIfInvalid(err)
        }.getOrNull()
    }

    private fun readCachedDashboard(expectedVersion: Long): FriendsDashboard? {
        val enc = runCatching { prefs.getString(KEY_DASHBOARD_ENC, null) }.getOrNull() ?: return null
        return runCatching {
            val (dec, needsMigration) = decryptWithMigration(enc, KEY_DASHBOARD_ENC)
            val parsed = gson.fromJson(dec, FriendsDashboard::class.java)
            if (needsMigration && parsed != null) {
                migrateEncryptedValue(KEY_DASHBOARD_ENC, dec, expectedVersion, isSession = false)
            }
            parsed
        }.onFailure { err ->
            clearCachedKeyIfInvalid(err)
        }.getOrNull()
    }

    private fun migrateEncryptedValue(
        prefKey: String,
        plainText: String,
        expectedVersion: Long,
        isSession: Boolean
    ) {
        runCatching {
            val upgraded = encrypt(plainText, prefKey)
            synchronized(stateLock) {
                val unchanged = if (isSession) {
                    !sessionMutated && sessionVersion == expectedVersion
                } else {
                    !dashboardMutated && dashboardVersion == expectedVersion
                }
                if (unchanged) {
                    prefs.edit().putString(prefKey, upgraded).apply()
                }
            }
        }.onFailure { err ->
            clearCachedKeyIfInvalid(err)
        }
    }

    private fun clearCachedKeyIfInvalid(err: Throwable) {
        if (err is KeyStoreException || err is UnrecoverableKeyException) {
            synchronized(keyLock) {
                cachedKey = null
            }
        }
    }

    private fun getOrCreateKey(): SecretKey {
        cachedKey?.let { return it }
        synchronized(keyLock) {
            cachedKey?.let { return it }
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                cachedKey = existing
                return existing
            }

            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            return generator.generateKey().also { cachedKey = it }
        }
    }

    private fun encrypt(plainText: String, prefKey: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(prefKey.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$AAD_VERSION_PREFIX:$ivB64:$dataB64"
    }

    private fun decryptWithMigration(payload: String, prefKey: String): Pair<String, Boolean> {
        val parts = payload.split(":")
        return when {
            parts.size == 3 && parts[0] == AAD_VERSION_PREFIX -> {
                val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                val data = Base64.decode(parts[2], Base64.NO_WRAP)
                val plain = decryptBytes(iv, data, aad = prefKey.toByteArray(Charsets.UTF_8))
                plain to false
            }
            parts.size == 2 -> {
                // Legacy ciphertext written before AAD binding; migrate transparently on next write.
                val iv = Base64.decode(parts[0], Base64.NO_WRAP)
                val data = Base64.decode(parts[1], Base64.NO_WRAP)
                val plain = decryptBytes(iv, data, aad = null)
                plain to true
            }
            else -> throw IllegalArgumentException("Malformed encrypted payload")
        }
    }

    private fun decryptBytes(iv: ByteArray, data: ByteArray, aad: ByteArray?): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        if (aad != null) {
            cipher.updateAAD(aad)
        }
        return String(cipher.doFinal(data), Charsets.UTF_8)
    }

    companion object {
        const val PREFS_NAME = "monk_auth_secure"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "monk_auth_aes_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val AAD_VERSION_PREFIX = "v2"
        private const val KEY_SESSION_ENC = "session_enc"
        private const val KEY_DASHBOARD_ENC = "dashboard_enc"
        private const val KEY_LAST_SYNC = "last_sync_ms"
    }
}
