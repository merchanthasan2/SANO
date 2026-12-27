package com.sano.fasting.ui.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.Format
import com.sano.fasting.health.CleanupItem
import com.sano.fasting.health.CleanupPlan
import com.sano.fasting.health.RecordKind
import com.sano.fasting.ui.CleanupState
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.TickDisc
import com.sano.fasting.ui.journal.SheetScaffold
import java.util.Locale
import kotlin.math.roundToInt

/** Shows what looks duplicated and deletes only the groups the person ticks and then confirms. */
@Composable
fun CleanupSheet(vm: SanoViewModel, s: UserSettings, onDismiss: () -> Unit) {
    val state by vm.cleanup.collectAsState()
    LaunchedEffect(Unit) { vm.findDuplicates() }
    SheetScaffold("Find duplicates", onDismiss) {
        when (val st = state) {
            CleanupState.Searching -> Working("Checking VitaSync and Health Connect…")
            CleanupState.Deleting -> Working("Deleting…")
            is CleanupState.Failed -> {
                Text("That didn't work: ${st.reason}", style = MaterialTheme.typography.bodyLarge)
                SanoPrimaryButton("Check again", { vm.findDuplicates() }, Modifier.fillMaxWidth())
            }
            is CleanupState.Done -> {
                Text("Deleted ${records(st.count)}.", style = MaterialTheme.typography.bodyLarge)
                SanoPrimaryButton("Done", onDismiss, Modifier.fillMaxWidth())
            }
            is CleanupState.Found -> Found(st.plan, s.unitSystem, vm, onDismiss)
        }
    }
}

@Composable
private fun Found(plan: CleanupPlan, units: UnitSystem, vm: SanoViewModel, onDismiss: () -> Unit) {
    if (plan.isEmpty) {
        Text("No duplicates found.", style = MaterialTheme.typography.bodyLarge)
        Text(
            "Only the kinds of data VitaSync may both read and write in Health Connect were checked.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SanoPrimaryButton("Done", onDismiss, Modifier.fillMaxWidth())
        return
    }
    var copies by remember(plan) { mutableStateOf(false) }
    var resting by remember(plan) { mutableStateOf(false) }
    var repeats by remember(plan) { mutableStateOf(false) }
    var confirm by remember(plan) { mutableStateOf(false) }

    Text("Nothing is deleted until you choose and confirm.", style = MaterialTheme.typography.bodyMedium)
    Choice("Copies in Health Connect", "VitaSync wrote these again although another app had already recorded them. The other app's records stay.", plan.copies, units, copies) { copies = it }
    Choice("Wrong resting heart rates in Health Connect", "VitaSync saved ordinary heart rates as resting ones. Your history in VitaSync stays.", plan.falseResting, units, resting) { resting = it }
    Choice("Repeated entries in VitaSync", "Exactly the same entry saved more than once. One of each stays.", plan.repeats, units, repeats) { repeats = it }

    val records = (if (copies) plan.copies else emptyList()) + (if (resting) plan.falseResting else emptyList()) +
        (if (repeats) plan.repeatRecords else emptyList())
    val entries = if (repeats) plan.repeats else emptyList()
    val total = records.size + entries.size
    SanoPrimaryButton(if (total == 0) "Choose what to delete" else "Delete ${records(total)}", { confirm = true }, Modifier.fillMaxWidth(), enabled = total > 0)

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete ${records(total)}?") },
        text = { Text("${records.size} from Health Connect and ${entries.size} from VitaSync. This can't be undone.") },
        confirmButton = { TextButton(onClick = { confirm = false; vm.deleteDuplicates(records, entries) }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
}

@Composable
private fun Choice(title: String, explanation: String, items: List<CleanupItem>, units: UnitSystem, checked: Boolean, onChange: (Boolean) -> Unit) {
    if (items.isEmpty()) return
    var showAll by remember(items) { mutableStateOf(false) }
    val shown = if (showAll) items.take(MAX_SHOWN) else items.take(3)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(checked, role = Role.Checkbox, onValueChange = onChange),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TickDisc(checked)
            Text("$title (${items.size})", style = MaterialTheme.typography.titleMedium)
        }
        Text(explanation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        shown.forEach { Text("${Format.date(it.time)}, ${Format.time(it.time)}: ${it.describe(units)}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp)) }
        if (showAll && items.size > MAX_SHOWN) Text("and ${items.size - MAX_SHOWN} more", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp))
        if (!showAll && items.size > 3) TextButton(onClick = { showAll = true }) { Text("Show more") }
    }
}

@Composable
private fun Working(text: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    CircularProgressIndicator()
    Text(text, style = MaterialTheme.typography.bodyLarge)
}

private const val MAX_SHOWN = 100

private fun records(n: Int) = if (n == 1) "1 record" else "$n records"

private fun CleanupItem.describe(units: UnitSystem): String = when (kind) {
    RecordKind.WEIGHT -> "weight ${Format.weight(value, units)}"
    RecordKind.BODY_FAT -> "body fat ${oneDecimal(value)}%"
    RecordKind.WATER -> "water ${Format.water(value.roundToInt(), units)}"
    RecordKind.MEAL -> "meal ${text.orEmpty()}"
    RecordKind.BLOOD_PRESSURE -> "blood pressure ${value.roundToInt()}/${value2?.roundToInt() ?: "–"}"
    RecordKind.GLUCOSE -> "blood sugar ${value.roundToInt()} mg/dL"
    RecordKind.HEART_RATE -> "heart rate ${value.roundToInt()} bpm"
    RecordKind.SPO2 -> "blood oxygen ${value.roundToInt()}%"
    RecordKind.TEMPERATURE -> "temperature ${oneDecimal(value)} °C"
}

private fun oneDecimal(v: Double) = String.format(Locale.getDefault(), "%.1f", v)
