# VitaSync handover

Everything needed to open this project in an IDE and carry on. The user-facing feature list is in the [README](../README.md).

## Open it in Android Studio

1. Install a current **Android Studio** (Gradle plugin 8.9.1 needs Meerkat 2024.3.1 or newer). In its SDK Manager, install **Android SDK Platform 36**.
2. Clone the working branch, not `main`:
   ```
   git clone -b claude/care-and-identity https://github.com/merchanthasan2/SANO.git
   ```
3. **File > Open**, choose the `SANO` folder, and wait for the Gradle sync. Use **JDK 17** or newer as the Gradle JDK. Android Studio writes `local.properties` with your SDK path; it is ignored by git.
4. Choose the `app` configuration and press **Run**.

The **debug** build installs as a separate app (`com.sano.fasting.debug`), so it does not touch the VitaSync already on a phone or its data.

IntelliJ IDEA works with its Android plugin. VS Code can edit the code; build there with the commands below.

### Commands

| What | Command |
|---|---|
| Compile | `./gradlew compileDebugKotlin` |
| All unit and screen tests | `./gradlew testDebugUnitTest` |
| Save pictures of the screens while testing | `SCREENS_DIR=/some/folder ./gradlew testDebugUnitTest --tests '*ScreensTest*'` |
| Debug app | `./gradlew installDebug` |
| Installable release APK | `SANO_VERSION_CODE=29 SANO_VERSION_NAME=1.0.27.4 ./gradlew assembleRelease` |

On Windows use `gradlew.bat`, and set the variables first. The APK is written to `app/build/outputs/apk/release/`.
To install over an existing VitaSync, the version code must be higher than the installed one. The last test APK handed out was 1.0.27.3, code 28.

## Branches and releases

- `main` holds all the work, including VitaSync (merged from `claude/care-and-identity` on 2026-12-31), and is what the in-app updater offers.
- **Every push to `main` builds and publishes a release.** Pushes to other branches do nothing.
- A published release is named 1.0.<CI run number>; its version code is the run number + 100, which keeps it above the hand-built 1.0.27.x test APKs (code 29).
- The branch upgrades the database to version 8. A phone that has run it cannot go back to 1.0.27 without a backup and a reinstall.

## Where things are

All code is under `app/src/main/java/com/sano/fasting/`.

| Folder | Contents |
|---|---|
| `domain/` | Rules without Android: lab catalogue and ranges (`Health.kt`), report parser (`LabReport.kt`), reminders, refills, care topics, weekly summary |
| `data/` | Room entities, database and migrations, repository, settings |
| `health/` | Health Connect sync, Bluetooth heart rate, encrypted report files (`ReportStore.kt`), PDF text (`PdfText.kt`) |
| `backup/` | Backup format, restore, undo |
| `notify/` | Alarms and notifications |
| `ui/` | Compose screens. Shared parts are in `ui/components`, colours in `ui/theme`, navigation in `ui/SanoRoot.kt` |

Some internal names still say Sano or Kairo. The package `com.sano.fasting` must stay: changing it makes a different app to Android and strands people's data.

## Rules worth keeping

- **Database change:** raise the version in `SanoDatabase.kt`, add a migration, and extend `BackupCompatTest`. Old backups must keep restoring (`BackupVersionsTest`).
- **Health data stays on the phone** and is encrypted. The network is used only for update checks.
- **Never commit real health reports.** Tests use made-up ones.
- `app/debug.keystore` is shared and public. It keeps updates installable today, but see "Before a public launch".
- Colour comes from `Hue`, icons from `VitaIcon`, rows from `PieceRow` and `PieceGroup`.

## What needs doing

### 1. Read lab reports automatically (in progress)

Done:
- `PdfText` reads the text of a PDF on the phone, including password-protected files.
- `LabReport` finds the results, converts units, keeps the lab's own ranges, and marks unclear results with a `Doubt`.
- `LabCatalog` has 33 more tests, shown only when there is a result.
- The report form now reads imported text PDFs locally, fills clear catalog results into editable fields, and explains uncertain readings and PDF read outcomes. `compileDebugKotlin` and `assembleRelease` passed on 2026-12-29 with Temurin JDK 17 and the installed Android SDK. Version 1.0.27.4 (code 29) is published at [GitHub Releases](https://github.com/merchanthasan2/SANO/releases/tag/v1.0.27.4); APK asset: `VitaSync-1.0.27.4.apk`. The repository is public, and the unauthenticated GitHub latest-release API returns this release and APK. No tests were run.

To do:
- Review the parsed date and lab metadata handling, and make unclear readings easier to resolve directly from the review UI.
- Turn the report form from a slide-up sheet into a full page that saves an encrypted draft while typing. Today, sliding the sheet away loses everything.
- Stop an accidental swipe from closing the other entry sheets (`SheetScaffold` in `JournalSheets.kt`).
- Photos and scanned PDFs have no text to read. That needs on-device text recognition; check first that the chosen library sends nothing out.

### 2. Try on a real phone

The automated tests cannot check these:
- Repeating medicine reminders, "In 10 min", and refill warnings
- Health Connect sync, and a Bluetooth heart rate band
- Sharing pictures to WhatsApp and Instagram
- TalkBack, and Simple mode with an older person
- PDF reading in the release build, where unused code is stripped

### 3. Could-haves agreed

- Food and meals: favourites, portions, nutrients, link to blood sugar
- Trends across data, such as fasting against glucose
- Background sync, family profiles, more languages

Parked: summary PDF for the doctor, sleep and workouts from Health Connect, Bluetooth reconnect.

### 4. Before a public launch

- **Name:** another health app called VitaSync has announced a launch. Get a trademark check.
- **Signing:** move to a private key. Android treats a different key as a different app unless the key is rotated properly, so plan this before many people install it.
- **Play Store:** remove the built-in updater and its install permission from that build, complete the health and data safety declarations, and publish a privacy policy.
- Decide the first countries and languages.
