package com.sano.fasting.ui.health

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.CircularProgressIndicator
import com.sano.fasting.ui.components.ChoiceChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.ReportEntity
import com.sano.fasting.data.ReportFileEntity
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.Doubt
import com.sano.fasting.domain.LabReport
import com.sano.fasting.domain.LabCatalog
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.ReadResult
import com.sano.fasting.domain.ReportCategories
import com.sano.fasting.health.PdfText
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.DateTimePickerDialog
import com.sano.fasting.ui.components.DecimalField
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.parseDecimal
import com.sano.fasting.ui.journal.SheetScaffold
import com.sano.fasting.ui.journal.TimeButton
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private data class Draft(val fileId: String, val name: String, val mime: String, val size: Long, val isNew: Boolean)

fun formatBytes(b: Long): String = when {
    b >= 1024 * 1024 -> String.format(Locale.getDefault(), "%.1f MB", b / 1048576.0)
    b >= 1024 -> "${b / 1024} KB"
    else -> "$b B"
}

/**
 * Add or edit a medical report: details, attached PDFs/photos, and (optionally) the results it contains.
 * With [checkup] the results panel opens straight away for a full-body check-up.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportSheet(
    vm: SanoViewModel,
    initial: ReportEntity?,
    initialFiles: List<ReportFileEntity>,
    initialResults: List<LabResultEntity>,
    checkup: Boolean,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial?.title ?: if (checkup) ReportCategories.CHECKUP else "") }
    var category by remember { mutableStateOf(initial?.category ?: if (checkup) ReportCategories.CHECKUP else "Blood test") }
    var provider by remember { mutableStateOf(initial?.provider ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var time by remember { mutableLongStateOf(initial?.time ?: System.currentTimeMillis()) }
    var pickTime by remember { mutableStateOf(false) }
    val files = remember { mutableStateListOf<Draft>().apply { addAll(initialFiles.map { Draft(it.fileId, it.name, it.mime, it.size, false) }) } }
    val removed = remember { mutableStateListOf<String>() }
    var importing by remember { mutableStateOf(0) }
    var parsedCount by remember { mutableLongStateOf(0L) }
    var parseMessage by remember { mutableStateOf<String?>(null) }
    var uncertainResults by remember { mutableStateOf(emptyList<ReadResult>()) }
    var saved by remember { mutableStateOf(false) }

    val catalogResults = initialResults.filter { LabCatalog.of(it.marker) != null }
    val keptCustom = initialResults.filter { LabCatalog.of(it.marker) == null }
    val values = remember {
        mutableStateMapOf<String, String>().apply {
            catalogResults.forEach { r -> put(r.marker, plainNumber(r.value)) }
        }
    }
    var showResults by remember { mutableStateOf(checkup || initialResults.isNotEmpty()) }
    val expanded = remember {
        mutableStateMapOf<LabGroup, Boolean>().apply {
            val withValues = catalogResults.mapNotNull { LabCatalog.of(it.marker)?.group }.toSet()
            LabCatalog.checkupGroups.forEach { g -> put(g, g in withValues || (withValues.isEmpty() && g in setOf(LabGroup.DIABETES, LabGroup.THYROID, LabGroup.LIPIDS))) }
        }
    }

    // New files are removed again if the sheet is closed without saving.
    DisposableEffect(Unit) {
        onDispose { if (!saved) vm.discardAttachments(files.filter { it.isNew }.map { it.fileId }) }
    }

    fun addUris(uris: List<Uri>) {
        uris.forEach { uri ->
            importing++
            scope.launch {
                vm.importAttachment(uri)
                    .onSuccess { imported ->
                        files.add(Draft(imported.fileId, imported.name, imported.mime, imported.size, true))
                        if (imported.mime == "application/pdf") runCatching {
                            val outcome = withContext(Dispatchers.IO) {
                                PdfText(context).read(vm.reportStore.read(imported.fileId))
                            }
                            when (outcome) {
                                is PdfText.Outcome.Text -> {
                                    val parsed = LabReport.read(outcome.pages)
                                    val knownResults = parsed.results.filter { it.marker != null }
                                    if (knownResults.isNotEmpty()) showResults = true
                                    knownResults.forEach { result ->
                                        val key = result.marker!!
                                        if (values[key].isNullOrBlank()) {
                                            if (result.doubt == null) {
                                                values[key] = plainNumber(result.value)
                                                parsedCount++
                                            }
                                        }
                                        LabCatalog.of(key)?.group?.let { expanded[it] = true }
                                    }
                                    uncertainResults = (uncertainResults + parsed.results.filter { it.marker != null && it.doubt != null }).distinctBy { it.marker }
                                    parseMessage = if (knownResults.isEmpty()) "No supported lab results were found. You can enter values below." else null
                                }
                                PdfText.Outcome.Scanned -> parseMessage = "This PDF looks like a scan. Add values manually; photo text recognition is not available yet."
                                PdfText.Outcome.NeedsPassword -> parseMessage = "This PDF needs a password before its results can be read."
                                PdfText.Outcome.Unreadable -> parseMessage = "Could not read text from this PDF. You can still enter results manually."
                            }
                        }.onFailure { vm.toast(it.message ?: "Could not read PDF results") }
                    }
                    .onFailure { vm.toast(it.message ?: "Could not add the file") }
                importing--
            }
        }
    }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { addUris(it) }
    var captureUri by remember { mutableStateOf<Uri?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = captureUri
        if (ok && uri != null) addUris(listOf(uri))
    }

    SheetScaffold(if (initial == null) (if (checkup) "Log a check-up" else "Add report") else "Edit report", onDismiss) {
        OutlinedTextField(
            value = title, onValueChange = { title = it.take(80) }, label = { Text("Title") },
            placeholder = { Text("e.g. Annual check-up, Thyroid panel") },
            singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReportCategories.all.forEach { c ->
                ChoiceChip(
                    selected = category == c, onClick = { category = c; if (title.isBlank() || title in ReportCategories.all) title = c }, label = { Text(c) },
                )
            }
        }
        TimeButton("Test date", time, { pickTime = true }, Modifier.fillMaxWidth())
        OutlinedTextField(
            value = provider, onValueChange = { provider = it.take(80) }, label = { Text("Lab, hospital or doctor (optional)") },
            singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        )

        Text("Documents", style = MaterialTheme.typography.titleMedium)
        Text("PDFs and photos are encrypted and stored only on this phone.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        files.forEach { f ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (f.mime == "application/pdf") Icons.Rounded.PictureAsPdf else Icons.Rounded.Image, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(f.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatBytes(f.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = {
                    files.remove(f)
                    if (f.isNew) vm.discardAttachments(listOf(f.fileId)) else removed.add(f.fileId)
                }) { Icon(Icons.Rounded.Close, "Remove ${f.name}") }
            }
        }
        if (importing > 0) Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)); Text("Encrypting…")
        }
        if (parsedCount > 0) {
            Text("Found $parsedCount clear ${if (parsedCount == 1L) "result" else "results"}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text("Review the values below before saving. They stay editable.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        parseMessage?.let { message ->
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        uncertainResults.forEach { result ->
            val reason = when (result.doubt) {
                Doubt.DIFFERENT_VALUES -> "The PDF shows more than one value. Enter the one you want to track."
                Doubt.NO_UNIT -> "No unit was found. Check the value against the PDF."
                Doubt.UNKNOWN_UNIT -> "The unit could not be converted. Check the value and unit."
                Doubt.NOT_EXACT -> "The PDF uses an approximate value. Check it before entering."
                Doubt.UNUSUAL -> "This value looks unusual. Check it against the PDF."
                null -> "Check this value against the PDF."
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.secondaryContainer).padding(12.dp)) {
                Text("Please check: ${result.name}", style = MaterialTheme.typography.titleSmall)
                Text("PDF reading: ${result.printed ?: "${plainNumber(result.value)} ${result.unit}"}", style = MaterialTheme.typography.bodyMedium)
                Text(reason, style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = {
                runCatching { pickFiles.launch(arrayOf("application/pdf", "image/*")) }
            }, modifier = Modifier.weight(1f).height(50.dp)) {
                Icon(Icons.Rounded.AttachFile, null); Spacer(Modifier.width(6.dp)); Text("Add files")
            }
            FilledTonalButton(onClick = {
                val uri = vm.reportStore.newCaptureUri()
                captureUri = uri
                try { takePhoto.launch(uri) } catch (_: ActivityNotFoundException) { vm.toast("No camera app available") }
            }, modifier = Modifier.weight(1f).height(50.dp)) {
                Icon(Icons.Rounded.PhotoCamera, null); Spacer(Modifier.width(6.dp)); Text("Scan page")
            }
        }

        Row(Modifier.fillMaxWidth().clickable { showResults = !showResults }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Results in this report", style = MaterialTheme.typography.titleMedium)
                val filled = values.count { parseDecimal(it.value) != null }
                Text(
                    if (filled > 0) "$filled values entered. They'll appear in your trends" else "Type in the values to track trends and get re-test reminders",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(if (showResults) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
        }
        AnimatedVisibility(showResults) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LabCatalog.checkupGroups.forEach { g ->
                    val open = expanded[g] == true
                    val count = LabCatalog.inGroup(g).count { parseDecimal(values[it.key] ?: "") != null }
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainer)) {
                        Row(
                            Modifier.fillMaxWidth().clickable { expanded[g] = !open }.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(HealthVisuals.groupIcon(g), null, tint = HealthVisuals.groupColor(g))
                            Spacer(Modifier.width(10.dp))
                            Text(g.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            if (count > 0) Text("$count", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                        }
                        if (open) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LabCatalog.inGroup(g).chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEach { m ->
                                        DecimalField(values[m.key] ?: "", { values[m.key] = it }, m.name, Modifier.weight(1f), m.unit)
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                if (keptCustom.isNotEmpty()) Text(
                    "Also linked: " + keptCustom.joinToString { it.name },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(Health.DISCLAIMER, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        OutlinedTextField(
            value = note, onValueChange = { note = it }, label = { Text("Notes (optional)") }, placeholder = { Text("Doctor's advice, follow-ups…") },
            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, minLines = 2,
        )
        val canSave = title.isNotBlank() && importing == 0
        SanoPrimaryButton("Save report", icon = Icons.Rounded.Check, enabled = canSave, modifier = Modifier.fillMaxWidth(), onClick = {
            val results = LabCatalog.markers.mapNotNull { m ->
                parseDecimal(values[m.key] ?: "")?.takeIf { it >= 0 }?.let { v ->
                    val previous = catalogResults.firstOrNull { it.marker == m.key }
                    LabResultEntity(time = time, marker = m.key, name = m.name, value = v, unit = m.unit, refLow = previous?.refLow, refHigh = previous?.refHigh, note = previous?.note)
                }
            } + keptCustom
            saved = true
            vm.saveReport(
                ReportEntity(id = initial?.id ?: 0, time = time, title = title.trim(), category = category, provider = provider.trim().ifEmpty { null }, note = note.trim().ifEmpty { null }),
                files.map { ReportFileEntity(reportId = 0, fileId = it.fileId, name = it.name, mime = it.mime, size = it.size) },
                results,
                removed.toList(),
            )
            onDismiss()
        })
    }
    if (pickTime) DateTimePickerDialog(time, "Test date", onDismiss = { pickTime = false }) { time = it; pickTime = false }
}

private fun plainNumber(v: Double): String {
    val s = String.format(Locale.US, "%.3f", v).trimEnd('0').trimEnd('.')
    return s.ifEmpty { "0" }
}
