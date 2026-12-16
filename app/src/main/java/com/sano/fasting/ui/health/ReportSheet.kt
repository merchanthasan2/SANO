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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.ReportEntity
import com.sano.fasting.data.ReportFileEntity
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.LabCatalog
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.ReportCategories
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.DateTimePickerDialog
import com.sano.fasting.ui.components.DecimalField
import com.sano.fasting.ui.components.GradientButton
import com.sano.fasting.ui.components.parseDecimal
import com.sano.fasting.ui.journal.SheetScaffold
import com.sano.fasting.ui.journal.TimeButton
import kotlinx.coroutines.launch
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
    var title by remember { mutableStateOf(initial?.title ?: if (checkup) ReportCategories.CHECKUP else "") }
    var category by remember { mutableStateOf(initial?.category ?: if (checkup) ReportCategories.CHECKUP else "Blood test") }
    var provider by remember { mutableStateOf(initial?.provider ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var time by remember { mutableLongStateOf(initial?.time ?: System.currentTimeMillis()) }
    var pickTime by remember { mutableStateOf(false) }
    val files = remember { mutableStateListOf<Draft>().apply { addAll(initialFiles.map { Draft(it.fileId, it.name, it.mime, it.size, false) }) } }
    val removed = remember { mutableStateListOf<String>() }
    var importing by remember { mutableStateOf(0) }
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
                    .onSuccess { files.add(Draft(it.fileId, it.name, it.mime, it.size, true)) }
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
                FilterChip(
                    selected = category == c, onClick = { category = c; if (title.isBlank() || title in ReportCategories.all) title = c }, label = { Text(c) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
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
                    if (filled > 0) "$filled values entered — they'll appear in your trends" else "Type in the values to track trends and get re-test reminders",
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
        GradientButton("Save report", icon = Icons.Rounded.Check, enabled = canSave, modifier = Modifier.fillMaxWidth(), onClick = {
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
