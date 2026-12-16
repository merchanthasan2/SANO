package com.sano.fasting.ui.health

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sano.fasting.data.ReportFileEntity
import com.sano.fasting.ui.SanoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** What the full-screen zoom viewer shows. */
data class ZoomTarget(val bitmap: Bitmap, val title: String)

/** Wraps an open PdfRenderer; it renders one page at a time, so access is serialised. */
private class PdfHolder(file: File) {
    private val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(fd)
    private val lock = Mutex()
    val pageCount get() = renderer.pageCount
    @Volatile private var closed = false

    suspend fun render(index: Int, targetWidth: Int): Bitmap? = lock.withLock {
        if (closed) return@withLock null
        withContext(Dispatchers.IO) {
            renderer.openPage(index).use { page ->
                val w = targetWidth.coerceIn(400, 1800)
                val h = (w.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(AColor.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        }
    }

    fun close() {
        closed = true
        runCatching { renderer.close() }; runCatching { fd.close() }
    }
}

private sealed interface Opened {
    data object Loading : Opened
    data class Failed(val reason: String) : Opened
    data class Pdf(val holder: PdfHolder) : Opened
    data class Picture(val bitmap: Bitmap) : Opened
}

/** Adds the rows that show one attachment: a header, then each PDF page or the photo. */
fun LazyListScope.attachmentItems(vm: SanoViewModel, f: ReportFileEntity, onZoom: (ZoomTarget) -> Unit, onShare: () -> Unit) {
    item(key = "fh_${f.id}") { AttachmentBody(vm, f, onZoom, onShare) }
}

@Composable
private fun AttachmentBody(vm: SanoViewModel, f: ReportFileEntity, onZoom: (ZoomTarget) -> Unit, onShare: () -> Unit) {
    val isPdf = f.mime == "application/pdf" || f.name.endsWith(".pdf", ignoreCase = true)
    val opened by produceState<Opened>(Opened.Loading, f.fileId) {
        value = runCatching {
            val file = vm.reportStore.decryptForViewing(f.fileId, f.name)
            if (isPdf) withContext(Dispatchers.IO) { Opened.Pdf(PdfHolder(file)) }
            else withContext(Dispatchers.IO) { decodeSampled(file, 1500)?.let { Opened.Picture(it) } ?: Opened.Failed("This file type can't be previewed") }
        }.getOrElse { Opened.Failed(it.message ?: "Could not open the file") }
    }
    DisposableEffect(opened) {
        onDispose { (opened as? Opened.Pdf)?.holder?.close() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.Image, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(f.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val pages = (opened as? Opened.Pdf)?.holder?.pageCount
                Text(listOfNotNull(formatBytes(f.size), pages?.let { "$it ${if (it == 1) "page" else "pages"}" }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, "Share ${f.name}") }
        }
        when (val o = opened) {
            Opened.Loading -> Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is Opened.Failed -> Text(o.reason, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            is Opened.Picture -> Page(o.bitmap) { onZoom(ZoomTarget(o.bitmap, f.name)) }
            is Opened.Pdf -> {
                var reading by remember { mutableStateOf(false) }
                PdfPage(o.holder, 0, width = 1000) { reading = true }
                if (o.holder.pageCount > 1) androidx.compose.material3.TextButton(onClick = { reading = true }) {
                    Text("Read all ${o.holder.pageCount} pages")
                }
                if (reading) PdfReaderDialog(o.holder, f.name, onZoom) { reading = false }
            }
        }
    }
}

/** Full-screen reader; pages render as they scroll into view and are released when they leave. */
@Composable
private fun PdfReaderDialog(holder: PdfHolder, title: String, onZoom: (ZoomTarget) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 12.dp))
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close") }
            }
            androidx.compose.foundation.lazy.LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(holder.pageCount) { i ->
                    Text("Page ${i + 1} of ${holder.pageCount}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    PdfPage(holder, i, width = 1400) { bmp -> onZoom(ZoomTarget(bmp, "$title · page ${i + 1}")) }
                }
            }
        }
    }
}

@Composable
private fun PdfPage(holder: PdfHolder, index: Int, width: Int, onZoom: (Bitmap) -> Unit) {
    val bmp by produceState<Bitmap?>(null, holder, index) { value = runCatching { holder.render(index, width) }.getOrNull() }
    val b = bmp
    if (b == null) Box(Modifier.fillMaxWidth().aspectRatio(0.707f).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.06f)), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(28.dp))
    } else Page(b) { onZoom(b) }
}

@Composable
private fun Page(bitmap: Bitmap, onClick: () -> Unit) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    Image(
        image, contentDescription = "Document page — tap to zoom",
        contentScale = ContentScale.FillWidth,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick),
    )
}

private fun decodeSampled(file: File, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
    val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    // Respect camera orientation so scanned pages appear upright.
    val rotation = runCatching {
        when (androidx.exifinterface.media.ExifInterface(file.path).getAttributeInt(
            androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL)) {
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }.getOrDefault(0f)
    if (rotation == 0f) return bmp
    val m = android.graphics.Matrix().apply { postRotate(rotation) }
    return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
}

/** Full-screen viewer with pinch-to-zoom, pan and double-tap. */
@Composable
fun ZoomDialog(target: ZoomTarget, onDismiss: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val image = remember(target.bitmap) { target.bitmap.asImageBitmap() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Image(
                image, contentDescription = target.title, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 6f)
                            offset = if (scale == 1f) Offset.Zero else offset + pan
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f })
                    }
                    .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
            )
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(target.title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 12.dp))
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = Color.White) }
            }
        }
    }
}
