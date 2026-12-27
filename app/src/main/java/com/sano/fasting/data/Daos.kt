package com.sano.fasting.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FastDao {
    @Query("SELECT * FROM fasts WHERE endTime IS NULL ORDER BY startTime DESC LIMIT 1")
    fun observeActive(): Flow<FastEntity?>

    @Query("SELECT * FROM fasts WHERE endTime IS NULL ORDER BY startTime DESC LIMIT 1")
    suspend fun getActive(): FastEntity?

    @Query("SELECT * FROM fasts WHERE endTime IS NOT NULL ORDER BY startTime DESC")
    fun observeCompleted(): Flow<List<FastEntity>>

    @Query("SELECT * FROM fasts WHERE endTime IS NOT NULL ORDER BY endTime DESC LIMIT 1")
    fun observeLastCompleted(): Flow<FastEntity?>

    @Query("SELECT * FROM fasts WHERE endTime IS NOT NULL ORDER BY endTime DESC LIMIT 1")
    suspend fun getLastCompleted(): FastEntity?

    @Query("SELECT * FROM fasts ORDER BY startTime")
    suspend fun getAll(): List<FastEntity>

    @Upsert suspend fun upsert(fast: FastEntity): Long
    @Insert suspend fun insertAll(items: List<FastEntity>)
    @Delete suspend fun delete(fast: FastEntity)
    @Query("DELETE FROM fasts") suspend fun deleteAll()
}

@Dao
interface MealDao {
    @Query("SELECT * FROM meals ORDER BY time DESC")
    fun observeAll(): Flow<List<MealEntity>>

    @Query("SELECT * FROM meals ORDER BY time")
    suspend fun getAll(): List<MealEntity>

    @Upsert suspend fun upsert(meal: MealEntity): Long
    @Insert suspend fun insertAll(items: List<MealEntity>)
    @Delete suspend fun delete(meal: MealEntity)
    @Query("SELECT * FROM meals WHERE id = :id") suspend fun get(id: Long): MealEntity?
    @Query("UPDATE meals SET syncSource = :source WHERE id = :id") suspend fun setSyncSource(id: Long, source: String)
    @Query("DELETE FROM meals WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("DELETE FROM meals") suspend fun deleteAll()
}

@Dao
interface WeightDao {
    @Query("SELECT * FROM weights ORDER BY time")
    fun observeAll(): Flow<List<WeightEntity>>

    @Query("SELECT * FROM weights ORDER BY time DESC LIMIT 1")
    suspend fun getLatest(): WeightEntity?

    @Query("SELECT * FROM weights ORDER BY time")
    suspend fun getAll(): List<WeightEntity>

    @Upsert suspend fun upsert(item: WeightEntity): Long
    @Insert suspend fun insertAll(items: List<WeightEntity>)
    @Delete suspend fun delete(item: WeightEntity)
    @Query("SELECT * FROM weights WHERE id = :id") suspend fun get(id: Long): WeightEntity?
    @Query("UPDATE weights SET syncSource = :source WHERE id = :id") suspend fun setSyncSource(id: Long, source: String)
    @Query("DELETE FROM weights WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("DELETE FROM weights") suspend fun deleteAll()
}

@Dao
interface MeasurementDao {
    @Query("SELECT * FROM measurements ORDER BY time")
    fun observeAll(): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurements ORDER BY time")
    suspend fun getAll(): List<MeasurementEntity>

    @Upsert suspend fun upsert(item: MeasurementEntity): Long
    @Insert suspend fun insertAll(items: List<MeasurementEntity>)
    @Delete suspend fun delete(item: MeasurementEntity)
    @Query("SELECT * FROM measurements WHERE id = :id") suspend fun get(id: Long): MeasurementEntity?
    @Query("UPDATE measurements SET syncSource = :source WHERE id = :id") suspend fun setSyncSource(id: Long, source: String)
    @Query("DELETE FROM measurements WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("DELETE FROM measurements") suspend fun deleteAll()
}

@Dao
interface WaterDao {
    @Query("SELECT * FROM water ORDER BY time")
    fun observeAll(): Flow<List<WaterEntity>>

    @Query("SELECT COALESCE(SUM(ml), 0) FROM water WHERE time >= :from AND time < :to")
    fun observeTotal(from: Long, to: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(ml), 0) FROM water WHERE time >= :from AND time < :to")
    suspend fun total(from: Long, to: Long): Int

    @Query("SELECT * FROM water WHERE time >= :from AND time < :to ORDER BY time DESC LIMIT 1")
    suspend fun lastBetween(from: Long, to: Long): WaterEntity?

    @Query("SELECT * FROM water ORDER BY time")
    suspend fun getAll(): List<WaterEntity>

    @Insert suspend fun insert(item: WaterEntity): Long
    @Insert suspend fun insertAll(items: List<WaterEntity>)
    @Delete suspend fun delete(item: WaterEntity)
    @Query("UPDATE water SET syncSource = :source WHERE id = :id") suspend fun setSyncSource(id: Long, source: String)
    @Query("DELETE FROM water WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("DELETE FROM water") suspend fun deleteAll()
}
