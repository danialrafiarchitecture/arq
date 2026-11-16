# arq. v0.2.3

## Changes

- **Credit and PayLater:** purchases with configured statement/due days receive purchase-level schedules. Bills combines payments for the same credit account and due date; Loans explains each purchase. Principal payments reduce debt without counting the purchase twice as spending.
- **Editable installments:** monthly flat, monthly reducing balance (equal principal), total-plan percentage, fixed interest, and provider-entered schedules. Preview the total and first/last payments. Edit unpaid principal, interest, fees, dates, and totals; reconcile principal differences against the last payment or distribute them. Calculated schedules can be restored. Paid installments remain unchanged when unpaid amounts are corrected.
- **Statement payments:** record a full scheduled credit statement from one payment account, or record individual installments. Duplicate payment attempts are blocked.
- **Monthly Bills:** stable recurring occurrences retain paid history. Selected-month totals use due dates, with paid, unpaid, and overdue amounts shown separately.
- **Savings interest:** annual percentage applied to recorded daily closing balances, divided by 365 or 366 as appropriate. Period interest is rounded once to rupiah. Tax is a percentage of gross interest; admin/card charges are expenses.
- **Transfer fees:** an optional fee debits the source account and appears in Fees & Taxes. The recipient gets only the transfer amount. Deleting the transfer also removes the linked fee.
- **Compact categories:** 10 expense categories and 4 income categories, with legacy aliases, normalization, exact-duplicate blocking, and similar-name warnings. Old transaction descriptions remain intact. Same-month budget aliases consolidate with the original allocation rows retained in migration history.
- **Budgets:** independent monthly allocations and cumulative rollover retained; budgets use gross expense spending. Warnings remain at 75% and 100%.
- **UI corrections:** Home retains Quick Actions, Goals, existing icons, metric pills, gradient, and budget pie card. Hero spacing is adjusted, spending analysis has clearer context, and Budget has its own heading. Account details start with linked transactions. Advanced account settings and reconciliation are under More Details. Welcome is a compact three-step introduction; Lock uses a smaller visual. Dock pressed states are clipped to the rounded control; its fading background remains.
- **Typography and amount entry:** shared SF Pro heading/body/caption roles; monetary digits retain automatic dot grouping.

## Your repayment example

Purchase: Rp200.000 on 20 September 2026. Statement day: 15. Due day: 1.
Statement closes 15 October; first payment is due 1 November.

| Monthly flat rate | Payments | Monthly amounts | Total interest | Total repayment |
|---|---:|---|---:|---:|
| 2.5% | 1 | Rp205.000 | Rp5.000 | Rp205.000 |
| 2.5% | 3 | Rp71.667, Rp71.667, Rp71.666 | Rp15.000 | Rp215.000 |
| 3% | 3 | Rp72.667, Rp72.667, Rp72.666 | Rp18.000 | Rp218.000 |
| 2.5% | 6 | Five Rp38.333, then Rp38.335 | Rp30.000 | Rp230.000 |

For three payments, due dates are 1 November, 1 December, and 1 January. The monthly rate and unpaid provider amounts are editable. Flat interest is calculated on original principal each month; reducing interest uses remaining principal. These are different calculation methods, not interchangeable provider rates.

## Current limits and compatibility

- Fully offline. There is no bank synchronization, provider-rate lookup, online AI, or actual money movement. Recorded balances and manually supplied provider amounts determine the results.
- Credit accounts need both statement and due days plus a non-credit payment account for automatic purchase schedules. Existing unassigned/opening debt remains separately identifiable; previously paid historical debt is not guessed into new purchases.
- Existing fixed monthly savings interest remains in **Legacy fixed** mode until explicitly converted to annual percentage under More Details. Newly configured percentage interest uses a start date; earlier missing balance history is not reconstructed.
- Backdated balance changes do not rewrite interest already posted. Use an explicit correction for an already-settled bank statement.
- Plans support up to 120 payments. Manual changes cannot alter paid schedule rows. Full-statement payment requires scheduled purchase/installment rows; unassigned opening debt is handled individually. Arbitrary partial payments within one installment are not supported.
- Recurring bills are generated 18 months ahead by default and extended when browsing later months. Existing historical occurrences can only be recovered where prior payment records exist. Editing an occurrence changes that occurrence; pause/resume applies to its recurring series.
- The original explicit Refund transaction type remains compatible with spending reports; ordinary income refunds do not reduce budget usage. Budgets count gross expenses.
- Account View all expands the account's linked transaction list within Account Details. Onboarding is an introduction followed by account setup; it does not force security or reminder settings.
- Android controls reminder delivery and may delay background work. Six-hour check-ins respect the 06:00–22:00 window. Samsung biometric behavior and battery restrictions still need checking on the physical phone.
- The desktop preview uses an Android emulator at the S25 Edge's representative 1440 × 3120 aspect ratio. It does not reproduce Samsung One UI or the physical fingerprint sensor.
- APK uses the existing application ID and signing identity for an in-place update. Do not uninstall the old app to update it. Encrypted database schema advances from 5 to 6; no destructive fallback is used.

## Files

- APK: `deliverables/arq-v0.2.3.apk`
- Desktop preview: `START PC PREVIEW.cmd`
- Testing guide: `docs/archive/legacy-guides/TRY ARQ V0.2.3.md`
- Verification results: `docs/verification/v023/RESULTS.md`
