# RC3 implementation checkpoint

Branch `feature/release2-contextual-finance` starts from reviewed Release 2 rc2 commit `45c0700acd5d26e68b86264206eaa1a0f55eae33`. The signed source checkpoint is `f3d6d1c12e60fd1eb90e3a3b0d09dbdda7996819`. The package is `com.ledgerai.personal`, version `0.4.0-rc3`, build 30, Room schema 14. Personal memory starts off and uses the existing encrypted database.

The implementation adds durable task context, consent and provenance, confirmed preferences, bounded lexical recall, foreground learning suggestions and native budget preparation. The existing native review still authorizes financial writes. The release build and 383 debug unit tests passed. See [verification](RC3_MEMORY_TEST_RESULTS.md), [model acceptance](RC3_REAL_MODEL_ACCEPTANCE.md) and [open gates](RC3_KNOWN_LIMITATIONS.md).

## Changed-file inventory

- Storage and privacy: `Data.kt`, `PersonalMemoryStore.kt`, `PersonalMemory.kt`, `SqlChatSessions.kt`, `Portability.kt` and `app/schemas/com.ledgerai.personal.LedgerDatabase/14.json`.
- Agent and planning: `AiSkills.kt`, `ActiveTaskContext.kt`, `AgentConversation.kt`, `LedgerViewModel.kt`, `AgentOrchestrator.kt`, `AgentTools.kt`, `ScopedFinancialTurn.kt`, `MemoryPersonalization.kt`, `ContextualFinance.kt`, `BudgetAgentSkill.kt`, `BudgetPlanningEngine.kt` and `BudgetPlanReview.kt`.
- Interface: `MainActivity.kt`, `V6Preferences.kt`, `V6PreferenceMenus.kt`, `MemorySettings.kt`, `AiScreens.kt` and `AiFeedback.kt`.
- Packaging and verification: `README.md`, `app/build.gradle.kts`, `qa/scripts/upgrade_matrix.py`, `V023MigrationTest.kt`, `V6ReleaseUpgradeTest.kt`, `Rc3PersonalizationTest.kt`, `Rc3MemoryTest.kt`, `Rc3MemoryWorkflowTest.kt`, `Release2RealModelTest.kt` and nine RC3 documents in `docs/ai/`.

Run `git diff --name-only 45c0700acd5d26e68b86264206eaa1a0f55eae33..HEAD` for full paths.

## Verification checkpoint

The first feature run found a Keystore race during concurrent first use. Serialization of the existing key lookup resolved it. Startup maintenance altered the unnormalized recurring-bill fixture during the first upgrade attempt. The revised fixture settled recurring bills using the previous release before comparing the entire snapshot. The final signed upgrade passed after removing a stale test-only sentinel from the emulator. Final CPU inference passed both measured workflows on Qwen3 0.6B, Qwen3 1.7B and Gemma 4 E2B. The candidate tracks model-routed and native budget clarifications in the same persisted task state.

The following commands reproduce the source and signed build and launch the migration check. Instrumentation uses a synthetic installation on the owned Ledger_QA emulator. The APK, model files, credentials, personal data and local QA logs stay out of Git.

```powershell
$env:JAVA_HOME = (Resolve-Path '.tools/java21/jdk-21.0.12.1+1').Path
$env:ANDROID_HOME = (Resolve-Path '.tools/android-sdk').Path
$env:GRADLE_USER_HOME = (Resolve-Path '.tools/gradle-home').Path
$gradle = '.tools/gradle/gradle-8.10.2/bin/gradle.bat'
& $gradle --offline '-Pkapt.incremental.apt=false' :app:testDebugUnitTest :app:assembleDeviceTest :app:assembleDeviceTestAndroidTest -ParqTestBuildType=deviceTest
& $gradle --offline '-Pkapt.incremental.apt=false' :app:assembleRelease :app:assembleReleaseAndroidTest -ParqTestBuildType=release -ParqReleaseCandidate=true
python qa/scripts/upgrade_matrix.py .tools/rc3
```

Physical-device performance, Samsung background behavior and human-rated language quality are separate release gates. See the model report for the measured workflows and the remaining representative evaluation.
