package com.sano.fasting.ui.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.MealEntity
import com.sano.fasting.domain.FastingPlans
import com.sano.fasting.domain.Format
import com.sano.fasting.ui.Visuals
import com.sano.fasting.ui.components.DateTimePickerDialog
import com.sano.fasting.ui.components.MealQualityVectorMark
import com.sano.fasting.ui.components.MoodVectorMark
import com.sano.fasting.ui.components.SanoChoicePill
import com.sano.fasting.ui.components.DecimalField
import com.sano.fasting.ui.components.GradientButton
import com.sano.fasting.ui.components.SegmentedChoice
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun SheetScaffold(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).navigationBarsPadding().imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            content()
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun TimeButton(label: String, time: Long, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onClick, modifier = modifier.height(56.dp), shape = RoundedCornerShape(16.dp)) {
        Icon(Icons.Rounded.Schedule, null)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Format.dayTime(time), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun MealSheet(initial: MealEntity?, defaultTime: Long, onDismiss: () -> Unit, onSave: (MealEntity) -> Unit, onDelete: (MealEntity) -> Unit) {
    var type by remember { mutableStateOf(initial?.type ?: guessMealType()) }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var kcal by remember { mutableStateOf(initial?.calories?.toString() ?: "") }
    var quality by remember { mutableStateOf(initial?.quality) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var time by remember { mutableLongStateOf(initial?.time ?: defaultTime) }
    var pick by remember { mutableStateOf(false) }

    SheetScaffold(if (initial == null) "Log a meal" else "Edit meal", onDismiss) {
        SegmentedChoice(Visuals.mealTypes, type, { it }, { type = it })
        OutlinedTextField(
            value = desc, onValueChange = { desc = it }, label = { Text("What did you eat?") },
            placeholder = { Text("e.g. Greek yoghurt, berries & nuts") },
            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, maxLines = 3,
        )
        TimeButton("Time", time, { pick = true }, Modifier.fillMaxWidth())
        Text("How nourishing was it?", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Visuals.qualityLabels.forEachIndexed { i, l ->
                val sel = quality == i + 1
                val tone = Visuals.qualityColor(i + 1)
                SanoChoicePill(
                    text = l,
                    selected = sel,
                    accent = tone,
                    leadingDot = tone,
                    onClick = { quality = if (sel) null else i + 1 },
                )
            }
        }
        DecimalField(kcal, { kcal = it }, "Calories (optional)", Modifier.fillMaxWidth(), "kcal", integer = true)
        OutlinedTextField(
            value = note, onValueChange = { note = it }, label = { Text("Notes (optional)") },
            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, maxLines = 3,
        )
        GradientButton("Save meal", icon = Icons.Rounded.Check, modifier = Modifier.fillMaxWidth(), onClick = {
            onSave(
                MealEntity(
                    id = initial?.id ?: 0, time = time, type = type, description = desc.trim(),
                    calories = kcal.toIntOrNull(), quality = quality, note = note.trim().ifEmpty { null },
                )
            )
        })
        if (initial != null) TextButton(onClick = { onDelete(initial) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Delete meal", color = MaterialTheme.colorScheme.error)
        }
    }
    if (pick) DateTimePickerDialog(time, "Meal time", onDismiss = { pick = false }) { time = it; pick = false }
}

private fun guessMealType(): String {
    val h = java.time.LocalTime.now().hour
    return when (h) {
        in 4..10 -> "Breakfast"
        in 11..15 -> "Lunch"
        in 17..21 -> "Dinner"
        else -> "Snack"
    }
}

@Composable
fun FastEditSheet(
    initial: FastEntity?,
    defaultGoalHours: Int,
    planId: String,
    day: LocalDate,
    onDismiss: () -> Unit,
    onSave: (FastEntity) -> Unit,
    onDelete: (FastEntity) -> Unit,
) {
    val defaultEnd = if (day == LocalDate.now()) System.currentTimeMillis() else Format.startOfDay(day) + 12 * 3_600_000L
    var start by remember { mutableLongStateOf(initial?.startTime ?: (defaultEnd - defaultGoalHours * 3_600_000L)) }
    var end by remember { mutableLongStateOf(initial?.endTime ?: defaultEnd) }
    var goal by remember { mutableFloatStateOf(((initial?.targetMinutes ?: (defaultGoalHours * 60)) / 60f)) }
    var mood by remember { mutableStateOf(initial?.mood) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    val valid = end > start && end <= System.currentTimeMillis() + 60_000

    SheetScaffold(if (initial == null) "Add a past fast" else "Edit fast", onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimeButton("Start", start, { pickStart = true }, Modifier.weight(1f))
            TimeButton("End", end, { pickEnd = true }, Modifier.weight(1f))
        }
        Text(
            if (valid) "Duration ${Format.duration(end - start)}" else "End must be after start and not in the future",
            style = MaterialTheme.typography.titleSmall,
            color = if (valid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Text("Goal: ${goal.roundToInt()} hours", style = MaterialTheme.typography.titleSmall)
        Slider(value = goal, onValueChange = { goal = it }, valueRange = 12f..72f, steps = 59)
        Text("Mood", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Visuals.moodLabels.forEachIndexed { i, label ->
                val sel = mood == i
                SanoChoicePill(
                    text = label,
                    selected = sel,
                    accent = Visuals.moodColor(i),
                    leadingDot = Visuals.moodColor(i),
                    onClick = { mood = if (sel) null else i },
                )
            }
        }
        OutlinedTextField(
            value = note, onValueChange = { note = it }, label = { Text("Notes (optional)") },
            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, maxLines = 3,
        )
        GradientButton("Save fast", icon = Icons.Rounded.Check, enabled = valid, modifier = Modifier.fillMaxWidth(), onClick = {
            val g = goal.roundToInt()
            val plan = FastingPlans.presets.firstOrNull { it.fastHours == g }?.id ?: "custom"
            onSave(
                FastEntity(
                    id = initial?.id ?: 0, startTime = start, endTime = end, targetMinutes = g * 60,
                    planId = plan,
                    mood = mood, note = note.trim().ifEmpty { null },
                )
            )
        })
        if (initial != null) TextButton(onClick = { onDelete(initial) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Delete fast", color = MaterialTheme.colorScheme.error)
        }
    }
    if (pickStart) DateTimePickerDialog(start, "Fast started", onDismiss = { pickStart = false }) { start = it; pickStart = false }
    if (pickEnd) DateTimePickerDialog(end, "Fast ended", onDismiss = { pickEnd = false }) { end = it; pickEnd = false }
}
