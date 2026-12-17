# Kairo for iPhone (iOS Roadmap)

Status: **Planned for a later milestone** (after Android v2 redesign and health trackers).

## Architecture Direction
- **Option 1: Native iOS App** (`iosApp/` SwiftUI app target with optional Kotlin Multiplatform shared domain logic for medication cadences, cycle calculations, and lab clinical reference ranges).
- **UI Alignment:** Uses the same **Hybrid Clinical Editorial + Biometric Dial** system (Apple Human Interface Guidelines, `systemGroupedBackground`, clean hairline cards, SF Symbols, Swift `Charts`, zero gradient/emoji clutter).

## Apple Ecosystem Mapping
| Android Component | Apple iOS Replacement | Notes |
| --- | --- | --- |
| Google Health Connect | **Apple HealthKit** (`HKHealthStore`) | Two-way sync for weight, water, blood pressure, glucose, resting heart rate, SpO₂, body temperature, plus Apple Health `export.xml` and Samsung Health `.csv` import. |
| `AlarmManager` + Notifications | **`UNUserNotificationCenter`** | Scheduled Daily, Weekly (ISO-to-Apple weekday mapped), Monthly (clamped 28/29/30/31), and Yearly local notifications with `Taken` / `Skip` / `Done` interactive actions. |
| SQLCipher + Android Keystore + `BiometricPrompt` | **Encrypted Local Storage (`completeFileProtection`) + iOS Keychain + `LocalAuthentication` (Face ID / Touch ID)** | Keeps 100% offline, zero-cloud privacy parity with Android. |

## Build & Distribution Plan
- Add `.github/workflows/ios.yml` running on `macos-latest` using `xcodegen` + `xcodebuild`.
- Publish both XCTest verification and installable build artifacts (`Kairo-iOS-unsigned.ipa` for AltStore/SideStore/Sideloadly, or signed TestFlight build when an Apple Developer certificate is configured).
- Note for sideloaders: Free Apple ID signing strips `com.apple.developer.healthkit`, so live HealthKit requires TestFlight or a paid Apple Developer Team profile; `export.xml` and `.csv` offline import work on all builds.
