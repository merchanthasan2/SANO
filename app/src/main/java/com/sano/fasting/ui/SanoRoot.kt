package com.sano.fasting.ui

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sano.fasting.MainActivity
import com.sano.fasting.data.ThemeMode
import com.sano.fasting.data.UserSettings
import android.net.Uri
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.body.BodyScreen
import com.sano.fasting.ui.health.ConnectedHealthScreen
import com.sano.fasting.ui.health.CycleScreen
import com.sano.fasting.ui.health.HealthScreen
import com.sano.fasting.ui.health.HealthSheet
import com.sano.fasting.ui.health.LabDetailScreen
import com.sano.fasting.ui.health.PanelDetailScreen
import com.sano.fasting.ui.health.ReportDetailScreen
import com.sano.fasting.ui.health.VitalDetailScreen
import com.sano.fasting.ui.fast.FastScreen
import com.sano.fasting.ui.home.HomeScreen
import com.sano.fasting.ui.insights.InsightsScreen
import com.sano.fasting.ui.journal.JournalScreen
import com.sano.fasting.ui.lock.LockScreen
import com.sano.fasting.ui.meds.MedsScreen
import com.sano.fasting.ui.onboarding.OnboardingScreen
import com.sano.fasting.ui.settings.SettingsScreen
import com.sano.fasting.ui.theme.SanoTheme
import com.sano.fasting.ui.setup.HealthSetupScreen
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.saveable.rememberSaveable

private data class Tab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val tabs = listOf(
    Tab("today", "Today", Icons.Outlined.Home, Icons.Rounded.Home),
    Tab("meds", "Meds", Icons.Outlined.Medication, Icons.Rounded.Medication),
    Tab("health", "Health", Icons.Outlined.MonitorHeart, Icons.Rounded.MonitorHeart),
    Tab("body", "Body", Icons.Outlined.MonitorWeight, Icons.Rounded.MonitorWeight),
    Tab("insights", "Insights", Icons.Outlined.Insights, Icons.Rounded.Insights),
)

/** Requests that a screen opens one of its sheets (from shortcuts or notifications). */
enum class SheetRequest { MEAL, WEIGHT }

@Composable
fun SanoRoot(
    vm: SanoViewModel,
    locked: Boolean,
    onUnlock: () -> Unit,
    pendingAction: String?,
    consumeAction: () -> Unit,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    var overlay by rememberSaveable { mutableStateOf(false) }
    SanoTheme(mode = s.themeMode, dynamic = s.dynamicColor) {
        val dark = if (overlay) true else when (s.themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
        val view = LocalView.current
        if (!view.isInEditMode) SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
        Box(Modifier.fillMaxSize()) {
            if (!s.onboardingDone) OnboardingScreen(vm, s)
            else MainScaffold(vm, s, pendingAction, consumeAction, onOverlay = { overlay = it })
            AnimatedVisibility(visible = locked, enter = fadeIn(tween(150)), exit = fadeOut(tween(300))) {
                LockScreen(onUnlock)
            }
        }
    }
}

@Composable
private fun MainScaffold(vm: SanoViewModel, s: UserSettings, pendingAction: String?, consumeAction: () -> Unit, onOverlay: (Boolean) -> Unit) {
    // The health profile wizard opens by itself once, unless the app was opened from a notification or shortcut.
    var showSetup by rememberSaveable { mutableStateOf(!s.healthSetupDone && pendingAction == null) }
    LaunchedEffect(showSetup) { onOverlay(showSetup) }
    val openSetup = { showSetup = true }
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    var sheetRequest by remember { mutableStateOf<SheetRequest?>(null) }
    var healthRequest by remember { mutableStateOf<HealthSheet?>(null) }
    var medsSection by remember { mutableIntStateOf(0) }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    fun go(r: String) = nav.navigate(r) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    LaunchedEffect(Unit) { vm.events.collect { snackbar.showSnackbar(it) } }
    LifecycleResumeEffect(Unit) {
        vm.autoSyncOnResumeIfNeeded()
        onPauseOrDispose { }
    }
    LaunchedEffect(pendingAction) {
        when (pendingAction) {
            MainActivity.ACTION_LOG_MEAL -> { go("journal"); sheetRequest = SheetRequest.MEAL }
            MainActivity.ACTION_LOG_WEIGHT -> { go("body"); sheetRequest = SheetRequest.WEIGHT }
            MainActivity.ACTION_TOGGLE_FAST -> { go("fast"); vm.toggleFast() }
            MainActivity.ACTION_ADD_WATER -> { vm.addWater(); vm.toast("Water added 💧") }
            MainActivity.ACTION_OPEN_HEALTH -> go("health")
            MainActivity.ACTION_OPEN_MEDS -> { medsSection = 0; go("meds") }
            MainActivity.ACTION_HEALTH_RATIONALE,
            MainActivity.ACTION_VIEW_HEALTH_USAGE -> nav.navigate("connected_health") { launchSingleTop = true }
        }
        if (pendingAction != null) consumeAction()
    }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (route == null || tabs.any { it.route == route }) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
                    tabs.forEach { tab ->
                        val selected = route == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { go(tab.route) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = "today", modifier = Modifier.padding(padding)) {
            composable("today") {
                HomeScreen(
                    vm = vm,
                    s = s,
                    openSettings = { nav.navigate("settings") },
                    openMeds = { sec -> medsSection = sec; go("meds") },
                    openHealth = { go("health") },
                    openVital = { nav.navigate("health/vital/${it.key}") },
                    openBody = { go("body") },
                    openJournal = { nav.navigate("journal") },
                    openConnectedHealth = { nav.navigate("connected_health") },
                    openSetup = openSetup,
                    openFasting = { nav.navigate("fast") },
                    openCycle = { nav.navigate("health/cycle") },
                )
            }
            composable("meds") {
                MedsScreen(
                    vm = vm,
                    s = s,
                    openSettings = { nav.navigate("settings") },
                    initialSection = medsSection,
                    onSectionConsumed = { medsSection = 0 },
                )
            }
            composable("fast") {
                FastScreen(
                    vm, s, openSettings = { nav.navigate("settings") }, openJournal = { nav.navigate("journal") }, openBody = { go("body") },
                    openHealth = { go("health") }, openSetup = openSetup,
                )
            }
            composable("journal") {
                JournalScreen(
                    vm, s,
                    sheetRequest = sheetRequest,
                    onSheetHandled = { sheetRequest = null },
                    openSettings = { nav.navigate("settings") },
                    onBack = { nav.popBackStack() },
                )
            }
            composable("body") {
                BodyScreen(vm, s, sheetRequest = sheetRequest, onSheetHandled = { sheetRequest = null }, openSettings = { nav.navigate("settings") })
            }
            composable("health") {
                HealthScreen(
                    vm, s, openSettings = { nav.navigate("settings") },
                    openVital = { nav.navigate("health/vital/${it.key}") },
                    openLab = { nav.navigate("health/lab/${Uri.encode(it)}") },
                    openPanel = { g -> nav.navigate("health/panel/${g.name}") },
                    openCycle = { nav.navigate("health/cycle") },
                    openFasting = { nav.navigate("fast") },
                    openReport = { nav.navigate("health/report/$it") },
                    request = healthRequest, onRequestHandled = { healthRequest = null },
                    openSetup = openSetup,
                    openConnectedHealth = { nav.navigate("connected_health") },
                )
            }
            composable("health/cycle") {
                CycleScreen(vm, s, onBack = { nav.popBackStack() })
            }
            composable("health/panel/{group}") { entry ->
                val raw = entry.arguments?.getString("group")
                val group = raw?.let { runCatching { LabGroup.valueOf(it) }.getOrNull() } ?: LabGroup.THYROID
                PanelDetailScreen(
                    vm = vm,
                    s = s,
                    group = group,
                    onBack = { nav.popBackStack() },
                    openLab = { nav.navigate("health/lab/${Uri.encode(it)}") },
                )
            }
            composable("connected_health") {
                ConnectedHealthScreen(vm, s, onBack = { nav.popBackStack() })
            }
            composable("health/vital/{type}") { entry ->
                val type = VitalType.of(entry.arguments?.getString("type"))
                if (type != null) VitalDetailScreen(vm, s, type, onBack = { nav.popBackStack() })
            }
            composable("health/lab/{key}") { entry ->
                val key = entry.arguments?.getString("key")?.let { Uri.decode(it) } ?: ""
                LabDetailScreen(vm, key, onBack = { nav.popBackStack() }, openReport = { nav.navigate("health/report/$it") })
            }
            composable("health/report/{id}") { entry ->
                val id = entry.arguments?.getString("id")?.toLongOrNull() ?: -1L
                ReportDetailScreen(vm, id, onBack = { nav.popBackStack() }, openLab = { nav.navigate("health/lab/${Uri.encode(it)}") })
            }
            composable("insights") { InsightsScreen(vm, s, openSettings = { nav.navigate("settings") }) }
            composable("settings") {
                SettingsScreen(
                    vm, s,
                    onBack = { nav.popBackStack() },
                    openSetup = openSetup,
                    openConnectedHealth = { nav.navigate("connected_health") },
                    openReminders = { medsSection = 1; nav.popBackStack(); go("meds") },
                )
            }
        }
    }
    AnimatedVisibility(
        visible = showSetup,
        enter = slideInVertically { it / 4 } + fadeIn(tween(250)),
        exit = slideOutVertically { it / 4 } + fadeOut(tween(200)),
    ) {
        HealthSetupScreen(vm, s, onClose = { showSetup = false })
    }
    }
}
