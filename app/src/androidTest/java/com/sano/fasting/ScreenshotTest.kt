package com.sano.fasting

import android.graphics.Bitmap
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.MealEntity
import com.sano.fasting.data.MeasurementEntity
import com.sano.fasting.data.ThemeMode
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReminderEntity
import com.sano.fasting.data.ReportEntity
import com.sano.fasting.data.ReportFileEntity
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.domain.LabCatalog
import com.sano.fasting.domain.ReportCategories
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

    private fun dismissSystemDialogs(): Boolean = runCatching {
        val wait = device.findObject(By.text("Wait")) ?: return@runCatching false
        wait.click()
        true
    }.getOrDefault(false)

    private fun shot(name: String, settle: Long = 1800) {
        if (dismissSystemDialogs()) Thread.sleep(400)
        Thread.sleep(settle)
        if (dismissSystemDialogs()) Thread.sleep(400)
        val bmp = instrumentation.uiAutomation.takeScreenshot() ?: return
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun dump(name: String) {
        runCatching { device.dumpWindowHierarchy(File(dir, "$name.xml")) }
    }

    private fun retryTap(action: () -> Boolean): Boolean {
        repeat(3) {
            if (action()) return true
            dismissSystemDialogs()
            Thread.sleep(500)
        }
        return false
    }

    /** UI objects can go stale while lists animate, so look the node up again and retry. */
    private fun tapText(text: String): Boolean = retryTap {
        runCatching {
            val o = device.wait(Until.findObject(By.text(text)), 4000) ?: return@runCatching false
            o.click()
            true
        }.getOrDefault(false)
    }

    private fun tapDesc(desc: String): Boolean = retryTap {
        runCatching {
            val o = device.wait(Until.findObject(By.desc(desc)), 4000) ?: return@runCatching false
            o.click()
            true
        }.getOrDefault(false)
    }

    /** Bottom-bar tabs: the label text is the tappable node; pick the lowest match on screen. */
    private fun tab(label: String): Boolean = retryTap {
        device.wait(Until.hasObject(By.text(label)), 4000)
        val ok = runCatching { device.findObjects(By.text(label)).maxByOrNull { it.visibleBounds.bottom }?.click() != null }.getOrDefault(false)
        if (ok) Thread.sleep(700)
        ok
    }

    /** Taps the lowest on-screen match (e.g. a card below a chip with the same label). */
    private fun tapLowest(text: String): Boolean = retryTap {
        device.wait(Until.hasObject(By.text(text)), 4000)
        val ok = runCatching { device.findObjects(By.text(text)).maxByOrNull { it.visibleBounds.bottom }?.click() != null }.getOrDefault(false)
        if (ok) Thread.sleep(900)
        ok
    }

    private fun more(row: String): Boolean = tab("More") && tapText(row)

    private fun swipeUp() {
        device.swipe(device.displayWidth / 2, device.displayHeight * 3 / 4, device.displayWidth / 2, device.displayHeight / 4, 30)
    }

    @Test
    fun captureScreens() {
        Configurator.getInstance().waitForIdleTimeout = 350L
        Configurator.getInstance().waitForSelectorTimeout = 2500L
        dismissSystemDialogs()
        val c = app.container
        runBlocking {
            c.repository.clearAll()
            c.settings.update { UserSettings(themeMode = ThemeMode.DARK) }
        }

        var scenario = ActivityScenario.launch(MainActivity::class.java)
        shot("01_onboarding_welcome", 3000)
        tapText("Get started"); shot("02_onboarding_plan")
        tapText("Continue"); shot("03_onboarding_profile")
        tapText("Continue"); shot("04_onboarding_reminders")
        scenario.close()

        seed()

        scenario = ActivityScenario.launch(MainActivity::class.java)
        // The health profile wizard opens by itself the first time.
        shot("05_setup_picker", 3500)
        swipeUp(); shot("06_setup_picker_2")
        retryTap { runCatching { device.wait(Until.findObject(By.textStartsWith("Continue ·")), 4000)!!.click(); true }.getOrDefault(false) }
        for (i in 1..14) {
            if (device.wait(Until.hasObject(By.text("Let's go")), 1500)) break
            if (i <= 3) shot("08_setup_q$i")
            if (!tapText("Skip")) break
        }
        shot("09_setup_done", 1200); dump("d_setup_done")
        tapText("Let's go")
        shot("10_today_dark", 3000)
        swipeUp(); shot("11_today_dark_scrolled")
        swipeUp(); shot("12_today_dark_bottom")
        tab("Medicines"); shot("20_meds_dark")
        swipeUp(); shot("21_meds_dark_scrolled")
        if (tapText("Reminders (4)")) { shot("22_reminders_dark") }
        more("Weight and measurements"); shot("30_body_dark")
        swipeUp(); shot("31_body_dark_scrolled")
        swipeUp(); shot("32_body_dark_bottom")
        device.pressBack(); more("Insights"); shot("40_insights_dark")
        swipeUp(); shot("41_insights_dark_scrolled")
        swipeUp(); shot("42_insights_dark_bottom")
        device.pressBack(); tab("Today"); Thread.sleep(800); dump("d_today")
        if (tapText("Add a reading")) { shot("13_reading_sheet"); device.pressBack(); Thread.sleep(800) }
        if (more("Weight and measurements") && tapText("Log weight")) { shot("33_weight_sheet"); device.pressBack(); Thread.sleep(800) }
        device.pressBack()
        tab("Health"); shot("25_health_dark", 3500)
        swipeUp(); shot("26_health_dark_2")
        swipeUp(); shot("27_health_dark_3")
        swipeUp(); shot("28_health_dark_4")
        if (tapText("TSH")) { shot("29_lab_tsh", 3000); device.pressBack(); Thread.sleep(800) }
        swipeUp()
        if (tapText("Annual check-up")) { shot("35_report", 3500); swipeUp(); shot("36_report_2", 2500); device.pressBack(); Thread.sleep(800) }
        tab("Health"); Thread.sleep(500)
        repeat(4) { device.swipe(device.displayWidth / 2, device.displayHeight / 4, device.displayWidth / 2, device.displayHeight * 3 / 4, 20) }
        if (tapLowest("Blood pressure")) { shot("37_vital_bp", 3000); device.pressBack(); Thread.sleep(800) }
        if (tapText("Glucose")) { Thread.sleep(1500); dump("d_glucose"); shot("38_glucose_sheet"); device.pressBack(); Thread.sleep(800) }
        if (tapText("Log full check-up")) { shot("39_checkup_sheet"); device.pressBack(); Thread.sleep(800) }
        if (more("Settings and backup")) {
            shot("50_settings_dark"); swipeUp(); shot("51_settings_dark_2"); swipeUp(); shot("52_settings_dark_3"); swipeUp(); shot("53_settings_dark_4")
        }
        scenario.close()

        runBlocking { c.settings.update { it.copy(themeMode = ThemeMode.LIGHT) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        shot("60_today_light", 3000)
        tab("Medicines"); shot("61_meds_light")
        tab("More"); shot("62_more_light")
        tab("Health"); shot("64_health_light")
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
        seedHealth()
        c.settings.update {
            it.copy(onboardingDone = true, name = "Alex", heightCm = 178.0, startWeightKg = 84.6, goalWeightKg = 76.0, planId = "16_8")
        }
    }

    private suspend fun seedHealth() {
        val c = app.container
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        fun at(daysAgo: Long, h: Int, m: Int = 0) = today.minusDays(daysAgo).atTime(h, m).atZone(zone).toInstant().toEpochMilli()
        val rnd = Random(11)
        for (d in 30L downTo 0L step 2) {
            val f = (30 - d) / 30.0
            c.repository.saveVital(VitalEntity(time = at(d, 7, 40), type = "bp", value = (134 - 14 * f + rnd.nextInt(-3, 4)).toInt().toDouble(),
                value2 = (86 - 9 * f + rnd.nextInt(-2, 3)).toInt().toDouble(), value3 = (74 - 6 * f).toInt().toDouble()))
            c.repository.saveVital(VitalEntity(time = at(d, 7, 10), type = "glucose", value = 108 - 14 * f + rnd.nextInt(-4, 5), context = "fasting"))
            if (d % 4 == 0L) c.repository.saveVital(VitalEntity(time = at(d, 14, 30), type = "glucose", value = 152 - 22 * f + rnd.nextInt(-6, 7), context = "after_meal"))
            if (d % 6 == 0L) c.repository.saveVital(VitalEntity(time = at(d, 8, 0), type = "ketones", value = 0.6 + f * 0.9 + rnd.nextDouble(0.0, 0.3)))
        }
        c.repository.saveVital(VitalEntity(time = at(1, 8, 0), type = "heart_rate", value = 64.0))
        c.repository.saveVital(VitalEntity(time = at(1, 8, 0), type = "spo2", value = 98.0))
        c.repository.saveVital(VitalEntity(time = at(9, 21, 0), type = "temperature", value = 36.7))

        fun labs(vararg pairs: Pair<String, Double>) = pairs.map { (k, v) ->
            val m = LabCatalog.of(k)!!
            LabResultEntity(time = 0, marker = k, name = m.name, value = v, unit = m.unit)
        }
        c.repository.saveReport(
            ReportEntity(time = at(330, 9), title = "Annual check-up 2025", category = ReportCategories.CHECKUP, provider = "City Diagnostics"),
            emptyList(),
            labs("hba1c" to 6.1, "fbs" to 112.0, "tsh" to 5.6, "ft4" to 0.9, "chol" to 228.0, "ldl" to 148.0, "hdl" to 41.0, "trig" to 190.0, "vit_d" to 14.0, "hb" to 13.6),
        )
        val pdfId = java.util.UUID.randomUUID().toString()
        c.reportStore.write(pdfId, samplePdf())
        c.repository.saveReport(
            ReportEntity(time = at(150, 9), title = "Annual check-up", category = ReportCategories.CHECKUP, provider = "City Diagnostics",
                note = "Doctor advised: continue 16:8, start vitamin D3, recheck thyroid in 3 months."),
            listOf(ReportFileEntity(reportId = 0, fileId = pdfId, name = "annual-checkup.pdf", mime = "application/pdf", size = 48_000)),
            labs(
                "hba1c" to 5.8, "fbs" to 101.0, "insulin" to 11.2, "tsh" to 4.8, "ft4" to 1.1, "ft3" to 3.0,
                "chol" to 205.0, "ldl" to 128.0, "hdl" to 46.0, "trig" to 158.0, "creatinine" to 0.92, "egfr" to 98.0, "uric_acid" to 6.1,
                "alt" to 41.0, "ast" to 29.0, "hb" to 14.2, "wbc" to 6.4, "platelets" to 245.0, "vit_d" to 21.0, "vit_b12" to 385.0, "crp" to 2.1,
            ),
        )
        c.repository.saveReport(
            ReportEntity(time = at(35, 9), title = "Thyroid follow-up", category = "Blood test", provider = "City Diagnostics"),
            emptyList(), labs("tsh" to 3.2, "ft4" to 1.2),
        )
        c.repository.saveReport(ReportEntity(time = at(200, 11), title = "Ultrasound abdomen", category = "Imaging / scan", provider = "Sunrise Hospital"), emptyList(), emptyList())

        val created = at(20, 6)
        val levo = c.repository.saveMed(MedicationEntity(name = "Levothyroxine", dose = "50 mcg", purpose = "Thyroid", times = "420", instructions = "Empty stomach", createdAt = created))
        val metformin = c.repository.saveMed(MedicationEntity(name = "Metformin", dose = "500 mg", purpose = "Diabetes", times = "510,1200", instructions = "With food", createdAt = created))
        c.repository.saveMed(MedicationEntity(name = "Vitamin D3", dose = "2000 IU", purpose = "Vitamin / supplement", times = "780", instructions = "With lunch", createdAt = created))
        c.repository.saveMed(MedicationEntity(name = "Rosuvastatin", dose = "10 mg", purpose = "Cholesterol", times = "1320", instructions = "At bedtime", createdAt = created))
        c.repository.saveReminder(ReminderEntity(title = "Blood pressure check", kind = "vital", frequency = "daily", minuteOfDay = 8 * 60 + 30))
        c.repository.saveReminder(ReminderEntity(title = "Weekly weigh-in", kind = "habit", frequency = "weekly", minuteOfDay = 7 * 60 + 30, daysOfWeek = "1,4"))
        c.repository.saveReminder(ReminderEntity(title = "HbA1c blood test", kind = "test", frequency = "monthly", minuteOfDay = 9 * 60, dayOfMonth = 15))
        c.repository.saveReminder(ReminderEntity(title = "Annual full-body check-up", kind = "test", frequency = "yearly", minuteOfDay = 10 * 60, dayOfMonth = 10, monthOfYear = 1))
        for (d in 7L downTo 1L) {
            val day = today.minusDays(d).toEpochDay()
            c.repository.setDose(levo, day, 390, true)
            c.repository.setDose(metformin, day, 480, d != 3L)
            c.repository.setDose(metformin, day, 1200, true)
        }
        c.repository.setDose(levo, today.toEpochDay(), 390, true)
    }

    private fun samplePdf(): ByteArray {
        val doc = android.graphics.pdf.PdfDocument()
        val paint = android.graphics.Paint().apply { textSize = 14f; isAntiAlias = true }
        val bold = android.graphics.Paint(paint).apply { textSize = 22f; isFakeBoldText = true }
        val rows = listOf("HbA1c" to "5.8 %", "Fasting glucose" to "101 mg/dL", "TSH" to "4.80 mIU/L", "Free T4" to "1.10 ng/dL",
            "Total cholesterol" to "205 mg/dL", "LDL" to "128 mg/dL", "HDL" to "46 mg/dL", "Triglycerides" to "158 mg/dL",
            "Creatinine" to "0.92 mg/dL", "ALT" to "41 U/L", "Haemoglobin" to "14.2 g/dL", "Vitamin D" to "21 ng/mL")
        for (p in 1..2) {
            val page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, p).create())
            val cv = page.canvas
            cv.drawText("City Diagnostics — Health Check Report", 40f, 60f, bold)
            cv.drawText("Patient: Alex · Page $p of 2", 40f, 90f, paint)
            rows.drop((p - 1) * 6).take(6).forEachIndexed { i, (k, v) ->
                cv.drawText(k, 40f, 140f + i * 30, paint); cv.drawText(v, 360f, 140f + i * 30, paint)
            }
            doc.finishPage(page)
        }
        val out = java.io.ByteArrayOutputStream(); doc.writeTo(out); doc.close()
        return out.toByteArray()
    }
}
