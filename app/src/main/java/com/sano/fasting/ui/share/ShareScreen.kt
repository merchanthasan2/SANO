package com.sano.fasting.ui.share

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.durationMillis
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.VitalType
import com.sano.fasting.health.HealthConnectStatus
import com.sano.fasting.health.HealthConnectSync
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.health.HealthVisuals
import java.text.NumberFormat
import java.time.LocalDate

@Composable
fun ShareScreen(vm: SanoViewModel, s: UserSettings) {
    val context = LocalContext.current
    val steps by vm.steps.collectAsStateWithLifecycle()
    val water by vm.waterToday.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val vitals by vm.vitals.collectAsStateWithLifecycle()
    val meds by vm.medications.collectAsStateWithLifecycle()
    val logs by vm.medLogs.collectAsStateWithLifecycle()
    val fasts by vm.completed.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshSteps() }
    val askSteps = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { vm.refreshSteps() }

    val today = LocalDate.now()
    val number = NumberFormat.getIntegerInstance()
    val items = buildList {
        steps?.let { days ->
            add(ShareItem("steps", "Steps today", number.format(days.last().second)))
            add(ShareItem("steps_week", "Steps in the last 7 days", number.format(days.sumOf { it.second }), "${number.format(days.sumOf { it.second } / days.size)} a day on average"))
        }
        if (water > 0) add(ShareItem("water", "Water today", Format.water(water, s.unitSystem), "Goal ${Format.water(s.waterGoalMl, s.unitSystem)}"))
        fasts.firstOrNull()?.let { add(ShareItem("fast", "Last fast", Format.duration(it.durationMillis(it.endTime ?: it.startTime)), Format.date(it.startTime))) }
        val doses = Health.dosesOn(today, meds, logs)
        if (doses.isNotEmpty()) add(ShareItem("meds", "Medicines today", "${doses.count { it.taken }} of ${doses.size} taken", sensitive = true))
        weights.lastOrNull()?.let { last ->
            add(ShareItem("weight", "Weight", Format.weight(last.kg, s.unitSystem), Format.date(last.time), sensitive = true))
            val start = s.startWeightKg
            if (start != null) add(ShareItem("weight_change", "Weight change", Format.weightDelta(last.kg - start, s.unitSystem), "since I started"))
        }
        listOf(VitalType.BLOOD_PRESSURE, VitalType.GLUCOSE, VitalType.HEART_RATE).forEach { t ->
            vitals.lastOrNull { it.type == t.key && HealthVisuals.isComparable(it) }?.let {
                add(ShareItem(t.key, t.title, "${HealthVisuals.value(it, s.unitSystem, s.glucoseUnit)} ${HealthVisuals.unit(t, s.unitSystem, s.glucoseUnit)}", Format.date(it.time), sensitive = true))
            }
        }
    }

    // Nothing is chosen in advance, so nothing personal goes out by accident.
    var chosen by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val picked = items.filter { it.key in chosen }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Text("Share my progress", style = MaterialTheme.typography.headlineMedium) }
        item { Text("Choose up to ${ShareCard.MAX_ITEMS} things for the picture. You'll see it before you send it.", style = MaterialTheme.typography.bodyLarge) }
        if (steps == null && HealthConnectSync.sdkStatus(context) == HealthConnectStatus.AVAILABLE) item {
            SanoTonalButton("Add my steps", onClick = { askSteps.launch(setOf(HealthConnectSync.STEPS_PERMISSION)) }, modifier = Modifier.fillMaxWidth(), height = 56.dp)
        }
        item {
            SanoCard(Modifier.fillMaxWidth()) {
                if (items.isEmpty()) Text("There is nothing to share yet. Log something, or add your steps.", style = MaterialTheme.typography.bodyLarge)
                items.forEach { item ->
                    val on = item.key in chosen
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 60.dp).toggleable(on, enabled = on || picked.size < ShareCard.MAX_ITEMS, role = Role.Checkbox) {
                            chosen = if (it) chosen + item.key else chosen - item.key
                        },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(on, onCheckedChange = null, enabled = on || picked.size < ShareCard.MAX_ITEMS)
                        Column(Modifier.weight(1f)) {
                            Text(item.label, style = MaterialTheme.typography.titleSmall)
                            Text(if (item.sensitive) "${item.value} · private health detail" else item.value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (picked.isNotEmpty()) {
            item {
                val picture = remember(picked) { ShareCard.draw(context, "My health", Format.date(System.currentTimeMillis()), picked) }
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Image(
                        picture.asImageBitmap(), "Preview: " + picked.joinToString { "${it.label} ${it.value}" },
                        Modifier.fillMaxWidth().aspectRatio(ShareCard.WIDTH / ShareCard.HEIGHT.toFloat()).clip(RoundedCornerShape(20.dp)),
                    )
                    if (picked.any { it.sensitive }) Text(
                        "This picture includes private health details. Once shared, you can't take it back.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
                    )
                    SanoPrimaryButton("Share picture", onClick = {
                        runCatching { ShareCard.share(context, picture) }.onFailure { vm.toast("Couldn't make the picture: ${it.message}") }
                    }, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Share, height = 60.dp)
                }
            }
        }
    }
}
