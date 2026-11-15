> Latest: [v0.3.1.1 report](V0.3.1.1-REPORT.md) and [Settings/motion audit](V0.3.1.1-SETTINGS-AND-MOTION-AUDIT.md). Older candidate results below remain historical.

# v0.3.1 — latest widget and icon correction

The current passive 2×1 pill uses4dp top/bottom insets, a scalable circular badge ring at about67% of pill height, centered original mark at30%, and left-aligned Inter Semibold text starting4dp after the badge. Scalable amber glow and compact/older-Android fallback remain. Native RemoteViews rendered and passed at9 width/height combinations:160/200/280dp ×48/72/96dp. Physical One UI9 hosting remains unverified.

All66 ArqIcons symbols now alias Coolicons; no handcrafted UI glyph implementation remains. Forty extra official SVGs, MIT LICENSE and URL/SHA-256 provenance are bundled under app/src/main/assets/icons/coolicons. All40 hashes were verified. The supplied hash icon is also bundled. Original arq launcher, monochrome and notification brand marks are retained.

See V0.3.1-REPORT.md for current tests and privacy boundaries. The older incremental results below remain historical.

# Widget and icon checkpoint — 15 November 2026

Internal checkpoint on `integration/ARQ-V6-UI`; not a completed V6 release.

## Implemented

- Adaptive launcher foreground and monochrome layers share the original arq. path, centered in the 108-unit viewport. Visible mark width is approximately 43.2 units. The separate monochrome layer preserves system theme tinting.
- All ARQ-owned reminder and active-AI notifications use a centered white-alpha logo with approximately 20-unit width in a 24-unit viewport. System-owned DownloadManager notifications are outside this custom notification path.
- Passive native 2×1 RemoteViews pill widget, warm amber glow, outlined 40dp circle within a 48dp frame, one-line Ask arq. label. User's latest correction reduces the centered mark from 26dp to **22dp**. No periodic updates or inference while the widget is idle.
- Private QuickAskActivity has a separate task, no dock or application settings link, and exits on Back. It does not modify MainActivity authentication or the saved biometric preference. It intentionally skips the app biometric gate, but does not bypass Android device keyguard.
- Quick Ask uses the actual shared AskArq composable, LedgerViewModel, model assets/configuration, AgentOrchestrator, editable voice transcription, receipt camera/image reader, inline financial proposal/review and reviewed write APIs. No second imitation AI implementation or separate financial store is introduced.
- Active-request notification returns to the appropriate Ask entry point. Existing bounded 120-second request service remains non-sticky and stops when its work finishes.

## Verified

- Latest offline `assembleDeviceTest assembleDeviceTestAndroidTest -ParqTestBuildType=deviceTest`: succeeded in 4 seconds.
- Latest QuickAskWidgetTest: **5/5 passed in 12.561 seconds** on owned `emulator-5580`, disposable benchmark package only. Tests cover private task and biometric isolation, blocked main navigation, Back exit, passive 2×1 metadata, actual RemoteViews rendering at 160/200/280dp, 22dp logo geometry and centering, launcher/notification rendered bounds, white-alpha notification icon and bounded service notification.
- Two existing V6 tests passed in 14.259 seconds after the shared Ask changes: root navigation with unchanged ledger and manual/duplicate review with no unconfirmed writes.
- Earlier checkpoint recorded 281 passing JVM tests and all nine V6 UI tests. Do not describe those older results as a new complete run after every resource edit.
- No physical phone or primary application was installed, changed or tested for this checkpoint.

## Explicitly pending

- User requires full Ask capability from the widget: chat, voice, photo, transaction capture, review/save, follow-ups and the supported assistant skills. Shared implementation is wired, but **end-to-end model inference and microphone/camera hardware from this entry point have not been verified**. The emulator has no installed model. Do not claim these tests passed.
- Added regression coverage now verifies editable transcript and controls, in-Ask import, review/save/idempotency, related transaction details and automatic transfer-to-Savings classification with admin fee integrity. The latest widget suite is 10/10 within the 22/22 combined run; original five-test results above remain historical.
- Document import now stays inside Ask. Related entry/plan actions open native detail/review panels in the private task, while unrelated menus remain blocked. Existing confirmation/validation/deletion ownership is preserved; no fake navigation success added.
- Actual model inference and hardware input remain pending. Use synthetic data for automated tests and request fresh permission before physical phone QA.
- One UI launcher masking, actual launcher widget host sizing and physical notification tint remain unverified. RemoteViews rendering at 48/72dp height and 160/200/280dp width now passes; font scaling and real-device screen-off recovery remain open. A stopped-activity bounded-service test passed, which is not a physical Doze test.
- No database schema, signing credentials or AI model file was changed.

## Platform references

- https://developer.android.com/develop/ui/compose/system/icon_design_adaptive
- https://developer.android.com/develop/ui/views/appwidgets/layouts
- https://developer.android.com/develop/ui/compose/notifications/create-notification
