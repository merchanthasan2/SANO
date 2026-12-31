package com.sano.fasting

import android.content.Context
import com.sano.fasting.backup.BackupManager
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.SanoDatabase
import com.sano.fasting.data.SanoRepository
import com.sano.fasting.data.SettingsRepository
import com.sano.fasting.notify.AlarmScheduler
import com.sano.fasting.notify.HealthSchedule
import com.sano.fasting.notify.NotificationHelper
import com.sano.fasting.security.SecureStore
import com.sano.fasting.widget.FastingWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

class AppContainer(
    context: Context,
    private val openDatabase: (Context, SecureStore) -> SanoDatabase = { c, keys -> SanoDatabase.create(c, keys) },
) {
    private val appContext = context.applicationContext
    val appContextForUi: Context get() = appContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val secureStore = SecureStore(appContext)
    val database: SanoDatabase by lazy { openDatabase(appContext, secureStore) }
    val repository: SanoRepository by lazy { SanoRepository(database) }
    val settings = SettingsRepository(appContext)
    val backups: BackupManager by lazy { BackupManager(appContext, { repository }, settings, secureStore, { reportStore }, { healthSyncStore }) }

    /** Builds a flow whose database setup (keystore + SQLCipher open) happens off the main thread. */
    fun <T> fromDb(block: SanoRepository.() -> Flow<T>): Flow<T> =
        flow { emitAll(repository.block()) }.flowOn(Dispatchers.IO)
    val controller: FastingController by lazy { FastingController(appContext, repository, settings) }
    val reportStore = com.sano.fasting.health.ReportStore(appContext, secureStore::fileKey)
    val healthSyncStore = com.sano.fasting.health.HealthSyncStore(appContext)
    val bleHeartRate by lazy { com.sano.fasting.health.BleHeartRateMonitor(appContext) }

    /** Keeps alarms, the live notification, the widget and auto-backup in step with data and settings. */
    fun start() {
        appScope.launch(Dispatchers.IO) {
            repository
            reportStore.clearViewCache()
            runCatching { reportStore.sweep(repository.allReportFiles().map { it.fileId }.toSet() + backups.filesKeptForUndo()) }
        }
        appScope.launch {
            val health = combine(
                repository.medications,
                repository.labResults,
                repository.reports,
                repository.reminders,
                repository.cycleEntries,
            ) { m, l, r, rem, cyc ->
                HealthSchedule(m, reports = r, labResults = l, reminders = rem, cycleEntries = cyc)
            }.combine(repository.medLogs) { h, logs -> h.copy(medLogs = logs) }
            combine(settings.settings, repository.activeFast, repository.lastCompletedFast, health) { s, a, l, h -> SyncState(s, a, l, h) }
                .collectLatest { controller.sync(it.settings, it.active, it.last, it.health) }
        }
        appScope.launch {
            settings.settings.map { it.autoBackup to it.backupFolderUri }.distinctUntilChanged().collectLatest {
                backups.scheduleAutoBackup(settings.current())
            }
        }
        appScope.launch(Dispatchers.IO) {
            // Sleep and steps arrived after people had chosen what to track and sync: add them once.
            settings.update { s ->
                if (s.sleepIntroduced) s else s.copy(
                    sleepIntroduced = true,
                    trackedAreas = s.trackedAreas?.let { if ("sleep" in it) it else it + "sleep" },
                    healthConnectTypes = s.healthConnectTypes + listOf("sleep", "steps").filter { it !in s.healthConnectTypes },
                )
            }
            val s = settings.current()
            if (s.healthConnectEnabled && s.healthConnectAutoSync) {
                com.sano.fasting.health.HealthConnectSync.syncNow(appContext, repository, settings, healthSyncStore, automatic = true)
            }
        }
    }
}

private data class SyncState(val settings: com.sano.fasting.data.UserSettings, val active: FastEntity?, val last: FastEntity?, val health: HealthSchedule)

class FastingController(
    private val context: Context,
    private val repository: SanoRepository,
    private val settings: SettingsRepository,
) {
    private val mutex = Mutex()

    suspend fun startFast(start: Long = System.currentTimeMillis()) {
        if (!mayFast()) {
            NotificationHelper.fastingCheck(context)
            return
        }
        mutex.withLock {
            if (repository.getActiveFast() != null) return
            val plan = settings.current().plan
            repository.startFast(start, plan.targetMinutes, plan.id)
        }
        sync()
    }

    suspend fun endFast(end: Long = System.currentTimeMillis(), mood: Int? = null, note: String? = null): FastEntity? {
        val ended = mutex.withLock {
            val active = repository.getActiveFast() ?: return null
            val updated = active.copy(endTime = maxOf(end, active.startTime + 1000), mood = mood, note = note?.takeIf { it.isNotBlank() })
            repository.saveFast(updated)
            updated
        }
        NotificationHelper.cancel(context, NotificationHelper.ID_GOAL)
        sync()
        return ended
    }

    suspend fun toggleFast() {
        if (repository.getActiveFast() != null) endFast() else startFast()
    }

    suspend fun updateActive(fast: FastEntity) {
        repository.saveFast(fast); sync()
    }

    suspend fun cancelActive() {
        repository.getActiveFast()?.let { repository.deleteFast(it) }
        sync()
    }

    suspend fun addWater(ml: Int? = null) {
        val amount = ml ?: settings.current().glassSizeMl
        val now = System.currentTimeMillis()
        val saved = repository.addWater(amount, now)
        refreshWidget()
        com.sano.fasting.health.HealthConnectSync.pushWater(context, settings, saved)
    }

    suspend fun undoWater() {
        val deleted = repository.undoWaterEntity(LocalDate.now())
        refreshWidget()
        if (deleted != null) {
            com.sano.fasting.health.HealthConnectSync.deleteWater(context, settings, deleted)
        }
    }

    private suspend fun recentMedLogs() = LocalDate.now().toEpochDay().let { repository.medLogsFor(it - 1) + repository.medLogsFor(it) }

    /** People who have already fasted with the app, or answered the safety question, can start (and always end) without being asked. */
    suspend fun mayFast(): Boolean =
        settings.current().fastingCheckedAt > 0L || repository.getActiveFast() != null || repository.getLastCompletedFast() != null

    suspend fun sync() = sync(
        settings.current(), repository.getActiveFast(), repository.getLastCompletedFast(),
        HealthSchedule(
            repository.getMeds(), recentMedLogs(), repository.getLabs(), repository.getReports(),
            repository.getReminders(), repository.getCycleEntries(),
        ),
    )

    suspend fun sync(s: com.sano.fasting.data.UserSettings, active: FastEntity?, last: FastEntity?, health: HealthSchedule) {
        runCatching { AlarmScheduler.schedule(context, s, active, last, health) }
        runCatching { NotificationHelper.updateOngoing(context, s, active) }
        refreshWidget()
    }

    suspend fun refreshWidget() {
        runCatching { FastingWidget.refresh(context) }
        runCatching { com.sano.fasting.widget.TrendWidget.refresh(context) }
    }
}
