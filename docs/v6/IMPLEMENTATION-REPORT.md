> Latest: [v0.3.1.1 report](V0.3.1.1-REPORT.md) and [Settings/motion audit](V0.3.1.1-SETTINGS-AND-MOTION-AUDIT.md). Older candidate results below remain historical.

> Current update: see [V0.3.1-REPORT.md](V0.3.1-REPORT.md) for version0.3.1/code22 corrections and actual verification. The candidate-specific results below are historical.

# V6 native implementation checkpoint — updated 15 November 2026

This is the source report for signed candidate **0.3.0.9-v6-rc1**, not a completed exact-parity release for all 244 design frames. Continue on `integration/ARQ-V6-UI`.

## Candidate delivery checkpoint

The latest build/lint passed; 284 JVM tests passed. Native UI/financial/migration suite: 25/25; process-death prepare/recover: both passed; smaller viewport/font tests: 3/3. Old signed RC2 upgrade and final rebuilt candidate preservation check passed on the owned emulator. Real S25 separate-widget chat/correction/review/save/recall and final receipt vision passed. No primary-phone upgrade was performed. All phone/emulator test packages and copied phone model/logs were removed; the owned emulator stopped. Full evidence, failures and limits are in QA-REPORT.md.

Latest source changes: `app/build.gradle.kts` sets candidate identity/default V2; `MainActivity.kt` and `QuickAskActivity.kt` guard Android 9 API access and consume explicit V6 insets; `AiSkills.kt` and `AgentOrchestrator.kt` add conservative printed-wallet evidence recovery. Added `V6PhoneWidgetTest.kt`, `V6ReleaseUpgradeTest.kt` and `ReceiptPaymentEvidenceTest.kt`. Earlier integrated V6 files and their feature owners remain mapped in SCREEN-MAPPING.csv.

The local deliverable contains the signed APK, checksum/identity/source manifest and architecture/implementation/migration/QA/changelog reports. No APK is committed to Git. The app is not installed over the phone's primary package automatically. It retains schema10, financial IDs/relationships, existing model assets, legacy contracts and existing signing identity.

Remaining work is explicit: exact per-frame parity, dedicated V6 insight/category-report/period layouts, rare states/icons and unverified physical capture/One UI/refresh/Doze behavior. This delivery must be described as a candidate, not completion of every original V6 acceptance criterion. Sections below retain historical checkpoint evidence; their older test counts/no-phone statements do not describe the latest run.

## Latest continuation — 15 November

- Restricted Ask now hosts the existing document import, transaction detail/edit, linked plan review/edit/delete/payment and transaction form inside its private task. Chat/voice/photo use the same assistant components and financial engine; unrelated main-menu navigation stays blocked.
- Document inference uses the existing bounded foreground request lifecycle; leaving its UI cancels the owned request. Text-only models use OCR rather than receiving an unsupported image. Existing model files/settings are retained.
- Wallet stack now follows the HTML changeHero geometry: 680ms, outgoing ±250dp/rotation/scale .91, incoming ±35dp/scale .94, bottom-center origins, future card colors/labels and reduced motion. Visible cards remain actionable. The insight card uses the existing grounded narrative/cache instead of relabeling a cash-flow amount as insight.
- Root Wallet metrics and root record rows follow the compact outlined/row treatment; the Record action uses the yellow pill. Plan tiles/rows retain their real native navigation.
- Latest user correction applied app-wide for bright cards: dark primary/secondary ink, correct inherited monetary color, summary labels/captions, Savings cards, featured budgets, onboarding and retained legacy yellow hero. Light secondary text is darker. See CONTRAST-AUDIT.md.
- QA screenshot timing corrected; old lagging captures are not treated as visual proof. Latest verification: **281 JVM tests and 22/22 UI tests passed**. See QA-REPORT.md for actual scope, durations and open gates.

## Implemented in this checkpoint

- Native Wallet / Flow / Plan / Ask navigation, shared Inter typography, Light/OLED tokens, edge fades, dock, grouped menus, summary amount controls and responsive monetary text. Existing financial APIs and tool route names are retained.
- HTML-derived overlay Flow chart: cumulative same-day comparisons, prior month/three-month average, smooth cubic paths, grain, scrub, readout, compact comparison table and accessibility actions. Values come from the ledger; transfers/principal are not spending.
- Ask landing, one-line composer, attachment sheet, actual five-session history drawer, lifecycle-aware aurora and inline native AI drafts. A small CSS-gradient asset avoids recomputing a blur each frame; it contains no user image or UI screenshot.
- Native account detail, dedicated interest/fees and credit settings, audited balance reconciliation, budget envelope grid/detail, allocation moves/history, goals, bills timeline/payment history, credit statements, loan detail/schedule and personal debt entry points.
- Shared full-screen editors, date/month selection, split editor, immutable transaction review, duplicate review and callback-driven saved state. New drafts and persisted edits keep distinct stale-record expectations. No financial write happens when opening or reviewing a draft.
- Native camera photo review before OCR/vision, retake and temporary-capture ownership cleanup. Gallery originals are never deleted. Import choices/guide expose actual CSV/TSV/XLSX/PDF limitations.
- Nested preference groups, appearance/language, backup/restore/export, model settings/capabilities/benchmark/feedback and pending/received cashback. Destructive plan confirmation displays actual linked-record counts.

## Verification actually performed

- Offline build: `testDebugUnitTest assembleDeviceTest assembleDeviceTestAndroidTest -ParqTestBuildType=deviceTest`; latest batch succeeded in 26 seconds.
- 281 JVM tests passed. This includes existing financial tests and eight V6 chart/navigation tests.
- Latest disposable-emulator `V6UiTest`: **9/9 passed in 92.512 seconds**. Routes, eleven transaction types, secondary editor/review fixtures, both themes, privacy/decimals, chart scrub, allocation history, no auto-save and one explicitly confirmed synthetic write were exercised. The confirmed fixture was soft-deleted afterward and the prior visible ledger was asserted unchanged.
- A prior matrix run had one navigation timing failure; the isolated recheck passed. The test now waits for the destination state rather than asserting during its transition. The complete subsequent suite passed.
- Reference exports: all 122 OLED design trees read, 244 Light/OLED frames exported and contact sheets inspected. Exporting a reference is not functional QA.
- Only `emulator-5580` and `com.ledgerai.personal.benchmark`/its instrumentation package were used. No phone/primary app was installed, altered or tested in this checkpoint.

## Still open before release

- Finish the per-state visual comparison, scroll/keyboard states, uncommon validation/permission failures and remaining presentation differences. Rendering a native route is not proof of exact visual parity.
- Wallet stack timing/geometry and reduced motion now have focused passing tests; other transitions, alternate dimensions/font scales and physical refresh rates still need verification.
- HTML runtime interaction remains unverified: local preview was unreachable from the remote in-app browser and Chrome Computer Use access was denied. The actual HTML/CSS/JS was read directly; no alternate automation bypass was used.
- Camera hardware, One UI rendering and real-device upgrade remain unverified for V6. Request confirmation before USB QA and preserve/clean up owned test artifacts.
- Launcher/notification refinements and the restricted 2×1 Ask widget are implemented in subsequent checkpoints. Their actual tests and remaining device/model limits are documented separately; the older nine-test result above predates them.

## Additional native screens

The user explicitly authorized adding design states missing from the app, and creating necessary native-only states using the same V6 language. Native-only account adjustment reason/history, unsupported-file/permission/model errors, stale reviews, paid-plan restrictions and erase acknowledgement therefore remain functional rather than being replaced by prototype success simulations.
