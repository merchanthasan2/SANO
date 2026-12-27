package com.sano.fasting.ui.care

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.ReminderEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.Care
import com.sano.fasting.domain.CareItem
import com.sano.fasting.domain.CareTopic
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.LifeStage
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.BlockShape
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoChoicePill
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoSwitch
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.SnapGap
import com.sano.fasting.ui.components.VitaIcon
import com.sano.fasting.ui.components.pieceShape
import com.sano.fasting.ui.theme.Hue
import java.time.LocalDate

val CareTopic.hue: Hue get() = when (this) { CareTopic.WOMEN -> Hue.WOMEN; CareTopic.MEN -> Hue.MEN; CareTopic.SENIOR -> Hue.SENIOR }
val CareTopic.icon: String get() = when (this) { CareTopic.WOMEN -> "womens_health"; CareTopic.MEN -> "mens_health"; CareTopic.SENIOR -> "senior_care" }

private fun CareItem.reminder(today: LocalDate) = ReminderEntity(
    title = title, kind = kind.key, frequency = cadence.key, minuteOfDay = minuteOfDay, daysOfWeek = today.dayOfWeek.value.toString(),
    dayOfMonth = today.dayOfMonth, monthOfYear = today.monthValue,
)

@Composable
fun CareScreen(vm: SanoViewModel, s: UserSettings, topic: CareTopic, openCycle: () -> Unit) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val stages = profile?.stages.orEmpty()
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            val c = topic.hue.colors
            Box(Modifier.fillMaxWidth().heightIn(min = 168.dp).clip(BlockShape).background(c.fill)) {
                // The portrait stands on the bottom edge.
                VitaIcon(topic.icon, topic.hue, Modifier.align(Alignment.BottomEnd).padding(end = 8.dp).offset(y = 12.dp), size = 148.dp, onFill = true)
                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(0.58f).padding(start = 20.dp, top = 20.dp, bottom = 20.dp)) {
                    Text(topic.title, style = MaterialTheme.typography.headlineMedium, color = c.onFill, modifier = Modifier.semantics { heading() })
                    Text(topic.subtitle, style = MaterialTheme.typography.bodyMedium, color = c.onFill)
                }
            }
        }
        if (topic == CareTopic.WOMEN && LifeStage.PREGNANT !in stages) {
            item { PeriodCareCard(vm, s) }
            item { SanoTonalButton("Open period calendar", onClick = openCycle, modifier = Modifier.fillMaxWidth(), height = 56.dp) }
        }
        items(Care.items(topic, stages), key = { it.title }) { item ->
            val existing = reminders.firstOrNull { it.title == item.title }
            val on = existing?.enabled == true
            val c = topic.hue.colors
            val fill by animateColorAsState(if (on) c.fill else MaterialTheme.colorScheme.surface, label = "reminder")
            Column(verticalArrangement = Arrangement.spacedBy(SnapGap)) {
                Row(Modifier.fillMaxWidth().clip(pieceShape(first = true, last = false)).background(MaterialTheme.colorScheme.surface).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    VitaIcon(item.icon, topic.hue, size = 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                        Text(item.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clip(pieceShape(first = false, last = true)).background(fill).toggleable(on, role = Role.Switch) { v ->
                        when {
                            existing != null -> vm.toggleReminder(existing, v)
                            v -> vm.saveReminder(item.reminder(LocalDate.now()))
                        }
                    }.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Remind me ${item.cadence.label.lowercase()}", style = MaterialTheme.typography.titleSmall, color = if (on) c.onFill else MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    SanoSwitch(on, onCheckedChange = null)
                }
            }
        }
        item { Text(Care.NOTE, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** A quiet timer for changing a pad, tampon or cup. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodCareCard(vm: SanoViewModel, s: UserSettings) {
    val running = s.periodCareChangedAt > 0L
    SanoCard(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            VitaIcon("pad", Hue.WOMEN, size = 44.dp)
            Column(Modifier.weight(1f)) {
                Text("Pad and tampon timer", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (running) "Changed at ${Format.time(s.periodCareChangedAt)}. Next change by ${Format.time(s.periodCareChangedAt + s.periodCareHours * 3_600_000L)}."
                    else "Get a discreet reminder to change. Never leave a tampon in for more than 8 hours.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        FlowRow(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(4, 6, 8).forEach { h -> SanoChoicePill("$h hours", selected = s.periodCareHours == h, onClick = { vm.updateSettings { it.copy(periodCareHours = h) } }) }
        }
        SanoPrimaryButton(if (running) "Changed again" else "Changed just now", onClick = { vm.updateSettings { it.copy(periodCareChangedAt = System.currentTimeMillis()) } },
            modifier = Modifier.fillMaxWidth(), height = 56.dp)
        if (running) SanoTonalButton("Stop reminding me", onClick = { vm.updateSettings { it.copy(periodCareChangedAt = 0L) } }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), height = 52.dp)
    }
}
