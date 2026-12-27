package com.sano.fasting.ui.meds

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.ui.components.CapsuleButton
import com.sano.fasting.ui.components.PieceRow
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.SnapGap
import com.sano.fasting.ui.components.VitaIcon
import com.sano.fasting.ui.theme.Hue
import com.sano.fasting.ui.theme.LocalSimpleMode

/** "Blood pressure" becomes "blood pressure" after a comma, but "HIV" keeps its capitals. */
private fun midSentence(s: String) = if (s.drop(1).any { it.isUpperCase() }) s else s.replaceFirstChar(Char::lowercase)

private fun details(d: Health.Dose) = listOf(d.med.dose, midSentence(d.med.instructions), d.med.purpose.trim().let { p ->
    if (p.isEmpty()) "" else "for " + midSentence(p)
}).filter { it.isNotBlank() }.joinToString(", ")

fun Health.DoseStatus.needsAnswer() = this == Health.DoseStatus.DUE_NOW || this == Health.DoseStatus.OVERDUE

/** A dose that needs an answer: the only thing in the app that gets a full marigold block. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DoseBlock(dose: Health.Dose, nowMinute: Int, onChange: (Boolean?) -> Unit, onLater: () -> Unit, modifier: Modifier = Modifier) {
    val c = Hue.MEDICINES.colors
    val large = LocalDensity.current.fontScale >= 1.3f || LocalSimpleMode.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(SnapGap)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp, 24.dp, 6.dp, 6.dp)).background(c.fill).padding(16.dp, 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            VitaIcon("medicines", Hue.MEDICINES, size = 44.dp, onFill = true)
            Column(Modifier.weight(1f)) {
                Text(dose.med.name, style = MaterialTheme.typography.headlineSmall, color = c.onFill)
                details(dose).takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.onFill) }
                Text("${Format.minuteOfDay(dose.slot)}, ${Health.doseStatusLabel(dose, nowMinute).replaceFirstChar(Char::lowercase)}", style = MaterialTheme.typography.labelLarge, color = c.onFill)
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp, 6.dp, 24.dp, 24.dp)).background(c.fill).padding(12.dp, 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // "Taken" gets a line of its own when the text is large.
            CapsuleButton("Taken", { onChange(true) }, c.onFill, Color.White, if (large) Modifier.fillMaxWidth() else Modifier.weight(1.5f), padding = 10.dp)
            CapsuleButton("In 10 min", onLater, c.fill, c.onFill, Modifier.weight(1.3f), outline = c.onFill, padding = 8.dp)
            CapsuleButton("Skip", { onChange(false) }, c.fill, c.onFill, Modifier.weight(0.9f), padding = 8.dp)
        }
    }
}

/** A dose that can wait or is already answered. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DosePiece(shape: Shape, dose: Health.Dose, nowMinute: Int, onChange: (Boolean?) -> Unit) {
    val status = if (dose.log == null) Format.minuteOfDay(dose.slot) else "${Format.minuteOfDay(dose.slot)}, ${Health.doseStatusLabel(dose, nowMinute).replaceFirstChar(Char::lowercase)}"
    PieceRow(
        shape, dose.med.name, listOf(details(dose), status).filter { it.isNotEmpty() }.joinToString("\n"), if (dose.slot >= 21 * 60) "sleep" else "medicines",
        if (dose.slot >= 21 * 60) Hue.FASTING else Hue.MEDICINES,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (dose.taken) Icon(Icons.Rounded.Check, null, tint = Hue.STEPS.colors.ink, modifier = Modifier.size(26.dp))
            if (dose.log != null) SanoTonalButton("Undo", onClick = { onChange(null) })
            else SanoTonalButton("Take now", onClick = { onChange(true) })
        }
    }
}
