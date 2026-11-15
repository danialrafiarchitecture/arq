> Current update: see [V0.3.1-REPORT.md](V0.3.1-REPORT.md) for version0.3.1/code22 corrections and actual verification. The candidate-specific results below are historical.

# V6 implementation audit — 14 November 2026

Status: WORK IN PROGRESS. This is not release approval or a claim of 244-screen parity.

## Baseline and compatibility

- Read README, 03-spesifikasi and 03b-inventaris before implementation; opened V6 and V3 in FigCraft.
- Fetched origin. Latest main was `0ee3dbc`; preserved the later RC2 source and compatibility work at `6820adca` rather than replacing it with older main. Branch `integration/ARQ-V6-UI` descends from that checked integration.
- Baseline `testDebugUnitTest assembleDeviceTest --offline` succeeded on the existing local Java21/Gradle8.10.2 toolchain, with all tasks already current. This is reproducibility evidence, not a fresh device/financial regression run.
- Kotlin2.2 compiler with Kotlin2.0 source metadata; Compose BOM2024.12.01/Material3; Activity/FragmentActivity and ViewModel/StateFlow. Navigation is a saved string stack plus reviewed modal state, with legacy tool/deep-link route names.
- Room schema10, SQLCipher4.9.0, Android Keystore key, explicit migrations1→10, no destructive fallback. Existing financial IDs/values/relations and reviewed write/idempotency repositories are retained. No V6 schema change planned.
- LiteRT-LM0.16.0, existing local model files, agent adapters/native skills, bounded inference, five chat sessions, editable transcript, MLKit OCR/PDFBox/XLSX parser retained. V6 does not train/replace the model or infer new production capabilities from a demo.
- Camera/audio/notification/biometric permissions, short foreground AI task service, WorkManager reminders, backup/restore review remain native. Manifest actually includes INTERNET and ACCESS_NETWORK_STATE; do not repeat older README claims that there is no network permission. Local inference/ledger do not require a cloud AI service.
- Original arq_mark and SF assets retained; actual Inter 400/500/600/700 fonts extracted from HTML V6 and bundled with OFL 1.1. Coolicons handover SVGs become native vectors; official MIT notice is included. Icons not present in that subset remain existing original vectors until matched to verified source assets.

## Design evidence and navigation contract

`SCREEN-MAPPING.csv` enumerates all122 states with both FigCraft IDs (244 frames), code owners, navigation and current verification status. FigCraft source metadata incorrectly assigns route196 to the last overlay variants; names/inventory/latest V6 JS take precedence. Source trees read for122 OLED states and244 frames exported for local comparison; an export is not interaction QA.

V6 roots: Wallet (legacy Home), Flow (legacy Insight), Plan (legacy More alias), Ask arq. (legacy Assistant). All features remains nested under Wallet/Plan. Categories own merchant rules; account detail owns reconciliation; Settings owns preferences. Legacy tool names continue to resolve through adapters. Full-screen transaction detail opens the existing validated editor; unknown or deleted IDs must show an honest unavailable state.

## Financial and privacy constraints

- Long values are hundredths of IDR; display decimals never round stored money or affect exports/AI validation. Transfer/savings/principal flows are excluded from income/spending. Refunds reduce net spending; budget consumption remains gross by its existing domain rule.
- Net worth uses Finance.netWorth, including recorded personal principal; it is not a bank-synced balance and is not necessarily the sum of every account. Account inclusion flags stay authoritative.
- New Flow chart compares cumulative same-day values in current/prior/previous3 months, clips future days and handles short months. Its averaged display series never becomes a financial write.
- Visibility masks monetary strings and chart accessibility output; forms preserve actual reviewable amounts. A single paired hide/decimals control belongs on each relevant page summary, absent inside transaction forms/detail.
- Destructive actions retain confirmation and plan deletion ownership. AI drafts/reviews continue to use existing validation and commit checks. No generated prose can authorize a write.
- Capture photos remain temporary app cache; imported gallery/files stay owned by the user. No personal assets/model/ledger/feedback are staged into Git.

## Actual features absent/underspecified in the drawings

Balance adjustment history, paid-installment restrictions, recurrence exceptions/anchors, strict duplicate/stale review checks, model/runtime failures/thermal deferral, CSV/XLSX/PDF size/format limits, encrypted restore replacement, local notification permission denial and category merge/rename integrity need native states even where the prototype is abbreviated. They remain reachable via the relevant detail or settings menu.

## Design states not yet proven by existing code

The existing allocations entity stores dated category moves and is now exposed by the history page. Monthly allocation creation timestamps and a complete edit audit are not stored and are not invented. Forecast claims, automatic bank connectivity, generic correction of every arbitrary file, biometric hardware and actual inference/loading durations are not inferred from the preview. Guidance must state actual limits. No simulated 'saved' or 'file ready' timer is implemented.

## Verification plan and current blocker

Check source/financial regression, native route/state tests, theme/amount semantics, keyboard/safe insets, chart gestures/accessibility, root navigation, nested forms, scanner/error/loading and motion in a disposable emulator. Record screen size/font scale/refresh simulation explicitly; no phone testing without user confirmation and no modification of the primary ledger.

HTML source read directly. Its runtime was not verified: IAB could not access the PC loopback preview; Computer Use denied Chrome access. User was informed. This does not block native code work; HTML interaction/motion parity remains an explicit open gate. No alternate automation bypass is used.
