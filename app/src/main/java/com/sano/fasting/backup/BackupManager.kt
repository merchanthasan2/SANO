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
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import com.sano.fasting.data.BackupAttachment
import com.sano.fasting.health.HealthConnectSync
import com.sano.fasting.health.HealthSyncStore
import com.sano.fasting.health.ReportStore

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
    private val healthSyncStoreProvider: () -> HealthSyncStore,
) {
    private val reportStore: ReportStore get() = reportStoreProvider()
    private val repository: SanoRepository get() = repositoryProvider()

    var backupPassword: String?
        get() = secureStore.getString(SecureStore.BACKUP_PASSWORD)
        set(value) = secureStore.putString(SecureStore.BACKUP_PASSWORD, value?.takeIf { it.isNotEmpty() })

    val hasPassword: Boolean get() = !backupPassword.isNullOrEmpty()

    fun suggestedName(prefix: String = "vitasync-backup"): String {
        val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm").format(LocalDateTime.now())
        return "$prefix-$stamp.${if (hasPassword) "sano" else "json"}"
    }

    val mimeType: String get() = if (hasPassword) "application/octet-stream" else "application/json"

    private suspend fun encode(): ByteArray {
        val data = withAttachments(repository.snapshot(settings.current(), BuildConfig.VERSION_NAME))
        return BackupCodec.encode(data, backupPassword)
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
        if (BackupCodec.isEncrypted(bytes)) return@withContext BackupFile.Encrypted(bytes)
        BackupCodec.parse(bytes)?.let { BackupFile.Plain(it) } ?: BackupFile.Invalid("This doesn't look like a VitaSync backup")
    }

    suspend fun decrypt(file: BackupFile.Encrypted, password: String): BackupData? = withContext(Dispatchers.Default) {
        BackupCodec.decrypt(file.bytes, password)
    }

    /** Replaces all entries with [data]. Waits for a running sync, which would otherwise add to the restored entries. */
    suspend fun restore(data: BackupData) = HealthConnectSync.exclusively { replaceAll(data) }

    private suspend fun replaceAll(data: BackupData) = withContext(Dispatchers.IO) {
        // Fails here, before anything is replaced, if the current data can't be kept.
        val before = repository.snapshot(settings.current(), BuildConfig.VERSION_NAME)
        val undoable = before.hasEntries()
        if (undoable) reportStore.write(UNDO_ID, BackupCodec.encode(before, null)) else reportStore.delete(listOf(UNDO_ID))
        data.attachments.forEach { a ->
            runCatching { reportStore.write(a.fileId, android.util.Base64.decode(a.data, android.util.Base64.NO_WRAP)) }
        }
        repository.restore(data.copy(attachments = emptyList()))
        // Entries synced after the backup was made are gone now, so Health Connect records must be looked at afresh.
        healthSyncStoreProvider().clear()
        runCatching { reportStore.sweep(data.reportFiles.map { it.fileId }.toSet() + filesKeptForUndo(), olderThanMs = 0) }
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
        settings.update { it.copy(lastHealthSyncAt = 0L, restoredAt = if (undoable) System.currentTimeMillis() else 0L) }
    }

    /** Brings back what was there before the last restore, dropping anything logged since. */
    suspend fun undoRestore(): Result<Unit> = HealthConnectSync.exclusively {
        withContext(Dispatchers.IO) {
            runCatching {
                val before = BackupCodec.parse(reportStore.read(UNDO_ID)) ?: error("the saved copy is unreadable")
                repository.restore(before)
                healthSyncStoreProvider().clear()
                before.settings?.let { old -> settings.update { old.copy(restoredAt = 0L, lastHealthSyncAt = 0L) } }
                discardUndo()
                runCatching { reportStore.sweep(before.reportFiles.map { it.fileId }.toSet(), olderThanMs = 0) }
                Unit
            }
        }
    }

    suspend fun discardUndo() {
        reportStore.delete(listOf(UNDO_ID))
        settings.update { it.copy(restoredAt = 0L) }
    }

    /** Stored files that must survive until the restore can no longer be undone. Drops the saved copy once it expires. */
    suspend fun filesKeptForUndo(): Set<String> {
        if (!reportStore.exists(UNDO_ID)) return emptySet()
        val restoredAt = settings.current().restoredAt
        if (restoredAt > 0L && System.currentTimeMillis() - restoredAt > UNDO_PERIOD_MS) {
            discardUndo()
            return emptySet()
        }
        val files = BackupCodec.parse(reportStore.read(UNDO_ID))?.reportFiles.orEmpty()
        return files.mapTo(mutableSetOf(UNDO_ID)) { it.fileId }
    }

    private fun BackupData.hasEntries(): Boolean = listOf(
        fasts, meals, weights, measurements, water, vitals, labResults, medications, medLogs, reports, reminders, cycleEntries, workouts, sleep, dailySteps, chartNotes,
    ).any { it.isNotEmpty() } || emergencyCard != null || profile != null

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
            if (!folder.canWrite()) error("VitaSync can no longer write to the backup folder — choose it again in Settings")
            val name = suggestedName("vitasync-auto")
            val file = folder.createFile(mimeType, name) ?: error("Could not create backup file")
            val bytes = encode()
            context.contentResolver.openOutputStream(file.uri, "wt")?.use { it.write(bytes) } ?: error("Could not write backup")
            folder.listFiles()
                .filter { it.name?.startsWith("vitasync-auto-") == true || it.name?.startsWith("kairo-auto-") == true || it.name?.startsWith("sano-auto-") == true }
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
                "sleep.csv" to buildString {
                    appendLine("bedtime,wake,asleep_minutes,deep_min,rem_min,light_min,awake_min,rested_1_to_5,source,note")
                    d.sleep.forEach { appendLine("${t(it.start)},${t(it.end)},${it.minutes},${n(it.deepMin)},${n(it.remMin)},${n(it.lightMin)},${n(it.awakeMin)},${n(it.quality)},${it.source ?: ""},${q(it.note)}") }
                },
                "steps.csv" to buildString {
                    appendLine("date,steps")
                    d.dailySteps.forEach { appendLine("${java.time.LocalDate.ofEpochDay(it.epochDay)},${it.steps}") }
                },
                "chart_notes.csv" to buildString {
                    appendLine("time,note")
                    d.chartNotes.forEach { appendLine("${t(it.time)},${q(it.text)}") }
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

    companion object {
        private const val UNDO_ID = "undo-restore"
        const val UNDO_PERIOD_MS = 7 * 24 * 3_600_000L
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
