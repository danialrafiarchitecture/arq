# arq. v0.2.2 — welcome, privacy and monthly budgets

## Design

- Restored the black-to-transparent dock backdrop in dark mode, with a matching light-mode fade. Content scrolls through the fade, while the final controls can scroll clear of the navigation pill.
- New welcome screen: arq. artwork, subtle grid, Balanced Growth heading, Track / Plan / Grow features, yellow primary action and rounded lower panel. Create an account, explore sample data or restore a backup; no sign-up required.
- New lock screen: matching grid and lock artwork, fingerprint accent, privacy copy and yellow unlock action. The button still invokes Android's real fingerprint/device-credential authentication.

## Budgeting diagnosis and fixes

The previous build restricted each category to one budget across all time, changed its month on editing, included expenses from before a rollover budget began, and treated refunds as income. Home could also count future rollover budgets too early.

- **Independent monthly allocations:** the same category can have an allocation in every month. Creating starts in the selected month; editing preserves the original month unless explicitly changed. Duplicate category/month allocations are rejected.
- **Monthly rollover:** a month starts with its allocation plus the previous closing balance when rollover is enabled. A missing allocation carries only the remaining balance; it does not invent another contribution. Turning rollover off stops carry after that month. Overspending carries as a deficit.
- **History:** older months retain their allocations and spending. Editing an earlier month recalculates later carry. Transactions before the first allocation do not consume it.
- **Allocation moves:** adjustments belong to the current month. Moving carried funds does not rewrite earlier allocations. The edit form shows moves separately from the original amount assigned.
- **Refund transaction type:** select Refund, the receiving account, original expense category, date and amount. It increases account balance and reduces spending in the month received, without inflating income. Home, budgets and Insight use net spending, which can be negative after refunds.
- **Available to assign:** reserves remaining current budgets once, excludes Savings and Investment accounts, and ignores future plans when checking today's cash. Envelope mode blocks changes that worsen current underfunding while allowing reductions.
- Warnings remain 75% for “Slow down!” and 100% for “You Have to Stop”.

### Example

January: assign Rp1.000.000, spend Rp600.000, enable rollover → Rp400.000 carries forward.

February: assign Rp800.000 → Rp1.200.000 available. Spend Rp500.000 and receive a Rp100.000 refund in that category → Rp400.000 net spending and Rp800.000 remaining.

Without a February allocation, only January's Rp400.000 carries forward.

## Installation and existing data

Install `deliverables/arq-v0.2.2.apk` over the existing app; do not uninstall. The package and signing identity remain unchanged. Database version 5 adds allocation adjustments, optional monthly account settings, installment plans and bill principal/interest fields while preserving records.

Existing budgets stay in their stored month. If the old app previously overwrote a budget's month, its lost historical allocation cannot be reconstructed automatically. Existing rollover values become the allocation in their stored starting month.

Existing Income entries—including the old Refund category—are not reclassified automatically. Edit confirmed refunds to transaction type Refund and choose the original expense category.

## Additional feedback implemented

### Accounts and statement date

The statement date is a reconciliation tool: it compares a bank statement's closing balance with the account's recorded balance through that day. It does not import a statement, alter the balance or schedule charges. The date now persists separately for each account instead of returning to today when the Accounts screen is reopened.

Accounts now uses All / account-type pills. Its circular add control sits below the overview, and the extra net-worth paragraph was removed as requested. Monthly Budgets places its circular add control next to Categories. Bills has this month's total, paid/unpaid amounts and category pills. Loans has All / Active / Settled filters and repayment cards with principal, term, progress, next payment and total interest.

### Optional monthly interest and fees

Open an account's edit sheet → **More Details** → enable **Monthly interest & fees**. Available for Bank, E-wallet and Savings accounts.

- Set fixed monthly interest in rupiah, interest tax as a percentage, monthly admin fee, monthly card fee and the next posting date.
- Interest posts as Income → Interest. Interest tax, admin and card fees post as Expense → Tax & Fees.
- Tax rounds to whole rupiah. For Rp10.000 interest and 20% tax, the income is Rp10.000 and tax expense Rp2.000.
- Postings repeat on the chosen day, using month end for shorter months. Missed dates catch up when the app/background worker runs. Stable account/month identifiers and database transactions prevent duplicate posting.
- These are ledger entries, not bank transfers. They are fixed estimates you configure; compare them with the actual bank statement. A past first posting date will create catch-up records. Saving new settings does not rewrite posted months.

### Installment payments

When adding an Expense to a Credit/PayLater account, or recording Borrow, enable **Pay in installments**. Choose a term, total interest for the entire plan, first due date and payment account. The preview shows principal, interest, total and first/last payments before saving.

For existing debt, open Loans → **Plan installments**. Only principal not already assigned to an active plan can be converted. Each installment becomes a monthly bill. Rounding remainders are distributed so every rupiah is retained and the schedule totals exactly match the plan.

Recording an installment creates separate principal and interest entries. Principal reduces the liability without repeating the purchase expense; interest is Expense → Tax & Fees. Bill payments are protected against duplicate processing. To change an unpaid schedule, cancel its remaining installments from Loans and create a new plan; paid records stay intact and remaining principal is still owed.

The supported terms are 1, 2, 3, 6, 9, 12, 18, 24, 36, 48, 60 and 120 months. Interest is a **total rupiah amount**, following your choice; this is not an APR or reducing-balance calculator. Payments are recorded manually and do not initiate transfers.

### Reminders and amount inputs

- Enable Bills & transaction check-ins in Settings and allow Android notifications.
- Bill notifications name the bill, plan, amount and due date one day before and on the due date. Lock-screen public previews remain generic.
- If there has been no new manually recorded transaction for six hours, a check-in can appear between 06:00 and 22:00. The last reminder resets the six-hour interval. Automatic interest/fee postings do not count as manual tracking activity.
- Background checks run approximately every 15 minutes; Android battery restrictions and force-stop can delay them. Missed financial postings catch up later; notification delivery is not exact to the minute. [Android's periodic-work behavior](https://developer.android.com/reference/androidx/work/PeriodicWorkRequest).
- Manual monetary fields display dot thousands separators while typing digits: `1000000` → `1.000.000`. Cursor positions remain mapped to the original digits. Percentages and dates are unaffected; existing arithmetic expressions remain supported without forced formatting.

## Current limits

- Refunds are manually categorized, not linked to purchases or checked against an original purchase amount. Use separate entries for multiple categories.
- CSV import still accepts Expense and Income; reclassify refunds after review. No bank synchronization, multicurrency or automatic bank/PDF statement parsing.
- Future allocations are plans, not cash reservations; current checks do not guarantee funding for future months.
- Removing allocations or editing historical spending recalculates later carry. No immutable month-closing workflow yet.
- OCR and Type It remain offline, rule-based helpers. Receipt crop, perspective correction and dedicated flash/zoom controls are still unavailable.
- Installments use user-entered total interest, whole-installment payments and manual payment confirmation. No bank-statement matching, APR calculation, variable rates, automatic late fees or partial installment settlement. Cancelling a plan assumes no lender cancellation fee; record any actual fee separately.
- Physical S25 Edge fingerprint/camera behavior and Samsung One UI still need device testing. The PC emulator is not Samsung firmware. The lock keeps the existing 60-second background timeout.

## Verification

**42 unit tests and 9 Android instrumentation tests passed.** Checks include monthly budget history/rollover/refunds, installment principal and interest totals, duplicate-payment prevention, cancellation, monthly posting catch-up/idempotency, encrypted backup round-trip, saved statement-date selection, welcome/lock actions, account/bill/loan UI navigation, goal routing, receipt capture and bundled offline OCR. The encrypted database upgraded successfully in the emulator.

The signing certificate matches the previous APK. Screenshots were reviewed at 1440 × 3120 in the Android emulator; physical Samsung camera/biometric behavior and real-world reminder timing still need testing.

Logs, XML reports and final screenshots are in `deliverables/verification/arq-v0.2.2`. APK SHA-256: `FB791BA2E94CA17CFE03D968DB27E7C19116D230298AF67CFC8C46DBAB23E3BF`.

## Feedback tour

1. Scroll More to View all tools. Check the fade and tap the control.
2. View the welcome screenshots or use a separate installation; do not clear your real ledger to test onboarding.
3. Enable biometric lock in Settings, fully close/reopen and unlock through Android's authentication prompt.
4. Create the same category's budget in two months. Enable rollover in the first and check the next month's assigned/carried amounts.
5. Add a Refund and check account balance, spending, income and remaining budget.
6. Run `START PC PREVIEW.cmd` for the same APK on your PC.
