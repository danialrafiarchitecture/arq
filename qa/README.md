# Synthetic Android QA

The separate `capture-fixture` APK posts synthetic notifications through Android. It is never included in the production APK. Instrumentation tests live under `app/src/androidTest` and use disposable SQLCipher databases or the benchmark application ID.

Host scripts in `scripts/` run from this Windows repository root with the local Python/ADB tools. They require an explicitly owned `Ledger_QA` emulator on port 5580 and `.tools/v6/emulator-ownership.json` recording the serial, AVD, process and allowed packages. They reject physical devices; the signed upgrade script additionally requires the production package to be absent before preparing its synthetic baseline. Never target a phone or an emulator containing personal records.

Build device-test APKs with `-ParqTestBuildType=deviceTest`; build the separate release upgrade harness with `-ParqTestBuildType=release -ParqReleaseCandidate=true`. Run packaging before lint, sequentially, to avoid concurrent kapt/lint stub races. Existing local Java/SDK/Gradle dependencies and the original signing key are prerequisites; they are excluded from Git.

`background_matrix.py` grants the benchmark package a host-only sensitive-notification app-op for synthetic delivery mechanics and restores it in `finally`. The release app never requests that grant. A separate stock-policy test proves concealed content creates only an informational notice. The script restores battery/Doze/display state. This is not a physical battery-life test or proof of bank push-network delivery.

The matrices cover native UI, background delivery, financial repository/regression checks, screen configurations and signed upgrade. Expected local result paths and screenshots remain under ignored `.tools/v6`; release assets remain under ignored `deliverables`. Remove owned test packages and stop the owned emulator when finished.
