# Resume ARQ-ONEPATCH-AIUX-01

Read AGENTS.md, these reports and git status first. Reuse branch integration/ARQ-ONEPATCH-AIUX-01. Do not restart from baseline or rerun ignored onepatch generator scripts blindly.

User wants one integrated release. All mandatory blueprint sections 9–15 are in this chat. Latest additions: detailed exact task skills using skill-creator; checkpoint progress for continuation after account limits. No quota reset/autoresume guarantee.

## Safety and scope

- Do NOT access USB/phone until user confirms at the device-test stage; finish code/local QA first.
- Local emulator emulator-5580 is authorized; always specify its serial. QA package com.ledgerai.personal.benchmark only. Never clear primary app data. Remove temporary device test apps/files after approved device QA.
- Preserve finances, existing model files and signing credentials. No destructive migration. Raw feedback/receipts/backups/secrets/models stay out of Git.
- Master new-UX flag arqAgentV2Enabled defaults false (legacy alias agentUxV2). Do not enable release while gates fail.

## Last evidence and next actions

196 JVM tests and 6 emulator tests passed before the latest detailed-skill changes. Skill-creator validation passed nine skill folders. Loader integration build and 196 JVM tests passed; subsequent 4-test emulator guide/lifecycle run passed. Check current worktree before choosing further tests.

Next: validate native guide loader, preserve actual interestMethod slot, then update this checkpoint and selectively commit/push checked source/docs. Verify remote SHA. Finish remaining global reviewed-edit coverage, durable task completeness, localization/deep UX/motion, model/ASR regression harness and reliability before requesting phone QA. No verified final release APK yet.

Build uses .tools/java21, .tools/android-sdk, .tools/gradle-home and Gradle 8.10.2. Local verification tasks: :app:testDebugUnitTest :app:assembleDeviceTest :app:assembleDeviceTestAndroidTest -ParqTestBuildType=deviceTest --offline. Set JAVA_HOME/ANDROID_HOME/GRADLE_USER_HOME to those local paths.

The eight asset guides are in app/src/main/assets/agent-skills; loader is native allowlisted, not arbitrary Gallery scripts. Skill-creator validator runs with .tools/ai-training-env/Scripts/python.exe -X utf8 because the bundled document Python lacks PyYAML.

## Continuation status, 6 November

Current local suite: 200 JVM tests pass. lintDebug passed (495 warnings; no errors) before the final pure agent context/error-state tweaks. Native domain/mutation tests passed; the corrected extended UI rerun passed. Focused account-compatibility test passed. Latest checked source is ready for the next checkpoint after 78af9c1: stage selectively, secret scan, commit/push and verify remote SHA.

Changes after 78af9c1 include ReviewedMutation for more edit domains, stable form IDs, inline native errors, persisted commit recovery, a 1,702-alias resource catalog with tools/sync_ui_resources.py, date-unknown review, unsent voice preservation, offline language packaging, Scan routing, portable installment fingerprints, lean agent metadata, progressive guide focus, visible dialogue independent of raw tool size, and clearing failed tool proposals.

Remaining programming/QA audit: expand V2 typed edit contracts beyond ExistingChange if needed for full blueprint, review plan/delete/reward commit coverage, finish dynamic localization/notification/accessibility and camera/navigation visual gates, prepare diverse actual-model regression evaluation. General explanatory chat with numbers may still be overconstrained by money-evidence guards; evaluate concepts as well as ledger questions on the real model. Do not claim fully functional LLM behavior from JVM tests.

Then build/sign a separately named release candidate with the existing certificate (do not regenerate credentials), confirm compatibility, and ask user for USB QA authorization. S25 Edge model/ASR/thermal/latency, tablet validation, real upgrade/restore, offline/process-death and final release remain pending. Stable old delivered APK remains untouched. Emulator QA apps must be cleaned when emulator testing ends; no USB phone has been accessed.
