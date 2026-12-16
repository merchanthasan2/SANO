package com.sano.fasting.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.sano.fasting.MainActivity
import com.sano.fasting.SanoApp
import com.sano.fasting.data.durationMillis
import com.sano.fasting.data.targetMillis
import com.sano.fasting.domain.FastingPlans
import com.sano.fasting.domain.FastingStages
import com.sano.fasting.domain.Format

private data class WidgetState(
    val fasting: Boolean,
    val progress: Float,
    val headline: String,
    val title: String,
    val subtitle: String,
    val button: String,
)

class FastingWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        val ring = ringBitmap(state.progress, state.fasting)
        provideContent { Content(state, ring) }
    }

    private suspend fun loadState(context: Context): WidgetState {
        val c = (context.applicationContext as SanoApp).container
        val s = c.settings.current()
        val active = runCatching { c.repository.getActiveFast() }.getOrNull()
        val now = System.currentTimeMillis()
        if (active != null) {
            val elapsed = active.durationMillis(now)
            val target = active.targetMillis.coerceAtLeast(1)
            val plan = FastingPlans.resolve(active.planId, active.targetMinutes / 60)
            val reached = elapsed >= target
            return WidgetState(
                fasting = true,
                progress = (elapsed.toFloat() / target).coerceIn(0f, 1f),
                headline = Format.duration(elapsed),
                title = if (reached) "Goal reached 🎉" else "Fasting · ${plan.title}",
                subtitle = if (reached) FastingStages.current(elapsed).title else "${Format.duration(target - elapsed)} to go",
                button = "End fast",
            )
        }
        val last = runCatching { c.repository.getLastCompletedFast() }.getOrNull()
        val eatEnd = last?.endTime?.plus(s.plan.eatHours * 3_600_000L)
        return if (last?.endTime != null && eatEnd != null && now < eatEnd) {
            val window = (eatEnd - last.endTime).coerceAtLeast(1)
            WidgetState(false, ((now - last.endTime).toFloat() / window).coerceIn(0f, 1f), Format.duration(eatEnd - now),
                "Eating window", "Fast at ${Format.time(eatEnd)}", "Start fast")
        } else {
            WidgetState(false, 0f, s.plan.title, "Ready to fast", s.plan.name + " plan", "Start fast")
        }
    }

    @Composable
    private fun Content(state: WidgetState, ring: Bitmap) {
        val white = ColorProvider(Color.White)
        val mint = ColorProvider(Color(0xFF7CE8BE))
        val amber = ColorProvider(Color(0xFFFFC27A))
        Box(
            modifier = GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(Color(0xFF1E4038))
                .clickable(actionStartActivity<MainActivity>()).padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxSize()) {
                Box(contentAlignment = Alignment.Center, modifier = GlanceModifier.size(86.dp)) {
                    Image(ImageProvider(ring), contentDescription = null, modifier = GlanceModifier.size(86.dp))
                    Text("${(state.progress * 100).toInt()}%", style = TextStyle(color = white, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                }
                Spacer(GlanceModifier.width(14.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(state.title, maxLines = 1, style = TextStyle(color = if (state.fasting) mint else amber, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                    Text(state.headline, maxLines = 1, style = TextStyle(color = white, fontSize = 26.sp, fontWeight = FontWeight.Bold))
                    Text(state.subtitle, maxLines = 1, style = TextStyle(color = ColorProvider(Color(0xCCFFFFFF)), fontSize = 12.sp))
                    Spacer(GlanceModifier.height(8.dp))
                    Box(
                        modifier = GlanceModifier.cornerRadius(18.dp)
                            .background(if (state.fasting) Color(0x33FFFFFF) else Color(0xFF7CE8BE))
                            .clickable(actionRunCallback<ToggleFastCallback>())
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(state.button, style = TextStyle(color = if (state.fasting) white else ColorProvider(Color(0xFF0F241F)), fontSize = 13.sp, fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }

    private fun ringBitmap(progress: Float, fasting: Boolean): Bitmap {
        val size = 240
        val stroke = 26f
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rect = RectF(stroke / 2 + 2, stroke / 2 + 2, size - stroke / 2 - 2, size - stroke / 2 - 2)
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; color = 0x33FFFFFF }
        canvas.drawArc(rect, 0f, 360f, false, track)
        if (progress > 0f) {
            val colors = if (fasting) intArrayOf(0xFF2BC59B.toInt(), 0xFF7CE8BE.toInt(), 0xFFD7F8A6.toInt(), 0xFF2BC59B.toInt())
            else intArrayOf(0xFFFFB45C.toInt(), 0xFFFF8A70.toInt(), 0xFFFFD27A.toInt(), 0xFFFFB45C.toInt())
            val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND
                shader = SweepGradient(size / 2f, size / 2f, colors, null)
            }
            canvas.save()
            canvas.rotate(-90f, size / 2f, size / 2f)
            canvas.drawArc(rect, 0f, 360f * progress.coerceIn(0.01f, 1f), false, arc)
            canvas.restore()
        }
        return bmp
    }

    companion object {
        suspend fun refresh(context: Context) = FastingWidget().updateAll(context)
    }
}

class ToggleFastCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        (context.applicationContext as SanoApp).container.controller.toggleFast()
    }
}

class FastingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FastingWidget()
}
