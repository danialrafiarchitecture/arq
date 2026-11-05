# Try arq. v0.2.3

1. Export an encrypted backup from your existing app. Install `deliverables/arq-v0.2.3.apk` over the old version; keep the existing app installed.
2. On PC, double-click `START PC PREVIEW.cmd`. It opens the phone emulator and installs this build while retaining preview data. Preview data is separate from your phone.
3. Confirm Home still has Quick Actions, Goals, the existing Monthly Budgets card, Upcoming Bills, and Transactions. Scroll content behind the fading dock and press each dock item.
4. Edit GoPayLater: More Details → statement day 15 and payment due day 1. Ensure you have a bank/wallet payment account.
5. Add a Rp200.000 Food & Dining purchase dated 20 September 2026, paid with GoPayLater. Enable installments, choose 3 months, Monthly flat, 2.5%, and first due 1 November. Check total Rp215.000 before saving.
6. In Bills, choose November 2026: the GoPayLater statement includes the first Rp71.667. December contains Rp71.667 and January Rp71.666. Other purchases due on the same date join the same account bill.
7. In Loans, open that purchase → Edit payment plan. Try 3%, review, then manually change a payment total. If changing principal, resolve the principal difference before saving. Check Reset to calculated. After paying one installment, confirm further edits affect only unpaid installments.
8. Add a Rp100.000 transfer with Rp2.500 fee. Check source decreases Rp102.500, recipient increases Rp100.000, and expense reporting shows Rp2.500.
9. Under a Bank/Savings account's More Details, enable annual interest, tax, and fees. Check the stated period before saving; past-due posting dates catch up automatically. Existing fixed interest requires explicit conversion.
10. Open Account Details: linked transactions should appear first; reconciliation belongs under More Details. Check that a chosen statement date persists after closing and reopening.

See `docs/UPDATE_NOTES_V023.md` for calculations and current limits. Biometric unlock, notification permission, quiet hours, and keyboard/safe-area behavior should also be checked on your Samsung.
