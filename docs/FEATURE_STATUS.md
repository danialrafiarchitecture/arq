> Historical v0.1 baseline. For the current build, read [arq. v0.2.0 release notes](ARQ_V0.2.0_RELEASE_NOTES.md).

# What is implemented in 0.1

This is an installable native testing increment. The attached master prompt is the product brief, not an instruction to claim completion. The explicit deliverables for this task are an APK and a PC mobile preview in the Codex project directory. The preview uses a real Android emulator, not a substitute web app.

| Area | Current behavior |
| --- | --- |
| Native app | Kotlin / Compose / Material 3, Android Studio project, API 28 minimum and API 35 target |
| First use | Empty ledger or explicitly chosen sample data |
| Accounts | Create bank, cash, wallet, savings, credit, investment and other accounts; calculated balances; reconciliation comparison |
| Transactions | Create/edit expenses, income, transfers, borrow/repay/lend/collect; delete ordinary entries and undo last deletion; search and type filters |
| Money | Long whole IDR; exact BigDecimal input arithmetic; rejects fractional rupiah and invalid totals |
| Splits | Expense splits using category/amount input; exact sum validation; reports use split categories |
| Budgets | Simple monthly limits, optional cleared-funds envelope mode, allocation moves with history, cumulative rollover envelopes |
| Goals | Named goals, target date, manually recorded progress, deterministic monthly target; no automatic account movement |
| Debt | Principal grouped by person; repayments checked against outstanding; cash movements separated from spending; net worth adjusts for principal |
| Bills | One-time/weekly/monthly/yearly schedules; confirm payment; atomic linked expense and date advancement; skip/pause/resume/cancel |
| Commitments | 7/30/90-day totals including repeated occurrences and overdue unpaid bills; separate from actual spending |
| Reminders | Opt-in generic private notifications, periodic WorkManager checks, Android runtime permission |
| Calendar | Monthly activity/bill view; user-reviewed Android calendar insert; private ICS export of next occurrences |
| Reports | Month selector, category donut and text totals, cash flow, rolling 7-day comparison with transparent source numbers |
| Smart entry | Local English/Indonesian amount suffixes, account-name recognition, keyword categories, explicit rule precedence, review before save |
| Receipt/screenshot | Bundled on-device Latin OCR from selected image; editable extracted text and transaction review; source not retained |
| CSV | Local quoted-field parser; map date/amount/merchant/type; select account; duplicate review; selection before atomic import |
| Security | SQLCipher full database encryption; Android Keystore-wrapped random key; optional biometric/device credential lock; no Internet permission |
| Portability | Password-encrypted, authenticated, versioned backup of all financial tables; validated atomic restore; CSV export |
| Design | Dark and light themes; responsive tall-phone layout; system insets; scalable typography and labeled actions |

## Known limitations / remaining product work

* The offline assistant is deterministic parsing and insight text, not a generative conversational AI. No API credentials are needed or accepted. Cloud AI is not connected.
* A gallery/file photo is supported; direct camera capture, cropping, perspective correction, receipt line-item extraction, Android share-in and PDF/OFX/QFX/QIF ingestion are not implemented.
* CSV supports one signed amount column plus an optional type. Separate debit/credit mapping, saved institution templates and per-row editing are not implemented. Transfers are excluded from CSV import. Date input uses ISO YYYY-MM-DD.
* Category creation and user rules work. Category renaming, merging, archive/reorder, subcategory hierarchy and automatic learning from corrections are future work.
* Bills cannot yet be edited after creation beyond status and occurrence controls. Custom intervals, variable amounts, snooze, notification quick actions and complete skip-history auditing are future work.
* Calendar integration uses Android's user-reviewed insertion UI and ICS. It is not a persistent Calendar Provider mirror: no calendar IDs, updates, deduplication or automatic synchronization.
* Goal balances are manually tracked targets, not account-linked reservations. Monthly budgets require explicit renewal; rollover envelopes are cumulative allocations rather than fully audited per-month funding histories.
* An independent app PIN, configurable lock interval, portable SQLite export and backup of appearance settings are not implemented. Authentication uses the device credential fallback.
* The app currently reports in IDR only, at whole-rupiah precision. Multi-currency conversion and configurable locales are future work.
* The ledger view shows at most 200 search matches at once; the database supports more, but a 10,000-record performance benchmark and paging remain to be done.
* This is a signed debug APK for personal testing. It is not a production-hardened store release. Keep the signing key for updates; make a backup before upgrades.
* PC emulation uses stock Android 15 and matching display proportions, not Samsung One UI. Physical S25 Edge testing still needs to be performed by the owner.
