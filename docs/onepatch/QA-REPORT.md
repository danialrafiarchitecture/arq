# QA status — NOT RELEASE READY

## Confirmed evidence

- Baseline: 174 JVM tests, zero failures/errors; debug assembly succeeded.
- Integration before detailed-skill loader changes: 196 JVM tests, zero failures/errors. Includes synthetic financial cases, typed review validation, backup roundtrip, language/context recovery and static ID/EN resource parity. These are not real-model accuracy measurements.
- API35 isolated local emulator: 6 tests passed in one run: reconciliation audit/idempotency, SQL five-session/task/draft retention, broad v9→10 migration, duplicate transaction confirmation/restart, chat explicit reopen/configuration recreation/compact UI locale switch, encrypted v5→10 migration/automation.
- Earlier encrypted legacy journal import/retention test passed separately.
- Skill-creator structural validation: shared contract plus eight guides passed. This checks metadata/scaffolding, not model behavior.

No USB device accessed. All ADB calls explicitly target emulator-5580; only com.ledgerai.personal.benchmark QA apps were installed. Disposable QA app data was reset only when the unreleased schema10 changed. No user ledger/model/signature was touched.

## Pending or incomplete

Detailed-skill loader integration: JVM/build passed; a follow-up 4-test emulator run passed native guide allowlisting and affected chat/UI behavior. Complete fifty-event model regression evaluation, missing-media ground truth, noisy/normal ASR, real receipt capture, financial edit-domain idempotency, deep localization audit, low-memory/process death, actual CPU/GPU latency/thermals and tablet layouts are incomplete. S25 Edge/Tab S10 FE+ validation requires explicit device-stage confirmation. Offline model execution and signed release upgrade are unverified for this patch.

No verified final APK exists yet. Current generated QA/debug APKs are development builds. Do not distribute them as a completed release or claim latency targets achieved.

## Continued checkpoint — 6 November 2026

- JVM suite: 200 tests, zero failures/errors. Added checks cover large tool evidence retaining visible conversation context, failed tools clearing invalid proposals, portable installment review fingerprints and rejection of duplicate backup IDs.
- Additional native integration: recurring bill confirmation/settlement retries create one schedule and one payment; failed mutations roll back both data and commit records; concurrent confirmations execute once. SQL recovery resolves a committed pending request even if its task context predates the commit.
- UI covers preserving an unsent transcript across configuration recreation, clearing it on explicit reopen, and refusing an unknown bill due date without silently showing today. The expanded UI test initially asserted combined text (which includes the placeholder) instead of EditableText; its selector was corrected. The corrected UI-only rerun passed (1 test, 8.754 seconds).
- Android lint passed after adding Indonesian shortcut labels and retaining both bundled languages offline. 495 warnings remain, mostly dynamic resource lookups (UnusedResources), legacy KTX suggestions and dependency findings. TrustAllX509TrustManager warnings point to BouncyCastle dependency classes, not ARQ's model-download TLS configuration. They have not been suppressed or represented as a complete dependency security audit.
- Locale catalog now has 1,702 legacy aliases backed by paired resources. Static direct UI labels and the audited native error/status literals are covered; dynamic templates, accessibility and all-screen visual switching still require final audit.
- Prompt metadata was reduced, planner argument descriptions are loaded progressively, and history budgets now use the selected runtime context size. These are structural fixes; no real-device latency or model-accuracy improvement is claimed yet.

Account compatibility: focused emulator test verifies Bank→E-wallet keeps account ID, opening balance and historical transaction, retries once, and rejects opening-balance overwrite without inserting a commit. Focused runner passed (1 test, 27.705 seconds).

## Current continuation evidence

- 206 JVM tests passed, zero failures/errors. New cases cover typed edit-slot retention, invalid input rejection, unknown changed accounts, zero allocations, hypothetical rate provenance, display-only decimals and dynamic translation slot parity.
- Incremental debug/deviceTest/instrumentation assembly succeeded. lintDebug passed with 495 warnings and one hint, no errors.
- Local emulator native/UI suite: ten tests passed in 50.23 seconds. Includes plan create/revise/correct retry behavior, preserving paid history, stale-delete rejection, cashback retry/deleted-purchase protection, superseded-review rejection, queued-chat deletion, camera routing/safe shutter, bilingual finance copy/background resources, transcript/session lifecycle and decimal switching.
- Separate process prepare passed (0.415 seconds), the host force-stopped only the QA package, and recovery passed in a different PID (0.376 seconds). Encrypted entry/account/commit/session survived; stale pending context resolved to the committed entry; fixture rows were cleaned. This is not a claim that an inference resumes after process death.
- Two modified detailed skill guides passed skill-creator structural validation.
- APK certificate inspection: the old delivered APK's public SHA-256 certificate matches the existing local signing key: fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87. Installed-phone certificate and final release APK are still unverified.

The new budget-allocation move retry test was added after this run; see the final focused validation entry below. The actual-model evaluation harness is compile-checked only. Its seed/group controls change unfamiliar examples and isolate cool batches; they do not constitute model training or exhaustive scenario coverage.

Reproducible local commands: tools/onepatch_qa.ps1 -Phase Build, then -Phase Emulator. The script accepts emulator serials only, logs build/test output under ignored .tools/onepatch-local-qa, checks instrumentation pass output, and never selects a USB device. -Phase Cleanup removes only the two QA packages on that emulator.

### Final focused validation

After the allocation fix, the reproducible Build phase succeeded (206 JVM tests, zero failures/errors; lint still no errors, 495 warnings +1 hint). The focused allocation test passed in 18.617 seconds: two confirmations move funds once, produce one allocation/audit row, and reject reusing the request with a changed amount. Earlier passed suites were not rerun unnecessarily.

Both temporary QA packages were uninstalled from emulator-5580; a package listing returned no matching packages, then the owned emulator was shut down. No USB phone was accessed. Device-stage confirmation is pending.
