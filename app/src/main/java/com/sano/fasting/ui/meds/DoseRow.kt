package com.sano.fasting.ui.meds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoTonalButton

/** One scheduled dose. Every action is a visible button; nothing needs a long press or a swipe. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DoseRow(
    dose: Health.Dose,
    nowMinute: Int,
    onChange: (Boolean?) -> Unit,
    modifier: Modifier = Modifier,
    onLater: (() -> Unit)? = null,
) {
    val status = Health.doseStatus(dose, nowMinute)
    val due = status == Health.DoseStatus.DUE_NOW || status == Health.DoseStatus.OVERDUE
    val statusColor = when (status) {
        Health.DoseStatus.OVERDUE -> MaterialTheme.colorScheme.error
        Health.DoseStatus.DUE_NOW, Health.DoseStatus.TAKEN -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(dose.med.name, style = if (due) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
        val detail = listOf(dose.med.dose, dose.med.instructions, dose.med.purpose.takeIf { due }.orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")
        if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "${Format.minuteOfDay(dose.slot)} · ${Health.doseStatusLabel(dose, nowMinute)}",
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = statusColor,
        )
        FlowRow(
            Modifier.padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                dose.log != null -> SanoTonalButton("Undo", onClick = { onChange(null) })
                due -> {
                    SanoPrimaryButton("Taken", onClick = { onChange(true) }, icon = Icons.Rounded.Check, height = 56.dp)
                    if (onLater != null) SanoTonalButton("In 10 min", onClick = onLater, height = 56.dp)
                    SanoTonalButton("Skip", onClick = { onChange(false) }, accent = MaterialTheme.colorScheme.onSurfaceVariant, height = 56.dp)
                }
                else -> {
                    SanoTonalButton("Taken early", onClick = { onChange(true) })
                    SanoTonalButton("Skip", onClick = { onChange(false) }, accent = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
