> Latest: [v0.3.1.1 report](V0.3.1.1-REPORT.md) and [Settings/motion audit](V0.3.1.1-SETTINGS-AND-MOTION-AUDIT.md). Older candidate results below remain historical.

> Current update: see [V0.3.1-REPORT.md](V0.3.1-REPORT.md) for version0.3.1/code22 corrections and actual verification. The candidate-specific results below are historical.

# V6 release candidate QA — 15 November 2026

Candidate: **0.3.0.9-v6-rc1 / code 21**, package com.ledgerai.personal. Status: signed, installable candidate with the checks below; **not certification of exact parity across all 244 design frames**. No failed result is counted as passed.

## Final automated verification

| Check | Actual result |
| --- | --- |
| Offline build | Final testDebugUnitTest / assembleRelease / assembleDeviceTest / assembleDeviceTestAndroidTest / lintRelease succeeded in 63 seconds. |
| JVM | **284 tests; zero failures/errors**, including receipt payment evidence, ambiguous/duplicate accounts, multiple payment methods, channel names and embedded instructions. |
| Release lint | Zero errors; **549 warnings and one hint remain**. No baseline was added to hide failures. Android 9 navigation-bar API guards and explicit Scaffold inset handling fixed the five initial errors. Android 9 hardware execution itself was not performed. |
| UI / domain / migrations | **25/25 passed in 143.087s** on the owned emulator: V6UiTest (12), QuickAskWidgetTest (10), OnePatchMigrationTest, V023MigrationTest and OnePatchReviewedWriteTest. This run includes the inset/API fixes and predates the final receipt-only change. |
| Process death | Prepare → host force-stop → recover, **two phases passed in distinct processes**, loading encrypted records, persisted commit and reconciled task context. |
| Smaller layout | **3/3 passed in 30.227s** at 1080×2400 px / density 480 (360×800dp), font 115%: root navigation, secondary editors/reviews in both themes and seven bright-card contexts in both themes. Size/density/font restored. This proves selected assertions, not all-text clipping or a refresh-rate matrix. |
| Upgrade | Old signed RC2/code20 installed fresh on emulator; synthetic Snapshot seeded/saved. Candidate installed with -r; entire canonical Snapshot, language/decimal preferences, schema10, Agent V2, certificate and model-directory marker retained. Final rebuilt candidate verification passed in 2.594s. No primary-phone upgrade was attempted. |
| Artifact | Package/version, non-debuggable status, SDK/ABIs, SHA-256 and matching existing certificate verified during packaging. The local candidate-verification.json binds artifact to source commit. |

No new destructive migration or signing key was created. The upgrade marker proves external directory retention, not validity of every model file. Migration fixtures and upgrade demo data are synthetic; user financial data was never copied into tests.

## S25 Edge: explicitly approved separate QA

The user authorized the benchmark package only. The primary package was not installed over, cleared, launched for QA, or uninstalled. A temporary copy of the existing public Gemma model was made into the benchmark directory and checksum-verified. No personal ledger was read/copied.

| Real model case | Actual result |
| --- | --- |
| Chat → correction → review → save → recall | Passed, 30.686s total test. First request 16.528s including 9.314s model initialization; correction 3.431s; recall 8.848s. Correct amount/account retained across correction, same draft identity, no write before review, exactly one confirmed entry, correct recalled amount/GoPay. Synthetic entry removed and original visible ledger equality asserted. |
| Receipt image + OCR → review | Initial run read merchant/total but omitted the explicit wallet; test failed and was not counted as passing. Added strict evidence-based wallet recovery. Final run passed in 22.447s, request 20.058s (6.153s initialization, 13.532s generation). Merchant, Rp53.750, account and exact PAYMENT GOPAY evidence matched. No record saved. |
| Isolation | Physical tests use QuickAskActivity, main lock preference remains true and unrelated dock absent. More exhaustive task/back/navigation/review boundaries passed on emulator. |

The photo test passed generated image bytes through the real normalization/model/review path. It did **not** operate the physical camera or gallery picker. This continuation did not record live microphone audio. Previous voice results are historical, not new V6 hardware proof.

These few warm correctness cases are **not** median/P90 benchmarks or proof for arbitrary inputs. Cold inference still takes seconds; there is no claim of every task under five seconds. Android thermal status was Normal before/after chat and reached Moderate at cleanup; no Severe/overheat stress run was performed.

The first model-copy setup failed because shell-created files were inaccessible to the app UID. Only the owned copy was removed and recreated with the benchmark UID; checksum setup then passed. This was QA setup, not a primary-model modification.

## Native UI and visual evidence

- Bright-card tests inspect resolved rendered text colors across Wallet, Plan, Accounts, Budgets, Onboarding, legacy hero and shared summary, Light/OLED. Monetary text inherits the surface ink. The latest readability correction takes precedence over older light-gray design text.
- Actual reviewed proposal fixtures cover text/audio/photo financial pipelines, transfer fee/debit, automatic Savings classification, no premature write and duplicate-safe saves. A fixture is not model comprehension evidence.
- Wallet swipe/motion geometry, immediate touch during animation and reduced motion pass focused tests. Activity-stop service completion is tested; physical Doze/thermal behavior is not certified.
- Route matrix covers 34 native pages in both themes; secondary forms/reviews and eleven manual transaction types have additional tests. This does not mean every reference state has exact geometry.
- Fresh selected captures were compared with V6 exports: Wallet, Flow, Plan, Ask and Accounts, including Light examples. Financial amounts/content differ intentionally because native screens render synthetic ledger data, not prototype data. Older compositor-lagged PNGs are not valid proof; the corrected harness captures the visible Compose window.
- All 122 OLED reference trees were inspected and all 244 reference frames exported in earlier checkpoints. SCREEN-MAPPING.csv still marks exact visual verification pending. A reference export is not runtime testing.

## Known limits and remaining design work

1. Exact per-state parity for all 122 states in Light/OLED is not certified. Dedicated V6 insight detail/category-report and period-report layouts (mapping states 23, 84, 85) remain incomplete; existing grounded native insights/period controls remain available. Uncommon error/permission/keyboard/scroll states and remaining icon coverage also need comparison.
2. Actual HTML runtime was not run: remote browser could not reach local preview and Chrome Computer Use permission was denied. Source CSS/JS and FigCraft exports were inspected. No alternate browser automation bypass was used.
3. One UI launcher masking, notification tint/size and actual home-screen widget hosting were not visually certified. Native widget rendering and restricted activity tests passed; those are different checks.
4. Actual camera/microphone capture, physical refresh-rate matrix, Doze/low-memory/thermal stress and primary-device upgrade/restore remain unverified for this candidate. Tablet QA was explicitly waived.
5. Receipt account recovery intentionally leaves QRIS/acquirer-only, conflicting, unknown, duplicate or multiple-method evidence unresolved. User review remains necessary. No model weights were trained by this patch.

## Cleanup

Both phone benchmark packages uninstalled successfully; package query showed only the existing primary package. The entire benchmark external directory, including the 2.588GB copied model and synthetic logs, was confirmed absent. Original primary model still had its original size/date. No global screen-timeout/lock settings were changed. KEEP_SCREEN_ON existed only on the test window and was cleared.

All four owned emulator packages were removed; package query was empty. The owned Ledger_QA process was identified and stopped. Logs, generated synthetic images and QA reports remain only in ignored local tooling folders on the PC. No additional APK or file was left in phone Downloads/shared storage. The candidate is delivered locally for the user to install voluntarily; no merge or GitHub binary publication is implied.
