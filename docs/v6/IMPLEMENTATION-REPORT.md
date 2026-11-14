# V6 native implementation checkpoint — 14 November 2026

This is an internal checkpoint, not a completed release or a claim of exact parity for all 244 design frames. Continue on `integration/ARQ-V6-UI`.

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
- Compare stacked-card motion and all transitions with the HTML timing/geometry; verify reduce motion and alternate dimensions/font scales. Physical refresh rates are unverified.
- HTML runtime interaction remains unverified: local preview was unreachable from the remote in-app browser and Chrome Computer Use access was denied. The actual HTML/CSS/JS was read directly; no alternate automation bypass was used.
- Camera hardware, One UI rendering and real-device upgrade remain unverified for V6. Request confirmation before USB QA and preserve/clean up owned test artifacts.
- The newly requested launcher/notification refinements and restricted 2×1 Ask widget are the next isolated checkpoint; they are not included in the tests above.

## Additional native screens

The user explicitly authorized adding design states missing from the app, and creating necessary native-only states using the same V6 language. Native-only account adjustment reason/history, unsupported-file/permission/model errors, stale reviews, paid-plan restrictions and erase acknowledgement therefore remain functional rather than being replaced by prototype success simulations.
