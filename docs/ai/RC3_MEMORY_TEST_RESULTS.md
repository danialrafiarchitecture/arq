# RC3 verification

The fixture ledger, chat sessions, notification source and model inputs in these checks are synthetic. The Android target was the owned API 35 x86_64 Ledger_QA emulator. All adb commands used its explicit serial. No test connected to the primary financial database.

## Candidate build

Offline Gradle completed both configurations. The debug unit XML contains **383 tests, zero failures, zero errors, zero skipped**. The package verifier confirmed application ID `com.ledgerai.personal`, version `0.4.0-rc3`, build 30, non-debuggable, and the existing signing certificate `fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87`. The local deliverable's SHA-256 is `389a6d9b712dcfa5f3f32338f36a6de4ff6894de29ec22ba86b5e69fbdf5eda7`.

```powershell
gradle --offline '-Pkapt.incremental.apt=false' :app:testDebugUnitTest :app:assembleDeviceTest :app:assembleDeviceTestAndroidTest -ParqTestBuildType=deviceTest
gradle --offline '-Pkapt.incremental.apt=false' :app:assembleRelease :app:assembleReleaseAndroidTest -ParqTestBuildType=release -ParqReleaseCandidate=true
```

## Memory scenarios

| Scenario | Evidence and coverage boundary |
|---|---|
| M01, M02 | UI test issues a remember request, confirms in AI Memory, starts a distinct chat, retrieves the approved marker and inspects inference timing. The final offline panel retrieved the correct episode or abstained on **14/14** English, Indonesian and mixed queries. Explicit request parsing also has unit coverage. |
| M03, M04 | SQLCipher test replaces an approved strategy, rejects a stale revision, checks the old token and verifies individual and bulk forgetting. |
| M05 | Removing the source chat removes a confirmed episode. An independently confirmed profile preference remains usable. |
| M06, M07 | Changed snapshot income changes planned savings. Reserve accounts, existing bills and category classification use native data. See the separate real-model result for model-routed planning. |
| M08, M18 | The planner requests a decision for competing goals. Missing income leaves the percentage amount unknown. Unmatched recall returns no supporting evidence. |
| M09 | Bounded history preserves the active review identity. Clearing the session discards it. Existing review and upgrade tests exercise persistent proposal state. |
| M10 | Disabled, widget and unauthenticated access are denied. Encrypted financial backup round-trip excludes the memory marker. Feedback excludes personalized turns. |
| M11 | Direct retrieval and learning operate on the local encrypted database. The final UI test and the 14-query recall panel both passed with Wi-Fi and mobile data disabled. |
| M12 | Measured after reopening the encrypted store and across repeated lexical queries. The chat-to-settings journey checks retrieval without model generation. |
| M13 | Two instrumentation invocations separated by an explicit package force-stop both passed. The second process verified that its PID differed, then read the approved preference through the profile and token index. |
| M14 | Signed in-place rc2-to-rc3 comparison covers ledger, settings, existing chat, persisted approved upcoming plan, model-directory marker, signing identity and database version. A repeat with the final signed APK also passed the strict snapshot comparison. The emulator's retained QA sentinel required cleanup before this repeat. |
| M15, M16 | Tests reject invalid typed slots, treat unstructured content as reviewable text, and check both provenance and the explanation accompanying a personalized draft. |
| M17 | Repeated delivery of one event cannot create a suggestion. Three distinct qualifying events can suggest a strategy, scenario clarification or response depth. A suggestion has no effect before review. |
| M19, M20 | Budget repository and native review tests check financial writes and funding. Explicit opt-out and disabled settings are covered. Model quality without personalization is reported separately. |

## Reproduction

Use the SDK and JDK pinned by the project. Install the deviceTest APK and its matching instrumentation APK on Ledger_QA. The process-death proof uses two separate Android processes.

```powershell
$runner = 'com.ledgerai.personal.benchmark.test/androidx.test.runner.AndroidJUnitRunner'
$case = 'com.ledgerai.personal.Rc3MemoryTest'
adb -s emulator-5580 shell am instrument -w -r -e rc3Recovery prepare -e class "$case#prepareForExternalProcessDeath" $runner
adb -s emulator-5580 shell am force-stop com.ledgerai.personal.benchmark
adb -s emulator-5580 shell am instrument -w -r -e rc3Recovery verify -e class "$case#verifyAfterExternalProcessDeath" $runner
adb -s emulator-5580 shell am instrument -w -r -e class "$case#encryptedRetrievalBenchmark" $runner
adb -s emulator-5580 logcat -d -s ArqMemoryQA:I
python qa/scripts/upgrade_matrix.py .tools/rc3
```

The signed upgrade harness requires a fresh owned QA production-package install slot, the delivered rc2 APK and both signed release artifacts. It checks the rc2 hash before installation. The initial upgrade comparison exposed an unsettled recurring-bill fixture. The fixture now runs the previous APK's own scheduled-finance initialization before freezing the full snapshot, retaining the strict post-upgrade equality assertion.

## Measurements

The candidate SQLCipher run on this emulator measured the following times in milliseconds. The first column includes opening and querying a newly reopened database. Warm p95 uses the 50 subsequent queries. These measurements do not establish physical-device latency, peak memory or energy use.

| Records | First lookup after reopen | Warm p95 |
|---:|---:|---:|
| 100 | 190.28 | 2.31 |
| 1,000 | 172.88 | 2.73 |
| 10,000 | 159.41 | 9.22 |

The first cold-start run found a Keystore initialization race. The shared existing key initialization now serializes concurrent first access. The rerun passed. Real model scoring, physical device gates and the remaining coverage limits are documented separately in [model acceptance](RC3_REAL_MODEL_ACCEPTANCE.md) and [limitations](RC3_KNOWN_LIMITATIONS.md).

## Android regressions

The candidate regression run passed eight memory, budget lifecycle and PDF/Flow cases, 67 V6, IME, widget, migration, reviewed-write and Capture Repository cases, 12 compact three-button navigation cases, eight stock Android Capture and Notification Center cases and one explicit outgoing notification denial case. In the stock Android listener run, Android concealed part of the synthetic notification evidence. The expected safe outcome was two unresolved candidates for review.

The full native list is in `qa/scripts/native_regression.py`. Run the following selections individually in a clean benchmark installation to reproduce the feature coverage.

```powershell
adb -s emulator-5580 shell am instrument -w -r -e class 'com.ledgerai.personal.Rc3MemoryTest#multilingualEpisodeRetrieval,com.ledgerai.personal.Rc3MemoryWorkflowTest,com.ledgerai.personal.Release2BudgetPlanTest,com.ledgerai.personal.Release2FlowUiTest' $runner
```
