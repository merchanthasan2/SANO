package com.sano.fasting.health

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.domain.HeartRateContext
import com.sano.fasting.domain.VitalType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

/** Supported wearable ecosystems, their companion packages, BLE device prefixes, and setup guidance. */
enum class WearableBand(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val packages: List<String>,
    val blePrefixes: List<String>,
    val supportsHealthConnect: Boolean,
    val supportsBleHr: Boolean,
    val supportsFileExport: Boolean,
    val setupGuide: String,
) {
    SAMSUNG(
        id = "samsung",
        displayName = "Samsung Health",
        subtitle = "Galaxy Watch & Galaxy Ring",
        packages = listOf("com.sec.android.app.shealth"),
        blePrefixes = listOf("galaxy", "samsung", "gear"),
        supportsHealthConnect = true,
        supportsBleHr = true,
        supportsFileExport = true,
        setupGuide = "1. Open Samsung Health -> Settings -> Health Connect and allow Heart rate, Resting heart rate, and Vitals.\n" +
            "2. Note: Galaxy Watch & Galaxy Ring write continuous heart rate to Health Connect as HeartRateRecord samples (not always RestingHeartRateRecord); Kairo now imports both.\n" +
            "3. For live workouts, enable HR broadcast on compatible Galaxy Watch apps for standard BLE (0x180D), or import a Samsung Health .zip data export.\n" +
            "4. Samsung's proprietary Health Data SDK requires Samsung Partner whitelisting, so on-device Health Connect and .zip export are the open local bridges.",
    ),
    WHOOP(
        id = "whoop",
        displayName = "WHOOP",
        subtitle = "WHOOP 4.0 / 5.0 strap",
        packages = listOf("com.whoop.android"),
        blePrefixes = listOf("whoop"),
        supportsHealthConnect = true,
        supportsBleHr = true,
        supportsFileExport = true,
        setupGuide = "1. Health Connect: Open WHOOP -> More -> App Settings -> Integrations -> Health Connect and enable Heart rate & Vitals.\n" +
            "2. Live BLE: Open WHOOP -> Device Settings -> enable HR Broadcast to stream standard BLE Heart Rate (0x180D) directly into Kairo.\n" +
            "3. File import: Open WHOOP -> More -> Data Export and import physiological_cycles.csv.",
    ),
    GARMIN(
        id = "garmin",
        displayName = "Garmin",
        subtitle = "Forerunner, Fenix, Venu & Epix",
        packages = listOf("com.garmin.android.apps.connectmobile"),
        blePrefixes = listOf("garmin", "forerunner", "fenix", "venu", "epix", "instinct", "vivo"),
        supportsHealthConnect = true,
        supportsBleHr = true,
        supportsFileExport = true,
        setupGuide = "1. Health Connect: Open Garmin Connect -> Settings -> Connected Apps -> Health Connect (or bridge via Health Sync if unavailable in your region).\n" +
            "2. Live BLE: On your Garmin watch, open Sensors & Accessories -> Wrist Heart Rate -> Broadcast Heart Rate (0x180D).\n" +
            "3. File import: Export your Garmin Connect CSV/JSON archive and import it in Kairo.",
    ),
    FITBIT(
        id = "fitbit",
        displayName = "Fitbit & Google Fit",
        subtitle = "Pixel Watch, Charge, Sense & Versa",
        packages = listOf("com.fitbit.FitbitMobile", "com.google.android.apps.fitness"),
        blePrefixes = listOf("fitbit", "pixel watch", "sense", "versa", "charge", "inspire"),
        supportsHealthConnect = true,
        supportsBleHr = true,
        supportsFileExport = true,
        setupGuide = "1. Health Connect: Open Fitbit or Google Fit -> Settings -> Health Connect and grant Heart rate, Weight, and Vitals permissions.\n" +
            "2. Live BLE: Enable Heart Rate Broadcast on supported Pixel Watch / Fitbit fitness modes for 0x180D streaming.\n" +
            "3. File import: Export your Fitbit or Google Takeout archive and import the JSON/CSV files.",
    ),
    OURA(
        id = "oura",
        displayName = "Oura Ring",
        subtitle = "Oura Gen 3 & Ring 4",
        packages = listOf("com.ouraring.oura"),
        blePrefixes = listOf("oura"),
        supportsHealthConnect = true,
        supportsBleHr = false,
        supportsFileExport = true,
        setupGuide = "1. Health Connect: Open the Oura app -> Settings -> Health Connect and allow Heart rate, Resting heart rate, SpO₂, and Temperature.\n" +
            "2. Oura Rings do not broadcast standard BLE 0x180D heart rate.\n" +
            "3. File import: Export your daily heart rate / readiness CSV from Oura on the Web and import it into Kairo.",
    ),
    POLAR(
        id = "polar",
        displayName = "Polar",
        subtitle = "H10, Verity Sense & Polar Flow",
        packages = listOf("fi.polar.polarflow", "fi.polar.beat"),
        blePrefixes = listOf("polar"),
        supportsHealthConnect = true,
        supportsBleHr = true,
        supportsFileExport = false,
        setupGuide = "1. Live BLE: Polar H10 chest straps and Verity Sense broadcast standard BLE Heart Rate (0x180D) automatically—scan and connect directly in Kairo.\n" +
            "2. Health Connect: Open Polar Flow -> General settings -> Health Connect and enable Heart rate sync.",
    ),
    AMAZFIT(
        id = "amazfit",
        displayName = "Amazfit / Xiaomi",
        subtitle = "Zepp, Mi Fitness & Mi Band",
        packages = listOf("com.huami.watch.hmwatchmanager", "com.xiaomi.wearable", "com.xiaomi.hm.health"),
        blePrefixes = listOf("amazfit", "zepp", "mi band", "xiaomi"),
        supportsHealthConnect = true,
        supportsBleHr = true,
        supportsFileExport = true,
        setupGuide = "1. Health Connect: Open Zepp or Mi Fitness -> Profile -> 3rd-party accounts -> Health Connect and allow Heart rate & Vitals.\n" +
            "2. Live BLE: Enable Activity Heart Rate Sharing / HR Broadcast in watch or Zepp settings for BLE 0x180D.\n" +
            "3. File import: Request your Zepp / Xiaomi Health data export and import the CSV archive.",
    ),
    WITHINGS(
        id = "withings",
        displayName = "Withings",
        subtitle = "ScanWatch, BP cuffs & scales",
        packages = listOf("com.withings.wiscale2"),
        blePrefixes = listOf("withings", "scanwatch", "body"),
        supportsHealthConnect = true,
        supportsBleHr = false,
        supportsFileExport = true,
        setupGuide = "1. Health Connect: Open the Withings app -> Profile -> Health Connect and enable Weight, Blood pressure, Heart rate, SpO₂, and Temperature.\n" +
            "2. Withings devices do not broadcast standard BLE 0x180D heart rate.\n" +
            "3. File import: Export your Withings account data (CSV/ZIP) and import it in Kairo.",
    ),
    COROS_WAHOO(
        id = "coros_wahoo",
        displayName = "Wahoo / Coros / Suunto",
        subtitle = "TICKR straps & endurance watches",
        packages = listOf("com.wahoofitness.fitness", "com.coros.coros", "com.stt.android.suunto"),
        blePrefixes = listOf("wahoo", "tickr", "coros", "suunto"),
        supportsHealthConnect = true,
        supportsBleHr = true,
        supportsFileExport = false,
        setupGuide = "1. Live BLE: Wahoo TICKR straps broadcast BLE Heart Rate (0x180D) automatically; on COROS or Suunto watches, enable Broadcast Heart Rate.\n" +
            "2. Health Connect: Connect COROS, Suunto, or Wahoo to Health Connect in app settings (or via Health Sync).",
    ),
}

/** Pure JVM and Android package lookup helpers for supported wearable ecosystems. */
object WearableRegistry {
    private val genericPackageSegments = setOf("com", "org", "net", "io", "app", "android", "mobile", "client")

    fun resolvePackageLabel(packageName: String?): String? {
        val pkg = packageName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        WearableBand.entries.firstOrNull { band ->
            band.packages.any { it.equals(pkg, ignoreCase = true) }
        }?.displayName?.let { return it }

        if (pkg.contains("healthsync", ignoreCase = true)) return "Health Sync"

        val segment = pkg.split('.')
            .lastOrNull { it.isNotBlank() && it.lowercase(Locale.US) !in genericPackageSegments }
            ?: return null
        return segment.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
        }
    }

    fun inferBandFromDeviceName(deviceName: String?): WearableBand? {
        val normalized = deviceName?.trim()?.takeIf { it.isNotEmpty() }?.lowercase(Locale.US) ?: return null
        WearableBand.entries.firstOrNull { band ->
            band.blePrefixes.any { prefix -> normalized.startsWith(prefix) }
        }?.let { return it }

        var bestBand: WearableBand? = null
        var bestIndex = Int.MAX_VALUE
        var bestLen = -1
        for (band in WearableBand.entries) {
            for (prefix in band.blePrefixes) {
                val idx = normalized.indexOf(prefix)
                if (idx >= 0 && (idx < bestIndex || (idx == bestIndex && prefix.length > bestLen))) {
                    bestBand = band
                    bestIndex = idx
                    bestLen = prefix.length
                }
            }
        }
        return bestBand
    }

    fun installedBands(context: Context): List<WearableBand> {
        val pm = context.packageManager
        return WearableBand.entries.filter { band ->
            band.packages.any { pkg -> isPackageInstalled(pm, pkg) }
        }
    }

    fun openBandApp(context: Context, band: WearableBand): Boolean = runCatching {
        val pm = context.packageManager
        val launch = band.packages.firstNotNullOfOrNull { pkg -> pm.getLaunchIntentForPackage(pkg) }
            ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        true
    }.getOrDefault(false)

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, 0)
        }
        true
    }.getOrDefault(false)
}

/**
 * Pure JVM aggregator that distills dense continuous Health Connect HeartRateRecord samples
 * into compact daily resting-minimum and recent-latest VitalEntity entries.
 */
object HeartRateSyncAggregator {
    data class HrSample(
        val timeMillis: Long,
        val bpm: Double,
        val originPackage: String?,
    )

    private const val TWO_HOURS_MS = 2 * 3_600_000L
    private const val ONE_DAY_MS = 24 * 3_600_000L

    fun aggregateDailyContinuousHr(
        samples: List<HrSample>,
        coveredRestingDays: Set<LocalDate>,
        zone: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis(),
    ): List<VitalEntity> {
        val valid = samples.filter { it.bpm in 30.0..220.0 }
        if (valid.isEmpty()) return emptyList()

        val grouped = valid.groupBy { s ->
            Instant.ofEpochMilli(s.timeMillis).atZone(zone).toLocalDate()
        }

        val out = mutableListOf<VitalEntity>()
        for (day in grouped.keys.sorted()) {
            val daySamples = grouped.getValue(day)
            val dayMin = daySamples.minByOrNull { it.bpm } ?: continue

            if (day !in coveredRestingDays) {
                val minLabel = WearableRegistry.resolvePackageLabel(dayMin.originPackage)
                val minNote = if (daySamples.size == 1) {
                    minLabel?.let { "Synced · $it" }
                } else {
                    "Resting min (${daySamples.size}) · ${minLabel ?: "Wearable"}"
                }
                out += VitalEntity(
                    time = dayMin.timeMillis,
                    type = VitalType.HEART_RATE.key,
                    value = dayMin.bpm,
                    context = HeartRateContext.RESTING_MIN.key,
                    note = minNote,
                    syncSource = dayMin.originPackage ?: LEGACY_SYNC_SOURCE,
                )
            }

            val latest = daySamples.maxByOrNull { it.timeMillis }
            if (
                latest != null &&
                daySamples.size > 1 &&
                nowMillis - latest.timeMillis <= ONE_DAY_MS &&
                (day in coveredRestingDays || abs(latest.timeMillis - dayMin.timeMillis) >= TWO_HOURS_MS) &&
                (day in coveredRestingDays || abs(latest.bpm - dayMin.bpm) >= 3.0)
            ) {
                val latestLabel = WearableRegistry.resolvePackageLabel(latest.originPackage) ?: "Wearable"
                out += VitalEntity(
                    time = latest.timeMillis,
                    type = VitalType.HEART_RATE.key,
                    value = latest.bpm,
                    context = HeartRateContext.LATEST.key,
                    note = "Latest · $latestLabel",
                    syncSource = latest.originPackage ?: LEGACY_SYNC_SOURCE,
                )
            }
        }
        return out
    }
}
