package com.sano.fasting.backup

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sano.fasting.data.BackupData
import com.sano.fasting.data.SanoDatabase
import com.sano.fasting.data.SanoRepository
import com.sano.fasting.data.ThemeMode
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.VitalEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Restores backups written by real old releases (one per change of the backup contents) into the current database.
 * The files in resources/backups must never be regenerated or edited; add one when the contents change.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class BackupVersionsTest {
    private lateinit var db: SanoDatabase
    private lateinit var repo: SanoRepository

    @Before
    fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, SanoDatabase::class.java).allowMainThreadQueries().build()
        repo = SanoRepository(db)
    }

    @After
    fun close() = db.close()

    private fun file(version: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/backups/kairo-$version.json")) { version }.readBytes()

    private fun restore(version: String): BackupData = runBlocking {
        val backup = checkNotNull(BackupCodec.parse(file(version))) { "$version is not readable" }
        repo.restore(backup)
        repo.snapshot(backup.settings, "test")
    }

    private fun checkBasics(d: BackupData) {
        assertEquals(listOf(1, 1, 1, 1, 1), listOf(d.fasts, d.meals, d.weights, d.measurements, d.water).map { it.size })
        assertEquals("Dal, rice", d.meals.single().description)
        assertEquals(79.2, d.weights.single().kg, 0.0)
        assertEquals(21.5, d.measurements.single().bodyFatPct!!, 0.0)
        val s = d.settings!!
        assertEquals("Sam", s.name)
        assertEquals(UnitSystem.IMPERIAL, s.unitSystem)
        assertEquals(ThemeMode.DARK, s.themeMode)
        assertEquals(74.5, s.goalWeightKg!!, 0.0)
    }

    private fun checkHealth(d: BackupData) {
        assertEquals(
            listOf(4, 1, 1, 1, 1, 1),
            listOf(d.vitals, d.labResults, d.medications, d.medLogs, d.reports, d.reportFiles).map { it.size },
        )
        assertEquals("Levothyroxine", d.medications.single().name)
        assertEquals("daily", d.medications.single().frequency)
        assertEquals(6L, d.labResults.single().reportId)
        val vitals = d.vitals.associateBy(VitalEntity::id)
        assertEquals(205.0, vitals.getValue(1).value, 0.0)
        assertNotNull(vitals.getValue(1).syncSource)
        assertEquals("resting_min", vitals.getValue(2).context)
        assertEquals("live", vitals.getValue(3).context)
        assertNull(vitals.getValue(4).syncSource)
        assertEquals("fasting", vitals.getValue(4).context)
    }

    @Test
    fun restoresFirstRelease() {
        val d = restore("1.0.1")
        checkBasics(d)
        assertTrue(d.vitals.isEmpty())
    }

    @Test
    fun restoresReleaseThatAddedHealthRecords() = restore("1.0.9").let { checkBasics(it); checkHealth(it) }

    @Test
    fun restoresReleaseThatAddedReminders() {
        val d = restore("1.0.16")
        checkBasics(d); checkHealth(d)
        assertEquals("HbA1c", d.reminders.single().title)
    }

    @Test
    fun restoresLastReleaseBeforeSyncSources() {
        val d = restore("1.0.26")
        checkBasics(d); checkHealth(d)
        assertEquals(1, d.reminders.size)
        assertEquals("medium", d.cycleEntries.single().flow)
    }

    @Test
    fun currentBackupRestoresIdentically() = runBlocking {
        val first = restore("1.0.26").copy(exportedAt = 0)
        val again = BackupCodec.parse(BackupCodec.encode(first, null))!!
        repo.clearAll()
        repo.restore(again)
        assertEquals(first, repo.snapshot(first.settings, "test").copy(exportedAt = 0))
    }

    @Test
    fun encryptedBackupNeedsTheRightPassword() {
        val data = BackupCodec.parse(file("1.0.26"))!!
        val bytes = BackupCodec.encode(data, "s3cret")
        assertTrue(BackupCodec.isEncrypted(bytes))
        assertNull(BackupCodec.parse(bytes))
        assertNull(BackupCodec.decrypt(bytes, "wrong"))
        assertEquals(data, BackupCodec.decrypt(bytes, "s3cret"))
    }

    @Test
    fun unreadableSettingsDoNotBlockHealthRecords() {
        val text = file("1.0.26").decodeToString()
        val unknownTheme = BackupCodec.parse(text.replace("\"DARK\"", "\"SEPIA\"").toByteArray())!!
        assertEquals(ThemeMode.SYSTEM, unknownTheme.settings!!.themeMode)
        assertEquals("Sam", unknownTheme.settings!!.name)
        val broken = BackupCodec.parse(text.replace("\"customFastHours\":16", "\"customFastHours\":\"?\"").toByteArray())!!
        assertNull(broken.settings)
        assertEquals(4, broken.vitals.size)
    }

    @Test
    fun otherFilesAreNotMistakenForAnEmptyBackup() {
        for (text in listOf("{}", "[]", "", "hello", """{"format":"other"}""", """{"weights":[]}""")) {
            assertNull(text, BackupCodec.parse(text.toByteArray()))
        }
    }
}
