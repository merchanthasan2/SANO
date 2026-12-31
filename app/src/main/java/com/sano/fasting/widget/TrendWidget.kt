package com.sano.fasting.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.sano.fasting.MainActivity
import com.sano.fasting.SanoApp
import com.sano.fasting.domain.Analytics
import com.sano.fasting.domain.HealthData
import com.sano.fasting.domain.Metric
import com.sano.fasting.domain.TrendRange
import com.sano.fasting.domain.Units
import java.time.LocalDate

/** What the trend widget shows: a measure, its latest value, how it moved in a week and the last 30 days as a line. */
internal data class TrendSummary(val title: String, val value: String, val change: String, val series: List<Double>)

internal fun buildTrendSummary(m: Metric, d: HealthData, u: Units, today: LocalDate = LocalDate.now()): TrendSummary {
    val daily = Analytics.trend(Analytics.points(m, d), TrendRange.MONTH, today)
    val last = daily.lastOrNull() ?: return TrendSummary(m.title, "No data yet", "Open VitaSync to add a reading", emptyList())
    val weekAgo = daily.lastOrNull { java.time.temporal.ChronoUnit.DAYS.between(com.sano.fasting.domain.Format.localDate(it.time), today) >= 7 }
    val change = weekAgo?.let {
        val diff = last.value - it.value
        if (kotlin.math.abs(diff) < 1e-6) "Same as a week ago" else "${if (diff > 0) "Up" else "Down"} ${Analytics.delta(m, diff, u)} on a week ago"
    } ?: "Last 30 days"
    return TrendSummary(m.title, Analytics.value(m, last.value, last.value2, u), change, daily.map { it.value })
}

class TrendWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = (context.applicationContext as SanoApp).container
        val s = c.settings.current()
        val r = c.repository
        val data = runCatching {
            HealthData(vitals = r.getVitals(), weights = r.getWeights(), sleep = r.getSleep(), steps = r.getDailySteps())
        }.getOrDefault(HealthData())
        val summary = buildTrendSummary(Metric.of(s.widgetMetric) ?: Metric.WEIGHT, data, Units.of(s))
        val line = sparkline(summary.series)
        provideContent { Content(summary, line) }
    }

    @Composable
    private fun Content(t: TrendSummary, line: Bitmap?) {
        val pale = ColorProvider(Color(0xFFC6D2DC))
        Column(
            GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(Color(0xFF1F3550)).clickable(actionStartActivity<MainActivity>()).padding(14.dp),
        ) {
            Text(t.title, maxLines = 1, style = TextStyle(color = pale, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            Text(t.value, maxLines = 1, style = TextStyle(color = ColorProvider(Color.White), fontSize = 24.sp, fontWeight = FontWeight.Bold))
            Text(t.change, maxLines = 1, style = TextStyle(color = ColorProvider(Color(0xFFFFBE3D)), fontSize = 12.sp))
            if (line != null) {
                Spacer(GlanceModifier.height(6.dp))
                Image(ImageProvider(line), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().defaultWeight())
            }
        }
    }

    private fun sparkline(values: List<Double>): Bitmap? {
        if (values.size < 2) return null
        val w = 480; val h = 140; val pad = 10f
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val lo = values.min(); val span = (values.max() - lo).takeIf { it > 0 } ?: 1.0
        fun x(i: Int) = pad + i * (w - 2 * pad) / (values.size - 1)
        fun y(v: Double) = (pad + (1 - (v - lo) / span) * (h - 2 * pad)).toFloat()
        val path = Path().apply { moveTo(x(0), y(values[0])); values.indices.drop(1).forEach { lineTo(x(it), y(values[it])) } }
        val fill = Path(path).apply { lineTo(x(values.lastIndex), h.toFloat()); lineTo(x(0), h.toFloat()); close() }
        canvas.drawPath(fill, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFBE3D })
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 6f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = 0xFFFFBE3D.toInt() })
        canvas.drawCircle(x(values.lastIndex), y(values.last()), 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
        return bmp
    }

    companion object {
        suspend fun refresh(context: Context) = TrendWidget().updateAll(context)
    }
}

class TrendWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TrendWidget()
}
