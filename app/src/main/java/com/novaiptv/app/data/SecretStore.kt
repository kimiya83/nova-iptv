package com.novaiptv.app.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object SecretStore {

    private const val TAG = "SecretStore"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "nova_iptv_secret_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREFIX = "enc1:"
    private const val IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128

    private val lock = Any()

    fun encrypt(plain: String): String {
        if (plain.isEmpty()) return ""

        return synchronized(lock) {
            try {
                val secretKey = getOrCreateSecretKey()
                val cipher = Cipher.getInstance(TRANSFORMATION)
                // AndroidKeyStore با تنظیم پیش‌فرض خودکار یک IV تصادفی ۱۲ بایتی تولید می‌کند.
                cipher.init(Cipher.ENCRYPT_MODE, secretKey)
                val iv = cipher.iv
                if (iv == null || iv.size != IV_LENGTH_BYTES) {
                    throw IllegalStateException("Unexpected IV size from KeyStore")
                }
                val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
                val combined = ByteArray(iv.size + ciphertext.size)
                System.arraycopy(iv, 0, combined, 0, iv.size)
                System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
                PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
            } catch (e: Exception) {
                // Intentional trade-off for weak or buggy TV Keystore devices:
                // keep the plain value instead of failing the save and losing user data.
                Log.w(TAG, "Encryption failed; falling back to plain storage", e)
                plain
            }
        }
    }

    fun decrypt(stored: String): String {
        if (stored.isEmpty()) return ""
        if (!stored.startsWith(PREFIX)) {
            // داده‌ی قدیمی (متن ساده) است؛ برای حفظ سازگاری بدون تغییر برگردانده می‌شود.
            return stored
        }

        return synchronized(lock) {
            try {
                val payload = stored.substring(PREFIX.length)
                val combined = Base64.decode(payload, Base64.NO_WRAP)
                if (combined.size <= IV_LENGTH_BYTES) {
                    throw IllegalArgumentException("Encrypted payload too short")
                }

                val iv = combined.copyOfRange(0, IV_LENGTH_BYTES)
                val ciphertext = combined.copyOfRange(IV_LENGTH_BYTES, combined.size)

                val secretKey = getExistingSecretKey()
                    ?: throw IllegalStateException("Secret key not found in KeyStore")

                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    secretKey,
                    GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
                )
                val plainBytes = cipher.doFinal(ciphertext)
                String(plainBytes, Charsets.UTF_8)
            } catch (e: Exception) {
                Log.w(TAG, "Decryption failed", e)
                ""
            }
        }
    }

    private fun getExistingSecretKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val entry = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        return entry?.secretKey
    }

    private fun getOrCreateSecretKey(): SecretKey {
        getExistingSecretKey()?.let { return it }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(false)
            .build()

        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }
}
