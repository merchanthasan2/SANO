package com.sano.fasting.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.ui.components.SnapGap
import com.sano.fasting.ui.components.VitaScene
import com.sano.fasting.ui.theme.Hue
import com.sano.fasting.ui.theme.LocalSimpleMode
import com.sano.fasting.ui.theme.Sano
import com.sano.fasting.ui.theme.Scene

/** The view from the window, by time of day. */
enum class Sky(val scene: String, val light: Color, val onLight: Color, val dark: Color) {
    MORNING("morning", Color(0xFFBFE3E8), Color(0xFF1B2A3A), Color(0xFF2F6470)),
    AFTERNOON("afternoon", Color(0xFF8FD0F0), Color(0xFF1B2A3A), Color(0xFF2A6288)),
    EVENING("evening", Color(0xFFF79C80), Color(0xFF2B1208), Color(0xFF8E4336)),
    NIGHT("night", Color(0xFF2C3E70), Color.White, Color(0xFF26345F));

    companion object {
        fun at(minute: Int) = when (minute / 60) { in 5..11 -> MORNING; in 12..16 -> AFTERNOON; in 17..20 -> EVENING; else -> NIGHT }
    }
}

/** A windowsill: the time of day above, today's tablets lined up below. */
@Composable
fun HomeHeader(date: String, greeting: String, nowMinute: Int, doses: List<Health.Dose>, openMedicines: () -> Unit) {
    val sky = Sky.at(nowMinute)
    val dark = Sano.extras.isDark
    val ink = if (dark) Color.White else sky.onLight
    val large = LocalDensity.current.fontScale >= 1.3f || LocalSimpleMode.current
    Column(verticalArrangement = Arrangement.spacedBy(SnapGap)) {
        Box(Modifier.fillMaxWidth().background(if (dark) sky.dark else sky.light)) {
            VitaScene(sky.scene, Modifier.align(Alignment.BottomEnd).padding(end = 8.dp).size(if (large) 130.dp else 186.dp, if (large) 80.dp else 112.dp))
            Column(
                Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = if (large) 88.dp else 16.dp)
                    .heightIn(min = if (large) 0.dp else 108.dp).then(if (large) Modifier else Modifier.widthIn(max = 210.dp)),
            ) {
                Text(date, style = MaterialTheme.typography.bodyMedium, color = ink)
                Text(greeting, style = MaterialTheme.typography.headlineMedium, color = ink, modifier = Modifier.semantics { heading() })
            }
        }
        val taken = doses.count { it.taken }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)).background(if (dark) Scene.DarkSill else Scene.Ink)
                .clickable(role = Role.Button, onClickLabel = "Open medicines", onClick = openMedicines)
                .then(if (doses.isEmpty()) Modifier else Modifier.semantics(mergeDescendants = true) { contentDescription = "$taken of ${doses.size} doses taken today" })
                .heightIn(min = 58.dp).padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (doses.size in 3..4 && !large) Arrangement.SpaceBetween else Arrangement.spacedBy(20.dp),
        ) {
            when {
                doses.isEmpty() -> Text("No doses today", style = MaterialTheme.typography.labelLarge, color = Color.White)
                doses.size <= 4 && !large -> doses.forEach { d ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tablet(d, nowMinute)
                        Text(Format.minuteOfDay(d.slot).removeSuffix(" AM").removeSuffix(" PM"), style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
                    }
                }
                else -> {
                    if (doses.size <= 5 || !large) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { doses.take(if (large) 4 else 7).forEach { Tablet(it, nowMinute) } }
                    Text("$taken of ${doses.size} taken", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun Tablet(d: Health.Dose, nowMinute: Int) {
    val status = Health.doseStatus(d, nowMinute)
    val marigold = Hue.MEDICINES.colors
    Canvas(Modifier.size(30.dp)) {
        val u = size.width / 30f
        fun at(x: Float, y: Float) = Offset(x * u, y * u)
        when (status) {
            Health.DoseStatus.TAKEN -> {
                drawCircle(Color.White)
                drawLine(Scene.Ink, at(9f, 15.5f), at(13.3f, 19.8f), 3 * u, StrokeCap.Round)
                drawLine(Scene.Ink, at(13.3f, 19.8f), at(21f, 11f), 3 * u, StrokeCap.Round)
            }
            Health.DoseStatus.DUE_NOW, Health.DoseStatus.OVERDUE -> {
                drawCircle(marigold.fill)
                drawLine(marigold.onFill, at(10f, 20f), at(20f, 10f), 3 * u, StrokeCap.Round)
            }
            else -> {
                drawCircle(Color(0xFFC6D2DC), 13.5f * u, style = Stroke(2.5f * u))
                if (d.skipped) drawLine(Color(0xFFC6D2DC), at(10f, 15f), at(20f, 15f), 2.5f * u, StrokeCap.Round)
            }
        }
    }
}
