# Validation — 16–17 September 2026

## Automated checks

Final result: **16 unit tests and all 3 Android tests passed**. The final device run completed in 41.807 seconds; its output is saved as `deliverables/verification/android-device-tests.txt`. The packaged APK is version 0.1.0 (version code 1). The PC launcher was also tested from a stopped emulator and successfully installed and opened the app.

* **16 JVM unit tests:** IDR formatting/parsing and arithmetic; invalid/fractional input; transfers conserve money; debt principal separation; net worth unchanged by borrowing/lending; deleted entries; future income exclusion; exact category splits; monthly versus rollover budgets; duplicate matching; month-end recurrence; repeated bill commitments; explicit rule precedence; natural-language account direction; quoted CSV parsing; authenticated encrypted backup round-trip, wrong-password rejection and tamper rejection.
* **1 end-to-end Android UI test:** explicit sample-data onboarding → expense entry → ledger search → budget view → reports → calendar → confirmed bill payment → light-theme setting → Home. Runs on an isolated Android 15 emulator at 1440 × 3120 / density 560.
* **2 Android integration tests:** encrypted Room database close/reopen with preserved records and non-plaintext file header; bundled ML Kit receipt text recognition with INTERNET permission absent.
* **Android lint:** zero errors. Remaining warnings concern pinned older dependency versions and minor development metadata; they are not hidden by a lint baseline.
* **APK verification:** Android apksigner validates the v2 signature. Packaged permissions do not include INTERNET or ACCESS_NETWORK_STATE. zipalign's 16 KB packaging alignment check passes.

## Visual review

Actual emulator screenshots are in `docs/screenshots/files`. Reviewed onboarding, dark Home, Ledger, Budget, Reports, Calendar, Bills, light Settings and light Home. Fixed status-bar contrast, navigation scroll reset and Add-button overlap. The final Add action sits in the center of the bottom navigation. Forms scroll and account for the keyboard.

## Reproduce

`BUILD APK.cmd` builds and runs unit tests. With a disposable emulator running, Gradle `:app:connectedDebugAndroidTest` can run the Android tests. The end-to-end test expects an empty ledger and inserts sample records; do not run it against a phone with personal data. For a specific test device, install both APKs and run `adb -s DEVICE shell am instrument -w com.ledgerai.personal.test/androidx.test.runner.AndroidJUnitRunner`.

The development run used a separate hidden `Ledger_QA` emulator for automation, leaving the user-facing `Ledger_S25_Edge` emulator independent. Test-run output is retained alongside the delivered verification files.

## Limits of verification

No physical Samsung S25 Edge was connected. The matching emulator validates Android behavior and screen proportions, not Samsung One UI, physical biometrics, camera capture or manufacturer battery restrictions. Notification delivery timing, third-party calendar insertion and interactive system file-picker backup/restore have not been end-to-end verified on a physical device. Backup cryptography and encrypted Room persistence have automated coverage. A 10,000-record performance benchmark, accessibility audit and production release hardening remain outstanding.
