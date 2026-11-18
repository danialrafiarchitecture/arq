# arq. v0.3.3 stability patch report

19 November 2026. Candidate build 27, submitted on `feature/v0.3.3-stability`. The feature branch contains code, schemas, tests and reports. The signed APK and synthetic screenshots are local deliverables.

## What changed

- The pre-fix emulator regression returned identical candidate IDs for reference-less payments with different amounts under a reused source notification key. The new Room identity represents the notification slot separately from per-transaction evidence, distinguishes changed amounts, counterparties and references, and suppresses retries. The parser strips pending/processing status text from the merchant so a genuine pending-to-success edit does not fork a review. Existing mapped-account and cross-provider reference rules remain in place.
- The listener snapshots bounded immutable callback data on receipt and delegates to a single process-owned consumer. Listener destruction alone cannot cancel an accepted event. Persistence still comes before alert delivery. Process death before commit or a notification Android never supplies can still cause misses. Generic callback/processing diagnostics help distinguish the cases without retaining source text.
- Unread contains unresolved actions and unacknowledged information. Read is driven by completion/acknowledgement time. A one-shot refresh hides a row at 24h even if the screen stays open. Expiry affects presentation and delivery eligibility. It preserves stored candidates, ledger and bill rows, evidence and deep links.
- The Feedback Notes recording shows both inputs and Save disappearing when the keyboard opens. The old Material sheet and custom content both applied keyboard clearance on the source path. The patch gives the sheet one owner, bounds the scroll viewport and follows focused fields through shared inputs. Layout and action bounds were measured against the actual emulator window's visible region. The exact OEM window-inset behavior was not reproduced on a physical device during this work.

## Database and backup compatibility

Additive schema 11 → 12 adds `capture_evidence.notificationIdentity` with an index and `app_notifications.completedAt`. Existing candidate IDs, evidence rows, reviewed-write fingerprints, transaction/bill records and backup format are retained. Legacy unresolved actions reset seen/archive presentation to Unread. Existing terminal notices without reliable time use a historical sentinel outside the 24-hour list. Explicit informational archive time carries forward as acknowledgement. Legacy informational reads without a dated acknowledgement return to Unread. No financial deletion runs on read expiry.

The signed upgrade harness seeded old marked-read/archived unresolved and rejected rows on actual v0.3.2, installed v0.3.3 over it, exercised encrypted Room migration, and verified the full financial snapshot, settings, model-directory marker and signing fingerprint. A directory marker checks retention, not model inference.

## Verification

| Check | Result |
| --- | --- |
| Standalone baseline reproduction | Expected assertion failure on v0.3.2, same candidate ID |
| JVM unit tests | 300 passed |
| Release build and lint | Signed build 27 verified. Lint reported 0 errors, 631 warnings and 1 hint |
| Native regression suite | 67 passed |
| Native capture repository and historical migration | 16 passed, including the fixed baseline and 23h59/24h boundary |
| Native Capture and Notification Center UI | 8 passed. The stock Android listener produced two unresolved candidates from one reused notification ID |
| Capture process recovery | Both phases passed. The saved review draft survived a force-stop and relaunch |
| IME standard portrait gesture | 11 passed |
| IME 360 × 800dp, font 130%, three-button | 11 passed |
| IME 1280 × 800dp landscape, font 100% | 2 targeted cases passed |
| Signed v0.3.2 → v0.3.3 upgrade | Both phases passed, schema and financial compatibility verified |

See [IME inventory](IME_SCREEN_MATRIX.md) for exact runtime versus source-audit coverage and [capture regression cases](CAPTURE_REGRESSION_CASES.md) for the identity and recovery decisions. Device QA uses an owned Android 15 emulator and synthetic records. The phone, real bank notifications and Samsung keyboard were outside the authorized debug scope. No claim is made about live provider delivery, OEM power behavior or Play Protect install approval. The direct download block remains an independent distribution concern. [Play Protect review status](../security/PLAY_PROTECT_REVIEW.md)
