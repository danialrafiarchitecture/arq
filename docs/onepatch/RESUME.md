# Resume ARQ-ONEPATCH-AIUX-01 — CANDIDATE, NOT FINAL

Branch integration/ARQ-ONEPATCH-AIUX-01; private remote https://github.com/danialrafiarchitecture/arq; draft PR https://github.com/danialrafiarchitecture/arq/pull/1. Keep main/PR unmerged. Read Git status/log for the checkpoint. No subagents are authorized. Preserve user ledger/model/signing assets.

## Verified state — 9 November

273 JVM tests pass; app/test assembly and lint pass (0 errors,506 warnings,1 hint). Latest build: ignored .tools/onepatch-review-bindings/review-actions-build.log. The focused API35 financial/review batch passed9/9; actual S25 changed review-to-commit UI tests passed3/3.

Final actual-Gemma checks pass7/7: four contextual bill/loan edits (seed431), existing bill settlement +new monthly reminder (seed443), and independent payment wording (seed449). Private final evidence: .tools/onepatch-s25-20261109/scoped-review-actions-431.json, scoped-bill-actions-443.json and independent-payment-449.json. Six-case request times1.530–14.649s: loan edit5.674s, loan correction1.530s, bill correction3.761s; cold requests still12–15s. Not a controlled latency/battery/all-language benchmark. Earlier merchant/name-correction cases passed; do not rerun unaffected suites without a new reason. Historical18-case/offline/media/screen-off/ID-EN insight evidence remains in QA-REPORT.md.

Domain-scoped review understanding now distinguishes loan edit, future bill edit, completed bill payment and new unpaid reminder before slot extraction. Native literal account/date evidence, canonical account-reference comparison and sparse field preservation prevent default echoes from changing money/category/due dates. Paid principal/history remain fixed. Review snapshots and stored proposal binding reject stale/superseded forms. Legacy tools/APIs/serialized V1 proposals and retry layouts remain compatible; schema10 unchanged. General planner recovery has30s budget (60s explicit deep), excluding earlier routing/extraction. No weight fine-tuning.

Explicit user tasks allow Moderate and stop at Severe; automatic insight startup/controlled benchmarks remain conservative. Existing watchdog, warm reasoning bounds and OS protections stay active.

## PHONE QA CLOSED / CLEANUP VERIFIED

User renewed isolated S25 QA9 November and waived tablet QA. Serial RRCY505X38H. Both owned packages com.ledgerai.personal.benchmark and .test were removed. Their exact external roots/copied2.6GB model/results are absent. Primary com.ledgerai.personal remains0.3.0.7/code19 and its model hash matches the original. No primary ledger/settings, radio/global timeout/battery/OS thermal settings were modified. No recording is pending. Private cleanup/inventory: .tools/onepatch-s25-20261109/cleanup-verification.json. The owned Ledger_QA emulator packages were also removed and emulator shut down; .tools/onepatch-review-bindings/emulator-cleanup.json.

Do not reinstall QA apps/models or reopen USB testing automatically. Next device stage is actual primary-data acceptance and requires a decision against the concrete candidate. Do not repeat the completed microphone/camera/full matrix just to fill time.

## Candidate / next gate

RC1 was signed but rejected by the model regression gate; its APK was deleted and its rejection metadata kept privately. tools/build_onepatch_candidate.ps1 now builds0.3.0.8-rc2/code20 offline, V2 default enabled, with the existing key. It verifies package/certificate/SHA, never installs/publishes/merges/regenerates a key. Stable source defaults remain0.3.0.7/code19 and flag off. Output goes to ignored deliverables/ARQ-ONEPATCH-AIUX-01. Known certificate: fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87.

RC2 is now built and verified from clean source87204a00fb36dad990275aab3ae4039c0b020269 (release assembly39s). APK SHA2560f9005efdac034edaf1212829330b4fc4e0dc5dafc2647858b420287ad0e2b4d. Read candidate-verification.json and README in the ignored deliverables directory. No build/model test is active. Do not rebuild/retest this completed candidate without new changes/failures.

USER DECISION: send the candidate APK only; DO NOT modify the primary application. Do not reinstall QA apps or begin another USB stage automatically. Deliver the candidate/report links and stop device work. Future primary acceptance requires a new user decision. The steps in docs/onepatch/RELEASE-CANDIDATE.md remain deferred: fresh current encrypted backup, isolated restore validation, real upgrade and final visual/motion acceptance. No recent arq*.ledger backup was found in F:/Downloads; do not pretend an old backup is the current phone ledger. Actual current-ledger upgrade/restore is NOT done; synthetic migration evidence is not a substitute. Do not call the final integrated release complete or merge until those gates pass.

Keep source/tests/reports selectively committed/pushed and verify remote SHA. Never stage .tools, user ledgers/JSONL/media, models, APKs, passwords or keys. Update this note after candidate completion so future turns do not repeat the finished QA.
