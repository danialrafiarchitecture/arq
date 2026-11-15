# V6 QA checkpoint — 15 November 2026

Status: tested internal integration checkpoint, **not a verified final V6 release**.

## Latest verification

| Check | Actual result |
| --- | --- |
| Offline build | `testDebugUnitTest assembleDeviceTest assembleDeviceTestAndroidTest -ParqTestBuildType=deviceTest` succeeded in 15 seconds. |
| JVM regression | 281 tests, zero failures/errors. |
| Widget suite | 10/10 passed in the combined run. |
| V6 UI suite | 12/12 passed in the combined run. |
| Combined instrumentation | **22/22 passed in 113.277 seconds** on owned emulator-5580. |
| Bright-card text | Resolved rendered text colors checked for Wallet, Plan, Accounts, Budgets, Onboarding, legacy hero and shared summary, in Light/OLED. Exact summary monetary ink and related caption/detail layout also checked. |
| Financial writes | No save before review; confirmed text/audio/photo proposal fixtures saved exactly once even on double-tap/re-display. Transfer fee/debit and automatic Savings classification checked. Fixtures soft-deleted and original visible ledger equality asserted. |
| Widget privacy boundary | Private separate activity/task, unchanged main lock preference, no dock/settings bypass, unrelated navigation blocked, related record detail returns to Ask, Back exits. |
| Input controls | Editable transcript boundary, enabled voice/camera controls, image/scan/document attachment entries and in-Ask import verified. No real recording was started. |
| Lifecycle | A user-started bounded request survived activity stop; work completion closed the service. This is an activity lifecycle test, not proof of physical Doze/thermal behavior. |
| Motion | Actual vertical swipe, incoming/outgoing geometry, action during animation, reduced motion and main Wallet scroll-container gesture verified. |
| Themes/routes | Main routes, secondary states, all eleven manual transaction types, review/duplicate/no-auto-write and display controls checked by the existing expanded V6 suite. |

The proposal fixtures enter at the real agent-output contract. They verify the financial/UI pipeline; they do **not** measure model comprehension, voice accuracy or receipt recognition. The emulator contains no installed model. Main application/phone data was not used.

## Screenshot correction

Earlier UiAutomation captures could lag one route/theme behind. Those old image names are not reliable visual evidence. The harness now waits for the actual route tag and captures the visible Compose window, choosing the real window root when a dialog has a zero-size host root. Root screenshots also assert theme background pixels. Final selected screenshots were retrieved again and inspected: Plan, Accounts and Budgets in Light/OLED, plus the corrected widget at 48/72dp height. Some older local cached PNGs were not refreshed; use the latest emulator-run captures or explicitly retrieve the needed file before comparison.

The initial isolated motion test used a frozen clock for both gesture and animation. Animation sampling and real input were separated; the final test and the main-page swipe check passed. A temporary ContextInsight signature change broke an older trailing-lambda caller during compilation; its original API was restored before the passing build. No failing run is treated as a passing release gate.

## Still unverified / release gates open

- All 122 states × two themes have not passed per-frame exact visual comparison. SCREEN-MAPPING.csv remains conservative.
- Actual HTML runtime interaction is still blocked by the previously reported browser access boundary. Source CSS/JS and FigCraft exports were inspected; no browser-policy bypass used.
- Physical One UI masking/widget host sizing, model inference from widget, actual microphone/camera behavior, physical screen-off/Doze recovery and device refresh rates are not verified by this emulator run.
- Alternate viewport/font-scale matrix remains open.
- No V6 production upgrade or release-signature/install validation was performed, and no final V6 release APK is claimed.

Request fresh confirmation before physical USB QA. Never install over or clear the primary application without explicit permission. Remove owned test artifacts after verification.

Cleanup completed for this run: both benchmark test packages uninstalled successfully; package query returned none remaining. The owned Ledger_QA emulator was stopped after verifying its process ownership. Final selected screenshots/logs remain only in the ignored local tools folder. No phone or primary application was touched.
