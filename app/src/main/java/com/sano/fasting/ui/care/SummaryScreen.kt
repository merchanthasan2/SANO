package com.sano.fasting.ui.care

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import com.sano.fasting.ui.components.SanoSwitch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.WeeklySummary
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoTonalButton

/** A week in plain words for family. The person picks the parts, reads exactly what will be sent, and sends it themselves. */
@Composable
fun SummaryScreen(vm: SanoViewModel, s: UserSettings) {
    val context = LocalContext.current
    val meds by vm.medications.collectAsStateWithLifecycle()
    val logs by vm.medLogs.collectAsStateWithLifecycle()
    val vitals by vm.vitals.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val workouts by vm.workouts.collectAsStateWithLifecycle()
    val steps by vm.steps.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val card by vm.emergencyCard.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshSteps() }

    var left by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val all = WeeklySummary.sections(WeeklySummary.Data(meds, logs, vitals, weights, workouts, steps, reminders), s)
    val text = WeeklySummary.text(s.name, all.filterKeys { it.name !in left })

    fun start(intent: Intent) { runCatching { context.startActivity(intent) }.onFailure { vm.toast("No app found for that") } }

    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("Weekly summary", style = MaterialTheme.typography.headlineMedium) }
        if (all.isEmpty()) item {
            Text("Nothing was logged in the last seven days, so there is nothing to send yet.", style = MaterialTheme.typography.bodyLarge)
        } else {
            item { Text("Choose what to include. This is exactly what will be sent:", style = MaterialTheme.typography.bodyLarge) }
            item {
                SanoCard(Modifier.fillMaxWidth()) {
                    all.keys.forEach { k ->
                        val on = k.name !in left
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(on, role = Role.Checkbox) { left = if (it) left - k.name else left + k.name }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(on, onCheckedChange = null); Spacer(Modifier.width(12.dp))
                            Text(k.title, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
            item { SanoCard(Modifier.fillMaxWidth()) { Text(text, style = MaterialTheme.typography.bodyLarge) } }
            if (left.size < all.size) {
                item {
                    SanoPrimaryButton("Send summary", onClick = {
                        start(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send summary"))
                    }, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Share, height = 60.dp)
                }
                val phone = card?.contactPhone.orEmpty()
                if (phone.isNotBlank()) item {
                    SanoTonalButton("Text it to ${card?.contactName?.ifBlank { phone }}", onClick = {
                        start(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", phone, null)).putExtra("sms_body", text))
                    }, modifier = Modifier.fillMaxWidth(), height = 56.dp)
                }
            }
        }
        item {
            SanoCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(s.remindFamilySummary, role = Role.Switch) { v -> vm.updateSettings { it.copy(remindFamilySummary = v) } }, verticalAlignment = Alignment.CenterVertically) {
                    Text("Remind me every Sunday at 6 PM", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    SanoSwitch(s.remindFamilySummary, onCheckedChange = null)
                }
            }
        }
        item { Text("Nothing is sent on its own. You choose the person and press send each time.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
