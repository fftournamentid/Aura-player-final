package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore (AES-256-GCM) credential store for personal device tokens & keys.
 * Used exclusively to protect:
 *  - Google Drive OAuth 2.0 access/refresh tokens & connected account metadata
 *  - User-configured personal Google Cloud OAuth Client ID
 *  - User-configured personal Gemini API key
 *
 * Passwords are NEVER stored. Secrets are NEVER logged.
 */
class SecureCredentialStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveSecret(key: String, plainValue: String?) {
        if (plainValue.isNullOrBlank()) {
            prefs.edit().remove(key).apply()
            return
        }
        val encrypted = encrypt(plainValue.trim()) ?: return
        prefs.edit().putString(key, encrypted).apply()
    }

    fun getSecret(key: String): String? {
        val stored = prefs.getString(key, null) ?: return null
        return decrypt(stored)
    }

    fun clearSecret(key: String) {
        prefs.edit().remove(key).apply()
    }

    // --- Typed helpers ---

    fun saveGeminiApiKey(apiKey: String?) = saveSecret(KEY_GEMINI_API_KEY, apiKey)
    fun getGeminiApiKey(): String? = getSecret(KEY_GEMINI_API_KEY)
    fun hasGeminiApiKey(): Boolean = !getGeminiApiKey().isNullOrBlank()

    fun saveGoogleOAuthClientId(clientId: String?) = saveSecret(KEY_GOOGLE_CLIENT_ID, clientId)
    fun getGoogleOAuthClientId(): String? = getSecret(KEY_GOOGLE_CLIENT_ID)

    fun saveDriveTokens(
        accessToken: String,
        refreshToken: String?,
        expiresAtMs: Long,
        accountEmail: String?,
        grantedScope: String?
    ) {
        saveSecret(KEY_DRIVE_ACCESS_TOKEN, accessToken)
        if (!refreshToken.isNullOrBlank()) {
            saveSecret(KEY_DRIVE_REFRESH_TOKEN, refreshToken)
        }
        prefs.edit()
            .putLong(KEY_DRIVE_EXPIRES_AT, expiresAtMs)
            .putString(KEY_DRIVE_SCOPE, grantedScope.orEmpty())
            .apply()
        if (!accountEmail.isNullOrBlank()) {
            saveSecret(KEY_DRIVE_ACCOUNT_EMAIL, accountEmail)
        }
    }

    fun getDriveAccessToken(): String? = getSecret(KEY_DRIVE_ACCESS_TOKEN)
    fun getDriveRefreshToken(): String? = getSecret(KEY_DRIVE_REFRESH_TOKEN)
    fun getDriveExpiresAtMs(): Long = prefs.getLong(KEY_DRIVE_EXPIRES_AT, 0L)
    fun getDriveAccountEmail(): String? = getSecret(KEY_DRIVE_ACCOUNT_EMAIL)
    fun getDriveGrantedScope(): String = prefs.getString(KEY_DRIVE_SCOPE, "") ?: ""

    fun isDriveConnected(): Boolean {
        return !getDriveAccessToken().isNullOrBlank() || !getDriveRefreshToken().isNullOrBlank()
    }

    fun clearDriveSession() {
        clearSecret(KEY_DRIVE_ACCESS_TOKEN)
        clearSecret(KEY_DRIVE_REFRESH_TOKEN)
        clearSecret(KEY_DRIVE_ACCOUNT_EMAIL)
        prefs.edit()
            .remove(KEY_DRIVE_EXPIRES_AT)
            .remove(KEY_DRIVE_SCOPE)
            .apply()
    }

    fun maskSecret(raw: String?): String {
        if (raw.isNullOrBlank()) return "Not configured"
        val trimmed = raw.trim()
        if (trimmed.length <= 8) return "••••••••"
        return "${trimmed.take(4)}••••••••${trimmed.takeLast(4)}"
    }

    private fun getOrCreateKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    private fun encrypt(plainText: String): String? {
        return try {
            val secretKey = getOrCreateKey() ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(1 + iv.size + cipherBytes.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    private fun decrypt(encoded: String): String? {
        return try {
            val secretKey = getOrCreateKey() ?: return null
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size < 14) return null
            val ivLength = combined[0].toInt() and 0xFF
            if (ivLength < 12 || combined.size <= 1 + ivLength) return null
            val iv = combined.copyOfRange(1, 1 + ivLength)
            val cipherBytes = combined.copyOfRange(1 + ivLength, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "aura_player_aes256_credentials_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "aura_secure_credentials_store"

        private const val KEY_GEMINI_API_KEY = "enc_gemini_api_key"
        private const val KEY_GOOGLE_CLIENT_ID = "enc_google_oauth_client_id"
        private const val KEY_DRIVE_ACCESS_TOKEN = "enc_drive_access_token"
        private const val KEY_DRIVE_REFRESH_TOKEN = "enc_drive_refresh_token"
        private const val KEY_DRIVE_ACCOUNT_EMAIL = "enc_drive_account_email"
        private const val KEY_DRIVE_EXPIRES_AT = "drive_token_expires_at"
        private const val KEY_DRIVE_SCOPE = "drive_granted_scope"
    }
}
