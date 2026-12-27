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
import com.sano.fasting.domain.HeartRateContext
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.Level
import com.sano.fasting.domain.ReportCategories
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.theme.Brand

object HealthVisuals {
    /** Accent colour for a tracked area. */
    fun areaColor(area: com.sano.fasting.domain.HealthArea): Color = when (area) {
        com.sano.fasting.domain.HealthArea.FASTING -> Brand.Mint
        com.sano.fasting.domain.HealthArea.MEALS -> Brand.Amber
        com.sano.fasting.domain.HealthArea.WATER -> Brand.Sky
        com.sano.fasting.domain.HealthArea.WEIGHT -> Brand.Teal
        com.sano.fasting.domain.HealthArea.MEASUREMENTS -> Brand.Lime
        com.sano.fasting.domain.HealthArea.BLOOD_PRESSURE -> Brand.Rose
        com.sano.fasting.domain.HealthArea.GLUCOSE -> Brand.Coral
        com.sano.fasting.domain.HealthArea.VITALS -> Color(0xFFFF7EB6)
        com.sano.fasting.domain.HealthArea.KETONES -> Brand.Amber
        com.sano.fasting.domain.HealthArea.THYROID -> Brand.Lilac
        com.sano.fasting.domain.HealthArea.CHOLESTEROL -> Color(0xFFFF9E7A)
        com.sano.fasting.domain.HealthArea.ORGANS -> Color(0xFF9AD0FF)
        com.sano.fasting.domain.HealthArea.VITAMINS -> Color(0xFFD69E2E)
        com.sano.fasting.domain.HealthArea.CYCLE -> Brand.Rose
        com.sano.fasting.domain.HealthArea.MEDICINES -> Brand.Teal
        com.sano.fasting.domain.HealthArea.CHECKUPS -> Brand.Sky
    }

    fun areaIcon(area: com.sano.fasting.domain.HealthArea): ImageVector = when (area) {
        com.sano.fasting.domain.HealthArea.FASTING -> Icons.Rounded.Timer
        com.sano.fasting.domain.HealthArea.MEALS -> Icons.Rounded.Restaurant
        com.sano.fasting.domain.HealthArea.WATER -> Icons.Rounded.WaterDrop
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

    val Critical = Color(0xFFFF5D6C)

    fun levelColor(level: Level): Color = when (level) {
        Level.LOW -> Brand.Sky
        Level.NORMAL -> Brand.Teal
        Level.BORDERLINE -> Brand.Amber
        Level.HIGH -> Brand.Coral
        Level.CRITICAL -> Critical
    }

    fun vitalIcon(t: VitalType): ImageVector = when (t) {
        VitalType.BLOOD_PRESSURE -> Icons.Rounded.MonitorHeart
        VitalType.GLUCOSE -> Icons.Rounded.Bloodtype
        VitalType.HEART_RATE -> Icons.Rounded.Favorite
        VitalType.SPO2 -> Icons.Rounded.Air
        VitalType.KETONES -> Icons.Rounded.Bolt
        VitalType.TEMPERATURE -> Icons.Rounded.Thermostat
    }

    fun vitalColor(t: VitalType): Color = when (t) {
        VitalType.BLOOD_PRESSURE -> Brand.Rose
        VitalType.GLUCOSE -> Brand.Amber
        VitalType.HEART_RATE -> Brand.Coral
        VitalType.SPO2 -> Brand.Sky
        VitalType.KETONES -> Brand.Lilac
        VitalType.TEMPERATURE -> Brand.Teal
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
        LabGroup.DIABETES -> Brand.Amber
        LabGroup.THYROID -> Brand.Lilac
        LabGroup.LIPIDS -> Brand.Rose
        LabGroup.KIDNEY -> Brand.Sky
        LabGroup.LIVER -> Brand.Teal
        LabGroup.BLOOD -> Brand.Coral
        LabGroup.VITAMINS -> Color(0xFFE8C547)
        LabGroup.INFLAMMATION -> Brand.Coral
        LabGroup.OTHER -> Brand.MintSoft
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
        VitalType.GLUCOSE to "Note when you measured — fasting, before or after a meal — so readings are compared fairly.",
        VitalType.HEART_RATE to "Measure at rest, ideally in the morning before getting up.",
        VitalType.SPO2 to "Keep your hand still and warm; nail polish can affect readings.",
        VitalType.KETONES to "Blood ketones (β-hydroxybutyrate) from a finger-prick meter. 0.5–3.0 mmol/L is nutritional ketosis.",
        VitalType.TEMPERATURE to "Oral or ear readings. Wait 15 minutes after hot or cold drinks.",
    )
}
