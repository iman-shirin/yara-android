package com.yara.assistant

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts small secrets with an AES-256 key protected by Android Keystore.
 * The key itself is never stored in app preferences or source control.
 */
internal class SecureSecretStore(context: Context) {
    private val prefs = context.getSharedPreferences("yara_secure_secrets", Context.MODE_PRIVATE)
    private val unreadableNames = mutableSetOf<String>()

    @Synchronized
    fun read(name: String): String {
        val packed = prefs.getString(name, null) ?: return ""
        return runCatching {
            val parts = packed.split(':', limit = 2)
            require(parts.size == 2) { "Encrypted value is malformed" }
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val key = existingKeyOrNull() ?: throw IllegalStateException("Secret encryption key is unavailable")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrElse {
            // Fail closed: never return ciphertext or an unverified value as a key.
            unreadableNames += name
            ""
        }
    }

    @Synchronized
    fun write(name: String, value: String) {
        if (value.isBlank()) {
            if (prefs.contains(name) && read(name).isBlank()) {
                throw IllegalStateException("Encrypted value '$name' cannot be verified; refusing to delete it")
            }
            check(prefs.edit().remove(name).commit()) { "Could not remove encrypted secret" }
            unreadableNames -= name
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val packed = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
        check(prefs.edit().putString(name, packed).commit()) { "Could not persist encrypted secret" }
        unreadableNames -= name
    }

    private fun existingKeyOrNull(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateKey(): SecretKey {
        existingKeyOrNull()?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "yara_api_key_aes"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
