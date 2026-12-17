package com.sano.fasting.ui.health

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReportEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.LabCatalog
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.EmptyState
import com.sano.fasting.ui.components.GradientButton
import com.sano.fasting.ui.components.HeroCard
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.LinearMeter
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Sano
import java.time.LocalDate
import com.sano.fasting.ui.home.ProfileCard
import com.sano.fasting.ui.setup.ScoreRing
import com.sano.fasting.domain.AreaGroup
import com.sano.fasting.domain.HealthProfile
import com.sano.fasting.domain.HealthArea
import androidx.compose.ui.unit.sp

/** Which add/edit sheet is open on the Health screen. */
sealed interface HealthSheet {
    data class Vital(val type: VitalType) : HealthSheet
    data class Lab(val marker: String?) : HealthSheet
    data class Med(val med: MedicationEntity?) : HealthSheet
    data class Report(val checkup: Boolean) : HealthSheet
}

/** Stable key for a marker's detail page: the catalog key, or "custom:<name>". */
fun labKey(r: LabResultEntity) = if (LabCatalog.of(r.marker) != null) r.marker else "custom:${r.name}"

@Composable
fun HealthScreen(
    vm: SanoViewModel,
    s: UserSettings,
    openSettings: () -> Unit,
    openVital: (VitalType) -> Unit,
    openLab: (String) -> Unit,
    openReport: (Long) -> Unit,
    request: HealthSheet?,
    onRequestHandled: () -> Unit,
    openSetup: () -> Unit = {},
    openConnectedHealth: () -> Unit = {},
) {
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    val percent = HealthProfile.percent(tracked)
    val healthAreas = tracked.filter { it.group != AreaGroup.DAILY }
    val labAreas = tracked.filter { it.labGroups.isNotEmpty() }
    val vitalTypes = VitalType.entries.filter { HealthArea.forVital(it) in tracked }
    val vitals by vm.vitals.collectAsStateWithLifecycle()
    val labs by vm.labResults.collectAsStateWithLifecycle()
    val meds by vm.medications.collectAsStateWithLifecycle()
    val logs by vm.medLogs.collectAsStateWithLifecycle()
    val reports by vm.reports.collectAsStateWithLifecycle()
    val reportFiles by vm.reportFiles.collectAsStateWithLifecycle()
    val due by vm.dueItems.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf<HealthSheet?>(null) }

    LaunchedEffect(request) { if (request != null) { sheet = request; onRequestHandled() } }

    val units = s.unitSystem
    val gu = s.glucoseUnit
    val today = LocalDate.now()
    val doses = remember(meds, logs, today) { Health.dosesOn(today, meds, logs) }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Health", style = MaterialTheme.typography.headlineMedium)
                    Text("Vitals, lab tests, medicines & reports", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)).clickable(onClick = openSetup)
                        .padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScoreRing(percent, Modifier.size(30.dp), stroke = 3.dp, light = false)
                    Spacer(Modifier.width(6.dp))
                    Text("Areas", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = openConnectedHealth) { Icon(Icons.Rounded.Sync, "Connected health") }
                IconButton(onClick = openSettings) { Icon(Icons.Rounded.Settings, "Settings") }
            }
        }
        if (healthAreas.isEmpty()) {
            item { InviteCard(openSetup) }
        }
        if (labAreas.isNotEmpty() || HealthArea.CHECKUPS in tracked) {
            item { CheckupHero(due, labs, reports) { sheet = HealthSheet.Report(checkup = true) } }
        }
        if (healthAreas.isNotEmpty()) item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (HealthArea.BLOOD_PRESSURE in tracked) item { QuickAdd("Blood pressure", HealthVisuals.vitalIcon(VitalType.BLOOD_PRESSURE), HealthVisuals.vitalColor(VitalType.BLOOD_PRESSURE)) { sheet = HealthSheet.Vital(VitalType.BLOOD_PRESSURE) } }
                if (HealthArea.GLUCOSE in tracked) item { QuickAdd("Glucose", HealthVisuals.vitalIcon(VitalType.GLUCOSE), HealthVisuals.vitalColor(VitalType.GLUCOSE)) { sheet = HealthSheet.Vital(VitalType.GLUCOSE) } }
                if (labAreas.isNotEmpty()) item { QuickAdd("Lab result", Icons.Rounded.Science, Brand.Lilac) { sheet = HealthSheet.Lab(null) } }
                if (HealthArea.MEDICINES in tracked) item { QuickAdd("Medicine", Icons.Rounded.Medication, Brand.Teal) { sheet = HealthSheet.Med(null) } }
                if (HealthArea.CHECKUPS in tracked) item { QuickAdd("Report", Icons.Rounded.Description, Brand.Sky) { sheet = HealthSheet.Report(checkup = false) } }
            }
        }

        if (vitalTypes.isNotEmpty()) item { SectionTitle("Vitals") }
        if (vitalTypes.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                vitalTypes.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { t ->
                            val list = vitals.filter { it.type == t.key }
                            val last = list.lastOrNull()
                            SanoCard(
                                Modifier.weight(1f),
                                onClick = { if (last != null) openVital(t) else sheet = HealthSheet.Vital(t) },
                                contentPadding = PaddingValues(14.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(HealthVisuals.vitalIcon(t), HealthVisuals.vitalColor(t), size = 34.dp)
                                    Spacer(Modifier.weight(1f))
                                    if (last != null) AssessmentDot(HealthVisuals.assess(last)?.level?.let(HealthVisuals::levelColor))
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(t.short, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(last?.let { HealthVisuals.value(it, units, gu) } ?: "—", style = MaterialTheme.typography.titleLarge, maxLines = 1)
                                    if (last != null) {
                                        Spacer(Modifier.width(4.dp))
                                        Text(HealthVisuals.unit(t, units, gu), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp), maxLines = 1)
                                    }
                                }
                                Text(
                                    last?.let { (HealthVisuals.assess(it)?.label ?: "") + " · " + Health.ago(it.time) } ?: "Tap to add",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = last?.let { HealthVisuals.assess(it)?.level?.let(HealthVisuals::levelColor) } ?: MaterialTheme.colorScheme.primary,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        if (HealthArea.MEDICINES in tracked) item { SectionTitle("Today's medicines", action = "Add", onAction = { sheet = HealthSheet.Med(null) }) }
        if (HealthArea.MEDICINES in tracked) item { MedicineCard(vm, meds, doses, logs) { sheet = HealthSheet.Med(it) } }

        val shownLabs = labs.filter { HealthArea.forLabGroup(LabCatalog.of(it.marker)?.group ?: LabGroup.OTHER) in tracked }
        if (labAreas.isNotEmpty()) item { SectionTitle("Lab results", action = "Add", onAction = { sheet = HealthSheet.Lab(null) }) }
        if (labAreas.isEmpty()) {
            // Lab tracking is off.
        } else if (shownLabs.isEmpty()) {
            item {
                SanoCard(Modifier.fillMaxWidth()) {
                    EmptyState(Icons.Rounded.Science, "No lab results yet", "Add HbA1c, thyroid, cholesterol and more — or log a full check-up to enter a whole report at once.")
                }
            }
        } else {
            val grouped = shownLabs.groupBy { LabCatalog.of(it.marker)?.group ?: LabGroup.OTHER }
            LabGroup.entries.filter { it in grouped }.forEach { g ->
                item(key = "group_${g.name}") { LabGroupCard(g, grouped.getValue(g), due.firstOrNull { it.group == g }, openLab) }
            }
        }

        if (HealthArea.CHECKUPS in tracked) item { SectionTitle("Reports & documents", action = "Add", onAction = { sheet = HealthSheet.Report(checkup = false) }) }
        if (HealthArea.CHECKUPS !in tracked) {
            // Reports are off.
        } else if (reports.isEmpty()) {
            item {
                SanoCard(Modifier.fillMaxWidth()) {
                    EmptyState(Icons.Rounded.Description, "Keep every report in one place", "Attach PDFs or photograph pages of check-ups, scans and prescriptions. Files are encrypted on this phone.")
                }
            }
        } else {
            items(reports, key = { "r${it.id}" }) { r ->
                ReportRow(r, reportFiles.count { it.reportId == r.id }, labs.count { it.reportId == r.id }) { openReport(r.id) }
            }
        }
        if (percent < 100 && healthAreas.isNotEmpty()) item { ProfileCard(percent, tracked.size, openSetup) }
        item {
            Text(
                Health.DISCLAIMER, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
    }

    when (val sh = sheet) {
        is HealthSheet.Vital -> VitalSheet(sh.type, units, gu, null, onDismiss = { sheet = null }, onSave = { vm.saveVital(it); sheet = null })
        is HealthSheet.Lab -> LabResultSheet(sh.marker, null, onDismiss = { sheet = null }, onSave = { vm.saveLab(it); sheet = null })
        is HealthSheet.Med -> MedicationSheet(
            sh.med, onDismiss = { sheet = null }, onSave = { vm.saveMed(it); sheet = null },
            onDelete = { vm.deleteMed(it); sheet = null },
            onTestReminder = { med, slot -> vm.testMedicationReminder(med, slot) },
        )
        is HealthSheet.Report -> ReportSheet(vm, null, emptyList(), emptyList(), sh.checkup, onDismiss = { sheet = null })
        null -> Unit
    }
}

@Composable
private fun CheckupHero(due: List<Health.DueItem>, labs: List<LabResultEntity>, reports: List<ReportEntity>, onLog: () -> Unit) {
    val now = System.currentTimeMillis()
    HeroCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.HealthAndSafety, null, tint = Brand.Mint)
            Spacer(Modifier.width(8.dp))
            Text("CHECK-UPS", style = MaterialTheme.typography.labelMedium, color = Brand.MintSoft)
        }
        Spacer(Modifier.height(8.dp))
        val overdue = due.count { it.dueTime < now }
        val lastTest = (labs.map { it.time } + reports.map { it.time }).maxOrNull()
        val headline = when {
            due.isEmpty() -> "Your health record"
            overdue > 1 -> "$overdue checks overdue"
            overdue == 1 -> "${due.first().title} overdue"
            else -> "All up to date"
        }
        Text(headline, style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Text(
            when {
                lastTest == null -> "Log your last check-up to see trends and get reminded when tests are due again."
                else -> "Last test ${Health.ago(lastTest)} · ${Format.date(lastTest)}"
            },
            style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.75f),
        )
        if (due.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                due.take(3).forEach { d ->
                    val late = d.dueTime < now
                    val soon = !late && d.dueTime - now < 30L * 86_400_000L
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Sano.extras.heroTile).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.EventAvailable, null, tint = if (late) Brand.Coral else if (soon) Brand.Amber else Brand.Mint, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text("Last ${Health.ago(d.lastTime)}", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                        }
                        Text(
                            Health.dueLabel(d.dueTime, now), style = MaterialTheme.typography.labelMedium,
                            color = if (late) Brand.Coral else if (soon) Brand.Amber else Brand.MintSoft,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        GradientButton("Log a full check-up", onClick = onLog, icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun QuickAdd(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = tint.copy(alpha = 0.14f)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun AssessmentDot(color: Color?) {
    if (color != null) Box(Modifier.size(10.dp).clip(CircleShape).background(color))
}

@Composable
private fun MedicineCard(
    vm: SanoViewModel,
    meds: List<MedicationEntity>,
    doses: List<Health.Dose>,
    logs: List<com.sano.fasting.data.MedLogEntity>,
    onEdit: (MedicationEntity) -> Unit,
) {
    if (meds.isEmpty()) {
        SanoCard(Modifier.fillMaxWidth()) {
            EmptyState(Icons.Rounded.Medication, "No medicines yet", "Add your daily medicines — like metformin or levothyroxine — to get reminders and a record of every dose.")
        }
        return
    }
    SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
        if (doses.isEmpty()) {
            Text("No doses scheduled today", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
        } else {
            val taken = doses.count { it.taken }
            Row(Modifier.padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$taken of ${doses.size} taken", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Health.adherence(meds, logs)?.let { Text("${(it * 100).toInt()}% last 7 days", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            LinearMeter(taken.toFloat() / doses.size, Brand.Teal, Modifier.padding(horizontal = 18.dp), height = 6.dp)
            Spacer(Modifier.height(4.dp))
            val now = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
            doses.forEach { d ->
                Row(Modifier.fillMaxWidth().clickable { onEdit(d.med) }.padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(84.dp)) {
                        Text(Format.minuteOfDay(d.slot), style = MaterialTheme.typography.labelLarge,
                            color = if (!d.taken && d.log == null && d.slot < now) Brand.Amber else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(d.med.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            listOf(d.med.dose, d.med.instructions).filter { it.isNotBlank() }.joinToString(" · ").ifEmpty { d.med.purpose.ifEmpty { "Tap to edit" } },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    DoseButton(d) { next -> vm.setDose(d, next) }
                }
            }
        }
        val unscheduled = meds.filter { it.active && Health.parseTimes(it.times).isEmpty() } + meds.filter { !it.active }
        if (unscheduled.isNotEmpty()) {
            Text(
                "Also: " + unscheduled.joinToString { it.name + if (!it.active) " (paused)" else " (as needed)" },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp).clickable { onEdit(unscheduled.first()) },
            )
        }
    }
}

/** Cycles none → taken → skipped → none. */
@Composable
private fun DoseButton(d: Health.Dose, onChange: (Boolean?) -> Unit) {
    val (bg, fg, icon, desc) = when {
        d.taken -> Quad(Brand.Teal, Color(0xFF0B201A), Icons.Rounded.Check, "Taken — tap to mark skipped")
        d.skipped -> Quad(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.Close, "Skipped — tap to clear")
        else -> Quad(Color.Transparent, MaterialTheme.colorScheme.outline, null, "Mark ${d.med.name} as taken")
    }
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(bg)
            .border(2.dp, if (icon == null) MaterialTheme.colorScheme.outline else bg, CircleShape)
            .clickable { onChange(if (d.taken) false else if (d.skipped) null else true) }
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
    }
}

private data class Quad(val a: Color, val b: Color, val c: ImageVector?, val d: String)

@Composable
private fun LabGroupCard(g: LabGroup, results: List<LabResultEntity>, dueItem: Health.DueItem?, openLab: (String) -> Unit) {
    val latestPerMarker = results.groupBy { labKey(it) }.mapValues { (_, l) -> l.maxBy { it.time } }
    val ordered = latestPerMarker.values.sortedBy { r -> LabCatalog.markers.indexOfFirst { it.key == r.marker }.let { if (it < 0) Int.MAX_VALUE else it } }
    SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 10.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(HealthVisuals.groupIcon(g), HealthVisuals.groupColor(g), size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(g.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    "Tested ${Health.ago(results.maxOf { it.time })}" + (dueItem?.let { " · " + Health.dueLabel(it.dueTime).replaceFirstChar { c -> c.lowercase() } } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (dueItem != null && dueItem.dueTime < System.currentTimeMillis()) Brand.Coral else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        ordered.forEach { r ->
            val a = Health.lab(r)
            val history = results.filter { labKey(it) == labKey(r) }.sortedBy { it.time }
            val prev = history.dropLast(1).lastOrNull()
            Row(
                Modifier.fillMaxWidth().clickable { openLab(labKey(r)) }.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(r.name, style = MaterialTheme.typography.bodyLarge)
                    val m = LabCatalog.of(r.marker)
                    Text(
                        Health.number(r.value, m?.decimals ?: 2) + " " + r.unit +
                            (prev?.let { p -> val d = r.value - p.value; if (d == 0.0) " · no change" else " · ${if (d > 0) "▲" else "▼"} ${Health.number(kotlin.math.abs(d), m?.decimals ?: 2)}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AssessmentPill(a)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
fun ReportRow(r: ReportEntity, files: Int, results: Int, onClick: () -> Unit) {
    SanoCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(HealthVisuals.categoryIcon(r.category), Brand.Sky, size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(Format.date(r.time), r.provider).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                val bits = listOfNotNull(
                    if (files > 0) "$files ${if (files == 1) "file" else "files"}" else null,
                    if (results > 0) "$results results" else null,
                )
                if (bits.isNotEmpty()) Text(bits.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun InviteCard(onClick: () -> Unit) {
    HeroCard(Modifier.fillMaxWidth()) {
        Text("🩺  ❤️  🩸  🦋  💊", fontSize = 26.sp)
        Spacer(Modifier.height(14.dp))
        Text("Bring your health into one place", style = MaterialTheme.typography.titleLarge, color = Color.White)
        Spacer(Modifier.height(6.dp))
        Text(
            "Blood pressure, blood sugar, thyroid, cholesterol, medicines and check-up reports — pick what matters to you in under a minute.",
            style = MaterialTheme.typography.bodyMedium, color = Brand.MintSoft,
        )
        Spacer(Modifier.height(18.dp))
        GradientButton("Choose what to track", onClick = onClick, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
    }
}
