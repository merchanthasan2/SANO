package com.sano.fasting.data

import androidx.room.withTransaction
import com.sano.fasting.domain.Format
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
data class BackupData(
    val format: String = "sano-backup",
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val appVersion: String = "",
    val settings: UserSettings? = null,
    val fasts: List<FastEntity> = emptyList(),
    val meals: List<MealEntity> = emptyList(),
    val weights: List<WeightEntity> = emptyList(),
    val measurements: List<MeasurementEntity> = emptyList(),
    val water: List<WaterEntity> = emptyList(),
)

class SanoRepository(private val db: SanoDatabase) {
    private val fastDao = db.fastDao()
    private val mealDao = db.mealDao()
    private val weightDao = db.weightDao()
    private val measurementDao = db.measurementDao()
    private val waterDao = db.waterDao()

    val activeFast: Flow<FastEntity?> = fastDao.observeActive()
    val completedFasts: Flow<List<FastEntity>> = fastDao.observeCompleted()
    val lastCompletedFast: Flow<FastEntity?> = fastDao.observeLastCompleted()
    val meals: Flow<List<MealEntity>> = mealDao.observeAll()
    val weights: Flow<List<WeightEntity>> = weightDao.observeAll()
    val measurements: Flow<List<MeasurementEntity>> = measurementDao.observeAll()
    val water: Flow<List<WaterEntity>> = waterDao.observeAll()

    fun waterOn(date: LocalDate): Flow<Int> =
        waterDao.observeTotal(Format.startOfDay(date), Format.startOfDay(date.plusDays(1)))

    suspend fun waterTotalOn(date: LocalDate): Int =
        waterDao.total(Format.startOfDay(date), Format.startOfDay(date.plusDays(1)))

    suspend fun getActiveFast() = fastDao.getActive()
    suspend fun getLastCompletedFast() = fastDao.getLastCompleted()
    suspend fun latestWeight() = weightDao.getLatest()

    suspend fun startFast(start: Long, targetMinutes: Int, planId: String): Long =
        fastDao.upsert(FastEntity(startTime = start, targetMinutes = targetMinutes, planId = planId))

    suspend fun saveFast(fast: FastEntity) = fastDao.upsert(fast)
    suspend fun deleteFast(fast: FastEntity) = fastDao.delete(fast)

    suspend fun saveMeal(meal: MealEntity) = mealDao.upsert(meal)
    suspend fun deleteMeal(meal: MealEntity) = mealDao.delete(meal)

    suspend fun saveWeight(item: WeightEntity) = weightDao.upsert(item)
    suspend fun deleteWeight(item: WeightEntity) = weightDao.delete(item)

    suspend fun saveMeasurement(item: MeasurementEntity) = measurementDao.upsert(item)
    suspend fun deleteMeasurement(item: MeasurementEntity) = measurementDao.delete(item)

    suspend fun addWater(ml: Int, time: Long = System.currentTimeMillis()) = waterDao.insert(WaterEntity(time = time, ml = ml))

    suspend fun undoWater(date: LocalDate): Boolean {
        val last = waterDao.lastBetween(Format.startOfDay(date), Format.startOfDay(date.plusDays(1))) ?: return false
        waterDao.delete(last); return true
    }

    suspend fun snapshot(settings: UserSettings?, appVersion: String) = BackupData(
        appVersion = appVersion,
        settings = settings,
        fasts = fastDao.getAll(),
        meals = mealDao.getAll(),
        weights = weightDao.getAll(),
        measurements = measurementDao.getAll(),
        water = waterDao.getAll(),
    )

    /** Replaces every record with the contents of [data] in a single transaction. */
    suspend fun restore(data: BackupData) = db.withTransaction {
        clearAllInternal()
        fastDao.insertAll(data.fasts)
        mealDao.insertAll(data.meals)
        weightDao.insertAll(data.weights)
        measurementDao.insertAll(data.measurements)
        waterDao.insertAll(data.water)
    }

    suspend fun clearAll() = db.withTransaction { clearAllInternal() }

    private suspend fun clearAllInternal() {
        fastDao.deleteAll(); mealDao.deleteAll(); weightDao.deleteAll(); measurementDao.deleteAll(); waterDao.deleteAll()
    }
}
