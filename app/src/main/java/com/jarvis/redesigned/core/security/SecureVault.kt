package com.jarvis.redesigned.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

object AesGcmCodec {
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TAG_BIT_LENGTH = 128

    fun encrypt(plainText: String, key: SecretKey): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val encodedIv = Base64.getEncoder().encodeToString(iv)
        val encodedData = Base64.getEncoder().encodeToString(cipherBytes)
        return "$encodedIv:$encodedData"
    }

    fun decrypt(payload: String, key: SecretKey): String? {
        val parts = payload.split(":")
        if (parts.size != 2) return null
        return runCatching {
            val iv = Base64.getDecoder().decode(parts[0])
            val cipherBytes = Base64.getDecoder().decode(parts[1])
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BIT_LENGTH, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }
}

@Singleton
class SecureVault @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "jarvis_master_aes256_gcm_v1"
        private const val PREFS_NAME = "jarvis_encrypted_vault_prefs"

        const val KEY_GEMINI_API = "enc_gemini_api_key"
        const val KEY_CUSTOM_API = "enc_custom_api_key"
        const val KEY_GITHUB_TOKEN = "enc_github_pat"
        const val KEY_SMART_HOME_TOKEN = "enc_smart_home_token"
        const val KEY_VOICE_PASSPHRASE = "enc_voice_passphrase"
    }

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun isKeystoreReady(): Boolean = runCatching { getOrCreateSecretKey() != null }.getOrDefault(false)

    fun encryptString(plainText: String): String {
        if (plainText.isEmpty()) return ""
        val key = getOrCreateSecretKey() ?: return plainText
        return AesGcmCodec.encrypt(plainText, key)
    }

    fun decryptString(cipherText: String): String {
        if (cipherText.isEmpty()) return ""
        val key = getOrCreateSecretKey() ?: return cipherText
        return AesGcmCodec.decrypt(cipherText, key) ?: cipherText
    }

    fun putSecret(keyName: String, plainValue: String) {
        val trimmed = plainValue.trim()
        if (trimmed.isEmpty()) {
            prefs.edit().remove(keyName).apply()
            return
        }
        val secretKey = getOrCreateSecretKey() ?: return
        val encrypted = AesGcmCodec.encrypt(trimmed, secretKey)
        prefs.edit().putString(keyName, encrypted).apply()
    }

    fun getSecret(keyName: String): String {
        val payload = prefs.getString(keyName, null) ?: return ""
        val secretKey = getOrCreateSecretKey() ?: return ""
        return AesGcmCodec.decrypt(payload, secretKey).orEmpty()
    }

    fun hasSecret(keyName: String): Boolean = getSecret(keyName).isNotBlank()

    fun clearAllSecrets() { prefs.edit().clear().apply() }

    private fun getOrCreateSecretKey(): SecretKey? {
        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return@runCatching existing

            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }.getOrNull()
    }
}
