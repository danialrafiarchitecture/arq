# Latest checkpoint — arq. v.0.3.1

Branch:integration/ARQ-V6-UI. Continue in this checkout; never reset to older main,regenerate signing or replace user data.

Current code:version0.3.1/code22; all six latest UI corrections implemented,including subsequent Ask-footer and naming requests. See V0.3.1-REPORT.md. Final app build/lint and284 JVM tests passed. Emulator initial UI/domain/migration run27/28; added Wallet harness corrected and target passed7.626s. Other new indicator/footer/capture/lock tests passed. Old RC1/v21→v22 upgrade is run on synthetic emulator data only; inspect local v031-upgrade-prepare/verify logs before any claim.

Deliverable:deliverables/ARQ-v0.3.1/arq. v.0.3.1.apk plus signature/checksum/source manifest and reports. Source/tests/docs must be selectively staged,secret-scanned,pushed and remote SHA verified. Never commit APKs,models,ledgers or private feedback.

Only owned emulator-5580,Ledger_QA,was used in this continuation; ownership PID is in .tools/v6/emulator-ownership.json. Remove its four owned packages and stop its owned process before finishing. No fresh phone QA permission was requested or used. Prior phone QA cleanup was completed in the previous patch; the primary phone ledger remains untouched. Future USB testing needs user confirmation. Tablet QA was waived.

Previously documented all-frame parity,insight/category/period-layout gaps,HTML runtime,rare error/keyboard states,icon coverage and physical One UI/capture/refresh/Doze checks remain open. Do not claim this UI update completes every earlier V6 criterion. User requested checkpoint at3% usage remaining; no auto-resume automation exists. No reset credits or paid services without authorization. No subagents authorized.

## PAUSE AT USER'S 3% THRESHOLD

Usage reached97% during this continuation. Preserve this as WIP,not a finished v0.3.1 release. No new APK has been delivered. The original UI corrections built/linted and284 JVM tests passed.28-test batch had27 passes; Wallet harness was corrected to scroll clear of the dock and use real Back,then Wallet passed7.626s. Visual captures showed footer/dots/fingerprint and real attention rows.

Newest user disliked the bare component capture. Its bottom Collect label was assertion-only test text,not production UI. Latest unbuilt source removes the bulky activity dropdown and uses compact labelled direction pills AFTER the amount,keeping the primary3-visible/7-scrollable style. Secondary labels are shortened and ellipsized. The test now selects secondary pills and no longer exports the bare harness screenshot. THIS LAST BEAUTIFICATION HAS NOT BEEN COMPILED OR VERIFIED. Next action:build/test it and inspect full transaction-form captures in both themes; do not show the old capture-scroll-groups.png as app UI.

RELEASE BLOCKER:emulator v21→v22 upgrade snapshot comparison FAILED. The diff shows synthetic demo budgets using legacy categories being normalized/merged into canonical categories with taxonomy audit histories at next startup. This may be fixture/startup settlement,not yet diagnosed; do not assume or weaken the money/data checks. Logs:.tools/v6/v031-upgrade-prepare.txt (pass) and v031-upgrade-verify.txt (fail). Inspect actual initialization/Taxonomy upgrade code and ensure old-release fixture startup is fully settled before freezing baseline; prove all original amounts/IDs/relationships or audit-preserved normalization. Re-run actual upgrade after diagnosing. No user financial data was used.

Cleanup at pause:all four owned emulator packages uninstalled,package query empty,and owned PID53100 identified and emulator stopped. No phone touched this turn. Local release APK currently predates the final beauty change and must not be packaged as completed0.3.1. Latest checkpoint source is WIP; Git commit/push needs verification below. No auto-resume automation is installed.
