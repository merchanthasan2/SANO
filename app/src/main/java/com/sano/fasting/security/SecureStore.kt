package com.sano.fasting.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Small secret store: values are encrypted with an AES-256-GCM key that never leaves the Android Keystore
 * (hardware-backed where available) and the ciphertext is kept in private SharedPreferences.
 */
class SecureStore(context: Context) {
    private val prefs = context.getSharedPreferences("sano_secure", Context.MODE_PRIVATE)

    private fun keystore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun masterKey(create: Boolean): SecretKey? {
        val ks = keystore()
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        if (!create) return null
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, masterKey(create = true))
        val out = cipher.iv + cipher.doFinal(plain)
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): ByteArray? = try {
        val key = masterKey(create = false) ?: return null
        val data = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, data, 0, IV_SIZE))
        cipher.doFinal(data, IV_SIZE, data.size - IV_SIZE)
    } catch (e: Exception) {
        null
    }

    fun putString(name: String, value: String?) {
        if (value == null) prefs.edit().remove(name).apply()
        else prefs.edit().putString(name, encrypt(value.toByteArray(Charsets.UTF_8))).apply()
    }

    fun getString(name: String): String? = prefs.getString(name, null)?.let { decrypt(it)?.toString(Charsets.UTF_8) }

    /**
     * Returns the database passphrase, generating it on first use. If a passphrase was stored but can no longer be
     * decrypted, [onLost] is called before a new one is generated so the caller can discard the unreadable database.
     */
    @Synchronized
    fun databasePassphrase(onLost: (String) -> Unit): ByteArray {
        val stored = prefs.getString(DB_PASS, null)
        if (stored != null) {
            decrypt(stored)?.let { key -> return if (prefs.getBoolean(DB_RAW, false)) rawKeySpec(key) else key }
            onLost("keystore entry missing or invalid")
        }
        val fresh = ByteArray(32).also { SecureRandom().nextBytes(it) }
        prefs.edit().putString(DB_PASS, encrypt(fresh)).putBoolean(DB_RAW, true).commit()
        return rawKeySpec(fresh)
    }

    /** Random 256-bit key for encrypting stored report files, itself wrapped by the Keystore master key. */
    @Synchronized
    fun fileKey(): ByteArray {
        prefs.getString(FILE_KEY, null)?.let { stored -> decrypt(stored)?.let { return it } }
        val fresh = ByteArray(32).also { SecureRandom().nextBytes(it) }
        prefs.edit().putString(FILE_KEY, encrypt(fresh)).commit()
        return fresh
    }

    /** SQLCipher raw-key syntax: a random 256-bit key used directly, skipping the slow PBKDF2 derivation on every open. */
    private fun rawKeySpec(key: ByteArray): ByteArray =
        ("x'" + key.joinToString("") { "%02X".format(it) } + "'").toByteArray(Charsets.US_ASCII)

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "sano_master_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12
        private const val DB_PASS = "db_passphrase"
        private const val DB_RAW = "db_raw_key"
        private const val FILE_KEY = "file_key"
        const val BACKUP_PASSWORD = "backup_password"
    }
}
