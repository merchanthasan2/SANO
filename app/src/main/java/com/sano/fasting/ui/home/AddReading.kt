package com.sano.fasting.ui.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.body.MeasurementSheet
import com.sano.fasting.ui.body.WeightSheet
import com.sano.fasting.ui.care.WorkoutSheet
import com.sano.fasting.ui.components.ColourBlock
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.VitaIcon
import com.sano.fasting.ui.health.HealthVisuals
import com.sano.fasting.ui.health.VitalSheet
import com.sano.fasting.ui.journal.MealSheet
import com.sano.fasting.ui.journal.SheetScaffold
import com.sano.fasting.ui.theme.Hue

/** What can be added from the "Add a reading" picker. */
private sealed interface Reading {
    data class Vital(val type: VitalType) : Reading
    data object Weight : Reading
    data object Measurements : Reading
    data object Meal : Reading
    data object Workout : Reading
    data object Sleep : Reading
}

private data class Choice(val title: String, val icon: String, val hue: Hue, val area: HealthArea?, val reading: Reading)

/** The big button at the top of Home and Health. */
@Composable
fun AddReadingButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    SanoPrimaryButton("Add a reading", onClick = onClick, icon = Icons.Rounded.Add, modifier = modifier.fillMaxWidth())

/**
 * Pick what to add, then fill in its sheet. Things the person tracks come first; the rest follow,
 * so nothing is ever more than two taps away.
 */
@Composable
fun AddReadingFlow(vm: SanoViewModel, s: UserSettings, onClose: () -> Unit) {
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val measurements by vm.measurements.collectAsStateWithLifecycle()
    var picked by remember { mutableStateOf<Reading?>(null) }

    when (val p = picked) {
        null -> {
            fun vital(t: VitalType, name: String) = Choice(name, HealthVisuals.vitalDrawing(t), HealthVisuals.vitalHue(t), HealthArea.forVital(t), Reading.Vital(t))
            val all = listOf(
                Choice("Weight", "weight", Hue.BODY, HealthArea.WEIGHT, Reading.Weight),
                vital(VitalType.BLOOD_PRESSURE, "Blood pressure"),
                vital(VitalType.GLUCOSE, "Blood sugar"),
                vital(VitalType.HEART_RATE, "Heart rate"),
                vital(VitalType.SPO2, "Blood oxygen"),
                vital(VitalType.TEMPERATURE, "Temperature"),
                vital(VitalType.KETONES, "Ketones"),
                Choice("Sleep", "sleep", Hue.FASTING, HealthArea.SLEEP, Reading.Sleep),
                Choice("Measurements", "measure", Hue.BODY, HealthArea.MEASUREMENTS, Reading.Measurements),
                Choice("Meal", "food", Hue.FOOD, HealthArea.MEALS, Reading.Meal),
                Choice("Exercise", "workout", Hue.STEPS, null, Reading.Workout),
            )
            val (mine, rest) = all.partition { it.area == null || it.area in tracked }
            SheetScaffold("Add a reading", onClose) {
                TwoUp(mine.map { c -> tile(c) { picked = c.reading } })
                if (rest.isNotEmpty()) {
                    Text("More", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
                    TwoUp(rest.map { c -> tile(c) { picked = c.reading } })
                }
            }
        }
        is Reading.Vital -> VitalSheet(p.type, s.unitSystem, s.glucoseUnit, null, onDismiss = onClose, onSave = { vm.saveVital(it); onClose() })
        Reading.Weight -> WeightSheet(weights.lastOrNull()?.kg ?: s.startWeightKg, s.unitSystem, onDismiss = onClose) { vm.saveWeight(it); onClose() }
        Reading.Measurements -> MeasurementSheet(measurements.lastOrNull(), s.unitSystem, onDismiss = onClose) { vm.saveMeasurement(it); onClose() }
        Reading.Meal -> MealSheet(null, System.currentTimeMillis(), onDismiss = onClose, onSave = { vm.saveMeal(it); onClose() }, onDelete = {})
        Reading.Workout -> WorkoutSheet(onClose) { kind, min -> vm.addWorkout(kind, min); onClose() }
        Reading.Sleep -> com.sano.fasting.ui.sleep.SleepSheet(null, s, onDismiss = onClose, onSave = { vm.saveSleep(it); onClose() })
    }
}

private fun tile(c: Choice, onClick: () -> Unit): @Composable (Modifier) -> Unit = { m ->
    ColourBlock(c.hue, m, onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        VitaIcon(c.icon, c.hue, size = 40.dp, onFill = true)
        Text(c.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
    }
}
