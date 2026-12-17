package com.sano.fasting.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.body.MeasurementSheet
import com.sano.fasting.ui.body.WeightSheet
import com.sano.fasting.ui.components.ClinicalPanelMark
import com.sano.fasting.ui.components.Confetti
import com.sano.fasting.ui.components.KairoCelebrationBurst
import com.sano.fasting.ui.components.KairoRollingText
import com.sano.fasting.ui.components.LinearMeter
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.kairoEntrance
import com.sano.fasting.ui.health.HealthVisuals
import com.sano.fasting.ui.health.VitalSheet
import com.sano.fasting.ui.journal.MealSheet
import com.sano.fasting.ui.setup.ScoreRing
import java.time.LocalDate

/** One bubble in the daily checklist. */
private data class Check(val area: HealthArea, val label: String, val status: String, val progress: Float, val done: Boolean)

/**
 * "Today": one bubble per tracked daily area. A tap logs it straight from the home screen
 * (water is added instantly; the rest open a short sheet).
 */
@Composable
fun TodayCard(vm: SanoViewModel, s: UserSettings, openHealth: () -> Unit) {
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    val meals by vm.meals.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val measurements by vm.measurements.collectAsStateWithLifecycle()
    val vitals by vm.vitals.collectAsStateWithLifecycle()
    val meds by vm.medications.collectAsStateWithLifecycle()
    val logs by vm.medLogs.collectAsStateWithLifecycle()
    val water by vm.waterToday.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var sheet by remember { mutableStateOf<HealthArea?>(null) }
    var vitalType by remember { mutableStateOf(VitalType.HEART_RATE) }

    val today = LocalDate.now()
    fun isToday(t: Long) = Format.localDate(t) == today
    fun vitalToday(t: VitalType) = vitals.lastOrNull { it.type == t.key && isToday(it.time) }

    val checks = buildList {
        if (HealthArea.WATER in tracked) {
            val p = water.toFloat() / s.waterGoalMl.coerceAtLeast(1)
            add(Check(HealthArea.WATER, "Water", "${Format.water(water, s.unitSystem)} · +1", p, p >= 1f))
        }
        if (HealthArea.MEALS in tracked) {
            val n = meals.count { isToday(it.time) }
            add(Check(HealthArea.MEALS, "Meals", if (n == 0) "Log" else "$n logged", (n / 2f).coerceAtMost(1f), n >= 2))
        }
        if (HealthArea.WEIGHT in tracked) {
            val w = weights.lastOrNull { isToday(it.time) }
            add(Check(HealthArea.WEIGHT, "Weigh-in", w?.let { Format.weight(it.kg, s.unitSystem) } ?: "Log", if (w != null) 1f else 0f, w != null))
        }
        if (HealthArea.MEDICINES in tracked) {
            val doses = Health.dosesOn(today, meds, logs)
            if (doses.isNotEmpty()) {
                val done = doses.count { it.log != null }
                add(Check(HealthArea.MEDICINES, "Medicines", "$done of ${doses.size}", done.toFloat() / doses.size, done == doses.size))
            }
        }
        if (HealthArea.BLOOD_PRESSURE in tracked) {
            val v = vitalToday(VitalType.BLOOD_PRESSURE)
            add(Check(HealthArea.BLOOD_PRESSURE, "BP", v?.let { "${it.value.toInt()}/${it.value2?.toInt() ?: "–"}" } ?: "Log", if (v != null) 1f else 0f, v != null))
        }
        if (HealthArea.GLUCOSE in tracked) {
            val v = vitalToday(VitalType.GLUCOSE)
            add(Check(HealthArea.GLUCOSE, "Sugar", v?.let { HealthVisuals.value(it, s.unitSystem, s.glucoseUnit) } ?: "Log", if (v != null) 1f else 0f, v != null))
        }
        if (HealthArea.KETONES in tracked) {
            val v = vitalToday(VitalType.KETONES)
            add(Check(HealthArea.KETONES, "Ketones", v?.let { HealthVisuals.value(it, s.unitSystem, s.glucoseUnit) } ?: "Log", if (v != null) 1f else 0f, v != null))
        }
        if (HealthArea.VITALS in tracked) {
            val v = vitalToday(VitalType.HEART_RATE)
            add(Check(HealthArea.VITALS, "Pulse", v?.let { "${it.value.toInt()} bpm" } ?: "Log", if (v != null) 1f else 0f, v != null))
        }
        if (HealthArea.MEASUREMENTS in tracked) {
            val recent = measurements.lastOrNull()?.let { today.toEpochDay() - Format.localDate(it.time).toEpochDay() < 7 } == true
            add(Check(HealthArea.MEASUREMENTS, "Measure", if (recent) "This week" else "Weekly", if (recent) 1f else 0f, recent))
        }
    }
    if (checks.isEmpty()) return

    val doneCount = checks.count { it.done }
    val allDone = doneCount == checks.size
    var celebrate by remember { mutableStateOf<Int?>(null) }

    Box(Modifier.kairoEntrance(0)) {
        SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(top = 18.dp, bottom = 16.dp)) {
            Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Today's focus", style = MaterialTheme.typography.titleLarge)
                    KairoRollingText(
                        text = if (allDone) "All daily targets completed" else "$doneCount of ${checks.size} done · tap to log",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                KairoRollingText(
                    text = "${(doneCount * 100) / checks.size}%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (allDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(10.dp))
            LinearMeter(doneCount.toFloat() / checks.size, MaterialTheme.colorScheme.primary, Modifier.padding(horizontal = 18.dp), height = 6.dp)
            Spacer(Modifier.height(14.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(checks, key = { it.area.key }) { c ->
                    Bubble(c) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when (c.area) {
                            HealthArea.WATER -> {
                                vm.addWater()
                                val after = water + s.glassSizeMl
                                if (after >= s.waterGoalMl && water < s.waterGoalMl) {
                                    vm.toast("Daily water goal reached"); celebrate = (celebrate ?: 0) + 1
                                } else vm.toast("+${Format.water(s.glassSizeMl, s.unitSystem)}")
                            }
                            HealthArea.MEDICINES -> openHealth()
                            HealthArea.VITALS -> { vitalType = VitalType.HEART_RATE; sheet = c.area }
                            else -> sheet = c.area
                        }
                    }
                }
            }
        }
        KairoCelebrationBurst(celebrate, Modifier.matchParentSize())
        Confetti(celebrate, Modifier.matchParentSize(), count = 50)
    }

    val close = { sheet = null }
    when (sheet) {
        HealthArea.MEALS -> MealSheet(null, System.currentTimeMillis(), onDismiss = close, onSave = { vm.saveMeal(it); close() }, onDelete = {})
        HealthArea.WEIGHT -> WeightSheet(weights.lastOrNull()?.kg ?: s.startWeightKg, s.unitSystem, onDismiss = close) { vm.saveWeight(it); close() }
        HealthArea.MEASUREMENTS -> MeasurementSheet(measurements.lastOrNull(), s.unitSystem, onDismiss = close) { vm.saveMeasurement(it); close() }
        HealthArea.BLOOD_PRESSURE, HealthArea.GLUCOSE, HealthArea.KETONES, HealthArea.VITALS -> {
            val type = when (sheet) {
                HealthArea.BLOOD_PRESSURE -> VitalType.BLOOD_PRESSURE
                HealthArea.GLUCOSE -> VitalType.GLUCOSE
                HealthArea.KETONES -> VitalType.KETONES
                else -> vitalType
            }
            VitalSheet(type, s.unitSystem, s.glucoseUnit, null, onDismiss = close, onSave = { vm.saveVital(it); close() })
        }
        else -> Unit
    }
}

@Composable
private fun Bubble(c: Check, onClick: () -> Unit) {
    val color = HealthVisuals.areaColor(c.area)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val p by animateFloatAsState(c.progress.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing), label = "bubble")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium), label = "press")
    Column(
        Modifier.width(76.dp).clip(MaterialTheme.shapes.large)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(62.dp).graphicsLayer { scaleX = scale; scaleY = scale }, contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(62.dp)) {
                val stroke = 5.dp.toPx()
                val inset = stroke / 2
                val arc = Size(size.width - stroke, size.height - stroke)
                drawCircle(color.copy(alpha = if (c.done) 0.28f else 0.12f), radius = size.minDimension / 2 - stroke - 2.dp.toPx())
                drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
                if (p > 0f) drawArc(color, -90f, 360f * p, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            ClinicalPanelMark(
                areaKey = c.area.key,
                accent = color,
                size = 34.dp,
                animated = !c.done,
            )
            if (c.done) {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp).size(20.dp).clip(CircleShape).background(color),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, null, tint = Color(0xFF0B201A), modifier = Modifier.size(14.dp)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(c.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        Text(
            c.status, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            color = if (c.done) color else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Compact "Health profile 47 %" card; tapping opens the setup wizard. */
@Composable
fun ProfileCard(percent: Int, trackedCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SanoCard(modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScoreRing(percent, Modifier.size(58.dp), stroke = 6.dp, light = false)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Health profile · $percent%", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (percent >= 100) "Every area is tracked — nicely done" else "$trackedCount of ${HealthArea.entries.size} areas · add more to reach 100%",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
