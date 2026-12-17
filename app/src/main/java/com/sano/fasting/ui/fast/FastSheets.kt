package com.sano.fasting.ui.fast

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sano.fasting.data.FastEntity
import com.sano.fasting.domain.FastingPlan
import com.sano.fasting.domain.FastingPlans
import com.sano.fasting.domain.FastingStages
import com.sano.fasting.domain.Format
import com.sano.fasting.ui.Visuals
import com.sano.fasting.ui.components.DateTimePickerDialog
import com.sano.fasting.ui.components.GradientButton
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.KairoCelebrationBurst
import com.sano.fasting.ui.components.MoodVectorMark
import com.sano.fasting.ui.components.ProgressRing
import com.sano.fasting.ui.components.sanoPress
import com.sano.fasting.ui.theme.Sano
import kotlin.math.roundToInt

@Composable
fun PlanSheet(current: String, customHours: Int, onDismiss: () -> Unit, onSelect: (String, Int) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selected by rememberSaveable { mutableStateOf(current) }
    var hours by remember { mutableFloatStateOf(customHours.toFloat()) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text("Choose your plan", style = MaterialTheme.typography.headlineSmall)
            Text("Start gentle and build up. You can change plans any time.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            FastingPlans.presets.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                    row.forEach { p -> PlanCard(p, p.id == selected, Modifier.weight(1f)) { selected = p.id } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            val custom = FastingPlans.custom(hours.roundToInt())
            PlanCard(custom, selected == "custom", Modifier.fillMaxWidth()) { selected = "custom" }
            if (selected == "custom") {
                Text("Fasting goal: ${hours.roundToInt()} hours", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
                Slider(value = hours, onValueChange = { hours = it }, valueRange = 12f..72f, steps = 59)
            }
            Spacer(Modifier.height(16.dp))
            GradientButton("Use this plan", onClick = { onSelect(selected, hours.roundToInt()) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun PlanCard(p: FastingPlan, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = if (selected) primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = primary)
            }
            Text(p.name, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(10.dp))
            val total = (p.fastHours + p.eatHours).toFloat()
            Row(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)) {
                Box(Modifier.weight(p.fastHours / total).height(8.dp).background(Sano.extras.fastColors[1]))
                Box(Modifier.weight(p.eatHours / total).height(8.dp).background(Sano.extras.eatColors[0]))
            }
            Spacer(Modifier.height(8.dp))
            Text(p.level.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (selected) {
                Spacer(Modifier.height(6.dp))
                Text(p.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun EndFastSheet(
    fast: FastEntity,
    onDismiss: () -> Unit,
    onSave: (end: Long, mood: Int?, note: String?) -> Unit,
    onDiscard: () -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var end by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var mood by rememberSaveable { mutableStateOf<Int?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var pickEnd by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    val duration = (end - fast.startTime).coerceAtLeast(0)
    val pct = duration.toFloat() / (fast.targetMinutes * 60_000L).coerceAtLeast(1)
    val reached = pct >= 1f
    val stage = FastingStages.current(duration)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (reached) {
                    KairoCelebrationBurst(trigger = true, modifier = Modifier.size(200.dp))
                }
                ProgressRing(pct, if (reached) Sano.extras.fastColors else Sano.extras.eatColors, Modifier.size(150.dp), strokeWidth = 12.dp, tickColor = Color.Transparent) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(Format.duration(duration), style = MaterialTheme.typography.headlineSmall)
                        Text("${(pct * 100).roundToInt()}% of goal", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(if (reached) "Goal complete" else "Ending early?", style = MaterialTheme.typography.headlineSmall)
            Text(
                if (reached) "You reached your ${fast.targetMinutes / 60}h goal and made it to ${stage.title.lowercase()}."
                else "Every fast counts. You made it to ${stage.title.lowercase()} — listen to your body.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Started", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Format.dayTime(fast.startTime), style = MaterialTheme.typography.titleSmall)
                }
                Column(Modifier.weight(1f)) {
                    Text("Ended", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Format.dayTime(end), style = MaterialTheme.typography.titleSmall)
                }
                TextButton(onClick = { pickEnd = true }) { Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Edit") }
            }
            Spacer(Modifier.height(18.dp))
            Text("How do you feel?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Visuals.moodLabels.forEachIndexed { i, label ->
                    val sel = mood == i
                    val tone = Visuals.moodColor(i)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            onClick = { mood = if (sel) null else i },
                            shape = CircleShape,
                            color = if (sel) tone.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = if (sel) BorderStroke(1.8.dp, tone) else BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.size(54.dp).sanoPress(sel, scaleDown = 0.96f),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                MoodVectorMark(index = i, accent = if (sel) tone else MaterialTheme.colorScheme.onSurfaceVariant, size = 30.dp, selected = sel)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(label, style = MaterialTheme.typography.labelSmall, color = if (sel) tone else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = note, onValueChange = { note = it }, label = { Text("Notes (optional)") },
                placeholder = { Text("Energy, hunger, sleep…") }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, maxLines = 4,
            )
            Spacer(Modifier.height(18.dp))
            GradientButton("Save fast", onClick = { onSave(end, mood, note) }, modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.CheckCircle, colors = if (reached) Sano.extras.fastColors else Sano.extras.eatColors)
            TextButton(onClick = { confirmDiscard = true }) { Text("Discard this fast", color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(12.dp))
        }
    }
    if (pickEnd) DateTimePickerDialog(end, "When did you end?", onDismiss = { pickEnd = false }) {
        end = it.coerceIn(fast.startTime + 60_000L, System.currentTimeMillis()); pickEnd = false
    }
    if (confirmDiscard) AlertDialog(
        onDismissRequest = { confirmDiscard = false },
        icon = { IconBadge(Icons.Rounded.Edit, MaterialTheme.colorScheme.error) },
        title = { Text("Discard fast?") },
        text = { Text("This fast won't be saved to your history.") },
        confirmButton = { TextButton(onClick = { confirmDiscard = false; onDiscard() }) { Text("Discard", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep") } },
    )
}
