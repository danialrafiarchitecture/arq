# Release 2 hardening status

**Candidate 0.4.0-rc2, build 29.** Based on rc1 commit `ec7e6a18c632ff230787ae3fd0aeb97ab453ba83`, after Release 1 stability baseline `058d03f4195fd565698cc2f17c93b481a4967b4e`. Existing V6 review, SQLCipher Room schema 13, native notification access and capture review remain the integration points.

| Area | Status | Evidence |
|---|---|---|
| Typed contextual access to 17 domains | IMPLEMENTED AND TESTED | Native domain/period dispatch, validated dates and record references, safe slot rejection, main-app-only inbox. See [domain matrix](CAPABILITY_RUNTIME_COVERAGE.md). |
| Comprehensive budgets | IMPLEMENTED AND TESTED | Three to six historical months, coverage, obligations, reserves, planning scenarios, projection and cash shortfalls, and a single versioned review draft. See [engine](COMPREHENSIVE_BUDGET_ENGINE.md). |
| V6 approval and persistence | IMPLEMENTED AND TESTED | Existing native review with approved upcoming lifecycle and atomic, idempotent funding. |
| Conversational quality | PARTIAL | Deterministic ID/EN cases passed. Real-model and human quality scores are open. See [evaluation](CONVERSATIONAL_QUALITY_EVALUATION.md). |
| Real-device and real-model release gates | BLOCKED | No physical-device QA or verified pack available in the isolated setup. See [model gate](REAL_MODEL_E2E_RESULTS.md). |
| Provider sync and background model work | UNSUPPORTED | Local snapshots, optional native capture, and in-app opportunities remain the supported paths. |

## Verification

372 JVM tests passed, including 67 hardening cases. The suite covers 16 conversation flows, 16 budget variations, 20 cross-feature cases and 15 paraphrases. It uses synthetic data and checks arithmetic, coverage, false-zero prevention, deleted records, exact edits, safe navigation and denied scope. Debug and benchmark instrumentation builds completed. The non-debuggable, signed release and release instrumentation builds also completed.

- Android API 35 emulator passed 4 release feature tests. These cover budget revision and stale review, upcoming plan persistence across encrypted database reopen, insufficient funding after a balance change, idempotent approval, explicit PDF redaction and the Flow export entry point.
- A full retry passed all 67 Release 1 regression tests. The first run hit a Compose SnapshotStateObserver threading exception in the test process. The passing retry used the same build. A separate compact display run passed 12 cases with three-button navigation and 130% font scale.
- The LiteRT-LM instrumentation gate was skipped by a JUnit assumption before inference. See the [real model acceptance report](REAL_MODEL_E2E_RESULTS.md).
- APK package `com.ledgerai.personal`, version `0.4.0-rc2`, code `29`, min SDK 28, target 35, ARM64 and x86_64. APK SHA-256 `0e3c11628fde643d8ad42bc327cf046ae77fd81fbcc3ae44f398f55880c582d1`. APK Signature Scheme v2 verified with the existing signer SHA-256 `fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87`. Play Protect review remains a separate distribution gate.
- Signed upgrade rc1 (build 28) → rc2 (build 29) passed on the owned API 35 emulator. The synthetic ledger snapshot, preferences, model-directory marker, schema 13 and signing identity survived the in-place update.
- All 8 Auto Capture listener and review cases passed after granting Android posting permission to the synthetic notification sender. The initial test setup lacked that sender permission, so two live delivery cases timed out before the grant.
- A separate revoked-permission test passed. With outgoing notifications denied, the app still persisted the review in Notification Center.
