# Architecture

`MainActivity.kt` provides native Compose entry, theme, navigation and optional device authentication. `Screens.kt`, `Forms.kt` and `SettingsAndImport.kt` contain screen composition and form state. `LedgerViewModel.kt` exposes Room flows, validates mutations, orchestrates atomic bill payments and handles settings. `Domain.kt` contains deterministic money, balance, categorization, duplicate, recurrence and validation logic. `Data.kt` defines Room entities and the encrypted database. `Portability.kt` owns backup, CSV and calendar export. `DeviceFeatures.kt` runs periodic private bill reminders.

Room suspend APIs execute database work off the main thread; state updates arrive through StateFlow. SQLCipher encrypts database pages including journal data. The random key is wrapped using AES-GCM with an Android Keystore key. There is no destructive database migration fallback. Schema version 1 is exported under `app/schemas`.

Decisions: use a small application container instead of Hilt for this initial single-process app. Monetary state uses Long IDR and BigDecimal only for input expressions. Charts convert already-calculated totals to Float solely for drawing. No network permission prevents the bundled OCR library or other dependencies from sending telemetry. All AI suggestions remain drafts until confirmation.

The emulator executes the actual ARM-independent Android code and x86_64 native libraries. The APK also includes arm64-v8a native libraries for Samsung hardware. Build tools remain inside this workspace instead of requiring a global Android Studio installation.
