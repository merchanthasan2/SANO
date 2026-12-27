package com.sano.fasting.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class RepositorySaveTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun editingASyncedEntryKeepsItsSourceAndRaisesItsVersion() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, SanoDatabase::class.java).allowMainThreadQueries().build()
        val repo = SanoRepository(db)
        repo.importHealthBatch(emptyList(), emptyList(), emptyList(), emptyList(), listOf(VitalEntity(time = 1, type = "bp", value = 120.0, value2 = 80.0, syncSource = "a.b")))
        val id = repo.getVitals().single().id
        // The edit form rebuilds the entry without its source.
        val edited = repo.saveVital(VitalEntity(id = id, time = 1, type = "bp", value = 125.0, value2 = 80.0))
        assertEquals("a.b", edited.syncSource)
        assertTrue(edited.modifiedAt > 0)
        assertEquals(edited, repo.getVitals().single())

        val own = repo.saveWeight(WeightEntity(time = 2, kg = 80.0))
        assertTrue(own.id > 0)
        assertNull(own.syncSource)
        assertTrue(own.recordKey != null)
        assertEquals("editing keeps the key", own.recordKey, repo.saveWeight(WeightEntity(id = own.id, time = 2, kg = 81.0)).recordKey)
        assertTrue(repo.saveWeight(WeightEntity(time = 2, kg = 80.0)).recordKey != own.recordKey)
        db.close()
    }

    @Test
    fun takingAndUndoingDosesKeepsTheStockCountRight() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, SanoDatabase::class.java).allowMainThreadQueries().build()
        val repo = SanoRepository(db)
        repo.saveMed(MedicationEntity(name = "A", times = "480", stock = 10.0, perDose = 2.0))
        val id = repo.getMeds().single().id
        suspend fun left() = repo.getMed(id)!!.stock
        repo.setDose(id, 1, 480, true); assertEquals(8.0, left()!!, 0.0)
        repo.setDose(id, 1, 480, true); assertEquals("pressing Taken twice counts once", 8.0, left()!!, 0.0)
        repo.setDose(id, 1, 480, false); assertEquals(10.0, left()!!, 0.0)
        repo.setDose(id, 1, 480, true); repo.setDose(id, 1, 480, null); assertEquals(10.0, left()!!, 0.0)
        repo.refill(id, 30.0); assertEquals(40.0, left()!!, 0.0); assertEquals(30.0, repo.getMed(id)!!.packSize!!, 0.0)
        db.close()
    }

    /** Runs every upgrade step from the first release (version 1); Room refuses to open it if any table differs from what it expects. */
    @Test
    fun databaseFromTheFirstReleaseUpgradesWithItsData() = runBlocking {
        val name = "upgrade.db"
        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                for (t in listOf("CREATE TABLE fasts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, startTime INTEGER NOT NULL, endTime INTEGER, targetMinutes INTEGER NOT NULL, planId TEXT NOT NULL, mood INTEGER, note TEXT)",
                    "CREATE TABLE meals (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, time INTEGER NOT NULL, type TEXT NOT NULL, description TEXT NOT NULL, calories INTEGER, quality INTEGER, note TEXT)",
                    "CREATE TABLE weights (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, time INTEGER NOT NULL, kg REAL NOT NULL, note TEXT)",
                    "CREATE TABLE measurements (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, time INTEGER NOT NULL, waistCm REAL, hipsCm REAL, chestCm REAL, armCm REAL, thighCm REAL, neckCm REAL, bodyFatPct REAL)",
                    "CREATE TABLE water (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, time INTEGER NOT NULL, ml INTEGER NOT NULL)",
                    "CREATE INDEX index_fasts_startTime ON fasts (startTime)", "CREATE INDEX index_meals_time ON meals (time)",
                    "CREATE INDEX index_weights_time ON weights (time)", "CREATE INDEX index_measurements_time ON measurements (time)",
                    "CREATE INDEX index_water_time ON water (time)",
                    "INSERT INTO weights (time, kg) VALUES (1, 79.2)")) db.execSQL(t)
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(callback).build(),
        ).use { it.writableDatabase }

        val db = Room.databaseBuilder(context, SanoDatabase::class.java, name).allowMainThreadQueries()
            .addMigrations(*SanoDatabase.MIGRATIONS).build()
        val weight = SanoRepository(db).getWeights().single()
        assertEquals(79.2, weight.kg, 0.0)
        assertEquals(0L, weight.modifiedAt)
        assertNull("exported under its old id already", weight.recordKey)
        assertNull(SanoRepository(db).saveWeight(weight.copy(kg = 79.0)).recordKey)
        db.close()
    }
}
