# Safar content blocking release

## Google Play listing copy

Protect your study time with YouTube Focus and Kavach. Choose study channels and optionally hide YouTube Home. Block Instagram Reels while keeping everyday Instagram features available, and choose domains to block in Chrome.

Safar uses Android Accessibility for these optional rules. It recognizes the YouTube player and Home feed, the Instagram Reels viewer, and the address of the open Chrome tab. Instagram and Chrome checks run on your phone. You can turn each rule off in Safar or disable the service in Android settings.

## Accessibility declaration

- Describe the service as an opt-in digital wellbeing feature and keep its non-accessibility-tool designation.
- Demonstrate first-time consent in Kavach, enabling the Safar service in Android settings, and reconnecting after permission is revoked.
- Show a Reel and a blocked Chrome domain being intercepted, then show a normal Instagram screen and Google search results remaining accessible. Include the YouTube Focus setup, channel decision and optional Home rule.
- Explain that Reels detection uses the viewer layout and Chrome detection compares the committed address against local domain rules. The new features do not upload screen contents or browsing data.

## QA and production gates

The QA build passed all 986 JVM tests. The Motorola Moto G45 5G on Android 15 passed the device smoke test for the Reel block and exit, Chrome's domain block and exit, Chrome search and uncommitted typing, and the YouTube Home block with its Search action. In the passing run the test observed the Reels sheet 545 ms after the tab tap and the website sheet 734 ms after the launch request. These are individual smoke-test samples.

Use a dedicated QA install for the device test. It exercises the blockers with test settings and an Instagram domain preset. Build the QA and instrumentation APKs in separate Gradle invocations. The test runner can restart the app on Android 15. Reconnect the **QA** service through Android Accessibility settings if the smoke test requests it.

```sh
./gradlew :app:testQaDebugUnitTest :app:assembleQaDebug --offline
./gradlew :app:assembleQaDebugAndroidTest --offline
adb install -r app/build/outputs/apk/qa/debug/app-qa-debug.apk
adb install -r app/build/outputs/apk/androidTest/qa/debug/app-qa-debug-androidTest.apk
adb shell am instrument -w -e contentSmoke true \
  -e class com.safarparmar.app.ui.ekagra.focusshield.KavachContentDeviceTest \
  com.safarparmar.app.qa.test/androidx.test.runner.AndroidJUnitRunner
```

Run the broader [device comparison matrix](../audits/regain-blocking-investigation-2026-12-01.md#device-comparison-matrix) on Motorola and a second OEM. Record the first actionable external app frame and the first visible block frame. The smoke test's tap-to-sheet and launch-to-sheet timings serve as diagnostic samples. Production release requires p95 at or below 1.5 seconds for confirmed Reels and blocked Chrome domains, zero false interventions in the agreed negative controls, and a same-device YouTube comparison for the reproduced reliability cases.

Submit the updated listing and Accessibility declaration before moving from Play internal testing to staged production.
