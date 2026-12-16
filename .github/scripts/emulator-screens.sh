#!/usr/bin/env bash
# Runs inside the emulator job: captures screenshots via the instrumentation test and smoke-tests the release APK.
set -x
OUT=screens-out
mkdir -p "$OUT"
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell pm grant com.sano.fasting.debug android.permission.POST_NOTIFICATIONS || true
adb shell am instrument -w -e class com.sano.fasting.ScreenshotTest \
  com.sano.fasting.debug.test/androidx.test.runner.AndroidJUnitRunner 2>&1 | tee "$OUT/instrumentation.log"
adb pull /sdcard/Android/data/com.sano.fasting.debug/files/screens/. "$OUT/" || true
adb shell cmd statusbar expand-notifications; sleep 2
adb exec-out screencap -p > "$OUT/70_notification_shade.png"
adb shell cmd statusbar collapse

# Release build smoke test (R8-minified)
adb logcat -c
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell monkey -p com.sano.fasting -c android.intent.category.LAUNCHER 1
sleep 10
adb exec-out screencap -p > "$OUT/80_release_launch.png"
if adb shell pidof com.sano.fasting; then echo "RELEASE_RUNNING" > "$OUT/release_status.txt"; else echo "RELEASE_NOT_RUNNING" > "$OUT/release_status.txt"; fi
adb logcat -d -b crash > "$OUT/crash.log" || true
adb logcat -d | grep -iE "sano|AndroidRuntime|FATAL" | tail -300 > "$OUT/logcat.txt" || true
ls -la "$OUT"
exit 0
