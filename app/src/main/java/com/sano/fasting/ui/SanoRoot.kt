package com.sano.fasting.ui

import android.app.Activity
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sano.fasting.MainActivity
import com.sano.fasting.data.ThemeMode
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.CareTopic
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.body.BodyScreen
import com.sano.fasting.ui.care.CareScreen
import com.sano.fasting.ui.care.SummaryScreen
import com.sano.fasting.ui.components.PageTop
import com.sano.fasting.ui.components.VitaGlyph
import com.sano.fasting.ui.components.VitaIcon
import com.sano.fasting.ui.fast.FastScreen
import com.sano.fasting.ui.fast.FastingCheckDialog
import com.sano.fasting.ui.health.ConnectedHealthScreen
import com.sano.fasting.ui.health.CycleScreen
import com.sano.fasting.ui.health.HealthScreen
import com.sano.fasting.ui.health.HealthSheet
import com.sano.fasting.ui.health.LabDetailScreen
import com.sano.fasting.ui.health.PanelDetailScreen
import com.sano.fasting.ui.health.ReportDetailScreen
import com.sano.fasting.ui.health.VitalDetailScreen
import com.sano.fasting.ui.home.HomeScreen
import com.sano.fasting.ui.home.Sky
import com.sano.fasting.ui.insights.InsightsScreen
import com.sano.fasting.ui.journal.JournalScreen
import com.sano.fasting.ui.lock.LockScreen
import com.sano.fasting.ui.meds.MedsScreen
import com.sano.fasting.ui.more.EmergencyScreen
import com.sano.fasting.ui.more.MoreScreen
import com.sano.fasting.ui.settings.SettingsScreen
import com.sano.fasting.ui.setup.ProfileWizard
import com.sano.fasting.ui.setup.TrackingScreen
import com.sano.fasting.ui.share.ShareScreen
import com.sano.fasting.ui.theme.Hue
import com.sano.fasting.ui.theme.Sano
import com.sano.fasting.ui.theme.SanoTheme

private data class Tab(val route: String, val label: String, val hue: Hue)

private val tabs = listOf(Tab("today", "Today", Hue.MEDICINES), Tab("meds", "Medicines", Hue.MEDICINES), Tab("health", "Health", Hue.HEART), Tab("more", "More", Hue.LABS))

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
    /** True while the top of the screen is a dark picture, so the clock stays readable. */
    var darkTop by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(s.autoCheckUpdates, s.updateSourceUrl) {
        if (s.autoCheckUpdates) vm.checkForUpdates(manual = false)
    }

    SanoTheme(mode = s.themeMode, simple = s.simpleMode) {
        val dark = when (s.themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
        val view = LocalView.current
        if (!view.isInEditMode) SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark && !darkTop
                isAppearanceLightNavigationBars = !dark
            }
        }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (!s.onboardingDone) ProfileWizard(vm, s, onClose = null)
            else MainScaffold(vm, s, pendingAction, consumeAction, onDarkTop = { darkTop = it })
            val fastingCheck by vm.fastingCheck.collectAsStateWithLifecycle()
            if (fastingCheck != null && !locked) FastingCheckDialog(vm::answerFastingCheck)
            AnimatedVisibility(visible = locked, enter = fadeIn(tween(150)), exit = fadeOut(tween(300))) {
                LockScreen(onUnlock)
            }
        }
    }
}

@Composable
private fun MainScaffold(vm: SanoViewModel, s: UserSettings, pendingAction: String?, consumeAction: () -> Unit, onDarkTop: (Boolean) -> Unit) {
    var showProfile by rememberSaveable { mutableStateOf(false) }
    val openProfile = { showProfile = true }
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    var sheetRequest by remember { mutableStateOf<SheetRequest?>(null) }
    var healthRequest by remember { mutableStateOf<HealthSheet?>(null) }
    var medsSection by remember { mutableIntStateOf(0) }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    val hour = java.time.LocalTime.now().hour
    LaunchedEffect(route, showProfile, hour) { onDarkTop(!showProfile && (route == null || route == "today") && Sky.at(hour * 60) == Sky.NIGHT) }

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
            MainActivity.ACTION_OPEN_SUMMARY -> page("summary")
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
                        shape = RoundedCornerShape(24.dp),
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        actionColor = if (Sano.extras.isDark) Hue.MEDICINES.light.ink else Hue.MEDICINES.light.fill,
                    )
                }
            },
            bottomBar = {
                if (route == null || tabs.any { it.route == route }) {
                    BottomBar(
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
                modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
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
                    openProfile = openProfile,
                    openSleep = { page("health/sleep") },
                    openInsights = { page("insights") },
                )
            }
            screen("meds") {
                MedsScreen(
                    vm = vm,
                    s = s,
                    initialSection = medsSection,
                    onSectionConsumed = { medsSection = 0 },
                )
            }
            screen("fast") {
                WithBack(back, "Fasting") { FastScreen(
                    vm, s, openJournal = { nav.navigate("journal") }, openBody = { page("body") },
                ) }
            }
            screen("journal") {
                WithBack(back, "Meals and daily log") { JournalScreen(
                    vm, s,
                    sheetRequest = sheetRequest,
                    onSheetHandled = { sheetRequest = null },
                ) }
            }
            screen("body") {
                WithBack(back, "Weight") { BodyScreen(vm, s, sheetRequest = sheetRequest, onSheetHandled = { sheetRequest = null }) }
            }
            screen("health") {
                HealthScreen(
                    vm, s,
                    openVital = { nav.navigate("health/vital/${it.key}") },
                    openLab = { nav.navigate("health/lab/${Uri.encode(it)}") },
                    openPanel = { g -> nav.navigate("health/panel/${g.name}") },
                    openCycle = { nav.navigate("health/cycle") },
                    openFasting = { nav.navigate("fast") },
                    openReport = { nav.navigate("health/report/$it") },
                    request = healthRequest, onRequestHandled = { healthRequest = null },
                    openSetup = { page("tracking") },
                    openConnectedHealth = { nav.navigate("connected_health") },
                    openCare = { page("care/${it.key}") },
                    openSleep = { page("health/sleep") },
                    openInsights = { page("insights") },
                    openLabTimeline = { page("insights/labs") },
                )
            }
            screen("health/cycle") {
                CycleScreen(vm, s, onBack = { nav.popBackStack() })
            }
            screen("health/panel/{group}") { entry ->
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
            screen("connected_health") {
                ConnectedHealthScreen(vm, s, onBack = { nav.popBackStack() })
            }
            screen("health/vital/{type}") { entry ->
                val type = VitalType.of(entry.arguments?.getString("type"))
                if (type != null) VitalDetailScreen(vm, s, type, onBack = { nav.popBackStack() })
            }
            screen("health/lab/{key}") { entry ->
                val key = entry.arguments?.getString("key")?.let { Uri.decode(it) } ?: ""
                LabDetailScreen(vm, key, onBack = { nav.popBackStack() }, openReport = { nav.navigate("health/report/$it") })
            }
            screen("health/report/{id}") { entry ->
                val id = entry.arguments?.getString("id")?.toLongOrNull() ?: -1L
                ReportDetailScreen(vm, id, onBack = { nav.popBackStack() }, openLab = { nav.navigate("health/lab/${Uri.encode(it)}") })
            }
            screen("insights") {
                WithBack(back, "Insights") {
                    InsightsScreen(
                        vm, s, openVital = { nav.navigate("health/vital/${it.key}") },
                        openSleep = { page("health/sleep") }, openLabs = { page("insights/labs") },
                        openSettings = { page("settings/insights") }, openWeight = { page("body") },
                    )
                }
            }
            screen("insights/labs") { WithBack(back, "Lab results over time") { com.sano.fasting.ui.insights.LabTimelineScreen(vm, openLab = { nav.navigate("health/lab/${Uri.encode(it)}") }) } }
            screen("settings/insights") { WithBack(back, "Insights & analytics") { com.sano.fasting.ui.settings.InsightsSettingsScreen(vm, s) } }
            screen("health/sleep") { com.sano.fasting.ui.sleep.SleepScreen(vm, s, onBack = { nav.popBackStack() }, openConnected = { nav.navigate("connected_health") }) }
            screen("more") { MoreScreen(vm, s, open = { page(it) }, openProfile = openProfile) }
            screen("summary") { WithBack(back, "Weekly summary") { SummaryScreen(vm, s) } }
            screen("tracking") { WithBack(back, "What I track") { TrackingScreen(vm) } }
            screen("care/{topic}") { entry ->
                val topic = CareTopic.of(entry.arguments?.getString("topic"))
                if (topic != null) WithBack(back, "") { CareScreen(vm, s, topic, openCycle = { page("health/cycle") }) }
            }
            screen("emergency") { WithBack(back, "Emergency card") { EmergencyScreen(vm, s) } }
            screen("share") { WithBack(back, "Share my progress") { ShareScreen(vm, s) } }
            screen("settings") {
                SettingsScreen(
                    vm, s,
                    onBack = { nav.popBackStack() },
                    openSetup = { page("tracking") },
                    openConnectedHealth = { nav.navigate("connected_health") },
                    openReminders = { medsSection = 1; nav.popBackStack(); go("meds") },
                    openCycle = { nav.navigate("health/cycle") },
                    openInsights = { page("settings/insights") },
                )
            }
        }
    }
    AnimatedVisibility(
        visible = showProfile,
        enter = slideInVertically { it / 4 } + fadeIn(tween(250)),
        exit = slideOutVertically { it / 4 } + fadeOut(tween(200)),
    ) {
        ProfileWizard(vm, s, onClose = { showProfile = false })
    }
    }
}

/** Every screen but Today, whose picture runs behind the status bar, starts below it. */
private fun NavGraphBuilder.screen(route: String, content: @Composable (NavBackStackEntry) -> Unit) =
    composable(route) { Box(Modifier.fillMaxSize().statusBarsPadding()) { content(it) } }

/** Adds a back button to screens opened from More that have none of their own. */
@Composable
private fun WithBack(onBack: () -> Unit, title: String, content: @Composable () -> Unit) = Column(Modifier.fillMaxSize()) {
    PageTop(title, onBack)
    Box(Modifier.weight(1f)) { content() }
}

/** Bottom bar. It grows with the text size instead of cutting labels off. */
@Composable
private fun BottomBar(tabs: List<Tab>, currentRoute: String, onSelect: (String) -> Unit) {
    // Four words have to share the width, so labels stop growing at the largest size where "Medicines" still fits.
    val largest = with(LocalDensity.current) { 16.5.dp.toSp() }
    val labelStyle = MaterialTheme.typography.labelMedium.let { if (it.fontSize.value > largest.value) it.copy(fontSize = largest) else it }
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding().padding(horizontal = 6.dp).selectableGroup()) {
        tabs.forEach { tab ->
            val selected = tab.route == currentRoute
            val icon = if (tab.route == "meds") "medicines" else tab.route
            Column(
                Modifier.weight(1f).heightIn(min = 80.dp).selectable(selected, role = Role.Tab) { onSelect(tab.route) }.padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // A tab hangs from the top edge above the open screen.
                Box(Modifier.size(36.dp, 5.dp).clip(RoundedCornerShape(bottomStart = 5.dp, bottomEnd = 5.dp)).background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent))
                Spacer(Modifier.height(9.dp))
                if (selected) VitaIcon(icon, tab.hue, size = 30.dp) else VitaGlyph(icon, MaterialTheme.colorScheme.onSurfaceVariant, size = 30.dp)
                Spacer(Modifier.height(4.dp))
                Text(tab.label, color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, style = labelStyle, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
            }
        }
    }
}
