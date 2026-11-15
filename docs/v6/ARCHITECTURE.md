> Latest: [v0.3.1.1 report](V0.3.1.1-REPORT.md) and [Settings/motion audit](V0.3.1.1-SETTINGS-AND-MOTION-AUDIT.md). Older candidate results below remain historical.

> Current update: see [V0.3.1-REPORT.md](V0.3.1-REPORT.md) for version0.3.1/code22 corrections and actual verification. The candidate-specific results below are historical.

# ARQ V6 release candidate architecture

Candidate: 0.3.0.9-v6-rc1, versionCode 21. This is an integrated native Android candidate, not a claim of exact visual parity across every design state.

## Native presentation and navigation

Kotlin/Jetpack Compose, Material3 and ViewModel/StateFlow retain the existing financial repositories. MainActivity uses the V6 four-destination dock: Wallet, Flow, Plan and Ask. Legacy route names resolve through V6Navigation. Secondary account, transaction, budget, bill, goal, loan, calendar, import, category and settings screens retain their actual native operations. Full-screen editors distinguish new drafts from persisted edits and preserve stale-record checks.

V6 components supply Inter typography, warm Light/OLED surfaces, original arq brand vectors, licensed Coolicons, transparent edge fades, amount visibility/decimal controls, vertically stacked wallet cards and an interactive cumulative Flow comparison. Motion follows the inspected HTML durations/geometry and respects reduced motion. Rendering/reference export is not proof of every animation or error-state match.

## Private Ask entry

The 2×1 pill widget opens QuickAskActivity in its own task. It skips the application's biometric gate only; a locked Android device remains locked. It shares AskArq, LedgerViewModel, the installed local model, editable transcript, photo normalization, skill contracts, proposals and reviewed financial writes. Related records/plans and document review stay in this task; unrelated main navigation is blocked. Back exits without unlocking MainActivity or changing its lock preference.

User-started inference uses the existing bounded foreground task service. Cancellation and completion release owned work; this is not a permanent background inference service. Temporary KEEP_SCREEN_ON in physical instrumentation is test-only and is cleared on completion.

## Agent and receipt boundaries

LiteRT-LM 0.16.0 and existing model packs remain unchanged. Ask still uses model understanding even for short chat turns. Native validators, typed skills, arithmetic and reviewed idempotent commits determine valid operations. No model-generated code/SQL or document instructions execute.

Vision uses the image and auxiliary ML Kit OCR. A payment account needs explicit printed evidence. If the model omits it, an exact labelled OCR wallet payment can resolve one unique E-wallet account. QRIS/acquirer/terminal text, duplicate names, multiple payment methods, unknown wallets or conflicting extracted claims remain unresolved. The review step remains mandatory. This is extraction/validation work, not model weight fine-tuning.

## Persistence and upgrade

Room/SQLCipher schema stays 10; explicit existing migrations, Keystore encryption, financial IDs, existing model files, legacy adapters and signing identity remain. No destructive migration, account recreation or silent balance overwrite is added. Values remain hundredths of IDR; display decimals do not change money. Transfers/savings/principal are not income/spending, refunds reduce net spending, and budget consumption retains gross-spending semantics.

The old signed RC2 and this candidate share package com.ledgerai.personal and the existing signing certificate. Emulator-only upgrade tests compare the entire canonical Snapshot plus preferences and an external-directory marker. They do not certify every user's real ledger or actual model inference after a primary-device upgrade.

## Build and evidence

Use the existing local Java 21 / Gradle 8.10.2 / Android SDK 35 toolchain. Offline candidate command:

```powershell
gradle.bat testDebugUnitTest assembleRelease assembleDeviceTest assembleDeviceTestAndroidTest lintRelease -ParqTestBuildType=deviceTest -ParqReleaseCandidate=true --offline --console=plain
```

The release-candidate property requires the existing key; it must never create a replacement. Verify package/version, certificate, non-debuggable status and SHA-256 before delivery. The local deliverable manifest binds the APK to the source commit. APKs, SDKs, models, private ledgers, feedback and raw device logs are excluded from Git.

See QA-REPORT.md, MIGRATION-REPORT.md and SCREEN-MAPPING.csv for the actual verification boundary. The current manifest contains INTERNET/ACCESS_NETWORK_STATE; local inference does not require cloud AI, but the app must not be described as lacking network permission.
