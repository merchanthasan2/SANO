package com.sano.fasting.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sano.fasting.BuildConfig
import com.sano.fasting.SanoApp
import com.sano.fasting.data.BackupData
import com.sano.fasting.data.SanoRepository
import com.sano.fasting.data.SettingsRepository
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.durationMillis
import com.sano.fasting.security.SecureStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import com.sano.fasting.data.BackupAttachment
import com.sano.fasting.health.ReportStore
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

sealed interface BackupFile {
    data class Plain(val data: BackupData) : BackupFile
    data class Encrypted(val bytes: ByteArray) : BackupFile
    data class Invalid(val reason: String) : BackupFile
}

class BackupManager(
    private val context: Context,
    private val repositoryProvider: () -> SanoRepository,
    private val settings: SettingsRepository,
    private val secureStore: SecureStore,
    private val reportStoreProvider: () -> ReportStore,
) {
    private val reportStore: ReportStore get() = reportStoreProvider()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val repository: SanoRepository get() = repositoryProvider()

    var backupPassword: String?
        get() = secureStore.getString(SecureStore.BACKUP_PASSWORD)
        set(value) = secureStore.putString(SecureStore.BACKUP_PASSWORD, value?.takeIf { it.isNotEmpty() })

    val hasPassword: Boolean get() = !backupPassword.isNullOrEmpty()

    fun suggestedName(prefix: String = "kairo-backup"): String {
        val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm").format(LocalDateTime.now())
        return "$prefix-$stamp.${if (hasPassword) "sano" else "json"}"
    }

    val mimeType: String get() = if (hasPassword) "application/octet-stream" else "application/json"

    private suspend fun encode(): ByteArray {
        val data = withAttachments(repository.snapshot(settings.current(), BuildConfig.VERSION_NAME))
        val text = json.encodeToString(BackupData.serializer(), data).toByteArray(Charsets.UTF_8)
        val pw = backupPassword
        return if (pw.isNullOrEmpty()) text else encrypt(text, pw)
    }

    /** Adds report files to the backup (up to [MAX_ATTACHMENT_BYTES] in total so the backup stays restorable). */
    private fun withAttachments(data: BackupData): BackupData {
        var total = 0L
        val list = data.reportFiles.distinctBy { it.fileId }.mapNotNull { f ->
            if (!reportStore.exists(f.fileId) || total + f.size > MAX_ATTACHMENT_BYTES) return@mapNotNull null
            runCatching { reportStore.read(f.fileId) }.getOrNull()?.let { bytes ->
                total += bytes.size
                BackupAttachment(f.fileId, android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP))
            }
        }
        return data.copy(attachments = list)
    }

    suspend fun exportTo(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = encode()
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: error("Could not open file")
            settings.update { it.copy(lastBackupAt = System.currentTimeMillis()) }
        }
    }

    suspend fun read(uri: Uri): BackupFile = withContext(Dispatchers.IO) {
        val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            ?: return@withContext BackupFile.Invalid("Could not read the file")
        if (bytes.size >= MAGIC.size && bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) return@withContext BackupFile.Encrypted(bytes)
        parse(bytes)?.let { BackupFile.Plain(it) } ?: BackupFile.Invalid("This doesn't look like a Kairo backup")
    }

    suspend fun decrypt(file: BackupFile.Encrypted, password: String): BackupData? = withContext(Dispatchers.Default) {
        runCatching { decryptBytes(file.bytes, password) }.getOrNull()?.let { parse(it) }
    }

    private fun parse(bytes: ByteArray): BackupData? = runCatching {
        json.decodeFromString(BackupData.serializer(), bytes.toString(Charsets.UTF_8)).takeIf { it.format == "sano-backup" }
    }.getOrNull()

    suspend fun restore(data: BackupData) = withContext(Dispatchers.IO) {
        data.attachments.forEach { a ->
            runCatching { reportStore.write(a.fileId, android.util.Base64.decode(a.data, android.util.Base64.NO_WRAP)) }
        }
        repository.restore(data.copy(attachments = emptyList()))
        runCatching { reportStore.sweep(data.reportFiles.map { it.fileId }.toSet(), olderThanMs = 0) }
        data.settings?.let { restored ->
            settings.update { current ->
                restored.copy(
                    onboardingDone = true,
                    autoBackup = current.autoBackup,
                    backupFolderUri = current.backupFolderUri,
                    lastBackupAt = current.lastBackupAt,
                )
            }
        }
    }

    // ---- Auto backup -------------------------------------------------------------------------------------------------

    fun scheduleAutoBackup(s: UserSettings) {
        val wm = WorkManager.getInstance(context)
        if (s.autoBackup && s.backupFolderUri != null) {
            val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        } else {
            wm.cancelUniqueWork(WORK_NAME)
        }
    }

    /** Writes a backup into the user-chosen folder and keeps only the newest [UserSettings.keepBackups] auto backups. */
    suspend fun runAutoBackup(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val s = settings.current()
            val folderUri = s.backupFolderUri ?: error("No backup folder selected")
            val folder = DocumentFile.fromTreeUri(context, Uri.parse(folderUri)) ?: error("Backup folder unavailable")
            if (!folder.canWrite()) error("Kairo can no longer write to the backup folder — choose it again in Settings")
            val name = suggestedName("kairo-auto")
            val file = folder.createFile(mimeType, name) ?: error("Could not create backup file")
            val bytes = encode()
            context.contentResolver.openOutputStream(file.uri, "wt")?.use { it.write(bytes) } ?: error("Could not write backup")
            folder.listFiles()
                .filter { it.name?.startsWith("kairo-auto-") == true || it.name?.startsWith("sano-auto-") == true }
                .sortedByDescending { it.name }
                .drop(s.keepBackups.coerceAtLeast(1))
                .forEach { it.delete() }
            settings.update { it.copy(lastBackupAt = System.currentTimeMillis()) }
            file.name ?: name
        }
    }

    // ---- CSV ---------------------------------------------------------------------------------------------------------

    suspend fun exportCsv(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val d = repository.snapshot(null, BuildConfig.VERSION_NAME)
            val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            fun t(ms: Long?) = ms?.let { fmt.format(LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault())) } ?: ""
            fun q(s: String?) = "\"" + (s ?: "").replace("\"", "\"\"") + "\""
            fun n(v: Number?) = v?.toString() ?: ""
            val files = linkedMapOf(
                "fasts.csv" to buildString {
                    appendLine("start,end,duration_hours,goal_hours,plan,mood,note")
                    d.fasts.forEach { appendLine("${t(it.startTime)},${t(it.endTime)},${String.format(java.util.Locale.US, "%.2f", it.durationMillis() / 3_600_000.0)},${String.format(java.util.Locale.US, "%.1f", it.targetMinutes / 60.0)},${it.planId},${n(it.mood)},${q(it.note)}") }
                },
                "meals.csv" to buildString {
                    appendLine("time,type,description,calories,quality,note")
                    d.meals.forEach { appendLine("${t(it.time)},${it.type},${q(it.description)},${n(it.calories)},${n(it.quality)},${q(it.note)}") }
                },
                "weight.csv" to buildString {
                    appendLine("time,weight_kg,note")
                    d.weights.forEach { appendLine("${t(it.time)},${String.format(java.util.Locale.US, "%.2f", it.kg)},${q(it.note)}") }
                },
                "measurements.csv" to buildString {
                    appendLine("time,waist_cm,hips_cm,chest_cm,arm_cm,thigh_cm,neck_cm,body_fat_pct")
                    d.measurements.forEach { appendLine("${t(it.time)},${n(it.waistCm)},${n(it.hipsCm)},${n(it.chestCm)},${n(it.armCm)},${n(it.thighCm)},${n(it.neckCm)},${n(it.bodyFatPct)}") }
                },
                "water.csv" to buildString {
                    appendLine("time,ml")
                    d.water.forEach { appendLine("${t(it.time)},${it.ml}") }
                },
                "vitals.csv" to buildString {
                    appendLine("time,type,value,value2,value3,context,note")
                    appendLine("# blood pressure: value=systolic value2=diastolic value3=pulse; glucose in mg/dL; temperature in °C")
                    d.vitals.forEach { appendLine("${t(it.time)},${it.type},${n(it.value)},${n(it.value2)},${n(it.value3)},${it.context ?: ""},${q(it.note)}") }
                },
                "lab_results.csv" to buildString {
                    appendLine("date,marker,name,value,unit,ref_low,ref_high,report,note")
                    val titles = d.reports.associate { it.id to it.title }
                    d.labResults.forEach { appendLine("${t(it.time)},${it.marker},${q(it.name)},${n(it.value)},${q(it.unit)},${n(it.refLow)},${n(it.refHigh)},${q(it.reportId?.let(titles::get))},${q(it.note)}") }
                },
                "medications.csv" to buildString {
                    appendLine("name,dose,purpose,times,instructions,active,reminders")
                    d.medications.forEach { m ->
                        val times = com.sano.fasting.domain.Health.parseTimes(m.times).joinToString(" ") { "%02d:%02d".format(it / 60, it % 60) }
                        appendLine("${q(m.name)},${q(m.dose)},${q(m.purpose)},$times,${q(m.instructions)},${m.active},${m.remind}")
                    }
                },
                "medication_log.csv" to buildString {
                    appendLine("date,scheduled,medication,status,recorded_at")
                    val names = d.medications.associate { it.id to it.name }
                    d.medLogs.forEach { l ->
                        appendLine("${java.time.LocalDate.ofEpochDay(l.day)},${"%02d:%02d".format(l.slot / 60, l.slot % 60)},${q(names[l.medId])},${if (l.taken) "taken" else "skipped"},${t(l.time)}")
                    }
                },
                "reports.csv" to buildString {
                    appendLine("date,title,category,provider,files,note")
                    d.reports.forEach { r -> appendLine("${t(r.time)},${q(r.title)},${q(r.category)},${q(r.provider)},${d.reportFiles.count { it.reportId == r.id }},${q(r.note)}") }
                },
            )
            val out = ByteArrayOutputStream()
            ZipOutputStream(out).use { zip ->
                files.forEach { (name, content) ->
                    zip.putNextEntry(ZipEntry(name)); zip.write(content.toByteArray(Charsets.UTF_8)); zip.closeEntry()
                }
            }
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(out.toByteArray()) } ?: error("Could not open file")
        }
    }

    // ---- Crypto: AES-256-GCM with a PBKDF2-SHA256 derived key ---------------------------------------------------------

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

    companion object {
        private val MAGIC = "SANOENC1".toByteArray(Charsets.US_ASCII)
        private const val ITERATIONS = 120_000
        const val WORK_NAME = "sano_auto_backup"
        private const val MAX_ATTACHMENT_BYTES = 80L * 1024 * 1024
    }
}

class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SanoApp
        return if (app.container.backups.runAutoBackup().isSuccess) Result.success()
        else if (runAttemptCount < 3) Result.retry() else Result.failure()
    }
}
