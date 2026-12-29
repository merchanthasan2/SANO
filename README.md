# VitaSync — your medicines and health, private on your phone

**VitaSync** (previously Kairo) is a private, offline personal health companion for Android that tracks
your medications, daily-to-yearly reminders, vitals (blood pressure, blood glucose, heart rate, SpO₂, temperature),
lab results, medical reports, body measurements, hydration and meals (plus optional intermittent fasting). Everything has
reminders, encrypted storage, Google Health Connect / Samsung Health integration and backups.

## Install

1. Open the latest release in this repository's **Releases** page.
2. Download `VitaSync-1.0.x.apk` onto your phone and open it. You may need to allow "Install unknown apps" for your browser or file manager.
3. Updates install over previous Kairo builds and keep all your data.

Requires Android 8.0 (API 26) or newer.

## Features

**Medicines and care**
- Reminders at each dose time that repeat every 10 minutes for up to an hour, with Taken, In 10 min and Skip buttons
- A short Today screen: what to take now, the rest of today, and the latest readings
- Simple mode: bigger text and buttons, and fewer things on screen
- Emergency card with allergies, conditions, current medicines and people to call
- Share a picture of chosen items, such as steps, through WhatsApp, Instagram or any other app

**Fasting (optional, off until chosen, with a safety question first)**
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

**Medications & Reminders**
- Full medication schedule grouped by **Morning**, **Afternoon**, **Evening** and **Night** with **Due now**, **Overdue**, **Taken** and **Skipped** status, 1-tap dose completion and 7-day / 30-day adherence
- Flexible medication and health reminders supporting **Daily**, **Weekly**, **Monthly**, **Yearly** (and **As needed**) schedules for doses, lab tests, vital checks, weigh-ins and check-ups
- Built-in **Test notification** buttons on medications, custom reminders and settings so you can verify alerts anytime

**Trackers, Period & Labs**
- **Period & Cycle tracker**: monthly calendar showing logged flow (spotting/light/medium/heavy), fertile window & ovulation estimate, predicted next period dates, symptoms, mood, ovulation test log, cycle history, and advance cycle prediction reminders
- **Organized Condition Panels**: dedicated drill-down views with clinical reference-range bars for **Thyroid** (TSH, Free T4, Free T3, Total T4/T3, Anti-TPO), **Diabetes & HbA1c**, **Heart & Cholesterol**, **Kidney**, **Liver**, **Blood Count**, **Vitamins & Minerals**, and **Inflammation** (plus custom markers)
- Vitals: blood pressure (with pulse), blood glucose (fasting / before / after meal / bedtime / random, mg/dL or mmol/L),
  resting heart rate, SpO₂, blood ketones and temperature. Each has a trend chart with the normal range shaded,
  average / lowest / highest, and a colour-coded reading (for example "High · stage 1" for blood pressure)
- "When was my last test?": each area shows when it was last tested and when it's due again. That's 3 months after
  an out-of-range result, otherwise yearly, and a yearly full-body check-up. A reminder arrives when a test is due
- Full-body check-ups: enter a whole report at once (grouped panel form) and attach the PDF or photograph the pages
- Reports and documents (check-ups, scans, ECGs, prescriptions, doctor's notes, vaccinations). Files are encrypted on
  the phone, viewable in the app (PDF reader with pinch-to-zoom) and shareable with your doctor
- Medicines: dose, purpose, instructions and times. Shows today's doses with taken / skipped tracking and 7-day
  adherence, and sends a reminder at each dose with **Taken** and **Skip** buttons

**Insights**
- Calendar with goal / partial days and meal markers
- Daily fasting hours (last 7 days) and 12-week averages
- Average and longest fast, goal success rate, current and best streak, mood breakdown
- Achievements, shown once reached (streaks, totals, 18 h / 24 h fasts, weight milestones, hydration)

**Notifications**
- Live lock-screen countdown while fasting, with an "End fast" button
- Goal reached, 30-minute heads-up and fasting-stage alerts
- Daily "start fasting" reminder with a one-tap "Start fast" action
- Eating-window-closing, meal, weigh-in (daily or weekly) and water reminders
- Exact alarms that survive reboots, time-zone changes and app updates

**Security, privacy and updates**
- All personal health data stays strictly on your phone — nothing is uploaded or synced to any cloud server
- Database encrypted with SQLCipher (AES-256); the key is protected by the Android Keystore
- Built-in in-app updater supporting GitHub Releases or any custom webpage / JSON update URL, with one-tap APK download & install
- Optional app lock with fingerprint, face or screen lock, and a configurable timeout
- Optional "hide in recent apps" (blocks screenshots)
- Medical report files are encrypted individually (AES-256-GCM, Keystore-wrapped key) and only decrypted to the
  private cache while you view or share them

**Backup**
- Back up to any location, including Google Drive, through the system file picker
- Optional backup password: AES-256-GCM with a PBKDF2-derived key
- Daily automatic backups to a folder you choose, keeping the newest 10
- Backups include health data and report files (up to 80 MB of attachments)
- Restore from a backup file, and export everything to CSV (ZIP), including vitals, lab results, medicines and dose history

**Connected health**
- Google Health Connect (on-device two-way sync for weight, body fat, height, water, meals, blood pressure, blood glucose, resting heart rate, SpO₂ and body temperature — works with Google Health / Fit and Samsung Health without internet access)
- Direct Samsung Health export importer: import `.zip` or `.csv` files from Samsung Health (*Download personal data*) with duplicate detection

**Extras**
- Home-screen widget with progress ring and a start/end button
- App shortcuts (long-press the icon): start/end fast, log weight, log meal, add water
- Light, dark and system themes
- Metric and imperial units

*VitaSync is not a medical device. Reference ranges are typical adult ranges and vary by lab, age, sex and condition.
Always discuss results and medicines with your doctor.*

## Building

To open the project in an IDE, and for what is left to do, see [docs/HANDOVER.md](docs/HANDOVER.md).

The GitHub Actions workflow (`.github/workflows/android.yml`) builds and publishes a release on every push to `main`.

> Native iOS (SwiftUI + HealthKit + `UNUserNotificationCenter` + Keychain/Face ID) is planned for a future milestone in [docs/iOS-PLAN.md](docs/iOS-PLAN.md).

Locally: install Android Studio (or the Android SDK with platform 36) and JDK 17, then run

```
./gradlew assembleRelease
```

Release signing reads `SANO_KEYSTORE_PATH`, `SANO_KEYSTORE_PASSWORD`, `SANO_KEY_ALIAS` and `SANO_KEY_PASSWORD`
from the environment, and falls back to the debug key when they're absent.

## Tech

Kotlin · Jetpack Compose (Material 3) · Room + SQLCipher · DataStore · WorkManager · AlarmManager · Glance widgets ·
AndroidX Biometric · Health Connect · kotlinx.serialization

## Disclaimer

VitaSync is not medical advice. Talk to a healthcare professional before fasting if you are pregnant or breastfeeding,
diabetic, underweight, have a history of eating disorders or take medication.
