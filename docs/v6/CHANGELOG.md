# arq. v.0.3.1.1c

- Fix window-origin/navigation/IME overlap across Recorded, transaction details/review/editors, Search, Settings, Ask/Recent chat, shared forms, selection sheets, onboarding and notifications.
- Measure fixed action height and reserve the visible scroll viewport, including inline-action forms with the keyboard open.
- Fade the actual viewport boundary before footer clipping; use continuous footer gradients and end padding so final controls remain readable. Retain this user design requirement in AGENTS.md.
- Keep schema10 and signing identity. See V0.3.1.1c-REPORT.md for actual checks and limits.

# arq. v.0.3.1.1b

- Raise the Recent chat delete footer above raw system/gesture/keyboard insets with a minimum safe reserve; hide keyboard when opening history.
- Add actual physical-display geometry assertions and retain selected-only deletion. See V0.3.1.1b-REPORT.md.

# arq. v.0.3.1.1

- Reposition camera actions, simplify Calendar, share the Wallet/Plan tools card and move Wallet amount controls beside Settings.
- Redesign every Settings destination/leaf with a searchable hierarchy and shared components.
- Unify root/secondary navigation and bounded touch feedback; retain native input/keyboard semantics.
- Match the Recent chat reference, add Edit/checklists/fixed Delete action, and animate both drawer directions. Selected session deletion is transactional and retains financial records.
- Preserve schema10, signing identity and actual signed upgrade from0.3.1. See V0.3.1.1-REPORT.md for actual checks and limitations.

# arq. v.0.3.1

- Fade Settings list edges into the header and bottom search, including scrolled Light/Dark states.
- Unify numeric editor metrics, designed selection sheets and Coolicons throughout the UI.
- Integrate Flow insights, bound Wallet copy, simplify nested Settings and repair transaction search/camera hierarchy.
- Match the 2×1 widget pill proportions, scale its badge/logo and clearly left-align Ask arq.
- Resolve the old-release synthetic taxonomy fixture and verify the real signed v21→v22 upgrade without changing production migrations.

- Replace Ask progress bar with lifecycle-aware response dots and compact cancellation.
- Restore the reference full-access Ask footer; preserve private-widget navigation isolation.
- Use the supplied Coolicons fingerprint,restore Wallet attention and reference navigation actions.
- Keep header/footer chrome opaque with a short boundary fade and safe initial spacing.
- Restore all eleven financial operations through seven scrollable groups,with three existing-style pills visible.
- Use version0.3.1/code22 and the APK name arq. v.0.3.1.apk.
- See V0.3.1-REPORT.md for passing checks,corrected test failures and remaining limits.
# 0.3.0.9-v6-rc1 — release candidate

- Integrate the V6 Wallet/Flow/Plan/Ask presentation, nested native screens, shared full-screen review/edit flows, Light/OLED themes, edge fades, chart interaction and wallet stack motion.
- Apply dark monetary/text ink throughout yellow and other bright cards, including retained shared/legacy surfaces. Improve Light secondary-text contrast.
- Refine adaptive launcher/notification mark proportions and add the centered 2×1 Ask pill widget with its restricted separate task and shared AI capabilities.
- Preserve financial review, idempotency, validation, account reconciliation, automatic Savings transfer classification, chat retention and existing model/signing/database compatibility.
- Guard navigation-bar contrast API calls on Android 9 and explicitly consume V6's Scaffold insets without introducing solid header/footer surfaces.
- Resolve omitted receipt wallet accounts only from unique, exact labelled payment evidence; retain ambiguity/channel/conflict safeguards and mandatory review.
- Set reproducible candidate defaults to versionCode 21 and Agent V2 enabled; explicit existing preferences are retained.
- Add physical widget/model regression and emulator-only old-release upgrade tests. Actual passing results, initial failures and unverified areas are in QA-REPORT.md.

This candidate does not replace or fine-tune model weights. Exact parity of all 122 states in both themes, the complete HTML runtime, physical camera/microphone capture, One UI widget hosting and refresh-rate/Doze/thermal matrix remain outside the verified result unless separately recorded in the QA report. Tablet QA was waived by the user. No automatic installation over the phone's primary app is authorized.
