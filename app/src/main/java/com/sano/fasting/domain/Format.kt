package com.sano.fasting.domain

import com.sano.fasting.data.UnitSystem
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object Format {
    private const val KG_TO_LB = 2.2046226218
    private const val CM_PER_IN = 2.54

    fun zone(): ZoneId = ZoneId.systemDefault()

    fun weightValue(kg: Double, units: UnitSystem) = if (units == UnitSystem.IMPERIAL) kg * KG_TO_LB else kg
    fun weightToKg(value: Double, units: UnitSystem) = if (units == UnitSystem.IMPERIAL) value / KG_TO_LB else value
    fun weightUnit(units: UnitSystem) = if (units == UnitSystem.IMPERIAL) "lb" else "kg"
    fun weight(kg: Double, units: UnitSystem, withUnit: Boolean = true): String {
        val v = String.format(Locale.getDefault(), "%.1f", weightValue(kg, units))
        return if (withUnit) "$v ${weightUnit(units)}" else v
    }
    fun weightDelta(deltaKg: Double, units: UnitSystem): String {
        val v = weightValue(abs(deltaKg), units)
        val sign = when { deltaKg > 0.04 -> "+"; deltaKg < -0.04 -> "−"; else -> "" }
        return "$sign${String.format(Locale.getDefault(), "%.1f", v)} ${weightUnit(units)}"
    }

    fun lengthValue(cm: Double, units: UnitSystem) = if (units == UnitSystem.IMPERIAL) cm / CM_PER_IN else cm
    fun lengthToCm(value: Double, units: UnitSystem) = if (units == UnitSystem.IMPERIAL) value * CM_PER_IN else value
    fun lengthUnit(units: UnitSystem) = if (units == UnitSystem.IMPERIAL) "in" else "cm"
    fun length(cm: Double, units: UnitSystem): String =
        "${String.format(Locale.getDefault(), "%.1f", lengthValue(cm, units))} ${lengthUnit(units)}"

    fun height(cm: Double, units: UnitSystem): String = if (units == UnitSystem.IMPERIAL) {
        val totalIn = (cm / CM_PER_IN).roundToInt()
        "${totalIn / 12}′ ${totalIn % 12}″"
    } else "${cm.roundToInt()} cm"

    fun water(ml: Int, units: UnitSystem): String = if (units == UnitSystem.IMPERIAL) {
        "${(ml / 29.5735).roundToInt()} fl oz"
    } else if (ml >= 1000) String.format(Locale.getDefault(), "%.2f L", ml / 1000.0).replace(".00", "") else "$ml ml"

    /** 14:05:09 */
    fun clock(millis: Long): String {
        val total = (abs(millis) / 1000)
        val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    /** 14h 05m */
    fun duration(millis: Long): String {
        val totalMin = abs(millis) / 60_000
        val h = totalMin / 60; val m = totalMin % 60
        return when {
            h == 0L -> "${m}m"
            m == 0L -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }

    fun hours(millis: Long): String = String.format(Locale.getDefault(), "%.1fh", millis / 3_600_000.0)

    fun time(epochMillis: Long): String =
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), zone()))

    fun minuteOfDay(minute: Int): String =
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(java.time.LocalTime.of(minute / 60, minute % 60))

    fun dayTime(epochMillis: Long): String {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), zone())
        val today = LocalDate.now(zone())
        val day = when (dt.toLocalDate()) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            today.plusDays(1) -> "Tomorrow"
            else -> DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()).format(dt)
        }
        return "$day, ${time(epochMillis)}"
    }

    fun date(epochMillis: Long): String =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()).format(localDate(epochMillis))

    fun shortDate(epochMillis: Long): String =
        DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()).format(localDate(epochMillis))

    fun localDate(epochMillis: Long): LocalDate = Instant.ofEpochMilli(epochMillis).atZone(zone()).toLocalDate()
    fun startOfDay(date: LocalDate): Long = date.atStartOfDay(zone()).toInstant().toEpochMilli()

    fun bmi(kg: Double, heightCm: Double): Double = kg / ((heightCm / 100) * (heightCm / 100))
    fun bmiCategory(bmi: Double): String = when {
        bmi < 18.5 -> "Underweight"
        bmi < 25 -> "Healthy"
        bmi < 30 -> "Overweight"
        else -> "Obese"
    }

    fun greeting(): String {
        val h = LocalDateTime.now().hour
        return when (h) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Good night"
        }
    }
}
