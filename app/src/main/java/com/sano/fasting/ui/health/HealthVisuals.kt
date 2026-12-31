package com.sano.fasting.ui.health

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.domain.Assessment
import com.sano.fasting.domain.GlucoseContext
import com.sano.fasting.domain.GlucoseUnit
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.HeartRateContext
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.Level
import com.sano.fasting.domain.ReportCategories
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.theme.Hue

object HealthVisuals {
    /** Accent colour for a tracked area. */
    fun areaColor(area: com.sano.fasting.domain.HealthArea): Color = when (area) {
        com.sano.fasting.domain.HealthArea.FASTING -> Hue.FASTING.tint
        com.sano.fasting.domain.HealthArea.MEALS -> Hue.FOOD.tint
        com.sano.fasting.domain.HealthArea.WATER -> Hue.WATER.tint
        com.sano.fasting.domain.HealthArea.SLEEP -> Hue.FASTING.tint
        com.sano.fasting.domain.HealthArea.WEIGHT -> Hue.BODY.tint
        com.sano.fasting.domain.HealthArea.MEASUREMENTS -> Hue.BODY.tint
        com.sano.fasting.domain.HealthArea.BLOOD_PRESSURE -> Hue.HEART.tint
        com.sano.fasting.domain.HealthArea.GLUCOSE -> Hue.SUGAR.tint
        com.sano.fasting.domain.HealthArea.VITALS -> Hue.HEART.tint
        com.sano.fasting.domain.HealthArea.KETONES -> Hue.LABS.tint
        com.sano.fasting.domain.HealthArea.THYROID -> Hue.LABS.tint
        com.sano.fasting.domain.HealthArea.CHOLESTEROL -> Hue.LABS.tint
        com.sano.fasting.domain.HealthArea.ORGANS -> Hue.LABS.tint
        com.sano.fasting.domain.HealthArea.VITAMINS -> Hue.FOOD.tint
        com.sano.fasting.domain.HealthArea.CYCLE -> Hue.WOMEN.tint
        com.sano.fasting.domain.HealthArea.MEDICINES -> Hue.MEDICINES.tint
        com.sano.fasting.domain.HealthArea.CHECKUPS -> Hue.LABS.tint
    }

    fun areaIcon(area: com.sano.fasting.domain.HealthArea): ImageVector = when (area) {
        com.sano.fasting.domain.HealthArea.FASTING -> Icons.Rounded.Timer
        com.sano.fasting.domain.HealthArea.MEALS -> Icons.Rounded.Restaurant
        com.sano.fasting.domain.HealthArea.WATER -> Icons.Rounded.WaterDrop
        com.sano.fasting.domain.HealthArea.SLEEP -> Icons.Rounded.NightsStay
        com.sano.fasting.domain.HealthArea.WEIGHT -> Icons.Rounded.MonitorWeight
        com.sano.fasting.domain.HealthArea.MEASUREMENTS -> Icons.Rounded.Straighten
        com.sano.fasting.domain.HealthArea.BLOOD_PRESSURE -> Icons.Rounded.MonitorHeart
        com.sano.fasting.domain.HealthArea.GLUCOSE -> Icons.Rounded.Bloodtype
        com.sano.fasting.domain.HealthArea.VITALS -> Icons.Rounded.Favorite
        com.sano.fasting.domain.HealthArea.KETONES -> Icons.Rounded.Bolt
        com.sano.fasting.domain.HealthArea.THYROID -> Icons.Rounded.Biotech
        com.sano.fasting.domain.HealthArea.CHOLESTEROL -> Icons.Rounded.Favorite
        com.sano.fasting.domain.HealthArea.ORGANS -> Icons.Rounded.Science
        com.sano.fasting.domain.HealthArea.VITAMINS -> Icons.Rounded.WbSunny
        com.sano.fasting.domain.HealthArea.CYCLE -> Icons.Rounded.CalendarMonth
        com.sano.fasting.domain.HealthArea.MEDICINES -> Icons.Rounded.Medication
        com.sano.fasting.domain.HealthArea.CHECKUPS -> Icons.Rounded.EventAvailable
    }

    val Critical = Hue.EMERGENCY.tint

    fun levelColor(level: Level): Color = when (level) {
        Level.LOW -> Hue.WATER.tint
        Level.NORMAL -> Hue.STEPS.tint
        Level.BORDERLINE -> Hue.MEDICINES.tint
        Level.HIGH -> Hue.FOOD.tint
        Level.CRITICAL -> Hue.EMERGENCY.tint
    }

    fun vitalIcon(t: VitalType): ImageVector = when (t) {
        VitalType.BLOOD_PRESSURE -> Icons.Rounded.MonitorHeart
        VitalType.GLUCOSE -> Icons.Rounded.Bloodtype
        VitalType.HEART_RATE -> Icons.Rounded.Favorite
        VitalType.SPO2 -> Icons.Rounded.Air
        VitalType.KETONES -> Icons.Rounded.Bolt
        VitalType.TEMPERATURE -> Icons.Rounded.Thermostat
    }

    /** Name of the app's own drawing for a reading. */
    fun vitalDrawing(t: VitalType): String = when (t) {
        VitalType.BLOOD_PRESSURE -> "heart_pressure"; VitalType.GLUCOSE -> "blood_sugar"; VitalType.HEART_RATE -> "pulse"
        VitalType.SPO2 -> "oxygen"; VitalType.KETONES -> "lab"; VitalType.TEMPERATURE -> "temperature"
    }

    fun vitalHue(t: VitalType): Hue = Hue.of(vitalColor(t))!!

    fun groupDrawing(g: LabGroup): String = when (g) {
        LabGroup.DIABETES -> "blood_sugar"; LabGroup.THYROID -> "thyroid"; LabGroup.KIDNEY -> "kidney"; LabGroup.LIVER -> "liver"
        LabGroup.VITAMINS -> "vitamins"; LabGroup.LIPIDS -> "pulse"; else -> "lab"
    }

    fun vitalColor(t: VitalType): Color = when (t) {
        VitalType.BLOOD_PRESSURE -> Hue.HEART.tint
        VitalType.GLUCOSE -> Hue.SUGAR.tint
        VitalType.HEART_RATE -> Hue.HEART.tint
        VitalType.SPO2 -> Hue.WATER.tint
        VitalType.KETONES -> Hue.LABS.tint
        VitalType.TEMPERATURE -> Hue.FOOD.tint
    }

    fun groupIcon(g: LabGroup): ImageVector = when (g) {
        LabGroup.DIABETES -> Icons.Rounded.Opacity
        LabGroup.THYROID -> Icons.Rounded.Biotech
        LabGroup.LIPIDS -> Icons.Rounded.Favorite
        LabGroup.KIDNEY -> Icons.Rounded.WaterDrop
        LabGroup.LIVER -> Icons.Rounded.Spa
        LabGroup.BLOOD -> Icons.Rounded.Bloodtype
        LabGroup.VITAMINS -> Icons.Rounded.WbSunny
        LabGroup.INFLAMMATION -> Icons.Rounded.Whatshot
        LabGroup.OTHER -> Icons.Rounded.Science
    }

    fun groupColor(g: LabGroup): Color = when (g) {
        LabGroup.DIABETES -> Hue.SUGAR.tint
        LabGroup.THYROID -> Hue.LABS.tint
        LabGroup.LIPIDS -> Hue.HEART.tint
        LabGroup.KIDNEY -> Hue.LABS.tint
        LabGroup.LIVER -> Hue.LABS.tint
        LabGroup.BLOOD -> Hue.HEART.tint
        LabGroup.VITAMINS -> Hue.FOOD.tint
        LabGroup.INFLAMMATION -> Hue.FOOD.tint
        LabGroup.OTHER -> Hue.LABS.tint
    }

    fun categoryIcon(category: String): ImageVector = when (category) {
        ReportCategories.CHECKUP -> Icons.Rounded.HealthAndSafety
        "Blood test", "Urine test" -> Icons.Rounded.Science
        "Imaging / scan" -> Icons.Rounded.Image
        "ECG / heart" -> Icons.Rounded.MonitorHeart
        "Prescription", "Doctor's notes" -> Icons.Rounded.MedicalServices
        "Vaccination" -> Icons.Rounded.Vaccines
        else -> Icons.Rounded.Description
    }

    /** Whether a reading belongs in averages, trends and "latest" tiles: every vital except non-resting heart rate. */
    fun isComparable(v: VitalEntity): Boolean = v.type != VitalType.HEART_RATE.key || HeartRateContext.isResting(v.context)

    /** Main display value of a reading, without unit. */
    fun value(v: VitalEntity, units: UnitSystem, gu: GlucoseUnit): String = when (VitalType.of(v.type)) {
        VitalType.BLOOD_PRESSURE -> "${v.value.toInt()}/${v.value2?.toInt() ?: "–"}"
        VitalType.GLUCOSE -> Health.glucose(v.value, gu, withUnit = false)
        VitalType.HEART_RATE, VitalType.SPO2 -> v.value.toInt().toString()
        VitalType.KETONES -> Health.number(v.value, 1)
        VitalType.TEMPERATURE -> Health.number(Health.tempValue(v.value, units), 1)
        null -> Health.number(v.value, 1)
    }

    fun unit(t: VitalType, units: UnitSystem, gu: GlucoseUnit): String = when (t) {
        VitalType.BLOOD_PRESSURE -> "mmHg"
        VitalType.GLUCOSE -> Health.glucoseUnit(gu)
        VitalType.HEART_RATE -> "bpm"
        VitalType.SPO2 -> "%"
        VitalType.KETONES -> "mmol/L"
        VitalType.TEMPERATURE -> Health.tempUnit(units)
    }

    fun assess(v: VitalEntity): Assessment? = when (VitalType.of(v.type)) {
        VitalType.BLOOD_PRESSURE -> v.value2?.let { Health.bloodPressure(v.value, it) }
        VitalType.GLUCOSE -> Health.glucose(v.value, GlucoseContext.of(v.context))
        // The ranges are for resting heart rate only.
        VitalType.HEART_RATE -> if (HeartRateContext.isResting(v.context)) Health.heartRate(v.value) else null
        VitalType.SPO2 -> Health.spo2(v.value)
        VitalType.KETONES -> Health.ketones(v.value)
        VitalType.TEMPERATURE -> Health.temperature(v.value)
        null -> null
    }

    fun subtitle(v: VitalEntity): String? = when (VitalType.of(v.type)) {
        VitalType.BLOOD_PRESSURE -> v.value3?.let { "Pulse ${it.toInt()} bpm" }
        VitalType.GLUCOSE -> GlucoseContext.of(v.context).label
        VitalType.HEART_RATE -> HeartRateContext.of(v.context)?.label
        else -> null
    }

    val vitalHints = mapOf(
        VitalType.BLOOD_PRESSURE to "Sit quietly for 5 minutes, feet flat, arm supported at heart level. Take two readings a minute apart.",
        VitalType.GLUCOSE to "Note when you measured (fasting, before or after a meal) so readings are compared fairly.",
        VitalType.HEART_RATE to "Measure at rest, ideally in the morning before getting up.",
        VitalType.SPO2 to "Keep your hand still and warm; nail polish can affect readings.",
        VitalType.KETONES to "Blood ketones (β-hydroxybutyrate) from a finger-prick meter. 0.5–3.0 mmol/L is nutritional ketosis.",
        VitalType.TEMPERATURE to "Oral or ear readings. Wait 15 minutes after hot or cold drinks.",
    )
}
