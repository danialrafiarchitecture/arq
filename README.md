# arq. — Balanced Growth

Private, local-first personal finance for Android. Feature branch candidate: **v0.4.0-rc3 / build 30**. The last published GitHub Release is v0.3.2.

**Installation status (16 November 2026):** a user reported a Google Play Protect block for the direct-download app. Auto Capture is preserved; a [review packet is prepared](docs/security/PLAY_PROTECT_REVIEW.md), but has not been submitted or approved. Functional/ADB tests do not establish Play Protect installability.

Wallet, Flow, Plan and Ask arq. share the current Compose design. v0.3.3 improves Auto Capture on reused notifications, narrows Notification Center to Unread and Read, and fixes keyboard handling in shared forms and Feedback Notes.

## Install and use

Use the signed APK from the private [GitHub Releases](https://github.com/danialrafiarchitecture/arq/releases). Install it over the existing app to preserve data; do not uninstall first. Keep an encrypted financial backup before upgrading. Candidate APKs and checksums are local under `deliverables/` and excluded from Git.

For detection, open Settings → Reminders & calendar → Auto Capture & notifications. Enable Auto Capture, grant Android notification access, select source apps and confirm their funding accounts. Outgoing notification permission is separate. **Manual Review is the default:** a notification never approves a transaction. Smart Auto requires explicit opt-in and a previously confirmed, bounded pattern. Ambiguous, pending, unsupported or conflicting evidence stays in review.

Detection reacts to Android notification events, without polling or loading the AI model. Android must receive the source app’s notification first. Samsung sleeping-app restrictions and user Force stop can prevent delivery; the settings page shows available background diagnostics. Physical Samsung battery drain is not certified by emulator tests.

## Build and preview

Windows: `BUILD APK.cmd` uses the local Java 21 / Android SDK / Gradle installation, runs unit tests and lint, and creates a versioned signed release APK with a checksum. The existing signing key is required; the script never replaces it. `START PC PREVIEW.cmd` opens the latest built production APK on the separate preview emulator. Preview and phone data are independent.

Fresh checkout: install Java 21 and Android SDK 35, configure `local.properties` using `local.properties.example`, then use the Gradle wrapper. Dependencies must be available for offline builds. For the established update signing identity, supply the existing key locally; it is never stored in this repository.

## Data and documentation

Financial data and minimal capture evidence use the app-private SQLCipher database with an Android Keystore-wrapped key. Capture uses no FCM, bank credentials or external telemetry. Existing optional model downloads use network access; capture and local notification delivery do not. Financial backups exclude capture history and notification permissions; restore pauses Auto Capture.

- [Current documentation](docs/README.md)
- [RC3 local memory and test results](docs/ai/RC3_MEMORY_TEST_RESULTS.md)
- [Release 2 rc2 hardening and QA](docs/ai/RELEASE2_HARDENING_STATUS.md)
- [Release 2 rc1 candidate notes](docs/releases/v0.4.0-rc1.md)
- [v0.3.3 candidate notes](docs/releases/v0.3.3.md)
- [v0.3.2 release notes](docs/releases/v0.3.2.md)
- [Capture architecture and source support](docs/AUTO_CAPTURE.md)
- [GitHub workflow and private materials](docs/GITHUB_WORKFLOW.md)
- [Retained historical guides](docs/archive/legacy-guides/)

Historical notes describe their original versions and are not current installation instructions.
