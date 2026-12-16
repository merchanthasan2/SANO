# SANO — Your health. Your rhythm.

*Sano* means **health** in Esperanto. Sano is a private, offline intermittent-fasting companion for Android that tracks
your fasts, meals, weight and body measurements, with reminders, encrypted storage and backups.

## Install

1. Open the latest release in this repository's **Releases** page.
2. Download `Sano-1.0.x.apk` onto your phone and open it. You may need to allow "Install unknown apps" for your browser or file manager.
3. Updates install over the top and keep all your data.

Requires Android 8.0 (API 26) or newer.

## Features

**Fasting**
- Live fasting timer with an animated gradient progress ring, elapsed and remaining time
- Plans: 13:11, 14:10, 16:8, 18:6, 20:4, OMAD 23:1, 36h and a custom 12–72 h goal
- Eight fasting stages (blood sugar, glycogen, fat burning, ketosis, autophagy, …) with explanations and stage markers on the ring
- Eating-window countdown after each fast
- Edit start/end times, start a fast "earlier", add past fasts, rate your mood and add notes

**Meals and hydration**
- Meal journal (breakfast, lunch, dinner, snack) with description, time, optional calories and a nourishment rating
- Water tracker with daily goal, glass size and quick add/undo

**Body**
- Weight log with interactive trend chart (1M/3M/6M/1Y/All), goal line and goal progress
- BMI with category, lowest weight, change since start
- Body measurements: waist, hips, chest, arms, thighs, neck and body fat %, each with its own chart, plus waist-to-hip ratio

**Insights**
- Calendar with goal / partial days and meal markers
- Daily fasting hours (last 7 days) and 12-week averages
- Average and longest fast, goal success rate, current and best streak, mood breakdown
- 15 achievements (streaks, totals, 18 h / 24 h fasts, weight milestones, hydration)

**Notifications**
- Live lock-screen countdown while fasting, with an "End fast" button
- Goal reached, 30-minute heads-up and fasting-stage alerts
- Daily "start fasting" reminder with a one-tap "Start fast" action
- Eating-window-closing, meal, weigh-in (daily or weekly) and water reminders
- Exact alarms that survive reboots, time-zone changes and app updates

**Security and privacy**
- No internet permission: nothing ever leaves the phone unless you export it
- Database encrypted with SQLCipher (AES-256); the key is protected by the Android Keystore
- Optional app lock with fingerprint, face or screen lock, and a configurable timeout
- Optional "hide in recent apps" (blocks screenshots)

**Backup**
- Back up to any location, including Google Drive, through the system file picker
- Optional backup password: AES-256-GCM with a PBKDF2-derived key
- Daily automatic backups to a folder you choose, keeping the newest 10
- Restore from a backup file, and export everything to CSV (ZIP)

**Extras**
- Home-screen widget with progress ring and a start/end button
- App shortcuts (long-press the icon): start/end fast, log weight, log meal, add water
- Light, dark and system themes, plus optional Material You wallpaper colours
- Metric and imperial units

## Building

The GitHub Actions workflow (`.github/workflows/android.yml`) builds and publishes a release on every push to `main`.

Locally: install Android Studio (or the Android SDK with platform 35) and JDK 17, then run

```
./gradlew assembleRelease
```

Release signing reads `SANO_KEYSTORE_PATH`, `SANO_KEYSTORE_PASSWORD`, `SANO_KEY_ALIAS` and `SANO_KEY_PASSWORD`
from the environment, and falls back to the debug key when they're absent.

## Tech

Kotlin · Jetpack Compose (Material 3) · Room + SQLCipher · DataStore · WorkManager · AlarmManager · Glance widgets ·
AndroidX Biometric · kotlinx.serialization

## Disclaimer

Sano is not medical advice. Talk to a healthcare professional before fasting if you are pregnant or breastfeeding,
diabetic, underweight, have a history of eating disorders or take medication.
