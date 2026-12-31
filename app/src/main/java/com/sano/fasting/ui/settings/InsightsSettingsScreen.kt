package com.sano.fasting.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.Analytics
import com.sano.fasting.domain.Insight
import com.sano.fasting.domain.Metric
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.ChoiceDialog
import com.sano.fasting.ui.components.PieceGroup
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.SettingPiece
import com.sano.fasting.ui.components.SwitchPiece

/** Settings → Insights & analytics: one switch for each kind of analysis, plus the goals they measure against. */
@Composable
fun InsightsSettingsScreen(vm: SanoViewModel, s: UserSettings) {
    var dialog by remember { mutableStateOf<String?>(null) }
    val on = Insight.entries.count { it.on(s) }
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text(
                "Choose what VitaSync works out from your readings. Everything is worked out on your phone and nothing leaves it. $on of ${Insight.entries.size} are on.",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SanoTonalButton("Turn all on", onClick = { vm.updateSettings { it.copy(insightSwitches = Insight.entries.associate { i -> i.key to true }) } }, modifier = Modifier.weight(1f))
                SanoTonalButton("Back to the start", onClick = { vm.updateSettings { it.copy(insightSwitches = emptyMap()) } }, modifier = Modifier.weight(1f))
            }
        }
        item {
            PieceGroup("The essentials") {
                Insight.entries.filter { it.defaultOn }.forEach { i -> SwitchPiece(null, i.title, i.blurb, i.on(s)) { vm.setInsight(i, it) } }
            }
        }
        item {
            PieceGroup("More to explore") {
                Insight.entries.filter { !it.defaultOn }.forEach { i -> SwitchPiece(null, i.title, i.blurb, i.on(s)) { vm.setInsight(i, it) } }
            }
        }
        item {
            PieceGroup("Goals and widget") {
                SettingPiece(Icons.Rounded.NightsStay, "Sleep goal", Analytics.minutes(s.sleepGoalMinutes)) { dialog = "sleep" }
                SettingPiece(Icons.Rounded.Insights, "Step goal", String.format(java.util.Locale.getDefault(), "%,d a day", s.stepGoal)) { dialog = "steps" }
                SettingPiece(Icons.Rounded.Insights, "Trend widget shows", Metric.of(s.widgetMetric)?.title ?: "Weight") { dialog = "widget" }
            }
        }
        item {
            Text(
                "Add the trend widget from your home screen: touch and hold an empty space, choose Widgets, then VitaSync.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    when (dialog) {
        "sleep" -> {
            val options = (12..20).map { it * 30 }
            ChoiceDialog("Sleep goal", options.map { Analytics.minutes(it) }, options.indexOf(s.sleepGoalMinutes).coerceAtLeast(0), onDismiss = { dialog = null }) { i ->
                vm.updateSettings { it.copy(sleepGoalMinutes = options[i]) }; dialog = null
            }
        }
        "steps" -> {
            val options = listOf(3000, 4000, 5000, 6000, 7000, 7500, 8000, 9000, 10000, 12000, 15000)
            ChoiceDialog("Step goal", options.map { String.format(java.util.Locale.getDefault(), "%,d", it) }, options.indexOf(s.stepGoal).coerceAtLeast(0), onDismiss = { dialog = null }) { i ->
                vm.updateSettings { it.copy(stepGoal = options[i]) }; dialog = null
            }
        }
        "widget" -> {
            val options = Metric.entries
            ChoiceDialog("Trend widget shows", options.map { it.title }, options.indexOfFirst { it.key == s.widgetMetric }.coerceAtLeast(0), onDismiss = { dialog = null }) { i ->
                vm.setWidgetMetric(options[i]); dialog = null
            }
        }
    }
}
