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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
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
import com.sano.fasting.ui.components.ChoiceDialog
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.KairoBrandCrest
import com.sano.fasting.ui.components.LinearMeter
import com.sano.fasting.ui.components.Pill
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.TextInputDialog
import com.sano.fasting.ui.components.TimeOfDayDialog
import com.sano.fasting.ui.components.parseDecimal
import com.sano.fasting.ui.fast.PlanSheet
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.update.AppUpdater
import com.sano.fasting.update.UpdateState
import kotlinx.coroutines.launch
import java.util.Locale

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
) {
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

    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        containerColor = Color.Transparent,
        topBar = {
            LargeTopAppBar(
                title = { Text("Settings") },
                navigationIcon = { SanoIconWell(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
                windowInsets = WindowInsets(0),
                scrollBehavior = scroll,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                Group("Profile") {
                    SettingRow(Icons.Rounded.Person, Brand.Mint, "Name", s.name.ifBlank { "Add your name" }) { dialog = Dialog.Text("name") }
                    SettingRow(Icons.Rounded.Straighten, Brand.Sky, "Units", if (units == UnitSystem.METRIC) "Metric (kg, cm)" else "Imperial (lb, in)") { dialog = Dialog.Choice("units") }
                    SettingRow(Icons.Rounded.Height, Brand.Lilac, "Height", s.heightCm?.let { Format.height(it, units) } ?: "Not set") { dialog = Dialog.Text("height") }
                    SettingRow(Icons.Rounded.Flag, Brand.Rose, "Goal weight", s.goalWeightKg?.let { Format.weight(it, units) } ?: "Not set") { dialog = Dialog.Text("goal") }
                    SettingRow(Icons.Rounded.MonitorWeight, Brand.Teal, "Starting weight", s.startWeightKg?.let { Format.weight(it, units) } ?: "Not set") { dialog = Dialog.Text("start") }
                }
            }
            if (HealthArea.FASTING in tracked) {
                item {
                    Group("Fasting") {
                        SettingRow(Icons.Rounded.Timer, Brand.Mint, "Fasting plan", "${s.plan.title} · ${s.plan.name}") { dialog = Dialog.Plan }
                        SwitchRow(Icons.Rounded.NotificationsActive, Brand.Teal, "Live timer notification", "Countdown on your lock screen while fasting", s.ongoingNotification) { v ->
                            vm.updateSettings { it.copy(ongoingNotification = v) }
                        }
                    }
                }
            }
            item {
                Group("Reminders & tests") {
                    if (!canNotify) ActionRow(Icons.Rounded.Notifications, MaterialTheme.colorScheme.error, "Notifications are off", "Allow them so VitaSync can remind you", "Allow") {
                        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else openAppNotificationSettings(context)
                    }
                    if (!exactOk && Build.VERSION.SDK_INT >= 31) ActionRow(Icons.Rounded.Alarm, Brand.Amber, "Precise timing", "Allow exact alarms so reminders arrive on the minute", "Allow") {
                        runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) }
                    }
                    ActionRow(
                        Icons.Rounded.NotificationsActive,
                        Brand.Mint,
                        "Test reminder notification",
                        "Verify notifications and alert sound immediately",
                        "Test",
                    ) { vm.sendTestNotification() }
                    SettingRow(
                        Icons.Rounded.EventAvailable,
                        Brand.Lilac,
                        "Custom reminders & lab tests",
                        "${reminders.count { it.enabled }} active · daily, weekly, monthly or yearly",
                    ) { openReminders() }
                    SwitchRow(Icons.Rounded.Medication, Brand.Teal, "Medicine reminders", "At each dose time, with Taken, In 10 min and Skip buttons", s.remindMeds) { v -> vm.updateSettings { it.copy(remindMeds = v) } }
                    if (s.remindMeds) SwitchRow(Icons.Rounded.Alarm, Brand.Teal, "Repeat until answered", "Every 10 minutes for up to an hour", s.repeatMedReminders) { v -> vm.updateSettings { it.copy(repeatMedReminders = v) } }
                    SwitchRow(
                        Icons.Rounded.EventAvailable,
                        Brand.Lilac,
                        "Check-up & test reminders",
                        "${ReminderCadence.of(s.checkupCadence).label} at ${Format.minuteOfDay(s.checkupMinuteOfDay)} when tests are due",
                        s.remindCheckups,
                        onClick = { dialog = Dialog.Time("checkup") },
                    ) { v -> vm.updateSettings { it.copy(remindCheckups = v) } }
                    if (s.remindCheckups) SettingRow(
                        Icons.Rounded.EventAvailable,
                        Brand.Lilac,
                        "Check-up repeat",
                        CadenceSchedule.scheduleSummary(s.checkupCadence, null, s.checkupDayOfWeek.toString(), s.checkupDayOfMonth, s.checkupMonthOfYear),
                    ) { dialog = Dialog.Choice("checkupFreq") }

                    val weighCadence = if (s.weighInWeekly && s.weighInCadence == "daily") "weekly" else s.weighInCadence
                    SwitchRow(
                        Icons.Rounded.MonitorWeight,
                        Brand.Lilac,
                        "Weigh-in",
                        "${CadenceSchedule.scheduleSummary(weighCadence, s.weighInMinuteOfDay, s.weighInDayOfWeek.toString(), s.weighInDayOfMonth, s.weighInMonthOfYear)}",
                        s.remindWeighIn,
                        onClick = { dialog = Dialog.Time("weighIn") },
                    ) { v -> vm.updateSettings { it.copy(remindWeighIn = v) } }
                    if (s.remindWeighIn) SettingRow(
                        Icons.Rounded.MonitorWeight,
                        Brand.Lilac,
                        "Weigh-in repeat",
                        ReminderCadence.of(weighCadence).label,
                    ) { dialog = Dialog.Choice("weighFreq") }

                    SwitchRow(
                        Icons.Rounded.Restaurant,
                        Brand.Rose,
                        "Meal reminders",
                        "${ReminderCadence.of(s.mealCadence).label} · ${Format.minuteOfDay(s.firstMealMinuteOfDay)} & ${Format.minuteOfDay(s.lastMealMinuteOfDay)}",
                        s.remindMeals,
                        onClick = { dialog = Dialog.Time("firstMeal") },
                    ) { v -> vm.updateSettings { it.copy(remindMeals = v) } }
                    if (s.remindMeals) {
                        SettingRow(Icons.Rounded.Restaurant, Brand.Rose, "Evening meal time", Format.minuteOfDay(s.lastMealMinuteOfDay)) { dialog = Dialog.Time("lastMeal") }
                        SettingRow(Icons.Rounded.Restaurant, Brand.Rose, "Meal reminder repeat", ReminderCadence.of(s.mealCadence).label) { dialog = Dialog.Choice("mealFreq") }
                    }

                    SwitchRow(
                        Icons.Rounded.WaterDrop,
                        Brand.Sky,
                        "Drink water",
                        if (s.waterCadence == "daily") "Daily · every ${s.waterIntervalHours}h from 8:00 to 21:00"
                        else CadenceSchedule.scheduleSummary(s.waterCadence, s.waterReminderMinuteOfDay, s.waterDayOfWeek.toString(), s.waterDayOfMonth, s.waterMonthOfYear),
                        s.remindWater,
                        onClick = { dialog = Dialog.Choice("waterFreq") },
                    ) { v -> vm.updateSettings { it.copy(remindWater = v) } }
                    if (s.remindWater && s.waterCadence == "daily") {
                        SettingRow(Icons.Rounded.WaterDrop, Brand.Sky, "Water interval", "Every ${s.waterIntervalHours}h") { dialog = Dialog.Choice("waterInterval") }
                    } else if (s.remindWater) {
                        SettingRow(Icons.Rounded.WaterDrop, Brand.Sky, "Water reminder time", Format.minuteOfDay(s.waterReminderMinuteOfDay)) { dialog = Dialog.Time("waterTime") }
                    }

                    if (HealthArea.CYCLE in tracked) {
                        SwitchRow(
                            Icons.Rounded.CalendarMonth,
                            Brand.Rose,
                            "Period & cycle reminder",
                            "${s.periodReminderDaysBefore} days before estimated start (${s.cycleLengthDays}d cycle)",
                            s.remindPeriod,
                        ) { v -> vm.updateSettings { it.copy(remindPeriod = v) } }
                    }
                    if (HealthArea.FASTING in tracked) {
                        SwitchRow(Icons.Rounded.PlayArrow, Brand.Mint, "Start fasting", "Daily at ${Format.minuteOfDay(s.fastStartMinuteOfDay)}", s.remindFastStart,
                            onClick = { dialog = Dialog.Time("fastStart") }) { v -> vm.updateSettings { it.copy(remindFastStart = v) } }
                        SwitchRow(Icons.Rounded.Flag, Brand.Teal, "Goal reached", "Plus a heads-up 30 minutes before", s.remindFastEnd) { v -> vm.updateSettings { it.copy(remindFastEnd = v) } }
                        SwitchRow(Icons.Rounded.LocalFireDepartment, Brand.Coral, "Fasting stages", "When you enter fat burning, ketosis and more", s.remindStages) { v -> vm.updateSettings { it.copy(remindStages = v) } }
                        SwitchRow(Icons.Rounded.Schedule, Brand.Amber, "Eating window closing", "30 minutes before your window ends", s.remindEatingClosing) { v -> vm.updateSettings { it.copy(remindEatingClosing = v) } }
                    }
                }
            }
            item {
                Group("Health") {
                    SettingRow(
                        Icons.Rounded.Tune, Brand.Mint, "What I track",
                        "${tracked.size} things chosen",
                    ) { openSetup() }
                    val syncSummary = when {
                        s.healthConnectEnabled && s.lastHealthSyncAt > 0L -> "Health Connect on · synced ${Format.dayTime(s.lastHealthSyncAt)}"
                        s.healthConnectEnabled -> "Health Connect on · tap to sync or import"
                        s.lastSamsungImportAt > 0L -> "Samsung Health imported ${Format.dayTime(s.lastSamsungImportAt)}"
                        else -> "Sync via Health Connect or import a Samsung Health export"
                    }
                    SettingRow(
                        Icons.Rounded.HealthAndSafety, Brand.Teal, "Google Health & Samsung Health",
                        syncSummary,
                    ) { openConnectedHealth() }
                    SettingRow(Icons.Rounded.Bloodtype, Brand.Amber, "Glucose unit", com.sano.fasting.domain.Health.glucoseUnit(s.glucoseUnit)) { dialog = Dialog.Choice("glucoseUnit") }
                }
            }
            item {
                Group("Hydration") {
                    SettingRow(Icons.Rounded.WaterDrop, Brand.Sky, "Daily water goal", Format.water(s.waterGoalMl, units)) { dialog = Dialog.Text("waterGoal") }
                    SettingRow(Icons.Rounded.LocalDrink, Brand.Sky, "Glass size", Format.water(s.glassSizeMl, units)) { dialog = Dialog.Text("glass") }
                }
            }
            item {
                Group("Appearance") {
                    SwitchRow(Icons.Rounded.Height, Brand.Teal, "Simple mode", "Bigger text and buttons, and a shorter Today screen", s.simpleMode) { v -> vm.updateSettings { it.copy(simpleMode = v) } }
                    SettingRow(Icons.Rounded.Brightness6, Brand.Amber, "Theme", when (s.themeMode) {
                        ThemeMode.SYSTEM -> "Match system"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark"
                    }) { dialog = Dialog.Choice("theme") }
                    if (Build.VERSION.SDK_INT >= 31) SwitchRow(Icons.Rounded.Colorize, Brand.Lilac, "Wallpaper colours", "Use Material You colours instead of VitaSync emerald", s.dynamicColor) { v ->
                        vm.updateSettings { it.copy(dynamicColor = v) }
                    }
                }
            }
            item {
                Group("Privacy & security") {
                    SwitchRow(Icons.Rounded.Fingerprint, Brand.Mint, "App lock", "Fingerprint, face or screen lock to open VitaSync", s.appLock) { v ->
                        if (v && !canUseDeviceAuth(context)) vm.toast("Set up a screen lock on your phone first")
                        else vm.updateSettings { it.copy(appLock = v) }
                    }
                    if (s.appLock) SettingRow(Icons.Rounded.Lock, Brand.Mint, "Lock after", lockLabel(s.lockTimeoutSec)) { dialog = Dialog.Choice("lockTimeout") }
                    SwitchRow(Icons.Rounded.VisibilityOff, Brand.Lilac, "Block screenshots", "Also hides the app's picture in recent apps", s.blockScreenshots) { v ->
                        vm.updateSettings { it.copy(blockScreenshots = v) }
                    }
                    SettingRow(Icons.Rounded.Shield, Brand.Teal, "Your data stays yours",
                        "Your health records are stored encrypted on this phone and never uploaded. The internet is only used to check for app updates.", null)
                }
            }
            item {
                Group("Backup & restore") {
                    SettingRow(Icons.Rounded.Backup, Brand.Mint, "Back up now",
                        "Save a backup file to your phone, Google Drive or anywhere" + if (s.lastBackupAt > 0) " · last ${Format.dayTime(s.lastBackupAt)}" else "") { backupNow() }
                    SettingRow(Icons.Rounded.Restore, Brand.Sky, "Restore from backup", "Replaces current data with a backup file") { openBackup.launch(arrayOf("*/*")) }
                    if (s.restoredAt > 0L && System.currentTimeMillis() - s.restoredAt < BackupManager.UNDO_PERIOD_MS) {
                        SettingRow(Icons.Rounded.Restore, Brand.Amber, "Undo last restore",
                            "Restored ${Format.dayTime(s.restoredAt)} · can be undone for 7 days") { dialog = Dialog.UndoRestore }
                    }
                    SwitchRow(Icons.Rounded.Folder, Brand.Amber, "Daily auto-backup",
                        if (s.backupFolderUri != null) "To ${folderName(s.backupFolderUri)} · keeps last ${s.keepBackups}" else "Choose a folder for automatic daily backups",
                        s.autoBackup && s.backupFolderUri != null) { v ->
                        if (v) pickFolder.launch(null) else vm.updateSettings { it.copy(autoBackup = false) }
                    }
                    if (s.autoBackup && s.backupFolderUri != null) {
                        SettingRow(Icons.Rounded.Folder, Brand.Amber, "Change backup folder", folderName(s.backupFolderUri)) { pickFolder.launch(null) }
                        SettingRow(Icons.Rounded.Backup, Brand.Amber, "Run auto-backup now", "Writes a backup into the folder immediately") { vm.runAutoBackupNow() }
                    }
                    SettingRow(Icons.Rounded.Key, Brand.Rose, "Backup password",
                        if (hasBackupPassword) "On — backups are encrypted with AES-256" else "Off — set one to encrypt your backup files") { dialog = Dialog.Text("backupPassword") }
                    SettingRow(Icons.Rounded.Description, Brand.Lilac, "Export spreadsheet (CSV)", "Fasts, meals, weight, measurements and water as a ZIP of CSV files") {
                        exportCsv.launch("vitasync-export-${java.time.LocalDate.now()}.zip")
                    }
                }
            }
            item {
                val updateState by vm.updateState.collectAsStateWithLifecycle()
                var resumeTick by remember { mutableIntStateOf(0) }
                LifecycleResumeEffect(Unit) { resumeTick++; onPauseOrDispose { } }
                val canInstall = remember(resumeTick) { AppUpdater.canRequestPackageInstalls(context) }

                Group("App updates") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(Icons.Rounded.SystemUpdateAlt, Brand.Mint, size = 38.dp)
                            Spacer(Modifier.width(12.dp))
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
                                        accent = Brand.Sky,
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
                                        accent = Brand.Sky,
                                        height = 42.dp,
                                    )
                                }
                            }
                        }
                    }
                    SwitchRow(
                        Icons.Rounded.Sync,
                        Brand.Mint,
                        "Auto-check on launch",
                        "Checks quietly for new VitaSync releases once every 12 hours",
                        s.autoCheckUpdates,
                    ) { v -> vm.updateSettings { it.copy(autoCheckUpdates = v) } }
                    SettingRow(
                        Icons.Rounded.Link,
                        Brand.Sky,
                        "Update source URL",
                        if (s.updateSourceUrl == AppUpdater.DEFAULT_SOURCE_URL) "GitHub Releases (merchanthasan2/SANO)" else s.updateSourceUrl,
                    ) { dialog = Dialog.Text("updateSource") }
                }
            }
            item {
                Group("About") {
                    ListItem(
                        leadingContent = { KairoBrandCrest(size = 38.dp, animated = true) },
                        headlineContent = { Text("VitaSync ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall) },
                        supportingContent = { Text("Your health rhythm. Private on-device storage.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                    SettingRow(Icons.Rounded.Info, Brand.Amber, "Health disclaimer", FastingStages.DISCLAIMER, null)
                    SettingRow(Icons.Rounded.DeleteForever, MaterialTheme.colorScheme.error, "Delete all entries", "Permanently remove fasts, meals, weights and measurements") { dialog = Dialog.DeleteAll }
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
            "glucoseUnit" -> ChoiceDialog("Glucose unit", listOf("mg/dL (US, India, Pakistan…)", "mmol/L (UK, Canada, Australia…)"), s.glucoseUnit.ordinal, { dialog = null }) { i ->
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
                ChoiceDialog("Hydration reminder repeat", opts.map { it.label }, opts.indexOf(cur).coerceAtLeast(0), { dialog = null }) { i ->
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
                supporting = "Backups will be encrypted (AES-256). Keep this password safe — without it a backup cannot be restored. Leave empty and save to turn encryption off.",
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

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
        SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 4.dp), content = content)
    }
}

@Composable
private fun SettingRow(icon: ImageVector, tint: Color, title: String, subtitle: String?, onClick: (() -> Unit)?) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.titleSmall) },
        supportingContent = if (subtitle != null) { { Text(subtitle, style = MaterialTheme.typography.bodySmall) } } else null,
        leadingContent = { IconBadge(icon, tint, size = 38.dp) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = if (onClick != null) Modifier.clickableRow(onClick) else Modifier,
    )
}

@Composable
private fun SwitchRow(
    icon: ImageVector, tint: Color, title: String, subtitle: String, checked: Boolean,
    onClick: (() -> Unit)? = null, onChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.titleSmall) },
        supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodySmall) },
        leadingContent = { IconBadge(icon, tint, size = 38.dp) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickableRow { if (onClick != null) onClick() else onChange(!checked) },
    )
}

@Composable
private fun ActionRow(icon: ImageVector, tint: Color, title: String, subtitle: String, action: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.titleSmall) },
        supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodySmall) },
        leadingContent = { IconBadge(icon, tint, size = 38.dp) },
        trailingContent = { FilledTonalButton(onClick = onClick) { Text(action) } },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)
