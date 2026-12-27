package com.sano.fasting.ui.fast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val cautions = listOf(
    "You have diabetes, or take insulin or any medicine that lowers blood sugar",
    "You take medicine for blood pressure or your heart, or medicine that must be taken with food",
    "You are pregnant or breastfeeding",
    "You are under 18, over 65, frail or underweight",
    "You have, or have had, an eating disorder",
    "You have kidney, liver or heart disease",
)

/** Asked once, before fasting is switched on or a first fast is started. */
@Composable
fun FastingCheckDialog(onAnswer: (Boolean) -> Unit) {
    var applies by remember { mutableStateOf(false) }
    if (!applies) AlertDialog(
        onDismissRequest = { onAnswer(false) },
        title = { Text("Check before you fast") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Going without food can be risky for some people. Does any of this apply to you?", style = MaterialTheme.typography.bodyLarge)
                cautions.forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = { TextButton(onClick = { applies = true }) { Text("Yes, or I'm not sure") } },
        dismissButton = { TextButton(onClick = { onAnswer(true) }) { Text("No, none of these") } },
    ) else AlertDialog(
        onDismissRequest = { onAnswer(false) },
        title = { Text("Talk to your doctor first") },
        text = {
            Text(
                "Please don't start fasting, and don't change or skip any medicine, until your doctor says it is safe for you. Everything else in the app works without fasting.",
                style = MaterialTheme.typography.bodyLarge,
            )
        },
        confirmButton = { TextButton(onClick = { onAnswer(false) }) { Text("Keep fasting off") } },
        dismissButton = { TextButton(onClick = { onAnswer(true) }) { Text("My doctor has agreed") } },
    )
}
