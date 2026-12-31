package com.sano.fasting.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.domain.Analytics
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.LabCatalog
import com.sano.fasting.domain.LabTrend
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.health.AssessmentPill
import com.sano.fasting.ui.health.HealthVisuals
import com.sano.fasting.ui.health.labKey

/** 6. Every lab test on one page: latest value, its range, the change since last time and a small trend. */
@Composable
fun LabTimelineScreen(vm: SanoViewModel, openLab: (String) -> Unit) {
    val labs by vm.labResults.collectAsStateWithLifecycle()
    val trends = remember(labs) { Analytics.labTrends(labs) }
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Each test with its latest result and how it moved since the one before.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trends.isEmpty()) item { Text("Add lab results or a check-up report to see them here.", style = MaterialTheme.typography.bodyLarge) }
        trends.groupBy { it.group?.title ?: "Other tests" }.forEach { (group, list) ->
            item(key = "g_$group") { SectionTitle(group) }
            items(list, key = { it.marker }) { t -> LabTrendRow(t) { openLab(labKey(t.latest)) } }
        }
        item { Text(Health.DISCLAIMER, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp)) }
    }
}

@Composable
private fun LabTrendRow(t: LabTrend, onClick: () -> Unit) {
    val decimals = LabCatalog.of(t.marker)?.decimals ?: 1
    val color = HealthVisuals.levelColor(t.level)
    SanoCard(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, onClick = onClick, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${Health.number(t.latest.value, decimals)} ${t.unit}" + (t.range.let { (a, b) -> if (a != null || b != null) ", range ${Health.range(a, b, decimals)}" else "" }),
                    style = MaterialTheme.typography.bodyLarge,
                )
                val change = t.change
                Text(
                    listOfNotNull(
                        Format.date(t.latest.time),
                        if (change != null && t.previous != null) {
                            if (kotlin.math.abs(change) < 1e-9) "same as ${Format.shortDate(t.previous.time)}"
                            else "${if (change > 0) "up" else "down"} ${Health.number(kotlin.math.abs(change), decimals)} since ${Format.shortDate(t.previous.time)}"
                        } else "first result",
                    ).joinToString(", "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                AssessmentPill(Health.lab(t.latest))
                if (t.points.size >= 2) Canvas(Modifier.padding(top = 8.dp).width(72.dp).height(26.dp)) {
                    val vs = t.points.map { it.value }
                    val lo = vs.min(); val span = (vs.max() - lo).takeIf { it > 0 } ?: 1.0
                    val r = 3.dp.toPx()
                    val pts = vs.mapIndexed { i, v -> Offset(r + i * (size.width - 2 * r) / (vs.size - 1), (r + (1 - (v - lo) / span) * (size.height - 2 * r)).toFloat()) }
                    pts.zipWithNext { a, b -> drawLine(color, a, b, 2.5.dp.toPx(), StrokeCap.Round) }
                    drawCircle(color, r, pts.last())
                }
            }
        }
    }
}
