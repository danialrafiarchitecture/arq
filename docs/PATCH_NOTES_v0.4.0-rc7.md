# ARQ v0.4.0-rc7 (versionCode 34) — Milestone 2 Release Notes

## Scope Delivered
Milestone 2 delivers the on-device AI overhaul across three pillars: a **Gemma 4-only Model Catalog with Device RAM Compatibility**, the **Offline Financial Advisor Engine & Advisor Mode**, and **2-Tier Hybrid AI Auto-Capture**.

### 1. Gemma 4-Only Model Catalog & RAM Compatibility (`AiModels.kt`, `LocalAi.kt`, `AiScreens.kt`, `V6PreferenceMenus.kt`, `SherpaAsrEngine.kt`)
- **Removed Qwen3 LLM Chat Models**: Removed `Qwen3 1.7B INT4` (`medium`) and `Qwen3 0.6B INT4` (`light`) from `AiModels.all`. Legacy `"light"` / `"medium"` / `null` preferences safely fall back to `AiModels.quality` (`Gemma 4 E2B`). *(Note: Sherpa-ONNX offline speech-to-text ASR packs in `AsrModels.kt` remain separate from LLM chat models.)*
- **Gemma 4 E2B & Gemma 4 E4B Catalog**:
  - `quality` (**Gemma 4 E2B**, `2B · Balanced`): `gemma-4-E2B-it.litertlm`, `2,588,147,712` bytes, SHA-256 `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c`, `16,384` context, multimodal, `minRamGb = 6`, `recommendedRamGb = 8`.
  - `pro` (**Gemma 4 E4B**, `4B · High-RAM`): `gemma-4-E4B-it.litertlm`, `3,659,530,240` bytes, LFS SHA-256 `0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0`, pinned to commit `f254b5ba6e36f7d89cc7892e268e9877bc20f0a0` (`https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/f254b5ba6e36f7d89cc7892e268e9877bc20f0a0/gemma-4-E4B-it.litertlm`), `32,768` context, multimodal, `minRamGb = 10`, `recommendedRamGb = 12`.
- **Device RAM Detection & Honest Warnings**: Added `LocalAi.deviceRamGb(context)` (via `ActivityManager.MemoryInfo.totalMem`) and updated `AiSettings` / `V6AiSettingsHome` to display detected device RAM and amber/coral OOM risk warnings recommending Gemma 4 E2B when `deviceRamGb < minRamGb`, while keeping model-specific download, import, and delete flows cleanly separated. Updated `SherpaAsrEngine.kt` (`AsrCoordinator`) to detect whichever Gemma 4 multimodal model (`quality` or `pro`) is installed.

### 2. Offline Financial Advisor Engine & Gemma 4 Advisor Mode (`FinancialAdvisorEngine.kt`, `IntentArbitrator.kt`, `ContextualFinance.kt`, `AgentOrchestrator.kt`, `ModelFirstTurn.kt`, `BudgetPlanLanguage.kt`)
- **Full 4-Month Ledger Dossier (`FinancialAdvisorEngine.buildDossier`)**: Hydrates the resolved target month plus the last 3 completed calendar months (income, detected salary, net spending, surplus/deficit, savings rate `%`), full category MoM breakdown with top merchants, live account balances (`totalLiquidCash`, `totalSavings`, `totalCreditDebt`, `totalPayLaterDebt`, `netWorth`), active/overdue unpaid obligations (`FinancialObligations.read`), goals pace, and emergency runway (`FinancialReport.create`).
- **3 Savings-First Budget Scenarios**: Computes `CONSERVATIVE`, `BALANCED`, and `SAVINGS_FOCUSED` scenarios supporting both explicit Rupiah targets and qualitative targets (e.g., `"nabung minimal beberapa juta"`, `"nabung sebanyak mungkin"`), protecting unpaid bills and essential categories before proposing discretionary cuts and disclosing missing income or sparse prior history honestly.
- **Advisor Routing, Evidence Grounding & Multi-Turn Context**: Added `ArbitratedIntent.FINANCIAL_ADVISORY`, `toStructuredFactsMap` (whole-Rupiah formatting), `registerEvidence` (so `AgentTools.render` validates dossier figures), `renderOfflineAdvisory` fallback when no local model is installed, `monthlySummary` in `AgentOrchestrator.facts`, and `advisoryMode` in `ModelFirstTurn` (`45s`/`75s` budget, `1024` output tokens, structured ID/EN narration).

### 3. 2-Tier Hybrid AI Auto-Capture (`AutoCapturePolicy.kt`, `CaptureAiFilter.kt`, `CaptureAndroid.kt`, `CapturePersistence.kt`, `CaptureScreens.kt`)
- **Tier 1 — Zero-RAM Hardened Background Filter**: Fixed the promo bypass where `"berhasil"` or `"diterima"` let marketing notifications pass; added Indonesian promo/voucher/cashback/limit/reminder/OTP/login/maintenance regexes returning `"Promotional or non-transaction notification"` while keeping legitimate payments intact; sharpened merchant/type extraction for `myBCA`, `BCA mobile`, `Livin' by Mandiri`, `wondr by BNI`, `BRImo`, `Bank Jago`, `SeaBank`, `GoPay`, `OVO`, `DANA`, `ShopeePay`; added `BRImo`, `OVO`, `SeaBank`, `blu by BCA`, and `Jenius` to `CaptureSources.known`.
- **Tier 2 — Foreground-Only Batch Gemma Filter & Review UI**: Created `CaptureAiFilter` (`CaptureAiMetaStore` AES-256-GCM sidecar keeping Room DB on `version = 14` with zero schema migration), `buildPrompt`, `parseVerdict` (enforcing strict account/category/whole-Rupiah invariants), and `refinePendingBatch` (up to 8 pending candidates in foreground `NotificationCenterScreen`, calling `ai.release()` in `finally`). Added `AI_FILTERED_PROMO` handling, collapsible `"Filtered promos (N)"` / `"Promo terfilter (N)"` drawer with restore/dismiss actions, `"AI Verified Draft"` chips, and 2-Tier Hybrid settings copy.

## Verification Summary
- **Unit Tests (`.\gradlew.bat testDebugUnitTest --console=plain`)**: **474 / 474 PASSED** across **67 test suites** (`0 failed, 0 errors, 0 skipped`), including:
  - `AiModelsTest`: 3 / 3
  - `FinancialAdvisorEngineTest`: 12 / 12
  - `CaptureAiFilterTest`: 29 / 29
  - `CapturePolicyTest`: 17 / 17
  - `HardeningScenarioTest`: 68 / 68 (covers `IntentArbitrator`, `ContextualFinance`, `BudgetPlanningEngine`)
  - `P0AiReliabilityRecoveryTest`: 12 / 12
  - `Rc3PersonalizationTest`: 11 / 11
  - `Release2FinanceTest`: 5 / 5
  - `FinancialAgentTest`: 25 / 25
  - `MyBcaCaptureParserTest`: 10 / 10
  - `MobileCaptureSavingsTest`: 9 / 9
- **AI & `AGENTS.md` Invariant Audit**:
  - Zero Qwen3 models remain in `AiModels.kt`.
  - Zero background AI in `AutoCaptureService` / `CaptureAndroid.kt`; `CaptureAiFilter.refinePendingBatch` runs solely in foreground `NotificationCenterScreen` and calls `ai.release()` in `finally`.
  - Zero package-name-only account guessing in `CaptureAiFilter.parseVerdict` (`resolveAccountWithInvariant` requires explicit `bindingAccountId` or literal account/provider name in evidence text) and zero auto-commit to `LedgerDao` from AI filter or advisor.
  - `LedgerDatabase` remains on `version = 14` (no destructive Room migration).
- **Emulator Instrumented Tests (`Medium_Phone_API_37.0`, `deviceTest`)**:
  - `V6UiTest`: **15 / 15 PASSED**
  - `V6ConsistencyTest`: **6 / 6 PASSED**
  - `V0311UiTest`: **7 / 7 PASSED**
  - `CaptureRepositoryTest`: **15 / 15 PASSED**
  - `OnePatchMigrationTest`: **1 / 1 PASSED**
  - `V023MigrationTest`: **1 / 1 PASSED**
  - `V0311cInsetTest`: **11 / 11 PASSED**
  - `CaptureUiTest` (non-fixture subset): 5 / 7 passed in batch (`a`, `b`, `f`, `g`, `z`) and `cRejectMovesToReadAndKeepsFinancialSnapshotEqual` passed 1 / 1 when run individually; `hUnavailableNotificationHasAResolvedDestination` failed against pre-existing `"Detection unavailable"` copy for `capture:*` deep links (`CaptureScreens.kt:264`), `dNotificationDenialStillPersistsTheInbox` triggers an Android 37 OS SIGKILL when revoking `POST_NOTIFICATIONS` mid-process, and `e`/`i` require the separate `:captureFixture` APK.
  - **Hardware Limitation Note**: Live `.litertlm` model suites (`P0GemmaRealModelTest`, `Release2RealModelTest`, `V030ModelTest`, `V0307DeviceAgentTest`, `OnePatchAgentEvaluationTest`, `OnePatchConstrainedOutputTest`) were not executed on the 4 GB `Medium_Phone_API_37.0` emulator because live 2.59 GB (`Gemma 4 E2B`) / 3.66 GB (`Gemma 4 E4B`) `.litertlm` weights require an 8–12+ GB physical Android device. The 4 GB emulator verified orchestration, offline fallback, RAM detection/warning UI, Room migrations, and Auto-Capture repository/UI flows.
- **Visual QA & Logcat**: Inspected `dark-AI-install.png`, `dark-Local-AI.png`, `dark-Auto-Capture.png`, and `ask-oled.png` — verified Gemma 4 E2B/E4B-only catalog, `Device RAM: ~4 GB` + OOM warning cards, zero Qwen3 remnants, 2-Tier Hybrid Auto-Capture copy, and Ask arq. OLED layout with zero text overlap/clipping and zero `AndroidRuntime:E` fatal exceptions in logcat.
- **Signed Release APK**: `deliverables/ARQ-v0.4.0-rc7/arq. v0.4.0-rc7.apk` (`206,193,264` bytes, SHA-256 `B2E29F1FA4C8C9BEDFB2809DFF0339BF11F0140D3A96D50DF73515D2138BA743`).
- **Distribution Note**: Local `debug.keystore` signing and ADB/emulator tests verify build and functional integrity only and do not represent Google Play Protect approval or distribution clearance.
