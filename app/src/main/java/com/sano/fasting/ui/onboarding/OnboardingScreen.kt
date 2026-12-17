package com.sano.fasting.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sano.fasting.data.ThemeMode
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.notify.NotificationHelper
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.DecimalField
import com.sano.fasting.ui.components.GradientButton
import com.sano.fasting.ui.components.ProgressRing
import com.sano.fasting.ui.components.SegmentedChoice
import com.sano.fasting.ui.components.parseDecimal
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.SanoTheme
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext

private const val PAGES = 4

@Composable
fun OnboardingScreen(vm: SanoViewModel, s: UserSettings) {
    SanoTheme(mode = ThemeMode.DARK) { Content(vm, s) }
}

@Composable
private fun Content(vm: SanoViewModel, s: UserSettings) {
    val pager = rememberPagerState { PAGES }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var name by rememberSaveable { mutableStateOf(s.name) }
    var units by rememberSaveable { mutableStateOf(s.unitSystem) }
    var height by rememberSaveable { mutableStateOf("") }
    var weight by rememberSaveable { mutableStateOf("") }
    var goal by rememberSaveable { mutableStateOf("") }
    var selectedFocus by rememberSaveable {
        mutableStateOf(
            listOf(
                HealthArea.MEDICINES.key,
                HealthArea.BLOOD_PRESSURE.key,
                HealthArea.GLUCOSE.key,
                HealthArea.VITALS.key,
                HealthArea.WATER.key,
                HealthArea.WEIGHT.key,
                HealthArea.CHECKUPS.key,
            )
        )
    }
    var remindMeds by rememberSaveable { mutableStateOf(true) }
    var remindCheckups by rememberSaveable { mutableStateOf(true) }
    var remindWater by rememberSaveable { mutableStateOf(false) }
    var notifGranted by rememberSaveable { mutableStateOf(NotificationHelper.canNotify(context)) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifGranted = it }

    fun go(page: Int) = scope.launch { pager.animateScrollToPage(page) }
    BackHandler(enabled = pager.currentPage > 0) { go(pager.currentPage - 1) }

    fun finish() {
        val heightCm = parseDecimal(height)?.let { Format.lengthToCm(it, units) }
        val weightKg = parseDecimal(weight)?.let { Format.weightToKg(it, units) }
        val goalKg = parseDecimal(goal)?.let { Format.weightToKg(it, units) }
        vm.completeOnboarding(
            s.copy(
                name = name.trim(),
                unitSystem = units,
                heightCm = heightCm,
                goalWeightKg = goalKg,
                trackedAreas = selectedFocus.distinct(),
                remindMeds = remindMeds,
                remindCheckups = remindCheckups,
                remindWater = remindWater,
                waterGoalMl = if (units == UnitSystem.IMPERIAL) 2366 else s.waterGoalMl,
                glassSizeMl = if (units == UnitSystem.IMPERIAL) 237 else s.glassSizeMl,
            ),
            weightKg,
        )
    }

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Brand.ForestTile, Brand.Forest, Color(0xFF0B1714))))
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            HorizontalPager(state = pager, userScrollEnabled = false, modifier = Modifier.weight(1f)) { page ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (page) {
                        0 -> Welcome()
                        1 -> {
                            Header("Your health priorities", "Pick what you want to track. You can change or add areas anytime.")
                            val choices = listOf(
                                HealthArea.MEDICINES,
                                HealthArea.BLOOD_PRESSURE,
                                HealthArea.GLUCOSE,
                                HealthArea.VITALS,
                                HealthArea.CHECKUPS,
                                HealthArea.THYROID,
                                HealthArea.CHOLESTEROL,
                                HealthArea.WEIGHT,
                                HealthArea.WATER,
                                HealthArea.MEALS,
                            )
                            choices.chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                                    row.forEach { area ->
                                        val active = area.key in selectedFocus
                                        FocusTile(area, active, Modifier.weight(1f)) {
                                            selectedFocus = if (active && selectedFocus.size > 1) selectedFocus - area.key else if (active) selectedFocus else selectedFocus + area.key
                                        }
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        2 -> {
                            Header("About you", "Used for BMI and progress. Everything stays private on this phone.")
                            OutlinedTextField(
                                value = name, onValueChange = { name = it }, label = { Text("First name (optional)") }, singleLine = true,
                                shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(14.dp))
                            SegmentedChoice(UnitSystem.entries.toList(), units, { if (it == UnitSystem.METRIC) "Metric · kg, cm" else "Imperial · lb, in" }, { units = it })
                            Spacer(Modifier.height(14.dp))
                            DecimalField(height, { height = it }, if (units == UnitSystem.IMPERIAL) "Height (total inches)" else "Height", Modifier.fillMaxWidth(), Format.lengthUnit(units))
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                DecimalField(weight, { weight = it }, "Current weight", Modifier.weight(1f), Format.weightUnit(units))
                                DecimalField(goal, { goal = it }, "Goal weight", Modifier.weight(1f), Format.weightUnit(units))
                            }
                            val hcm = parseDecimal(height)?.let { Format.lengthToCm(it, units) }
                            val wkg = parseDecimal(weight)?.let { Format.weightToKg(it, units) }
                            if (hcm != null && wkg != null && hcm > 100) {
                                val bmi = Format.bmi(wkg, hcm)
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    "Your BMI is ${String.format(java.util.Locale.getDefault(), "%.1f", bmi)} · ${Format.bmiCategory(bmi)}",
                                    style = MaterialTheme.typography.titleSmall, color = Brand.Mint,
                                )
                            }
                        }
                        else -> {
                            Header("Stay on schedule", "Get reminders for medicines, lab tests, vitals and daily habits — daily, weekly, monthly or yearly.")
                            ToggleRow(Icons.Rounded.Medication, "Medication reminders", "Dose alerts with Taken & Skip buttons", remindMeds) { remindMeds = it }
                            ToggleRow(Icons.Rounded.EventAvailable, "Lab tests & check-up alerts", "Know when tests or annual checks are due", remindCheckups) { remindCheckups = it }
                            ToggleRow(Icons.Rounded.WaterDrop, "Hydration reminders", "Gentle water reminders during the day", remindWater) { remindWater = it }
                            Spacer(Modifier.height(16.dp))
                            if (!notifGranted && Build.VERSION.SDK_INT >= 33) {
                                FilledTonalButton(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                                    Icon(Icons.Rounded.Notifications, null); Spacer(Modifier.width(8.dp)); Text("Allow notifications")
                                }
                            } else if (notifGranted) {
                                Text("✓ Notifications allowed", color = Brand.Mint, style = MaterialTheme.typography.titleSmall)
                            }
                            Spacer(Modifier.height(20.dp))
                            Row(
                                Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0x1FFFFFFF)).padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Shield, null, tint = Brand.Mint)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    "Private by design: your data is encrypted on this phone and Sano never connects to the internet.",
                                    style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }
                }
            }
            // Footer
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    repeat(PAGES) { i ->
                        val w by animateDpAsState(if (pager.currentPage == i) 24.dp else 8.dp, label = "dot")
                        Box(Modifier.height(8.dp).width(w).clip(CircleShape).background(if (pager.currentPage == i) Brand.Mint else Color.White.copy(alpha = 0.25f)))
                    }
                }
                if (pager.currentPage in 1..2) TextButton(onClick = { go(pager.currentPage + 1) }) { Text("Skip", color = Color.White.copy(alpha = 0.7f)) }
                val last = pager.currentPage == PAGES - 1
                GradientButton(
                    when (pager.currentPage) { 0 -> "Get started"; PAGES - 1 -> "Let's go"; else -> "Next" },
                    onClick = { if (last) finish() else go(pager.currentPage + 1) },
                    icon = if (last) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                )
            }
        }
    }
}

@Composable
private fun FocusTile(area: HealthArea, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Brand.Mint.copy(alpha = 0.24f) else Color(0x19FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(area.emoji)
            Spacer(Modifier.weight(1f))
            if (selected) Icon(Icons.Rounded.Check, null, tint = Brand.Mint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(area.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1)
        Text(area.blurb, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f), maxLines = 1)
    }
}

@Composable
private fun Welcome() {
    Spacer(Modifier.height(12.dp))
    ProgressRing(0.78f, listOf(Brand.Teal, Brand.Mint, Brand.Lime), Modifier.size(168.dp), strokeWidth = 14.dp,
        trackColor = Color.White.copy(alpha = 0.1f), tickColor = Color.White.copy(alpha = 0.2f)) {
        Icon(Icons.Rounded.HealthAndSafety, null, tint = Color.White, modifier = Modifier.size(56.dp))
    }
    Spacer(Modifier.height(24.dp))
    Text("SANO", style = MaterialTheme.typography.displayMedium, color = Color.White)
    Text("YOUR HEALTH. YOUR RHYTHM.", style = MaterialTheme.typography.labelLarge, color = Brand.MintSoft)
    Spacer(Modifier.height(16.dp))
    Box(Modifier.fillMaxWidth(0.85f).height(1.dp).background(Color.White.copy(alpha = 0.18f)))
    Spacer(Modifier.height(18.dp))
    Text("Your personal health hub.", style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center)
    Spacer(Modifier.height(6.dp))
    Text(
        "Manage medications, vitals, lab tests, flexible reminders and Google / Samsung Health sync — privately on your phone.",
        style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(22.dp))
    val features = listOf(
        Icons.Rounded.Medication to "Medicines", Icons.Rounded.MonitorHeart to "Vitals", Icons.Rounded.NotificationsActive to "Reminders",
        Icons.Rounded.Science to "Lab tests", Icons.Rounded.Sync to "Health sync", Icons.Rounded.Shield to "Private",
    )
    features.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
            row.forEach { (icon, label) -> FeatureTile(icon, label, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun FeatureTile(icon: ImageVector, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Color(0x1FFFFFFF)).padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = Brand.MintSoft, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
private fun Header(title: String, subtitle: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(6.dp))
    Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.75f), modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(20.dp))
}

@Composable
private fun ToggleRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onClick: (() -> Unit)? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(18.dp)).background(Color(0x1FFFFFFF))
            .let { if (onClick != null) it.then(Modifier.clickableNoRipple(onClick)) else it }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Brand.Mint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit) = this.clickable(onClick = onClick)
