# QA status

Baseline: debug assembly and JVM suite succeeded, 174 tests in existing reports, zero failures/errors. Baseline task output was up-to-date against the current source and cached dependencies.

No new behavior is verified yet. USB, real-model, ASR/noise, migration, localized UI, process recovery and signed release verification remain pending. Do not describe this patch as completed or verified until these gates are exercised.

Checkpoint 1: 180 JVM tests pass (zero failures). Production bill preparation/read regressions cover recurring day and full-month totals; explicit fee and payment-count constraints have synthetic expected values. Session retention core tests cover pruning, empty sessions and resumed draft identity.

Local read-only emulator emulator-5580 only: encrypted v5→v9 migration/automation test and encrypted legacy-journal→five-session retention test pass (2 tests). Initial migration test failed because its clock default advanced the projection horizon into December; fixture now supplies an explicit October reference date. Production projection behavior was not changed to satisfy that assertion.

No USB device has been accessed. The new session UI is still behind agentUxV2=false pending lifecycle/UI gates. Android on-device speech is preferred when available, transcription is editable before send, and receipt bubbles use a user-facing label; recognition accuracy and UI interaction remain unverified.
