package com.sano.fasting

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onFirst
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.MealEntity
import com.sano.fasting.data.MeasurementEntity
import com.sano.fasting.data.ThemeMode
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.WeightEntity
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/**
 * Walks through the main screens with realistic sample data and saves screenshots for visual review.
 * Run on an emulator; images are written to the app's external files dir under "screens".
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<SanoApp>()
    private val dir by lazy { File(app.getExternalFilesDir(null), "screens").apply { mkdirs() } }

    private fun shot(name: String, settle: Long = 1600) {
        compose.waitForIdle()
        Thread.sleep(settle)
        val bmp = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun click(text: String) = compose.onAllNodesWithText(text).onFirst().performClick()
    private fun tab(label: String) = compose.onNodeWithContentDescription(label).performClick()

    @Test
    fun captureScreens() {
        val c = app.container
        runBlocking {
            c.repository.clearAll()
            c.settings.update { UserSettings(themeMode = ThemeMode.DARK) }
        }

        // Onboarding
        var scenario = ActivityScenario.launch(MainActivity::class.java)
        shot("01_onboarding_welcome", 2500)
        click("Get started"); shot("02_onboarding_plan")
        click("Next"); shot("03_onboarding_profile")
        click("Next"); shot("04_onboarding_reminders")
        scenario.close()

        seed()

        scenario = ActivityScenario.launch(MainActivity::class.java)
        shot("10_fast_dark", 2500)
        runCatching { compose.onNodeWithText("CURRENT STAGE").performClick(); shot("11_stage_detail"); click("Got it") }
        tab("Journal"); shot("20_journal_dark")
        tab("Body"); shot("30_body_dark")
        runCatching { compose.onNodeWithText("Trend").performClick() }
        tab("Insights"); shot("40_insights_dark")
        tab("Fast")
        runCatching { click("End fast"); shot("12_end_fast_sheet"); InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(1); Thread.sleep(800) }
        runCatching { click("16:8"); shot("13_plan_sheet"); InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(1); Thread.sleep(800) }
        compose.onAllNodesWithContentDescription("Settings").onFirst().performClick(); shot("50_settings_dark")
        scenario.close()

        runBlocking { c.settings.update { it.copy(themeMode = ThemeMode.LIGHT) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        shot("60_fast_light", 2500)
        tab("Journal"); shot("61_journal_light")
        tab("Body"); shot("62_body_light")
        tab("Insights"); shot("63_insights_light")
        scenario.close()
    }

    private fun seed() = runBlocking {
        val c = app.container
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val rnd = Random(7)
        val today = LocalDate.now()
        for (d in 28 downTo 1) {
            if (d % 9 == 4) continue
            val start = today.minusDays(d.toLong()).atTime(20, rnd.nextInt(0, 50)).atZone(zone).toInstant().toEpochMilli()
            val hours = if (d % 6 == 2) 13.5 else 16.0 + rnd.nextDouble(0.0, 2.5)
            c.repository.saveFast(
                FastEntity(startTime = start, endTime = start + (hours * 3_600_000).toLong(), targetMinutes = 16 * 60, planId = "16_8", mood = rnd.nextInt(2, 5))
            )
            if (d <= 6) {
                val lunch = today.minusDays(d.toLong() - 1).atTime(12, 30).atZone(zone).toInstant().toEpochMilli()
                c.repository.saveMeal(MealEntity(time = lunch, type = "Lunch", description = "Grilled chicken, quinoa & greens", calories = 620, quality = 1))
                c.repository.saveMeal(MealEntity(time = lunch + 6 * 3_600_000L, type = "Dinner", description = "Salmon, roasted vegetables", calories = 710, quality = 2))
            }
            repeat(rnd.nextInt(5, 11)) { c.repository.addWater(250, start - 6 * 3_600_000L + it * 1_800_000L) }
        }
        c.repository.saveFast(FastEntity(startTime = now - (14 * 60 + 22) * 60_000L, targetMinutes = 16 * 60, planId = "16_8"))
        repeat(5) { c.repository.addWater(250, now - it * 3_600_000L) }
        var kg = 84.6
        for (d in 60 downTo 0 step 3) {
            c.repository.saveWeight(WeightEntity(time = today.minusDays(d.toLong()).atTime(7, 30).atZone(zone).toInstant().toEpochMilli(), kg = kg))
            kg -= rnd.nextDouble(0.05, 0.5)
        }
        listOf(60L, 40L, 20L, 0L).forEachIndexed { i, d ->
            c.repository.saveMeasurement(
                MeasurementEntity(
                    time = today.minusDays(d).atTime(8, 0).atZone(zone).toInstant().toEpochMilli(),
                    waistCm = 94.0 - i * 2.1, hipsCm = 104.0 - i * 1.3, chestCm = 102.0 - i, armCm = 33.5 - i * 0.3,
                    thighCm = 60.0 - i * 0.6, neckCm = 39.0 - i * 0.2, bodyFatPct = 26.0 - i * 1.1,
                )
            )
        }
        c.settings.update {
            it.copy(onboardingDone = true, name = "Alex", heightCm = 178.0, startWeightKg = 84.6, goalWeightKg = 76.0, planId = "16_8")
        }
    }
}
