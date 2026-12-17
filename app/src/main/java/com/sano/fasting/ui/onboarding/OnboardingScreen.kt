package com.sano.fasting.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.AreaGroup
import com.sano.fasting.domain.FastingPlans
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.HealthProfile
import com.sano.fasting.notify.NotificationHelper
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.ClinicalPanelMark
import com.sano.fasting.ui.components.DecimalField
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.KairoAtmosphereBackdrop
import com.sano.fasting.ui.components.KairoBrandCrest
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoChoicePill
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.SegmentedChoice
import com.sano.fasting.ui.components.kairoEntrance
import com.sano.fasting.ui.components.parseDecimal
import com.sano.fasting.ui.health.HealthVisuals
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Sano
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

private const val PAGES = 4

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(vm: SanoViewModel, s: UserSettings) {
    val pager = rememberPagerState { PAGES }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var name by rememberSaveable { mutableStateOf(s.name) }
    var units by rememberSaveable { mutableStateOf(s.unitSystem) }
    var height by rememberSaveable { mutableStateOf("") }
    var weight by rememberSaveable { mutableStateOf("") }
    var goal by rememberSaveable { mutableStateOf("") }

    var selectedFocus by rememberSaveable {
        mutableStateOf(
            listOf(
                HealthArea.FASTING.key,
                HealthArea.MEDICINES.key,
                HealthArea.BLOOD_PRESSURE.key,
                HealthArea.GLUCOSE.key,
                HealthArea.THYROID.key,
                HealthArea.CYCLE.key,
                HealthArea.CHOLESTEROL.key,
                HealthArea.WEIGHT.key,
                HealthArea.WATER.key,
                HealthArea.CHECKUPS.key,
            )
        )
    }
    var planId by rememberSaveable { mutableStateOf(s.planId) }
    var cycleLength by rememberSaveable { mutableIntStateOf(s.cycleLengthDays) }
    var periodLength by rememberSaveable { mutableIntStateOf(s.periodLengthDays) }
    var lastPeriodDaysAgo by rememberSaveable { mutableStateOf<Int?>(null) }
    var lastCheckupMonthsAgo by rememberSaveable { mutableStateOf<Double?>(null) }

    var remindMeds by rememberSaveable { mutableStateOf(true) }
    var remindCheckups by rememberSaveable { mutableStateOf(true) }
    var remindFasting by rememberSaveable { mutableStateOf(false) }
    var remindPeriod by rememberSaveable { mutableStateOf(false) }
    var remindWater by rememberSaveable { mutableStateOf(false) }

    var notifGranted by rememberSaveable { mutableStateOf(NotificationHelper.canNotify(context)) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifGranted = it }

    fun go(page: Int) = scope.launch { pager.animateScrollToPage(page) }
    BackHandler(enabled = pager.currentPage > 0) { go(pager.currentPage - 1) }

    val selectedAreas = selectedFocus.mapNotNull { HealthArea.of(it) }.toSet()
    val tracksFasting = HealthArea.FASTING in selectedAreas
    val tracksCycle = HealthArea.CYCLE in selectedAreas

    fun finish() {
        val heightCm = parseDecimal(height)?.let { Format.lengthToCm(it, units) }
        val weightKg = parseDecimal(weight)?.let { Format.weightToKg(it, units) }
        val goalKg = parseDecimal(goal)?.let { Format.weightToKg(it, units) }
        val testedMap = buildMap {
            lastCheckupMonthsAgo?.let { m ->
                val ts = HealthProfile.monthsAgo(m)
                put(HealthArea.CHECKUPS.key, ts)
                if (HealthArea.THYROID in selectedAreas) put(HealthArea.THYROID.key, ts)
            }
        }
        val lastPeriodStart = if (tracksCycle) {
            lastPeriodDaysAgo?.let { LocalDate.now().minusDays(it.toLong()) }
        } else null

        vm.completeOnboarding(
            s.copy(
                name = name.trim(),
                planId = planId,
                unitSystem = units,
                heightCm = heightCm,
                goalWeightKg = goalKg,
                trackedAreas = selectedFocus.distinct(),
                lastTested = testedMap.ifEmpty { s.lastTested },
                cycleLengthDays = cycleLength,
                periodLengthDays = periodLength,
                remindMeds = remindMeds,
                remindCheckups = remindCheckups,
                remindFastEnd = tracksFasting && remindFasting,
                remindFastStart = tracksFasting && remindFasting,
                remindPeriod = tracksCycle && remindPeriod,
                remindWater = remindWater,
                waterGoalMl = if (units == UnitSystem.IMPERIAL) 2366 else s.waterGoalMl,
                glassSizeMl = if (units == UnitSystem.IMPERIAL) 237 else s.glassSizeMl,
            ),
            currentWeightKg = weightKg,
            lastPeriodStart = lastPeriodStart,
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        KairoAtmosphereBackdrop(
            accentPrimary = Sano.extras.auraPrimary,
            accentSecondary = Sano.extras.auraAccent,
            intensity = if (Sano.extras.isDark) 0.95f else 0.75f,
        )
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            // Clean Top Navigation Bar
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (pager.currentPage > 0) {
                    SanoIconWell(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = { go(pager.currentPage - 1) })
                } else {
                    Spacer(Modifier.width(48.dp))
                }
                Row(
                    Modifier.weight(1f).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(PAGES) { i ->
                        val active = i <= pager.currentPage
                        Box(
                            Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                        )
                    }
                }
                if (pager.currentPage in 1..2) {
                    TextButton(onClick = { go(pager.currentPage + 1) }) { Text("Skip") }
                } else {
                    Spacer(Modifier.width(48.dp))
                }
            }

            HorizontalPager(
                state = pager,
                userScrollEnabled = false,
                modifier = Modifier.weight(1f),
            ) { page ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    when (page) {
                        0 -> WelcomeStep()
                        1 -> TrackersStep(
                            selectedFocus = selectedFocus,
                            onSetFocus = { selectedFocus = it },
                        )
                        2 -> BaselinesStep(
                            name = name,
                            onNameChange = { name = it },
                            units = units,
                            onUnitsChange = { units = it },
                            height = height,
                            onHeightChange = { height = it },
                            weight = weight,
                            onWeightChange = { weight = it },
                            goal = goal,
                            onGoalChange = { goal = it },
                            tracksFasting = tracksFasting,
                            planId = planId,
                            onPlanChange = { planId = it },
                            tracksCycle = tracksCycle,
                            cycleLength = cycleLength,
                            onCycleLengthChange = { cycleLength = it },
                            periodLength = periodLength,
                            onPeriodLengthChange = { periodLength = it },
                            lastPeriodDaysAgo = lastPeriodDaysAgo,
                            onLastPeriodDaysAgoChange = { lastPeriodDaysAgo = it },
                            hasLabs = selectedAreas.any { it.group == AreaGroup.LABS || it == HealthArea.CHECKUPS },
                            lastCheckupMonthsAgo = lastCheckupMonthsAgo,
                            onLastCheckupChange = { lastCheckupMonthsAgo = it },
                        )
                        else -> AlertsStep(
                            tracksFasting = tracksFasting,
                            tracksCycle = tracksCycle,
                            remindMeds = remindMeds,
                            onRemindMeds = { remindMeds = it },
                            remindCheckups = remindCheckups,
                            onRemindCheckups = { remindCheckups = it },
                            remindFasting = remindFasting,
                            onRemindFasting = { remindFasting = it },
                            remindPeriod = remindPeriod,
                            onRemindPeriod = { remindPeriod = it },
                            remindWater = remindWater,
                            onRemindWater = { remindWater = it },
                            notifGranted = notifGranted,
                            onRequestPermission = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        )
                    }
                }
            }

            // Footer Bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.86f))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    repeat(PAGES) { i ->
                        val w by animateDpAsState(if (pager.currentPage == i) 22.dp else 7.dp, label = "dot")
                        Box(
                            Modifier
                                .height(7.dp)
                                .width(w)
                                .clip(CircleShape)
                                .background(
                                    if (pager.currentPage == i) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                        )
                    }
                }
                val isLast = pager.currentPage == PAGES - 1
                SanoPrimaryButton(
                    text = when (pager.currentPage) {
                        0 -> "Get started"
                        PAGES - 1 -> "Finish setup"
                        else -> "Continue"
                    },
                    onClick = { if (isLast) finish() else go(pager.currentPage + 1) },
                    icon = if (isLast) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                    height = 48.dp,
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep() {
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.kairoEntrance(0)) {
        KairoBrandCrest(size = 64.dp, animated = true)
        Spacer(Modifier.width(14.dp))
        Column {
            Text("Kairo", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Personal Health, Cycle, Fasting & Medication Companion",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(Modifier.height(20.dp))
    Text("Your health rhythm, cleanly organized.", style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(6.dp))
    Text(
        "Set up the health trackers you actually use. Everything is stored privately and encrypted on your phone.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(18.dp))

    val features = listOf(
        Triple("meds", Brand.Teal, "Medications & Schedules" to "Morning to night doses with flexible daily, weekly, monthly or yearly reminders."),
        Triple("cycle", Sano.extras.cycle, "Period & Hormone Trackers" to "Cycle calendar, symptoms, fertile window, thyroid TSH/T3/T4 & hormone labs."),
        Triple("fasting", Brand.Amber, "Intermittent Fasting & Body" to "Live fasting stage timer, weight/BMI charts, hydration and meal logs."),
        Triple("bp", Brand.Rose, "Vitals & Lab Panels" to "Blood pressure, blood sugar, cholesterol, kidney, liver & annual check-up reports."),
        Triple("checkups", Brand.Sky, "Health Connect & Samsung Import" to "Sync with Android Health Connect or import exported health files offline."),
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        features.forEachIndexed { idx, (areaKey, tint, copy) ->
            SanoCard(Modifier.fillMaxWidth().kairoEntrance(idx + 1), contentPadding = PaddingValues(14.dp), accent = tint) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ClinicalPanelMark(areaKey, tint, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(copy.first, style = MaterialTheme.typography.titleSmall)
                        Text(copy.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackersStep(
    selectedFocus: List<String>,
    onSetFocus: (List<String>) -> Unit,
) {
    Text("Choose your trackers", style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(4.dp))
    Text(
        "Pick the panels you want front and center. You can always view or change trackers later.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(12.dp))

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SanoChoicePill(
            text = "Health + Fasting",
            selected = false,
            accent = Brand.Teal,
            onClick = {
                onSetFocus(
                    listOf(
                        HealthArea.FASTING.key,
                        HealthArea.MEDICINES.key,
                        HealthArea.BLOOD_PRESSURE.key,
                        HealthArea.GLUCOSE.key,
                        HealthArea.WEIGHT.key,
                        HealthArea.WATER.key,
                        HealthArea.CHECKUPS.key,
                    )
                )
            },
        )
        SanoChoicePill(
            text = "Cycle & Thyroid",
            selected = false,
            accent = Sano.extras.cycle,
            onClick = {
                onSetFocus(
                    listOf(
                        HealthArea.CYCLE.key,
                        HealthArea.THYROID.key,
                        HealthArea.MEDICINES.key,
                        HealthArea.VITAMINS.key,
                        HealthArea.WATER.key,
                        HealthArea.WEIGHT.key,
                    )
                )
            },
        )
        SanoChoicePill(
            text = "Select All (${HealthArea.entries.size})",
            selected = selectedFocus.size == HealthArea.entries.size,
            accent = MaterialTheme.colorScheme.primary,
            onClick = { onSetFocus(HealthArea.entries.map { it.key }) },
        )
    }

    AreaGroup.entries.forEach { group ->
        Spacer(Modifier.height(14.dp))
        Text(
            group.title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(6.dp))
        HealthArea.entries.filter { it.group == group }.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                row.forEach { area ->
                    val on = area.key in selectedFocus
                    OnboardingAreaTile(area, on, Modifier.weight(1f)) {
                        val next = if (on && selectedFocus.size > 1) selectedFocus - area.key
                        else if (on) selectedFocus
                        else selectedFocus + area.key
                        onSetFocus(next)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun OnboardingAreaTile(
    area: HealthArea,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val color = HealthVisuals.areaColor(area)
    val border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val container = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    else MaterialTheme.colorScheme.surfaceContainer

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = container,
        border = border,
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClinicalPanelMark(area.key, color, size = 32.dp, animated = selected)
                Spacer(Modifier.weight(1f))
                if (selected) {
                    Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(area.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(area.blurb, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BaselinesStep(
    name: String,
    onNameChange: (String) -> Unit,
    units: UnitSystem,
    onUnitsChange: (UnitSystem) -> Unit,
    height: String,
    onHeightChange: (String) -> Unit,
    weight: String,
    onWeightChange: (String) -> Unit,
    goal: String,
    onGoalChange: (String) -> Unit,
    tracksFasting: Boolean,
    planId: String,
    onPlanChange: (String) -> Unit,
    tracksCycle: Boolean,
    cycleLength: Int,
    onCycleLengthChange: (Int) -> Unit,
    periodLength: Int,
    onPeriodLengthChange: (Int) -> Unit,
    lastPeriodDaysAgo: Int?,
    onLastPeriodDaysAgoChange: (Int?) -> Unit,
    hasLabs: Boolean,
    lastCheckupMonthsAgo: Double?,
    onLastCheckupChange: (Double?) -> Unit,
) {
    Text("Your profile & baselines", style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(4.dp))
    Text(
        "Helps calculate BMI, fasting windows, cycle predictions, and due test dates.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(14.dp))

    SanoCard(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("First name (optional)") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        SegmentedChoice(
            options = UnitSystem.entries.toList(),
            selected = units,
            label = { if (it == UnitSystem.METRIC) "Metric · kg, cm" else "Imperial · lb, in" },
            onSelect = onUnitsChange,
        )
        Spacer(Modifier.height(12.dp))
        DecimalField(
            height,
            onHeightChange,
            if (units == UnitSystem.IMPERIAL) "Height (total inches)" else "Height (optional)",
            Modifier.fillMaxWidth(),
            Format.lengthUnit(units),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DecimalField(weight, onWeightChange, "Weight", Modifier.weight(1f), Format.weightUnit(units))
            DecimalField(goal, onGoalChange, "Goal", Modifier.weight(1f), Format.weightUnit(units))
        }
        val hcm = parseDecimal(height)?.let { Format.lengthToCm(it, units) }
        val wkg = parseDecimal(weight)?.let { Format.weightToKg(it, units) }
        if (hcm != null && wkg != null && hcm > 100) {
            val bmi = Format.bmi(wkg, hcm)
            Spacer(Modifier.height(10.dp))
            Text(
                "BMI ${String.format(Locale.getDefault(), "%.1f", bmi)} · ${Format.bmiCategory(bmi)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }

    if (tracksFasting) {
        Spacer(Modifier.height(12.dp))
        SanoCard(Modifier.fillMaxWidth()) {
            Text("Fasting schedule", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text("Choose your preferred fasting rhythm (optional, editable anytime).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FastingPlans.presets.filter { it.id in listOf("14_10", "16_8", "18_6", "20_4") }.forEach { p ->
                    SanoChoicePill(
                        text = "${p.title} (${p.fastHours}h)",
                        selected = planId == p.id,
                        accent = Brand.Amber,
                        onClick = { onPlanChange(p.id) },
                    )
                }
            }
        }
    }

    if (tracksCycle) {
        Spacer(Modifier.height(12.dp))
        SanoCard(Modifier.fillMaxWidth()) {
            Text("Period & cycle baseline", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            StepperRow("Typical cycle length", "$cycleLength days") { delta ->
                onCycleLengthChange((cycleLength + delta).coerceIn(21, 45))
            }
            Spacer(Modifier.height(8.dp))
            StepperRow("Typical period length", "$periodLength days") { delta ->
                onPeriodLengthChange((periodLength + delta).coerceIn(2, 10))
            }
            Spacer(Modifier.height(10.dp))
            Text("When did your last period start?", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Today" to 0, "1 week ago" to 7, "2 weeks ago" to 14, "3 weeks ago" to 21, "Skip" to null).forEach { (label, days) ->
                    SanoChoicePill(
                        text = label,
                        selected = lastPeriodDaysAgo == days,
                        accent = Sano.extras.cycle,
                        onClick = { onLastPeriodDaysAgoChange(days) },
                    )
                }
            }
        }
    }

    if (hasLabs) {
        Spacer(Modifier.height(12.dp))
        SanoCard(Modifier.fillMaxWidth()) {
            Text("Last blood test or thyroid panel", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text("Optional — sets initial recheck due reminders.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HealthProfile.lastTestChoices.forEach { (label, months) ->
                    SanoChoicePill(
                        text = label,
                        selected = lastCheckupMonthsAgo == months && months != null,
                        accent = Brand.Lilac,
                        onClick = { onLastCheckupChange(months) },
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun StepperRow(label: String, value: String, onStep: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        SanoIconWell(Icons.Rounded.Remove, "Decrease", onClick = { onStep(-1) })
        Text(value, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 8.dp))
        SanoIconWell(Icons.Rounded.Add, "Increase", onClick = { onStep(1) })
    }
}

@Composable
private fun AlertsStep(
    tracksFasting: Boolean,
    tracksCycle: Boolean,
    remindMeds: Boolean,
    onRemindMeds: (Boolean) -> Unit,
    remindCheckups: Boolean,
    onRemindCheckups: (Boolean) -> Unit,
    remindFasting: Boolean,
    onRemindFasting: (Boolean) -> Unit,
    remindPeriod: Boolean,
    onRemindPeriod: (Boolean) -> Unit,
    remindWater: Boolean,
    onRemindWater: (Boolean) -> Unit,
    notifGranted: Boolean,
    onRequestPermission: () -> Unit,
) {
    Text("Reminders & privacy", style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(4.dp))
    Text(
        "Stay on schedule with customizable daily, weekly, monthly or yearly alerts.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(14.dp))

    SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp, horizontal = 14.dp)) {
        AlertToggleRow(Icons.Rounded.Medication, Brand.Teal, "Medication dose alerts", "Quick Taken & Skip notification actions", remindMeds, onRemindMeds)
        AlertToggleRow(Icons.Rounded.EventAvailable, Brand.Lilac, "Lab & thyroid check-ups", "Annual or 3-month follow-up alerts", remindCheckups, onRemindCheckups)
        if (tracksCycle) {
            AlertToggleRow(Icons.Rounded.CalendarMonth, Sano.extras.cycle, "Period predictions", "2-day advance reminder before next cycle", remindPeriod, onRemindPeriod)
        }
        if (tracksFasting) {
            AlertToggleRow(Icons.Rounded.Timer, Brand.Amber, "Fasting window alerts", "Notifications when fast starts & finishes", remindFasting, onRemindFasting)
        }
        AlertToggleRow(Icons.Rounded.WaterDrop, Brand.Sky, "Hydration nudges", "Gentle daytime reminders", remindWater, onRemindWater)
    }

    Spacer(Modifier.height(14.dp))
    if (!notifGranted && Build.VERSION.SDK_INT >= 33) {
        SanoTonalButton(
            text = "Allow notifications on this phone",
            onClick = onRequestPermission,
            icon = Icons.Rounded.Notifications,
            modifier = Modifier.fillMaxWidth(),
            height = 50.dp,
        )
    } else {
        SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text("Notifications ready", style = MaterialTheme.typography.titleSmall)
            }
        }
    }

    Spacer(Modifier.height(14.dp))
    SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Shield, MaterialTheme.colorScheme.primary, size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                "Zero cloud accounts or telemetry. Your records are encrypted on-device with SQLCipher & Android Keystore.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun AlertToggleRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon, tint, size = 34.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
