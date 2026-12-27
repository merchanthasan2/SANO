package com.sano.fasting.ui.more

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.EmergencyCardEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.GradientButton
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.journal.SheetScaffold

@Composable
fun EmergencyScreen(vm: SanoViewModel, s: UserSettings) {
    val saved by vm.emergencyCard.collectAsStateWithLifecycle()
    val meds by vm.medications.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editing by remember { mutableStateOf(false) }
    val card = saved ?: EmergencyCardEntity(name = s.name)

    fun dial(number: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))) }
            .onFailure { vm.toast("No phone app found") }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Text("Emergency card", style = MaterialTheme.typography.headlineMedium) }
        listOf(card.contactName to card.contactPhone, card.contact2Name to card.contact2Phone).filter { it.second.isNotBlank() }.forEach { (name, phone) ->
            item { SanoPrimaryButton("Call ${name.ifBlank { phone }}", onClick = { dial(phone) }, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Call, height = 64.dp) }
        }
        item {
            SanoCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Field("Name", card.name)
                    Field("Blood group", card.bloodGroup)
                    Field("Allergies", card.allergies)
                    Field("Conditions", card.conditions)
                    Field("Current medicines", meds.filter { it.active }.joinToString("\n") { "${it.name} ${it.dose}".trim() })
                    if (card.notes.isNotBlank()) Field("Notes", card.notes)
                }
            }
        }
        item { SanoTonalButton(if (saved == null) "Fill in the card" else "Edit", onClick = { editing = true }, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Edit, height = 56.dp) }
        item {
            Text(
                "The medicines come from your medicine list." +
                    if (s.appLock) " App lock is on, so others can't see this card without unlocking the app." else " Anyone who can open your phone can read this card.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (editing) EditSheet(card, onDismiss = { editing = false }) { vm.saveEmergencyCard(it); editing = false }
}

@Composable
private fun Field(label: String, value: String) = Column {
    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value.ifBlank { "Not filled in" }, style = MaterialTheme.typography.titleMedium,
        color = if (value.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun EditSheet(initial: EmergencyCardEntity, onDismiss: () -> Unit, onSave: (EmergencyCardEntity) -> Unit) {
    var c by remember { mutableStateOf(initial) }
    SheetScaffold("Emergency card", onDismiss) {
        Input("Name", c.name) { c = c.copy(name = it) }
        Input("Blood group", c.bloodGroup) { c = c.copy(bloodGroup = it) }
        Input("Allergies", c.allergies) { c = c.copy(allergies = it) }
        Input("Conditions, such as diabetes", c.conditions) { c = c.copy(conditions = it) }
        Input("First contact", c.contactName) { c = c.copy(contactName = it) }
        Input("First contact's phone", c.contactPhone, phone = true) { c = c.copy(contactPhone = it) }
        Input("Second contact", c.contact2Name) { c = c.copy(contact2Name = it) }
        Input("Second contact's phone", c.contact2Phone, phone = true) { c = c.copy(contact2Phone = it) }
        Input("Anything else helpers should know", c.notes) { c = c.copy(notes = it) }
        GradientButton("Save", onClick = { onSave(c) }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Input(label: String, value: String, phone: Boolean = false, onChange: (String) -> Unit) = OutlinedTextField(
    value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = phone, shape = MaterialTheme.shapes.medium,
    keyboardOptions = if (phone) KeyboardOptions(keyboardType = KeyboardType.Phone) else KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
)
