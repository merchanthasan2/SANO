package com.sano.fasting.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BreakfastDining
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.sano.fasting.domain.BadgeIcon
import com.sano.fasting.domain.StageKind
import com.sano.fasting.ui.theme.Brand

object Visuals {
    fun stageIcon(kind: StageKind): ImageVector = when (kind) {
        StageKind.SUGAR_RISE -> Icons.AutoMirrored.Rounded.TrendingUp
        StageKind.SUGAR_FALL -> Icons.AutoMirrored.Rounded.TrendingDown
        StageKind.GLYCOGEN -> Icons.Rounded.BatteryChargingFull
        StageKind.FAT_BURN -> Icons.Rounded.LocalFireDepartment
        StageKind.KETOSIS -> Icons.Rounded.Bolt
        StageKind.AUTOPHAGY -> Icons.Rounded.Autorenew
        StageKind.GROWTH_HORMONE -> Icons.Rounded.FitnessCenter
        StageKind.DEEP_RENEWAL -> Icons.Rounded.Spa
    }

    fun stageColor(kind: StageKind): Color = when (kind) {
        StageKind.SUGAR_RISE -> Brand.Rose
        StageKind.SUGAR_FALL -> Brand.Amber
        StageKind.GLYCOGEN -> Brand.Sky
        StageKind.FAT_BURN -> Brand.Coral
        StageKind.KETOSIS -> Brand.Mint
        StageKind.AUTOPHAGY -> Brand.Lilac
        StageKind.GROWTH_HORMONE -> Brand.Teal
        StageKind.DEEP_RENEWAL -> Brand.Lime
    }

    fun badgeIcon(icon: BadgeIcon): ImageVector = when (icon) {
        BadgeIcon.FIRST -> Icons.Rounded.Flag
        BadgeIcon.FLAME -> Icons.Rounded.LocalFireDepartment
        BadgeIcon.TROPHY -> Icons.Rounded.EmojiEvents
        BadgeIcon.CLOCK -> Icons.Rounded.Schedule
        BadgeIcon.MOON -> Icons.Rounded.NightsStay
        BadgeIcon.STAR -> Icons.Rounded.Star
        BadgeIcon.SCALE -> Icons.Rounded.MonitorWeight
        BadgeIcon.TARGET -> Icons.Rounded.TrackChanges
        BadgeIcon.DROP -> Icons.Rounded.WaterDrop
        BadgeIcon.BOLT -> Icons.Rounded.Bolt
    }

    fun badgeColor(icon: BadgeIcon): Color = when (icon) {
        BadgeIcon.FIRST -> Brand.Mint
        BadgeIcon.FLAME -> Brand.Coral
        BadgeIcon.TROPHY -> Brand.Amber
        BadgeIcon.CLOCK -> Brand.Sky
        BadgeIcon.MOON -> Brand.Lilac
        BadgeIcon.STAR -> Brand.Amber
        BadgeIcon.SCALE -> Brand.Teal
        BadgeIcon.TARGET -> Brand.Rose
        BadgeIcon.DROP -> Brand.Sky
        BadgeIcon.BOLT -> Brand.Lime
    }

    val mealTypes = listOf("Breakfast", "Lunch", "Dinner", "Snack")

    fun mealIcon(type: String): ImageVector = when (type) {
        "Breakfast" -> Icons.Rounded.BreakfastDining
        "Lunch" -> Icons.Rounded.LunchDining
        "Dinner" -> Icons.Rounded.DinnerDining
        else -> Icons.Rounded.Cookie
    }

    fun mealColor(type: String): Color = when (type) {
        "Breakfast" -> Brand.Amber
        "Lunch" -> Brand.Mint
        "Dinner" -> Brand.Lilac
        else -> Brand.Rose
    }

    val moodLabels = listOf("Tough", "Meh", "Okay", "Good", "Amazing")
    val qualityLabels = listOf("Nourishing", "Balanced", "Indulgent")

    fun moodColor(index: Int): Color = when (index.coerceIn(0, 4)) {
        0 -> Brand.Coral
        1 -> Brand.Amber
        2 -> Brand.Sky
        3 -> Brand.Teal
        else -> Brand.Mint
    }

    fun qualityColor(quality: Int): Color = when (quality.coerceIn(1, 3)) {
        1 -> Brand.Mint
        2 -> Brand.Sky
        else -> Brand.Amber
    }
}
