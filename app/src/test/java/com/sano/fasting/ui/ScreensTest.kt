package com.sano.fasting.ui

import android.app.Application
import android.app.AlarmManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import kotlinx.coroutines.flow.first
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

    /** Opening a page must show that page and must not set off any of its rows. */
    private fun assertOpened(row: String) {
        val title = when (row) { "Weight and measurements" -> "Weight"; "Connected devices and apps" -> "Connected devices"; "Settings and backup" -> "Settings"; else -> row }
        rule.onAllNodesWithText(title).onFirst().assertExists()
        rule.onAllNodesWithContentDescription("Back").onFirst().assertExists()
        rule.onAllNodes(isDialog()).assertCountEquals(0)
        assertEquals(null, org.robolectric.Shadows.shadowOf(activity).nextStartedActivity)
    }

    private fun back() { activity.onBackPressedDispatcher.onBackPressed(); settle() }

    @Test
    @Config(qualifiers = "w400dp-h2100dp-xhdpi")
    fun fourTabsOpenAndLookRight() {
        open(ready.copy(trackedAreas = HealthArea.entries.map { it.key }))
        shot("today_light")
        for ((tab, name) in listOf("Medicines" to "medicines", "Health" to "health", "More" to "more")) { tap(tab, last = true); shot("${name}_light") }
    }

    @Test
    @Config(qualifiers = "w400dp-h1500dp-xhdpi")
    fun pagesUnderMoreOpen() {
        open(ready)
        for ((row, name) in listOf("Emergency card" to "emergency", "Weekly summary" to "summary", "Weight and measurements" to "body", "Meals and daily log" to "journal", "Insights" to "trends", "Fasting" to "fasting",
            "What I track" to "tracking", "Share my progress" to "share", "Connected devices and apps" to "connected", "Settings and backup" to "settings")) {
            tap("More", last = true); tap(row); assertOpened(row); shot("${name}_light"); back()
        }
    }

    @Test
    @Config(qualifiers = "w400dp-h1500dp-xhdpi")
    fun carePagesOpen() {
        open(ready)
        for ((topic, name) in listOf("Women" to "women", "Men" to "men", "Older adults" to "senior")) {
            tap("Health", last = true); tap(com.sano.fasting.domain.CareTopic.entries.first { it.key == name }.title); shot("care_$name"); back()
        }
    }

    @Test
    @Config(qualifiers = "w400dp-h2100dp-night-xhdpi")
    fun darkScreens() {
        open(ready.copy(themeMode = ThemeMode.DARK, trackedAreas = HealthArea.entries.map { it.key }))
        shot("today_dark"); tap("Medicines", last = true); shot("medicines_dark"); tap("Health", last = true); shot("health_dark"); tap("More", last = true); shot("more_dark")
        for ((row, name) in listOf("Emergency card" to "emergency", "Insights" to "trends", "Fasting" to "fasting", "Connected devices and apps" to "connected", "Settings and backup" to "settings")) {
            tap("More", last = true); tap(row); assertOpened(row); shot("${name}_dark"); back()
        }
        for (t in com.sano.fasting.domain.CareTopic.entries) { tap("Health", last = true); tap(t.title); shot("care_${t.key}_dark"); back() }
    }

    @Test
    @Config(qualifiers = "w360dp-h2100dp-xhdpi")
    fun simpleModeWithTheLargestSystemText() {
        RuntimeEnvironment.setFontScale(1.5f)
        open(ready.copy(simpleMode = true))
        shot("today_simple_large"); tap("Medicines", last = true); shot("medicines_simple_large"); tap("Health", last = true); shot("health_simple_large"); tap("More", last = true); shot("more_simple_large")
    }

    @Test
    fun simpleModeAtNormalText() { open(ready.copy(simpleMode = true)); shot("today_simple") }

    @Test
    fun setupAsksOneThingAtATimeAndSavesTheAnswers() {
        open(UserSettings(themeMode = ThemeMode.LIGHT), medicines = false)
        var n = 0
        fun step(answer: String? = null, next: Boolean = answer == null) {
            shot("wizard_%02d".format(n++))
            if (answer != null) tap(answer)
            if (next) tap("Next", last = true)
        }
        shot("wizard_00"); n = 1; tap("Let's begin")
        step("Me"); step(); shot("wizard_born"); tap("1960s"); step("1964", next = true); step("Women's health"); step("Periods and hygiene", next = true); step("1 week ago"); step()
        step(); step(); step("Diabetes", next = true); step("No known allergies"); step("No")
        step("Every day"); step("3 times a week"); step("110 mg/dL"); step("3"); step("Every 6 months"); step("6 to 12 months ago")
        step(); step()
        shot("wizard_%02d".format(n++)); tap("Skip")
        shot("wizard_%02d".format(n)); tap("Open VitaSync"); settle(); shot("wizard_after")

        assertEquals(1964, runBlocking { c.repository.getProfile() }!!.birthYear)
        val p = runBlocking { c.repository.getProfile() }!!
        assertEquals(listOf(7, 3, 3), listOf(p.bpPerWeek, p.sugarPerWeek, p.workoutsPerWeek))
        assertEquals("half_yearly", p.doctorVisits)
        assertEquals("diabetes", p.conditions)
        val s = runBlocking { c.settings.current() }
        assertTrue(s.onboardingDone)
        assertEquals(165.0, s.heightCm!!, 0.0)
        assertEquals("None known", runBlocking { c.repository.emergencyCard.first() }!!.allergies)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun setupFitsASmallPhone() { open(UserSettings(), medicines = false); shot("wizard_small_0"); tap("Let's begin"); shot("wizard_small_1"); tap("Skip"); tap("Skip"); shot("wizard_small_3"); repeat(3) { tap("Skip") }; shot("wizard_small_6") }

    @Test
    @Config(qualifiers = "w400dp-h850dp-night-xhdpi")
    fun setupInTheDark() { open(UserSettings(themeMode = ThemeMode.DARK), medicines = false); shot("wizard_dark_0"); tap("Let's begin"); shot("wizard_dark_1"); repeat(6) { tap("Skip") }; shot("wizard_dark_7") }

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
    @Config(qualifiers = "w400dp-h1500dp-xhdpi") // Room for Add a reading above the doses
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
            ShareItem("steps", "Steps today", "8,204"), ShareItem("steps_week", "Steps in the last 7 days", "52,310", "7,472 a day on average"),
            ShareItem("water", "Water today", "1.8 L", "Goal 2.5 L"), ShareItem("bp", "Blood pressure", "134/84 mmHg", "Today"),
        ))
        assertEquals(ShareCard.WIDTH, bmp.width)
        System.getenv("SCREENS_DIR")?.let { save(it, "share_picture", bmp) }
    }

    @Test
    @Config(qualifiers = "w400dp-h2400dp-xhdpi")
    fun periodTrackerHiddenForMenUntilSwitchedOnForSomeoneElse() {
        runBlocking { c.repository.saveProfile(com.sano.fasting.data.HealthProfileEntity(sex = "male", birthYear = 1980, completedAt = 1)) }
        open(ready.copy(trackedAreas = HealthArea.entries.map { it.key }))
        tap("Health", last = true)
        rule.onAllNodesWithText("Period and cycle").assertCountEquals(0)
        rule.onAllNodesWithText("Add a reading").onFirst().assertExists()

        runBlocking { c.settings.update { it.copy(cycleForOther = true, cycleOtherName = "Sara", cycleOtherAge = 32) } }
        settle()
        rule.onAllNodesWithText("Period and cycle").onFirst().assertExists()
    }
}
