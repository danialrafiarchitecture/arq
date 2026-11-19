# Release 2 QA results

Candidate 0.4.0-rc1 / code 28, based on Release 1 `058d03f`.

| Gate | Status | Evidence |
| --- | --- | --- |
| Release 1 pinned baseline | DONE | Audited v0.3.3 build 27, Room 12. The planning-phase offline JVM rerun passed 300 tests. [Release 1 test report](../qa/STABILITY_PATCH_REPORT.md) |
| Release 2 JVM | DONE | 305 passed with zero failures, errors or skips. Includes shared finance/chart/agent parity, PayLater, report privacy and health, recurrence/tax, follow-up and budget fixtures. |
| New Android fixtures | DONE | Android 15 emulator, 3 tests. Budget plan survives chat deletion and database reopen, cash conflict writes no allocations, funded retry is idempotent. Both PDF editions render as A4 and text extraction finds private synthetic values only in Full Report. Flow has both explicit choices and retains Search. |
| Release 1 broad regression | DONE across two runs | Broad suite passed 66 of 67. Wallet preview failed its merged-tree selector, although the target existed in the unmerged tree. The focused rerun for the text-layout node passed. The earlier Flow loading wait and legacy migration fixture were also corrected and passed in the broad rerun. |
| Compact UI and IME | DONE | 12 passed on Android 15 at 360 dp, font 130%, three-button navigation, covering the privacy chooser and shared IME path. |
| Auto Capture and inbox UI | DONE | 8 passed with the owned synthetic listener explicitly enabled. The stock listener produced two distinct unresolved candidates from the same notification slot. Six UI cases also passed in preflight before listener access was configured. |
| Signed release and lint | DONE | Offline build, benchmark/instrumentation assembly and lint passed. Lint 0 errors, 633 warnings and 1 hint. Verified package `com.ledgerai.personal`, code 28, non-debuggable, ARM64/x86_64 and unchanged v0.3.3 signer. SHA-256 `7e9750ecade87e447f26449f7645226a36de5f993ffb2043a7e1bfc789a75634`. |
| Signed upgrade | DONE | Both phases passed. Installed exact signed v0.3.3 build 27, seeded encrypted synthetic records, and overlaid build 28. Room 12 to 13 preserved the canonical snapshot, preferences, signing identity and the model-directory marker. Exported Room schema adds only the budget-plan table and index. |
| Physical Samsung | NOT DONE | No physical device was used. Keyboard variations, source notification delivery, OEM power and battery remain separate gates. |
| Real model | NOT DONE | No verified model was installed in the disposable test environment. Existing historical model evidence remains separate. Synthetic and native tests do not assess real inference quality, memory or thermal behavior. |
| Play Protect distribution | NOT DONE | Independent install assessment. [Prior review status](../security/PLAY_PROTECT_REVIEW.md) |

Native finance profile on the Windows JDK 21 host used 30 synthetic samples per size and measured report computation outside Room and the model. At 200 rows p95 was 11.7 ms with a fresh revision and 6.4 ms reusing the same snapshot revision. At 10,000 rows p95 was 77.3 ms fresh and 46.6 ms with the same revision. The first-run samples were 143.9 ms and 107.4 ms respectively.

Eight synthetic screenshots were exported locally, including all Flow tabs, the Wallet insight and Feedback Notes above the keyboard. The full paired Light/OLED and hardware matrix remains open. Synthetic fixture PDFs, screenshots, binaries, user files and raw logs remain outside Git.
