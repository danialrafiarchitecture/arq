# arq. v0.2.4 — update notes

This build implements your “V0.2.3 Notes”. Version 0.2.4 distinguishes it from the APK you tested.

## What changed

1. **Linked recurring bills.** The Bills month picker shows the previous six months, this month and next month. Recurring subscriptions project only through next month. The old, unpaid projections farther ahead are removed; paid records remain. Edit an unpaid October occurrence once and its new price applies from October onward. Earlier paid amounts stay exactly as recorded. Pause/resume controls the series; skipping affects one occurrence.
2. **Bill and loan deletion.** Ordinary bills have a “Delete bill schedule” action. It stops the series and removes unpaid occurrences while retaining paid history. A loan-linked bill sends you to Loans. “Delete remaining plan” closes that plan and removes its unpaid bills, preserving the purchase, debt balance and recorded repayments. Unassigned opening debt has a separate “Delete bill reminder” action.
3. **Editable categories and rules.** More → View all tools → Rules now lists Expense and Income groups. Add or rename a category, change its group, edit a merchant rule, or delete a rule. Deleting/merging a category moves linked transactions, splits, budgets, bills and rules to your chosen replacement. Monetary values do not change. Exact normalized duplicate names are blocked; similar names are shown for review. Renamed category aliases remain linked, including after backup/restore.
4. **Budget month cleanup.** The budget picker shows this month and the previous six months. When a new month begins, the previous month's category amounts and rollover settings are copied once. Temporary allocation adjustments are not copied. Future months are no longer offered for new budget entry. Existing allocations are not overwritten.
5. **Real cents throughout money calculations.** Amounts are stored as integer hundredths of a rupiah. `1000000` displays as `1.000.000,00`; type `1000000,56` for `Rp.1.000.000,56`. Existing whole-rupiah records are converted without changing their value. Interest and installment rounding now conserve cents. Older encrypted backups are converted when restored; new backups preserve cents.
6. **Home sizing.** All three hero cards have a fixed height. Balance, spending analysis and account activity fit inside that height. Quick Actions remains visible at the tested S25 Edge display size. Goals, Quick Actions, the home budget section and the black-to-transparent dock fade remain.
7. **Larger Quick Actions and refreshed icons.** The three Quick Action circles are larger. Navigation, transaction and tool icons now use a consistent set of original, rounded monochrome vectors inspired by your supplied references. The existing app colors and card styling are retained. Summary pills accommodate the longer amounts with cents.
8. **Category icons and separate categories.** Personal, Pets, Charity and Family are separate categories. Existing combined Personal & Family records remain available for manual reassignment. Each built-in category has an appropriate icon; in Rules, add/edit a category and choose from the icon grid. The choice is preserved across app restarts and encrypted backups. The Settings icon is a cog, Goals uses a target with an arrow, and the home settings button uses three vertical dots.
9. **Weekly Expense Analysis.** The home card now shows Monday–Sunday spending only. Yellow bars show this week; the hatched comparison shows the previous week's matching days. The total is spending so far this week. Future days have no current-week bar. Day labels, rupiah grid values and a legend explain the graph. Explicit refunds reduce reported spending; transfers and loan principal are excluded.
10. **Informative Insight charts.** Monthly spending and income trends use the same bar/comparison design with daily labels, rupiah grid values, a legend and totals for the selected and preceding month. The monthly category summary uses a larger donut beside the total, followed by color-matched amounts and percentages. The home budget ring uses the same donut geometry.

## Examples

- **Subscription increase:** September is paid at Rp.50.000,56. Open October's unpaid bill, change it to Rp.60.000,75 and save. October and later generated occurrences use the new price; September still shows Rp.50.000,56.
- **Closing a paid loan plan:** One installment is paid, two remain. Delete the remaining plan in Loans. Its two unpaid bills disappear, while the paid installment and original purchase remain. The remaining debt is still part of your account balance; deleting a schedule does not repay it.
- **Budget rollover:** On the next month's first refresh, a Rp.500.000,00 category setting is copied to that month. Its existing rollover setting is retained. You can then edit the new month's amount independently.

## Current limits and details

- The six-month window is a browsing limit, not automatic deletion of older financial data. Older stored records remain in backups; missing historic payments cannot be invented.
- Recurring generation and new-month budget copying run when the app refreshes or scheduled background work runs. Android may delay background execution; reopening the app catches up.
- Existing future budget allocations, if any, are retained and respected when their month arrives. New future allocations cannot be created through the month picker.
- The compact Bills view applies to subscriptions and to which months are displayed. Loan installment schedules still retain all agreed payment dates; see Loans for the complete schedule, up to 120 payments.
- Paid monetary records are protected. Correct a settled amount through an explicit correction transaction. Closing a loan plan preserves the outstanding liability. Arbitrary partial payment within one installment remains unsupported.
- Category grouping currently means Income or Expense, not arbitrary nested folders. Deletion requires a replacement in the same group. Rule matching still uses the first matching rule.
- Use a comma for fractional rupiah and dots for thousands. Up to two decimal places are supported. Account currency remains IDR. Receipt scanning and Type It remain offline and require review.
- This build uses a newer database and backup format. Export an encrypted backup before updating; an older APK cannot read the new format. Install this APK over the existing app rather than uninstalling it.
- The PC preview runs the same APK at 1440 × 3120 with Android density 560. It approximates S25 Edge screen geometry; it is stock Android, not Samsung One UI. Larger accessibility text/display settings can require scrolling.

## Installation and testing

- Phone: open `deliverables/arq-v0.2.4.apk` and install as an update.
- PC: double-click `START PC PREVIEW.cmd` in the project folder. It opens the Android emulator and installs the same APK without clearing preview data.
- Useful first checks: edit next month's subscription price; merge two categories; enter an amount with cents; swipe all three hero cards; close a test loan plan after one repayment.

Verification results and screenshots are stored under `docs/verification/v024/`.
