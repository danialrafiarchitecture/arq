# ARQ v0.4.0-rc8 (versionCode 35) — AI Activity Visibility & Fast-Filter Auto-Capture

## Scope Delivered
Release candidate `0.4.0-rc8` (`versionCode = 35`) adds global visibility and instant cancellation for every on-device AI activity, and streamlines Tier 2 Auto-Capture sorting so clear banking notifications resolve deterministically in milliseconds while only genuinely ambiguous notifications invoke Gemma.

### 1. Active AI Heads-Up Notification & Global Floating Status Pill (`AiTaskService.kt`, `AndroidManifest.xml`, `LocalAi.kt`, `LedgerViewModel.kt`, `AiVisuals.kt`, `SmartImport.kt`, `MainActivity.kt`, `values/aiux_strings.xml`, `values-in/aiux_strings.xml`)
- **Active AI Heads-Up Notification (`AiActiveNotifier` & `AiActiveStopReceiver`)**: Added a dedicated silent `IMPORTANCE_HIGH` progress notification (`CHANNEL_ID = "ai-active-popup"`, `NOTIFICATION_ID = 7305`, `VISIBILITY_PRIVATE`, `CATEGORY_PROGRESS`, `setOnlyAlertOnce(true)`) with an inline **Stop / Hentikan** action routed through `AiActiveStopReceiver` (`exported="false"`), plus `AiTaskService.stopActive(context)`.
- **`LocalAi.activeTask` Activity Lifecycle**: Added `ActiveAiTask` and `StateFlow<ActiveAiTask?>` (`activeTask`), `beginActivity(...)`, `updateActivity(...)`, `endActivity()`, and `activityLabel` parameters on `infer(...)` / `transcribe(...)`, wiring clean dismissal on completion, cancellation (`cancel()`), and `release()`.
- **Global Floating Status Pill (`V6LedgerApp`)**: Added a floating `v6-ai-active-pill` in `MainActivity.kt` docked above `V6Dock` (or bottom safe area on detail screens) with a pulsing `Lavender` indicator (honoring `LocalV6ReduceMotion`), live task title/detail, and a one-tap **Stop / Hentikan** action across Ask arq., `OverviewNarrative.generate(...)`, `LocalDocuments` import, voice transcription, and Auto-Capture Tier 2 sorting.

### 2. Lighter & Faster Tier 2 Auto-Capture Sorting (`CaptureAiFilter.kt`, `CaptureScreens.kt`)
- **Zero-AI Deterministic Fast Pass (`needsAiTriage`, `deterministicEnrich`)**: Up to `MAX_FAST_BATCH = 24` clear Tier 1 transactions skip model loading altogether (`<5 ms`), resolving categories via `rules` / `Finance.category` (leaving `Transfer` category blank) and keeping strict account invariants (`bindingAccountId` or unique literal `accountLiterallyInEvidence` — never inferring financial accounts from source package).
- **Single-Shot Compact Batch Gemma Triage (`buildBatchPrompt`, `parseBatchVerdicts`, `selectFastPack`)**: Reduced AI batch cap from `8` to `MAX_AI_BATCH = 4` with `AI_BATCH_TIMEOUT_MS = 25_000L`, preferring `AiModels.quality` (`Gemma 4 E2B`) when installed, executing **one** `ai.infer(...)` call over a compact `#N|PROMO|...` / `#N|TX|...` / `#N|UNSURE|...` prompt while reporting live progress via `ai.beginActivity(...)` and cleaning up `ai.endActivity()` + `ai.release()` in `NonCancellable` `finally`.
- **UI & Cancellation Alignment (`CaptureScreens.kt`)**: Updated notification filter progress cap to `minOf(unrefined, 4)`, updated filtering copy, and wired the cancel button to `vm.ai.cancel(); vm.ai.endActivity(); aiBatchJob?.cancel()`.

## Verification Summary
- **Full Debug Unit Tests (`.\gradlew.bat :app:testDebugUnitTest --offline --console=plain`)**: **483 / 483 PASSED** across **68 test suites** (`0 failed, 0 errors, 0 skipped`), including:
  - `AiActiveNotifierTest`: **4 / 4 PASSED** (`constants`, `ActiveAiTask`, `resolveProgress`, `resolveDetail`)
  - `CaptureAiFilterTest`: **34 / 34 PASSED** (includes `t30`–`t34` covering `needsAiTriage`, `buildBatchPrompt`, `parseBatchVerdicts`, and `deterministicEnrich`)
  - `LocalizationResourcesTest`: **3 / 3 PASSED**
  - `AiModelsTest`: **3 / 3 PASSED**, `FinancialAdvisorEngineTest`: **12 / 12 PASSED**, `CapturePolicyTest`: **17 / 17 PASSED**, `HardeningScenarioTest`: **68 / 68 PASSED**
- **Emulator Instrumented Tests (`Medium_Phone_API_37.0`, `deviceTest`, `emulator-5554`)**:
  - `V6UiTest`: **15 / 15 PASSED**
  - `V6ConsistencyTest`: **6 / 6 PASSED**
  - `V0311UiTest`: **7 / 7 PASSED**
  - `CaptureRepositoryTest`: **15 / 15 PASSED**
  - *(43 / 43 PASSED in batch; `OnePatchUiTest.backgroundNotificationsAndTransactionAmountsFollowSavedPreferences` also passed after updating `aiux_task_title` expectations, while 2 pre-existing legacy `OnePatchUiTest` assertions for `'Jenis transaksi lain'` and `72.0.dp` shutter width remain from pre-V6 UI.)*
  - **Logcat & Cleanup**: Zero `AndroidRuntime:E` crashes observed; temporary `com.ledgerai.personal.benchmark` and `.test` packages uninstalled and emulator stopped cleanly after testing.
- **Test Expectation Updates (`androidTest`)**: Updated `OnePatchUiTest.kt` (`aiux_task_title` string expectation) and `V6ReleaseUpgradeTest.kt` (`35L` / `"0.4.0-rc8"`).

## Signed Release APK & Integrity
- **APK Deliverable**: `deliverables/ARQ-v0.4.0-rc8/arq. v0.4.0-rc8.apk` (`206,226,036` bytes)
- **SHA-256**: `D40F5DC5F21D78E07E2699AE2669E08C094F03A29CD39B17A746AC2ABA226511`
- **Signature Verification (`apksigner verify --print-certs`)**: Verified with existing update signing certificate SHA-256 `fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87`.

## Limitations & Distribution Disclosures
- **Emulator Hardware Limitation**: The 4 GB `Medium_Phone_API_37.0` emulator cannot execute live 2.59 GB (`Gemma 4 E2B`) or 3.66 GB (`Gemma 4 E4B`) `.litertlm` model inference; emulator QA covers UI navigation, Auto-Capture persistence/repository invariants, and localized notification/status logic without live LLM weights.
- **Distribution Status**: Local `debug.keystore` signing, unit/instrumented tests, and ADB installation verify local build integrity only and do **not** constitute Google Play Protect approval or distribution clearance.
