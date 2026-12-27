package com.sano.fasting.ui.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.sano.fasting.R
import com.sano.fasting.ui.components.drawBrand
import com.sano.fasting.ui.components.drawIconOnBlock
import com.sano.fasting.ui.components.drawSceneOn
import com.sano.fasting.ui.theme.Hue
import java.io.File

/** One line of a share card, such as "Steps today" and "8,204". */
data class ShareItem(val key: String, val label: String, val value: String, val detail: String = "", val sensitive: Boolean = false)

object ShareCard {
    const val WIDTH = 1080
    const val HEIGHT = 1350
    const val MAX_ITEMS = 4

    /** Draws the picture. It holds only what is passed in: no name unless given, and no hidden metadata. */
    fun draw(context: Context, title: String, date: String, items: List<ShareItem>): Bitmap {
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        fun font(id: Int) = runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val bold = font(R.font.outfit_700)
        val medium = font(R.font.outfit_500)
        fun paint(size: Float, face: Typeface, argb: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = face; color = argb }
        fun text(value: String, x: Float, y: Float, p: TextPaint, width: Float = WIDTH - 2 * x) =
            canvas.drawText(TextUtils.ellipsize(value, p, width, TextUtils.TruncateAt.END).toString(), x, y, p)

        canvas.drawColor(Color.rgb(31, 53, 80))
        drawSceneOn(context, canvas, "morning", WIDTH - 80f - 400f, 300f, 380f)
        text(title, 80f, 170f, paint(76f, bold, Color.WHITE))
        text(date, 80f, 235f, paint(40f, medium, Color.rgb(198, 210, 220)))

        val shown = items.take(MAX_ITEMS)
        val gap = 28f
        val h = ((1190f - 300f) - gap * (shown.size - 1)) / shown.size.coerceAtLeast(1)
        val height = h.coerceAtMost(300f)
        shown.forEachIndexed { i, item ->
            val top = 300f + i * (height + gap)
            val hue = hueOf(item.key).light
            val ink = hue.onFill.toArgb()
            canvas.drawRoundRect(RectF(80f, top, WIDTH - 80f, top + height), 56f, 56f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hue.fill.toArgb() })
            // Measured for a block 201 high, and centred in taller ones.
            val o = top + (height - 201f) / 2
            val left = 136f
            val room = WIDTH - 80f - 48f - 112f - 24f - left
            val detail = item.detail.isNotEmpty()
            text(item.label, left, o + if (detail) 54f else 74f, paint(34f, medium, ink), room)
            text(item.value, left, o + if (detail) 122f else 146f, paint(70f, bold, ink), room)
            if (detail) text(item.detail, left, o + 167f, paint(32f, medium, ink), room)
            drawIconOnBlock(context, canvas, iconOf(item.key), hueOf(item.key), WIDTH - 80f - 48f - 112f, top + (height - 112f) / 2, 112f)
        }
        drawBrand(context, canvas, 80f, 1235f, 64f)
        text(context.getString(R.string.app_name), 156f, 1281f, paint(40f, bold, Color.rgb(255, 190, 61)))
        return bmp
    }

    private fun iconOf(key: String) = when (key) {
        "steps", "steps_week" -> "steps"
        "water" -> "water"
        "fast" -> "fasting"
        "meds" -> "medicines"
        "weight", "weight_change" -> "weight"
        "glucose" -> "blood_sugar"
        "heart_rate" -> "pulse"
        else -> "heart_pressure"
    }

    private fun hueOf(key: String) = when (key) {
        "steps", "steps_week" -> Hue.STEPS
        "water" -> Hue.WATER
        "fast" -> Hue.FASTING
        "meds" -> Hue.MEDICINES
        "weight", "weight_change" -> Hue.BODY
        "glucose" -> Hue.SUGAR
        else -> Hue.HEART
    }

    /** Opens Android's share menu, where the person picks WhatsApp, Instagram or any other app and who sees it. */
    fun share(context: Context, picture: Bitmap) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "my-health-${System.currentTimeMillis()}.png")
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share picture"))
    }
}
