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
import androidx.glance.layout.fillMaxWidth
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
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.durationMillis
import com.sano.fasting.data.targetMillis
import com.sano.fasting.domain.FastingPlans
import com.sano.fasting.domain.FastingStages
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

internal data class WidgetSummary(
    val fasting: Boolean,
    val progress: Float,
    val headline: String,
    val title: String,
    val subtitle: String,
    val button: String,
    val medsLabel: String,
    val waterLabel: String,
)

internal fun buildWidgetSummary(
    active: FastEntity?,
    last: FastEntity?,
    settings: UserSettings,
    meds: List<MedicationEntity>,
    medLogsToday: List<MedLogEntity>,
    waterMl: Int,
    nowMillis: Long,
    today: LocalDate,
    nowMinuteOfDay: Int,
): WidgetSummary {
    val doses = Health.dosesOn(today, meds, medLogsToday)
    val takenCount = doses.count { it.taken }
    val overdueCount = doses.count { Health.doseStatus(it, nowMinuteOfDay) == Health.DoseStatus.OVERDUE }
    val medsLabel = when {
        doses.isEmpty() -> "No meds due"
        overdueCount > 0 -> "$takenCount/${doses.size} · $overdueCount due"
        takenCount == doses.size -> "Medicines $takenCount/${doses.size} done"
        else -> "Medicines $takenCount/${doses.size}"
    }
    val waterLabel = "Water ${Format.water(waterMl, settings.unitSystem)}"

    if (active != null) {
        val elapsed = active.durationMillis(nowMillis)
        val target = active.targetMillis.coerceAtLeast(1)
        val plan = FastingPlans.resolve(active.planId, active.targetMinutes / 60)
        val reached = elapsed >= target
        return WidgetSummary(
            fasting = true,
            progress = (elapsed.toFloat() / target).coerceIn(0f, 1f),
            headline = Format.duration(elapsed),
            title = if (reached) "Goal reached" else "Fasting · ${plan.title}",
            subtitle = if (reached) FastingStages.current(elapsed).title else "${Format.duration(target - elapsed)} to go",
            button = "End fast",
            medsLabel = medsLabel,
            waterLabel = waterLabel,
        )
    }

    val lastEnd = last?.endTime
    val eatEnd = lastEnd?.plus(settings.plan.eatHours * 3_600_000L)
    return if (lastEnd != null && eatEnd != null && nowMillis < eatEnd) {
        val window = (eatEnd - lastEnd).coerceAtLeast(1)
        WidgetSummary(
            fasting = false,
            progress = ((nowMillis - lastEnd).toFloat() / window).coerceIn(0f, 1f),
            headline = Format.duration(eatEnd - nowMillis),
            title = "Eating window",
            subtitle = "Fast at ${Format.time(eatEnd)}",
            button = "Start fast",
            medsLabel = medsLabel,
            waterLabel = waterLabel,
        )
    } else {
        WidgetSummary(
            fasting = false,
            progress = 0f,
            headline = settings.plan.title,
            title = "Ready to fast",
            subtitle = "${settings.plan.name} plan",
            button = "Start fast",
            medsLabel = medsLabel,
            waterLabel = waterLabel,
        )
    }
}

class FastingWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        val ring = ringBitmap(state.progress, state.fasting)
        provideContent { Content(state, ring) }
    }

    private suspend fun loadState(context: Context): WidgetSummary {
        val c = (context.applicationContext as SanoApp).container
        val settings = c.settings.current()
        val active = runCatching { c.repository.getActiveFast() }.getOrNull()
        val last = if (active == null) runCatching { c.repository.getLastCompletedFast() }.getOrNull() else null
        val now = System.currentTimeMillis()
        val localNow = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), Format.zone())
        val today = localNow.toLocalDate()
        val nowMinuteOfDay = localNow.hour * 60 + localNow.minute
        val meds = runCatching { c.repository.getMeds() }.getOrDefault(emptyList())
        val medLogsToday = runCatching { c.repository.medLogsFor(today.toEpochDay()) }.getOrDefault(emptyList())
        val waterMl = runCatching { c.repository.waterTotalOn(today) }.getOrDefault(0)
        return buildWidgetSummary(
            active = active,
            last = last,
            settings = settings,
            meds = meds,
            medLogsToday = medLogsToday,
            waterMl = waterMl,
            nowMillis = now,
            today = today,
            nowMinuteOfDay = nowMinuteOfDay,
        )
    }

    @Composable
    private fun Content(state: WidgetSummary, ring: Bitmap) {
        val white = ColorProvider(Color.White)
        val emerald = Color(0xFF5AD0AE)
        val emeraldProvider = ColorProvider(emerald)
        val mintSoft = ColorProvider(Color(0xFFA2D7C6))
        val amber = ColorProvider(Color(0xFFE09F4B))
        val obsidian = Color(0xFF0E1715)
        val obsidianTile = Color(0xFF1B2B27)
        val titleColor = when {
            state.fasting -> emeraldProvider
            state.progress > 0f -> amber
            else -> mintSoft
        }

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(24.dp)
                .background(obsidian)
                .clickable(actionStartActivity<MainActivity>())
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = GlanceModifier.size(66.dp)) {
                        Image(ImageProvider(ring), contentDescription = null, modifier = GlanceModifier.size(66.dp))
                        Text(
                            "${(state.progress * 100).toInt()}%",
                            maxLines = 1,
                            style = TextStyle(color = white, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        )
                    }
                    Spacer(GlanceModifier.width(12.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "VITASYNC",
                                maxLines = 1,
                                style = TextStyle(color = mintSoft, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            )
                            Spacer(GlanceModifier.width(6.dp))
                            Text(
                                state.title,
                                maxLines = 1,
                                style = TextStyle(color = titleColor, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            )
                        }
                        Text(
                            state.headline,
                            maxLines = 1,
                            style = TextStyle(color = white, fontSize = 24.sp, fontWeight = FontWeight.Bold),
                        )
                        Text(
                            state.subtitle,
                            maxLines = 1,
                            style = TextStyle(color = ColorProvider(Color(0xCCFFFFFF)), fontSize = 12.sp),
                        )
                    }
                }
                Spacer(GlanceModifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = GlanceModifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = GlanceModifier.defaultWeight(),
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(10.dp)
                                .background(obsidianTile)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            Text(
                                state.medsLabel,
                                maxLines = 1,
                                style = TextStyle(color = mintSoft, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                            )
                        }
                        Spacer(GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(10.dp)
                                .background(obsidianTile)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            Text(
                                state.waterLabel,
                                maxLines = 1,
                                style = TextStyle(color = mintSoft, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                            )
                        }
                    }
                    Spacer(GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(16.dp)
                            .background(if (state.fasting) obsidianTile else emerald)
                            .clickable(actionRunCallback<ToggleFastCallback>())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            state.button,
                            maxLines = 1,
                            style = TextStyle(
                                color = if (state.fasting) white else ColorProvider(Color(0xFF052A20)),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun ringBitmap(progress: Float, fasting: Boolean): Bitmap {
        val size = 240
        val stroke = 16f
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rect = RectF(stroke / 2 + 2, stroke / 2 + 2, size - stroke / 2 - 2, size - stroke / 2 - 2)
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; color = 0x26FFFFFF }
        canvas.drawArc(rect, 0f, 360f, false, track)
        if (progress > 0f) {
            val colors = if (fasting) intArrayOf(0xFF0F6B57.toInt(), 0xFF5AD0AE.toInt(), 0xFFA2D7C6.toInt(), 0xFF0F6B57.toInt())
            else intArrayOf(0xFFC87D1E.toInt(), 0xFFC94E3E.toInt(), 0xFFE09F4B.toInt(), 0xFFC87D1E.toInt())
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
