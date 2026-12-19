package com.example.astra.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM vault for optional third-party provider credentials.
 * Credentials never leave the device except in outbound HTTPS Authorization headers to the chosen endpoint.
 */
class SecureVault(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun putSecret(slot: String, rawValue: String): Boolean {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) {
            removeSecret(slot)
            return true
        }
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + ciphertext.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
            val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
            prefs.edit().putString(slot, encoded).apply()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to encrypt secret for slot=$slot", e)
            false
        }
    }

    fun getSecret(slot: String): String? {
        val encoded = prefs.getString(slot, null) ?: return null
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size < 2) return null
            val ivLen = combined[0].toInt() and 0xFF
            if (combined.size <= 1 + ivLen) return null
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decrypt secret for slot=$slot", e)
            null
        }
    }

    fun hasSecret(slot: String): Boolean = !getSecret(slot).isNullOrBlank()

    fun maskedPreview(slot: String): String {
        val secret = getSecret(slot) ?: return "Not configured"
        if (secret.length <= 6) return "••••••"
        return "${secret.take(3)}••••${secret.takeLast(4)}"
    }

    fun removeSecret(slot: String) {
        prefs.edit().remove(slot).apply()
    }

    fun configuredSlotCount(slots: List<String>): Int = slots.count { hasSecret(it) }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val TAG = "SecureVault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "astra_provider_vault_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "astra_encrypted_credentials"

        const val SLOT_OPENAI = "api_key_openai"
        const val SLOT_ANTHROPIC = "api_key_anthropic"
        const val SLOT_GROK = "api_key_grok"
        const val SLOT_DEEPSEEK = "api_key_deepseek"
        const val SLOT_CUSTOM = "api_key_custom"
        const val SLOT_BRAVE_SEARCH = "api_key_brave_search"
        const val SLOT_GOOGLE_SEARCH = "api_key_google_search"
        const val SLOT_GOOGLE_CX = "id_google_cx"

        val ALL_SLOTS = listOf(
            SLOT_OPENAI,
            SLOT_ANTHROPIC,
            SLOT_GROK,
            SLOT_DEEPSEEK,
            SLOT_CUSTOM,
            SLOT_BRAVE_SEARCH,
            SLOT_GOOGLE_SEARCH,
            SLOT_GOOGLE_CX
        )
    }
}
