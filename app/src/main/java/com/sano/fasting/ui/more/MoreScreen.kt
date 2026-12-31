package com.sano.fasting.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.PieceRow
import com.sano.fasting.ui.components.Pieces
import com.sano.fasting.ui.components.SanoSwitch
import com.sano.fasting.ui.theme.Hue

@Composable
fun MoreScreen(vm: SanoViewModel, s: UserSettings, open: (String) -> Unit, openProfile: () -> Unit) {
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    fun row(icon: String, hue: Hue, title: String, detail: String? = null, onClick: () -> Unit): @Composable (Shape) -> Unit = { shape -> PieceRow(shape, title, detail, icon, hue, onClick = onClick) }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("More", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() }) }
        item {
            Pieces(rows = listOf(
                row("emergency", Hue.EMERGENCY, "Emergency card", "Allergies, medicines and who to call") { open("emergency") },
                row("family", Hue.SENIOR, "Weekly summary", "Send family a short update") { open("summary") },
                { shape ->
                    PieceRow(shape, "Simple mode", "Bigger text and buttons, less on screen", "simple_mode", Hue.SENIOR,
                        Modifier.clip(shape).toggleable(s.simpleMode, role = Role.Switch) { v -> vm.updateSettings { it.copy(simpleMode = v) } }, wrap = false) { SanoSwitch(s.simpleMode, null) }
                },
            ))
        }
        item {
            Pieces(rows = buildList {
                add(row("weight", Hue.BODY, "Weight and measurements") { open("body") })
                add(row("food", Hue.FOOD, "Meals and daily log") { open("journal") })
                add(row("trends", Hue.STEPS, "Insights", "Highlights, trends and patterns") { open("insights") })
                if (HealthArea.SLEEP in tracked) add(row("sleep", Hue.FASTING, "Sleep") { open("health/sleep") })
                if (HealthArea.CYCLE in tracked) add(row("cycle", Hue.WOMEN, "Period and cycle") { open("health/cycle") })
                add(row("fasting", Hue.FASTING, "Fasting", if (HealthArea.FASTING in tracked) null else "Optional, off") { open("fast") })
            })
        }
        item {
            Pieces(rows = listOf(
                row("person", Hue.SENIOR, "My profile", "Your answers and the reminders they set", openProfile),
                row("health", Hue.HEART, "What I track") { open("tracking") },
                row("share", Hue.LABS, "Share my progress", "Make a picture for WhatsApp, Instagram and others") { open("share") },
                row("sync", Hue.SENIOR, "Connected devices and apps") { open("connected_health") },
                row("settings", Hue.LABS, "Settings and backup") { open("settings") },
            ))
        }
    }
}
