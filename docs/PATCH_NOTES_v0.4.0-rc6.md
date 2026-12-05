# ARQ v0.4.0-rc6 (versionCode 33) — Milestone 1 Release Notes

## Scope Delivered
Milestone 1 covers Basic Functionality reliability fixes, Full UI & Brand Identity overhaul, Physical ATM Bank Cards, Continuous Navigation Transitions, Unified Settings Hierarchy, Built-in Phone Calendar Sync, Flow Financial Health Scorecard, and Executive PDF Report v2.

### 1. Basic Functionality & Bug Fixes
- **Voice Status Popup Auto-Hide Fix** (`OfflineVoice.kt`, `AiScreens.kt`): Reset transcribing state and `VoiceCaptureUiState` before dispatching transcript text and on composable disposal so the spinner never gets stuck after recording ends.
- **10-Second Auto-Hide Grace Timer** (`AutoHidePolicy.kt`, `MainActivity.kt`): Amounts remain visible when switching briefly to another app (<10 seconds) and automatically re-hide after 10 seconds in the background.
- **Zero-Decimal Display & Input Auto-Rounding** (`DisplayMoney.kt`, `Domain.kt`, `MoneyInput.kt`, `Forms.kt`, `V6Foundation.kt`, `V6Appearance.kt`, `V6FlowGraph.kt`, `ReportDocument.kt`): Removed all Show/Hide Decimals toggles (`#` icon and Appearance toggle). Whole-Rupiah formatting is used consistently; fractional cents entered in forms remain accepted and round `HALF_UP` to the nearest Rupiah.
- **Built-in Phone Calendar Sync** (`AndroidCalendarSync.kt`, `AndroidManifest.xml`, `SettingsAndImport.kt`, `Screens.kt`, `LedgerViewModel.kt`): One-way sync of active bills/installments into a dedicated `"arq."` Android local calendar via `CalendarContract`. Privacy-safe generic titles by default (optional toggle to include bill name & amount).

### 2. UI, Brand Identity, Motion & Physical ATM Cards
- **`arq.` Ambient Glow & Press Micro-Interactions** (`ArqIdentityChrome.kt`, `MainActivity.kt`): Subtle top radial ambient glow shifting smoothly across root destinations while preserving Obsidian + Warm Gold DNA and gradient footer fades.
- **Continuous Connected Root Transitions** (`V6PageTransition.kt`): Full-width lateral push/pull transitions between `Wallet`, `Flow`, `Plan`, and `Ask arq.` matching `V6Dock` capsule motion.
- **Physical Bank & E-Wallet ATM Cards** (`ArqBankCard.kt`, `V6WalletPlan.kt`, `V6AccountsGoals.kt`, `V6Details.kt`, `Forms.kt`): 18 Indonesian bank/e-wallet presets (BCA, Mandiri, BNI, BRI, BSI, CIMB Niaga, Bank Jago, SeaBank, Jenius, blu, Permata, OCBC, GoPay, OVO, DANA, ShopeePay, LinkAja, Kredivo) + 12 custom card finishes stored in `Account.icon` (`card:<id>`), featuring EMV chip vectors, procedural card textures, and live preview in Account Editor.
- **Header & Settings Cleanup** (`MainActivity.kt`, `ArqScreens.kt`, `V6Preferences.kt`, `SettingsAndImport.kt`, `V6Appearance.kt`, `CaptureScreens.kt`): Removed duplicate Calendar icon on `Plan`, moved `Transactions` `+` cleanly to the top bar, standardized `V6PreferenceGroup` eyebrow hierarchy, rebuilt `Profile` with initials preview & summary, and simplified `Auto Capture` with collapsible advanced matching & diagnostics.
- **Ask arq. Chat UI Overhaul** (`AiScreens.kt`, `V6AskChrome.kt`): Right-aligned compact user bubbles, editorial `arq.` assistant layout, and multiline composer (1–4 lines).

### 3. Flow Analytics & Executive PDF Report v2
- **Flow Financial Health Scorecard** (`FlowHealthAnalytics.kt`, `V6Flow.kt`): Added Savings Rate + band, Daily Safe-to-Spend / Daily Avg, Projected Month-End Burn Rate, Emergency Runway / Debt Load, 50/30/20 Needs/Wants/Savings visual bar, Top 3 MoM Category Movers, and data-grounded Health Score (0–100).
- **Executive PDF Report v2** (`ReportDocument.kt`): Branded Obsidian-Gold header, 4 KPI hero cards, Cashflow Comparison horizontal bars, Top Spending Categories bar chart, Health Indicators table, Zebra-striped Budget Variance table, and Action Plan callout box (preserving `ReportPrivacy.REDACTED` zero-leak contract).

## Verification Summary
- **Unit Tests (`./gradlew testDebugUnitTest`)**: **426 / 426 PASSED** across 64 test suites (0 failed, 0 skipped), including new tests `AutoHidePolicyTest`, `BankCardCatalogTest`, `AndroidCalendarSyncTest`, and `FlowHealthAnalyticsTest`.
- **Emulator Instrumented UI Tests (`Medium_Phone_API_37.0`, `deviceTest`)**: **28 / 28 PASSED** (`V6UiTest`, `V6ConsistencyTest`, `V0311UiTest`).
- **Visual QA**: Inspected rendered emulator screenshots (`dark-Profile.png`, `dark-Reminders.png`, `ask-oled.png`).
- **Signed Release APK**: `deliverables/ARQ-v0.4.0-rc6/arq. v0.4.0-rc6.apk` (`205,524,706` bytes, SHA-256 `A7D8B1A6702F18CEA467726381DA6CD1069E421AC8DAF906D40163B2EE5F16B8`).
- **Note**: APK signature (`debug.keystore`) and ADB/emulator tests verify local build integrity only and do not represent Google Play Protect approval.

## Milestone 2 (Pending — `0.4.0-rc7`)
- Gemma 4-only model picker (`Gemma 4 E2B` & `Gemma 4 E4B`, removing Qwen3 0.6B/1.7B).
- Full multi-month ledger hydration & long-form Financial Advisor mode in Ask arq.
- 2-Tier Hybrid AI Auto-Detection (zero-RAM background promo/spam pre-filter + foreground batch Gemma classification).
