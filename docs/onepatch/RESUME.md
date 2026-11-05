# Resume ARQ-ONEPATCH-AIUX-01

Read AGENTS.md, reports and git status first. Reuse integration/ARQ-ONEPATCH-AIUX-01; main remains unchanged. Do not restart from baseline or run ignored historical generator scripts.

## Authorization and boundaries

- Ask the user before USB/phone access. No USB device has been accessed in this continuation. Finish code/local checks, then request S25 Edge QA consent. Tablet validation is also required.
- Only emulator-5580 was used. Explicit serial required; only com.ledgerai.personal.benchmark and its .test package may be removed. Clean temporary emulator/phone QA artifacts when each stage ends; preserve primary ledger/model assets.
- Financial schema9→10 is additive and already migration-tested. Never destructive-migrate or regenerate signing keys. Personal ledgers, feedback exports, media, passwords, keys, models and build caches stay out of Git.
- Master arqAgentV2Enabled (legacy agentUxV2) defaults false; unfinished integration stays gated. No production release or merge until gates pass.

## Checked history

78af9c1 foundations, 0c656da reviewed edits/context/localization and 8bbe694 current recovery/UX checkpoint are pushed and verified. Draft integration PR: https://github.com/danialrafiarchitecture/arq/pull/1 (keep draft, no merge before release gates). Current continuation expands typed edit fields, native audit/retry handling for plans/rewards/deletion/allocation moves, active-draft review checks, session generation/clear recovery, numeric conceptual grounding, background/dynamic localization, decimal display, wider-screen chat constraints, process recovery and seeded actual-model evaluation. Check git for the latest commit and pending work.

206 JVM tests passed. Ten-test local native/UI suite passed; separate prepare→host force-stop→recover phases passed with a new PID. Last lint: no errors, 495 warnings +1 hint. Most warnings are resource lookups/KTX/dependencies. Latest budget-allocation double-confirm fix passed its focused test (18.617s), and the final Build phase passed with 206 JVM tests and the same lint counts. Both emulator QA apps/data were uninstalled, absence verified, and emulator shut down. User was asked for USB QA consent via async question; do not access phone without the reply.

Local QA helper: tools/onepatch_qa.ps1 -Phase Build / Emulator / Cleanup. Logs are ignored under .tools/onepatch-local-qa. Build uses .tools/java21, .tools/android-sdk, .tools/gradle-home and Gradle8.10.2. No broad connectedAndroidTest command: it might select a USB phone.

Modified skill guides calculate-money/change-record passed skill-creator validation using .tools/ai-training-env/Scripts/python.exe and C:/Users/Dani/.codex/skills/.system/skill-creator/scripts/quick_validate.py. Skill work is prompting/native contract design, not weight fine-tuning.

Old delivered APK certificate matches the existing key; SHA256 fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87. Keep deliverables/arq-v0.3.0.7.apk untouched. Build version remains0.3.0.7/code19 until a separately versioned RC is prepared. No verified final new release APK yet.

## Next

1. Inspect git status and the latest checkpoint SHA. Source checkpoint 8bbe694 was pushed and remote SHA verified. No new source changes require another broad test run unless new failures/edits arise.
2. Emulator cleanup is complete and draft integration PR #1 exists. Keep it draft and do not merge while release gates remain.
3. Request user confirmation before phone QA. OnePatchAgentEvaluationTest has six groups capture/transfer/bills/credit/queries/conversation, arq_eval_seed and arq_eval_group. It uses the actual selected verified local model and production chat orchestration, no financial writes. It is compile-checked only; it stops on thermal elevation and writes synthetic QA results for exact cleanup. No model download or run has happened in this continuation.
4. Evaluate unfamiliar phrasing, corrections, general percentage concepts, language changes, bills/financing, real media recognition, latency/CPU/GPU/RAM/heat, offline/screen-off/service shutdown and interrupted requests. Do not claim the median/P90 targets achieved.
5. Finish actual upgrade/backup/restore, phone/tablet/all-screen motion/layout/localization checks, signed/versioned release APK and final reports. No final completion claim before all mandatory gates pass.

User asked to resume after quota reset: durable notes are provided; no guarantee of automatic quota-reset resumption and no monitoring automation/goal was created.
