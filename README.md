> Current source baseline: **arq. v0.3.1.1c**. See [bottom safe area and gradient QA](docs/v6/V0.3.1.1c-REPORT.md) and [GitHub workflow](docs/GITHUB_WORKFLOW.md). Earlier build instructions below are historical.

# arq. — Balanced Growth

A private, offline personal finance app, built with Kotlin and Jetpack Compose. The phone app and Windows preview run the **same APK**. This is a functional 0.2.8 testing build, not completion of every feature in the 145-section master brief. See `docs/UPDATE_NOTES_V028.md` for the latest changes and `docs/UPDATE_NOTES_V026.md` for the installment workflow.

Latest test guide: [Update notes and test guide](docs/UPDATE_NOTES_V028.md).

## Start here

* **Phone:** copy `deliverables/arq-v0.2.8.apk` to your Samsung S25 Edge and open it. Allow installation from the app you use to open the file when Android prompts. No developer mode or account is required.
* **PC:** double-click **START PC PREVIEW.cmd**. An Android emulator opens at the S25 Edge's 1440 × 3120 aspect ratio. Use your mouse and keyboard. Boot may take a minute or two.
* Choose **Create my first account** for an empty personal ledger or **Explore with sample data** for a guided test. Demo data never loads automatically on your phone. Clear sample records in Settings before entering real data.
* Tap **+** to add expenses, refunds, income, transfers, savings or loan principal. The dock contains Home, Transactions, Insight and More. More includes Accounts, Monthly Budgets, Bills, Goals, Loans, Calendar, the offline Assistant, Import, Rules and Settings.

The emulator is stock Android, not Samsung One UI. It approximates screen geometry and runs the actual app; it does not emulate Samsung hardware or guarantee device-specific behavior. The app uses dp, scalable text and system insets rather than hard-coded device pixels. It targets Android 15 (API 35), supports Android 9+, and includes ARM64 for your phone plus x86_64 for the emulator.

## Your data

An encrypted SQLCipher database resides in Android app-private storage. Its random key is wrapped by Android Keystore. The APK has no Internet permission. Bundled OCR works locally. Export password-protected backups from Settings before important changes. Uninstalling the app removes its local data; installing an update with the same package and signing key preserves it.

PC preview records and phone records are separate. Move data between them using encrypted backup files and the same backup password. No automatic synchronization occurs.

## Build

Double-click **BUILD APK.cmd** to build and run the financial unit tests using the project-local Java, Android SDK and Gradle tools. Android Studio can also open this folder. The first build on a fresh environment needs dependencies; this workspace has its toolchain installed in `.tools`.

See `docs/BUILD_AND_RUN.md`, `docs/PRIVACY_MODEL.md` and `docs/TESTING.md` for details.
