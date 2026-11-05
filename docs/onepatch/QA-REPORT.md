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
