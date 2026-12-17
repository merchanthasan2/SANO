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
import androidx.health.connect.client.records.WeightRecord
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
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.data.WaterEntity
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.domain.GlucoseContext
import com.sano.fasting.domain.VitalType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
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

    suspend fun syncNow(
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
            var skippedDuplicates = 0
            var updatedHeightCm: Double? = null
            var exportedCount = 0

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

                fun isNewExternal(meta: Metadata): Boolean =
                    meta.dataOrigin.packageName != myPkg && meta.id !in importedIds

                fun syncedNote(meta: Metadata): String? =
                    WearableRegistry.resolvePackageLabel(meta.dataOrigin.packageName)?.let { "Synced · $it" }

                if (HealthSyncCategory.WEIGHT in categories) {
                    if (HealthPermission.getReadPermission(WeightRecord::class) in granted) {
                        readAll(client, WeightRecord::class, range).forEach { r ->
                            if (!isNewExternal(r.metadata)) return@forEach
                            val time = r.time.toEpochMilli()
                            val kg = r.weight.inKilograms
                            if (kg in 20.0..350.0) {
                                if (HealthDedupe.hasWeight(existingWeights, time, kg)) skippedDuplicates++
                                else {
                                    val entity = WeightEntity(time = time, kg = kg)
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
                            if (!isNewExternal(r.metadata)) return@forEach
                            val time = r.time.toEpochMilli()
                            val pct = r.percentage.value
                            if (pct in 2.0..75.0) {
                                if (HealthDedupe.hasBodyFat(existingMeasurements, time, pct)) skippedDuplicates++
                                else {
                                    val entity = MeasurementEntity(time = time, bodyFatPct = pct)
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
                        if (!isNewExternal(r.metadata)) return@forEach
                        val time = r.endTime.toEpochMilli()
                        val ml = r.volume.inMilliliters.roundToInt()
                        if (ml in 10..5000) {
                            if (HealthDedupe.hasWater(existingWater, time, ml)) skippedDuplicates++
                            else {
                                val entity = WaterEntity(time = time, ml = ml)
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
                        if (!isNewExternal(r.metadata)) return@forEach
                        val time = r.endTime.toEpochMilli()
                        val type = fromHcMealType(r.mealType)
                        val desc = r.name?.trim()?.takeIf { it.isNotEmpty() } ?: defaultMealName(type)
                        val kcal = r.energy?.inKilocalories?.roundToInt()?.takeIf { it in 1..10_000 }
                        if (HealthDedupe.hasMeal(existingMeals, time, type, desc, kcal)) skippedDuplicates++
                        else {
                            val entity = MealEntity(time = time, type = type, description = desc, calories = kcal)
                            newMeals += entity
                            existingMeals += entity
                            mealsImported++
                        }
                        newImportedIds += r.metadata.id
                    }
                }

                if (HealthSyncCategory.BLOOD_PRESSURE in categories && HealthPermission.getReadPermission(BloodPressureRecord::class) in granted) {
                    readAll(client, BloodPressureRecord::class, range).forEach { r ->
                        if (!isNewExternal(r.metadata)) return@forEach
                        val time = r.time.toEpochMilli()
                        val sys = r.systolic.inMillimetersOfMercury
                        val dia = r.diastolic.inMillimetersOfMercury
                        if (sys in 50.0..260.0 && dia in 30.0..180.0) {
                            if (HealthDedupe.hasVital(existingVitals, VitalType.BLOOD_PRESSURE, time, sys, dia)) skippedDuplicates++
                            else {
                                val entity = VitalEntity(
                                    time = time,
                                    type = VitalType.BLOOD_PRESSURE.key,
                                    value = sys,
                                    value2 = dia,
                                    note = syncedNote(r.metadata),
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
                        if (!isNewExternal(r.metadata)) return@forEach
                        val time = r.time.toEpochMilli()
                        val mgDl = r.level.inMilligramsPerDeciliter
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
                    val restingDays = mutableSetOf<LocalDate>()
                    if (HealthPermission.getReadPermission(RestingHeartRateRecord::class) in granted) {
                        readAll(client, RestingHeartRateRecord::class, range).forEach { r ->
                            val time = r.time.toEpochMilli()
                            val bpm = r.beatsPerMinute.toDouble()
                            if (bpm in 25.0..220.0) {
                                restingDays += Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
                            }
                            if (!isNewExternal(r.metadata)) return@forEach
                            if (bpm in 25.0..220.0) {
                                if (HealthDedupe.hasVital(existingVitals, VitalType.HEART_RATE, time, bpm, null)) skippedDuplicates++
                                else {
                                    val entity = VitalEntity(
                                        time = time,
                                        type = VitalType.HEART_RATE.key,
                                        value = bpm,
                                        note = syncedNote(r.metadata),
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
                        val samples = mutableListOf<HeartRateSyncAggregator.HrSample>()
                        readAll(client, HeartRateRecord::class, range).forEach { r ->
                            if (!isNewExternal(r.metadata)) return@forEach
                            val pkg = r.metadata.dataOrigin.packageName
                            r.samples.forEach { s ->
                                samples += HeartRateSyncAggregator.HrSample(
                                    timeMillis = s.time.toEpochMilli(),
                                    bpm = s.beatsPerMinute.toDouble(),
                                    originPackage = pkg,
                                )
                            }
                            newImportedIds += r.metadata.id
                        }
                        HeartRateSyncAggregator.aggregateDailyContinuousHr(samples, restingDays, zone).forEach { entity ->
                            if (HealthDedupe.hasVital(existingVitals, VitalType.HEART_RATE, entity.time, entity.value, null)) {
                                skippedDuplicates++
                            } else {
                                newVitals += entity
                                existingVitals += entity
                                vitalsImported++
                            }
                        }
                    }
                }

                if (HealthSyncCategory.VITALS in categories) {
                    if (HealthPermission.getReadPermission(OxygenSaturationRecord::class) in granted) {
                        readAll(client, OxygenSaturationRecord::class, range).forEach { r ->
                            if (!isNewExternal(r.metadata)) return@forEach
                            val time = r.time.toEpochMilli()
                            val pct = r.percentage.value
                            if (pct in 50.0..100.0) {
                                if (HealthDedupe.hasVital(existingVitals, VitalType.SPO2, time, pct, null)) skippedDuplicates++
                                else {
                                    val entity = VitalEntity(
                                        time = time,
                                        type = VitalType.SPO2.key,
                                        value = pct,
                                        note = syncedNote(r.metadata),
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
                            if (!isNewExternal(r.metadata)) return@forEach
                            val time = r.time.toEpochMilli()
                            val c = r.temperature.inCelsius
                            if (c in 30.0..45.0) {
                                if (HealthDedupe.hasVital(existingVitals, VitalType.TEMPERATURE, time, c, null)) skippedDuplicates++
                                else {
                                    val entity = VitalEntity(
                                        time = time,
                                        type = VitalType.TEMPERATURE.key,
                                        value = c,
                                        note = syncedNote(r.metadata),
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

                repo.importHealthBatch(newWeights, newMeasurements, newWater, newMeals, newVitals)
                syncStore.markImported(newImportedIds)
                if (updatedHeightCm != null) {
                    settings.update { cur -> if (cur.heightCm == null) cur.copy(heightCm = updatedHeightCm) else cur }
                }
            }

            if (s.healthConnectExport) {
                val records = mutableListOf<Record>()
                fun syncedNote(meta: Metadata): String? =
                    WearableRegistry.resolvePackageLabel(meta.dataOrigin.packageName)?.let { "Synced · $it" }

                if (HealthSyncCategory.WEIGHT in categories) {
                    if (HealthPermission.getWritePermission(WeightRecord::class) in granted) {
                        repo.getWeights().filter { it.id > 0 }.forEach { records += toHcWeight(it) }
                    }
                    if (HealthPermission.getWritePermission(BodyFatRecord::class) in granted) {
                        repo.getMeasurements().filter { it.id > 0 && it.bodyFatPct != null }.forEach { m ->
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
                                metadata = Metadata.manualEntry(clientRecordId = "sano-height-profile", clientRecordVersion = 1L),
                            )
                        }
                    }
                }
                if (HealthSyncCategory.WATER in categories && HealthPermission.getWritePermission(HydrationRecord::class) in granted) {
                    repo.getWater().filter { it.id > 0 }.forEach { records += toHcHydration(it) }
                }
                if (HealthSyncCategory.MEALS in categories && HealthPermission.getWritePermission(NutritionRecord::class) in granted) {
                    repo.getMeals().filter { it.id > 0 }.forEach { records += toHcNutrition(it) }
                }
                if (HealthSyncCategory.BLOOD_PRESSURE in categories && HealthPermission.getWritePermission(BloodPressureRecord::class) in granted) {
                    repo.getVitals().filter { it.id > 0 && it.type == VitalType.BLOOD_PRESSURE.key }.forEach { v ->
                        toHcVital(v)?.let { records += it }
                    }
                }
                if (HealthSyncCategory.GLUCOSE in categories && HealthPermission.getWritePermission(BloodGlucoseRecord::class) in granted) {
                    repo.getVitals().filter { it.id > 0 && it.type == VitalType.GLUCOSE.key }.forEach { v ->
                        toHcVital(v)?.let { records += it }
                    }
                }
                if (HealthSyncCategory.HEART_RATE in categories && HealthPermission.getWritePermission(RestingHeartRateRecord::class) in granted) {
                    repo.getVitals().filter { it.id > 0 && it.type == VitalType.HEART_RATE.key }.forEach { v ->
                        toHcVital(v)?.let { records += it }
                    }
                }
                if (HealthSyncCategory.VITALS in categories) {
                    val spo2Perm = HealthPermission.getWritePermission(OxygenSaturationRecord::class) in granted
                    val tempPerm = HealthPermission.getWritePermission(BodyTemperatureRecord::class) in granted
                    repo.getVitals().filter { it.id > 0 }.forEach { v ->
                        val vt = VitalType.of(v.type)
                        if ((vt == VitalType.SPO2 && spo2Perm) || (vt == VitalType.TEMPERATURE && tempPerm)) {
                            toHcVital(v)?.let { records += it }
                        }
                    }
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
                exportedCount = exportedCount,
                skippedDuplicates = skippedDuplicates,
                updatedHeightCm = updatedHeightCm,
            )
        }
    }

    suspend fun pushWeight(context: Context, settings: SettingsRepository, w: WeightEntity) =
        pushSingle(context, settings, HealthSyncCategory.WEIGHT, WeightRecord::class) { toHcWeight(w) }

    suspend fun pushMeasurement(context: Context, settings: SettingsRepository, m: MeasurementEntity) =
        pushSingle(context, settings, HealthSyncCategory.WEIGHT, BodyFatRecord::class) { toHcBodyFat(m) }

    suspend fun pushWater(context: Context, settings: SettingsRepository, w: WaterEntity) =
        pushSingle(context, settings, HealthSyncCategory.WATER, HydrationRecord::class) { toHcHydration(w) }

    suspend fun pushMeal(context: Context, settings: SettingsRepository, m: MealEntity) =
        pushSingle(context, settings, HealthSyncCategory.MEALS, NutritionRecord::class) { toHcNutrition(m) }

    suspend fun pushVital(context: Context, settings: SettingsRepository, v: VitalEntity) {
        val (cat, kClass) = when (VitalType.of(v.type)) {
            VitalType.BLOOD_PRESSURE -> HealthSyncCategory.BLOOD_PRESSURE to BloodPressureRecord::class
            VitalType.GLUCOSE -> HealthSyncCategory.GLUCOSE to BloodGlucoseRecord::class
            VitalType.HEART_RATE -> HealthSyncCategory.HEART_RATE to RestingHeartRateRecord::class
            VitalType.SPO2 -> HealthSyncCategory.VITALS to OxygenSaturationRecord::class
            VitalType.TEMPERATURE -> HealthSyncCategory.VITALS to BodyTemperatureRecord::class
            else -> return
        }
        pushSingle(context, settings, cat, kClass) { toHcVital(v) }
    }

    suspend fun deleteWeight(context: Context, settings: SettingsRepository, id: Long) =
        deleteByClientId(context, settings, WeightRecord::class, "sano-weight-$id")

    suspend fun deleteMeasurement(context: Context, settings: SettingsRepository, id: Long) =
        deleteByClientId(context, settings, BodyFatRecord::class, "sano-bf-$id")

    suspend fun deleteWater(context: Context, settings: SettingsRepository, id: Long) =
        deleteByClientId(context, settings, HydrationRecord::class, "sano-water-$id")

    suspend fun deleteMeal(context: Context, settings: SettingsRepository, id: Long) =
        deleteByClientId(context, settings, NutritionRecord::class, "sano-meal-$id")

    suspend fun deleteVital(context: Context, settings: SettingsRepository, v: VitalEntity) {
        val (kClass, prefix) = when (VitalType.of(v.type)) {
            VitalType.BLOOD_PRESSURE -> BloodPressureRecord::class to "sano-bp"
            VitalType.GLUCOSE -> BloodGlucoseRecord::class to "sano-glucose"
            VitalType.HEART_RATE -> RestingHeartRateRecord::class to "sano-hr"
            VitalType.SPO2 -> OxygenSaturationRecord::class to "sano-spo2"
            VitalType.TEMPERATURE -> BodyTemperatureRecord::class to "sano-temp"
            else -> return
        }
        deleteByClientId(context, settings, kClass, "$prefix-${v.id}")
    }

    private suspend fun pushSingle(
        context: Context,
        settings: SettingsRepository,
        category: HealthSyncCategory,
        kClass: KClass<out Record>,
        build: () -> Record?,
    ) = withContext(Dispatchers.IO) {
        runCatching {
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
            metadata = Metadata.manualEntry(clientRecordId = "sano-weight-${w.id}", clientRecordVersion = 1L),
        )
    }

    private fun toHcBodyFat(m: MeasurementEntity): BodyFatRecord? {
        val pct = m.bodyFatPct?.takeIf { it in 2.0..75.0 } ?: return null
        val t = Instant.ofEpochMilli(m.time)
        return BodyFatRecord(
            time = t,
            zoneOffset = zoneOffset(t),
            percentage = Percentage(pct),
            metadata = Metadata.manualEntry(clientRecordId = "sano-bf-${m.id}", clientRecordVersion = 1L),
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
            metadata = Metadata.manualEntry(clientRecordId = "sano-water-${w.id}", clientRecordVersion = 1L),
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
            metadata = Metadata.manualEntry(clientRecordId = "sano-meal-${m.id}", clientRecordVersion = 1L),
        )
    }

    private fun toHcVital(v: VitalEntity): Record? {
        val t = Instant.ofEpochMilli(v.time)
        val offset = zoneOffset(t)
        return when (VitalType.of(v.type)) {
            VitalType.BLOOD_PRESSURE -> {
                val dia = v.value2 ?: return null
                BloodPressureRecord(
                    time = t,
                    zoneOffset = offset,
                    systolic = Pressure.millimetersOfMercury(v.value.coerceIn(40.0, 300.0)),
                    diastolic = Pressure.millimetersOfMercury(dia.coerceIn(20.0, 200.0)),
                    bodyPosition = BloodPressureRecord.BODY_POSITION_UNKNOWN,
                    measurementLocation = BloodPressureRecord.MEASUREMENT_LOCATION_UNKNOWN,
                    metadata = Metadata.manualEntry(clientRecordId = "sano-bp-${v.id}", clientRecordVersion = 1L),
                )
            }
            VitalType.GLUCOSE -> BloodGlucoseRecord(
                time = t,
                zoneOffset = offset,
                level = BloodGlucose.milligramsPerDeciliter(v.value.coerceIn(10.0, 900.0)),
                specimenSource = BloodGlucoseRecord.SPECIMEN_SOURCE_CAPILLARY_BLOOD,
                relationToMeal = toHcGlucoseRelation(v.context),
                metadata = Metadata.manualEntry(clientRecordId = "sano-glucose-${v.id}", clientRecordVersion = 1L),
            )
            VitalType.HEART_RATE -> RestingHeartRateRecord(
                time = t,
                zoneOffset = offset,
                beatsPerMinute = v.value.roundToLong().coerceIn(20L, 250L),
                metadata = Metadata.manualEntry(clientRecordId = "sano-hr-${v.id}", clientRecordVersion = 1L),
            )
            VitalType.SPO2 -> OxygenSaturationRecord(
                time = t,
                zoneOffset = offset,
                percentage = Percentage(v.value.coerceIn(0.0, 100.0)),
                metadata = Metadata.manualEntry(clientRecordId = "sano-spo2-${v.id}", clientRecordVersion = 1L),
            )
            VitalType.TEMPERATURE -> BodyTemperatureRecord(
                time = t,
                zoneOffset = offset,
                temperature = Temperature.celsius(v.value.coerceIn(30.0, 45.0)),
                measurementLocation = BodyTemperatureMeasurementLocation.MEASUREMENT_LOCATION_UNKNOWN,
                metadata = Metadata.manualEntry(clientRecordId = "sano-temp-${v.id}", clientRecordVersion = 1L),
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
