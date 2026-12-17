package com.sano.fasting.ui.body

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.MeasurementEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.domain.Format
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.SheetRequest
import com.sano.fasting.ui.components.ChartPoint
import com.sano.fasting.ui.components.ClinicalPanelMark
import com.sano.fasting.ui.components.EmptyState
import com.sano.fasting.ui.components.KairoEmptyScene
import com.sano.fasting.ui.components.KairoRollingText
import com.sano.fasting.ui.components.LineChart
import com.sano.fasting.ui.components.LinearMeter
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoChoicePill
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.TextInputDialog
import com.sano.fasting.ui.components.kairoEntrance
import com.sano.fasting.ui.components.parseDecimal
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.KairoMetrics
import com.sano.fasting.ui.theme.Sano
import java.util.Locale
import kotlin.math.abs

enum class Metric(val label: String, val isWeight: Boolean = false, val isPercent: Boolean = false, val get: (MeasurementEntity) -> Double? = { null }) {
    WEIGHT("Weight", isWeight = true),
    WAIST("Waist", get = { it.waistCm }),
    HIPS("Hips", get = { it.hipsCm }),
    CHEST("Chest", get = { it.chestCm }),
    ARM("Arms", get = { it.armCm }),
    THIGH("Thighs", get = { it.thighCm }),
    NECK("Neck", get = { it.neckCm }),
    BODY_FAT("Body fat", isPercent = true, get = { it.bodyFatPct }),
}

private enum class Range(val label: String, val days: Long?) { M1("1M", 30), M3("3M", 90), M6("6M", 180), Y1("1Y", 365), ALL("All", null) }

@Composable
fun BodyScreen(vm: SanoViewModel, s: UserSettings, sheetRequest: SheetRequest?, onSheetHandled: () -> Unit, openSettings: () -> Unit) {
    val weights by vm.weights.collectAsStateWithLifecycle()
    val measurements by vm.measurements.collectAsStateWithLifecycle()
    var metric by rememberSaveable { mutableStateOf(Metric.WEIGHT) }
    var range by rememberSaveable { mutableStateOf(Range.M3) }
    var logWeight by rememberSaveable { mutableStateOf(false) }
    var logMeasure by rememberSaveable { mutableStateOf(false) }
    var editGoal by rememberSaveable { mutableStateOf(false) }
    var editHeight by rememberSaveable { mutableStateOf(false) }
    var deleteWeight by remember { mutableStateOf<WeightEntity?>(null) }
    var deleteMeasure by remember { mutableStateOf<MeasurementEntity?>(null) }

    LaunchedEffect(sheetRequest) {
        if (sheetRequest == SheetRequest.WEIGHT) { logWeight = true; onSheetHandled() }
    }

    val units = s.unitSystem
    val latest = weights.lastOrNull()
    val start = s.startWeightKg ?: weights.firstOrNull()?.kg

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.kairoEntrance(0)) {
                Column(Modifier.weight(1f)) {
                    Text("Body", style = MaterialTheme.typography.headlineMedium)
                    Text("Weight, BMI and measurements", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SanoIconWell(Icons.Rounded.Settings, "Settings", onClick = openSettings)
            }
        }
        item {
            SanoCard(Modifier.fillMaxWidth().kairoEntrance(1), accent = MaterialTheme.colorScheme.primary) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ClinicalPanelMark("weight", MaterialTheme.colorScheme.primary, size = 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("CURRENT WEIGHT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    KairoRollingText(
                        text = latest?.let { Format.weight(it.kg, units, withUnit = false) } ?: "—",
                        style = MaterialTheme.typography.displayMedium,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(Format.weightUnit(units), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                    Spacer(Modifier.weight(1f))
                    if (latest != null && start != null) {
                        val d = latest.kg - start
                        Text(
                            "${Format.weightDelta(d, units)} since start",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (d <= 0) Sano.extras.success else Sano.extras.warning,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                val goal = s.goalWeightKg
                if (goal != null && start != null && latest != null) {
                    val progress = if (start == goal) 1f else ((start - latest.kg) / (start - goal)).toFloat()
                    Row {
                        Text("Start ${Format.weight(start, units)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text("Goal ${Format.weight(goal, units)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { editGoal = true })
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearMeter(progress, MaterialTheme.colorScheme.primary, height = 6.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (progress >= 1f) "Goal reached" else "${(progress.coerceIn(0f, 1f) * 100).toInt()}% of goal · ${Format.weight(abs(latest.kg - goal), units)} remaining",
                        style = MaterialTheme.typography.labelLarge,
                    )
                } else {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { editGoal = true }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Flag, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Set a goal weight to track progress", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val bmi = if (latest != null && s.heightCm != null) Format.bmi(latest.kg, s.heightCm) else null
                    BodyStatTile("BMI", bmi?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: "Add height",
                        bmi?.let { Format.bmiCategory(it) } ?: "Tap to set", Modifier.weight(1f)) { if (bmi == null) editHeight = true }
                    val low = weights.minByOrNull { it.kg }
                    BodyStatTile("Lowest", low?.let { Format.weight(it.kg, units) } ?: "—", low?.let { Format.shortDate(it.time) } ?: "", Modifier.weight(1f))
                    BodyStatTile("Entries", "${weights.size}", "weigh-ins", Modifier.weight(1f))
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.kairoEntrance(2)) {
                SanoPrimaryButton("Log weight", onClick = { logWeight = true }, icon = Icons.Rounded.MonitorWeight, modifier = Modifier.weight(1f))
                SanoTonalButton("Measure", onClick = { logMeasure = true }, icon = Icons.Rounded.Straighten, accent = Brand.Lilac, modifier = Modifier.weight(1f), height = 50.dp)
            }
        }
        item {
            SanoCard(Modifier.fillMaxWidth().kairoEntrance(3)) {
                Text("Trend", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Metric.entries.forEach { m ->
                        SanoChoicePill(
                            text = m.label,
                            selected = metric == m,
                            accent = if (m.isWeight) MaterialTheme.colorScheme.primary else Brand.Lilac,
                            onClick = { metric = m },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                val cutoff = range.days?.let { System.currentTimeMillis() - it * 86_400_000L } ?: Long.MIN_VALUE
                val points = remember(metric, range, weights, measurements, units) {
                    if (metric.isWeight) weights.filter { it.time >= cutoff }.map { ChartPoint(it.time, Format.weightValue(it.kg, units).toFloat()) }
                    else measurements.filter { it.time >= cutoff }.mapNotNull { m ->
                        metric.get(m)?.let { v -> ChartPoint(m.time, if (metric.isPercent) v.toFloat() else Format.lengthValue(v, units).toFloat()) }
                    }
                }
                val unit = when { metric.isWeight -> Format.weightUnit(units); metric.isPercent -> "%"; else -> Format.lengthUnit(units) }
                LineChart(
                    points = points,
                    color = if (metric.isWeight) MaterialTheme.colorScheme.primary else Brand.Lilac,
                    goal = if (metric.isWeight) s.goalWeightKg?.let { Format.weightValue(it, units).toFloat() } else null,
                    valueLabel = { String.format(Locale.getDefault(), "%.1f", it) },
                    dateLabel = { Format.shortDate(it) },
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Range.entries.forEach { r ->
                        SanoChoicePill(text = r.label, selected = range == r, onClick = { range = r })
                    }
                }
                if (points.size >= 2) {
                    val change = points.last().value - points.first().value
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${if (change <= 0) "▼" else "▲"} ${String.format(Locale.getDefault(), "%.1f", abs(change))} $unit over this period",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (change <= 0) Sano.extras.success else Sano.extras.warning,
                    )
                }
            }
        }
        item { SectionTitle("Measurements", action = "Add", onAction = { logMeasure = true }) }
        item { MeasurementGrid(measurements, units) { metric = it } }
        if (weights.isNotEmpty()) {
            item { SectionTitle("Weigh-ins") }
            items(weights.takeLast(15).reversed(), key = { "w${it.id}" }) { w ->
                val prev = weights.getOrNull(weights.indexOf(w) - 1)
                SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(Format.weight(w.kg, units), style = MaterialTheme.typography.titleMedium)
                            Text(Format.dayTime(w.time), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (prev != null) {
                            val d = w.kg - prev.kg
                            Text(Format.weightDelta(d, units), style = MaterialTheme.typography.labelLarge,
                                color = if (d <= 0) Sano.extras.success else Sano.extras.warning)
                        }
                        IconButton(onClick = { deleteWeight = w }) { Icon(Icons.Rounded.Delete, "Delete", tint = MaterialTheme.colorScheme.outline) }
                    }
                }
            }
        }
        if (measurements.isNotEmpty()) {
            item { SectionTitle("Measurement history") }
            items(measurements.takeLast(10).reversed(), key = { "m${it.id}" }) { m ->
                SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(Format.date(m.time), style = MaterialTheme.typography.titleSmall)
                            Text(
                                Metric.entries.filter { !it.isWeight }.mapNotNull { mt ->
                                    mt.get(m)?.let { v -> "${mt.label} " + if (mt.isPercent) "${String.format(Locale.getDefault(), "%.1f", v)}%" else Format.length(v, units) }
                                }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { deleteMeasure = m }) { Icon(Icons.Rounded.Delete, "Delete", tint = MaterialTheme.colorScheme.outline) }
                    }
                }
            }
        }
    }

    if (logWeight) WeightSheet(latest?.kg ?: s.startWeightKg, units, onDismiss = { logWeight = false }) { vm.saveWeight(it); logWeight = false }
    if (logMeasure) MeasurementSheet(measurements.lastOrNull(), units, onDismiss = { logMeasure = false }) { vm.saveMeasurement(it); logMeasure = false }
    if (editGoal) TextInputDialog(
        "Goal weight", s.goalWeightKg?.let { Format.weight(it, units, false) } ?: "", "Goal", numeric = true, suffix = Format.weightUnit(units),
        onDismiss = { editGoal = false },
        onConfirm = { t -> parseDecimal(t)?.let { v -> vm.updateSettings { it.copy(goalWeightKg = Format.weightToKg(v, units)) } }; editGoal = false },
    )
    if (editHeight) TextInputDialog(
        "Your height", s.heightCm?.let { String.format(Locale.US, "%.0f", Format.lengthValue(it, units)) } ?: "", "Height", numeric = true,
        suffix = Format.lengthUnit(units), supporting = if (units == com.sano.fasting.data.UnitSystem.IMPERIAL) "Total inches, e.g. 70 for 5′10″" else null,
        onDismiss = { editHeight = false },
        onConfirm = { t -> parseDecimal(t)?.let { v -> vm.updateSettings { it.copy(heightCm = Format.lengthToCm(v, units)) } }; editHeight = false },
    )
    deleteWeight?.let { w ->
        AlertDialog(
            onDismissRequest = { deleteWeight = null },
            title = { Text("Delete weigh-in?") },
            text = { Text("${Format.weight(w.kg, units)} on ${Format.dayTime(w.time)}") },
            confirmButton = { TextButton(onClick = { vm.deleteWeight(w); deleteWeight = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleteWeight = null }) { Text("Cancel") } },
        )
    }
    deleteMeasure?.let { m ->
        AlertDialog(
            onDismissRequest = { deleteMeasure = null },
            title = { Text("Delete measurements?") },
            text = { Text("Entry from ${Format.date(m.time)}") },
            confirmButton = { TextButton(onClick = { vm.deleteMeasurement(m); deleteMeasure = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleteMeasure = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun BodyStatTile(label: String, value: String, sub: String, modifier: Modifier, onClick: (() -> Unit)? = null) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun MeasurementGrid(list: List<MeasurementEntity>, units: com.sano.fasting.data.UnitSystem, onPick: (Metric) -> Unit) {
    val metrics = Metric.entries.filter { !it.isWeight }
    if (list.isEmpty()) {
        SanoCard(Modifier.fillMaxWidth()) {
            EmptyState(Icons.Rounded.Straighten, "No measurements yet", "Track waist, hips, chest and more — often a better signal than the scale.", scene = KairoEmptyScene.NO_LABS)
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        metrics.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { m ->
                    val values = list.mapNotNull { e -> m.get(e) }
                    val last = values.lastOrNull()
                    val first = values.firstOrNull()
                    SanoCard(Modifier.weight(1f), onClick = { onPick(m) }, contentPadding = PaddingValues(14.dp)) {
                        Text(m.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            last?.let { if (m.isPercent) String.format(Locale.getDefault(), "%.1f%%", it) else Format.length(it, units) } ?: "—",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (last != null && first != null && values.size > 1) {
                            val d = last - first
                            val txt = if (m.isPercent) String.format(Locale.getDefault(), "%+.1f%%", d)
                            else (if (d > 0) "+" else "") + Format.length(d, units)
                            Text(txt, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                                color = if (d <= 0) Sano.extras.success else Sano.extras.warning)
                        } else Text(" ", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

