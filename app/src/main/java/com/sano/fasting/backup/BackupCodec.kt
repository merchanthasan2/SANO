package com.sano.fasting.backup

import com.sano.fasting.data.BackupData
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * The backup file format. Backups from every released version must stay readable: fields may be added with a default,
 * but never renamed, removed or given another meaning. BackupVersionsTest reads files written by real old releases.
 */
object BackupCodec {
    private const val FORMAT = "sano-backup"
    private val MAGIC = "SANOENC1".toByteArray(Charsets.US_ASCII)
    private const val ITERATIONS = 120_000

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

    /** Encrypts with AES-256-GCM and a PBKDF2-SHA256 derived key when [password] is set. */
    fun encode(data: BackupData, password: String?): ByteArray {
        val text = json.encodeToString(BackupData.serializer(), data).toByteArray(Charsets.UTF_8)
        return if (password.isNullOrEmpty()) text else encrypt(text, password)
    }

    fun isEncrypted(bytes: ByteArray): Boolean =
        bytes.size >= MAGIC.size && bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)

    /** Returns null when the file isn't a backup. */
    fun parse(bytes: ByteArray): BackupData? {
        val root = runCatching { json.parseToJsonElement(bytes.toString(Charsets.UTF_8)) }.getOrNull() as? JsonObject ?: return null
        // Checked on the file itself: BackupData fills in a default, so any JSON object would otherwise pass as an empty backup.
        if ((root["format"] as? JsonPrimitive)?.content != FORMAT) return null
        // Unreadable settings must not cost someone their health records.
        return decode(root) ?: decode(JsonObject(root - "settings"))
    }

    private fun decode(root: JsonObject): BackupData? =
        runCatching { json.decodeFromJsonElement(BackupData.serializer(), root) }.getOrNull()

    /** Returns null when the password is wrong or the file is damaged. */
    fun decrypt(bytes: ByteArray, password: String): BackupData? =
        runCatching { decryptBytes(bytes, password) }.getOrNull()?.let(::parse)

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(key, "AES")
    }

    private fun encrypt(plain: ByteArray, password: String): ByteArray {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(128, iv))
        cipher.updateAAD(MAGIC)
        return MAGIC + salt + iv + cipher.doFinal(plain)
    }

    private fun decryptBytes(bytes: ByteArray, password: String): ByteArray {
        var p = MAGIC.size
        val salt = bytes.copyOfRange(p, p + 16); p += 16
        val iv = bytes.copyOfRange(p, p + 12); p += 12
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(128, iv))
        cipher.updateAAD(MAGIC)
        return cipher.doFinal(bytes, p, bytes.size - p)
    }
}
