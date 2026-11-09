# Resume ARQ-ONEPATCH-AIUX-01 — INTEGRATION CANDIDATE, NOT FINAL

Branch integration/ARQ-ONEPATCH-AIUX-01. Private remote https://github.com/danialrafiarchitecture/arq; draft PR https://github.com/danialrafiarchitecture/arq/pull/1. Keep main/PR unmerged. Read Git status/log for the exact checkpoint. No subagents are authorized. Preserve existing credentials, user data and models.

## Current verified local state — 9 November

267 JVM tests pass; app/test assembly and lint pass (0 errors,506 warnings,1 hint). Latest build log: ignored .tools/onepatch-review-bindings/thermal-checked-build.log. The prior review/mutation emulator batch passed9/9 in104.259s. Actual S25 Edge changed review tests passed3/3 in7.16s. The later thermal change affects inference admission only, not those financial/UI methods; it has its own JVM regression.

Merchant corrections, sparse bill account/category/amount/due edits, separate effective dates and supported loan source/date/method edits are implemented. Paid history/principal remain fixed. Account/date-only plan changes keep monetary parts/fees; recalculation uses unpaid interest. Reviews freeze displayed data and native commits reject stale/superseded versions, including after a newer commit. Saved-edit follow-ups merge only supplied fields with a fresh native review ID. Latest-review selection prevents resurrecting older captures. Legacy JSON/API/hash compatibility is retained; schema10 is unchanged. All short chat input still uses LLM understanding. The bundled change-record skill passes skill-creator validation. CPU extra-category-heading removal has a unit regression, not a new CPU benchmark.

Explicit foreground inference now allows Moderate and stops at Severe with the existing60s watchdog/warm reasoning limits. Automatic insight startup and controlled benchmarking remain more conservative. OS thermal/battery protections are not disabled.

## Renewed S25 stage — CURRENTLY ACTIVE, CLEANUP REQUIRED

User explicitly renewed direct-phone QA on9 November and permitted warm testing. Serial RRCY505X38H. Do not replace/reset primary com.ledgerai.personal under isolated-QA consent. Tablet QA is waived. No microphone/camera recording is pending.

Owned packages: com.ledgerai.personal.benchmark and com.ledgerai.personal.benchmark.test. Owned external roots match those exact packages. A copied2.6GB Gemma model is in the benchmark root; original primary model is read-only. Setup hash validation passed. Shell-created models directory permissions initially hid the file from the app; recreate only the owned root, then create/copy through run-as QA UID. Never stage model/media/private logs in Git.

Private inventory/evidence: .tools/onepatch-s25-20261109. Targeted real-Gemma batch group=edits, seed419 contains six new merchant/bill/loan follow-up turns. Model run is active/pending at this checkpoint; inspect targeted-edits-419-final.log and qa-onepatch-edits-419.json. Earlier starts were thermally blocked before inference, not accuracy failures. Pull/inspect the JSON before uninstalling. Three phone review tests already passed; do not repeat the full old matrix/media suite.

After tests, stop QA, uninstall both exact owned packages, verify absence of both external roots and any owned staging files, verify primary identity/model remain, save cleanup evidence. No global screen-timeout/radio/battery/thermal setting was changed in this renewed stage. Earlier7 November cleanup is complete but does not cover this new stage.

## Candidate and remaining release gates

Build script tools/build_onepatch_candidate.ps1 prepares0.3.0.8-rc1/code20 by explicit Gradle properties, V2 default enabled, using the existing key. It verifies the known primary certificate fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87 and package identity. Stable checkout defaults stay0.3.0.7/code19 and flag off. No signing key is generated. Candidate APK/metadata go to ignored deliverables/ARQ-ONEPATCH-AIUX-01; do not commit APKs.

Still required: record targeted-model results honestly; complete owned phone/emulator cleanup; build/verify the signed candidate; prepare concrete backup/restore and upgrade acceptance steps before requesting primary installation consent. Real current-ledger upgrade/restore has not been proven. Full final visual/motion acceptance and actual release startup remain gates. Do not call a candidate final or merge merely because compilation passed. Source/reports must be selectively committed/pushed with secret/private-file scans and remote SHA verification.

Historical model evidence remains in QA-REPORT.md: varied18-case matrix, actual offline3 cases,9-menu ID/EN insights, screen-off task completion, live editable transfer transcription and supplied-receipt extraction. No all-scenario accuracy, noisy-ASR, weight-fine-tuning or peak-energy claim. Avoid rerunning unaffected suites without a new failure/change.
