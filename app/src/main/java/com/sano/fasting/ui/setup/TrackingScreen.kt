package com.sano.fasting.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.domain.AreaGroup
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.areaDrawing
import com.sano.fasting.ui.health.HealthVisuals
import com.sano.fasting.ui.theme.Hue

/** Which subjects show up around the app. Changes apply straight away. */
@Composable
fun TrackingScreen(vm: SanoViewModel) {
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    val cycleAllowed by vm.cycleAllowed.collectAsStateWithLifecycle()
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Turning something off hides it. Nothing you've saved is deleted.", style = MaterialTheme.typography.bodyLarge) }
        AreaGroup.entries.forEach { group ->
            item { SectionTitle(group.title) }
            item {
                TileGrid(HealthArea.entries.filter { it.group == group && (cycleAllowed || it != HealthArea.CYCLE) }) { area ->
                    val hue = Hue.of(HealthVisuals.areaColor(area))!!
                    AnswerTile(area.title, hue, area in tracked, areaDrawing(area.key), multi = true, stacked = true) {
                        vm.setTracked(if (area in tracked) tracked - area else tracked + area)
                    }
                }
            }
        }
    }
}
