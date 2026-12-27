package com.sano.fasting.ui.health

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Share
import com.sano.fasting.data.ReminderEntity
import com.sano.fasting.domain.ReminderCadence
import com.sano.fasting.domain.ReminderKind
import com.sano.fasting.ui.meds.ReminderSheet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.ReportFileEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.GlucoseContext
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.LabCatalog
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.VitalType
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.ChartPoint
import com.sano.fasting.ui.components.ClinicalPanelMark
import com.sano.fasting.ui.components.ClinicalRangeGauge
import com.sano.fasting.ui.components.EmptyState
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.KairoRollingText
import com.sano.fasting.ui.components.LineChart
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoChoicePill
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.StatTile
import com.sano.fasting.ui.components.kairoEntrance
import com.sano.fasting.ui.theme.Brand
import kotlinx.coroutines.launch

private enum class Span(val label: String, val days: Long?) { W1("7D", 7), M1("1M", 30), M3("3M", 90), Y1("1Y", 365), ALL("All", null) }

@Composable
private fun DetailScaffold(
    title: String,
    onBack: () -> Unit,
    actions: List<Triple<ImageVector, String, () -> Unit>> = emptyList(),
    content: LazyListScope.() -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { SanoIconWell(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
                actions = { actions.forEach { (icon, label, onClick) -> SanoIconWell(icon, label, onClick = onClick) } },
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
private fun SpanChips(span: Span, onChange: (Span) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Span.entries.forEach { r -> SanoChoicePill(text = r.label, selected = span == r, onClick = { onChange(r) }) }
    }
}

// ---------------------------------------------------------------------------------------------------------------------

@Composable
fun VitalDetailScreen(vm: SanoViewModel, s: UserSettings, type: VitalType, onBack: () -> Unit) {
    val all by vm.vitals.collectAsStateWithLifecycle()
    val list = remember(all, type) { all.filter { it.type == type.key } }
    var span by rememberSaveable { mutableStateOf(Span.M1) }
    var ctx by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var showBleDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<VitalEntity?>(null) }
    val units = s.unitSystem; val gu = s.glucoseUnit
    val unit = HealthVisuals.unit(type, units, gu)
    val color = HealthVisuals.vitalColor(type)

    fun display(v: Double): Float = when (type) {
        VitalType.GLUCOSE -> Health.glucoseValue(v, gu).toFloat()
        VitalType.TEMPERATURE -> Health.tempValue(v, units).toFloat()
        else -> v.toFloat()
    }
    val decimals = when (type) {
        VitalType.KETONES, VitalType.TEMPERATURE -> 1
        VitalType.GLUCOSE -> if (gu == com.sano.fasting.domain.GlucoseUnit.MMOL_L) 1 else 0
        else -> 0
    }

    val cutoff = span.days?.let { System.currentTimeMillis() - it * 86_400_000L } ?: Long.MIN_VALUE
    val shown = list.filter { it.time >= cutoff && (ctx == null || it.context == ctx) && HealthVisuals.isComparable(it) }

    val actions = buildList {
        if (type == VitalType.HEART_RATE) {
            add(Triple(Icons.Rounded.BluetoothSearching, "Connect live band") { showBleDialog = true })
        }
        add(Triple(Icons.Rounded.Add, "Add reading") { adding = true })
    }

    DetailScaffold(type.title, onBack, actions) {
        val last = list.lastOrNull(HealthVisuals::isComparable)
        item {
            SanoCard(Modifier.fillMaxWidth().kairoEntrance(0), accent = color) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ClinicalPanelMark(HealthArea.forVital(type).key, color, size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("LATEST", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.Bottom) {
                            KairoRollingText(last?.let { HealthVisuals.value(it, units, gu) } ?: "—", style = MaterialTheme.typography.displaySmall)
                            Spacer(Modifier.width(6.dp))
                            Text(unit, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                        }
                        if (last != null) Text(
                            listOfNotNull(HealthVisuals.subtitle(last), Format.dayTime(last.time)).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (last != null) AssessmentPill(HealthVisuals.assess(last))
                }
            }
        }
        item {
            SanoCard(Modifier.fillMaxWidth()) {
                Text("Trend", style = MaterialTheme.typography.titleLarge)
                if (type == VitalType.GLUCOSE) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SanoChoicePill(text = "All", selected = ctx == null, onClick = { ctx = null })
                        GlucoseContext.entries.forEach { c ->
                            SanoChoicePill(text = c.label, selected = ctx == c.key, accent = color, onClick = { ctx = c.key })
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                val points = shown.map { ChartPoint(it.time, display(it.value)) }
                val band: Pair<Float?, Float?>? = when (type) {
                    VitalType.GLUCOSE -> if (ctx == GlucoseContext.FASTING.key || ctx == GlucoseContext.BEFORE_MEAL.key) display(70.0) to display(99.0) else display(70.0) to display(139.0)
                    VitalType.HEART_RATE -> 60f to 100f
                    VitalType.SPO2 -> 95f to 100f
                    VitalType.KETONES -> 0.5f to 3f
                    VitalType.TEMPERATURE -> display(36.1) to display(37.2)
                    VitalType.BLOOD_PRESSURE -> null
                }
                LineChart(
                    points = points,
                    color = color,
                    valueLabel = { Health.number(it.toDouble(), decimals) },
                    dateLabel = { Format.shortDate(it) },
                    secondary = if (type == VitalType.BLOOD_PRESSURE) shown.mapNotNull { v -> v.value2?.let { ChartPoint(v.time, it.toFloat()) } } else emptyList(),
                    secondaryColor = Brand.Sky,
                    band = band,
                    tooltip = { i -> "${HealthVisuals.value(shown[i], units, gu)} $unit · ${Format.shortDate(shown[i].time)}" },
                )
                if (type == VitalType.BLOOD_PRESSURE && points.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    LegendDot("Systolic", color); LegendDot("Diastolic", Brand.Sky)
                }
                Spacer(Modifier.height(8.dp))
                SpanChips(span) { span = it }
            }
        }
        if (shown.isNotEmpty()) item {
            val values = shown.map { display(it.value) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val avg = if (type == VitalType.BLOOD_PRESSURE) {
                    "${values.average().toInt()}/${shown.mapNotNull { it.value2 }.average().toInt()}"
                } else Health.number(values.average(), decimals)
                StatTile(HealthVisuals.vitalIcon(type), avg, "Average", color, Modifier.weight(1f))
                StatTile(HealthVisuals.vitalIcon(type), Health.number(values.min().toDouble(), decimals), "Lowest", Brand.Sky, Modifier.weight(1f))
                StatTile(HealthVisuals.vitalIcon(type), Health.number(values.max().toDouble(), decimals), "Highest", Brand.Coral, Modifier.weight(1f))
            }
        }
        if (type == VitalType.BLOOD_PRESSURE || type == VitalType.GLUCOSE) item {
            val inRange = shown.count { HealthVisuals.assess(it)?.level == com.sano.fasting.domain.Level.NORMAL }
            if (shown.isNotEmpty()) Text(
                "$inRange of ${shown.size} readings in the normal range for this period",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
            )
        }
        item { SectionTitle("History") }
        if (list.isEmpty()) item { SanoCard(Modifier.fillMaxWidth()) { EmptyState(HealthVisuals.vitalIcon(type), "No readings yet", HealthVisuals.vitalHints[type] ?: "") } }
        items(list.reversed().take(100), key = { it.id }) { v ->
            SanoCard(Modifier.fillMaxWidth(), onClick = { editing = v }, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${HealthVisuals.value(v, units, gu)} $unit", style = MaterialTheme.typography.titleMedium)
                        Text(
                            listOfNotNull(Format.dayTime(v.time), HealthVisuals.subtitle(v), v.note).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    AssessmentPill(HealthVisuals.assess(v))
                }
            }
        }
        item {
            Text(Health.DISCLAIMER, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
        }
    }
    if (adding) VitalSheet(type, units, gu, null, onDismiss = { adding = false }, onSave = { vm.saveVital(it); adding = false })
    editing?.let { e ->
        VitalSheet(type, units, gu, e, onDismiss = { editing = null }, onSave = { vm.saveVital(it); editing = null }, onDelete = { vm.deleteVital(it); editing = null })
    }
    if (showBleDialog) {
        BleHeartRateDialog(vm = vm, onDismiss = { showBleDialog = false })
    }
}

@Composable
private fun LegendDot(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Canvas(Modifier.padding(end = 6.dp).width(10.dp).height(10.dp)) { drawCircle(color) }
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------------------------------------------------------------

@Composable
fun PanelDetailScreen(
    vm: SanoViewModel,
    s: UserSettings,
    group: LabGroup,
    onBack: () -> Unit,
    openLab: (String) -> Unit,
) {
    val allLabs by vm.labResults.collectAsStateWithLifecycle()
    val meds by vm.medications.collectAsStateWithLifecycle()
    val dueItems by vm.dueItems.collectAsStateWithLifecycle()
    val groupMarkers = remember(group) { LabCatalog.inGroup(group) }
    val groupResults = remember(allLabs, group) {
        allLabs.filter { (LabCatalog.of(it.marker)?.group ?: LabGroup.OTHER) == group }
    }
    val customResults = remember(groupResults) {
        groupResults.filter { LabCatalog.of(it.marker) == null }
    }
    val due = dueItems.firstOrNull { it.group == group }
    val color = HealthVisuals.groupColor(group)

    var logMarkerKey by remember { mutableStateOf<String?>(null) }
    var showAddAny by remember { mutableStateOf(false) }
    var reminderDraft by remember { mutableStateOf<ReminderEntity?>(null) }

    val thyroidMeds = if (group == LabGroup.THYROID) {
        meds.filter {
            it.name.contains("thyro", ignoreCase = true) ||
                it.purpose.contains("thyroid", ignoreCase = true)
        }
    } else emptyList()

    DetailScaffold(
        title = group.title,
        onBack = onBack,
        actions = listOf(
            Triple(Icons.Rounded.NotificationsActive, "Schedule reminder") {
                reminderDraft = ReminderEntity(
                    title = "${group.title} lab panel",
                    kind = ReminderKind.TEST.key,
                    frequency = ReminderCadence.MONTHLY.key,
                    minuteOfDay = 9 * 60,
                    notes = groupMarkers.take(3).joinToString(", ") { it.name },
                )
            },
            Triple(Icons.Rounded.Add, "Log result") { showAddAny = true },
        ),
    ) {
        item {
            val recordedCount = groupMarkers.count { m -> groupResults.any { it.marker == m.key } }
            val latestTime = groupResults.maxOfOrNull { it.time }
            SanoCard(Modifier.fillMaxWidth().kairoEntrance(0), accent = color) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ClinicalPanelMark(HealthArea.forLabGroup(group).key, color, size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "$recordedCount of ${groupMarkers.size} markers tracked",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        val sub = listOfNotNull(
                            latestTime?.let { "Last tested ${Health.ago(it)}" } ?: "No results recorded yet",
                            due?.let { Health.dueLabel(it.dueTime) },
                        ).joinToString(" · ")
                        Text(
                            sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (due != null && due.dueTime < System.currentTimeMillis()) Brand.Coral else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (thyroidMeds.isNotEmpty()) {
            item {
                SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Medication, Brand.Teal, size = 34.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Linked thyroid medication", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                thyroidMeds.joinToString(", ") { "${it.name}${if (it.dose.isNotBlank()) " ${it.dose}" else ""}" },
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }
            }
        }

        item { SectionTitle("Panel markers") }
        items(groupMarkers, key = { it.key }) { marker ->
            val history = groupResults.filter { it.marker == marker.key }.sortedBy { it.time }
            val latest = history.lastOrNull()
            SanoCard(
                Modifier.fillMaxWidth(),
                onClick = { if (latest != null) openLab(marker.key) else logMarkerKey = marker.key },
                contentPadding = PaddingValues(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(marker.name, style = MaterialTheme.typography.titleSmall)
                        if (latest != null) {
                            val dec = marker.decimals
                            Text(
                                "${Health.number(latest.value, dec)} ${latest.unit} · Ref ${Health.range(latest.refLow ?: marker.low, latest.refHigh ?: marker.high, dec)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                "Tested ${Health.ago(latest.time)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                "Ref ${Health.range(marker.low, marker.high, marker.decimals)} ${marker.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                marker.about,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    if (latest != null) {
                        AssessmentPill(Health.lab(latest))
                    }
                    SanoIconWell(Icons.Rounded.Add, "Log ${marker.name}", onClick = { logMarkerKey = marker.key }, tint = color)
                }
                if (latest != null) {
                    val (lo, hi) = Health.rangeOf(latest)
                    if (lo != null || hi != null) {
                        Spacer(Modifier.height(6.dp))
                        ClinicalRangeGauge(
                            value = latest.value,
                            low = lo,
                            high = hi,
                            indicatorColor = HealthVisuals.levelColor(Health.lab(latest).level),
                        )
                    }
                }
            }
        }

        if (customResults.isNotEmpty()) {
            item { SectionTitle("Custom markers") }
            val latestCustom = customResults.groupBy { labKey(it) }.mapValues { it.value.maxBy { r -> r.time } }.values.toList()
            items(latestCustom, key = { it.id }) { r ->
                SanoCard(Modifier.fillMaxWidth(), onClick = { openLab(labKey(r)) }, contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, style = MaterialTheme.typography.titleSmall)
                            Text("${Health.number(r.value, 2)} ${r.unit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        AssessmentPill(Health.lab(r))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }

        item {
            Text(Health.DISCLAIMER, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
        }
    }

    logMarkerKey?.let { key ->
        LabResultSheet(key, null, onDismiss = { logMarkerKey = null }, onSave = { vm.saveLab(it); logMarkerKey = null })
    }
    if (showAddAny) {
        LabResultSheet(groupMarkers.firstOrNull()?.key, null, onDismiss = { showAddAny = false }, onSave = { vm.saveLab(it); showAddAny = false })
    }
    reminderDraft?.let { draft ->
        ReminderSheet(
            initial = draft,
            onDismiss = { reminderDraft = null },
            onSave = { vm.saveReminder(it); reminderDraft = null },
            onTest = { vm.testReminder(it) },
        )
    }
}

// ---------------------------------------------------------------------------------------------------------------------

@Composable
fun LabDetailScreen(vm: SanoViewModel, key: String, onBack: () -> Unit, openReport: (Long) -> Unit) {
    val all by vm.labResults.collectAsStateWithLifecycle()
    val reports by vm.reports.collectAsStateWithLifecycle()
    val list = remember(all, key) { all.filter { labKey(it) == key }.sortedBy { it.time } }
    val marker = LabCatalog.of(key)
    val name = marker?.name ?: key.removePrefix("custom:")
    var span by rememberSaveable { mutableStateOf(Span.ALL) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LabResultEntity?>(null) }
    val group = marker?.group ?: LabGroup.OTHER
    val color = HealthVisuals.groupColor(group)
    val decimals = marker?.decimals ?: 2

    DetailScaffold(name, onBack, listOf(Triple(Icons.Rounded.Add, "Add result") { adding = true })) {
        val last = list.lastOrNull()
        item {
            SanoCard(Modifier.fillMaxWidth().kairoEntrance(0), accent = color) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ClinicalPanelMark(HealthArea.forLabGroup(group).key, color, size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(group.title.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(last?.let { Health.number(it.value, decimals) } ?: "—", style = MaterialTheme.typography.displaySmall)
                            Spacer(Modifier.width(6.dp))
                            Text(last?.unit ?: marker?.unit ?: "", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                        }
                        if (last != null) {
                            val (lo, hi) = Health.rangeOf(last)
                            Text("Tested ${Health.ago(last.time)} · range ${Health.range(lo, hi, decimals)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (last != null) AssessmentPill(Health.lab(last))
                }
                marker?.about?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            SanoCard(Modifier.fillMaxWidth()) {
                Text("Trend", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                val cutoff = span.days?.let { System.currentTimeMillis() - it * 86_400_000L } ?: Long.MIN_VALUE
                val shown = list.filter { it.time >= cutoff }
                val range = last?.let { Health.rangeOf(it) } ?: (marker?.low to marker?.high)
                LineChart(
                    points = shown.map { ChartPoint(it.time, it.value.toFloat()) },
                    color = color,
                    valueLabel = { Health.number(it.toDouble(), decimals) },
                    dateLabel = { Format.shortDate(it) },
                    band = if (range.first != null || range.second != null) range.first?.toFloat() to range.second?.toFloat() else null,
                )
                Spacer(Modifier.height(8.dp))
                SpanChips(span) { span = it }
            }
        }
        item { SectionTitle("History") }
        if (list.isEmpty()) item { SanoCard(Modifier.fillMaxWidth()) { EmptyState(HealthVisuals.groupIcon(group), "No results yet", "Add a result from your latest report.") } }
        items(list.reversed(), key = { it.id }) { r ->
            val report = r.reportId?.let { id -> reports.firstOrNull { it.id == id } }
            SanoCard(Modifier.fillMaxWidth(), onClick = { editing = r }, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${Health.number(r.value, decimals)} ${r.unit}", style = MaterialTheme.typography.titleMedium)
                        Text(Format.date(r.time), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (report != null) TextButton(onClick = { openReport(report.id) }, contentPadding = PaddingValues(0.dp)) {
                            Text("From: ${report.title}", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    AssessmentPill(Health.lab(r))
                }
            }
        }
        item {
            Text(Health.DISCLAIMER, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
        }
    }
    if (adding) LabResultSheet(marker?.key ?: "custom", null, onDismiss = { adding = false }, onSave = { vm.saveLab(it); adding = false })
    editing?.let { e ->
        LabResultSheet(null, e, onDismiss = { editing = null }, onSave = { vm.saveLab(it); editing = null }, onDelete = { vm.deleteLab(it); editing = null })
    }
}

// ---------------------------------------------------------------------------------------------------------------------

@Composable
fun ReportDetailScreen(vm: SanoViewModel, id: Long, onBack: () -> Unit, openLab: (String) -> Unit) {
    val reports by vm.reports.collectAsStateWithLifecycle()
    val allFiles by vm.reportFiles.collectAsStateWithLifecycle()
    val allLabs by vm.labResults.collectAsStateWithLifecycle()
    val report = reports.firstOrNull { it.id == id }
    val files = allFiles.filter { it.reportId == id }
    val results = allLabs.filter { it.reportId == id }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var zoom by remember { mutableStateOf<ZoomTarget?>(null) }

    if (report == null) {
        // Deleted (or not loaded yet): leave once the list has loaded without it.
        LaunchedEffect(reports) { if (reports.isNotEmpty() || allFiles.isNotEmpty()) onBack() }
        DetailScaffold("Report", onBack) { }
        return
    }

    fun share(selection: List<ReportFileEntity>) = scope.launch {
        runCatching {
            val uris = ArrayList(selection.map { f -> vm.reportStore.uriFor(vm.reportStore.decryptForViewing(f.fileId, f.name)) })
            val send = if (uris.size == 1) Intent(Intent.ACTION_SEND).apply {
                type = selection.first().mime; putExtra(Intent.EXTRA_STREAM, uris.first())
            } else Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"; putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
            send.putExtra(Intent.EXTRA_SUBJECT, "${report.title} — ${Format.date(report.time)}")
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(Intent.createChooser(send, "Share report"))
        }.onFailure { vm.toast("Could not share: ${it.message}") }
    }

    val actions = buildList {
        if (files.isNotEmpty()) add(Triple(Icons.Rounded.Share, "Share", { share(files); Unit }))
        add(Triple(Icons.Rounded.Edit, "Edit", { editing = true }))
        add(Triple(Icons.Rounded.Delete, "Delete", { deleting = true }))
    }

    DetailScaffold(report.title, onBack, actions) {
        item {
            SanoCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(HealthVisuals.categoryIcon(report.category), Brand.Sky, size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(report.category, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Format.date(report.time), style = MaterialTheme.typography.titleLarge)
                        report.provider?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                report.note?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
                if (results.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    val flagged = results.count { Health.lab(it).level != com.sano.fasting.domain.Level.NORMAL }
                    Text(
                        if (flagged == 0) "All ${results.size} results in range" else "$flagged of ${results.size} results outside the typical range",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (flagged == 0) Brand.Teal else Brand.Amber,
                    )
                }
            }
        }
        if (results.isNotEmpty()) {
            item { SectionTitle("Results") }
            item {
                SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
                    results.sortedBy { r -> LabCatalog.markers.indexOfFirst { it.key == r.marker }.let { if (it < 0) Int.MAX_VALUE else it } }.forEach { r ->
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                Text(r.name, style = MaterialTheme.typography.bodyLarge)
                                val (lo, hi) = Health.rangeOf(r)
                                val dec = LabCatalog.of(r.marker)?.decimals ?: 2
                                Text("${Health.number(r.value, dec)} ${r.unit} · range ${Health.range(lo, hi, dec)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            AssessmentPill(Health.lab(r))
                            SanoIconWell(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Trend for ${r.name}", onClick = { openLab(labKey(r)) })
                        }
                    }
                }
            }
        }
        item { SectionTitle("Documents (${files.size})") }
        if (files.isEmpty()) item {
            SanoCard(Modifier.fillMaxWidth()) { EmptyState(Icons.Rounded.Edit, "No files attached", "Tap edit to attach the PDF or photograph the pages.") }
        }
        files.forEach { f -> attachmentItems(vm, f, onZoom = { zoom = it }, onShare = { share(listOf(f)) }) }
    }

    if (editing) ReportSheet(vm, report, files, results, checkup = false, onDismiss = { editing = false })
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Delete this report?") },
        text = { Text("The report, its ${files.size} files and ${results.size} linked results will be removed from this phone.") },
        confirmButton = { TextButton(onClick = { deleting = false; vm.deleteReport(report); onBack() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
    zoom?.let { ZoomDialog(it) { zoom = null } }
}
