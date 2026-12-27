package com.sano.fasting.ui.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.theme.Brand

@Composable
fun MoreScreen(vm: SanoViewModel, s: UserSettings, open: (String) -> Unit, openSetup: () -> Unit) {
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Text("More", style = MaterialTheme.typography.headlineMedium) }
        item {
            Rows {
                MoreRow(Icons.Rounded.ContactPhone, Brand.Coral, "Emergency card", "Allergies, medicines and who to call") { open("emergency") }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp)
                        .toggleable(s.simpleMode, role = Role.Switch) { v -> vm.updateSettings { it.copy(simpleMode = v) } }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    IconBadge(Icons.Rounded.TextIncrease, Brand.Teal, size = 40.dp)
                    Column(Modifier.weight(1f)) {
                        Text("Simple mode", style = MaterialTheme.typography.titleSmall)
                        Text("Bigger text and buttons, and a shorter Today screen", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(s.simpleMode, onCheckedChange = null)
                }
            }
        }
        item {
            Rows {
                MoreRow(Icons.Rounded.MonitorWeight, Brand.Teal, "Weight and measurements", null) { open("body") }
                MoreRow(Icons.Rounded.Restaurant, Brand.Amber, "Meals and daily log", null) { open("journal") }
                MoreRow(Icons.Rounded.Insights, Brand.Sky, "Trends", null) { open("insights") }
                if (HealthArea.CYCLE in tracked) MoreRow(Icons.Rounded.CalendarMonth, Brand.Rose, "Period and cycle", null) { open("health/cycle") }
                MoreRow(Icons.Rounded.Timer, Brand.Amber, "Fasting", if (HealthArea.FASTING in tracked) null else "Optional, off") { open("fast") }
            }
        }
        item {
            Rows {
                MoreRow(Icons.Rounded.Share, Brand.Lilac, "Share my progress", "Make a picture for WhatsApp, Instagram and others") { open("share") }
                MoreRow(Icons.Rounded.Sync, Brand.Sky, "Connected devices and apps", null) { open("connected_health") }
                MoreRow(Icons.Rounded.Tune, Brand.Teal, "What I track", null, openSetup)
                MoreRow(Icons.Rounded.Settings, Brand.Teal, "Settings and backup", null) { open("settings") }
            }
        }
    }
}

@Composable
private fun Rows(content: @Composable ColumnScope.() -> Unit) =
    SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 6.dp), content = content)

@Composable
private fun MoreRow(icon: ImageVector, tint: Color, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconBadge(icon, tint, size = 40.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
    }
}
