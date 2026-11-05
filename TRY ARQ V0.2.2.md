# Try arq. v0.2.2

Install `deliverables/arq-v0.2.2.apk` over the existing app. Do not uninstall; the update preserves its package, signing identity and encrypted records.

For the PC phone preview, double-click **START PC PREVIEW.cmd**. It launches the same APK.

1. Scroll Home and More. The dock background should fade into the page; final controls must remain reachable.
2. On a fresh installation, try the new welcome page's Create, Sample data and Restore actions. Do not clear your existing ledger just to see onboarding; screenshots are included in the verification folder.
3. Enable biometric lock in Settings, fully close and reopen, then unlock using Android's authentication prompt.
4. Open Monthly Budgets, select a month and create a category allocation. Create another allocation for the same category in another month. Check that editing one leaves the other's assigned amount intact.
5. Enable rollover in the earlier month. The next month should show its new allocation plus the previous closing balance. Overspending carries as a deficit.
6. Add a Refund with the original expense category. Check that account balance increases, category spending falls and income stays unchanged.
7. Move an allocation between categories. Earlier months must remain unchanged.
8. In Accounts, open an account, change its Statement date, close it and reopen. Use the date and statement balance to compare your bank's closing balance with your recorded balance.
9. Edit a Bank, E-wallet or Savings account → More Details. Enable monthly interest and fees, enter the fixed interest, tax percentage, fees and first posting date. A past date creates catch-up records, so choose it deliberately.
10. Add a credit purchase or Borrow transaction and enable installments, or use Loans → Plan installments for existing debt. Review the term, total interest and payment preview. Check the generated bills and record one payment.
11. Enable Bills & transaction check-ins in Settings. Bill alerts occur one day before/on the due date; six-hour tracking check-ins are restricted to 06:00–22:00. Android may delay background delivery.
12. Type `1000000` into an amount field. It should display `1.000.000` while remaining editable.

See [update notes and current limits](docs/ARQ_V0.2.2_UPDATE_NOTES.md) for the diagnosis, examples, migration details and limitations.
