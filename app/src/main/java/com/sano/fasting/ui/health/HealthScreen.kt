package com.sano.fasting.ui.health

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReportEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.durationMillis
import com.sano.fasting.domain.AreaGroup
import com.sano.fasting.domain.CycleSummary
import com.sano.fasting.domain.FastingStages
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.HealthProfile
import com.sano.fasting.domain.LabCatalog
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.Level
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.EmptyState
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.LabRangeBar
import com.sano.fasting.ui.components.Pill
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.fast.rememberNow
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Sano
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Which add/edit sheet is open on the Health screen. */
sealed interface HealthSheet {
    data class Vital(val type: VitalType) : HealthSheet
    data class Lab(val marker: String?) : HealthSheet
    data class Med(val med: MedicationEntity?) : HealthSheet
    data class Report(val checkup: Boolean) : HealthSheet
}

private enum class HealthCategory(val label: String) {
    ALL("All Trackers"),
    HORMONES("Hormones & Cycle"),
    VITALS("Vitals & Fasting"),
    PANELS("Condition Panels"),
    REPORTS("Check-ups & Reports"),
}

/** Stable key for a marker's detail page: the catalog key, or "custom:<name>". */
fun labKey(r: LabResultEntity) = if (LabCatalog.of(r.marker) != null) r.marker else "custom:${r.name}"

@Composable
fun HealthScreen(
    vm: SanoViewModel,
    s: UserSettings,
    openSettings: () -> Unit,
    openVital: (VitalType) -> Unit,
    openLab: (String) -> Unit,
    openPanel: (LabGroup) -> Unit = {},
    openCycle: () -> Unit = {},
    openFasting: () -> Unit = {},
    openReport: (Long) -> Unit,
    request: HealthSheet?,
    onRequestHandled: () -> Unit,
    openSetup: () -> Unit = {},
    openConnectedHealth: () -> Unit = {},
) {
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    val vitals by vm.vitals.collectAsStateWithLifecycle()
    val labs by vm.labResults.collectAsStateWithLifecycle()
    val reports by vm.reports.collectAsStateWithLifecycle()
    val reportFiles by vm.reportFiles.collectAsStateWithLifecycle()
    val due by vm.dueItems.collectAsStateWithLifecycle()
    val activeFast by vm.active.collectAsStateWithLifecycle()
    val cycleSummary by vm.cycleSummary.collectAsStateWithLifecycle()
    val now by rememberNow(30_000L)

    var category by rememberSaveable { mutableStateOf(HealthCategory.ALL) }
    var showAllPanels by rememberSaveable { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<HealthSheet?>(null) }

    LaunchedEffect(request) { if (request != null) { sheet = request; onRequestHandled() } }

    val units = s.unitSystem
    val gu = s.glucoseUnit
    val panelGroups = remember {
        listOf(
            LabGroup.THYROID,
            LabGroup.DIABETES,
            LabGroup.LIPIDS,
            LabGroup.KIDNEY,
            LabGroup.LIVER,
            LabGroup.BLOOD,
            LabGroup.VITAMINS,
            LabGroup.INFLAMMATION,
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Trackers & Health", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Period, thyroid, vitals, fasting & lab panels",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = openSetup) { Icon(Icons.Rounded.Tune, "Customize trackers") }
                IconButton(onClick = openConnectedHealth) { Icon(Icons.Rounded.Sync, "Connected health") }
                IconButton(onClick = openSettings) { Icon(Icons.Rounded.Settings, "Settings") }
            }
        }

        // Category Filter Row
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HealthCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }
        }

        // Quick Add Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { QuickAdd("Blood pressure", HealthVisuals.vitalIcon(VitalType.BLOOD_PRESSURE), HealthVisuals.vitalColor(VitalType.BLOOD_PRESSURE)) { sheet = HealthSheet.Vital(VitalType.BLOOD_PRESSURE) } }
                item { QuickAdd("Glucose", HealthVisuals.vitalIcon(VitalType.GLUCOSE), HealthVisuals.vitalColor(VitalType.GLUCOSE)) { sheet = HealthSheet.Vital(VitalType.GLUCOSE) } }
                item { QuickAdd("Thyroid / Lab", Icons.Rounded.Science, Brand.Lilac) { sheet = HealthSheet.Lab(null) } }
                item { QuickAdd("Period log", Icons.Rounded.CalendarMonth, Sano.extras.cycle) { openCycle() } }
                item { QuickAdd("Report", Icons.Rounded.Description, Brand.Sky) { sheet = HealthSheet.Report(checkup = false) } }
            }
        }

        // Hormones & Reproductive Health (Period & Thyroid always easy to reach)
        if (category == HealthCategory.ALL || category == HealthCategory.HORMONES) {
            item { SectionTitle("Hormones & Cycle") }
            item {
                PeriodTrackerSummaryCard(
                    summary = cycleSummary,
                    tracked = HealthArea.CYCLE in tracked,
                    onOpen = openCycle,
                    onEnable = { vm.setTracked(tracked + HealthArea.CYCLE) },
                )
            }
            item {
                val thyroidResults = labs.filter { (LabCatalog.of(it.marker)?.group) == LabGroup.THYROID }
                PanelOverviewCard(
                    group = LabGroup.THYROID,
                    results = thyroidResults,
                    dueItem = due.firstOrNull { it.group == LabGroup.THYROID },
                    subtitleOverride = "TSH, Free T4, Free T3, Total T4/T3 & Anti-TPO",
                    onClick = { openPanel(LabGroup.THYROID) },
                    onQuickAdd = { sheet = HealthSheet.Lab("tsh") },
                )
            }
        }

        // Vitals & Intermittent Fasting
        if (category == HealthCategory.ALL || category == HealthCategory.VITALS) {
            item { SectionTitle("Metabolic & Vitals") }
            item {
                FastingTrackerSummaryCard(
                    activeFast = activeFast,
                    s = s,
                    now = now,
                    onOpen = openFasting,
                    onToggle = { if (activeFast == null) vm.startFast() else openFasting() },
                )
            }
            item {
                val shownVitals = if (category == HealthCategory.VITALS || showAllPanels) {
                    VitalType.entries
                } else {
                    VitalType.entries.filter { HealthArea.forVital(it) in tracked || vitals.any { v -> v.type == it.key } }
                        .ifEmpty { listOf(VitalType.BLOOD_PRESSURE, VitalType.GLUCOSE, VitalType.HEART_RATE, VitalType.SPO2) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    shownVitals.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { t ->
                                val list = vitals.filter { it.type == t.key }
                                val last = list.lastOrNull()
                                SanoCard(
                                    Modifier.weight(1f),
                                    onClick = { if (last != null) openVital(t) else sheet = HealthSheet.Vital(t) },
                                    contentPadding = PaddingValues(14.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconBadge(HealthVisuals.vitalIcon(t), HealthVisuals.vitalColor(t), size = 32.dp)
                                        Spacer(Modifier.weight(1f))
                                        if (last != null) AssessmentDot(HealthVisuals.assess(last)?.level?.let(HealthVisuals::levelColor))
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(t.short, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text(last?.let { HealthVisuals.value(it, units, gu) } ?: "—", style = MaterialTheme.typography.titleLarge, maxLines = 1)
                                        if (last != null) {
                                            Spacer(Modifier.width(4.dp))
                                            Text(HealthVisuals.unit(t, units, gu), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp), maxLines = 1)
                                        }
                                    }
                                    Text(
                                        last?.let { (HealthVisuals.assess(it)?.label ?: "") + " · " + Health.ago(it.time) } ?: "Tap to log",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = last?.let { HealthVisuals.assess(it)?.level?.let(HealthVisuals::levelColor) } ?: MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Condition & Lab Panels (organized cleanly by system, accessible even before logging first lab)
        if (category == HealthCategory.ALL || category == HealthCategory.PANELS) {
            val remainingGroups = if (category == HealthCategory.HORMONES) emptyList() else panelGroups.filter {
                if (category == HealthCategory.ALL) it != LabGroup.THYROID else true
            }
            item {
                SectionTitle(
                    "Condition & Lab Panels",
                    action = if (category == HealthCategory.ALL) (if (showAllPanels) "Focused" else "Show all") else null,
                    onAction = if (category == HealthCategory.ALL) { { showAllPanels = !showAllPanels } } else null,
                )
            }

            val visibleGroups = if (category == HealthCategory.PANELS || showAllPanels) {
                remainingGroups
            } else {
                val active = remainingGroups.filter { g ->
                    val area = HealthArea.forLabGroup(g)
                    area in tracked || labs.any { (LabCatalog.of(it.marker)?.group) == g }
                }
                active.ifEmpty { listOf(LabGroup.DIABETES, LabGroup.LIPIDS, LabGroup.KIDNEY, LabGroup.VITAMINS) }
            }

            visibleGroups.forEach { g ->
                item(key = "panel_${g.name}") {
                    val gResults = labs.filter { (LabCatalog.of(it.marker)?.group) == g }
                    PanelOverviewCard(
                        group = g,
                        results = gResults,
                        dueItem = due.firstOrNull { it.group == g },
                        subtitleOverride = null,
                        onClick = { openPanel(g) },
                        onQuickAdd = { sheet = HealthSheet.Lab(LabCatalog.inGroup(g).firstOrNull()?.key) },
                    )
                }
            }
        }

        // Check-ups & Medical Reports
        if (category == HealthCategory.ALL || category == HealthCategory.REPORTS) {
            item {
                CheckupSummaryBanner(
                    due = due,
                    labs = labs,
                    reports = reports,
                    onLogCheckup = { sheet = HealthSheet.Report(checkup = true) },
                )
            }
            item { SectionTitle("Reports & documents", action = "Add") { sheet = HealthSheet.Report(checkup = false) } }
            if (reports.isEmpty()) {
                item {
                    SanoCard(Modifier.fillMaxWidth()) {
                        EmptyState(
                            Icons.Rounded.Description,
                            "Store medical reports offline",
                            "Attach lab PDFs, scan summaries or prescriptions. Encrypted on your device.",
                        )
                    }
                }
            } else {
                items(reports, key = { "r${it.id}" }) { r ->
                    ReportRow(r, reportFiles.count { it.reportId == r.id }, labs.count { it.reportId == r.id }) { openReport(r.id) }
                }
            }
        }

        item {
            Text(
                Health.DISCLAIMER,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
    }

    when (val sh = sheet) {
        is HealthSheet.Vital -> VitalSheet(sh.type, units, gu, null, onDismiss = { sheet = null }, onSave = { vm.saveVital(it); sheet = null })
        is HealthSheet.Lab -> LabResultSheet(sh.marker, null, onDismiss = { sheet = null }, onSave = { vm.saveLab(it); sheet = null })
        is HealthSheet.Med -> MedicationSheet(
            sh.med, onDismiss = { sheet = null }, onSave = { vm.saveMed(it); sheet = null },
            onDelete = { vm.deleteMed(it); sheet = null },
            onTestReminder = { med, slot -> vm.testMedicationReminder(med, slot) },
        )
        is HealthSheet.Report -> ReportSheet(vm, null, emptyList(), emptyList(), sh.checkup, onDismiss = { sheet = null })
        null -> Unit
    }
}

@Composable
private fun PeriodTrackerSummaryCard(
    summary: CycleSummary,
    tracked: Boolean,
    onOpen: () -> Unit,
    onEnable: () -> Unit,
) {
    val cycleColor = Sano.extras.cycle
    SanoCard(Modifier.fillMaxWidth(), onClick = onOpen, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.CalendarMonth, cycleColor, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Period & Cycle", style = MaterialTheme.typography.titleMedium)
                    summary.currentCycleDay?.let { day ->
                        Pill("Day $day", cycleColor)
                    }
                }
                val text = when {
                    summary.isOnPeriodToday -> "Period active · ${summary.currentPhase?.label ?: "Menstrual"}"
                    summary.daysUntilNextPeriod != null -> {
                        val fmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
                        val countdown = when {
                            summary.daysUntilNextPeriod == 0 -> "Expected today"
                            summary.daysUntilNextPeriod == 1 -> "Expected tomorrow"
                            summary.daysUntilNextPeriod < 0 -> "Late by ${-summary.daysUntilNextPeriod}d"
                            else -> "In ${summary.daysUntilNextPeriod} days"
                        }
                        "$countdown (${summary.nextPeriodStart?.let { fmt.format(it) } ?: ""}) · ${summary.currentPhase?.label ?: ""}"
                    }
                    else -> "Track period dates, flow, symptoms & ovulation predictions"
                }
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            if (!tracked && summary.spans.isEmpty()) {
                TextButton(onClick = { onEnable(); onOpen() }) { Text("Set up") }
            } else {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
private fun FastingTrackerSummaryCard(
    activeFast: FastEntity?,
    s: UserSettings,
    now: Long,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
) {
    SanoCard(Modifier.fillMaxWidth(), onClick = onOpen, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Timer, Brand.Teal, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Intermittent Fasting", style = MaterialTheme.typography.titleMedium)
                    Pill(s.plan.title, Brand.Teal)
                }
                val desc = if (activeFast != null) {
                    val elapsed = activeFast.durationMillis(now)
                    val stage = FastingStages.current(elapsed)
                    "${Format.duration(elapsed)} elapsed · ${stage.title}"
                } else {
                    "Not currently fasting · tap to view stages or start ${s.plan.title}"
                }
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            if (activeFast == null) {
                OutlinedButton(
                    onClick = onToggle,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Start")
                }
            } else {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
private fun PanelOverviewCard(
    group: LabGroup,
    results: List<LabResultEntity>,
    dueItem: Health.DueItem?,
    subtitleOverride: String?,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
) {
    val color = HealthVisuals.groupColor(group)
    val latestPerMarker = results.groupBy { labKey(it) }.mapValues { (_, l) -> l.maxBy { it.time } }
    val ordered = latestPerMarker.values.sortedBy { r ->
        LabCatalog.markers.indexOfFirst { it.key == r.marker }.let { if (it < 0) Int.MAX_VALUE else it }
    }
    val flagged = ordered.count { Health.lab(it).level != Level.NORMAL }
    val markerNames = subtitleOverride ?: LabCatalog.inGroup(group).take(4).joinToString(" · ") { it.name }

    SanoCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(15.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(HealthVisuals.groupIcon(group), color, size = 38.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(group.title, style = MaterialTheme.typography.titleMedium)
                    if (flagged > 0) Pill("$flagged flagged", Brand.Coral)
                }
                if (ordered.isNotEmpty()) {
                    val lastTime = results.maxOf { it.time }
                    Text(
                        "Last tested ${Health.ago(lastTime)}" + (dueItem?.let { " · ${Health.dueLabel(it.dueTime)}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (dueItem != null && dueItem.dueTime < System.currentTimeMillis()) Brand.Coral else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(markerNames, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = onQuickAdd) { Icon(Icons.Rounded.Add, "Log ${group.title}") }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
        }

        if (ordered.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            ordered.take(3).forEach { r ->
                val marker = LabCatalog.of(r.marker)
                val dec = marker?.decimals ?: 2
                val assess = Health.lab(r)
                val (lo, hi) = Health.rangeOf(r)
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(r.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            "${Health.number(r.value, dec)} ${r.unit}",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        AssessmentPill(assess)
                    }
                    if (lo != null || hi != null) {
                        Spacer(Modifier.height(4.dp))
                        LabRangeBar(
                            value = r.value,
                            low = lo,
                            high = hi,
                            indicatorColor = HealthVisuals.levelColor(assess.level),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckupSummaryBanner(
    due: List<Health.DueItem>,
    labs: List<LabResultEntity>,
    reports: List<ReportEntity>,
    onLogCheckup: () -> Unit,
) {
    val now = System.currentTimeMillis()
    val overdue = due.count { it.dueTime < now }
    val lastTest = (labs.map { it.time } + reports.map { it.time }).maxOrNull()

    SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.HealthAndSafety, MaterialTheme.colorScheme.primary, size = 38.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        due.isEmpty() -> "Preventive check-ups"
                        overdue > 1 -> "$overdue checks overdue"
                        overdue == 1 -> "${due.first().title} overdue"
                        else -> "Checks up to date"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    lastTest?.let { "Last test ${Health.ago(it)} · ${Format.date(it)}" }
                        ?: "Record a check-up to track annual lab due dates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (due.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            due.take(3).forEach { d ->
                val late = d.dueTime < now
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.EventAvailable,
                        null,
                        tint = if (late) Brand.Coral else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(d.title, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Pill(Health.dueLabel(d.dueTime, now), if (late) Brand.Coral else Brand.Teal)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onLogCheckup,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Log full check-up")
        }
    }
}

@Composable
private fun QuickAdd(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.11f),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun AssessmentDot(color: Color?) {
    if (color != null) Box(Modifier.size(9.dp).clip(CircleShape).background(color))
}

@Composable
fun ReportRow(r: ReportEntity, files: Int, results: Int, onClick: () -> Unit) {
    SanoCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(HealthVisuals.categoryIcon(r.category), Brand.Sky, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(Format.date(r.time), r.provider).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val bits = listOfNotNull(
                    if (files > 0) "$files ${if (files == 1) "file" else "files"}" else null,
                    if (results > 0) "$results results" else null,
                )
                if (bits.isNotEmpty()) Text(bits.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}
