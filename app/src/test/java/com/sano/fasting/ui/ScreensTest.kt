package com.sano.fasting.ui

import android.app.Application
import android.app.AlarmManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onFirst
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sano.fasting.AppContainer
import com.sano.fasting.data.EmergencyCardEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.SanoDatabase
import com.sano.fasting.data.ThemeMode
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.ui.share.ShareCard
import com.sano.fasting.ui.share.ShareItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalTime

/** Runs the real screens on an in-memory database. Set SCREENS_DIR to also save pictures of them. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w400dp-h850dp-xhdpi")
class ScreensTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val c = AppContainer(context) { ctx, _ -> Room.inMemoryDatabaseBuilder(ctx, SanoDatabase::class.java).allowMainThreadQueries().build() }
    private lateinit var activity: FragmentActivity
    private lateinit var vm: SanoViewModel

    private fun open(settings: UserSettings, medicines: Boolean = true) {
        runBlocking {
            c.settings.update { settings.copy(autoCheckUpdates = false) }
            if (medicines) {
                val now = LocalTime.now().let { it.hour * 60 + it.minute }
                c.repository.saveMed(MedicationEntity(name = "Metformin", dose = "500 mg", purpose = "Diabetes", instructions = "With food", times = "${(now - 5).coerceAtLeast(0)}", createdAt = 0))
                c.repository.saveMed(MedicationEntity(name = "Amlodipine", dose = "5 mg", purpose = "Blood pressure", times = "${(now - 90).coerceAtLeast(0)}", createdAt = 0))
                c.repository.saveMed(MedicationEntity(name = "Atorvastatin", dose = "10 mg", instructions = "At bedtime", times = "1439", createdAt = 0))
                val t = System.currentTimeMillis()
                c.repository.saveVital(VitalEntity(time = t - 3_600_000, type = "bp", value = 134.0, value2 = 84.0, value3 = 72.0))
                c.repository.saveVital(VitalEntity(time = t - 90_000_000, type = "glucose", value = 118.0, context = "fasting"))
                c.repository.saveWeight(WeightEntity(time = t - 200_000_000, kg = 71.4))
                c.repository.saveEmergencyCard(EmergencyCardEntity(name = "Test Person", bloodGroup = "B+", allergies = "Penicillin", conditions = "Diabetes, high blood pressure", contactName = "Daughter", contactPhone = "555 0100"))
            }
        }
        vm = SanoViewModel(c)
        rule.mainClock.autoAdvance = false
        activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        activity.setContent { SanoRoot(vm, locked = false, onUnlock = {}, pendingAction = null, consumeAction = {}) }
        settle()
    }

    private fun settle() = repeat(12) {
        Thread.sleep(25)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        rule.mainClock.advanceTimeBy(200)
    }

    private fun shot(name: String) {
        val dir = System.getenv("SCREENS_DIR") ?: return
        val v = activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        save(dir, name, bmp)
    }

    private fun save(dir: String, name: String, bmp: Bitmap) =
        File(dir).apply { mkdirs() }.resolve("$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun tap(text: String, last: Boolean = false) {
        rule.onAllNodesWithText(text).let { if (last) it.onLast() else it.onFirst() }.performClick()
        settle()
    }

    private val ready = UserSettings(onboardingDone = true, healthSetupDone = true, name = "Asha", themeMode = ThemeMode.LIGHT)

    @Test
    @Config(qualifiers = "w400dp-h1900dp-xhdpi")
    fun fourTabsOpenAndLookRight() {
        open(ready)
        shot("today_light")
        for ((tab, name) in listOf("Medicines" to "medicines", "Health" to "health", "More" to "more")) { tap(tab, last = true); shot("${name}_light") }
        for ((row, name) in listOf("Emergency card" to "emergency", "Share my progress" to "share", "Weight and measurements" to "body", "Trends" to "trends", "Fasting" to "fasting", "Connected devices and apps" to "connected", "Settings and backup" to "settings")) {
            tap("More", last = true); tap(row); shot("${name}_light")
            activity.onBackPressedDispatcher.onBackPressed(); settle()
        }
    }

    @Test
    @Config(qualifiers = "w400dp-h1900dp-night-xhdpi")
    fun darkScreens() {
        open(ready.copy(themeMode = ThemeMode.DARK, trackedAreas = HealthArea.entries.map { it.key }))
        shot("today_dark"); tap("Medicines", last = true); shot("medicines_dark"); tap("Health", last = true); shot("health_dark"); tap("More", last = true); shot("more_dark")
    }

    @Test
    @Config(qualifiers = "w360dp-h1900dp-xhdpi")
    fun simpleModeWithTheLargestSystemText() {
        RuntimeEnvironment.setFontScale(1.5f)
        open(ready.copy(simpleMode = true))
        shot("today_simple_large"); tap("Medicines", last = true); shot("medicines_simple_large"); tap("More", last = true); shot("more_simple_large")
        tap("Emergency card"); shot("emergency_simple_large")
    }

    @Test
    fun simpleModeAtNormalText() { open(ready.copy(simpleMode = true)); shot("today_simple") }

    @Test
    fun firstStart() { open(UserSettings(), medicines = false); shot("onboarding_1"); tap("Get started"); shot("onboarding_2") }

    @Test
    fun emptyHome() { open(ready, medicines = false); shot("today_empty"); rule.onNodeWithText("Add your first medicine").assertExists() }

    @Test
    fun fastingAsksTheSafetyQuestionAndStaysOffUnlessCleared() {
        open(ready)
        vm.startFast(); settle()
        rule.onNodeWithText("Check before you fast").assertExists()
        tap("Yes, or I'm not sure"); rule.onNodeWithText("Talk to your doctor first").assertExists()
        tap("Keep fasting off")
        assertNull(runBlocking { c.repository.getActiveFast() })

        vm.startFast(); settle(); tap("No, none of these")
        assertNotNull(runBlocking { c.repository.getActiveFast() })
        vm.toggleFast(); settle()
        assertNull("ending is never blocked", runBlocking { c.repository.getActiveFast() })
    }

    @Test
    fun takingAllCanBeUndoneAndLaterRemindsInTenMinutes() {
        open(ready)
        val today = java.time.LocalDate.now().toEpochDay()
        tap("All 2 taken")
        assertEquals(2, runBlocking { c.repository.medLogsFor(today) }.count { it.taken })
        tap("Undo", last = true)
        assertEquals(0, runBlocking { c.repository.medLogsFor(today) }.size)

        val before = System.currentTimeMillis()
        tap("In 10 min")
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.map { it.triggerAtMs }
        assertTrue("$alarms", alarms.any { it in before + 1..before + 601_000 })
    }

    @Test
    fun sharePictureIsDrawn() {
        val bmp = ShareCard.draw(context, "My health", "10 Mar", listOf(
            ShareItem("steps", "Steps today", "8,204"), ShareItem("w", "Steps in the last 7 days", "52,310", "7,472 a day on average"),
            ShareItem("water", "Water today", "1.8 L", "Goal 2.5 L"), ShareItem("bp", "Blood pressure", "134/84 mmHg", "Today"),
        ))
        assertEquals(ShareCard.WIDTH, bmp.width)
        System.getenv("SCREENS_DIR")?.let { save(it, "share_picture", bmp) }
    }
}
