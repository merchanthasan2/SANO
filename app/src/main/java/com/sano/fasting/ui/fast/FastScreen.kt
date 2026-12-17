package com.sano.fasting.ui.fast

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.durationMillis
import com.sano.fasting.data.reachedGoal
import com.sano.fasting.data.targetMillis
import com.sano.fasting.domain.FastingPlans
import com.sano.fasting.domain.FastingStage
import com.sano.fasting.domain.FastingStages
import com.sano.fasting.domain.Format
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.HealthProfile
import com.sano.fasting.ui.home.ProfileCard
import com.sano.fasting.ui.home.TodayCard
import com.sano.fasting.ui.Visuals
import com.sano.fasting.ui.components.DateTimePickerDialog
import com.sano.fasting.ui.components.HeroCard
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.KairoCelebrationBurst
import com.sano.fasting.ui.components.KairoChronographOrb
import com.sano.fasting.ui.components.KairoRollingText
import com.sano.fasting.ui.components.KairoWaterWave
import com.sano.fasting.ui.components.LinearMeter
import com.sano.fasting.ui.components.MoodVectorMark
import com.sano.fasting.ui.components.Pill
import com.sano.fasting.ui.components.ProgressRing
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoSplitButton
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.StatTile
import com.sano.fasting.ui.components.kairoEntrance
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Sano
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun rememberNow(intervalMs: Long = 1000L): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        value = System.currentTimeMillis()
        delay(intervalMs - value % intervalMs)
    }
}

private enum class Phase { FASTING, EATING, READY }

@Composable
fun FastScreen(
    vm: SanoViewModel, s: UserSettings, openSettings: () -> Unit, openJournal: () -> Unit, openBody: () -> Unit,
    openHealth: () -> Unit = {}, openSetup: () -> Unit = {},
) {
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val completed by vm.completed.collectAsStateWithLifecycle()
    val waterToday by vm.waterToday.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val now by rememberNow()

    var showPlans by rememberSaveable { mutableStateOf(false) }
    var showEnd by rememberSaveable { mutableStateOf(false) }
    var editStart by rememberSaveable { mutableStateOf(false) }
    var startEarlier by rememberSaveable { mutableStateOf(false) }
    var stageDetail by remember { mutableStateOf<FastingStage?>(null) }

    val last = completed.firstOrNull()
    val fast = active
    val eatEnd = last?.endTime?.plus(s.plan.eatHours * 3_600_000L)
    val phase = when {
        fast != null -> Phase.FASTING
        eatEnd != null && now < eatEnd -> Phase.EATING
        else -> Phase.READY
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()).format(LocalDate.now()).uppercase(),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        Format.greeting() + if (s.name.isNotBlank()) ", ${s.name.trim()}" else "",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
                if (stats.currentStreak > 0) Pill("${stats.currentStreak}", Brand.Coral, icon = Icons.Rounded.LocalFireDepartment)
                Spacer(Modifier.width(4.dp))
                SanoIconWell(icon = Icons.Rounded.Settings, contentDescription = "Settings", onClick = openSettings)
            }
        }

        item {
            HeroCard(Modifier.fillMaxWidth().kairoEntrance(0)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val (label, color) = when (phase) {
                        Phase.FASTING -> (if (fast!!.reachedGoal(now)) "GOAL REACHED" else "FASTING") to Brand.Mint
                        Phase.EATING -> "EATING WINDOW" to Brand.Amber
                        Phase.READY -> "READY TO FAST" to Brand.MintSoft
                    }
                    PulsingDot(color, animate = phase == Phase.FASTING)
                    Spacer(Modifier.width(8.dp))
                    Text(label, color = color, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Row(
                        Modifier.clip(CircleShape).background(Sano.extras.heroTile).clickable { showPlans = true }
                            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val planTitle = fast?.let { FastingPlans.resolve(it.planId, it.targetMinutes / 60).title } ?: s.plan.title
                        Text(planTitle, color = Color.White, style = MaterialTheme.typography.labelLarge)
                        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Color.White)
                    }
                }
                Spacer(Modifier.height(18.dp))
                FastRing(phase, fast, last, eatEnd, now, s)
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (phase) {
                        Phase.FASTING -> {
                            TimeTile("Started", Format.dayTime(fast!!.startTime), Modifier.weight(1f), editable = true) { editStart = true }
                            TimeTile(if (fast.reachedGoal(now)) "Goal reached" else "Goal", Format.dayTime(fast.startTime + fast.targetMillis), Modifier.weight(1f))
                        }
                        Phase.EATING -> {
                            TimeTile("Last fast", Format.duration(last!!.durationMillis()), Modifier.weight(1f))
                            TimeTile("Next fast", Format.dayTime(eatEnd!!), Modifier.weight(1f))
                        }
                        Phase.READY -> {
                            TimeTile("Plan", "${s.plan.fastHours}h fast · ${s.plan.eatHours}h eat", Modifier.weight(1f))
                            TimeTile("Usual start", Format.minuteOfDay(s.fastStartMinuteOfDay), Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                if (fast != null) {
                    SanoPrimaryButton(
                        "End fast", onClick = { showEnd = true }, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Stop,
                        colors = if (fast.reachedGoal(now)) Sano.extras.fastColors else listOf(Color(0xFFE9F5F0), Color.White),
                    )
                } else {
                    SanoSplitButton(
                        text = "Start fasting",
                        onPrimaryClick = { vm.startFast() },
                        onSecondaryClick = { startEarlier = true },
                        icon = Icons.Rounded.PlayArrow,
                        secondaryDesc = "Started earlier? Set start time",
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Tap arrow to log an earlier start time",
                        color = Brand.MintSoft.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        }

        item(key = "today") { TodayCard(vm, s, openHealth) }

        if (fast != null) {
            item { StageCard(fast.durationMillis(now)) { stageDetail = it } }
        } else {
            item { EatingCard(phase, s, openJournal) }
        }

        if (HealthArea.WATER in tracked) item { WaterCard(waterToday, s, onAdd = { vm.addWater() }, onUndo = { vm.undoWater() }) }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val latest = weights.lastOrNull()
                val start = s.startWeightKg ?: weights.firstOrNull()?.kg
                StatTile(
                    Icons.Rounded.MonitorWeight,
                    latest?.let { Format.weight(it.kg, s.unitSystem) } ?: "—",
                    if (latest != null && start != null) "${Format.weightDelta(latest.kg - start, s.unitSystem)} since start" else "Log your weight",
                    Brand.Teal, Modifier.weight(1f), onClick = openBody,
                )
                StatTile(
                    Icons.Rounded.LocalFireDepartment,
                    "${stats.currentStreak} day${if (stats.currentStreak == 1) "" else "s"}",
                    "Best streak ${stats.bestStreak}",
                    Brand.Coral, Modifier.weight(1f), onClick = openJournal,
                )
            }
        }

        val percent = HealthProfile.percent(tracked)
        if (percent < 100) item(key = "profile") { ProfileCard(percent, tracked.size, openSetup) }

        if (completed.isNotEmpty()) {
            item { SectionTitle("Recent fasts", action = "See all", onAction = openJournal) }
            items(completed.take(3), key = { it.id }) { RecentFastRow(it) }
        }

        item {
            Text(
                FastingStages.DISCLAIMER,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 8.dp, end = 8.dp),
            )
        }
    }

    if (showPlans) PlanSheet(current = fast?.planId ?: s.planId, customHours = s.customFastHours, onDismiss = { showPlans = false }) { id, h ->
        vm.choosePlan(id, h); showPlans = false
    }
    if (showEnd && fast != null) EndFastSheet(fast, onDismiss = { showEnd = false },
        onSave = { end, mood, note -> vm.endFast(end, mood, note); showEnd = false },
        onDiscard = { vm.discardActive(); showEnd = false })
    if (editStart && fast != null) DateTimePickerDialog(fast.startTime, "When did you start?", onDismiss = { editStart = false }) {
        vm.updateActiveStart(it); editStart = false
    }
    if (startEarlier) DateTimePickerDialog(System.currentTimeMillis(), "When did you start?", onDismiss = { startEarlier = false }) {
        vm.startFast(it.coerceAtMost(System.currentTimeMillis())); startEarlier = false
    }
    stageDetail?.let { st ->
        AlertDialog(
            onDismissRequest = { stageDetail = null },
            icon = { IconBadge(Visuals.stageIcon(st.kind), Visuals.stageColor(st.kind), size = 52.dp) },
            title = { Text("${st.startHour}h+ · ${st.title}", textAlign = TextAlign.Center) },
            text = { Text(st.description + "\n\n" + FastingStages.DISCLAIMER, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { stageDetail = null }) { Text("Got it") } },
        )
    }
}

@Composable
private fun PulsingDot(color: Color, animate: Boolean) {
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
    Box(Modifier.size(10.dp).clip(CircleShape).background(color.copy(alpha = if (animate) a else 1f)))
}

@Composable
private fun FastRing(phase: Phase, fast: FastEntity?, last: FastEntity?, eatEnd: Long?, now: Long, s: UserSettings) {
    val extras = Sano.extras
    val (progress, colors) = when (phase) {
        Phase.FASTING -> (fast!!.durationMillis(now).toFloat() / fast.targetMillis.coerceAtLeast(1)) to extras.fastColors
        Phase.EATING -> ((now - last!!.endTime!!).toFloat() / (eatEnd!! - last.endTime!!).coerceAtLeast(1)) to extras.eatColors
        Phase.READY -> 0f to extras.fastColors
    }
    val markers = if (fast != null) FastingStages.all.drop(1).map { it.startHour * 60f / fast.targetMinutes } else emptyList()
    val reached = phase == Phase.FASTING && fast?.reachedGoal(now) == true
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (reached) {
            KairoCelebrationBurst(trigger = true, modifier = Modifier.size(280.dp))
        }
        KairoChronographOrb(
            progress = progress,
            active = phase == Phase.FASTING,
            reached = reached,
            colors = colors,
            stageFractions = markers,
            modifier = Modifier.fillMaxWidth().size(250.dp),
            stroke = 19.dp,
            trackColor = Color.White.copy(alpha = 0.10f),
            tickColor = Color.White.copy(alpha = 0.22f),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when (phase) {
                Phase.FASTING -> {
                    val elapsed = fast!!.durationMillis(now)
                    val stage = FastingStages.current(elapsed)
                    IconBadge(Visuals.stageIcon(stage.kind), Visuals.stageColor(stage.kind), size = 40.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("Elapsed", color = Brand.MintSoft, style = MaterialTheme.typography.labelLarge)
                    Text(Format.clock(elapsed), color = Color.White, style = MaterialTheme.typography.displayMedium.copy(fontSize = 44.sp))
                    val remaining = fast.targetMillis - elapsed
                    val pct = (elapsed * 100 / fast.targetMillis.coerceAtLeast(1)).toInt()
                    Text(
                        if (remaining > 0) "$pct% · ${Format.duration(remaining)} left" else "+${Format.duration(-remaining)} beyond goal",
                        color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Phase.EATING -> {
                    IconBadge(Icons.Rounded.Restaurant, Brand.Amber, size = 40.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("Eating window ends in", color = Brand.MintSoft, style = MaterialTheme.typography.labelLarge)
                    Text(Format.clock(eatEnd!! - now), color = Color.White, style = MaterialTheme.typography.displayMedium.copy(fontSize = 44.sp))
                    Text("Next fast at ${Format.time(eatEnd)}", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium)
                }
                Phase.READY -> {
                    IconBadge(Icons.Rounded.Schedule, Brand.Mint, size = 40.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("Your plan", color = Brand.MintSoft, style = MaterialTheme.typography.labelLarge)
                    Text(s.plan.title, color = Color.White, style = MaterialTheme.typography.displayMedium.copy(fontSize = 48.sp))
                    Text("${s.plan.name} · ${s.plan.fastHours}h goal", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun TimeTile(label: String, value: String, modifier: Modifier = Modifier, editable: Boolean = false, onClick: (() -> Unit)? = null) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(Sano.extras.heroTile)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Brand.MintSoft, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            if (editable) Icon(Icons.Rounded.Edit, "Edit", tint = Brand.MintSoft, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.height(2.dp))
        Text(value, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1)
    }
}

@Composable
private fun StageCard(elapsed: Long, onStage: (FastingStage) -> Unit) {
    val stage = FastingStages.current(elapsed)
    val next = FastingStages.next(elapsed)
    val color = Visuals.stageColor(stage.kind)
    SanoCard(Modifier.fillMaxWidth(), onClick = { onStage(stage) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Visuals.stageIcon(stage.kind), color, size = 48.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("CURRENT STAGE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stage.title, style = MaterialTheme.typography.titleLarge)
            }
            Pill(stage.headline, color)
        }
        Spacer(Modifier.height(10.dp))
        Text(stage.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (next != null) {
            Spacer(Modifier.height(14.dp))
            val span = (next.startHour - stage.startHour) * 3_600_000L
            LinearMeter((elapsed - stage.startHour * 3_600_000L).toFloat() / span, color)
            Spacer(Modifier.height(6.dp))
            Text(
                "Next: ${next.title} in ${Format.duration(next.startHour * 3_600_000L - elapsed)}",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(14.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(FastingStages.all) { st ->
                val reached = elapsed >= st.startHour * 3_600_000L
                val c = Visuals.stageColor(st.kind)
                Column(
                    Modifier.width(78.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (st == stage) c.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(if (st == stage) 1.5.dp else 0.dp, if (st == stage) c else Color.Transparent, RoundedCornerShape(16.dp))
                        .clickable { onStage(st) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Visuals.stageIcon(st.kind), null, tint = if (reached) c else MaterialTheme.colorScheme.outline, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(4.dp))
                    Text("${st.startHour}h", style = MaterialTheme.typography.labelLarge, color = if (reached) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline)
                    Text(st.headline, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun EatingCard(phase: Phase, s: UserSettings, openJournal: () -> Unit) {
    SanoCard(Modifier.fillMaxWidth(), onClick = openJournal) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Restaurant, Brand.Amber, size = 48.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(if (phase == Phase.EATING) "Eat mindfully" else "Prepare for your fast", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (phase == Phase.EATING) "Break your fast with protein, fibre and healthy fats. Tap to log your meal."
                    else "A balanced last meal and a glass of water make the first hours easier.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Rounded.Add, "Log meal", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun WaterCard(ml: Int, s: UserSettings, onAdd: () -> Unit, onUndo: () -> Unit) {
    val water = Sano.extras.water
    val pct = (ml.toFloat() / s.waterGoalMl.coerceAtLeast(1)).coerceIn(0f, 1f)
    SanoCard(Modifier.fillMaxWidth().kairoEntrance(2), accent = water) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.WaterDrop, water, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Hydration", style = MaterialTheme.typography.titleMedium)
                KairoRollingText(
                    text = "${Format.water(ml, s.unitSystem)} of ${Format.water(s.waterGoalMl, s.unitSystem)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SanoIconWell(Icons.Rounded.Remove, "Remove glass", onClick = onUndo, enabled = ml > 0, tint = water)
            SanoIconWell(
                Icons.Rounded.Add,
                "Add glass",
                onClick = onAdd,
                tint = Color.White,
                containerColor = water,
                borderColor = water,
            )
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(26.dp)) {
            KairoWaterWave(progress = pct, color = water, modifier = Modifier.matchParentSize(), cornerRadius = 13.dp, showBubbles = true)
            Text(
                text = if (ml >= s.waterGoalMl) "Goal reached" else "${(pct * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (pct > 0.52f) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

@Composable
private fun RecentFastRow(f: FastEntity) {
    val reached = f.reachedGoal()
    SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                progress = (f.durationMillis().toFloat() / f.targetMillis.coerceAtLeast(1)),
                colors = if (reached) Sano.extras.fastColors else Sano.extras.eatColors,
                modifier = Modifier.size(44.dp), strokeWidth = 5.dp, tickColor = Color.Transparent,
            ) {
                if (reached) Icon(Icons.Rounded.CheckCircle, null, tint = Sano.extras.success, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(Format.duration(f.durationMillis()), style = MaterialTheme.typography.titleMedium)
                Text(
                    "${Format.dayTime(f.startTime)} · goal ${f.targetMinutes / 60}h",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            f.mood?.let { MoodVectorMark(index = it, accent = Visuals.moodColor(it), size = 26.dp, selected = true) }
        }
    }
}
