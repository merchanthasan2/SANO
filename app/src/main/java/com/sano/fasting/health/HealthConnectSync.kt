package com.sano.fasting.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyTemperatureMeasurementLocation
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.MealType
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import java.time.Period
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.BloodGlucose
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Percentage
import androidx.health.connect.client.units.Pressure
import androidx.health.connect.client.units.Temperature
import androidx.health.connect.client.units.Volume
import com.sano.fasting.data.MealEntity
import com.sano.fasting.data.MeasurementEntity
import com.sano.fasting.data.SanoRepository
import com.sano.fasting.data.SettingsRepository
import com.sano.fasting.data.SyncSources
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.data.DailyStepsEntity
import com.sano.fasting.data.SleepEntity
import com.sano.fasting.data.WaterEntity
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.domain.GlucoseContext
import com.sano.fasting.domain.HeartRateContext
import com.sano.fasting.domain.VitalType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.reflect.KClass

enum class HealthConnectStatus { AVAILABLE, UPDATE_REQUIRED, UNAVAILABLE }

/**
 * Bidirectional, on-device integration with Android Health Connect (bridging Google Health / Google Fit
 * and Samsung Health without requiring internet access).
 */
object HealthConnectSync {
    const val HEALTH_CONNECT_PACKAGE = "com.google.android.apps.healthdata"
    const val SAMSUNG_HEALTH_PACKAGE = "com.sec.android.app.shealth"

    fun sdkStatus(context: Context): HealthConnectStatus = runCatching {
        when (HealthConnectClient.getSdkStatus(context, HEALTH_CONNECT_PACKAGE)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectStatus.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectStatus.UPDATE_REQUIRED
            else -> HealthConnectStatus.UNAVAILABLE
        }
    }.getOrDefault(HealthConnectStatus.UNAVAILABLE)

    fun isSamsungHealthInstalled(context: Context): Boolean = runCatching {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(SAMSUNG_HEALTH_PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun openHealthConnectSettings(context: Context): Boolean = runCatching {
        val intent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openHealthConnectPlayStore(context: Context): Boolean = runCatching {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$HEALTH_CONNECT_PACKAGE&url=healthconnect%3A%2F%2Fonboarding"),
        ).apply {
            setPackage("com.android.vending")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.recoverCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$HEALTH_CONNECT_PACKAGE"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    }.getOrDefault(false)

    fun openSamsungHealth(context: Context): Boolean = runCatching {
        val launch = context.packageManager.getLaunchIntentForPackage(SAMSUNG_HEALTH_PACKAGE) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        true
    }.getOrDefault(false)

    fun permissionsFor(
        categories: Set<HealthSyncCategory>,
        importEnabled: Boolean,
        exportEnabled: Boolean,
        includeHistory: Boolean = false,
    ): Set<String> = buildSet {
        fun addPair(kClass: KClass<out Record>) {
            if (importEnabled) add(HealthPermission.getReadPermission(kClass))
            if (exportEnabled) add(HealthPermission.getWritePermission(kClass))
        }
        if (HealthSyncCategory.WEIGHT in categories) {
            addPair(WeightRecord::class)
            addPair(BodyFatRecord::class)
            addPair(HeightRecord::class)
        }
        if (HealthSyncCategory.WATER in categories) addPair(HydrationRecord::class)
        if (HealthSyncCategory.MEALS in categories) addPair(NutritionRecord::class)
        if (HealthSyncCategory.BLOOD_PRESSURE in categories) addPair(BloodPressureRecord::class)
        if (HealthSyncCategory.GLUCOSE in categories) addPair(BloodGlucoseRecord::class)
        if (HealthSyncCategory.HEART_RATE in categories) {
            addPair(RestingHeartRateRecord::class)
            if (importEnabled) add(HealthPermission.getReadPermission(HeartRateRecord::class))
        }
        if (HealthSyncCategory.VITALS in categories) {
            addPair(OxygenSaturationRecord::class)
            addPair(BodyTemperatureRecord::class)
        }
        if (importEnabled && HealthSyncCategory.SLEEP in categories) add(HealthPermission.getReadPermission(SleepSessionRecord::class))
        if (importEnabled && HealthSyncCategory.STEPS in categories) add(STEPS_PERMISSION)
        if (importEnabled && includeHistory) {
            add(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
        }
    }

    suspend fun grantedPermissions(context: Context): Set<String> = withContext(Dispatchers.IO) {
        if (sdkStatus(context) != HealthConnectStatus.AVAILABLE) return@withContext emptySet()
        runCatching { HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions() }
            .getOrDefault(emptySet())
    }

    suspend fun isHistorySupported(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (sdkStatus(context) != HealthConnectStatus.AVAILABLE) return@withContext false
        runCatching {
            HealthConnectClient.getOrCreate(context).features.getFeatureStatus(
                HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY
            ) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        }.getOrDefault(false)
    }

    /** Minimum gap between automatic syncs. */
    const val AUTO_SYNC_INTERVAL_MS = 60_000L

    /** Imports read what is stored, then add what is missing, so two at once would both add the same entries. */
    private val importMutex = Mutex()

    /** Runs [block] while no sync or file import is in progress. */
    suspend fun <T> exclusively(block: suspend () -> T): T = importMutex.withLock { block() }

    /** [automatic] syncs do nothing when another sync has just finished, for example one started at the same moment. */
    suspend fun syncNow(
        context: Context,
        repo: SanoRepository,
        settings: SettingsRepository,
        syncStore: HealthSyncStore,
        automatic: Boolean = false,
    ): Result<HealthSyncReport> = exclusively {
        val sinceLast = System.currentTimeMillis() - settings.current().lastHealthSyncAt
        if (automatic && sinceLast in 0 until AUTO_SYNC_INTERVAL_MS) Result.success(HealthSyncReport())
        else runSync(context, repo, settings, syncStore)
    }

    private suspend fun runSync(
        context: Context,
        repo: SanoRepository,
        settings: SettingsRepository,
        syncStore: HealthSyncStore,
    ): Result<HealthSyncReport> = withContext(Dispatchers.IO) {
        runCatching {
            check(sdkStatus(context) == HealthConnectStatus.AVAILABLE) { "Health Connect is not available on this device" }
            val client = HealthConnectClient.getOrCreate(context)
            val s = settings.current()
            val categories = HealthSyncCategory.fromKeys(s.healthConnectTypes)
            val granted = client.permissionController.getGrantedPermissions()
            val canHistory = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in granted

            val now = Instant.now()
            val readStart = if (canHistory) now.minus(Duration.ofDays(365L * 5)) else now.minus(Duration.ofDays(29))
            val range = TimeRangeFilter.between(readStart, now)
            val myPkg = context.packageName

            var weightsImported = 0
            var bodyFatImported = 0
            var waterImported = 0
            var mealsImported = 0
            var vitalsImported = 0
            var sleepImported = 0
            var skippedDuplicates = 0
            var updatedHeightCm: Double? = null
            var exportedCount = 0
            var exportRejected = 0

            if (s.healthConnectImport) {
                val importedIds = syncStore.importedIds()
                val newImportedIds = mutableSetOf<String>()

                val existingWeights = repo.getWeights().toMutableList()
                val existingMeasurements = repo.getMeasurements().toMutableList()
                val existingWater = repo.getWater().toMutableList()
                val existingMeals = repo.getMeals().toMutableList()
                val existingVitals = repo.getVitals().toMutableList()

                val newWeights = mutableListOf<WeightEntity>()
                val newMeasurements = mutableListOf<MeasurementEntity>()
                val newWater = mutableListOf<WaterEntity>()
                val newMeals = mutableListOf<MealEntity>()
                val newVitals = mutableListOf<VitalEntity>()

                // Entries from before sources were recorded; anything saved since has modifiedAt set or a source.
                val sources = SyncSources()
                val oldWeights = UnlabelledEntries(existingWeights.filter { it.syncSource == null && it.modifiedAt == 0L }) { it.time }
                val oldBodyFat = UnlabelledEntries(existingMeasurements.filter { it.syncSource == null && it.modifiedAt == 0L }) { it.time }
                val oldWater = UnlabelledEntries(existingWater.filter { it.syncSource == null && it.modifiedAt == 0L }) { it.time }
                val oldMeals = UnlabelledEntries(existingMeals.filter { it.syncSource == null && it.modifiedAt == 0L }) { it.time }
                val oldVitals = UnlabelledEntries(existingVitals.filter { it.syncSource == null && it.modifiedAt == 0L }) { it.time }

                var obsoleteVitalIds = emptyList<Long>()
                var heartRateDays = emptyMap<LocalDate, String>()

                fun isExternal(meta: Metadata): Boolean = meta.dataOrigin.packageName != myPkg

                fun isNewExternal(meta: Metadata): Boolean = isExternal(meta) && meta.id !in importedIds

                fun labelVital(meta: Metadata, type: VitalType, time: Long, value: Double, value2: Double? = null) {
                    if (!isExternal(meta)) return
                    oldVitals.claim(time) { HealthDedupe.hasVital(listOf(it), type, time, value, value2) }
                        ?.let { sources.vitals[it.id] = meta.dataOrigin.packageName }
                }

                fun syncedNote(meta: Metadata): String? =
                    WearableRegistry.resolvePackageLabel(meta.dataOrigin.packageName)?.let { "Synced · $it" }

                if (HealthSyncCategory.WEIGHT in categories) {
                    if (HealthPermission.getReadPermission(WeightRecord::class) in granted) {
                        readAll(client, WeightRecord::class, range).forEach { r ->
                            val time = r.time.toEpochMilli()
                            val kg = r.weight.inKilograms
                            if (isExternal(r.metadata)) oldWeights.claim(time) { abs(it.kg - kg) < 0.05 }
                                ?.let { sources.weights[it.id] = r.metadata.dataOrigin.packageName }
                            if (!isNewExternal(r.metadata)) return@forEach
                            if (kg in 20.0..350.0) {
                                if (HealthDedupe.hasWeight(existingWeights, time, kg)) skippedDuplicates++
                                else {
                                    val entity = WeightEntity(time = time, kg = kg, syncSource = r.metadata.dataOrigin.packageName)
                                    newWeights += entity
                                    existingWeights += entity
                                    weightsImported++
                                }
                            }
                            newImportedIds += r.metadata.id
                        }
                    }
                    if (HealthPermission.getReadPermission(BodyFatRecord::class) in granted) {
                        readAll(client, BodyFatRecord::class, range).forEach { r ->
                            val time = r.time.toEpochMilli()
                            val pct = r.percentage.value
                            if (isExternal(r.metadata)) oldBodyFat.claim(time) { it.bodyFatPct != null && abs(it.bodyFatPct - pct) < 0.1 }
                                ?.let { sources.measurements[it.id] = r.metadata.dataOrigin.packageName }
                            if (!isNewExternal(r.metadata)) return@forEach
                            if (pct in 2.0..75.0) {
                                if (HealthDedupe.hasBodyFat(existingMeasurements, time, pct)) skippedDuplicates++
                                else {
                                    val entity = MeasurementEntity(time = time, bodyFatPct = pct, syncSource = r.metadata.dataOrigin.packageName)
                                    newMeasurements += entity
                                    existingMeasurements += entity
                                    bodyFatImported++
                                }
                            }
                            newImportedIds += r.metadata.id
                        }
                    }
                    if (s.heightCm == null && HealthPermission.getReadPermission(HeightRecord::class) in granted) {
                        val latestHeight = readAll(client, HeightRecord::class, range)
                            .filter { isNewExternal(it.metadata) }
                            .maxByOrNull { it.time }
                        val cm = latestHeight?.height?.inMeters?.times(100.0)?.takeIf { it in 80.0..250.0 }
                        if (cm != null) updatedHeightCm = cm
                    }
                }

                if (HealthSyncCategory.WATER in categories && HealthPermission.getReadPermission(HydrationRecord::class) in granted) {
                    readAll(client, HydrationRecord::class, range).forEach { r ->
                        val time = r.endTime.toEpochMilli()
                        val ml = r.volume.inMilliliters.roundToInt()
                        if (isExternal(r.metadata)) oldWater.claim(time) { it.ml == ml }
                            ?.let { sources.water[it.id] = r.metadata.dataOrigin.packageName }
                        if (!isNewExternal(r.metadata)) return@forEach
                        if (ml in 10..5000) {
                            if (HealthDedupe.hasWater(existingWater, time, ml)) skippedDuplicates++
                            else {
                                val entity = WaterEntity(time = time, ml = ml, syncSource = r.metadata.dataOrigin.packageName)
                                newWater += entity
                                existingWater += entity
                                waterImported++
                            }
                        }
                        newImportedIds += r.metadata.id
                    }
                }

                if (HealthSyncCategory.MEALS in categories && HealthPermission.getReadPermission(NutritionRecord::class) in granted) {
                    readAll(client, NutritionRecord::class, range).forEach { r ->
                        val time = r.endTime.toEpochMilli()
                        val type = fromHcMealType(r.mealType)
                        val desc = r.name?.trim()?.takeIf { it.isNotEmpty() } ?: defaultMealName(type)
                        val kcal = r.energy?.inKilocalories?.roundToInt()?.takeIf { it in 1..10_000 }
                        if (isExternal(r.metadata)) oldMeals.claim(time) { HealthDedupe.hasMeal(listOf(it), time, type, desc, kcal) }
                            ?.let { sources.meals[it.id] = r.metadata.dataOrigin.packageName }
                        if (!isNewExternal(r.metadata)) return@forEach
                        if (HealthDedupe.hasMeal(existingMeals, time, type, desc, kcal)) skippedDuplicates++
                        else {
                            val entity = MealEntity(time = time, type = type, description = desc, calories = kcal, syncSource = r.metadata.dataOrigin.packageName)
                            newMeals += entity
                            existingMeals += entity
                            mealsImported++
                        }
                        newImportedIds += r.metadata.id
                    }
                }

                if (HealthSyncCategory.BLOOD_PRESSURE in categories && HealthPermission.getReadPermission(BloodPressureRecord::class) in granted) {
                    readAll(client, BloodPressureRecord::class, range).forEach { r ->
                        val time = r.time.toEpochMilli()
                        val sys = r.systolic.inMillimetersOfMercury
                        val dia = r.diastolic.inMillimetersOfMercury
                        labelVital(r.metadata, VitalType.BLOOD_PRESSURE, time, sys, dia)
                        if (!isNewExternal(r.metadata)) return@forEach
                        if (sys in 50.0..260.0 && dia in 30.0..180.0) {
                            if (HealthDedupe.hasVital(existingVitals, VitalType.BLOOD_PRESSURE, time, sys, dia)) skippedDuplicates++
                            else {
                                val entity = VitalEntity(
                                    time = time,
                                    type = VitalType.BLOOD_PRESSURE.key,
                                    value = sys,
                                    value2 = dia,
                                    note = syncedNote(r.metadata),
                                    syncSource = r.metadata.dataOrigin.packageName,
                                )
                                newVitals += entity
                                existingVitals += entity
                                vitalsImported++
                            }
                        }
                        newImportedIds += r.metadata.id
                    }
                }

                if (HealthSyncCategory.GLUCOSE in categories && HealthPermission.getReadPermission(BloodGlucoseRecord::class) in granted) {
                    readAll(client, BloodGlucoseRecord::class, range).forEach { r ->
                        val time = r.time.toEpochMilli()
                        val mgDl = r.level.inMilligramsPerDeciliter
                        labelVital(r.metadata, VitalType.GLUCOSE, time, mgDl)
                        if (!isNewExternal(r.metadata)) return@forEach
                        if (mgDl in 20.0..800.0) {
                            if (HealthDedupe.hasVital(existingVitals, VitalType.GLUCOSE, time, mgDl, null)) skippedDuplicates++
                            else {
                                val ctx = fromHcGlucoseRelation(r.relationToMeal).key
                                val entity = VitalEntity(
                                    time = time,
                                    type = VitalType.GLUCOSE.key,
                                    value = mgDl,
                                    context = ctx,
                                    note = syncedNote(r.metadata),
                                    syncSource = r.metadata.dataOrigin.packageName,
                                )
                                newVitals += entity
                                existingVitals += entity
                                vitalsImported++
                            }
                        }
                        newImportedIds += r.metadata.id
                    }
                }

                if (HealthSyncCategory.HEART_RATE in categories) {
                    val zone = ZoneId.systemDefault()
                    val restingTimes = mutableSetOf<Long>()
                    if (HealthPermission.getReadPermission(RestingHeartRateRecord::class) in granted) {
                        readAll(client, RestingHeartRateRecord::class, range).forEach { r ->
                            // Kairo's own records must not count as a wearable's resting reading for the day.
                            if (!isExternal(r.metadata)) return@forEach
                            val time = r.time.toEpochMilli()
                            val bpm = r.beatsPerMinute.toDouble()
                            if (bpm in 25.0..220.0) restingTimes += time
                            labelVital(r.metadata, VitalType.HEART_RATE, time, bpm)
                            if (!isNewExternal(r.metadata)) return@forEach
                            if (bpm in 25.0..220.0) {
                                if (HealthDedupe.hasVital(existingVitals, VitalType.HEART_RATE, time, bpm, null)) skippedDuplicates++
                                else {
                                    val entity = VitalEntity(
                                        time = time,
                                        type = VitalType.HEART_RATE.key,
                                        value = bpm,
                                        context = HeartRateContext.RESTING.key,
                                        note = syncedNote(r.metadata),
                                        syncSource = r.metadata.dataOrigin.packageName,
                                    )
                                    newVitals += entity
                                    existingVitals += entity
                                    vitalsImported++
                                }
                            }
                            newImportedIds += r.metadata.id
                        }
                    }
                    if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
                        // Always look at the whole day: the first samples seen in a sync are rarely its lowest.
                        val samples = mutableListOf<HeartRateSyncAggregator.HrSample>()
                        readAll(client, HeartRateRecord::class, range).forEach { r ->
                            if (!isExternal(r.metadata)) return@forEach
                            val pkg = r.metadata.dataOrigin.packageName
                            r.samples.forEach { s ->
                                samples += HeartRateSyncAggregator.HrSample(
                                    timeMillis = s.time.toEpochMilli(),
                                    bpm = s.beatsPerMinute.toDouble(),
                                    originPackage = pkg,
                                )
                            }
                        }
                        fun dayOf(time: Long): LocalDate = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
                        val restingDays = restingTimes.mapTo(mutableSetOf(), ::dayOf)
                        // Includes minimums the person has corrected by hand.
                        existingVitals
                            .filter { it.type == VitalType.HEART_RATE.key && it.syncSource != null && it.context == HeartRateContext.RESTING.key }
                            .mapTo(restingDays) { dayOf(it.time) }

                        // The first day of the range is cut off part-way, so its minimum can't be trusted.
                        val firstWholeDay = dayOf(readStart.toEpochMilli()).plusDays(1)
                        val known = syncStore.heartRateDays()
                        heartRateDays = HeartRateReconciler.fingerprints(samples, restingDays, zone)
                            .filter { (day, print) -> day >= firstWholeDay && known[day] != print }
                        val plan = HeartRateReconciler.plan(
                            existing = existingVitals,
                            samples = samples,
                            changedDays = heartRateDays.keys,
                            restingDays = restingDays,
                            restingTimes = restingTimes,
                            zone = zone,
                            nowMillis = now.toEpochMilli(),
                        )
                        newVitals += plan.insert
                        existingVitals += plan.insert
                        obsoleteVitalIds = plan.obsoleteIds
                        vitalsImported += (plan.insert.size - plan.obsoleteIds.size).coerceAtLeast(0)
                    }
                }

                if (HealthSyncCategory.VITALS in categories) {
                    if (HealthPermission.getReadPermission(OxygenSaturationRecord::class) in granted) {
                        readAll(client, OxygenSaturationRecord::class, range).forEach { r ->
                            val time = r.time.toEpochMilli()
                            val pct = r.percentage.value
                            labelVital(r.metadata, VitalType.SPO2, time, pct)
                            if (!isNewExternal(r.metadata)) return@forEach
                            if (pct in 50.0..100.0) {
                                if (HealthDedupe.hasVital(existingVitals, VitalType.SPO2, time, pct, null)) skippedDuplicates++
                                else {
                                    val entity = VitalEntity(
                                        time = time,
                                        type = VitalType.SPO2.key,
                                        value = pct,
                                        note = syncedNote(r.metadata),
                                        syncSource = r.metadata.dataOrigin.packageName,
                                    )
                                    newVitals += entity
                                    existingVitals += entity
                                    vitalsImported++
                                }
                            }
                            newImportedIds += r.metadata.id
                        }
                    }
                    if (HealthPermission.getReadPermission(BodyTemperatureRecord::class) in granted) {
                        readAll(client, BodyTemperatureRecord::class, range).forEach { r ->
                            val time = r.time.toEpochMilli()
                            val c = r.temperature.inCelsius
                            labelVital(r.metadata, VitalType.TEMPERATURE, time, c)
                            if (!isNewExternal(r.metadata)) return@forEach
                            if (c in 30.0..45.0) {
                                if (HealthDedupe.hasVital(existingVitals, VitalType.TEMPERATURE, time, c, null)) skippedDuplicates++
                                else {
                                    val entity = VitalEntity(
                                        time = time,
                                        type = VitalType.TEMPERATURE.key,
                                        value = c,
                                        note = syncedNote(r.metadata),
                                        syncSource = r.metadata.dataOrigin.packageName,
                                    )
                                    newVitals += entity
                                    existingVitals += entity
                                    vitalsImported++
                                }
                            }
                            newImportedIds += r.metadata.id
                        }
                    }
                }

                if (HealthSyncCategory.SLEEP in categories && HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
                    sleepImported = repo.importSleep(readAll(client, SleepSessionRecord::class, range).filter { isExternal(it.metadata) }.map { toSleep(it) })
                }
                if (HealthSyncCategory.STEPS in categories && STEPS_PERMISSION in granted) {
                    val today = LocalDate.now()
                    stepsFor(client, today.minusDays(if (canHistory) 364 else 28), today).takeIf { it.isNotEmpty() }?.let { days ->
                        repo.saveDailySteps(days.filter { it.second > 0 }.map { DailyStepsEntity(it.first.toEpochDay(), it.second) })
                    }
                }
                repo.importHealthBatch(newWeights, newMeasurements, newWater, newMeals, newVitals, obsoleteVitalIds, sources)
                syncStore.markImported(newImportedIds)
                syncStore.saveHeartRateDays(heartRateDays)
                if (updatedHeightCm != null) {
                    settings.update { cur -> if (cur.heightCm == null) cur.copy(heightCm = updatedHeightCm) else cur }
                }
            }

            if (s.healthConnectExport) {
                val records = mutableListOf<Record>()
                val ownVitals = repo.getVitals().filter { HealthExportRules.isOwnEntry(it.id, it.syncSource) }
                fun addVitals(type: VitalType) = ownVitals.filter { it.type == type.key }.forEach { v ->
                    val record = toHcVital(v)
                    if (record != null) records += record
                    else if (type == VitalType.BLOOD_PRESSURE && v.value2 != null) exportRejected++
                }

                if (HealthSyncCategory.WEIGHT in categories) {
                    if (HealthPermission.getWritePermission(WeightRecord::class) in granted) {
                        repo.getWeights().filter { HealthExportRules.isOwnEntry(it.id, it.syncSource) }.forEach { records += toHcWeight(it) }
                    }
                    if (HealthPermission.getWritePermission(BodyFatRecord::class) in granted) {
                        repo.getMeasurements().filter { HealthExportRules.isOwnEntry(it.id, it.syncSource) && it.bodyFatPct != null }.forEach { m ->
                            toHcBodyFat(m)?.let { records += it }
                        }
                    }
                    if (s.heightCm != null && HealthPermission.getWritePermission(HeightRecord::class) in granted) {
                        val cm = s.heightCm
                        if (cm in 80.0..250.0) {
                            val t = Instant.now()
                            records += HeightRecord(
                                time = t,
                                zoneOffset = zoneOffset(t),
                                height = Length.meters(cm / 100.0),
                                metadata = Metadata.manualEntry(clientRecordId = "sano-height-profile", clientRecordVersion = t.toEpochMilli()),
                            )
                        }
                    }
                }
                if (HealthSyncCategory.WATER in categories && HealthPermission.getWritePermission(HydrationRecord::class) in granted) {
                    repo.getWater().filter { HealthExportRules.isOwnEntry(it.id, it.syncSource) }.forEach { records += toHcHydration(it) }
                }
                if (HealthSyncCategory.MEALS in categories && HealthPermission.getWritePermission(NutritionRecord::class) in granted) {
                    repo.getMeals().filter { HealthExportRules.isOwnEntry(it.id, it.syncSource) }.forEach { records += toHcNutrition(it) }
                }
                if (HealthSyncCategory.BLOOD_PRESSURE in categories && HealthPermission.getWritePermission(BloodPressureRecord::class) in granted) {
                    addVitals(VitalType.BLOOD_PRESSURE)
                }
                if (HealthSyncCategory.GLUCOSE in categories && HealthPermission.getWritePermission(BloodGlucoseRecord::class) in granted) {
                    addVitals(VitalType.GLUCOSE)
                }
                if (HealthSyncCategory.HEART_RATE in categories && HealthPermission.getWritePermission(RestingHeartRateRecord::class) in granted) {
                    addVitals(VitalType.HEART_RATE)
                }
                if (HealthSyncCategory.VITALS in categories) {
                    if (HealthPermission.getWritePermission(OxygenSaturationRecord::class) in granted) addVitals(VitalType.SPO2)
                    if (HealthPermission.getWritePermission(BodyTemperatureRecord::class) in granted) addVitals(VitalType.TEMPERATURE)
                }
                records.chunked(200).forEach { batch ->
                    client.insertRecords(batch)
                    exportedCount += batch.size
                }
            }

            settings.update { it.copy(lastHealthSyncAt = System.currentTimeMillis()) }
            HealthSyncReport(
                weightsImported = weightsImported,
                bodyFatImported = bodyFatImported,
                waterImported = waterImported,
                mealsImported = mealsImported,
                vitalsImported = vitalsImported,
                sleepImported = sleepImported,
                exportedCount = exportedCount,
                skippedDuplicates = skippedDuplicates,
                updatedHeightCm = updatedHeightCm,
                exportRejected = exportRejected,
            )
        }
    }

    suspend fun pushWeight(context: Context, settings: SettingsRepository, w: WeightEntity) =
        pushSingle(context, settings, HealthSyncCategory.WEIGHT, WeightRecord::class, w.id, w.syncSource) { toHcWeight(w) }

    suspend fun pushMeasurement(context: Context, settings: SettingsRepository, m: MeasurementEntity) =
        pushSingle(context, settings, HealthSyncCategory.WEIGHT, BodyFatRecord::class, m.id, m.syncSource) { toHcBodyFat(m) }

    suspend fun pushWater(context: Context, settings: SettingsRepository, w: WaterEntity) =
        pushSingle(context, settings, HealthSyncCategory.WATER, HydrationRecord::class, w.id, w.syncSource) { toHcHydration(w) }

    suspend fun pushMeal(context: Context, settings: SettingsRepository, m: MealEntity) =
        pushSingle(context, settings, HealthSyncCategory.MEALS, NutritionRecord::class, m.id, m.syncSource) { toHcNutrition(m) }

    suspend fun pushVital(context: Context, settings: SettingsRepository, v: VitalEntity) {
        if (!HealthExportRules.acceptsVital(v)) {
            // An edit may have made the reading unacceptable; don't leave its previous value behind.
            if (HealthExportRules.isOwnEntry(v.id, v.syncSource)) deleteVital(context, settings, v)
            return
        }
        val (cat, kClass) = when (VitalType.of(v.type)) {
            VitalType.BLOOD_PRESSURE -> HealthSyncCategory.BLOOD_PRESSURE to BloodPressureRecord::class
            VitalType.GLUCOSE -> HealthSyncCategory.GLUCOSE to BloodGlucoseRecord::class
            VitalType.HEART_RATE -> HealthSyncCategory.HEART_RATE to RestingHeartRateRecord::class
            VitalType.SPO2 -> HealthSyncCategory.VITALS to OxygenSaturationRecord::class
            VitalType.TEMPERATURE -> HealthSyncCategory.VITALS to BodyTemperatureRecord::class
            else -> return
        }
        pushSingle(context, settings, cat, kClass, v.id, v.syncSource) { toHcVital(v) }
    }

    suspend fun deleteWeight(context: Context, settings: SettingsRepository, w: WeightEntity) =
        deleteByClientId(context, settings, WeightRecord::class, RecordKind.WEIGHT.clientRecordId(w.id, w.recordKey))

    suspend fun deleteMeasurement(context: Context, settings: SettingsRepository, m: MeasurementEntity) =
        deleteByClientId(context, settings, BodyFatRecord::class, RecordKind.BODY_FAT.clientRecordId(m.id, m.recordKey))

    suspend fun deleteWater(context: Context, settings: SettingsRepository, w: WaterEntity) =
        deleteByClientId(context, settings, HydrationRecord::class, RecordKind.WATER.clientRecordId(w.id, w.recordKey))

    suspend fun deleteMeal(context: Context, settings: SettingsRepository, m: MealEntity) =
        deleteByClientId(context, settings, NutritionRecord::class, RecordKind.MEAL.clientRecordId(m.id, m.recordKey))

    suspend fun deleteVital(context: Context, settings: SettingsRepository, v: VitalEntity) {
        val kind = RecordKind.of(VitalType.of(v.type)) ?: return
        deleteByClientId(context, settings, recordClass(kind), kind.clientRecordId(v.id, v.recordKey))
    }

    private fun recordClass(kind: RecordKind): KClass<out Record> = when (kind) {
        RecordKind.WEIGHT -> WeightRecord::class
        RecordKind.BODY_FAT -> BodyFatRecord::class
        RecordKind.WATER -> HydrationRecord::class
        RecordKind.MEAL -> NutritionRecord::class
        RecordKind.BLOOD_PRESSURE -> BloodPressureRecord::class
        RecordKind.GLUCOSE -> BloodGlucoseRecord::class
        RecordKind.HEART_RATE -> RestingHeartRateRecord::class
        RecordKind.SPO2 -> OxygenSaturationRecord::class
        RecordKind.TEMPERATURE -> BodyTemperatureRecord::class
    }

    // ---- Steps (read when shown, never stored) ---------------------------------------------------------------------------

    val STEPS_PERMISSION: String = HealthPermission.getReadPermission(StepsRecord::class)

    /** Steps for each of the last [days] days, today last, or null without permission. Counts from several apps are merged by Health Connect. */
    suspend fun dailySteps(context: Context, days: Int = 7, today: LocalDate = LocalDate.now()): List<Pair<LocalDate, Long>>? = withContext(Dispatchers.IO) {
        if (sdkStatus(context) != HealthConnectStatus.AVAILABLE) return@withContext null
        runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            if (STEPS_PERMISSION !in client.permissionController.getGrantedPermissions()) return@runCatching null
            stepsFor(client, today.minusDays(days - 1L), today)
        }.getOrNull()
    }

    /** Daily step totals from [first] to [last], one entry for every day. */
    private suspend fun stepsFor(client: HealthConnectClient, first: LocalDate, last: LocalDate): List<Pair<LocalDate, Long>> {
        val counts = client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                setOf(StepsRecord.COUNT_TOTAL),
                TimeRangeFilter.between(first.atStartOfDay(), last.plusDays(1).atStartOfDay()),
                Period.ofDays(1),
            ),
        ).associate { it.startTime.toLocalDate() to (it.result[StepsRecord.COUNT_TOTAL] ?: 0L) }
        return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.map { it to (counts[it] ?: 0L) }.toList()
    }

    /** A Health Connect sleep session as a night, with minutes in each stage when the watch recorded them. */
    private fun toSleep(r: SleepSessionRecord): SleepEntity {
        fun minutesOf(vararg types: Int) = r.stages.filter { it.stage in types }
            .sumOf { Duration.between(it.startTime, it.endTime).toMinutes() }.toInt()
        val staged = r.stages.any { it.stage == SleepSessionRecord.STAGE_TYPE_DEEP || it.stage == SleepSessionRecord.STAGE_TYPE_REM }
        return SleepEntity(
            start = r.startTime.toEpochMilli(),
            end = r.endTime.toEpochMilli(),
            deepMin = if (staged) minutesOf(SleepSessionRecord.STAGE_TYPE_DEEP) else null,
            remMin = if (staged) minutesOf(SleepSessionRecord.STAGE_TYPE_REM) else null,
            lightMin = if (staged) minutesOf(SleepSessionRecord.STAGE_TYPE_LIGHT, SleepSessionRecord.STAGE_TYPE_SLEEPING) else null,
            awakeMin = minutesOf(SleepSessionRecord.STAGE_TYPE_AWAKE, SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED, SleepSessionRecord.STAGE_TYPE_OUT_OF_BED).takeIf { r.stages.isNotEmpty() },
            source = r.metadata.dataOrigin.packageName,
            recordKey = r.metadata.id,
        )
    }

    // ---- Cleaning up what older versions duplicated -------------------------------------------------------------------

    /** Looks for duplicates without changing anything. Kinds of data Kairo may not both read and write are left out. */
    suspend fun findDuplicates(context: Context, repo: SanoRepository): Result<CleanupPlan> = exclusively {
        withContext(Dispatchers.IO) {
            runCatching {
                val own = mutableListOf<CleanupItem>()
                val external = mutableListOf<CleanupItem>()
                val samples = HashMap<Long, Double>()
                if (sdkStatus(context) == HealthConnectStatus.AVAILABLE) {
                    val client = HealthConnectClient.getOrCreate(context)
                    val granted = client.permissionController.getGrantedPermissions()
                    val range = TimeRangeFilter.before(Instant.now().plus(Duration.ofDays(1)))
                    RecordKind.entries.forEach { kind ->
                        val type = recordClass(kind)
                        if (HealthPermission.getReadPermission(type) !in granted || HealthPermission.getWritePermission(type) !in granted) return@forEach
                        readAll(client, type, range).forEach { r ->
                            val item = cleanupItem(kind, r) ?: return@forEach
                            if (r.metadata.dataOrigin.packageName == context.packageName) own += item else external += item
                        }
                    }
                    if (own.any { it.kind == RecordKind.HEART_RATE } && HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
                        val times = own.filter { it.kind == RecordKind.HEART_RATE }.mapTo(HashSet()) { it.time }
                        readAll(client, HeartRateRecord::class, range).forEach { r ->
                            if (r.metadata.dataOrigin.packageName != context.packageName) r.samples.forEach { s ->
                                val t = s.time.toEpochMilli()
                                if (t in times) samples[t] = s.beatsPerMinute.toDouble()
                            }
                        }
                    }
                }
                val entries = KairoEntries(repo.getWeights(), repo.getMeasurements(), repo.getWater(), repo.getMeals(), repo.getVitals())
                CleanupPlanner.plan(entries, own, external, samples)
            }
        }
    }

    /** Permanently deletes [records] from Health Connect and [entries] from Kairo. Returns how many were deleted. */
    suspend fun deleteDuplicates(
        context: Context,
        repo: SanoRepository,
        records: List<CleanupItem>,
        entries: List<CleanupItem>,
    ): Result<Int> = exclusively {
        withContext(Dispatchers.IO) {
            runCatching {
                if (records.isNotEmpty()) {
                    val client = HealthConnectClient.getOrCreate(context)
                    records.groupBy { it.kind }.forEach { (kind, items) ->
                        items.mapNotNull { it.recordId }.chunked(200).forEach { client.deleteRecords(recordClass(kind), it, emptyList()) }
                    }
                }
                repo.deleteEntries(entries)
                records.size + entries.size
            }
        }
    }

    private fun cleanupItem(kind: RecordKind, r: Record): CleanupItem? {
        fun item(time: Instant, value: Double, value2: Double? = null, text: String? = null) = CleanupItem(
            kind, time.toEpochMilli(), value, value2, text, recordId = r.metadata.id, clientRecordId = r.metadata.clientRecordId,
        )
        return when (r) {
            is WeightRecord -> item(r.time, r.weight.inKilograms)
            is BodyFatRecord -> item(r.time, r.percentage.value)
            is HydrationRecord -> item(r.endTime, r.volume.inMilliliters)
            is NutritionRecord -> item(r.endTime, r.energy?.inKilocalories ?: 0.0, text = r.name?.trim()?.ifEmpty { null } ?: defaultMealName(fromHcMealType(r.mealType)))
            is BloodPressureRecord -> item(r.time, r.systolic.inMillimetersOfMercury, r.diastolic.inMillimetersOfMercury)
            is BloodGlucoseRecord -> item(r.time, r.level.inMilligramsPerDeciliter)
            is RestingHeartRateRecord -> item(r.time, r.beatsPerMinute.toDouble())
            is OxygenSaturationRecord -> item(r.time, r.percentage.value)
            is BodyTemperatureRecord -> item(r.time, r.temperature.inCelsius)
            else -> null
        }
    }

    private suspend fun pushSingle(
        context: Context,
        settings: SettingsRepository,
        category: HealthSyncCategory,
        kClass: KClass<out Record>,
        id: Long,
        syncSource: String?,
        build: () -> Record?,
    ) = withContext(Dispatchers.IO) {
        runCatching {
            if (!HealthExportRules.isOwnEntry(id, syncSource)) return@runCatching
            val s = settings.current()
            if (!s.healthConnectEnabled || !s.healthConnectAutoSync || !s.healthConnectExport) return@runCatching
            if (category !in HealthSyncCategory.fromKeys(s.healthConnectTypes)) return@runCatching
            if (sdkStatus(context) != HealthConnectStatus.AVAILABLE) return@runCatching
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            if (HealthPermission.getWritePermission(kClass) !in granted) return@runCatching
            val record = build() ?: return@runCatching
            client.insertRecords(listOf(record))
        }
        Unit
    }

    private suspend fun <T : Record> deleteByClientId(
        context: Context,
        settings: SettingsRepository,
        kClass: KClass<T>,
        clientRecordId: String,
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val s = settings.current()
            if (!s.healthConnectEnabled || !s.healthConnectExport) return@runCatching
            if (sdkStatus(context) != HealthConnectStatus.AVAILABLE) return@runCatching
            val client = HealthConnectClient.getOrCreate(context)
            if (HealthPermission.getWritePermission(kClass) !in client.permissionController.getGrantedPermissions()) return@runCatching
            client.deleteRecords(kClass, emptyList(), listOf(clientRecordId))
        }
        Unit
    }

    private suspend fun <T : Record> readAll(
        client: HealthConnectClient,
        type: KClass<T>,
        range: TimeRangeFilter,
    ): List<T> {
        val out = mutableListOf<T>()
        var pageToken: String? = null
        do {
            val response = client.readRecords(
                ReadRecordsRequest(recordType = type, timeRangeFilter = range, pageToken = pageToken)
            )
            out += response.records
            pageToken = response.pageToken
        } while (!pageToken.isNullOrEmpty())
        return out
    }

    private fun zoneOffset(instant: Instant): ZoneOffset =
        ZoneId.systemDefault().rules.getOffset(instant)

    private fun toHcWeight(w: WeightEntity): WeightRecord {
        val t = Instant.ofEpochMilli(w.time)
        return WeightRecord(
            time = t,
            zoneOffset = zoneOffset(t),
            weight = Mass.kilograms(w.kg.coerceIn(20.0, 350.0)),
            metadata = Metadata.manualEntry(clientRecordId = RecordKind.WEIGHT.clientRecordId(w.id, w.recordKey), clientRecordVersion = HealthExportRules.recordVersion(w.modifiedAt)),
        )
    }

    private fun toHcBodyFat(m: MeasurementEntity): BodyFatRecord? {
        val pct = m.bodyFatPct?.takeIf { it in 2.0..75.0 } ?: return null
        val t = Instant.ofEpochMilli(m.time)
        return BodyFatRecord(
            time = t,
            zoneOffset = zoneOffset(t),
            percentage = Percentage(pct),
            metadata = Metadata.manualEntry(clientRecordId = RecordKind.BODY_FAT.clientRecordId(m.id, m.recordKey), clientRecordVersion = HealthExportRules.recordVersion(m.modifiedAt)),
        )
    }

    private fun toHcHydration(w: WaterEntity): HydrationRecord {
        val end = Instant.ofEpochMilli(w.time)
        val start = end.minusSeconds(60)
        val offset = zoneOffset(end)
        return HydrationRecord(
            startTime = start,
            startZoneOffset = offset,
            endTime = end,
            endZoneOffset = offset,
            volume = Volume.milliliters(w.ml.coerceIn(1, 5000).toDouble()),
            metadata = Metadata.manualEntry(clientRecordId = RecordKind.WATER.clientRecordId(w.id, w.recordKey), clientRecordVersion = HealthExportRules.recordVersion(w.modifiedAt)),
        )
    }

    private fun toHcNutrition(m: MealEntity): NutritionRecord {
        val end = Instant.ofEpochMilli(m.time)
        val start = end.minusSeconds(900)
        val offset = zoneOffset(end)
        return NutritionRecord(
            startTime = start,
            startZoneOffset = offset,
            endTime = end,
            endZoneOffset = offset,
            mealType = toHcMealType(m.type),
            name = m.description.takeIf { it.isNotBlank() }?.take(200),
            energy = m.calories?.takeIf { it in 1..10_000 }?.let { Energy.kilocalories(it.toDouble()) },
            metadata = Metadata.manualEntry(clientRecordId = RecordKind.MEAL.clientRecordId(m.id, m.recordKey), clientRecordVersion = HealthExportRules.recordVersion(m.modifiedAt)),
        )
    }

    /** Null when Health Connect has no fitting record for the reading; see [HealthExportRules.acceptsVital]. */
    private fun toHcVital(v: VitalEntity): Record? {
        if (!HealthExportRules.acceptsVital(v)) return null
        val version = HealthExportRules.recordVersion(v.modifiedAt)
        val t = Instant.ofEpochMilli(v.time)
        val offset = zoneOffset(t)
        return when (VitalType.of(v.type)) {
            VitalType.BLOOD_PRESSURE -> {
                val dia = v.value2 ?: return null
                BloodPressureRecord(
                    time = t,
                    zoneOffset = offset,
                    systolic = Pressure.millimetersOfMercury(v.value),
                    diastolic = Pressure.millimetersOfMercury(dia),
                    bodyPosition = BloodPressureRecord.BODY_POSITION_UNKNOWN,
                    measurementLocation = BloodPressureRecord.MEASUREMENT_LOCATION_UNKNOWN,
                    metadata = Metadata.manualEntry(clientRecordId = RecordKind.BLOOD_PRESSURE.clientRecordId(v.id, v.recordKey), clientRecordVersion = version),
                )
            }
            VitalType.GLUCOSE -> BloodGlucoseRecord(
                time = t,
                zoneOffset = offset,
                level = BloodGlucose.milligramsPerDeciliter(v.value.coerceIn(10.0, 900.0)),
                specimenSource = BloodGlucoseRecord.SPECIMEN_SOURCE_CAPILLARY_BLOOD,
                relationToMeal = toHcGlucoseRelation(v.context),
                metadata = Metadata.manualEntry(clientRecordId = RecordKind.GLUCOSE.clientRecordId(v.id, v.recordKey), clientRecordVersion = version),
            )
            VitalType.HEART_RATE -> RestingHeartRateRecord(
                time = t,
                zoneOffset = offset,
                beatsPerMinute = v.value.roundToLong().coerceIn(20L, 250L),
                metadata = Metadata.manualEntry(clientRecordId = RecordKind.HEART_RATE.clientRecordId(v.id, v.recordKey), clientRecordVersion = version),
            )
            VitalType.SPO2 -> OxygenSaturationRecord(
                time = t,
                zoneOffset = offset,
                percentage = Percentage(v.value.coerceIn(0.0, 100.0)),
                metadata = Metadata.manualEntry(clientRecordId = RecordKind.SPO2.clientRecordId(v.id, v.recordKey), clientRecordVersion = version),
            )
            VitalType.TEMPERATURE -> BodyTemperatureRecord(
                time = t,
                zoneOffset = offset,
                temperature = Temperature.celsius(v.value.coerceIn(30.0, 45.0)),
                measurementLocation = BodyTemperatureMeasurementLocation.MEASUREMENT_LOCATION_UNKNOWN,
                metadata = Metadata.manualEntry(clientRecordId = RecordKind.TEMPERATURE.clientRecordId(v.id, v.recordKey), clientRecordVersion = version),
            )
            else -> null
        }
    }

    private fun toHcMealType(type: String): Int = when (type) {
        "breakfast" -> MealType.MEAL_TYPE_BREAKFAST
        "lunch" -> MealType.MEAL_TYPE_LUNCH
        "dinner" -> MealType.MEAL_TYPE_DINNER
        "snack" -> MealType.MEAL_TYPE_SNACK
        else -> MealType.MEAL_TYPE_UNKNOWN
    }

    private fun fromHcMealType(mealType: Int): String = when (mealType) {
        MealType.MEAL_TYPE_BREAKFAST -> "breakfast"
        MealType.MEAL_TYPE_LUNCH -> "lunch"
        MealType.MEAL_TYPE_DINNER -> "dinner"
        MealType.MEAL_TYPE_SNACK -> "snack"
        else -> "lunch"
    }

    private fun defaultMealName(type: String): String = when (type) {
        "breakfast" -> "Breakfast"
        "lunch" -> "Lunch"
        "dinner" -> "Dinner"
        "snack" -> "Snack"
        else -> "Meal"
    }

    private fun toHcGlucoseRelation(context: String?): Int = when (GlucoseContext.of(context)) {
        GlucoseContext.FASTING -> BloodGlucoseRecord.RELATION_TO_MEAL_FASTING
        GlucoseContext.BEFORE_MEAL -> BloodGlucoseRecord.RELATION_TO_MEAL_BEFORE_MEAL
        GlucoseContext.AFTER_MEAL -> BloodGlucoseRecord.RELATION_TO_MEAL_AFTER_MEAL
        GlucoseContext.BEDTIME -> BloodGlucoseRecord.RELATION_TO_MEAL_GENERAL
        GlucoseContext.RANDOM -> BloodGlucoseRecord.RELATION_TO_MEAL_UNKNOWN
    }

    private fun fromHcGlucoseRelation(rel: Int): GlucoseContext = when (rel) {
        BloodGlucoseRecord.RELATION_TO_MEAL_FASTING -> GlucoseContext.FASTING
        BloodGlucoseRecord.RELATION_TO_MEAL_BEFORE_MEAL -> GlucoseContext.BEFORE_MEAL
        BloodGlucoseRecord.RELATION_TO_MEAL_AFTER_MEAL -> GlucoseContext.AFTER_MEAL
        BloodGlucoseRecord.RELATION_TO_MEAL_GENERAL -> GlucoseContext.RANDOM
        else -> GlucoseContext.RANDOM
    }
}
