package com.sano.fasting.ui.health

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.Format
import com.sano.fasting.health.HealthConnectStatus
import com.sano.fasting.health.HealthConnectSync
import com.sano.fasting.health.HealthSyncCategory
import com.sano.fasting.health.SamsungParsedData
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.ChoiceDialog
import com.sano.fasting.ui.components.HeroCard
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.KairoBrandCrest
import com.sano.fasting.ui.components.KairoSyncConduit
import com.sano.fasting.ui.components.Pill
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.kairoEntrance
import com.sano.fasting.ui.theme.Brand
import kotlinx.coroutines.launch

@Composable
fun ConnectedHealthScreen(
    vm: SanoViewModel,
    s: UserSettings,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val syncing by vm.healthSyncing.collectAsStateWithLifecycle()
    val lastReport by vm.lastSyncReport.collectAsStateWithLifecycle()

    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { resumeTick++; onPauseOrDispose { } }

    val sdkStatus = remember(resumeTick) { HealthConnectSync.sdkStatus(context) }
    val samsungInstalled = remember(resumeTick) { HealthConnectSync.isSamsungHealthInstalled(context) }
    var granted by remember { mutableStateOf<Set<String>>(emptySet()) }
    var historySupported by remember { mutableStateOf(false) }

    val enabledCategories = remember(s.healthConnectTypes) { HealthSyncCategory.fromKeys(s.healthConnectTypes) }
    val neededPermissions = remember(enabledCategories, s.healthConnectImport, s.healthConnectExport) {
        HealthConnectSync.permissionsFor(enabledCategories, s.healthConnectImport, s.healthConnectExport)
    }

    LaunchedEffect(resumeTick, sdkStatus) {
        if (sdkStatus == HealthConnectStatus.AVAILABLE) {
            granted = HealthConnectSync.grantedPermissions(context)
            historySupported = HealthConnectSync.isHistorySupported(context)
        } else {
            granted = emptySet()
            historySupported = false
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { result ->
        granted = result
        if (result.isNotEmpty()) {
            vm.updateSettings { it.copy(healthConnectEnabled = true) }
            vm.syncHealthConnectNow()
        } else {
            vm.toast("No Health Connect permissions were granted")
        }
    }

    var samsungPreview by remember { mutableStateOf<SamsungParsedData?>(null) }
    var samsungParsing by remember { mutableStateOf(false) }
    val samsungPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            samsungParsing = true
            scope.launch {
                val res = vm.parseSamsungExport(uri)
                samsungParsing = false
                res.onSuccess { parsed ->
                    if (parsed.isEmpty) {
                        vm.toast("No weight, water, meal or vital entries found in that file")
                    } else {
                        samsungPreview = parsed
                    }
                }.onFailure { err ->
                    vm.toast("Could not read file: ${err.message ?: "invalid format"}")
                }
            }
        }
    }

    var showDirectionDialog by remember { mutableStateOf(false) }
    val hasAnyGranted = neededPermissions.any { it in granted }
    val missingCount = neededPermissions.count { it !in granted }
    val historyGranted = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in granted

    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        containerColor = Color.Transparent,
        topBar = {
            LargeTopAppBar(
                title = { Text("Connected health") },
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
                HeroCard(Modifier.fillMaxWidth().kairoEntrance(0)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        KairoBrandCrest(size = 44.dp, animated = true)
                        KairoSyncConduit(
                            syncing = syncing || hasAnyGranted,
                            accent = Brand.Mint,
                            modifier = Modifier.weight(1f).height(20.dp).padding(horizontal = 10.dp),
                        )
                        IconBadge(Icons.Rounded.HealthAndSafety, Brand.Mint, size = 44.dp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Google Health & Samsung Health", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(
                        "Private on-device sync · zero internet access",
                        style = MaterialTheme.typography.bodySmall,
                        color = Brand.MintSoft,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Connect through Android Health Connect to exchange weight, hydration, meals and vitals with Google Health / Fit and Samsung Health — or import a Samsung Health export archive directly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Brand.MintSoft,
                    )
                    Spacer(Modifier.height(14.dp))
                    when (sdkStatus) {
                        HealthConnectStatus.AVAILABLE -> {
                            val badgeText = when {
                                neededPermissions.isEmpty() -> "Pick categories below"
                                missingCount == 0 && s.healthConnectEnabled -> "Connected · all permissions granted"
                                hasAnyGranted && s.healthConnectEnabled -> "Connected · $missingCount permission${if (missingCount == 1) "" else "s"} pending"
                                else -> "Ready to connect"
                            }
                            Pill(badgeText, Brand.Mint)
                            Spacer(Modifier.height(14.dp))
                            if (!s.healthConnectEnabled || !hasAnyGranted) {
                                SanoPrimaryButton(
                                    text = if (syncing) "Syncing…" else "Connect Health Connect",
                                    onClick = {
                                        if (neededPermissions.isEmpty()) vm.toast("Enable at least one data category below")
                                        else permLauncher.launch(neededPermissions)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    icon = Icons.Rounded.Sync,
                                    enabled = !syncing,
                                )
                            } else {
                                SanoPrimaryButton(
                                    text = if (syncing) "Syncing…" else "Sync now",
                                    onClick = { vm.syncHealthConnectNow() },
                                    modifier = Modifier.fillMaxWidth(),
                                    icon = Icons.Rounded.Sync,
                                    enabled = !syncing,
                                )
                                if (missingCount > 0) {
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = { permLauncher.launch(neededPermissions) },
                                        modifier = Modifier.fillMaxWidth(),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                    ) {
                                        Text("Grant $missingCount remaining permission${if (missingCount == 1) "" else "s"}", color = Color.White)
                                    }
                                }
                            }
                        }
                        HealthConnectStatus.UPDATE_REQUIRED -> {
                            Pill("Update required", Brand.Amber)
                            Spacer(Modifier.height(12.dp))
                            SanoPrimaryButton(
                                text = "Update Health Connect",
                                onClick = { HealthConnectSync.openHealthConnectPlayStore(context) },
                                modifier = Modifier.fillMaxWidth(),
                                icon = Icons.Rounded.OpenInNew,
                            )
                        }
                        HealthConnectStatus.UNAVAILABLE -> {
                            Pill("Health Connect unavailable on this device", Brand.Amber)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Requires Android 9+ with Health Connect. You can still import Samsung Health exports below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Brand.MintSoft,
                            )
                        }
                    }
                    if (s.lastHealthSyncAt > 0L) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Last synced: ${Format.dayTime(s.lastHealthSyncAt)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Brand.MintSoft,
                        )
                    }
                    lastReport?.let { r ->
                        Spacer(Modifier.height(4.dp))
                        Text(r.summaryText(), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                    }
                }
            }

            item {
                Group("Samsung Health") {
                    if (samsungInstalled) {
                        SettingRow(
                            Icons.Rounded.Favorite,
                            Brand.Teal,
                            "Live sync with Samsung Health",
                            "Open Samsung Health → Settings → Health Connect and enable sync for two-way updates.",
                            trailing = {
                                FilledTonalButton(onClick = {
                                    if (!HealthConnectSync.openSamsungHealth(context)) {
                                        vm.toast("Could not open Samsung Health")
                                    }
                                }) { Text("Open") }
                            },
                            onClick = { HealthConnectSync.openSamsungHealth(context) },
                        )
                    } else {
                        SettingRow(
                            Icons.Rounded.Favorite,
                            Brand.Teal,
                            "Live sync with Samsung Health",
                            "In Samsung Health, turn on Settings → Health Connect so readings flow through Health Connect automatically.",
                            onClick = null,
                        )
                    }
                    SettingRow(
                        Icons.Rounded.FolderZip,
                        Brand.Sky,
                        if (samsungParsing) "Reading Samsung Health export…" else "Import Samsung Health export",
                        if (s.lastSamsungImportAt > 0L) {
                            "Import .zip or .csv from Download personal data · last ${Format.dayTime(s.lastSamsungImportAt)}"
                        } else {
                            "Select a .zip archive or .csv file from Samsung Health → Settings → Download personal data"
                        },
                        trailing = {
                            if (samsungParsing) {
                                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                            } else {
                                FilledTonalButton(onClick = {
                                    samsungPicker.launch(
                                        arrayOf("application/zip", "application/x-zip-compressed", "text/csv", "text/comma-separated-values", "*/*")
                                    )
                                }) { Text("Import") }
                            }
                        },
                        onClick = if (samsungParsing) null else {
                            {
                                samsungPicker.launch(
                                    arrayOf("application/zip", "application/x-zip-compressed", "text/csv", "text/comma-separated-values", "*/*")
                                )
                            }
                        },
                    )
                }
            }

            if (sdkStatus == HealthConnectStatus.AVAILABLE) {
                item {
                    Group("Health Connect settings") {
                        SwitchRow(
                            Icons.Rounded.Sync,
                            Brand.Mint,
                            "Auto-sync",
                            "Sync when opening Kairo and push new logs automatically",
                            s.healthConnectAutoSync,
                        ) { v -> vm.updateSettings { it.copy(healthConnectAutoSync = v) } }
                        val dirLabel = when {
                            s.healthConnectImport && s.healthConnectExport -> "Two-way (import & export)"
                            s.healthConnectImport -> "Import only (read into Kairo)"
                            s.healthConnectExport -> "Export only (write from Kairo)"
                            else -> "Paused"
                        }
                        SettingRow(
                            Icons.Rounded.Download,
                            Brand.Sky,
                            "Sync direction",
                            dirLabel,
                        ) { showDirectionDialog = true }
                        if (historySupported && !historyGranted && s.healthConnectImport) {
                            SettingRow(
                                Icons.Rounded.History,
                                Brand.Amber,
                                "Read older history (>30 days)",
                                "Allow importing entries older than 30 days from Health Connect",
                                trailing = {
                                    FilledTonalButton(onClick = {
                                        permLauncher.launch(neededPermissions + HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
                                    }) { Text("Allow") }
                                },
                                onClick = {
                                    permLauncher.launch(neededPermissions + HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
                                },
                            )
                        }
                        SettingRow(
                            Icons.Rounded.Settings,
                            Brand.Lilac,
                            "Manage Health Connect permissions",
                            "Review or revoke Kairo's access in Android Health Connect",
                        ) {
                            if (!HealthConnectSync.openHealthConnectSettings(context)) {
                                vm.toast("Could not open Health Connect settings")
                            }
                        }
                    }
                }
            }

            item {
                Group("Data to sync") {
                    HealthSyncCategory.entries.forEach { cat ->
                        val checked = cat in enabledCategories
                        SwitchRow(
                            categoryIcon(cat),
                            categoryTint(cat),
                            cat.title,
                            cat.subtitle,
                            checked,
                        ) { vm.toggleHealthSyncCategory(cat) }
                    }
                }
            }

            item {
                SanoCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Shield, Brand.Teal, size = 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Privacy guarantee", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Health Connect exchanges data strictly on-device, and imported records are stored in Kairo's SQLCipher-encrypted database. Network access is never used for health records (only optional app update checks).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDirectionDialog) {
        val currentIdx = when {
            s.healthConnectImport && s.healthConnectExport -> 0
            s.healthConnectImport -> 1
            else -> 2
        }
        ChoiceDialog(
            title = "Sync direction",
            options = listOf(
                "Two-way (import & export)",
                "Import only (read into Kairo)",
                "Export only (write from Kairo)",
            ),
            selected = currentIdx,
            onDismiss = { showDirectionDialog = false },
        ) { i ->
            vm.updateSettings {
                when (i) {
                    0 -> it.copy(healthConnectImport = true, healthConnectExport = true)
                    1 -> it.copy(healthConnectImport = true, healthConnectExport = false)
                    else -> it.copy(healthConnectImport = false, healthConnectExport = true)
                }
            }
            showDirectionDialog = false
        }
    }

    samsungPreview?.let { data ->
        AlertDialog(
            onDismissRequest = { samsungPreview = null },
            icon = { IconBadge(Icons.Rounded.CheckCircle, Brand.Mint) },
            title = { Text("Import Samsung Health data?") },
            text = {
                Text(
                    buildString {
                        append("Matched ${data.filesMatched} table${if (data.filesMatched == 1) "" else "s"}:\n")
                        if (data.weights.isNotEmpty()) append("• ${data.weights.size} weigh-ins\n")
                        if (data.measurements.isNotEmpty()) append("• ${data.measurements.size} body fat readings\n")
                        if (data.water.isNotEmpty()) append("• ${data.water.size} water logs\n")
                        if (data.meals.isNotEmpty()) append("• ${data.meals.size} meals\n")
                        if (data.vitals.isNotEmpty()) append("• ${data.vitals.size} vital readings\n")
                        append("\nDuplicates already in Kairo will be skipped automatically.")
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.commitSamsungImport(data)
                    samsungPreview = null
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { samsungPreview = null }) { Text("Cancel") }
            },
        )
    }
}

private fun categoryIcon(cat: HealthSyncCategory): ImageVector = when (cat) {
    HealthSyncCategory.WEIGHT -> Icons.Rounded.MonitorWeight
    HealthSyncCategory.WATER -> Icons.Rounded.WaterDrop
    HealthSyncCategory.MEALS -> Icons.Rounded.Restaurant
    HealthSyncCategory.BLOOD_PRESSURE -> Icons.Rounded.MonitorHeart
    HealthSyncCategory.GLUCOSE -> Icons.Rounded.Bloodtype
    HealthSyncCategory.HEART_RATE -> Icons.Rounded.Favorite
    HealthSyncCategory.VITALS -> Icons.Rounded.Thermostat
}

private fun categoryTint(cat: HealthSyncCategory): Color = when (cat) {
    HealthSyncCategory.WEIGHT -> Brand.Mint
    HealthSyncCategory.WATER -> Brand.Sky
    HealthSyncCategory.MEALS -> Brand.Amber
    HealthSyncCategory.BLOOD_PRESSURE -> Brand.Rose
    HealthSyncCategory.GLUCOSE -> Brand.Coral
    HealthSyncCategory.HEART_RATE -> Brand.Teal
    HealthSyncCategory.VITALS -> Brand.Lilac
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
        )
        SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 4.dp), content = content)
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String?,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)?,
) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.titleSmall) },
        supportingContent = if (subtitle != null) { { Text(subtitle, style = MaterialTheme.typography.bodySmall) } } else null,
        leadingContent = { IconBadge(icon, tint, size = 38.dp) },
        trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    )
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.titleSmall) },
        supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodySmall) },
        leadingContent = { IconBadge(icon, tint, size = 38.dp) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable { onChange(!checked) },
    )
}
