package com.sano.fasting.health

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.sano.fasting.security.SecureStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Keeps report files (PDFs, photos) in app-private storage, each encrypted with AES-256-GCM under a key
 * wrapped by the Android Keystore. Files are only decrypted into the cache while being viewed or shared.
 */
class ReportStore(private val context: Context, private val secureStore: SecureStore) {
    data class Imported(val fileId: String, val name: String, val mime: String, val size: Long)

    private val dir: File get() = File(context.filesDir, "reports").apply { mkdirs() }
    private val viewDir: File get() = File(context.cacheDir, "view").apply { mkdirs() }
    private val captureDir: File get() = File(context.cacheDir, "capture").apply { mkdirs() }
    private val key by lazy { SecretKeySpec(secureStore.fileKey(), "AES") }

    private fun file(id: String) = File(dir, "$id.enc")

    suspend fun import(uri: Uri): Imported = withContext(Dispatchers.IO) {
        val cr = context.contentResolver
        var name = "Attachment"
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.let { name = it }
        }
        val mime = cr.getType(uri) ?: guessMime(name)
        val bytes = cr.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buf); if (n < 0) break
                total += n
                require(total <= MAX_BYTES) { "Files must be smaller than 30 MB" }
                out.write(buf, 0, n)
            }
            out.toByteArray()
        } ?: error("Could not read the file")
        val id = UUID.randomUUID().toString()
        write(id, bytes)
        Imported(id, name, mime, bytes.size.toLong())
    }

    fun write(id: String, plain: ByteArray) {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val tmp = File(dir, "$id.tmp")
        tmp.outputStream().use { it.write(MAGIC); it.write(iv); it.write(cipher.doFinal(plain)) }
        if (!tmp.renameTo(file(id))) { tmp.delete(); error("Could not save the file") }
    }

    fun read(id: String): ByteArray {
        val data = file(id).readBytes()
        require(data.size > MAGIC.size + 12 && data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) { "Unreadable file" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, data, MAGIC.size, 12))
        return cipher.doFinal(data, MAGIC.size + 12, data.size - MAGIC.size - 12)
    }

    fun exists(id: String) = file(id).exists()

    fun delete(ids: Collection<String>) = ids.forEach { file(it).delete() }

    /** Decrypts a file into the private cache so it can be rendered or handed to another app. */
    suspend fun decryptForViewing(id: String, name: String): File = withContext(Dispatchers.IO) {
        val ext = name.substringAfterLast('.', "").take(5).ifEmpty { "bin" }
        val out = File(viewDir, "${id.take(8)}-${sanitize(name.substringBeforeLast('.'))}.$ext")
        if (!out.exists()) out.writeBytes(read(id))
        out
    }

    fun clearViewCache() {
        viewDir.listFiles()?.forEach { it.delete() }
        captureDir.listFiles()?.forEach { it.delete() }
    }

    fun uriFor(f: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)

    /** A fresh content Uri the camera app can write a photo to. */
    fun newCaptureUri(): Uri = uriFor(File(captureDir, "scan-${System.currentTimeMillis()}.jpg"))

    /** Removes encrypted files no report refers to (left behind by an abandoned edit or a restore). */
    fun sweep(referenced: Set<String>, olderThanMs: Long = 60 * 60_000L) {
        val cutoff = System.currentTimeMillis() - olderThanMs
        dir.listFiles()?.forEach { f ->
            val id = f.name.substringBefore('.')
            if (id !in referenced && f.lastModified() < cutoff) f.delete()
        }
    }

    companion object {
        const val MAX_BYTES = 30L * 1024 * 1024
        private val MAGIC = "SANOF1".toByteArray()

        private fun sanitize(s: String) = s.replace(Regex("[^A-Za-z0-9._-]+"), "_").take(40).ifEmpty { "file" }

        fun guessMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "heic" -> "image/heic"
            else -> "application/octet-stream"
        }
    }
}
