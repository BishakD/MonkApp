package com.brainguard.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed encrypted session store using AndroidKeyStore AES-256-GCM.
 * Excluded from Android Auto Backup in res/xml/backup_rules.xml.
 * Zero extra alpha crypto dependencies required.
 */
class AuthSecureStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    private val _sessionFlow = MutableStateFlow(readSession())
    val sessionFlow: StateFlow<AuthSession?> = _sessionFlow.asStateFlow()

    private val _lastSyncedAtFlow = MutableStateFlow(prefs.getLong(KEY_LAST_SYNC, 0L))
    val lastSyncedAtFlow: StateFlow<Long> = _lastSyncedAtFlow.asStateFlow()

    private val _cachedDashboardFlow = MutableStateFlow(readCachedDashboard())
    val cachedDashboardFlow: StateFlow<FriendsDashboard?> = _cachedDashboardFlow.asStateFlow()

    fun getSession(): AuthSession? = _sessionFlow.value

    fun saveSession(session: AuthSession) {
        val raw = gson.toJson(session)
        val encrypted = encrypt(raw)
        prefs.edit().putString(KEY_SESSION_ENC, encrypted).apply()
        _sessionFlow.value = session
    }

    fun updateProfile(profile: FriendProfile) {
        val current = _sessionFlow.value ?: return
        saveSession(current.copy(profile = profile))
    }

    fun saveLastSyncedAt(epochMillis: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC, epochMillis).apply()
        _lastSyncedAtFlow.value = epochMillis
    }

    fun saveDashboardCache(dashboard: FriendsDashboard) {
        runCatching {
            val encrypted = encrypt(gson.toJson(dashboard))
            prefs.edit().putString(KEY_DASHBOARD_ENC, encrypted).apply()
            _cachedDashboardFlow.value = dashboard
        }
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_SESSION_ENC)
            .remove(KEY_DASHBOARD_ENC)
            .remove(KEY_LAST_SYNC)
            .apply()
        _sessionFlow.value = null
        _cachedDashboardFlow.value = null
        _lastSyncedAtFlow.value = 0L
    }

    private fun readSession(): AuthSession? {
        val enc = prefs.getString(KEY_SESSION_ENC, null) ?: return null
        return runCatching {
            val dec = decrypt(enc)
            gson.fromJson(dec, AuthSession::class.java)
        }.getOrNull()
    }

    private fun readCachedDashboard(): FriendsDashboard? {
        val enc = prefs.getString(KEY_DASHBOARD_ENC, null) ?: return null
        return runCatching {
            val dec = decrypt(enc)
            gson.fromJson(dec, FriendsDashboard::class.java)
        }.getOrNull()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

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
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$ivB64:$dataB64"
    }

    private fun decrypt(payload: String): String {
        val parts = payload.split(":")
        require(parts.size == 2) { "Malformed encrypted payload" }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val data = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(data), Charsets.UTF_8)
    }

    companion object {
        const val PREFS_NAME = "monk_auth_secure"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "monk_auth_aes_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_SESSION_ENC = "session_enc"
        private const val KEY_DASHBOARD_ENC = "dashboard_enc"
        private const val KEY_LAST_SYNC = "last_sync_ms"
    }
}
