package com.sano.fasting.ui

import android.app.Activity
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.fast.FastingCheckDialog
import com.sano.fasting.ui.more.EmergencyScreen
import com.sano.fasting.ui.more.MoreScreen
import com.sano.fasting.ui.share.ShareScreen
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorHeart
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
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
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
import com.sano.fasting.ui.components.KairoBrandCrest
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
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Sano
import com.sano.fasting.ui.theme.SanoTheme

private data class Tab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val tabs = listOf(
    Tab("today", "Today", Icons.Outlined.Home, Icons.Rounded.Home),
    Tab("meds", "Medicines", Icons.Outlined.Medication, Icons.Rounded.Medication),
    Tab("health", "Health", Icons.Outlined.MonitorHeart, Icons.Rounded.MonitorHeart),
    Tab("more", "More", Icons.Rounded.Menu, Icons.Rounded.Menu),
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
    var showSplash by rememberSaveable { mutableStateOf(pendingAction == null && !locked) }
    LaunchedEffect(showSplash, locked) {
        if (locked) {
            showSplash = false
        } else if (showSplash) {
            delay(740L)
            showSplash = false
        }
    }
    LaunchedEffect(s.autoCheckUpdates, s.updateSourceUrl) {
        if (s.autoCheckUpdates) vm.checkForUpdates(manual = false)
    }

    SanoTheme(mode = s.themeMode, dynamic = s.dynamicColor, simple = s.simpleMode) {
        val dark = if (overlay || showSplash) true else when (s.themeMode) {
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
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            KairoAtmosphereBackdrop(
                accentPrimary = Sano.extras.auraPrimary,
                accentSecondary = Sano.extras.auraAccent,
                intensity = if (Sano.extras.isDark) 0.9f else 0.7f,
            )
            if (!s.onboardingDone) OnboardingScreen(vm, s)
            else MainScaffold(vm, s, pendingAction, consumeAction, onOverlay = { overlay = it })
            val fastingCheck by vm.fastingCheck.collectAsStateWithLifecycle()
            if (fastingCheck != null && !locked) FastingCheckDialog(vm::answerFastingCheck)
            AnimatedVisibility(visible = locked, enter = fadeIn(tween(150)), exit = fadeOut(tween(300))) {
                LockScreen(onUnlock)
            }
            AnimatedVisibility(
                visible = showSplash && !locked,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(220)) + scaleOut(targetScale = 1.03f, animationSpec = tween(220)),
            ) {
                KairoSplashOverlay()
            }
        }
    }
}

@Composable
private fun KairoSplashOverlay() {
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { armed = true }
    val scale by animateFloatAsState(
        targetValue = if (armed) 1f else 0.78f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "splashCrestScale",
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (armed) 1f else 0f,
        animationSpec = tween(durationMillis = 360, delayMillis = 120, easing = FastOutSlowInEasing),
        label = "splashTextAlpha",
    )
    val ringScale by animateFloatAsState(
        targetValue = if (armed) 1.55f else 0.72f,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "splashRingScale",
    )
    val ringAlpha by animateFloatAsState(
        targetValue = if (armed) 0f else 0.42f,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "splashRingAlpha",
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF13221D), Color(0xFF0A110F)))),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(132.dp)
                .graphicsLayer {
                    scaleX = ringScale
                    scaleY = ringScale
                    alpha = ringAlpha
                }
                .clip(CircleShape)
                .border(2.dp, Brand.Mint, CircleShape),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) {
                KairoBrandCrest(size = 96.dp, animated = true)
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "VITASYNC",
                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 5.sp),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.graphicsLayer { alpha = textAlpha },
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "YOUR HEALTH RHYTHM",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                color = Brand.MintSoft,
                modifier = Modifier.graphicsLayer { alpha = textAlpha },
            )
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

    fun page(r: String) = nav.navigate(r) { launchSingleTop = true }
    val back: () -> Unit = { nav.popBackStack() }

    LaunchedEffect(Unit) { vm.events.collect { m ->
        val result = snackbar.showSnackbar(m.text, actionLabel = if (m.undo != null) "Undo" else null,
            duration = if (m.undo != null) SnackbarDuration.Long else SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) m.undo?.invoke()
    }  }
    LifecycleResumeEffect(Unit) {
        vm.autoSyncOnResumeIfNeeded()
        vm.refreshSteps()
        vm.resumeUpdateInstallIfPermitted()
        onPauseOrDispose { }
    }
    LaunchedEffect(pendingAction) {
        when (pendingAction) {
            MainActivity.ACTION_LOG_MEAL -> { page("journal"); sheetRequest = SheetRequest.MEAL }
            MainActivity.ACTION_LOG_WEIGHT -> { page("body"); sheetRequest = SheetRequest.WEIGHT }
            MainActivity.ACTION_TOGGLE_FAST -> { page("fast"); vm.toggleFast() }
            MainActivity.ACTION_ADD_WATER -> { vm.addWater(); vm.toast("Water added") }
            MainActivity.ACTION_OPEN_HEALTH -> go("health")
            MainActivity.ACTION_OPEN_MEDS -> { medsSection = 0; go("meds") }
            MainActivity.ACTION_HEALTH_RATIONALE,
            MainActivity.ACTION_VIEW_HEALTH_USAGE -> nav.navigate("connected_health") { launchSingleTop = true }
        }
        if (pendingAction != null) consumeAction()
    }

    Box(Modifier.fillMaxSize()) {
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
                    openMeds = { sec -> medsSection = sec; go("meds") },
                    openVital = { nav.navigate("health/vital/${it.key}") },
                    openBody = { page("body") },
                    openFasting = { page("fast") },
                    openCycle = { page("health/cycle") },
                    openShare = { page("share") },
                    openEmergency = { page("emergency") },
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
                WithBack(back) { FastScreen(
                    vm, s, openSettings = { nav.navigate("settings") }, openJournal = { nav.navigate("journal") }, openBody = { page("body") },
                ) }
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
                WithBack(back) { BodyScreen(vm, s, sheetRequest = sheetRequest, onSheetHandled = { sheetRequest = null }, openSettings = { nav.navigate("settings") }) }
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
            composable("insights") { WithBack(back) { InsightsScreen(vm, s, openSettings = { nav.navigate("settings") }) } }
            composable("more") { MoreScreen(vm, s, open = { page(it) }, openSetup = openSetup) }
            composable("emergency") { WithBack(back) { EmergencyScreen(vm, s) } }
            composable("share") { WithBack(back) { ShareScreen(vm, s) } }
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

/** Adds a back button to screens opened from More that have none of their own. */
@Composable
private fun WithBack(onBack: () -> Unit, content: @Composable () -> Unit) = Column(Modifier.fillMaxSize()) {
    SanoIconWell(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack, modifier = Modifier.padding(start = 12.dp, top = 4.dp))
    Box(Modifier.weight(1f)) { content() }
}

/** Bottom bar. It grows with the text size instead of cutting labels off. */
@Composable
private fun KairoNavDock(tabs: List<Tab>, currentRoute: String, onSelect: (String) -> Unit) {
    // Four words have to share the width, so labels stop growing at the largest size where "Medicines" still fits.
    val largest = with(LocalDensity.current) { 16.5.dp.toSp() }
    val labelStyle = MaterialTheme.typography.labelMedium.let { if (it.fontSize.value > largest.value) it.copy(fontSize = largest) else it }
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)) {
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 6.dp, vertical = 6.dp).selectableGroup()) {
            tabs.forEach { tab ->
                val selected = tab.route == currentRoute
                val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Column(
                    Modifier.weight(1f).heightIn(min = 60.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                        .selectable(selected, role = Role.Tab) { onSelect(tab.route) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(if (selected) tab.selectedIcon else tab.icon, null, tint = color, modifier = Modifier.size(26.dp))
                    Text(tab.label, color = color, style = labelStyle, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
                }
            }
        }
    }
}
