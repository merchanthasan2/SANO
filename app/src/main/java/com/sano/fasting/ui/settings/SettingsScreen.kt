package com.sano.fasting.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.BuildConfig
import com.sano.fasting.backup.BackupFile
import com.sano.fasting.backup.BackupManager
import com.sano.fasting.data.BackupData
import com.sano.fasting.data.ThemeMode
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.CadenceSchedule
import com.sano.fasting.domain.FastingStages
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.ReminderCadence
import com.sano.fasting.notify.AlarmScheduler
import com.sano.fasting.notify.NotificationHelper
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.BrandMark
import com.sano.fasting.ui.components.ChoiceDialog
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.LinearMeter
import com.sano.fasting.ui.components.PageTop
import com.sano.fasting.ui.components.PieceGroup
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.SettingPiece
import com.sano.fasting.ui.components.SwitchPiece
import com.sano.fasting.ui.components.TextInputDialog
import com.sano.fasting.ui.components.TimeOfDayDialog
import com.sano.fasting.ui.components.parseDecimal
import com.sano.fasting.ui.fast.PlanSheet
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.update.AppUpdater
import com.sano.fasting.update.UpdateState
import java.util.Locale
import kotlinx.coroutines.launch

private sealed interface Dialog {
    data class Text(val key: String) : Dialog
    data class Time(val key: String) : Dialog
    data class Choice(val key: String) : Dialog
    data object Plan : Dialog
    data object DeleteAll : Dialog
    data object UndoRestore : Dialog
    data class RestoreConfirm(val data: BackupData) : Dialog
    data class RestorePassword(val file: BackupFile.Encrypted, val error: Boolean = false) : Dialog
}

@Composable
fun SettingsScreen(
    vm: SanoViewModel,
    s: UserSettings,
    onBack: () -> Unit,
    openSetup: () -> Unit = {},
    openConnectedHealth: () -> Unit = {},
    openReminders: () -> Unit = {},
    openCycle: () -> Unit = {},
    openInsights: () -> Unit = {},
) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<Dialog?>(null) }
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { resumeTick++; onPauseOrDispose { } }
    val canNotify = remember(resumeTick) { NotificationHelper.canNotify(context) }
    val exactOk = remember(resumeTick) { AlarmScheduler.canScheduleExact(context) }
    val hasBackupPassword = remember(resumeTick, dialog) { vm.backups.hasPassword }
    val units = s.unitSystem

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { resumeTick++; vm.syncReminders() }
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::exportBackup) }
    val exportEnc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { it?.let(vm::exportBackup) }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { it?.let(vm::exportCsv) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            vm.updateSettings { it.copy(autoBackup = true, backupFolderUri = uri.toString()) }
            vm.toast("Daily auto-backup is on")
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            when (val f = vm.readBackup(uri)) {
                is BackupFile.Plain -> dialog = Dialog.RestoreConfirm(f.data)
                is BackupFile.Encrypted -> {
                    val saved = vm.backups.backupPassword
                    val data = saved?.let { vm.decryptBackup(f, it) }
                    dialog = if (data != null) Dialog.RestoreConfirm(data) else Dialog.RestorePassword(f)
                }
                is BackupFile.Invalid -> vm.toast(f.reason)
            }
        }
    }

    fun backupNow() {
        val name = vm.backups.suggestedName()
        if (vm.backups.hasPassword) exportEnc.launch(name) else exportJson.launch(name)
    }

    Column(Modifier.fillMaxSize()) {
        PageTop("Settings", onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                PieceGroup("Profile") {
                    SettingPiece(Icons.Rounded.Person, "Name", s.name.ifBlank { "Add your name" }) { dialog = Dialog.Text("name") }
                    SettingPiece(Icons.Rounded.Straighten, "Units", if (units == UnitSystem.METRIC) "Metric (kg, cm)" else "Imperial (lb, in)") { dialog = Dialog.Choice("units") }
                    SettingPiece(Icons.Rounded.Height, "Height", s.heightCm?.let { Format.height(it, units) } ?: "Not set") { dialog = Dialog.Text("height") }
                    SettingPiece(Icons.Rounded.MonitorWeight, "Goal weight", s.goalWeightKg?.let { Format.weight(it, units) } ?: "Not set") { dialog = Dialog.Text("goal") }
                    SettingPiece(Icons.Rounded.MonitorWeight, "Starting weight", s.startWeightKg?.let { Format.weight(it, units) } ?: "Not set") { dialog = Dialog.Text("start") }
                }
            }
            if (HealthArea.FASTING in tracked) {
                item {
                    PieceGroup("Fasting") {
                        SettingPiece(Icons.Rounded.Timer, "Fasting plan", "${s.plan.title}, fast for ${s.plan.fastHours} hours") { dialog = Dialog.Plan }
                        SwitchPiece(Icons.Rounded.NotificationsActive, "Live timer notification", "Countdown on your lock screen while fasting", s.ongoingNotification) { v ->
                            vm.updateSettings { it.copy(ongoingNotification = v) }
                        }
                    }
                }
            }
            item {
                PieceGroup("Reminders & tests") {
                    if (!canNotify) ActionPiece(Icons.Rounded.Notifications, "Notifications are off", "Allow them so VitaSync can remind you", "Allow") {
                        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else openAppNotificationSettings(context)
                    }
                    if (!exactOk && Build.VERSION.SDK_INT >= 31) ActionPiece(Icons.Rounded.Alarm, "Precise timing", "Allow exact alarms so reminders arrive on the minute", "Allow") {
                        runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) }
                    }
                    ActionPiece(
                        Icons.Rounded.NotificationsActive,
                        "Test reminder notification",
                        "Verify notifications and alert sound immediately",
                        "Test",
                    ) { vm.sendTestNotification() }
                    SettingPiece(
                        Icons.Rounded.EventAvailable,
                        "Custom reminders & lab tests",
                        "${reminders.count { it.enabled }} active, daily, weekly, monthly or yearly",
                    ) { openReminders() }
                    SwitchPiece(Icons.Rounded.Medication, "Medicine reminders", "At each dose time, with Taken, In 10 min and Skip buttons", s.remindMeds) { v -> vm.updateSettings { it.copy(remindMeds = v) } }
                    SwitchPiece(Icons.Rounded.Autorenew, "Refill reminders", "When a counted medicine is running low", s.remindRefills) { v -> vm.updateSettings { it.copy(remindRefills = v) } }
                    if (s.remindMeds) SwitchPiece(Icons.Rounded.Alarm, "Repeat until answered", "Every 10 minutes for up to an hour", s.repeatMedReminders) { v -> vm.updateSettings { it.copy(repeatMedReminders = v) } }
                    SwitchPiece(
                        Icons.Rounded.EventAvailable,
                        "Check-up & test reminders",
                        "${ReminderCadence.of(s.checkupCadence).label} at ${Format.minuteOfDay(s.checkupMinuteOfDay)} when tests are due",
                        s.remindCheckups,
                        onClick = { dialog = Dialog.Time("checkup") },
                    ) { v -> vm.updateSettings { it.copy(remindCheckups = v) } }
                    if (s.remindCheckups) SettingPiece(
                        Icons.Rounded.EventAvailable,
                        "Check-up repeat",
                        CadenceSchedule.scheduleSummary(s.checkupCadence, null, s.checkupDayOfWeek.toString(), s.checkupDayOfMonth, s.checkupMonthOfYear),
                    ) { dialog = Dialog.Choice("checkupFreq") }

                    val weighCadence = if (s.weighInWeekly && s.weighInCadence == "daily") "weekly" else s.weighInCadence
                    SwitchPiece(
                        Icons.Rounded.MonitorWeight,
                        "Weigh-in",
                        "${CadenceSchedule.scheduleSummary(weighCadence, s.weighInMinuteOfDay, s.weighInDayOfWeek.toString(), s.weighInDayOfMonth, s.weighInMonthOfYear)}",
                        s.remindWeighIn,
                        onClick = { dialog = Dialog.Time("weighIn") },
                    ) { v -> vm.updateSettings { it.copy(remindWeighIn = v) } }
                    if (s.remindWeighIn) SettingPiece(
                        Icons.Rounded.MonitorWeight,
                        "Weigh-in repeat",
                        ReminderCadence.of(weighCadence).label,
                    ) { dialog = Dialog.Choice("weighFreq") }

                    SwitchPiece(
                        Icons.Rounded.Restaurant,
                        "Meal reminders",
                        "${ReminderCadence.of(s.mealCadence).label}, ${Format.minuteOfDay(s.firstMealMinuteOfDay)} & ${Format.minuteOfDay(s.lastMealMinuteOfDay)}",
                        s.remindMeals,
                        onClick = { dialog = Dialog.Time("firstMeal") },
                    ) { v -> vm.updateSettings { it.copy(remindMeals = v) } }
                    if (s.remindMeals) {
                        SettingPiece(Icons.Rounded.Restaurant, "Evening meal time", Format.minuteOfDay(s.lastMealMinuteOfDay)) { dialog = Dialog.Time("lastMeal") }
                        SettingPiece(Icons.Rounded.Restaurant, "Meal reminder repeat", ReminderCadence.of(s.mealCadence).label) { dialog = Dialog.Choice("mealFreq") }
                    }

                    SwitchPiece(
                        Icons.Rounded.WaterDrop,
                        "Drink water",
                        if (s.waterCadence == "daily") "Daily, every ${s.waterIntervalHours}h from 8:00 to 21:00"
                        else CadenceSchedule.scheduleSummary(s.waterCadence, s.waterReminderMinuteOfDay, s.waterDayOfWeek.toString(), s.waterDayOfMonth, s.waterMonthOfYear),
                        s.remindWater,
                        onClick = { dialog = Dialog.Choice("waterFreq") },
                    ) { v -> vm.updateSettings { it.copy(remindWater = v) } }
                    if (s.remindWater && s.waterCadence == "daily") {
                        SettingPiece(Icons.Rounded.WaterDrop, "Water interval", "Every ${s.waterIntervalHours}h") { dialog = Dialog.Choice("waterInterval") }
                    } else if (s.remindWater) {
                        SettingPiece(Icons.Rounded.WaterDrop, "Water reminder time", Format.minuteOfDay(s.waterReminderMinuteOfDay)) { dialog = Dialog.Time("waterTime") }
                    }

                    if (HealthArea.CYCLE in tracked) {
                        SwitchPiece(
                            Icons.Rounded.CalendarMonth,
                            "Period & cycle reminder",
                            "${s.periodReminderDaysBefore} days before estimated start (${s.cycleLengthDays}d cycle)",
                            s.remindPeriod,
                        ) { v -> vm.updateSettings { it.copy(remindPeriod = v) } }
                    }
                    if (HealthArea.FASTING in tracked) {
                        SwitchPiece(Icons.Rounded.Timer, "Start fasting", "Daily at ${Format.minuteOfDay(s.fastStartMinuteOfDay)}", s.remindFastStart,
                            onClick = { dialog = Dialog.Time("fastStart") }) { v -> vm.updateSettings { it.copy(remindFastStart = v) } }
                        SwitchPiece(Icons.Rounded.Timer, "Goal reached", "Plus a heads-up 30 minutes before", s.remindFastEnd) { v -> vm.updateSettings { it.copy(remindFastEnd = v) } }
                        SwitchPiece(Icons.Rounded.Timer, "Fasting stages", "When you enter fat burning, ketosis and more", s.remindStages) { v -> vm.updateSettings { it.copy(remindStages = v) } }
                        SwitchPiece(Icons.Rounded.Schedule, "Eating window closing", "30 minutes before your window ends", s.remindEatingClosing) { v -> vm.updateSettings { it.copy(remindEatingClosing = v) } }
                    }
                }
            }
            item {
                PieceGroup("Health") {
                    SettingPiece(
                        Icons.Rounded.HealthAndSafety, "What I track",
                        "${tracked.size} things chosen",
                    ) { openSetup() }
                    SettingPiece(
                        Icons.Rounded.Insights, "Insights & analytics",
                        "${com.sano.fasting.domain.Insight.entries.count { it.on(s) }} of ${com.sano.fasting.domain.Insight.entries.size} switched on",
                    ) { openInsights() }
                    if (com.sano.fasting.domain.CycleAccess.isMale(profile?.sex)) {
                        SwitchPiece(
                            Icons.Rounded.CalendarMonth, "Period tracker for someone else",
                            if (s.cycleForOther) "On. Hidden again when you switch this off" else "Hidden because your profile says male. Turn on to track a partner's cycle or to try it out",
                            s.cycleForOther,
                        ) { v -> vm.setCycleForOther(v) }
                        if (s.cycleForOther) {
                            SettingPiece(Icons.Rounded.Person, "Their name", s.cycleOtherName.ifBlank { "Not set" }) { dialog = Dialog.Text("cycleName") }
                            SettingPiece(Icons.Rounded.Cake, "Their age", s.cycleOtherAge?.let { "$it" } ?: "Not set") { dialog = Dialog.Text("cycleAge") }
                            SettingPiece(Icons.Rounded.CalendarMonth, "Open the period tracker", "Cycle ${s.cycleLengthDays} days, period ${s.periodLengthDays} days") { openCycle() }
                        }
                    }
                    val syncSummary = when {
                        s.healthConnectEnabled && s.lastHealthSyncAt > 0L -> "Health Connect on, synced ${Format.dayTime(s.lastHealthSyncAt)}"
                        s.healthConnectEnabled -> "Health Connect on, tap to sync or import"
                        s.lastSamsungImportAt > 0L -> "Samsung Health imported ${Format.dayTime(s.lastSamsungImportAt)}"
                        else -> "Sync via Health Connect or import a Samsung Health export"
                    }
                    SettingPiece(
                        Icons.Rounded.Sync, "Connected devices and apps",
                        syncSummary,
                    ) { openConnectedHealth() }
                    SettingPiece(Icons.Rounded.Bloodtype, "Blood sugar unit", com.sano.fasting.domain.Health.glucoseUnit(s.glucoseUnit)) { dialog = Dialog.Choice("glucoseUnit") }
                }
            }
            item {
                PieceGroup("Water") {
                    SettingPiece(Icons.Rounded.WaterDrop, "Daily water goal", Format.water(s.waterGoalMl, units)) { dialog = Dialog.Text("waterGoal") }
                    SettingPiece(Icons.Rounded.LocalDrink, "Glass size", Format.water(s.glassSizeMl, units)) { dialog = Dialog.Text("glass") }
                }
            }
            item {
                PieceGroup("Appearance") {
                    SwitchPiece(Icons.Rounded.TextFields, "Simple mode", "Bigger text and buttons, and a shorter Today screen", s.simpleMode) { v -> vm.updateSettings { it.copy(simpleMode = v) } }
                    SettingPiece(Icons.Rounded.Brightness6, "Theme", when (s.themeMode) {
                        ThemeMode.SYSTEM -> "Match system"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark"
                    }) { dialog = Dialog.Choice("theme") }
                }
            }
            item {
                PieceGroup("Privacy & security") {
                    SwitchPiece(Icons.Rounded.Fingerprint, "App lock", "Fingerprint, face or screen lock to open VitaSync", s.appLock) { v ->
                        if (v && !canUseDeviceAuth(context)) vm.toast("Set up a screen lock on your phone first")
                        else vm.updateSettings { it.copy(appLock = v) }
                    }
                    if (s.appLock) SettingPiece(Icons.Rounded.Lock, "Lock after", lockLabel(s.lockTimeoutSec)) { dialog = Dialog.Choice("lockTimeout") }
                    SwitchPiece(Icons.Rounded.VisibilityOff, "Block screenshots", "Also hides the app's picture in recent apps", s.blockScreenshots) { v ->
                        vm.updateSettings { it.copy(blockScreenshots = v) }
                    }
                    SettingPiece(Icons.Rounded.Shield, "Your data stays yours",
                        "Your health records are stored encrypted on this phone and never uploaded. The internet is only used to check for app updates.", null)
                }
            }
            item {
                PieceGroup("Backup & restore") {
                    SettingPiece(Icons.Rounded.Backup, "Back up now",
                        "Save a backup file to your phone, Google Drive or anywhere" + if (s.lastBackupAt > 0) ", last ${Format.dayTime(s.lastBackupAt)}" else "") { backupNow() }
                    SettingPiece(Icons.Rounded.Restore, "Restore from backup", "Replaces current data with a backup file") { openBackup.launch(arrayOf("*/*")) }
                    if (s.restoredAt > 0L && System.currentTimeMillis() - s.restoredAt < BackupManager.UNDO_PERIOD_MS) {
                        SettingPiece(Icons.Rounded.Restore, "Undo last restore",
                            "Restored ${Format.dayTime(s.restoredAt)}, can be undone for 7 days") { dialog = Dialog.UndoRestore }
                    }
                    SwitchPiece(Icons.Rounded.Folder, "Daily auto-backup",
                        if (s.backupFolderUri != null) "To ${folderName(s.backupFolderUri)}, keeps last ${s.keepBackups}" else "Choose a folder for automatic daily backups",
                        s.autoBackup && s.backupFolderUri != null) { v ->
                        if (v) pickFolder.launch(null) else vm.updateSettings { it.copy(autoBackup = false) }
                    }
                    if (s.autoBackup && s.backupFolderUri != null) {
                        SettingPiece(Icons.Rounded.Folder, "Change backup folder", folderName(s.backupFolderUri)) { pickFolder.launch(null) }
                        SettingPiece(Icons.Rounded.Backup, "Run auto-backup now", "Writes a backup into the folder immediately") { vm.runAutoBackupNow() }
                    }
                    SettingPiece(Icons.Rounded.Key, "Backup password",
                        if (hasBackupPassword) "On. Backups are encrypted with AES-256." else "Off. Set one to encrypt your backup files.") { dialog = Dialog.Text("backupPassword") }
                    SettingPiece(Icons.Rounded.Description, "Export spreadsheet (CSV)", "Fasts, meals, weight, measurements and water as a ZIP of CSV files") {
                        exportCsv.launch("vitasync-export-${java.time.LocalDate.now()}.zip")
                    }
                }
            }
            item {
                val updateState by vm.updateState.collectAsStateWithLifecycle()
                var resumeTick by remember { mutableIntStateOf(0) }
                LifecycleResumeEffect(Unit) { resumeTick++; onPauseOrDispose { } }
                val canInstall = remember(resumeTick) { AppUpdater.canRequestPackageInstalls(context) }

                PieceGroup("App updates") {
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Version ${AppUpdater.cleanVersion(BuildConfig.VERSION_NAME)}", style = MaterialTheme.typography.titleSmall)
                                val sub = when (val st = updateState) {
                                    UpdateState.Idle -> if (s.lastUpdateCheckAt > 0) "Last checked ${Format.dayTime(s.lastUpdateCheckAt)}" else "Check GitHub or your custom feed"
                                    UpdateState.Checking -> "Checking for updates…"
                                    is UpdateState.UpToDate -> "Up to date (v${AppUpdater.cleanVersion(st.checkedVersion)})"
                                    is UpdateState.Available -> "Update available: v${st.info.version}"
                                    is UpdateState.Downloading -> "Downloading v${st.info.version} (${(st.progress * 100).toInt()}%)"
                                    is UpdateState.ReadyToInstall -> "Ready to install v${st.info.version}"
                                    is UpdateState.Error -> st.message
                                }
                                Text(
                                    sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when (updateState) {
                                        is UpdateState.Available, is UpdateState.ReadyToInstall -> Brand.Mint
                                        is UpdateState.Error -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            if (updateState is UpdateState.Checking) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        }

                        when (val st = updateState) {
                            is UpdateState.Available -> {
                                Spacer(Modifier.height(10.dp))
                                if (st.info.notes.isNotBlank()) {
                                    Text(
                                        st.info.notes.lines().take(3).joinToString("\n"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SanoPrimaryButton(
                                        text = if (st.info.apkUrl != null) "Download & install" else "Open download",
                                        onClick = { vm.downloadAndInstallUpdate(st.info) },
                                        icon = Icons.Rounded.Download,
                                        modifier = Modifier.weight(1f),
                                        height = 44.dp,
                                    )
                                    SanoTonalButton(
                                        text = "Web",
                                        onClick = { AppUpdater.openExternalUrl(context, st.info.pageUrl) },
                                        icon = Icons.Rounded.OpenInNew,
                                        height = 44.dp,
                                    )
                                }
                            }
                            is UpdateState.Downloading -> {
                                Spacer(Modifier.height(10.dp))
                                LinearMeter(st.progress, Brand.Mint, height = 7.dp)
                            }
                            is UpdateState.ReadyToInstall -> {
                                Spacer(Modifier.height(10.dp))
                                if (!canInstall) {
                                    SanoPrimaryButton(
                                        text = "Allow app installs",
                                        onClick = { AppUpdater.openInstallPermissionSettings(context) },
                                        icon = Icons.Rounded.SystemUpdateAlt,
                                        modifier = Modifier.fillMaxWidth(),
                                        height = 44.dp,
                                    )
                                } else {
                                    SanoPrimaryButton(
                                        text = "Install VitaSync v${st.info.version}",
                                        onClick = { vm.installDownloadedUpdate() },
                                        icon = Icons.Rounded.Download,
                                        modifier = Modifier.fillMaxWidth(),
                                        height = 44.dp,
                                    )
                                }
                            }
                            is UpdateState.Error -> {
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SanoTonalButton(
                                        text = "Retry check",
                                        onClick = { vm.checkForUpdates(manual = true) },
                                        icon = Icons.Rounded.Refresh,
                                        modifier = Modifier.weight(1f),
                                        height = 42.dp,
                                    )
                                    SanoTonalButton(
                                        text = "Open releases",
                                        onClick = { AppUpdater.openExternalUrl(context, st.fallbackUrl ?: AppUpdater.fallbackPageUrl(s.updateSourceUrl)) },
                                        icon = Icons.Rounded.OpenInNew,
                                        height = 42.dp,
                                    )
                                }
                            }
                            else -> {
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SanoTonalButton(
                                        text = "Check for updates",
                                        onClick = { vm.checkForUpdates(manual = true) },
                                        icon = Icons.Rounded.Refresh,
                                        enabled = updateState !is UpdateState.Checking,
                                        modifier = Modifier.weight(1f),
                                        height = 42.dp,
                                    )
                                    SanoTonalButton(
                                        text = "Web",
                                        onClick = { AppUpdater.openExternalUrl(context, AppUpdater.fallbackPageUrl(s.updateSourceUrl)) },
                                        icon = Icons.Rounded.OpenInNew,
                                        height = 42.dp,
                                    )
                                }
                            }
                        }
                    }
                    SwitchPiece(
                        Icons.Rounded.Sync,
                        "Auto-check on launch",
                        "Checks quietly for new VitaSync releases once every 12 hours",
                        s.autoCheckUpdates,
                    ) { v -> vm.updateSettings { it.copy(autoCheckUpdates = v) } }
                    SettingPiece(
                        Icons.Rounded.Link,
                        "Update source URL",
                        if (s.updateSourceUrl == AppUpdater.DEFAULT_SOURCE_URL) "GitHub Releases (merchanthasan2/SANO)" else s.updateSourceUrl,
                    ) { dialog = Dialog.Text("updateSource") }
                }
            }
            item {
                PieceGroup("About") {
                    ListItem(
                        leadingContent = { BrandMark(size = 38.dp) },
                        headlineContent = { Text("VitaSync ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall) },
                        supportingContent = { Text("Your health rhythm. Private on-device storage.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                    SettingPiece(Icons.Rounded.Info, "Health disclaimer", FastingStages.DISCLAIMER, null)
                    SettingPiece(Icons.Rounded.DeleteForever, "Delete all entries", "Permanently remove fasts, meals, weights and measurements") { dialog = Dialog.DeleteAll }
                }
            }
        }
    }

    when (val d = dialog) {
        null -> Unit
        Dialog.Plan -> PlanSheet(s.planId, s.customFastHours, onDismiss = { dialog = null }) { id, h -> vm.choosePlan(id, h); dialog = null }
        Dialog.DeleteAll -> AlertDialog(
            onDismissRequest = { dialog = null },
            icon = { IconBadge(Icons.Rounded.DeleteForever, MaterialTheme.colorScheme.error) },
            title = { Text("Delete everything?") },
            text = { Text("All fasts, meals, weigh-ins, measurements and water logs will be permanently deleted. Consider backing up first.") },
            confirmButton = { TextButton(onClick = { vm.deleteAllData(); dialog = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
        is Dialog.UndoRestore -> AlertDialog(
            onDismissRequest = { dialog = null },
            icon = { IconBadge(Icons.Rounded.Restore, Brand.Amber) },
            title = { Text("Undo the restore?") },
            text = { Text("Your data goes back to how it was before the restore on ${Format.dayTime(s.restoredAt)}. Anything you logged since then will be lost.") },
            confirmButton = { TextButton(onClick = { vm.undoRestore(); dialog = null }) { Text("Undo restore") } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
        is Dialog.RestoreConfirm -> AlertDialog(
            onDismissRequest = { dialog = null },
            icon = { IconBadge(Icons.Rounded.Restore, Brand.Sky) },
            title = { Text("Restore this backup?") },
            text = {
                Text(
                    "From ${Format.dayTime(d.data.exportedAt)}:\n• ${d.data.medications.size} medicines\n• ${d.data.vitals.size} vitals\n• ${d.data.reminders.size} reminders\n" +
                        "• ${d.data.weights.size} weigh-ins\n• ${d.data.meals.size} meals\n• ${d.data.fasts.size} fasts\n\nYour current data will be replaced. You can undo this for 7 days."
                )
            },
            confirmButton = { TextButton(onClick = { vm.restore(d.data); dialog = null }) { Text("Restore") } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
        is Dialog.RestorePassword -> TextInputDialog(
            "Encrypted backup", "", "Backup password", password = true,
            supporting = if (d.error) "That password didn't work. Try again." else "Enter the password used when this backup was created.",
            onDismiss = { dialog = null },
            onConfirm = { pw ->
                scope.launch {
                    val data = vm.decryptBackup(d.file, pw)
                    dialog = if (data != null) Dialog.RestoreConfirm(data) else Dialog.RestorePassword(d.file, error = true)
                }
            },
        )
        is Dialog.Time -> {
            val (title, value) = when (d.key) {
                "fastStart" -> "Start fasting at" to s.fastStartMinuteOfDay
                "firstMeal" -> "First meal at" to s.firstMealMinuteOfDay
                "lastMeal" -> "Last meal at" to s.lastMealMinuteOfDay
                "checkup" -> "Check-up reminder at" to s.checkupMinuteOfDay
                "waterTime" -> "Water reminder at" to s.waterReminderMinuteOfDay
                else -> "Weigh-in at" to s.weighInMinuteOfDay
            }
            TimeOfDayDialog(value, title, onDismiss = { dialog = null }) { m ->
                vm.updateSettings {
                    when (d.key) {
                        "fastStart" -> it.copy(fastStartMinuteOfDay = m, remindFastStart = true)
                        "firstMeal" -> it.copy(firstMealMinuteOfDay = m, remindMeals = true)
                        "lastMeal" -> it.copy(lastMealMinuteOfDay = m)
                        "checkup" -> it.copy(checkupMinuteOfDay = m, remindCheckups = true)
                        "waterTime" -> it.copy(waterReminderMinuteOfDay = m, remindWater = true)
                        else -> it.copy(weighInMinuteOfDay = m, remindWeighIn = true)
                    }
                }
                dialog = null
            }
        }
        is Dialog.Choice -> when (d.key) {
            "glucoseUnit" -> ChoiceDialog("Blood sugar unit", listOf("mg/dL (US, India, Pakistan…)", "mmol/L (UK, Canada, Australia…)"), s.glucoseUnit.ordinal, { dialog = null }) { i ->
                vm.updateSettings { it.copy(glucoseUnit = com.sano.fasting.domain.GlucoseUnit.entries[i]) }; dialog = null
            }
            "units" -> ChoiceDialog("Units", listOf("Metric (kg, cm, ml)", "Imperial (lb, in, fl oz)"), s.unitSystem.ordinal, { dialog = null }) { i ->
                vm.updateSettings { it.copy(unitSystem = UnitSystem.entries[i]) }; dialog = null
            }
            "theme" -> ChoiceDialog("Theme", listOf("Match system", "Light", "Dark"), s.themeMode.ordinal, { dialog = null }) { i ->
                vm.updateSettings { it.copy(themeMode = ThemeMode.entries[i]) }; dialog = null
            }
            "lockTimeout" -> {
                val opts = listOf(0, 30, 60, 300)
                ChoiceDialog("Lock after", opts.map { lockLabel(it) }, opts.indexOf(s.lockTimeoutSec).coerceAtLeast(0), { dialog = null }) { i ->
                    vm.updateSettings { it.copy(lockTimeoutSec = opts[i]) }; dialog = null
                }
            }
            "weighFreq" -> {
                val opts = ReminderCadence.repeating
                val cur = ReminderCadence.of(if (s.weighInWeekly && s.weighInCadence == "daily") "weekly" else s.weighInCadence)
                ChoiceDialog("Weigh-in frequency", opts.map { it.label }, opts.indexOf(cur).coerceAtLeast(0), { dialog = null }) { i ->
                    val chosen = opts[i]
                    vm.updateSettings { it.copy(weighInCadence = chosen.key, weighInWeekly = chosen == ReminderCadence.WEEKLY, remindWeighIn = true) }
                    dialog = null
                }
            }
            "mealFreq" -> {
                val opts = ReminderCadence.repeating
                val cur = ReminderCadence.of(s.mealCadence)
                ChoiceDialog("Meal reminder repeat", opts.map { it.label }, opts.indexOf(cur).coerceAtLeast(0), { dialog = null }) { i ->
                    vm.updateSettings { it.copy(mealCadence = opts[i].key, remindMeals = true) }; dialog = null
                }
            }
            "waterFreq" -> {
                val opts = ReminderCadence.repeating
                val cur = ReminderCadence.of(s.waterCadence)
                ChoiceDialog("Water reminder repeat", opts.map { it.label }, opts.indexOf(cur).coerceAtLeast(0), { dialog = null }) { i ->
                    vm.updateSettings { it.copy(waterCadence = opts[i].key, remindWater = true) }; dialog = null
                }
            }
            "checkupFreq" -> {
                val opts = ReminderCadence.repeating
                val cur = ReminderCadence.of(s.checkupCadence)
                ChoiceDialog("Check-up reminder repeat", opts.map { it.label }, opts.indexOf(cur).coerceAtLeast(0), { dialog = null }) { i ->
                    vm.updateSettings { it.copy(checkupCadence = opts[i].key, remindCheckups = true) }; dialog = null
                }
            }
            else -> {
                val opts = listOf(1, 2, 3, 4)
                ChoiceDialog("Water reminder interval", opts.map { "Every $it hour${if (it > 1) "s" else ""}" }, opts.indexOf(s.waterIntervalHours).coerceAtLeast(0), { dialog = null }) { i ->
                    vm.updateSettings { it.copy(waterIntervalHours = opts[i], remindWater = true) }; dialog = null
                }
            }
        }
        is Dialog.Text -> when (d.key) {
            "name" -> TextInputDialog("Your name", s.name, "Name", onDismiss = { dialog = null }) { t ->
                vm.updateSettings { it.copy(name = t.trim()) }; dialog = null
            }
            "cycleName" -> TextInputDialog("Whose cycle is it?", s.cycleOtherName, "Name", onDismiss = { dialog = null }) { t ->
                vm.updateSettings { it.copy(cycleOtherName = t.trim()) }; dialog = null
            }
            "cycleAge" -> TextInputDialog(
                "Their age", s.cycleOtherAge?.toString() ?: "", "Age", numeric = true, suffix = "years",
                supporting = "Used for notes on what is usual at that age. Leave empty to clear.", onDismiss = { dialog = null },
            ) { t ->
                val age = t.trim().toIntOrNull()?.takeIf { it in 8..80 }
                vm.updateSettings { it.copy(cycleOtherAge = age) }; dialog = null
            }
            "height" -> TextInputDialog(
                "Height", s.heightCm?.let { String.format(Locale.US, "%.0f", Format.lengthValue(it, units)) } ?: "", "Height", numeric = true,
                suffix = Format.lengthUnit(units), supporting = if (units == UnitSystem.IMPERIAL) "Total inches, e.g. 70 for 5′10″" else null,
                onDismiss = { dialog = null },
            ) { t -> parseDecimal(t)?.let { v -> vm.updateSettings { it.copy(heightCm = Format.lengthToCm(v, units)) } }; dialog = null }
            "goal", "start" -> TextInputDialog(
                if (d.key == "goal") "Goal weight" else "Starting weight",
                (if (d.key == "goal") s.goalWeightKg else s.startWeightKg)?.let { Format.weight(it, units, false) } ?: "",
                "Weight", numeric = true, suffix = Format.weightUnit(units), onDismiss = { dialog = null },
            ) { t ->
                parseDecimal(t)?.let { v ->
                    val kg = Format.weightToKg(v, units)
                    vm.updateSettings { if (d.key == "goal") it.copy(goalWeightKg = kg) else it.copy(startWeightKg = kg) }
                }
                dialog = null
            }
            "waterGoal", "glass" -> TextInputDialog(
                if (d.key == "waterGoal") "Daily water goal" else "Glass size",
                (if (d.key == "waterGoal") s.waterGoalMl else s.glassSizeMl).toString(), "Millilitres", numeric = true, suffix = "ml",
                onDismiss = { dialog = null },
            ) { t ->
                t.toIntOrNull()?.takeIf { it in 50..10_000 }?.let { v ->
                    vm.updateSettings { if (d.key == "waterGoal") it.copy(waterGoalMl = v) else it.copy(glassSizeMl = v.coerceAtMost(2000)) }
                }
                dialog = null
            }
            "updateSource" -> TextInputDialog(
                "Update source URL",
                s.updateSourceUrl,
                "GitHub releases URL or custom JSON/webpage URL",
                supporting = "Paste a GitHub repo/releases link, custom JSON manifest, or webpage URL. Leave blank to reset to VitaSync GitHub Releases.",
                onDismiss = { dialog = null },
            ) { t -> vm.setUpdateSourceUrl(t); dialog = null }
            else -> TextInputDialog(
                "Backup password", "", "New password", password = true,
                supporting = "Backups will be encrypted (AES-256). Keep this password safe. Without it, a backup cannot be restored. Leave empty and save to turn encryption off.",
                onDismiss = { dialog = null },
            ) { t -> vm.setBackupPassword(t.ifEmpty { null }); dialog = null }
        }
    }
}

private fun lockLabel(sec: Int) = when (sec) {
    0 -> "Immediately"
    30 -> "After 30 seconds"
    60 -> "After 1 minute"
    else -> "After 5 minutes"
}

@Composable
private fun ActionPiece(icon: ImageVector, title: String, detail: String, action: String, onClick: () -> Unit) =
    SettingPiece(icon, title, detail, trailing = { SanoTonalButton(action, onClick = onClick) })

private fun folderName(uri: String): String =
    Uri.decode(uri).substringAfterLast(':').substringAfterLast('/').ifBlank { "selected folder" }

private fun canUseDeviceAuth(context: Context): Boolean =
    BiometricManager.from(context).canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    ) == BiometricManager.BIOMETRIC_SUCCESS

private fun openAppNotificationSettings(context: Context) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    }
}

