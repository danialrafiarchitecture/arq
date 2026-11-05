# Build and run — Windows and Samsung S25 Edge

## Try on this PC

1. Open the Codex folder in File Explorer.
2. Double-click **START PC PREVIEW.cmd**.
3. Wait for the phone-shaped Android window to finish starting.
4. Click **Explore with sample data**, or create an empty account.
5. Use the mouse to tap, drag up to scroll, and type with your keyboard. Close the emulator window when done.

The preview is a real Android 15 emulator. Its display is 1440 × 3120 at density 560, giving about 411 × 891 logical dp before system insets. The window is scaled to fit a desktop. Actual S25 Edge logical density can vary with display and font settings. The app adapts to those settings. Emulator data persists on this PC and is separate from phone data.

If startup fails, check that hardware virtualization and Windows Hypervisor Platform remain enabled. This machine's acceleration check confirmed WHPX is usable. Logs are under `.tools/preview.log` and `.tools/preview-error.log`. No global environment variables are required.

## Install on your phone

1. Copy **deliverables/Ledger-AI.apk** to your phone using USB, Quick Share or your preferred file transfer.
2. Open the APK in My Files.
3. If Android requests it, allow this source to install apps, then choose Install.
4. Open Ledger AI. It starts with no personal records and requires no login.

This build is signed for personal testing. Samsung settings such as Auto Blocker may restrict sideloading; follow the phone's displayed instructions. Do not uninstall the existing app to update it: open a newer APK signed with the same key and choose Update. Export an encrypted backup first.

## Rebuild

Double-click **BUILD APK.cmd**. It runs Gradle `assembleDebug` and the unit tests, then copies the APK to `deliverables/Ledger-AI.apk`. `Build APK.ps1` locates the local Java 17, Android SDK and Gradle 8.10.2 under `.tools`. A fresh machine can use Android Studio's embedded JDK 17, install SDK 35/build tools and point `local.properties` to that SDK. The project uses Android Gradle Plugin 8.7.3, Kotlin/Compose compiler 2.0.21 and pinned dependencies.

Android Studio: Open this folder, wait for Gradle sync and run the `app` configuration. No AI API key is needed. Do not put credentials in source files.

## Signing and updates

The testing build uses Android's debug signing key. Preserve that local key for consistent personal-test updates. Do not publish or commit it. A production release should use a dedicated backed-up signing key, referenced from an ignored local properties file. Changing signing keys requires a separate installation or an intentional data migration through encrypted export/import. Release signing is not silently configured with a throwaway secret.

For this build, Gradle's signing report identifies `C:\Users\Dani\.android\debug.keystore` as the signing key. Preserve it privately if you move the project to another Windows installation.
