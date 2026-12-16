package com.sano.fasting

import android.graphics.Bitmap
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.MealEntity
import com.sano.fasting.data.MeasurementEntity
import com.sano.fasting.data.ThemeMode
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.WeightEntity
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/**
 * Walks through the main screens with realistic sample data and saves screenshots for visual review.
 * Uses UiAutomator (not the Compose test rule) because the live fasting timer never lets Compose go idle.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val device by lazy { UiDevice.getInstance(instrumentation) }
    private val app get() = ApplicationProvider.getApplicationContext<SanoApp>()
    private val dir by lazy { File(app.getExternalFilesDir(null), "screens").apply { mkdirs() } }

    private fun shot(name: String, settle: Long = 1800) {
        Thread.sleep(settle)
        val bmp = instrumentation.uiAutomation.takeScreenshot() ?: return
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tapText(text: String): Boolean {
        val o = device.wait(Until.findObject(By.text(text)), 4000) ?: return false
        o.click(); return true
    }

    private fun tapDesc(desc: String): Boolean {
        val o = device.wait(Until.findObject(By.desc(desc)), 4000) ?: return false
        o.click(); return true
    }

    /** Bottom-bar tabs: the label text is the tappable node; pick the lowest match on screen. */
    private fun tab(label: String): Boolean {
        device.wait(Until.hasObject(By.text(label)), 4000)
        val o = device.findObjects(By.text(label)).maxByOrNull { it.visibleBounds.bottom } ?: return false
        o.click(); Thread.sleep(700); return true
    }

    private fun swipeUp() {
        device.swipe(device.displayWidth / 2, device.displayHeight * 3 / 4, device.displayWidth / 2, device.displayHeight / 4, 30)
    }

    @Test
    fun captureScreens() {
        val c = app.container
        runBlocking {
            c.repository.clearAll()
            c.settings.update { UserSettings(themeMode = ThemeMode.DARK) }
        }

        var scenario = ActivityScenario.launch(MainActivity::class.java)
        shot("01_onboarding_welcome", 3000)
        tapText("Get started"); shot("02_onboarding_plan")
        tapText("Next"); shot("03_onboarding_profile")
        tapText("Next"); shot("04_onboarding_reminders")
        scenario.close()

        seed()

        scenario = ActivityScenario.launch(MainActivity::class.java)
        shot("10_fast_dark", 3000)
        swipeUp(); shot("11_fast_dark_scrolled")
        swipeUp(); shot("12_fast_dark_bottom")
        tab("Journal"); shot("20_journal_dark")
        swipeUp(); shot("21_journal_dark_scrolled")
        tab("Body"); shot("30_body_dark")
        swipeUp(); shot("31_body_dark_scrolled")
        swipeUp(); shot("32_body_dark_bottom")
        tab("Insights"); shot("40_insights_dark")
        swipeUp(); shot("41_insights_dark_scrolled")
        swipeUp(); shot("42_insights_dark_bottom")
        tab("Fast"); Thread.sleep(800)
        if (tapText("End fast")) { shot("13_end_fast_sheet"); device.pressBack(); Thread.sleep(800) }
        if (tapText("16:8")) { shot("14_plan_sheet"); device.pressBack(); Thread.sleep(800) }
        if (tab("Journal") && tapText("Log meal")) { shot("22_meal_sheet"); device.pressBack(); Thread.sleep(800) }
        if (tab("Body") && tapText("Log weight")) { shot("33_weight_sheet"); device.pressBack(); Thread.sleep(800) }
        tab("Fast"); Thread.sleep(600)
        if (tapDesc("Settings")) {
            shot("50_settings_dark"); swipeUp(); shot("51_settings_dark_2"); swipeUp(); shot("52_settings_dark_3"); swipeUp(); shot("53_settings_dark_4")
        }
        scenario.close()

        runBlocking { c.settings.update { it.copy(themeMode = ThemeMode.LIGHT) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        shot("60_fast_light", 3000)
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
        repeat(5) { c.repository.addWater(250, now - it * 600_000L) }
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
