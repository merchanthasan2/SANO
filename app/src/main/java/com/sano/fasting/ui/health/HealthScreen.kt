package com.sano.fasting.ui.health

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReportEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.durationMillis
import com.sano.fasting.domain.Care
import com.sano.fasting.domain.CareTopic
import com.sano.fasting.domain.CycleSummary
import com.sano.fasting.domain.FastingStages
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.LabCatalog
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.Level
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.care.hue
import com.sano.fasting.ui.care.icon
import com.sano.fasting.ui.components.AreaMark
import com.sano.fasting.ui.components.BlockShape
import com.sano.fasting.ui.components.ClinicalRangeGauge
import com.sano.fasting.ui.components.ColourBlock
import com.sano.fasting.ui.components.EmptyState
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.InnerPiece
import com.sano.fasting.ui.components.KairoEmptyScene
import com.sano.fasting.ui.components.PieceGroup
import com.sano.fasting.ui.components.PieceRow
import com.sano.fasting.ui.components.Pieces
import com.sano.fasting.ui.components.Pill
import com.sano.fasting.ui.components.ReadingTile
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoChoicePill
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.VitaIcon
import com.sano.fasting.ui.components.kairoEntrance
import com.sano.fasting.ui.fast.rememberNow
import com.sano.fasting.ui.home.TwoUp
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Hue
import com.sano.fasting.ui.theme.LocalSimpleMode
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
    ALL("All"),
    VITALS("Readings"),
    PANELS("Lab tests"),
    HORMONES("Cycle and hormones"),
    REPORTS("Reports"),
}

/** Stable key for a marker's detail page: the catalog key, or "custom:<name>". */
fun labKey(r: LabResultEntity) = if (LabCatalog.of(r.marker) != null) r.marker else "custom:${r.name}"

@Composable
fun HealthScreen(
    vm: SanoViewModel,
    s: UserSettings,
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
    openCare: (CareTopic) -> Unit = {},
    openSleep: () -> Unit = {},
    openInsights: () -> Unit = {},
    openLabTimeline: () -> Unit = {},
) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val healthData by vm.healthData.collectAsStateWithLifecycle()
    val metrics by vm.metrics.collectAsStateWithLifecycle()
    val highlights = remember(healthData, metrics, s) {
        if (com.sano.fasting.domain.Insight.HIGHLIGHTS.on(s))
            com.sano.fasting.domain.Analytics.highlights(healthData, metrics, com.sano.fasting.domain.Units.of(s), com.sano.fasting.domain.Insight.USUAL_RANGE.on(s))
        else emptyList()
    }
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    val vitals by vm.vitals.collectAsStateWithLifecycle()
    val labs by vm.labResults.collectAsStateWithLifecycle()
    val reports by vm.reports.collectAsStateWithLifecycle()
    val reportFiles by vm.reportFiles.collectAsStateWithLifecycle()
    val due by vm.dueItems.collectAsStateWithLifecycle()
    val activeFast by vm.active.collectAsStateWithLifecycle()
    val cycleSummary by vm.cycleSummary.collectAsStateWithLifecycle()
    val cycleAllowed by vm.cycleAllowed.collectAsStateWithLifecycle()
    val now by rememberNow(30_000L)

    var category by rememberSaveable { mutableStateOf(HealthCategory.ALL) }
    var showAllPanels by rememberSaveable { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<HealthSheet?>(null) }
    var addReading by remember { mutableStateOf(false) }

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
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.kairoEntrance(0)) {
                Column(Modifier.weight(1f)) {
                    Text("Health", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Readings, lab results and reports",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SanoIconWell(Icons.Rounded.Tune, "What I track", onClick = openSetup)
            }
        }
        item { com.sano.fasting.ui.home.AddReadingButton(onClick = { addReading = true }) }
        if (highlights.isNotEmpty() && category == HealthCategory.ALL) item { com.sano.fasting.ui.insights.HighlightsCard(highlights, onMore = openInsights) }

        // Category Filter Row
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HealthCategory.entries.forEach { cat ->
                    SanoChoicePill(
                        text = if (cat == HealthCategory.HORMONES && !cycleAllowed) "Hormones" else cat.label,
                        selected = category == cat,
                        onClick = { category = cat },
                    )
                }
            }
        }

        if (category == HealthCategory.ALL) {
            item { SectionTitle("Care for you") }
            item {
                val first = Care.relevant(profile)
                val topics = (first + (CareTopic.entries - first.toSet())).filter { cycleAllowed || it != CareTopic.WOMEN }
                if (LocalDensity.current.fontScale >= 1.3f || LocalSimpleMode.current) Pieces(rows = topics.map { t -> { shape -> PieceRow(shape, t.title, t.subtitle, t.icon, t.hue, onClick = { openCare(t) }) } })
                else Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    topics.forEach { t ->
                        ColourBlock(t.hue, Modifier.weight(1f).fillMaxHeight(), onClick = { openCare(t) }, contentPadding = PaddingValues(12.dp, 14.dp)) {
                            VitaIcon(t.icon, t.hue, size = 52.dp, onFill = true)
                            Text(t.title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
        }

        // Hormones & Reproductive Health (Period & Thyroid always easy to reach)
        if (category == HealthCategory.ALL || category == HealthCategory.HORMONES) {
            item { SectionTitle(if (cycleAllowed) "Cycle and hormones" else "Hormones") }
            if (cycleAllowed) item {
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
                    onClick = { openPanel(LabGroup.THYROID) },
                    onQuickAdd = { sheet = HealthSheet.Lab("tsh") },
                )
            }
        }

        // Vitals & Intermittent Fasting
        if (category == HealthCategory.ALL || category == HealthCategory.VITALS) {
            item { SectionTitle("Readings") }
            if (HealthArea.FASTING in tracked || activeFast != null) item {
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
                val sleepTile: List<@Composable (Modifier) -> Unit> = if (HealthArea.SLEEP in tracked || healthData.sleep.isNotEmpty()) listOf({ m ->
                    val nights = com.sano.fasting.domain.SleepStats.nights(healthData.sleep)
                    val last = nights.entries.lastOrNull()
                    ReadingTile(
                        "Sleep", "sleep", com.sano.fasting.ui.theme.Hue.FASTING, last?.let { com.sano.fasting.domain.Analytics.minutes(it.value) }, "",
                        last?.let { "Night to ${Format.shortDate(Format.startOfDay(it.key))}" } ?: "Add a night", m, nights.values.toList().takeLast(10).map { it.toFloat() },
                    ) { openSleep() }
                }) else emptyList()
                val vitalTiles: List<@Composable (Modifier) -> Unit> = shownVitals.map { t ->
                    { m ->
                        val list = vitals.filter { it.type == t.key && HealthVisuals.isComparable(it) }.takeLast(10)
                        val last = list.lastOrNull()
                        ReadingTile(
                            t.short, HealthVisuals.vitalDrawing(t), HealthVisuals.vitalHue(t), last?.let { HealthVisuals.value(it, units, gu) }, HealthVisuals.unit(t, units, gu),
                            last?.let { listOfNotNull(HealthVisuals.assess(it)?.label, Health.ago(it.time)).joinToString(", ") } ?: "Add a reading", m, list.map { it.value.toFloat() },
                        ) { if (last != null) openVital(t) else sheet = HealthSheet.Vital(t) }
                    }
                }
                TwoUp(vitalTiles + sleepTile)
            }
        }

        // Condition & Lab Panels (organized cleanly by system, accessible even before logging first lab)
        if (category == HealthCategory.ALL || category == HealthCategory.PANELS) {
            val remainingGroups = if (category == HealthCategory.HORMONES) emptyList() else panelGroups.filter {
                if (category == HealthCategory.ALL) it != LabGroup.THYROID else true
            }
            item {
                SectionTitle(
                    "Lab tests",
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

            if (com.sano.fasting.domain.Insight.LAB_TIMELINE.on(s) && labs.isNotEmpty()) item(key = "lab_timeline") {
                PieceGroup {
                    PieceRow(InnerPiece, "All results over time", "${labs.map { it.marker }.distinct().size} tests with their trends", "trends", com.sano.fasting.ui.theme.Hue.LABS, onClick = openLabTimeline)
                }
            }
            item(key = "panels") {
                PieceGroup {
                    visibleGroups.forEach { g ->
                        PanelOverviewCard(
                            group = g,
                            results = labs.filter { (LabCatalog.of(it.marker)?.group) == g },
                            dueItem = due.firstOrNull { it.group == g },
                            onClick = { openPanel(g) },
                            onQuickAdd = { sheet = HealthSheet.Lab(LabCatalog.inGroup(g).firstOrNull()?.key) },
                            shape = InnerPiece,
                        )
                    }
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
            item { SectionTitle("Reports", action = "Add") { sheet = HealthSheet.Report(checkup = false) } }
            if (reports.isEmpty()) {
                item {
                    SanoCard(Modifier.fillMaxWidth()) {
                        EmptyState(
                            Icons.Rounded.Description,
                            "Store medical reports offline",
                            "Attach lab PDFs, scan summaries or prescriptions. Encrypted on your device.",
                            scene = KairoEmptyScene.NO_REPORTS,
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

    if (addReading) com.sano.fasting.ui.home.AddReadingFlow(vm, s, onClose = { addReading = false })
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
    SanoCard(Modifier.fillMaxWidth().kairoEntrance(1), onClick = { if (!tracked && summary.spans.isEmpty()) onEnable(); onOpen() }, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AreaMark("cycle", cycleColor, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Period and cycle", style = MaterialTheme.typography.titleMedium)
                    summary.currentCycleDay?.let { day ->
                        Pill("Day $day", cycleColor)
                    }
                }
                val text = when {
                    summary.isOnPeriodToday -> "Period active, ${summary.currentPhase?.label ?: "Menstrual"}"
                    summary.daysUntilNextPeriod != null -> {
                        val fmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
                        val countdown = when {
                            summary.daysUntilNextPeriod == 0 -> "Expected today"
                            summary.daysUntilNextPeriod == 1 -> "Expected tomorrow"
                            summary.daysUntilNextPeriod < 0 -> "Late by ${-summary.daysUntilNextPeriod}d"
                            else -> "In ${summary.daysUntilNextPeriod} days"
                        }
                        "$countdown (${summary.nextPeriodStart?.let { fmt.format(it) } ?: ""}), ${summary.currentPhase?.label ?: ""}"
                    }
                    else -> "Dates, flow and symptoms"
                }
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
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
    SanoCard(Modifier.fillMaxWidth().kairoEntrance(1), onClick = onOpen, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AreaMark("fasting", Hue.FASTING.tint, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Fasting", style = MaterialTheme.typography.titleMedium)
                    Pill(s.plan.title, Hue.FASTING.tint)
                }
                val desc = if (activeFast != null) {
                    val elapsed = activeFast.durationMillis(now)
                    val stage = FastingStages.current(elapsed)
                    "${Format.duration(elapsed)} elapsed, ${stage.title}"
                } else {
                    "Not fasting now"
                }
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            if (activeFast == null) {
                SanoTonalButton(
                    text = "Start",
                    onClick = onToggle,
                    icon = Icons.Rounded.PlayArrow,
                    height = 38.dp,
                )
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
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    shape: Shape = BlockShape,
) {
    val large = LocalDensity.current.fontScale >= 1.3f
    val color = HealthVisuals.groupColor(group)
    val latestPerMarker = results.groupBy { labKey(it) }.mapValues { (_, l) -> l.maxBy { it.time } }
    val ordered = latestPerMarker.values.sortedBy { r ->
        LabCatalog.markers.indexOfFirst { it.key == r.marker }.let { if (it < 0) Int.MAX_VALUE else it }
    }
    val flagged = ordered.count { Health.lab(it).level != Level.NORMAL }

    SanoCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp), shape = shape) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VitaIcon(HealthVisuals.groupDrawing(group), Hue.of(color)!!)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(group.title, style = MaterialTheme.typography.titleMedium)
                    if (flagged > 0) Pill("$flagged flagged", Brand.Coral)
                }
                if (ordered.isNotEmpty()) {
                    val lastTime = results.maxOf { it.time }
                    Text(
                        "Last tested ${Health.ago(lastTime)}" + (dueItem?.let { ", ${Health.dueLabel(it.dueTime)}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (dueItem != null && dueItem.dueTime < System.currentTimeMillis()) Brand.Coral else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text("No results yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (!large) SanoIconWell(Icons.Rounded.Add, "Add a ${group.title} result", onClick = onQuickAdd)
        }
        if (large) SanoTonalButton("Add result", onClick = onQuickAdd, modifier = Modifier.padding(start = 52.dp, top = 8.dp))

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
                        ClinicalRangeGauge(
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
            IconBadge(Icons.Rounded.HealthAndSafety, Hue.LABS.tint, size = 38.dp)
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
                    lastTest?.let { "Last test ${Health.ago(it)}, ${Format.date(it)}" }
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
        SanoPrimaryButton(
            text = "Log full check-up",
            onClick = onLogCheckup,
            icon = Icons.Rounded.Add,
            modifier = Modifier.fillMaxWidth(),
            height = 46.dp,
        )
    }
}

@Composable
fun ReportRow(r: ReportEntity, files: Int, results: Int, onClick: () -> Unit) {
    SanoCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(HealthVisuals.categoryIcon(r.category), Hue.LABS.tint, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(Format.date(r.time), r.provider).joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val bits = listOfNotNull(
                    if (files > 0) "$files ${if (files == 1) "file" else "files"}" else null,
                    if (results > 0) "$results results" else null,
                )
                if (bits.isNotEmpty()) Text(bits.joinToString(", "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}
