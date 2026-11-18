# Auto Capture in v0.3.3

## Event path and battery policy

`AutoCaptureService` is an Android NotificationListenerService bound by the OS after explicit permission. It ignores the app’s own notifications, unselected packages and group summaries before doing work. The callback snapshots bounded text into an in-memory queue and local parsing runs on one process-owned IO lane. Listener destruction does not cancel an accepted callback. The queue is bounded to 64, rechecks consent when processing and records overflow without storing source text. It never starts an Activity, AI inference, a polling loop, an exact alarm or a permanent foreground service.

A candidate, minimal structured evidence and its canonical inbox item are encrypted and persisted before Android notification delivery. Local notifications are posted after the database commit in the queue consumer. They do not wait for WorkManager. Manual Review schedules no per-event settle job. Smart Auto alone schedules one coalesced settle job for the candidate after a quiet period; Android can defer that optional job in Doze. No wake lock is acquired by capture code. WorkManager’s internal scheduling may use system-managed resources.

Listener disconnect, application startup, boot and package replacement trigger a permission-checked, throttled rebind request. Reconnect rescans still-active notifications idempotently and replays the outbox. Android remains responsible for service binding. Removed source notifications cannot be reconstructed after a gap. Android may redact sensitive/OTP-like notification content before delivering it to third-party listeners; arq. cannot bypass that privacy boundary or invent the missing amount. Settings reports observed redaction. A separate informational inbox/system notice advises manual review in the source app, at most once per source per day. It creates no financial candidate and never guesses an amount. User Force stop requires reopening the app; OEM sleeping restrictions or a delayed source notification cannot be bypassed by this application. No blanket battery exemption is requested. Settings shows background restriction, optimization status, last eligible callback, last detected event and the last generic processing result. Absence of a callback cannot demonstrate that a bank posted a notice.

Existing bill reminders retain three inexact daily alarm opportunities plus a six-hour WorkManager fallback. These are approximate, independent of Auto Capture, and subject to Android power policy.

## Integrity and review

Manual Review is the default. The existing transaction composer is prefilled, with editable amount, currency, account, destination, merchant, category, date/time and notes. Unknown values remain unconfirmed. This is an IDR ledger: foreign currency evidence requires an explicit IDR conversion before save, with original currency retained in evidence. Pending payments require the user to confirm completion. OTP/password/security-code events are discarded before persistence; complete raw source notifications are not archived.

Opening, acknowledging or rejecting a notice does not write financial entries. A confirmed review uses the same native reviewed-write path as ordinary entry creation. Candidate transition, ledger entry, fee companion, commit fingerprint and notification status commit in one database transaction. Stable request IDs prevent repeated financial writes after interruption or repeated notification taps. Saved candidates open actual transaction details with the existing editor. Deleted/saved/rejected/merged/stale routes resolve safely. Late evidence cannot overwrite protected drafts or silently alter a saved transaction.

A reused Android notification key can represent multiple transactions. New distinguishable payments receive separate evidence IDs. A clearly matching pending-to-success update stays with its existing transaction. Indistinguishable repeat messages may still be ambiguous. Equal amount and time alone never establish one transaction. Consolidation requires verified shared reference namespace, compatible mapped accounts, amount, currency, type and merchant evidence. Ambiguity stays separate or in conflict review. Manual merge redirects old links to the canonical candidate. Linking an already recorded entry avoids a second debit.

Smart Auto requires opt-in, a pattern explicitly remembered after successful review, a known source, matching account hint in evidence, verified successful status and reference, no unresolved conflict, no edited draft and an amount no higher than the approved amount or Rp1 million. Eligibility and confirmation are rechecked inside the same database transaction as the automatic write. Opening review, new evidence, disabled/remapped bindings or forgotten patterns block stale auto-save attempts; editing mappings clears learned rules. Only supported ordinary income/expense entries can be automatic. Transfers, savings, debt, installments, cashback and uncertain cases remain manual; existing financial engines are preserved.

## Source support

Package identities below were checked against publisher Google Play listings. **All notification-format support remains experimental**: this release uses synthetic QA, not live bank transactions. App selection and funding-account mapping are explicit. A package name never proves which account funded a payment.

| App | Package / publisher listing |
| --- | --- |
| GoPay | [com.gojek.gopay](https://play.google.com/store/apps/details?id=com.gojek.gopay) |
| Gojek | [com.gojek.app](https://play.google.com/store/apps/details?id=com.gojek.app) |
| Bank Jago | [com.jago.digitalBanking](https://play.google.com/store/apps/details?id=com.jago.digitalBanking) |
| BCA mobile | [com.bca](https://play.google.com/store/apps/details?id=com.bca) |
| myBCA | [com.bca.mybca.omni.android](https://play.google.com/store/apps/details?id=com.bca.mybca.omni.android) |
| Livin’ | [id.bmri.livin](https://play.google.com/store/apps/details?id=id.bmri.livin) |
| wondr | [id.bni.wondr](https://play.google.com/store/apps/details?id=id.bni.wondr) |
| DANA | [id.dana](https://play.google.com/store/apps/details?id=id.dana) |
| ShopeePay | [com.shopeepay.id](https://play.google.com/store/apps/details?id=com.shopeepay.id) |

BRImo and OVO are offered only when their installed launchable apps are observed on the device. Their package identities are not invented. Notification-language or format changes may require parser updates. No login or banking integration is implemented.

## Notification privacy and data lifecycle

Generic notification text is the default. Optional merchant/amount or fuller details are user-controlled; app lock forces generic text and lockscreen public versions are generic. Immutable explicit PendingIntents contain only a validated notice ID. Outgoing notification denial/channel blocking never removes encrypted inbox items. Stable tags update one existing notification rather than producing a second alert. The inbox is paged, newest-first, with Unread and Read tabs and actual destinations for capture, bill and tracking notices. Pending actions stay Unread until completion. Unacknowledged informational notices also stay Unread. Completed or acknowledged notices appear in Read for 24 hours from completion. Expiry hides rows from the inbox while retaining safe deep-link resolution, minimal evidence and financial rows. Unsupported alert categories are not fabricated.

Schema 11 → 12 adds an indexed notification identity to existing evidence and a completion timestamp to notifications. Existing financial tables are unchanged. Legacy open actions return to Unread, even when previously marked seen or archived. Legacy terminal notices without a reliable completion time are historical and outside the 24-hour display window, with deep links still resolvable. Explicit legacy archive time is retained as acknowledgement for informational notices. Other legacy informational notices return to Unread. Financial backup format 4 remains unchanged; capture history is device-local and excluded. Restore pauses capture and clears stale capture state and mappings. Erase also clears it. No source text, personal ledger, keys, QA databases or raw diagnostic exports belong in Git or release assets.

## Android references

- [Notification listener lifecycle and requestRebind](https://developer.android.com/reference/android/service/notification/NotificationListenerService)
- [Doze restrictions, including deferred WorkManager jobs](https://developer.android.com/training/monitoring-device-state/doze-standby)

The QA fixture is a separate package under `qa/capture-fixture`, excluded from the production APK. It posts synthetic notifications through Android so background tests can verify the real listener rather than directly calling the parser.
