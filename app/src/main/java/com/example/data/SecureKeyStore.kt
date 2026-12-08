package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import com.example.model.AiProviderId
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val TAG = "SecureKeyStore"
private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
private const val KEY_ALIAS = "termmcp_user_api_keys_aes"
private const val PREFS_NAME = "termmcp_encrypted_keys"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_TAG_BITS = 128

/**
 * Encrypts and stores end-user API keys strictly on-device using Android Keystore AES-256-GCM.
 * Keys are never hardcoded, never bundled in the APK, and never written to logs.
 */
class SecureKeyStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun saveApiKey(provider: AiProviderId, rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            clearApiKey(provider)
            return
        }
        try {
            val encrypted = encrypt(trimmed)
            prefs.edit().putString(prefKey(provider), encrypted).apply()
        } catch (e: Exception) {
            // AndroidKeyStore can fail on some devices (key invalidated after
            // lock-screen change, etc.). Never crash the settings UI for it.
            Log.w(TAG, "Unable to encrypt provider key; keeping previous value", e)
        }
    }

    fun getApiKey(provider: AiProviderId): String {
        val stored = prefs.getString(prefKey(provider), null) ?: return ""
        return decrypt(stored)
    }

    fun clearApiKey(provider: AiProviderId) {
        prefs.edit().remove(prefKey(provider)).apply()
    }

    fun hasApiKey(provider: AiProviderId): Boolean = getApiKey(provider).isNotBlank()

    fun getMaskedPreview(provider: AiProviderId): String {
        val key = getApiKey(provider)
        if (key.isBlank()) return ""
        return if (key.length <= 8) {
            "••••••••"
        } else {
            "${key.take(4)}••••••••${key.takeLast(4)}"
        }
    }

    fun configuredProviders(): Set<AiProviderId> =
        AiProviderId.entries.filter { hasApiKey(it) }.toSet()

    private fun prefKey(provider: AiProviderId): String = "enc_key_${provider.name}"

    private fun getOrCreateSecretKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val buffer = ByteBuffer.allocate(4 + iv.size + ciphertext.size)
        buffer.putInt(iv.size)
        buffer.put(iv)
        buffer.put(ciphertext)
        return Base64.encodeToString(buffer.array(), Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        return try {
            val bytes = Base64.decode(encoded, Base64.NO_WRAP)
            val buffer = ByteBuffer.wrap(bytes)
            val ivLen = buffer.int
            if (ivLen <= 0 || ivLen > 32) return ""
            val iv = ByteArray(ivLen)
            buffer.get(iv)
            val ciphertext = ByteArray(buffer.remaining())
            buffer.get(ciphertext)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to decrypt stored provider key", e)
            ""
        }
    }
}
