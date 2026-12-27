package com.sano.fasting.ui.components

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sano.fasting.R
import com.sano.fasting.ui.theme.Hue
import com.sano.fasting.ui.theme.HueColors
import com.sano.fasting.ui.theme.Sano
import com.sano.fasting.ui.theme.Scene
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

/** One shape of a drawing. [on] marks detail that lies on top of the coloured block. [backdrop] is left out when a scene stands on a header. */
@Serializable
private data class LayerData(val d: String, val role: String, val strokeWidth: Float = 0f, val on: Boolean = false, val backdrop: Boolean = false)

@Serializable
private data class DrawingData(val layers: List<LayerData>)

private class Layer(val path: Path, val data: LayerData)

/** The app's own icons and scenes, drawn on a 48 and a 120 unit grid. */
private object VitaArt {
    private var icons: Map<String, DrawingData> = emptyMap()
    private var scenes: Map<String, DrawingData> = emptyMap()
    private val parsed = HashMap<String, List<Layer>>()

    @Synchronized
    fun get(context: Context, name: String, scene: Boolean): List<Layer> {
        if (icons.isEmpty()) {
            val root = Json.parseToJsonElement(context.resources.openRawResource(R.raw.vita_icons).bufferedReader().use { it.readText() }).jsonObject
            scenes = Json.decodeFromJsonElement(root.getValue("illustrations"))
            icons = (root - "illustrations").mapValues { Json.decodeFromJsonElement(it.value) }
        }
        return parsed.getOrPut(if (scene) "scene:$name" else name) {
            (if (scene) scenes else icons).getValue(name).layers.map { Layer(PathParser().parsePathString(it.d).toPath(), it) }
        }
    }
}

private fun DrawScope.layer(l: Layer, color: Color) =
    if (l.data.strokeWidth > 0f) drawPath(l.path, color, style = Stroke(l.data.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)) else drawPath(l.path, color)

/** Two-tone icon standing directly on [behind], the colour of the surface under it. Purely decorative: the text beside it says what it is. */
@Composable
fun VitaIcon(name: String, hue: Hue, modifier: Modifier = Modifier, size: Dp = 40.dp, onFill: Boolean = false, behind: Color = MaterialTheme.colorScheme.surface) {
    val c = hue.colors
    Drawing(name, modifier, size, if (onFill) c.fill else behind, if (onFill) onBlock(hue, c) else c, null)
}

/** On its own colour block an icon trades the block's colour for white, so it keeps two tones. */
private fun onBlock(hue: Hue, c: HueColors) = if (hue == Hue.EMERGENCY) HueColors(Color.White, c.fill, Color.White) else HueColors(Color.White, c.onFill, c.onFill)

/** The same icon in a single colour. */
@Composable
fun VitaGlyph(name: String, color: Color, modifier: Modifier = Modifier, size: Dp = 30.dp, behind: Color = MaterialTheme.colorScheme.surface) =
    Drawing(name, modifier, size, behind, null, color)

@Composable
private fun Drawing(name: String, modifier: Modifier, size: Dp, behind: Color, two: HueColors?, one: Color?) {
    val context = LocalContext.current
    val layers = remember(name) { VitaArt.get(context, name, scene = false) }
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 48f
        withTransform({ scale(k, k, Offset.Zero) }) {
            layers.forEach { l ->
                layer(l, when {
                    l.data.role == "cut" -> behind
                    two == null -> if (l.data.on) behind else one!!
                    l.data.role == "fill" -> two.fill
                    else -> if (l.data.on) two.onFill else two.ink
                })
            }
        }
    }
}

/** A whole scene in its round window. */
@Composable
fun VitaPicture(name: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val layers = remember(name) { VitaArt.get(context, name, scene = true) }
    Canvas(modifier) {
        val k = size.minDimension / 120f
        withTransform({ scale(k, k, Offset.Zero) }) { layers.forEach { layer(it, sceneColor(it.data.role, Scene.Ink)) } }
    }
}

/** A scene without its window, standing on the bottom edge of whatever holds it. Its width decides the scale. */
@Composable
fun VitaScene(name: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val layers = remember(name) { VitaArt.get(context, name, scene = true).filterNot { it.data.backdrop } }
    val ink = if (Sano.extras.isDark) Scene.DarkSill else Scene.Ink
    Canvas(modifier) {
        val k = size.width / 120f
        // The ground line of every scene is at 83 units.
        withTransform({ translate(0f, size.height - 83f * k); scale(k, k, Offset.Zero) }) { layers.forEach { layer(it, sceneColor(it.data.role, ink)) } }
    }
}

private fun sceneColor(role: String, ink: Color): Color = when {
    role == "scene.ink" -> ink
    role.startsWith("scene.") -> Scene.colors.getValue(role.removePrefix("scene."))
    else -> when (role.substringBefore('.')) {
        "medicines" -> Hue.MEDICINES; "heart" -> Hue.HEART; "senior" -> Hue.SENIOR; "activity" -> Hue.STEPS; "food" -> Hue.FOOD; else -> Hue.WATER
    }.light.fill
}

/** Draws an icon on its colour block for a picture made outside the screen. */
fun drawIconOnBlock(context: Context, canvas: android.graphics.Canvas, name: String, hue: Hue, x: Float, y: Float, size: Float) {
    val c = onBlock(hue, hue.light)
    drawLayers(canvas, VitaArt.get(context, name, scene = false), x, y, size / 48f) { d ->
        if (d.role == "cut") hue.light.fill else if (d.role == "fill") c.fill else if (d.on) c.onFill else c.ink
    }
}

/** Draws a scene standing on the line [ground]. */
fun drawSceneOn(context: Context, canvas: android.graphics.Canvas, name: String, x: Float, ground: Float, width: Float) {
    val k = width / 120f
    drawLayers(canvas, VitaArt.get(context, name, scene = true).filterNot { it.data.backdrop }, x, ground - 83f * k, k) { sceneColor(it.role, Scene.Ink) }
}

private fun drawLayers(canvas: android.graphics.Canvas, layers: List<Layer>, x: Float, y: Float, k: Float, color: (LayerData) -> Color) {
    canvas.save(); canvas.translate(x, y); canvas.scale(k, k)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND }
    layers.forEach { l ->
        paint.color = color(l.data).toArgb()
        paint.style = if (l.data.strokeWidth > 0f) android.graphics.Paint.Style.STROKE else android.graphics.Paint.Style.FILL
        paint.strokeWidth = l.data.strokeWidth
        canvas.drawPath(l.path.asAndroidPath(), paint)
    }
    canvas.restore()
}

/** The app's mark in its own two colours, for a dark picture. */
fun drawBrand(context: Context, canvas: android.graphics.Canvas, x: Float, y: Float, size: Float) =
    drawLayers(canvas, VitaArt.get(context, "brand", scene = false), x, y, size / 48f) { if (it.role == "fill") Hue.MEDICINES.light.fill else Color.White }

/** The subject colour that belongs to a drawing. */
internal fun drawingHue(name: String): Hue = when (name) {
    "medicines", "pill", "reminder", "refill", "capsule_bottle" -> Hue.MEDICINES
    "heart_pressure", "pulse", "health" -> Hue.HEART
    "blood_sugar" -> Hue.SUGAR
    "oxygen", "water" -> Hue.WATER
    "food", "temperature", "vitamins" -> Hue.FOOD
    "weight", "height", "measure" -> Hue.BODY
    "steps", "workout", "trends" -> Hue.STEPS
    "fasting", "sleep" -> Hue.FASTING
    "cycle", "pad", "womens_health" -> Hue.WOMEN
    "person", "family", "simple_mode", "sync" -> Hue.SENIOR
    "emergency" -> Hue.EMERGENCY
    else -> Hue.LABS
}

/** The drawn icon for a stock symbol that names a health subject, so older screens show the same set. */
internal fun drawnIcon(stock: String): String? = when (stock.substringAfterLast('.')) {
    "Medication", "MedicalServices" -> "medicines"
    "MonitorHeart" -> "heart_pressure"
    "Favorite" -> "pulse"
    "Bloodtype" -> "blood_sugar"
    "Air" -> "oxygen"
    "Thermostat" -> "temperature"
    "MonitorWeight" -> "weight"
    "Straighten" -> "measure"
    "WaterDrop", "Opacity" -> "water"
    "Restaurant", "BreakfastDining", "LunchDining", "DinnerDining", "Cookie" -> "food"
    "Timer", "Schedule" -> "fasting"
    "NightsStay" -> "sleep"
    "FitnessCenter" -> "workout"
    "Science", "Biotech" -> "lab"
    "Description", "Image" -> "report"
    "EventAvailable", "HealthAndSafety", "Vaccines" -> "checkup"
    "CalendarMonth" -> "cycle"
    "WbSunny" -> "vitamins"
    "ContactPhone" -> "emergency"
    "Share" -> "share"
    "Person" -> "person"
    "Height" -> "height"
    "TextFields" -> "simple_mode"
    "Autorenew" -> "refill"
    "LocalDrink" -> "water"
    "Alarm" -> "reminder"
    "BluetoothSearching" -> "pulse"
    "Sync" -> "sync"
    "Settings", "Tune" -> "settings"
    "Notifications", "NotificationsActive" -> "reminder"
    "TextIncrease" -> "simple_mode"
    "Insights" -> "trends"
    else -> null
}
