package com.sano.fasting.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.ThemeMode
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.domain.AreaGroup
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.GlucoseUnit
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.HealthProfile
import com.sano.fasting.domain.LabCatalog
import com.sano.fasting.domain.ReportCategories
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.body.MeasurementSheet
import com.sano.fasting.ui.components.Confetti
import com.sano.fasting.ui.components.DecimalField
import com.sano.fasting.ui.components.GradientButton
import com.sano.fasting.ui.components.ProgressRing
import com.sano.fasting.ui.components.parseDecimal
import com.sano.fasting.ui.health.HealthVisuals
import com.sano.fasting.ui.health.MedicationSheet
import com.sano.fasting.ui.health.VitalSheet
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.SanoTheme

/** One question in the quick-start part of the wizard. */
private enum class Ask { MEAL_REMINDERS, WATER_GOAL, WEIGHT, GLUCOSE_UNIT, LAST_TEST, ADD_ENTRY }

private data class Step(val area: HealthArea, val ask: Ask) {
    fun encode() = "${area.key}|${ask.name}"
    companion object {
        fun decode(s: String): Step? = s.split('|').takeIf { it.size == 2 }?.let { (a, k) ->
            HealthArea.of(a)?.let { area -> runCatching { Step(area, Ask.valueOf(k)) }.getOrNull() }
        }
    }
}

private val Ink = Color(0xFF0B201A)

/**
 * "Build your health profile": pick the areas to track (each one adds to a 100 % score), then answer a
 * few one-tap questions so reminders and due dates work straight away.
 */
@Composable
fun HealthSetupScreen(vm: SanoViewModel, s: UserSettings, onClose: () -> Unit) {
    SanoTheme(mode = ThemeMode.DARK) { Content(vm, s, onClose) }
}

@Composable
private fun Content(vm: SanoViewModel, s: UserSettings, onClose: () -> Unit) {
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val measurements by vm.measurements.collectAsStateWithLifecycle()
    val vitals by vm.vitals.collectAsStateWithLifecycle()
    val labs by vm.labResults.collectAsStateWithLifecycle()
    val meds by vm.medications.collectAsStateWithLifecycle()
    val reports by vm.reports.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    var selectedKeys by rememberSaveable { mutableStateOf((s.trackedAreas ?: tracked.map { it.key }).toList()) }
    val selected = selectedKeys.mapNotNull { HealthArea.of(it) }.toSet()
    var touched by rememberSaveable { mutableStateOf(false) }
    // Before the first choice, start from what the person already uses (data loads a moment after opening).
    LaunchedEffect(tracked) { if (!touched && s.trackedAreas == null) selectedKeys = tracked.map { it.key } }
    var stepKeys by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val steps = stepKeys.mapNotNull { Step.decode(it) }
    // 0 = picker, 1..steps.size = questions, steps.size + 1 = done
    var page by rememberSaveable { mutableIntStateOf(0) }
    var confettiKey by remember { mutableStateOf<Int?>(null) }
    var sheetFor by remember { mutableStateOf<HealthArea?>(null) }

    val percent = HealthProfile.percent(selected)
    LaunchedEffect(percent, page) {
        if (percent == 100 && (page == 0 || page > steps.size)) confettiKey = (confettiKey ?: 0) + 1
    }

    fun buildSteps(): List<Step> = buildList {
        fun hasLabs(area: HealthArea) = labs.any { (LabCatalog.of(it.marker)?.group)?.let { g -> g in area.labGroups } == true }
        fun hasVital(t: VitalType) = vitals.any { it.type == t.key }
        HealthArea.entries.filter { it in selected }.forEach { a ->
            when (a) {
                HealthArea.MEALS -> add(Step(a, Ask.MEAL_REMINDERS))
                HealthArea.WATER -> add(Step(a, Ask.WATER_GOAL))
                HealthArea.WEIGHT -> if (weights.isEmpty()) add(Step(a, Ask.WEIGHT))
                HealthArea.MEASUREMENTS -> if (measurements.isEmpty()) add(Step(a, Ask.ADD_ENTRY))
                HealthArea.BLOOD_PRESSURE -> if (!hasVital(VitalType.BLOOD_PRESSURE)) add(Step(a, Ask.ADD_ENTRY))
                HealthArea.GLUCOSE -> {
                    add(Step(a, Ask.GLUCOSE_UNIT))
                    if (!hasLabs(a) && a.key !in s.lastTested) add(Step(a, Ask.LAST_TEST))
                }
                HealthArea.THYROID, HealthArea.CHOLESTEROL, HealthArea.ORGANS, HealthArea.VITAMINS ->
                    if (!hasLabs(a) && a.key !in s.lastTested) add(Step(a, Ask.LAST_TEST))
                HealthArea.MEDICINES -> if (meds.isEmpty()) add(Step(a, Ask.ADD_ENTRY))
                HealthArea.CHECKUPS -> if (reports.none { it.category == ReportCategories.CHECKUP } && a.key !in s.lastTested) add(Step(a, Ask.LAST_TEST))
                else -> Unit
            }
        }
    }

    fun close() { vm.finishHealthSetup(selected); onClose() }
    fun next() { page = (page + 1).coerceAtMost(steps.size + 1) }
    fun toggle(a: HealthArea) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        touched = true
        selectedKeys = if (a in selected) selectedKeys - a.key else selectedKeys + a.key
    }

    BackHandler { if (page > 0) page-- else close() }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Brand.ForestTile, Brand.Forest, Color(0xFF0B1714))))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            // Top bar: close, step progress, skip
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = ::close) { Icon(Icons.Rounded.Close, "Close", tint = Color.White) }
                Row(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val total = steps.size + 2
                    repeat(total) { i ->
                        val on = i <= page
                        val c by animateColorAsState(if (on) Brand.Mint else Color.White.copy(alpha = 0.18f), label = "seg")
                        Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(c))
                    }
                }
                if (page in 1..steps.size) TextButton(onClick = ::next) { Text("Skip", color = Color.White.copy(alpha = 0.75f)) }
                else Spacer(Modifier.width(56.dp))
            }

            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally { it * dir / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it * dir / 3 } + fadeOut())
                },
                modifier = Modifier.weight(1f),
                label = "wizard",
            ) { p ->
                when {
                    p == 0 -> Picker(selected, percent, onToggle = ::toggle, onAll = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        touched = true
                        selectedKeys = if (selected.size == HealthArea.entries.size) HealthArea.CORE.map { it.key }
                        else HealthArea.entries.map { it.key }
                    })
                    p <= steps.size -> Question(steps[p - 1], s, vm, onAnswered = ::next, onAdd = { sheetFor = it })
                    else -> Done(selected, percent, onTrackAll = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        selectedKeys = HealthArea.entries.map { it.key }
                        vm.setTracked(HealthArea.entries.toSet())
                        stepKeys = emptyList()
                        page = 1
                    })
                }
            }

            // Bottom action
            Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
                when {
                    page == 0 -> GradientButton(
                        if (selected.isEmpty()) "Pick at least one" else "Continue · ${selected.size} areas",
                        onClick = {
                            vm.setTracked(selected)
                            stepKeys = buildSteps().map { it.encode() }
                            page = 1
                        },
                        enabled = selected.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    )
                    page > steps.size -> GradientButton("Let's go", onClick = ::close, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Check)
                    else -> Text(
                        "Step $page of ${steps.size} · one tap and you're on to the next",
                        style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp), textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Confetti(confettiKey)
    }

    when (sheetFor) {
        HealthArea.BLOOD_PRESSURE -> VitalSheet(VitalType.BLOOD_PRESSURE, s.unitSystem, s.glucoseUnit, null,
            onDismiss = { sheetFor = null }, onSave = { vm.saveVital(it); sheetFor = null; next() })
        HealthArea.MEDICINES -> MedicationSheet(null, onDismiss = { sheetFor = null }, onSave = { vm.saveMed(it); sheetFor = null; next() })
        HealthArea.MEASUREMENTS -> MeasurementSheet(null, s.unitSystem, onDismiss = { sheetFor = null }) { vm.saveMeasurement(it); sheetFor = null; next() }
        else -> Unit
    }
}

// ---------------------------------------------------------------- Picker

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Picker(selected: Set<HealthArea>, percent: Int, onToggle: (HealthArea) -> Unit, onAll: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(8.dp))
        Text("What should Sano look after?", style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            "Tap everything you'd like to track. Each area you add fills your health profile.",
            style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.72f), textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        ScoreRing(percent, Modifier.size(150.dp))
        Spacer(Modifier.height(10.dp))
        Text(HealthProfile.cheer(percent), style = MaterialTheme.typography.titleSmall, color = Brand.Mint, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        val all = selected.size == HealthArea.entries.size
        Row(
            Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.10f)).clickable(onClick = onAll)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (all) Icons.Rounded.Close else Icons.Rounded.DoneAll, null, tint = Brand.Lime, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (all) "Back to the essentials" else "Track everything · 100%", color = Color.White, style = MaterialTheme.typography.labelLarge)
        }

        AreaGroup.entries.forEach { g ->
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(g.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(g.subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f))
                }
                val areas = HealthArea.entries.filter { it.group == g }
                Text("${areas.count { it in selected }}/${areas.size}", style = MaterialTheme.typography.labelLarge, color = Brand.MintSoft)
            }
            Spacer(Modifier.height(10.dp))
            HealthArea.entries.filter { it.group == g }.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    row.forEach { a -> AreaTile(a, a in selected, Modifier.weight(1f)) { onToggle(a) } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "You can change this any time from Health or Settings.",
            style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.5f), textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun ScoreRing(percent: Int, modifier: Modifier = Modifier, stroke: androidx.compose.ui.unit.Dp = 13.dp, light: Boolean = true) {
    if (stroke <= 8.dp) {
        // Small rings: a plain gradient arc, no tick marks.
        val p by animateFloatAsState(percent / 100f, androidx.compose.animation.core.tween(900), label = "score")
        val track = if (light) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHighest
        Box(modifier, contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                val w = stroke.toPx()
                val tl = androidx.compose.ui.geometry.Offset(w / 2, w / 2)
                val sz = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
                drawArc(track, 0f, 360f, false, tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
                if (p > 0f) drawArc(
                    Brush.sweepGradient(listOf(Brand.Teal, Brand.Mint, Brand.Lime, Brand.Teal)), -90f, 360f * p, false, tl, sz,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
            Text(
                if (stroke <= 4.dp) "$percent" else "$percent%", fontWeight = FontWeight.Bold,
                style = if (stroke <= 4.dp) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleSmall,
                color = if (light) Color.White else MaterialTheme.colorScheme.onSurface,
            )
        }
        return
    }
    ProgressRing(
        percent / 100f, listOf(Brand.Teal, Brand.Mint, Brand.Lime), modifier, strokeWidth = stroke,
        trackColor = if (light) Color.White.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceContainerHighest,
        tickColor = if (light) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "$percent%", fontWeight = FontWeight.Bold,
                style = if (stroke > 8.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleSmall,
                color = if (light) Color.White else MaterialTheme.colorScheme.onSurface,
            )
            if (stroke > 8.dp) Text("profile", style = MaterialTheme.typography.labelSmall, color = if (light) Brand.MintSoft else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AreaTile(area: HealthArea, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color = HealthVisuals.areaColor(area)
    val scale by animateFloatAsState(if (selected) 1f else 0.96f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow), label = "tile")
    val bg by animateColorAsState(if (selected) color.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f), label = "bg")
    val edge by animateColorAsState(if (selected) color.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f), label = "edge")
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clip(shape).background(bg).border(1.5.dp, edge, shape)
            .clickable(onClick = onClick).padding(14.dp),
    ) {
        // No emoji characters: render clean vector badge
        Column {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = if (selected) 0.25f else 0.14f)), contentAlignment = Alignment.Center) {
                Icon(HealthVisuals.areaIcon(area), null, tint = color, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(area.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                area.blurb, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.62f),
                maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        AnimatedVisibility(
            selected, Modifier.align(Alignment.TopEnd),
            enter = scaleIn(spring(dampingRatio = 0.4f)) + fadeIn(), exit = scaleOut() + fadeOut(),
        ) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, null, tint = Ink, modifier = Modifier.size(17.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- Questions

@Composable
private fun Question(step: Step, s: UserSettings, vm: SanoViewModel, onAnswered: () -> Unit, onAdd: (HealthArea) -> Unit) {
    val area = step.area
    val color = HealthVisuals.areaColor(area)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(28.dp))
        Box(Modifier.size(104.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(78.dp).clip(CircleShape).background(color.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                Icon(HealthVisuals.areaIcon(area), null, tint = color, modifier = Modifier.size(38.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(area.title.uppercase(), style = MaterialTheme.typography.labelLarge, color = color)
        Spacer(Modifier.height(6.dp))
        val (title, body) = copyFor(step)
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.72f), textAlign = TextAlign.Center)
        Spacer(Modifier.height(26.dp))

        when (step.ask) {
            Ask.MEAL_REMINDERS -> Choices(
                listOf("Yes, remind me" to true, "No thanks" to false), isOn = { it == s.remindMeals }, color = color,
            ) { yes -> vm.updateSettings { it.copy(remindMeals = yes) }; onAnswered() }

            Ask.WATER_GOAL -> {
                val options = if (s.unitSystem == UnitSystem.IMPERIAL) listOf(48, 64, 80, 100).map { (it * 29.5735).toInt() }
                else listOf(1500, 2000, 2500, 3000)
                Choices(options.map { Format.water(it, s.unitSystem) to it }, isOn = { it == options.minByOrNull { o -> kotlin.math.abs(o - s.waterGoalMl) } }, color = color) { ml ->
                    vm.updateSettings { it.copy(waterGoalMl = ml) }; onAnswered()
                }
            }

            Ask.GLUCOSE_UNIT -> Choices(
                listOf("mg/dL" to GlucoseUnit.MG_DL, "mmol/L" to GlucoseUnit.MMOL_L), isOn = { it == s.glucoseUnit }, color = color,
            ) { u -> vm.updateSettings { it.copy(glucoseUnit = u) }; onAnswered() }

            Ask.LAST_TEST -> Choices(HealthProfile.lastTestChoices, isOn = { false }, color = color) { months ->
                vm.setLastTested(area, months?.let { HealthProfile.monthsAgo(it) }); onAnswered()
            }

            Ask.WEIGHT -> WeightAsk(s.unitSystem) { kg ->
                vm.saveWeight(WeightEntity(time = System.currentTimeMillis(), kg = kg)); onAnswered()
            }

            Ask.ADD_ENTRY -> GradientButton(
                when (area) {
                    HealthArea.BLOOD_PRESSURE -> "Add a reading"
                    HealthArea.MEDICINES -> "Add a medicine"
                    else -> "Add measurements"
                },
                onClick = { onAdd(area) }, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Add,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun copyFor(step: Step): Pair<String, String> = when (step.ask) {
    Ask.MEAL_REMINDERS -> "A nudge at meal times?" to "We'll remind you at your first and last meal so your eating window stays on track."
    Ask.WATER_GOAL -> "Your daily water goal" to "Tap one — you can log a glass from the home screen with a single tap."
    Ask.GLUCOSE_UNIT -> "Which unit does your meter show?" to "Readings are rated as normal, borderline or high in the unit you pick."
    Ask.WEIGHT -> "What do you weigh today?" to "Your starting point for progress, BMI and your goal."
    Ask.LAST_TEST -> when (step.area) {
        HealthArea.CHECKUPS -> "When was your last full body check-up?"
        HealthArea.GLUCOSE -> "When was your last HbA1c or sugar test?"
        else -> "When was your last ${step.area.title.lowercase()} test?"
    } to "A rough answer is fine. We'll remind you when it's due again."
    Ask.ADD_ENTRY -> when (step.area) {
        HealthArea.BLOOD_PRESSURE -> "Add your latest reading" to "Know your numbers? Add them now and Sano will rate them and chart the trend."
        HealthArea.MEDICINES -> "What do you take?" to "Add a medicine or supplement and get a reminder with Taken and Skip buttons."
        else -> "Add your measurements" to "Waist, hips and more — see inches and centimetres drop over time."
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(options: List<Pair<String, T>>, isOn: (T) -> Boolean, color: Color, onPick: (T) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { (label, value) ->
            val on = isOn(value)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(if (on) color.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.07f))
                    .border(1.5.dp, if (on) color else Color.White.copy(alpha = 0.10f), RoundedCornerShape(20.dp))
                    .clickable { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onPick(value) }
                    .padding(horizontal = 20.dp, vertical = 17.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.weight(1f))
                if (on) Icon(Icons.Rounded.Check, null, tint = color)
                else Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Color.White.copy(alpha = 0.35f), modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun ColumnScope.WeightAsk(units: UnitSystem, onSave: (Double) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val kg = parseDecimal(text)?.let { Format.weightToKg(it, units) }?.takeIf { it in 20.0..400.0 }
    DecimalField(text, { text = it }, "Weight", Modifier.fillMaxWidth(), Format.weightUnit(units))
    Spacer(Modifier.height(16.dp))
    GradientButton("Save", onClick = { kg?.let(onSave) }, enabled = kg != null, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Check)
}

// ---------------------------------------------------------------- Done

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Done(selected: Set<HealthArea>, percent: Int, onTrackAll: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        ScoreRing(percent, Modifier.size(190.dp), stroke = 16.dp)
        Spacer(Modifier.height(18.dp))
        Text(
            if (percent >= 100) "Your health profile is complete!" else "You're all set!",
            style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Sano now tracks ${selected.size} of ${HealthArea.entries.size} areas. Your daily checklist on the home screen " +
                "logs any of them in one tap.",
            style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HealthArea.entries.forEach { a ->
                val on = a in selected
                Row(
                    Modifier.clip(CircleShape).background(if (on) HealthVisuals.areaColor(a).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(HealthVisuals.areaIcon(a), null, tint = HealthVisuals.areaColor(a), modifier = Modifier.size(16.dp).graphicsLayer { alpha = if (on) 1f else 0.35f })
                    Spacer(Modifier.width(6.dp))
                    Text(a.title, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = if (on) 1f else 0.4f))
                }
            }
        }
        if (percent < 100) {
            Spacer(Modifier.height(20.dp))
            TextButton(onClick = onTrackAll) {
                Icon(Icons.Rounded.DoneAll, null, tint = Brand.Lime)
                Spacer(Modifier.width(8.dp))
                Text("Track everything and reach 100%", color = Brand.Lime)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
