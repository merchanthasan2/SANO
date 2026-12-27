package com.sano.fasting.backup

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sano.fasting.data.EmergencyCardEntity
import com.sano.fasting.data.HealthProfileEntity
import com.sano.fasting.data.WorkoutEntity
import com.sano.fasting.data.SanoDatabase
import com.sano.fasting.data.SanoRepository
import com.sano.fasting.data.SettingsRepository
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.health.HealthSyncStore
import com.sano.fasting.health.ReportStore
import com.sano.fasting.security.SecureStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class UndoRestoreTest {
    @Test
    fun undoBringsBackEntriesReportsAndSettingsThenExpires() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SanoDatabase::class.java).allowMainThreadQueries().build()
        val repo = SanoRepository(db)
        val settings = SettingsRepository(context)
        val files = ReportStore(context) { ByteArray(32) { 7 } }
        val syncStore = HealthSyncStore(context)
        val backups = BackupManager(context, { repo }, settings, SecureStore(context), { files }, { syncStore })
        val old = BackupCodec.parse(javaClass.getResourceAsStream("/backups/kairo-1.0.26.json")!!.readBytes())!!

        // Nothing to lose on a fresh install, so nothing to undo.
        backups.restore(old.copy(weights = emptyList(), reportFiles = emptyList()))
        assertEquals(0L, settings.current().restoredAt)

        val weight = repo.saveWeight(WeightEntity(time = 5, kg = 61.5))
        files.write("scan", byteArrayOf(1, 2, 3))
        db.openHelper.writableDatabase.execSQL("INSERT INTO report_files (reportId, fileId, name, mime, size) VALUES (1, 'scan', 'a.pdf', 'application/pdf', 3)")
        settings.update { it.copy(name = "Before") }
        repo.saveEmergencyCard(EmergencyCardEntity(allergies = "Penicillin", contactPhone = "555 0100"))
        repo.saveProfile(HealthProfileEntity(birthYear = 1950, conditions = "bp"))
        repo.addWorkout(WorkoutEntity(time = 9))
        val before = repo.snapshot(null, "test")
        assertEquals("Penicillin", before.emergencyCard?.allergies)

        backups.restore(old)
        assertFalse(repo.getWeights().contains(weight))
        assertTrue(settings.current().restoredAt > 0)
        assertTrue("report of the replaced data is kept", files.exists("scan"))

        backups.undoRestore().getOrThrow()
        assertEquals(before.copy(exportedAt = 0), repo.snapshot(null, "test").copy(exportedAt = 0))
        assertArrayEquals(byteArrayOf(1, 2, 3), files.read("scan"))
        assertEquals("Before", settings.current().name)
        assertEquals(0L, settings.current().restoredAt)
        assertTrue("only once", backups.undoRestore().isFailure)
        assertTrue(repo.getWeights().contains(weight))

        backups.restore(old)
        settings.update { it.copy(restoredAt = it.restoredAt - BackupManager.UNDO_PERIOD_MS - 1) }
        assertTrue(backups.filesKeptForUndo().isEmpty())
        assertEquals(0L, settings.current().restoredAt)
        db.close()
    }
}
