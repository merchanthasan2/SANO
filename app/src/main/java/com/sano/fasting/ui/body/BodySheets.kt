package com.sano.fasting.ui.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sano.fasting.data.MeasurementEntity
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.domain.Format
import com.sano.fasting.ui.components.DateTimePickerDialog
import com.sano.fasting.ui.components.DecimalField
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.parseDecimal
import com.sano.fasting.ui.journal.SheetScaffold
import com.sano.fasting.ui.journal.TimeButton
import java.util.Locale

private fun fmt(v: Double) = String.format(Locale.US, "%.1f", v)

@Composable
fun WeightSheet(lastKg: Double?, units: UnitSystem, onDismiss: () -> Unit, onSave: (WeightEntity) -> Unit) {
    var text by remember { mutableStateOf(lastKg?.let { fmt(Format.weightValue(it, units)) } ?: "") }
    var time by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var note by remember { mutableStateOf("") }
    var pick by remember { mutableStateOf(false) }
    val value = parseDecimal(text)
    val valid = value != null && value > 20 && value < 700

    SheetScaffold("Log weight", onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalIconButton(onClick = { value?.let { text = fmt(it - 0.1) } }, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.Remove, "Decrease") }
            OutlinedTextField(
                value = text,
                onValueChange = { t -> if (t.length <= 6 && t.all { it.isDigit() || it == '.' || it == ',' }) text = t },
                textStyle = MaterialTheme.typography.displaySmall.copy(textAlign = TextAlign.Center),
                suffix = { Text(Format.weightUnit(units), style = MaterialTheme.typography.titleLarge) },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(onClick = { value?.let { text = fmt(it + 0.1) } }, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.Add, "Increase") }
        }
        if (lastKg != null && value != null) {
            val d = Format.weightToKg(value, units) - lastKg
            Text(
                "${Format.weightDelta(d, units)} vs last entry",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        TimeButton("Time", time, { pick = true }, Modifier.fillMaxWidth())
        OutlinedTextField(
            value = note, onValueChange = { note = it }, label = { Text("Note (optional)") },
            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, singleLine = true,
        )
        SanoPrimaryButton("Save weight", icon = Icons.Rounded.Check, enabled = valid, modifier = Modifier.fillMaxWidth(), onClick = {
            onSave(WeightEntity(time = time, kg = Format.weightToKg(value!!, units), note = note.trim().ifEmpty { null }))
        })
    }
    if (pick) DateTimePickerDialog(time, "Weigh-in time", onDismiss = { pick = false }) { time = it; pick = false }
}

@Composable
fun MeasurementSheet(last: MeasurementEntity?, units: UnitSystem, onDismiss: () -> Unit, onSave: (MeasurementEntity) -> Unit) {
    fun init(v: Double?) = v?.let { fmt(Format.lengthValue(it, units)) } ?: ""
    var waist by remember { mutableStateOf(init(last?.waistCm)) }
    var hips by remember { mutableStateOf(init(last?.hipsCm)) }
    var chest by remember { mutableStateOf(init(last?.chestCm)) }
    var arm by remember { mutableStateOf(init(last?.armCm)) }
    var thigh by remember { mutableStateOf(init(last?.thighCm)) }
    var neck by remember { mutableStateOf(init(last?.neckCm)) }
    var fat by remember { mutableStateOf(last?.bodyFatPct?.let { fmt(it) } ?: "") }
    var time by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pick by remember { mutableStateOf(false) }
    val u = Format.lengthUnit(units)
    fun cm(t: String) = parseDecimal(t)?.takeIf { it > 0 }?.let { Format.lengthToCm(it, units) }

    SheetScaffold("Body measurements", onDismiss) {
        Text("Measure at the same time of day, relaxed, with the tape snug but not tight. Leave blank to skip.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DecimalField(waist, { waist = it }, "Waist", Modifier.weight(1f), u)
            DecimalField(hips, { hips = it }, "Hips", Modifier.weight(1f), u)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DecimalField(chest, { chest = it }, "Chest", Modifier.weight(1f), u)
            DecimalField(arm, { arm = it }, "Upper arm", Modifier.weight(1f), u)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DecimalField(thigh, { thigh = it }, "Thigh", Modifier.weight(1f), u)
            DecimalField(neck, { neck = it }, "Neck", Modifier.weight(1f), u)
        }
        DecimalField(fat, { fat = it }, "Body fat (optional)", Modifier.fillMaxWidth(), "%")
        val w = cm(waist); val h = cm(hips)
        if (w != null && h != null) {
            Text(
                "Waist-to-hip ratio: ${String.format(Locale.getDefault(), "%.2f", w / h)}",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
            )
        }
        TimeButton("Date", time, { pick = true }, Modifier.fillMaxWidth())
        val any = listOf(waist, hips, chest, arm, thigh, neck, fat).any { parseDecimal(it) != null }
        SanoPrimaryButton("Save measurements", icon = Icons.Rounded.Check, enabled = any, modifier = Modifier.fillMaxWidth(), onClick = {
            onSave(
                MeasurementEntity(
                    time = time, waistCm = cm(waist), hipsCm = cm(hips), chestCm = cm(chest), armCm = cm(arm),
                    thighCm = cm(thigh), neckCm = cm(neck), bodyFatPct = parseDecimal(fat)?.takeIf { it in 1.0..80.0 },
                )
            )
        })
        Spacer(Modifier.width(1.dp))
    }
    if (pick) DateTimePickerDialog(time, "Measurement date", onDismiss = { pick = false }) { time = it; pick = false }
}
