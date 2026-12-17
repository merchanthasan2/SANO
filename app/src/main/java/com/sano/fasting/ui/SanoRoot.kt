package com.sano.fasting.ui

import android.app.Activity
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import android.net.Uri
import com.sano.fasting.MainActivity
import com.sano.fasting.data.ThemeMode
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.body.BodyScreen
import com.sano.fasting.ui.components.KairoAtmosphereBackdrop
import com.sano.fasting.ui.fast.FastScreen
import com.sano.fasting.ui.health.ConnectedHealthScreen
import com.sano.fasting.ui.health.CycleScreen
import com.sano.fasting.ui.health.HealthScreen
import com.sano.fasting.ui.health.HealthSheet
import com.sano.fasting.ui.health.LabDetailScreen
import com.sano.fasting.ui.health.PanelDetailScreen
import com.sano.fasting.ui.health.ReportDetailScreen
import com.sano.fasting.ui.health.VitalDetailScreen
import com.sano.fasting.ui.home.HomeScreen
import com.sano.fasting.ui.insights.InsightsScreen
import com.sano.fasting.ui.journal.JournalScreen
import com.sano.fasting.ui.lock.LockScreen
import com.sano.fasting.ui.meds.MedsScreen
import com.sano.fasting.ui.onboarding.OnboardingScreen
import com.sano.fasting.ui.settings.SettingsScreen
import com.sano.fasting.ui.setup.HealthSetupScreen
import com.sano.fasting.ui.theme.Sano
import com.sano.fasting.ui.theme.SanoTheme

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
private fun KairoNavDock(
    tabs: List<Tab>,
    currentRoute: String,
    onSelect: (String) -> Unit,
) {
    val activeIdx = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val haptic = LocalHapticFeedback.current
    val dockShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val extras = Sano.extras
    val rimBrush = Brush.verticalGradient(
        listOf(extras.cardRimTop, Color.Transparent),
    )

    Box(
        Modifier
            .fillMaxWidth()
            .shadow(14.dp, dockShape, ambientColor = Color.Black.copy(alpha = 0.25f))
            .clip(dockShape)
            .background(
                if (extras.isDark) Color(0xF0101614) else Color(0xF7FFFFFF),
                dockShape,
            )
            .border(0.9.dp, rimBrush, dockShape)
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(58.dp)) {
            val slotW = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotW * activeIdx,
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
                label = "dockPill",
            )
            Box(
                Modifier
                    .offset(x = indicatorOffset + (slotW - 64.dp) / 2f)
                    .width(64.dp)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = if (extras.isDark) 0.20f else 0.12f),
                        RoundedCornerShape(18.dp),
                    )
                    .border(
                        0.8.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = if (extras.isDark) 0.42f else 0.25f),
                        RoundedCornerShape(18.dp),
                    ),
            )
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEachIndexed { idx, tab ->
                    val selected = idx == activeIdx
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        label = "tabScale$idx",
                    )
                    val color by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(180),
                        label = "tabColor$idx",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(tab.route)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.icon,
                            contentDescription = tab.label,
                            tint = color,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else color,
                            maxLines = 1,
                        )
                    }
                }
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
            MainActivity.ACTION_ADD_WATER -> { vm.addWater(); vm.toast("Water added") }
            MainActivity.ACTION_OPEN_HEALTH -> go("health")
            MainActivity.ACTION_OPEN_MEDS -> { medsSection = 0; go("meds") }
            MainActivity.ACTION_HEALTH_RATIONALE,
            MainActivity.ACTION_VIEW_HEALTH_USAGE -> nav.navigate("connected_health") { launchSingleTop = true }
        }
        if (pendingAction != null) consumeAction()
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        KairoAtmosphereBackdrop(
            accentPrimary = Sano.extras.auraPrimary,
            accentSecondary = Sano.extras.auraAccent,
            intensity = if (Sano.extras.isDark) 0.9f else 0.7f,
        )
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(snackbar) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(16.dp),
                        containerColor = if (Sano.extras.isDark) Color(0xFF1A2522) else Color(0xFF13221D),
                        contentColor = Color.White,
                        actionColor = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            bottomBar = {
                if (route == null || tabs.any { it.route == route }) {
                    KairoNavDock(
                        tabs = tabs,
                        currentRoute = route ?: "today",
                        onSelect = { go(it) },
                    )
                }
            },
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = "today",
                modifier = Modifier.padding(padding),
                enterTransition = {
                    val toTab = tabs.any { it.route == targetState.destination.route }
                    val fromTab = tabs.any { it.route == initialState.destination.route }
                    if (toTab && fromTab) {
                        fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                            scaleIn(initialScale = 0.97f, animationSpec = tween(220, easing = FastOutSlowInEasing))
                    } else {
                        slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 5 } +
                            fadeIn(tween(220))
                    }
                },
                exitTransition = {
                    val toTab = tabs.any { it.route == targetState.destination.route }
                    val fromTab = tabs.any { it.route == initialState.destination.route }
                    if (toTab && fromTab) {
                        fadeOut(tween(170))
                    } else {
                        slideOutHorizontally(tween(220)) { -it / 8 } + fadeOut(tween(170))
                    }
                },
                popEnterTransition = {
                    slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 6 } +
                        fadeIn(tween(220))
                },
                popExitTransition = {
                    slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(180))
                },
            ) {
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

@Composable
private fun KairoNavDock(
    tabs: List<Tab>,
    currentRoute: String,
    onSelect: (String) -> Unit,
) {
    val activeIdx = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val haptic = LocalHapticFeedback.current
    val dockShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val extras = Sano.extras
    val rimBrush = Brush.verticalGradient(
        listOf(extras.cardRimTop, Color.Transparent),
    )

    Box(
        Modifier
            .fillMaxWidth()
            .shadow(14.dp, dockShape, ambientColor = Color.Black.copy(alpha = 0.25f))
            .clip(dockShape)
            .background(
                if (extras.isDark) Color(0xF0101614) else Color(0xF7FFFFFF),
                dockShape,
            )
            .border(0.9.dp, rimBrush, dockShape)
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(58.dp)) {
            val slotW = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotW * activeIdx,
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
                label = "dockPill",
            )
            Box(
                Modifier
                    .offset(x = indicatorOffset + (slotW - 64.dp) / 2f)
                    .width(64.dp)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = if (extras.isDark) 0.20f else 0.12f),
                        RoundedCornerShape(18.dp),
                    )
                    .border(
                        0.8.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = if (extras.isDark) 0.42f else 0.25f),
                        RoundedCornerShape(18.dp),
                    ),
            )
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEachIndexed { idx, tab ->
                    val selected = idx == activeIdx
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        label = "tabScale$idx",
                    )
                    val color by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(180),
                        label = "tabColor$idx",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(tab.route)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.icon,
                            contentDescription = tab.label,
                            tint = color,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else color,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
