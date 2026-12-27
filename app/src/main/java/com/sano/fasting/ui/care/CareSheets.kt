package com.sano.fasting.ui.care

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.Refills
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.parseDecimal
import com.sano.fasting.ui.journal.SheetScaffold
import com.sano.fasting.ui.setup.AnswerTile
import com.sano.fasting.ui.setup.NumberPad
import com.sano.fasting.ui.setup.TileGrid
import com.sano.fasting.ui.theme.Hue

/** A whole number without decimals, otherwise one decimal. */
fun amount(v: Double) = Health.number(v, if (v % 1.0 == 0.0) 0 else 1)

@Composable
fun RefillSheet(med: MedicationEntity, onDismiss: () -> Unit, onSave: (Double) -> Unit) = SheetScaffold("Refill ${med.name}", onDismiss) {
    var text by remember { mutableStateOf(med.packSize?.let(::amount).orEmpty()) }
    val n = parseDecimal(text)?.takeIf { it > 0 }
    Refills.label(med)?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    OutlinedTextField(text, { text = it.take(6) }, Modifier.fillMaxWidth(), label = { Text("How many did you get?") }, singleLine = true,
        textStyle = MaterialTheme.typography.headlineSmall, shape = MaterialTheme.shapes.medium, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
    if (med.packSize != null) SanoTonalButton("Same as last time: ${amount(med.packSize)}", onClick = { onSave(med.packSize) }, modifier = Modifier.fillMaxWidth(), height = 56.dp)
    SanoPrimaryButton("Add to what's left", onClick = { n?.let(onSave) }, enabled = n != null, modifier = Modifier.fillMaxWidth(), height = 60.dp)
}

private val kinds = listOf("Walk", "Gym", "Yoga", "Cycling", "Swimming", "Balance and strength")

@Composable
fun WorkoutSheet(onDismiss: () -> Unit, onSave: (String, Int) -> Unit) = SheetScaffold("Add exercise", onDismiss) {
    var kind by remember { mutableStateOf(kinds.first()) }
    var minutes by remember { mutableIntStateOf(30) }
    TileGrid(kinds) { k -> AnswerTile(k, Hue.STEPS, kind == k) { kind = k } }
    Text("Minutes", style = MaterialTheme.typography.titleMedium)
    NumberPad(listOf(10, 20, 30, 45, 60, 90, 120, 180), minutes, Hue.STEPS, { "$it" }, { "$it minutes" }) { minutes = it }
    SanoPrimaryButton("Save", onClick = { onSave(kind, minutes) }, modifier = Modifier.fillMaxWidth(), height = 60.dp)
}
